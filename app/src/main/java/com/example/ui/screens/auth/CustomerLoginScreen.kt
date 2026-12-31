package com.example.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
fun CustomerLoginScreen(
  onBack: () -> Unit,
  onSwitchRole: () -> Unit,
  modifier: Modifier = Modifier,
  onGoogleSignIn: (() -> Unit)? = null,
  onBeforeEmailSignIn: (() -> Unit)? = null,
  onLogoSecretTap: (() -> Unit)? = null,
  isGoogleSignInLoading: Boolean = false,
  isHydratingSession: Boolean = false,
  authErrorMessage: String? = null,
  onNavigateToRegister: (() -> Unit)? = null,
  viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory(UserRole.CUSTOMER)),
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
    roleBadge = localizedString(R.string.role_customer_badge),
    title = stringResource(R.string.customer_login_title),
    subtitle = stringResource(R.string.customer_login_subtitle),
    ctaLabel = stringResource(R.string.customer_sign_in_cta),
    roleIcon = Icons.Outlined.HomeWork,
    accentColor = extended.customerAccent,
    accentContainer = extended.customerContainer,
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
    onGoogleSignIn = onGoogleSignIn,
    onLogoSecretTap = onLogoSecretTap,
    isGoogleSignInLoading = isGoogleSignInLoading,
    showLogoLoader = uiState.isSubmitting || isGoogleSignInLoading || isHydratingSession,
    showAuthInfoBanner = false,
    authErrorMessage = authErrorMessage,
    modifier = modifier,
    footerContent = {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
      ) {
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
          modifier = Modifier.padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
          horizontalArrangement = Arrangement.Center,
          verticalArrangement = Arrangement.spacedBy(2.dp),
          itemVerticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.customer_register_prompt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          TextButton(
            onClick = { onNavigateToRegister?.invoke() ?: viewModel.onRegisterClick() },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("customer_register_button"),
          ) {
            Text(
              text = stringResource(R.string.customer_register_action),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    },
  ) {
    AquaTextField(
      label = stringResource(R.string.customer_phone_label),
      value = uiState.identifier,
      onValueChange = viewModel::onIdentifierChange,
      placeholder = stringResource(R.string.customer_phone_placeholder),
      leadingIcon = Icons.Outlined.PersonOutline,
      errorText = uiState.identifierErrorRes?.let { stringResource(it) },
      keyboardType = KeyboardType.Email,
      imeAction = ImeAction.Next,
      accentColor = extended.customerAccent,
      testTag = "customer_identifier_input",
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
          viewModel.onSubmit(onValidatedBeforeSignIn = onBeforeEmailSignIn)
        },
      ),
      accentColor = extended.customerAccent,
      testTag = "customer_password_input",
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun CustomerLoginPreview() {
  AquaFlowTheme {
    CustomerLoginScreen(onBack = {}, onSwitchRole = {})
  }
}
