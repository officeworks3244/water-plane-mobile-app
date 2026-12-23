package com.example.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.example.models.UserRole
import com.example.localization.localizedString
import com.example.ui.theme.AquaFlowTheme
import com.example.ui.theme.AquaFlowThemeTokens
import com.example.viewmodels.LoginViewModel

@Composable
fun RiderLoginScreen(
  onBack: () -> Unit,
  onSwitchRole: () -> Unit,
  modifier: Modifier = Modifier,
  onGoogleSignIn: (() -> Unit)? = null,
  isGoogleSignInLoading: Boolean = false,
  authErrorMessage: String? = null,
  viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory(UserRole.RIDER)),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = AquaFlowThemeTokens.extended
  val focusManager = LocalFocusManager.current

  LoginScreenScaffold(
    roleBadge = localizedString(R.string.role_rider_badge),
    title = stringResource(R.string.rider_login_title),
    subtitle = stringResource(R.string.rider_login_subtitle),
    ctaLabel = stringResource(R.string.rider_sign_in_cta),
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
      viewModel.onSubmit()
    },
    onGoogleSignIn = onGoogleSignIn,
    isGoogleSignInLoading = isGoogleSignInLoading,
    authErrorMessage = authErrorMessage,
    modifier = modifier,
    footerContent = {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
      ) {
        Text(
          text = stringResource(R.string.rider_help_text),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
      }
    },
  ) {
    AquaTextField(
      label = stringResource(R.string.rider_id_label),
      value = uiState.identifier,
      onValueChange = viewModel::onIdentifierChange,
      placeholder = stringResource(R.string.rider_id_placeholder),
      leadingIcon = Icons.Outlined.Badge,
      errorText = uiState.identifierErrorRes?.let { stringResource(it) },
      keyboardType = KeyboardType.Ascii,
      imeAction = ImeAction.Next,
      accentColor = extended.riderAccent,
      testTag = "rider_identifier_input",
    )

    Spacer(modifier = Modifier.height(16.dp))

    AquaTextField(
      label = stringResource(R.string.rider_zone_label),
      value = uiState.secondaryCode,
      onValueChange = viewModel::onSecondaryCodeChange,
      placeholder = stringResource(R.string.rider_zone_placeholder),
      leadingIcon = Icons.Outlined.Route,
      errorText = uiState.secondaryCodeErrorRes?.let { stringResource(it) },
      keyboardType = KeyboardType.Ascii,
      imeAction = ImeAction.Next,
      accentColor = extended.riderAccent,
      testTag = "rider_zone_input",
    )

    Spacer(modifier = Modifier.height(16.dp))

    AquaPasswordField(
      label = stringResource(R.string.auth_password_label),
      value = uiState.password,
      onValueChange = viewModel::onPasswordChange,
      placeholder = stringResource(R.string.auth_password_placeholder),
      passwordVisible = uiState.passwordVisible,
      onToggleVisibility = viewModel::onTogglePasswordVisibility,
      errorText = uiState.passwordErrorRes?.let { stringResource(it) },
      imeAction = ImeAction.Done,
      keyboardActions = KeyboardActions(
        onDone = {
          focusManager.clearFocus()
          viewModel.onSubmit()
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
