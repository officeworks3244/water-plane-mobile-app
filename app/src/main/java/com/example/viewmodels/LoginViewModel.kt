package com.example.viewmodels

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.models.AuthNotice
import com.example.models.AuthNoticeKind
import com.example.models.LoginFormState
import com.example.models.UserRole
import com.example.repositories.AuthRepository
import com.example.repositories.AuthSubmissionOutcome
import com.example.repositories.FirebaseAuthRepository
import com.example.repositories.PlaceholderAuthRepository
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
) : ViewModel() {

  companion object {
    internal fun mapSignInErrorMessage(error: Throwable): String {
      if (error is FirebaseNetworkException) {
        return "Network connection error. Please check your internet connection."
      }
      val authCode = (error as? FirebaseAuthException)?.errorCode.orEmpty()
      val raw = error.message.orEmpty()
      return when {
        authCode == "ERROR_USER_NOT_FOUND" ||
          raw.contains("no user record", ignoreCase = true) ||
          raw.contains("user-not-found", ignoreCase = true) ->
          "No account found with this email. Please check your credentials or contact the owner."

        authCode == "ERROR_INVALID_CREDENTIAL" ||
          authCode == "ERROR_WRONG_PASSWORD" ||
          raw.contains("wrong-password", ignoreCase = true) ||
          raw.contains("invalid-credential", ignoreCase = true) ||
          raw.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
          raw.contains("incorrect, malformed", ignoreCase = true) ||
          raw.contains("malformed or has expired", ignoreCase = true) ->
          "Invalid email or password. Verify your password, tap 'Forgot password?' to reset or set a password, or use 'Sign in with Google' if this account uses Google Sign-In."

        authCode == "ERROR_INVALID_EMAIL" ||
          raw.contains("invalid-email", ignoreCase = true) ->
          "Please enter a valid email address."

        authCode == "ERROR_USER_DISABLED" ||
          raw.contains("user-disabled", ignoreCase = true) ->
          "This admin account has been deactivated. Please contact the administrator."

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

  fun onForgotPasswordClick() {
    val email = _uiState.value.identifier.trim()
    if (role == UserRole.OWNER) {
      if (email.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
        _uiState.update {
          it.copy(
            identifierErrorRes = R.string.err_owner_email_required,
            notice = AuthNotice(
              kind = AuthNoticeKind.WARNING,
              rawTitle = "Password Reset",
              rawMessage = "Please enter your registered admin email address above first.",
            ),
          )
        }
        return
      }

      _uiState.update { it.copy(isSubmitting = true, notice = null) }
      viewModelScope.launch {
        try {
          requireFirebaseAuthRepository().sendPasswordResetEmail(email)
          _uiState.update {
            it.copy(
              isSubmitting = false,
              notice = AuthNotice(
                kind = AuthNoticeKind.SUCCESS,
                rawTitle = "Password Reset Sent",
                rawMessage = "Password reset instructions have been sent to $email. Please check your inbox.",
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

  fun onSubmit() {
    val current = _uiState.value
    if (current.isSubmitting) return

    val idError = when (role) {
      UserRole.CUSTOMER -> Validators.validateCustomerIdentifier(current.identifier)
      UserRole.RIDER -> Validators.validateRiderIdentifier(current.identifier)
      UserRole.OWNER -> Validators.validateOwnerEmail(current.identifier)
    }
    val secondaryError = when (role) {
      UserRole.CUSTOMER -> null
      UserRole.RIDER -> Validators.validatePlantCode(current.secondaryCode, required = false)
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

    _uiState.update { it.copy(isSubmitting = true, notice = null) }
    viewModelScope.launch {
      if (role == UserRole.OWNER) {
        try {
          val email = current.identifier.trim()
          val pass = current.password
          requireFirebaseAuthRepository().signInWithEmailAndPassword(email, pass)
          _uiState.update { it.copy(isSubmitting = false) }
        } catch (e: Exception) {
          if (e is CancellationException) throw e
          _uiState.update {
            it.copy(
              isSubmitting = false,
              notice = AuthNotice(
                kind = AuthNoticeKind.ERROR,
                rawTitle = "Sign In Failed",
                rawMessage = mapSignInErrorMessage(e),
              ),
            )
          }
        }
      } else {
        when (
          val outcome = authRepository.submitSignInPlaceholder(
            role = role,
            identifier = current.identifier.trim(),
            secondaryCode = current.secondaryCode.trim(),
            rememberDevice = current.rememberDevice,
          )
        ) {
          is AuthSubmissionOutcome.PendingBackendIntegration -> {
            _uiState.update {
              it.copy(isSubmitting = false, notice = outcome.notice)
            }
          }
        }
      }
    }
  }

  class Factory(
    private val role: UserRole,
    private val authRepository: AuthRepository = PlaceholderAuthRepository(),
    private val firebaseAuthRepository: FirebaseAuthRepository? = null,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(LoginViewModel::class.java)) {
        "Unknown ViewModel class: ${modelClass.name}"
      }
      return LoginViewModel(
        role = role,
        authRepository = authRepository,
        firebaseAuthRepository = firebaseAuthRepository,
      ) as T
    }
  }
}
