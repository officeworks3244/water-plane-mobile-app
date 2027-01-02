package com.example.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.firebase.FirebaseProvider
import com.example.firebase.FirestoreNotificationTokenService
import com.example.firebase.NotificationTokenService
import com.example.localization.AppLanguageState
import com.example.models.AccountRole
import com.example.models.CustomerRegistrationDraft
import com.example.models.RoleResolutionPolicy
import com.example.models.UserDocument
import com.example.models.UserRole
import com.example.repositories.AdminManagementRepository
import com.example.repositories.FirebaseAuthRepository
import com.example.repositories.FirestoreAdminManagementRepository
import com.example.repositories.FirestoreCustomerProfileRepository
import com.example.repositories.GoogleSignInOutcome
import com.example.repositories.UserRepository
import com.example.utils.PhoneNormalizer
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AuthSessionState {
  data object Loading : AuthSessionState
  data object SignedOut : AuthSessionState
  data class SignedIn(
    val user: FirebaseUser,
    val profile: UserDocument,
    val needsCustomerProfileCompletion: Boolean = false,
  ) : AuthSessionState
}

data class AuthUiState(
  val sessionState: AuthSessionState = AuthSessionState.Loading,
  val isAuthenticating: Boolean = false,
  val registrationDraft: CustomerRegistrationDraft = CustomerRegistrationDraft(),
  val errorMessage: String? = null,
  val infoMessage: String? = null,
)

class AuthViewModel(
  private val authRepository: FirebaseAuthRepository,
  private val userRepository: UserRepository,
  private val customerProfileRepository: FirestoreCustomerProfileRepository,
  private val adminManagementRepository: AdminManagementRepository? = null,
  private val notificationTokenService: NotificationTokenService? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(AuthUiState())
  val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

  private var autoSignInAttempted = false
  @Volatile
  private var pendingPortalRole: UserRole? = null
  @Volatile
  private var pendingIsRegistration: Boolean = false
  @Volatile
  private var activeInteractiveSignIn: Boolean = false
  private var fcmSyncJob: Job? = null

  init {
    viewModelScope.launch {
      authRepository.observeAuthState().collect { firebaseUser ->
        if (firebaseUser == null) {
          _uiState.update {
            it.copy(
              sessionState = AuthSessionState.SignedOut,
              isAuthenticating = false,
            )
          }
        } else if (!activeInteractiveSignIn) {
          val expectedPortal = pendingPortalRole
          val isReg = pendingIsRegistration
          pendingPortalRole = null
          pendingIsRegistration = false
          hydrateUserSession(
            user = firebaseUser,
            expectedPortalRole = expectedPortal,
            isRegistration = isReg,
          )
        }
      }
    }
  }

  /**
   * Records which login screen (Admin / Rider / Customer) initiated an email/password sign-in
   * so the auth listener strictly enforces the account's trusted role after authentication.
   */
  fun setPendingLoginPortal(role: UserRole, isRegistration: Boolean = false) {
    pendingPortalRole = role
    pendingIsRegistration = isRegistration
    _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
  }

  fun clearPendingLoginPortal() {
    pendingPortalRole = null
    pendingIsRegistration = false
  }

  fun saveRegistrationDraft(draft: CustomerRegistrationDraft) {
    _uiState.update { it.copy(registrationDraft = draft) }
  }

  fun clearRegistrationDraft() {
    _uiState.update { it.copy(registrationDraft = CustomerRegistrationDraft()) }
  }

  fun attemptStartupAutoSignIn(context: Context) {
    if (autoSignInAttempted || authRepository.currentUser != null) return
    autoSignInAttempted = true
    viewModelScope.launch {
      try {
        when (val outcome = authRepository.attemptSilentGoogleSignIn(context)) {
          is GoogleSignInOutcome.Success -> hydrateUserSession(outcome.user)
          is GoogleSignInOutcome.Cancelled, is GoogleSignInOutcome.Error -> {
            _uiState.update { it.copy(sessionState = AuthSessionState.SignedOut) }
          }
        }
      } catch (e: CancellationException) {
        throw e
      }
    }
  }

  fun signInWithGoogle(
    context: Context,
    preferredName: String? = null,
    expectedRole: UserRole? = null,
    isRegistration: Boolean = false,
  ) {
    if (_uiState.value.isAuthenticating) return
    activeInteractiveSignIn = true
    pendingPortalRole = expectedRole
    pendingIsRegistration = isRegistration
    _uiState.update { it.copy(isAuthenticating = true, errorMessage = null, infoMessage = null) }
    viewModelScope.launch {
      try {
        when (val outcome = authRepository.signInWithGoogleInteractive(context)) {
          is GoogleSignInOutcome.Success -> {
            pendingPortalRole = null
            pendingIsRegistration = false
            hydrateUserSession(
              user = outcome.user,
              preferredName = preferredName,
              expectedPortalRole = expectedRole,
              isRegistration = isRegistration,
            )
          }
          GoogleSignInOutcome.Cancelled -> {
            pendingPortalRole = null
            pendingIsRegistration = false
            _uiState.update {
              it.copy(
                isAuthenticating = false,
                infoMessage = AppLanguageState.currentStrings.authSignInCancelled,
              )
            }
          }
          is GoogleSignInOutcome.Error -> {
            pendingPortalRole = null
            pendingIsRegistration = false
            _uiState.update {
              it.copy(
                isAuthenticating = false,
                errorMessage = outcome.message,
              )
            }
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        pendingPortalRole = null
        pendingIsRegistration = false
        _uiState.update {
          it.copy(
            isAuthenticating = false,
            errorMessage = e.localizedMessage ?: AppLanguageState.currentStrings.authUnableSignIn,
          )
        }
      } finally {
        activeInteractiveSignIn = false
      }
    }
  }

  fun registerCustomerWithEmailPassword(draft: CustomerRegistrationDraft, password: String) {
    if (_uiState.value.isAuthenticating) return
    activeInteractiveSignIn = true
    pendingPortalRole = UserRole.CUSTOMER
    pendingIsRegistration = true
    _uiState.update { it.copy(isAuthenticating = true, errorMessage = null, infoMessage = null) }
    viewModelScope.launch {
      try {
        val user = authRepository.createCustomerWithEmailAndPassword(draft.email, password)
        pendingPortalRole = null
        pendingIsRegistration = false
        saveRegistrationDraft(draft)
        hydrateUserSession(
          user = user,
          preferredName = draft.fullName,
          expectedPortalRole = UserRole.CUSTOMER,
          isRegistration = true,
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        pendingPortalRole = null
        pendingIsRegistration = false
        _uiState.update {
          it.copy(
            isAuthenticating = false,
            errorMessage = e.localizedMessage ?: "Customer registration failed. Please try again.",
          )
        }
      } finally {
        activeInteractiveSignIn = false
      }
    }
  }

  /**
   * Resolves authoritative Owner/Admin authorization from `admins/{uid}` first, repairs/syncs
   * `users/{uid}`, enforces strict login-portal role access, safely removes any stray Customer
   * profile belonging to the verified Primary Owner, and checks `customers/{uid}` ONLY for
   * legitimate Customer accounts.
   */
  private suspend fun hydrateUserSession(
    user: FirebaseUser,
    preferredName: String? = null,
    expectedPortalRole: UserRole? = null,
    isRegistration: Boolean = false,
  ) {
    var verifiedAdminRole: String? = null
    if (adminManagementRepository != null) {
      val adminResult = adminManagementRepository.ensurePrimaryOwnerRecord(user)
      if (adminResult.isFailure) {
        val error = adminResult.exceptionOrNull() ?: IllegalStateException("Admin authorization check failed.")
        // A temporary Firestore/network failure must not revoke the persisted Firebase session.
        // Keep the app in its resolving state; Firebase Auth will retain and refresh its token.
        _uiState.update {
          it.copy(
            sessionState = AuthSessionState.Loading,
            isAuthenticating = false,
            errorMessage = formatFirestoreAuthError(error),
          )
        }
        return
      }
      when (val adminAuth = RoleResolutionPolicy.evaluateAdminRecord(adminResult.getOrNull())) {
        RoleResolutionPolicy.AdminAuthorization.None -> Unit
        RoleResolutionPolicy.AdminAuthorization.DeniedDeactivated -> {
          authRepository.signOut(null)
          _uiState.update {
            it.copy(
              sessionState = AuthSessionState.SignedOut,
              isAuthenticating = false,
              errorMessage = AppLanguageState.currentStrings.authAccountDeactivated,
            )
          }
          return
        }
        is RoleResolutionPolicy.AdminAuthorization.Active -> {
          verifiedAdminRole = adminAuth.role
        }
      }
    }

    val shouldCreateMissingUser =
      expectedPortalRole == null || expectedPortalRole == UserRole.CUSTOMER || verifiedAdminRole != null
    val result = userRepository.ensureUserDocument(
      user = user,
      preferredName = preferredName,
      verifiedAdminRole = verifiedAdminRole,
      createIfMissing = shouldCreateMissingUser,
    )
    result.onSuccess { userDoc ->
      val actualRole = AccountRole.fromWire(userDoc.role)

      if (expectedPortalRole != null) {
        val decision = RoleResolutionPolicy.validatePortalAccess(
          expectedPortalRole = expectedPortalRole,
          actualRole = actualRole,
          accountStatus = userDoc.accountStatus,
          isRegistration = isRegistration,
        )
        if (decision is RoleResolutionPolicy.LoginAccessDecision.Denied) {
          authRepository.signOut(null)
          _uiState.update {
            it.copy(
              sessionState = AuthSessionState.SignedOut,
              isAuthenticating = false,
              errorMessage = localizedDenialMessage(decision.reason),
            )
          }
          return
        }
      } else if (!userDoc.accountStatus.equals("active", ignoreCase = true)) {
        authRepository.signOut(null)
        _uiState.update {
          it.copy(
            sessionState = AuthSessionState.SignedOut,
            isAuthenticating = false,
            errorMessage = AppLanguageState.currentStrings.authAccountDeactivated,
          )
        }
        return
      }

      if (verifiedAdminRole == "owner" && actualRole == AccountRole.OWNER) {
        // Safely remove any erroneous self-profile in customers/{ownerUid} without touching other accounts.
        runCatching { customerProfileRepository.deleteCustomerProfileIfOwner(user.uid) }
      }

      if (RoleResolutionPolicy.isCustomerProfileAllowedForRole(actualRole)) {
        val profileCheck = customerProfileRepository.getCustomerProfileOnce(user.uid)
        profileCheck.onSuccess { customerDoc ->
          scheduleFcmTokenSync(userDoc.uid, userDoc.role)
          val isProfileIncomplete = customerDoc == null ||
            !PhoneNormalizer.isValidPhone(customerDoc.phone) ||
            customerDoc.address.isNullOrBlank() ||
            customerDoc.address.trim().length < 5
          _uiState.update {
            it.copy(
              sessionState = AuthSessionState.SignedIn(
                user = user,
                profile = userDoc,
                needsCustomerProfileCompletion = isProfileIncomplete,
              ),
              isAuthenticating = false,
              errorMessage = null,
              infoMessage = null,
            )
          }
        }.onFailure { error ->
          val isTransient = isTransientFirestoreError(error) && authRepository.currentUser != null
          _uiState.update {
            it.copy(
              sessionState = if (isTransient) AuthSessionState.Loading else AuthSessionState.SignedOut,
              isAuthenticating = false,
              errorMessage = formatFirestoreAuthError(error),
            )
          }
        }
      } else {
        scheduleFcmTokenSync(userDoc.uid, userDoc.role)
        _uiState.update {
          it.copy(
            sessionState = AuthSessionState.SignedIn(
              user = user,
              profile = userDoc,
              needsCustomerProfileCompletion = false,
            ),
            isAuthenticating = false,
            errorMessage = null,
            infoMessage = null,
          )
        }
      }
    }.onFailure { error ->
      val isTransient = isTransientFirestoreError(error) && authRepository.currentUser != null
      _uiState.update {
        it.copy(
          sessionState = if (isTransient) AuthSessionState.Loading else AuthSessionState.SignedOut,
          isAuthenticating = false,
          errorMessage = formatFirestoreAuthError(error),
        )
      }
    }
  }

  private fun localizedDenialMessage(reason: RoleResolutionPolicy.LoginDenialReason): String {
    val strings = AppLanguageState.currentStrings
    return when (reason) {
      RoleResolutionPolicy.LoginDenialReason.ACCOUNT_DEACTIVATED -> strings.authAccountDeactivated
      RoleResolutionPolicy.LoginDenialReason.ADMIN_PORTAL_CUSTOMER_DENIED -> strings.authAdminPortalCustomerDenied
      RoleResolutionPolicy.LoginDenialReason.ADMIN_PORTAL_RIDER_DENIED -> strings.authAdminPortalRiderDenied
      RoleResolutionPolicy.LoginDenialReason.RIDER_PORTAL_CUSTOMER_DENIED -> strings.authRiderPortalCustomerDenied
      RoleResolutionPolicy.LoginDenialReason.RIDER_PORTAL_ADMIN_DENIED -> strings.authRiderPortalAdminDenied
      RoleResolutionPolicy.LoginDenialReason.CUSTOMER_PORTAL_ADMIN_DENIED -> strings.authCustomerPortalAdminDenied
      RoleResolutionPolicy.LoginDenialReason.CUSTOMER_PORTAL_RIDER_DENIED -> strings.authCustomerPortalRiderDenied
      RoleResolutionPolicy.LoginDenialReason.CUSTOMER_REGISTER_ADMIN_DENIED -> strings.authCustomerRegisterAdminDenied
      RoleResolutionPolicy.LoginDenialReason.CUSTOMER_REGISTER_RIDER_DENIED -> strings.authCustomerRegisterRiderDenied
    }
  }

  /**
   * Marks the signed-in customer's profile complete after Firestore confirms creation.
   */
  fun markCustomerProfileCompleted(updatedFullName: String? = null) {
    _uiState.update { state ->
      val current = state.sessionState as? AuthSessionState.SignedIn ?: return@update state
      val nextProfile = if (!updatedFullName.isNullOrBlank()) {
        current.profile.copy(fullName = updatedFullName.trim())
      } else {
        current.profile
      }
      state.copy(
        sessionState = current.copy(
          profile = nextProfile,
          needsCustomerProfileCompletion = false,
        ),
        registrationDraft = CustomerRegistrationDraft(),
        errorMessage = null,
        infoMessage = null,
      )
    }
  }

  /**
   * Re-syncs the current authenticated user's FCM token (e.g. after granting notification permission
   * or returning from App Notification Settings). Never runs while signed out.
   */
  fun syncNotificationToken() {
    val current = _uiState.value.sessionState as? AuthSessionState.SignedIn ?: return
    scheduleFcmTokenSync(current.profile.uid, current.profile.role)
  }

  private fun scheduleFcmTokenSync(uid: String, verifiedRole: String) {
    val svc = notificationTokenService ?: return
    val cleanUid = uid.trim()
    if (cleanUid.isEmpty()) return
    fcmSyncJob?.cancel()
    fcmSyncJob = viewModelScope.launch {
      val backoffs = longArrayOf(0L, 1_500L, 4_000L)
      for (waitMs in backoffs) {
        if (waitMs > 0L) delay(waitMs)
        val result = runCatching { svc.syncCurrentFcmToken(cleanUid, verifiedRole) }
          .getOrElse {
            if (it is CancellationException) throw it
            Result.failure(it)
          }
        if (result.isSuccess) return@launch
      }
    }
  }

  fun signOut(context: Context, onComplete: () -> Unit = {}) {
    fcmSyncJob?.cancel()
    fcmSyncJob = null
    viewModelScope.launch {
      val currentUid = authRepository.currentUser?.uid
      if (!currentUid.isNullOrBlank()) {
        runCatching { notificationTokenService?.clearDeviceToken(currentUid) }
      }
      com.example.firebase.FirestoreNotificationTokenService.clearLocalNotificationState(context)
      authRepository.signOut(context)
      _uiState.update {
        AuthUiState(sessionState = AuthSessionState.SignedOut)
      }
      onComplete()
    }
  }

  fun clearMessages() {
    _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
  }

  private fun isTransientFirestoreError(error: Throwable): Boolean {
    val fsErr = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    return when (fsErr?.code) {
      FirebaseFirestoreException.Code.PERMISSION_DENIED,
      FirebaseFirestoreException.Code.UNAUTHENTICATED,
      -> false
      FirebaseFirestoreException.Code.UNAVAILABLE,
      FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
      FirebaseFirestoreException.Code.ABORTED,
      FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED,
      FirebaseFirestoreException.Code.INTERNAL,
      FirebaseFirestoreException.Code.UNKNOWN,
      -> true
      else -> error is java.io.IOException || fsErr == null
    }
  }

  private fun formatFirestoreAuthError(error: Throwable): String {
    val fsErr = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    return when (fsErr?.code) {
      FirebaseFirestoreException.Code.PERMISSION_DENIED ->
        "Account access was denied. Please contact support."
      FirebaseFirestoreException.Code.UNAVAILABLE ->
        "Unable to connect. Check your internet connection and try again."
      else -> "Signed in, but could not load your profile. Please try again."
    }
  }

  class Factory(private val appContext: Context) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      val db = FirebaseProvider.firestore(appContext)
      val auth = FirebaseProvider.auth()
      return AuthViewModel(
        authRepository = FirebaseAuthRepository(auth),
        userRepository = UserRepository(db, auth),
        customerProfileRepository = FirestoreCustomerProfileRepository(db, auth),
        adminManagementRepository = FirestoreAdminManagementRepository(appContext, db, auth),
        notificationTokenService = FirestoreNotificationTokenService(appContext, db, auth),
      ) as T
    }
  }
}
