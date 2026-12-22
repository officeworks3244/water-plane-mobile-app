package com.example.repositories

import com.example.R
import com.example.models.AuthNotice
import com.example.models.AuthNoticeKind
import com.example.models.RoleCatalogItem
import com.example.models.UserRole
import com.example.data.RoleCatalogDataSource
import kotlinx.coroutines.delay

interface RoleRepository {
  fun getAvailableRoles(): List<RoleCatalogItem>
}

class DefaultRoleRepository(
  private val dataSource: RoleCatalogDataSource = RoleCatalogDataSource(),
) : RoleRepository {
  override fun getAvailableRoles(): List<RoleCatalogItem> = dataSource.getRoles()
}

sealed interface AuthSubmissionOutcome {
  data class PendingBackendIntegration(val notice: AuthNotice) : AuthSubmissionOutcome
}

interface AuthRepository {
  suspend fun submitSignInPlaceholder(
    role: UserRole,
    identifier: String,
    secondaryCode: String,
    rememberDevice: Boolean,
  ): AuthSubmissionOutcome
}

/**
 * Phase 01 placeholder repository.
 * Intentionally does NOT perform fake successful login or create any authenticated session.
 */
class PlaceholderAuthRepository : AuthRepository {
  override suspend fun submitSignInPlaceholder(
    role: UserRole,
    identifier: String,
    secondaryCode: String,
    rememberDevice: Boolean,
  ): AuthSubmissionOutcome {
    delay(450L)
    return AuthSubmissionOutcome.PendingBackendIntegration(
      notice = AuthNotice(
        kind = AuthNoticeKind.PENDING_INTEGRATION,
        titleRes = R.string.auth_phase_notice_title,
        messageRes = R.string.auth_validation_success_placeholder,
      ),
    )
  }
}
