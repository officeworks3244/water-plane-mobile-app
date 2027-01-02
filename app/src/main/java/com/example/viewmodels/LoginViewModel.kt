package com.example.viewmodels

import android.content.Context
import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.firebase.FirebaseProvider
import com.example.models.AuthNotice
import com.example.models.AuthNoticeKind
import com.example.models.LoginFormState
import com.example.models.UserRole
import com.example.repositories.AuthRepository
import com.example.repositories.FirebaseAuthRepository
import com.example.repositories.PlaceholderAuthRepository
import com.example.utils.PhoneNormalizer
import com.example.utils.Validators
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LoginViewModel(
  private val role: UserRole,
  private val authRepository: AuthRepository = PlaceholderAuthRepository(),
  private val firebaseAuthRepository: FirebaseAuthRepository? = null,
  private val riderEmailResolver: (suspend (String) -> String)? = null,
) : ViewModel() {

  companion object {
    internal fun mapSignInErrorMessage(
      error: Throwable,
      role: UserRole = UserRole.CUSTOMER,
    ): String {
      if (error is FirebaseNetworkException) {
        return "Network connection error. Please check your internet connection."
      }
      val authCode = (error as? FirebaseAuthException)?.errorCode.orEmpty()
      val raw = error.message.orEmpty()
      return when {
        authCode == "ERROR_USER_NOT_FOUND" ||
          raw.contains("no user record", ignoreCase = true) ||
          raw.contains("user-not-found", ignoreCase = true) ->
          "No account found with these credentials. Please verify your email/phone or contact the owner."

        authCode == "ERROR_INVALID_CREDENTIAL" ||
          authCode == "ERROR_WRONG_PASSWORD" ||
          raw.contains("wrong-password", ignoreCase = true) ||
          raw.contains("invalid-credential", ignoreCase = true) ||
          raw.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
          raw.contains("incorrect, malformed", ignoreCase = true) ||
          raw.contains("malformed or has expired", ignoreCase = true) ->
          if (role == UserRole.RIDER) {
            "Invalid rider email/phone or password. Please verify the credentials created by the plant owner, or tap 'Forgot password?' to reset."
          } else {
            "Invalid email or password (or phone number). Please check your credentials, tap 'Forgot password?' to reset, or use 'Sign in with Google'."
          }

        authCode == "ERROR_INVALID_EMAIL" ||
          raw.contains("invalid-email", ignoreCase = true) ->
          "Please enter a valid email address or phone number."

        authCode == "ERROR_USER_DISABLED" ||
          raw.contains("user-disabled", ignoreCase = true) ->
          "This account has been deactivated. Please contact the administrator."

        authCode == "ERROR_OPERATION_NOT_ALLOWED" ||
          raw.contains("operation-not-allowed", ignoreCase = true) ->
          "Email/password sign-in is not enabled in Firebase Authentication Console. Enable it or use 'Sign in with Google'."

        authCode == "ERROR_TOO_MANY_REQUESTS" ||
          raw.contains("too-many-requests", ignoreCase = true) ->
          "Too many failed sign-in attempts. Please wait a moment and try again, or reset your password."

        raw.contains("network", ignoreCase = true) ->
          "Network connection error. Please check your internet connection."

        else -> error.localizedMessage ?: "Sign in failed. Please check credentials."
      }
    }

    internal fun mapPasswordResetErrorMessage(error: Throwable): String {
      if (error is FirebaseNetworkException) {
        return "Network connection error. Please check your internet connection."
      }
      val authCode = (error as? FirebaseAuthException)?.errorCode.orEmpty()
      val raw = error.message.orEmpty()
      return when {
        authCode == "ERROR_USER_NOT_FOUND" ||
          raw.contains("user-not-found", ignoreCase = true) ->
          "No account found with this email address."
        authCode == "ERROR_INVALID_EMAIL" ||
          raw.contains("invalid-email", ignoreCase = true) ->
          "Please enter a valid email address."
        authCode == "ERROR_OPERATION_NOT_ALLOWED" ||
          raw.contains("operation-not-allowed", ignoreCase = true) ->
          "Password reset is unavailable until Email/Password sign-in is enabled in Firebase Authentication Console."
        authCode == "ERROR_TOO_MANY_REQUESTS" ||
          raw.contains("too-many-requests", ignoreCase = true) ->
          "Too many reset requests. Please wait a moment before trying again."
        raw.contains("network", ignoreCase = true) ->
          "Network connection error. Please check your internet connection."
        else -> error.localizedMessage ?: "Failed to send password reset email."
      }
    }
  }

  private fun requireFirebaseAuthRepository(): FirebaseAuthRepository =
    firebaseAuthRepository ?: FirebaseAuthRepository()

  private val _uiState = MutableStateFlow(LoginFormState(role = role))
  val uiState: StateFlow<LoginFormState> = _uiState.asStateFlow()

  fun onIdentifierChange(value: String) {
    _uiState.update {
      it.copy(
        identifier = value,
        identifierErrorRes = null,
        notice = null,
      )
    }
  }

  fun onSecondaryCodeChange(value: String) {
    _uiState.update {
      it.copy(
        secondaryCode = value,
        secondaryCodeErrorRes = null,
        notice = null,
      )
    }
  }

  fun onPasswordChange(value: String) {
    _uiState.update {
      it.copy(
        password = value,
        passwordErrorRes = null,
        notice = null,
      )
    }
  }

  fun onTogglePasswordVisibility() {
    _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
  }

  fun onRememberDeviceChange(checked: Boolean) {
    _uiState.update { it.copy(rememberDevice = checked) }
  }

  fun clearSubmitting() {
    _uiState.update { it.copy(isSubmitting = false) }
  }

  fun onForgotPasswordClick() {
    val rawId = _uiState.value.identifier.trim()
    if (role == UserRole.OWNER || role == UserRole.RIDER) {
      val isEmail = Patterns.EMAIL_ADDRESS.matcher(rawId).matches()
      val isRiderPhone = role == UserRole.RIDER && PhoneNormalizer.isValidPhone(rawId)
      if (!isEmail && !isRiderPhone) {
        _uiState.update {
          it.copy(
            identifierErrorRes = if (role == UserRole.OWNER) R.string.err_owner_email_required else R.string.err_rider_id_required,
            notice = AuthNotice(
              kind = AuthNoticeKind.WARNING,
              rawTitle = "Password Reset",
              rawMessage = if (role == UserRole.OWNER) {
                "Please enter your registered admin email address above first."
              } else {
                "Please enter your registered rider email or phone number above first."
              },
            ),
          )
        }
        return
      }

      _uiState.update { it.copy(isSubmitting = true, notice = null) }
      viewModelScope.launch {
        try {
          val resolvedEmail = if (isEmail) {
            rawId.lowercase()
          } else {
            resolveRiderEmail(rawId)
          }
          requireFirebaseAuthRepository().sendPasswordResetEmail(resolvedEmail)
          _uiState.update {
            it.copy(
              isSubmitting = false,
              notice = AuthNotice(
                kind = AuthNoticeKind.SUCCESS,
                rawTitle = "Password Reset Sent",
                rawMessage = "Password reset instructions have been sent to $resolvedEmail. Please check your inbox.",
              ),
            )
          }
        } catch (e: Exception) {
          if (e is CancellationException) throw e
          _uiState.update {
            it.copy(
              isSubmitting = false,
              notice = AuthNotice(
                kind = AuthNoticeKind.ERROR,
                rawTitle = "Reset Failed",
                rawMessage = mapPasswordResetErrorMessage(e),
              ),
            )
          }
        }
      }
    } else {
      if (Patterns.EMAIL_ADDRESS.matcher(rawId).matches()) {
        _uiState.update { it.copy(isSubmitting = true, notice = null) }
        viewModelScope.launch {
          try {
            requireFirebaseAuthRepository().sendPasswordResetEmail(rawId)
            _uiState.update {
              it.copy(
                isSubmitting = false,
                notice = AuthNotice(
                  kind = AuthNoticeKind.SUCCESS,
                  rawTitle = "Password Reset Sent",
                  rawMessage = "Password reset instructions have been sent to $rawId. Please check your inbox.",
                ),
              )
            }
          } catch (e: Exception) {
            if (e is CancellationException) throw e
            _uiState.update {
              it.copy(
                isSubmitting = false,
                notice = AuthNotice(
                  kind = AuthNoticeKind.ERROR,
                  rawTitle = "Reset Failed",
                  rawMessage = mapPasswordResetErrorMessage(e),
                ),
              )
            }
          }
        }
      } else {
        _uiState.update {
          it.copy(
            notice = AuthNotice(
              kind = AuthNoticeKind.INFO,
              titleRes = R.string.auth_phase_notice_title,
              messageRes = R.string.auth_forgot_notice,
            ),
          )
        }
      }
    }
  }

  fun onRegisterClick() {
    _uiState.update {
      it.copy(
        notice = AuthNotice(
          kind = AuthNoticeKind.INFO,
          titleRes = R.string.auth_phase_notice_title,
          messageRes = R.string.customer_register_notice,
        ),
      )
    }
  }

  fun onDismissNotice() {
    _uiState.update { it.copy(notice = null) }
  }

  private suspend fun resolveRiderEmail(phoneRaw: String): String {
    riderEmailResolver?.let { return it(phoneRaw) }
    throw IllegalStateException("Phone lookup service is unavailable. Please sign in using your email address.")
  }

  fun onSubmit(onValidatedBeforeSignIn: (() -> Unit)? = null) {
    val current = _uiState.value
    if (current.isSubmitting) return

    val idError = when (role) {
      UserRole.CUSTOMER -> Validators.validateCustomerIdentifier(current.identifier)
      UserRole.RIDER -> Validators.validateRiderIdentifier(current.identifier)
      UserRole.OWNER -> Validators.validateOwnerEmail(current.identifier)
    }
    val secondaryError = when (role) {
      UserRole.CUSTOMER -> null
      UserRole.RIDER -> null
      UserRole.OWNER -> null
    }
    val passwordError = Validators.validatePassword(current.password)

    if (idError != null || secondaryError != null || passwordError != null) {
      _uiState.update {
        it.copy(
          identifierErrorRes = idError,
          secondaryCodeErrorRes = secondaryError,
          passwordErrorRes = passwordError,
          notice = null,
        )
      }
      return
    }

    onValidatedBeforeSignIn?.invoke()
    _uiState.update { it.copy(isSubmitting = true, notice = null) }
    viewModelScope.launch {
      val rawIdentifier = current.identifier.trim()
      val pass = current.password
      try {
        when (role) {
          UserRole.OWNER -> {
            requireFirebaseAuthRepository().signInWithEmailAndPassword(rawIdentifier.lowercase(), pass)
            // Keep isSubmitting = true while AuthViewModel hydrates profile & navigates;
            // screen clears it if an authErrorMessage arrives.
          }

          UserRole.RIDER -> {
            val email = when {
              Patterns.EMAIL_ADDRESS.matcher(rawIdentifier).matches() -> rawIdentifier.lowercase()
              PhoneNormalizer.isValidPhone(rawIdentifier) -> resolveRiderEmail(rawIdentifier)
              else -> throw IllegalArgumentException("Please sign in using your registered rider email address or phone number.")
            }
            requireFirebaseAuthRepository().signInWithEmailAndPassword(email, pass)
            // Keep isSubmitting = true while AuthViewModel hydrates profile & navigates.
          }

          UserRole.CUSTOMER -> {
            if (!Patterns.EMAIL_ADDRESS.matcher(rawIdentifier).matches()) {
              _uiState.update {
                it.copy(
                  isSubmitting = false,
                  notice = AuthNotice(
                    kind = AuthNoticeKind.INFO,
                    rawTitle = "Use Email or Google",
                    rawMessage = "Please enter your registered email address with password, or tap 'Continue with Google' to sign in.",
                  ),
                )
              }
              return@launch
            }
            requireFirebaseAuthRepository().signInWithEmailAndPassword(rawIdentifier.lowercase(), pass)
          }
        }
      } catch (e: Exception) {
        if (e is CancellationException) throw e
        _uiState.update {
          it.copy(
            isSubmitting = false,
            notice = AuthNotice(
              kind = AuthNoticeKind.ERROR,
              rawTitle = "Sign In Failed",
              rawMessage = mapSignInErrorMessage(e, role),
            ),
          )
        }
      }
    }
  }

  class Factory(
    private val role: UserRole,
    private val appContext: Context? = null,
    private val authRepository: AuthRepository = PlaceholderAuthRepository(),
    private val firebaseAuthRepository: FirebaseAuthRepository? = null,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(LoginViewModel::class.java)) {
        "Unknown ViewModel class: ${modelClass.name}"
      }
      val fbRepo = firebaseAuthRepository
      val resolver: (suspend (String) -> String)? = if (appContext != null) {
        { phoneRaw ->
          val repo = fbRepo ?: FirebaseAuthRepository()
          val db = FirebaseProvider.firestore(appContext)
          repo.resolveRiderEmailByPhone(phoneRaw, db)
        }
      } else {
        null
      }
      return LoginViewModel(
        role = role,
        authRepository = authRepository,
        firebaseAuthRepository = fbRepo,
        riderEmailResolver = resolver,
      ) as T
    }
  }
}
