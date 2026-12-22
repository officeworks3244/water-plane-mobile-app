package com.example.models

import androidx.annotation.StringRes

sealed interface UiState<out T> {
  data object Idle : UiState<Nothing>
  data object Loading : UiState<Nothing>
  data object Empty : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(@StringRes val messageRes: Int? = null, val message: String? = null) :
    UiState<Nothing>
}

enum class AuthNoticeKind {
  INFO,
  PENDING_INTEGRATION,
  WARNING,
  ERROR,
  SUCCESS,
}

data class AuthNotice(
  val kind: AuthNoticeKind,
  @StringRes val titleRes: Int? = null,
  @StringRes val messageRes: Int? = null,
  val rawTitle: String? = null,
  val rawMessage: String? = null,
)

data class LoginFormState(
  val role: UserRole,
  val identifier: String = "",
  val secondaryCode: String = "",
  val password: String = "",
  val passwordVisible: Boolean = false,
  val rememberDevice: Boolean = false,
  @StringRes val identifierErrorRes: Int? = null,
  @StringRes val secondaryCodeErrorRes: Int? = null,
  @StringRes val passwordErrorRes: Int? = null,
  val isSubmitting: Boolean = false,
  val notice: AuthNotice? = null,
)
