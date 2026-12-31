package com.example.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.components.AquaPasswordField
import com.example.components.AquaTextField
import com.example.localization.localizedString
import com.example.models.UserRole
import com.example.ui.theme.AquaFlowTheme
import com.example.ui.theme.AquaFlowThemeTokens
import com.example.viewmodels.LoginViewModel

@Composable
fun RiderLoginScreen(
  onBack: () -> Unit,
  onSwitchRole: () -> Unit,
  modifier: Modifier = Modifier,
  onGoogleSignIn: (() -> Unit)? = null,
  onBeforeEmailSignIn: (() -> Unit)? = null,
  onLogoSecretTap: (() -> Unit)? = null,
  isGoogleSignInLoading: Boolean = false,
  isHydratingSession: Boolean = false,
  authErrorMessage: String? = null,
  viewModel: LoginViewModel = viewModel(
    factory = LoginViewModel.Factory(
      role = UserRole.RIDER,
      appContext = LocalContext.current.applicationContext,
    ),
  ),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = AquaFlowThemeTokens.extended
  val focusManager = LocalFocusManager.current

  LaunchedEffect(authErrorMessage) {
    if (!authErrorMessage.isNullOrBlank()) {
      viewModel.clearSubmitting()
    }
  }

  LoginScreenScaffold(
    roleBadge = localizedString(R.string.role_rider_badge),
    title = localizedString(R.string.rider_login_title),
    subtitle = localizedString(R.string.rider_login_subtitle),
    ctaLabel = localizedString(R.string.rider_sign_in_cta),
    roleIcon = Icons.Outlined.DeliveryDining,
    accentColor = extended.riderAccent,
    accentContainer = extended.riderContainer,
    rememberDevice = uiState.rememberDevice,
    isSubmitting = uiState.isSubmitting,
    notice = uiState.notice,
    onBack = onBack,
    onSwitchRole = onSwitchRole,
    onRememberDeviceChange = viewModel::onRememberDeviceChange,
    onForgotPassword = viewModel::onForgotPasswordClick,
    onDismissNotice = viewModel::onDismissNotice,
    onSubmit = {
      focusManager.clearFocus()
      viewModel.onSubmit(onValidatedBeforeSignIn = onBeforeEmailSignIn)
    },
    onGoogleSignIn = null, // Riders must strictly sign in with Admin-issued credentials only
    onLogoSecretTap = onLogoSecretTap,
    isGoogleSignInLoading = false,
    showLogoLoader = uiState.isSubmitting || isHydratingSession,
    showAuthInfoBanner = false,
    authErrorMessage = authErrorMessage,
    modifier = modifier,
    footerContent = {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
      ) {
        Text(
          text = localizedString(R.string.rider_help_text),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
      }
    },
  ) {
    AquaTextField(
      label = localizedString(R.string.rider_id_label),
      value = uiState.identifier,
      onValueChange = viewModel::onIdentifierChange,
      placeholder = localizedString(R.string.rider_id_placeholder),
      leadingIcon = Icons.Outlined.PersonOutline,
      errorText = uiState.identifierErrorRes?.let { stringResource(it) },
      keyboardType = KeyboardType.Email,
      imeAction = ImeAction.Next,
      accentColor = extended.riderAccent,
      testTag = "rider_identifier_input",
    )

    Spacer(modifier = Modifier.height(16.dp))

    AquaPasswordField(
      label = localizedString(R.string.auth_password_label),
      value = uiState.password,
      onValueChange = viewModel::onPasswordChange,
      placeholder = localizedString(R.string.auth_password_placeholder),
      passwordVisible = uiState.passwordVisible,
      onToggleVisibility = viewModel::onTogglePasswordVisibility,
      errorText = uiState.passwordErrorRes?.let { stringResource(it) },
      imeAction = ImeAction.Done,
      keyboardActions = KeyboardActions(
        onDone = {
          focusManager.clearFocus()
          viewModel.onSubmit(onValidatedBeforeSignIn = onBeforeEmailSignIn)
        },
      ),
      accentColor = extended.riderAccent,
      testTag = "rider_password_input",
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun RiderLoginPreview() {
  AquaFlowTheme {
    RiderLoginScreen(onBack = {}, onSwitchRole = {})
  }
}
