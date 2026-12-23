package com.example.models

/**
 * Pure, fail-closed role-resolution policy shared across auth/user/admin repositories.
 *
 * Security invariants:
 * - Never grants Owner or Admin privileges from a client email alone or an unbacked `users/{uid}` doc.
 * - Authoritative Owner/Admin access requires a server-verified `admins/{uid}` record with
 *   `accountStatus == "active"` (enforced on Firestore servers by `firestore.rules`).
 * - Primary-owner bootstrap eligibility only triggers a server-enforced `admins/{uid}` write attempt
 *   for the designated UID/email pair or the verified designated owner email; privilege is granted
 *   only after Firestore persists and returns the `admins/{uid}` record.
 */
object RoleResolutionPolicy {
  const val TRUSTED_PRIMARY_OWNER_UID = "hehm15loIYfBhil4tOHVp8fCj4R2"
  const val TRUSTED_PRIMARY_OWNER_EMAIL = "hunainhaider811@gmail.com"
  const val LEGACY_BOOTSTRAP_OWNER_EMAIL = "officeworks3244@gmail.com"

  val FULL_OWNER_PERMISSIONS: Map<String, Boolean> = mapOf(
    "customers" to true,
    "riders" to true,
    "orders" to true,
    "deliveries" to true,
    "stock" to true,
    "payments" to true,
    "reports" to true,
    "complaints" to true,
    "notifications" to true,
  )

  fun isPrimaryOwnerBootstrapCandidate(
    uid: String,
    email: String?,
    isEmailVerified: Boolean,
  ): Boolean {
    val cleanEmail = email?.trim().orEmpty()
    if (cleanEmail.isBlank()) return false
    val matchesDesignatedUid =
      uid == TRUSTED_PRIMARY_OWNER_UID && cleanEmail.equals(TRUSTED_PRIMARY_OWNER_EMAIL, ignoreCase = true)
    val matchesVerifiedPrimaryOwnerEmail =
      isEmailVerified && cleanEmail.equals(TRUSTED_PRIMARY_OWNER_EMAIL, ignoreCase = true)
    val matchesVerifiedLegacyBootstrap =
      isEmailVerified && cleanEmail.equals(LEGACY_BOOTSTRAP_OWNER_EMAIL, ignoreCase = true)
    return matchesDesignatedUid || matchesVerifiedPrimaryOwnerEmail || matchesVerifiedLegacyBootstrap
  }

  sealed interface AdminAuthorization {
    data object None : AdminAuthorization
    data class Active(val role: String) : AdminAuthorization
    data object DeniedDeactivated : AdminAuthorization
  }

  fun evaluateAdminRecord(adminDoc: AdminProfileDoc?): AdminAuthorization {
    if (adminDoc == null) return AdminAuthorization.None
    if (!adminDoc.accountStatus.equals("active", ignoreCase = true)) {
      return AdminAuthorization.DeniedDeactivated
    }
    val role = adminDoc.role.trim().lowercase()
    return if (role == "owner" || role == "admin") {
      AdminAuthorization.Active(role)
    } else {
      AdminAuthorization.DeniedDeactivated
    }
  }

  /**
   * Resolves the effective `users/{uid}.role` string:
   * - Active `admins/{uid}` overrides any stale `users/{uid}` role (e.g. repairs `"customer"` -> `"owner"`).
   * - Without a verified `admins/{uid}` role, `"owner"` / `"admin"` in `users/{uid}` fail closed to `"customer"`.
   * - `"rider"` and `"customer"` in `users/{uid}` are preserved.
   */
  fun resolveEffectiveUserRole(
    existingUserRole: String?,
    verifiedAdminRole: String?,
  ): String {
    val normalizedAdmin = verifiedAdminRole?.trim()?.lowercase()
      ?.takeIf { it == "owner" || it == "admin" }
    if (normalizedAdmin != null) {
      return normalizedAdmin
    }
    return when (existingUserRole?.trim()?.lowercase()) {
      "rider" -> "rider"
      else -> "customer"
    }
  }

  enum class LoginDenialReason {
    ACCOUNT_DEACTIVATED,
    ADMIN_PORTAL_CUSTOMER_DENIED,
    ADMIN_PORTAL_RIDER_DENIED,
    RIDER_PORTAL_CUSTOMER_DENIED,
    RIDER_PORTAL_ADMIN_DENIED,
    CUSTOMER_PORTAL_ADMIN_DENIED,
    CUSTOMER_PORTAL_RIDER_DENIED,
    CUSTOMER_REGISTER_ADMIN_DENIED,
    CUSTOMER_REGISTER_RIDER_DENIED,
  }

  sealed interface LoginAccessDecision {
    data object Allowed : LoginAccessDecision
    data class Denied(val reason: LoginDenialReason) : LoginAccessDecision
  }

  /**
   * Strictly verifies that the authenticated account's trusted role and active status match
   * the login portal the user selected. Never trusts the login screen's role to grant access.
   */
  fun validatePortalAccess(
    expectedPortalRole: UserRole,
    actualRole: AccountRole,
    accountStatus: String?,
    isRegistration: Boolean = false,
  ): LoginAccessDecision {
    val normalizedStatus = accountStatus?.trim()?.lowercase().orEmpty()
    if (normalizedStatus != "active") {
      return LoginAccessDecision.Denied(LoginDenialReason.ACCOUNT_DEACTIVATED)
    }

    return when (expectedPortalRole) {
      UserRole.OWNER -> when (actualRole) {
        AccountRole.OWNER, AccountRole.ADMIN -> LoginAccessDecision.Allowed
        AccountRole.RIDER -> LoginAccessDecision.Denied(LoginDenialReason.ADMIN_PORTAL_RIDER_DENIED)
        AccountRole.CUSTOMER -> LoginAccessDecision.Denied(LoginDenialReason.ADMIN_PORTAL_CUSTOMER_DENIED)
      }
      UserRole.RIDER -> when (actualRole) {
        AccountRole.RIDER -> LoginAccessDecision.Allowed
        AccountRole.OWNER, AccountRole.ADMIN -> LoginAccessDecision.Denied(LoginDenialReason.RIDER_PORTAL_ADMIN_DENIED)
        AccountRole.CUSTOMER -> LoginAccessDecision.Denied(LoginDenialReason.RIDER_PORTAL_CUSTOMER_DENIED)
      }
      UserRole.CUSTOMER -> when (actualRole) {
        AccountRole.CUSTOMER -> LoginAccessDecision.Allowed
        AccountRole.OWNER, AccountRole.ADMIN -> LoginAccessDecision.Denied(
          if (isRegistration) LoginDenialReason.CUSTOMER_REGISTER_ADMIN_DENIED
          else LoginDenialReason.CUSTOMER_PORTAL_ADMIN_DENIED,
        )
        AccountRole.RIDER -> LoginAccessDecision.Denied(
          if (isRegistration) LoginDenialReason.CUSTOMER_REGISTER_RIDER_DENIED
          else LoginDenialReason.CUSTOMER_PORTAL_RIDER_DENIED,
        )
      }
    }
  }

  fun isCustomerProfileAllowedForRole(actualRole: AccountRole): Boolean =
    actualRole == AccountRole.CUSTOMER
}
