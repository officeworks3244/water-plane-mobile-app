package com.example.ui.screens.auth

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.components.AquaAppBackground
import com.example.components.AquaBackButton
import com.example.components.AquaBackdropVariant
import com.example.components.AquaLanguageSelector
import com.example.components.AquaLogoLoadingOverlay
import com.example.components.AquaNoticeBanner
import com.example.components.AquaPrimaryButton
import com.example.components.GoogleSignInButton
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppStrings
import com.example.localization.localizedString
import com.example.models.AuthNotice
import com.example.models.AuthNoticeKind
import com.example.ui.theme.AquaFlowThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginScreenScaffold(
  roleBadge: String,
  title: String,
  subtitle: String,
  ctaLabel: String,
  roleIcon: ImageVector,
  accentColor: Color,
  accentContainer: Color,
  rememberDevice: Boolean,
  isSubmitting: Boolean,
  notice: AuthNotice?,
  onBack: () -> Unit,
  onSwitchRole: () -> Unit,
  onRememberDeviceChange: (Boolean) -> Unit,
  onForgotPassword: () -> Unit,
  onDismissNotice: () -> Unit,
  onSubmit: () -> Unit,
  modifier: Modifier = Modifier,
  onGoogleSignIn: (() -> Unit)? = null,
  onLogoSecretTap: (() -> Unit)? = null,
  isGoogleSignInLoading: Boolean = false,
  showLogoLoader: Boolean = isSubmitting || isGoogleSignInLoading,
  logoLoaderMessage: String? = null,
  showAuthInfoBanner: Boolean = true,
  authErrorMessage: String? = null,
  footerContent: (@Composable ColumnScope.() -> Unit)? = null,
  formFields: @Composable ColumnScope.() -> Unit,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val view = LocalView.current
  var logoTapCount by remember { mutableIntStateOf(0) }
  var lastLogoTapMillis by remember { mutableLongStateOf(0L) }

  if (!view.isInEditMode) {
    DisposableEffect(view) {
      val window = (view.context as? Activity)?.window
      val controller = window?.let { WindowCompat.getInsetsController(it, view) }
      controller?.isAppearanceLightStatusBars = true
      onDispose {
        controller?.isAppearanceLightStatusBars = true
      }
    }
  }

  AquaAppBackground(
    variant = AquaBackdropVariant.DARK,
    modifier = modifier.fillMaxSize(),
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val isCompact = maxWidth < 360.dp
      val hPad = adaptiveHorizontalPadding(maxWidth, compact = 14.dp, standard = 22.dp, expanded = 32.dp)
      val cardPadding = if (isCompact) 16.dp else 22.dp

      Column(
        modifier = Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .imePadding()
          .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 540.dp)
            .padding(horizontal = hPad, vertical = 14.dp),
        ) {
          // Top navigation bar with Back button, Role badge, and top-right Language Selector
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            AquaBackButton(
              onClick = onBack,
              containerColor = MaterialTheme.colorScheme.surface,
              contentColor = MaterialTheme.colorScheme.onSurface,
              testTag = "login_back_button",
            )

            Spacer(modifier = Modifier.weight(1f))

            if (!isCompact) {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extended.subtleBorder),
                modifier = Modifier.widthIn(max = 150.dp),
              ) {
                Text(
                  text = roleBadge,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = accentColor,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
              }
            }

            AquaLanguageSelector(
              lightOnDark = false,
              compact = isCompact,
            )
          }

          Spacer(modifier = Modifier.height(if (isCompact) 14.dp else 18.dp))

          // Role Header Title in a crisp solid white card over the untouched background
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 14.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.subtleBorder),
            shadowElevation = 2.dp,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(14.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(if (isCompact) 48.dp else 56.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .background(accentContainer)
                  .then(
                    if (onLogoSecretTap != null) {
                      Modifier
                        .clickable(
                          interactionSource = remember { MutableInteractionSource() },
                          indication = null,
                        ) {
                          val now = System.currentTimeMillis()
                          val next = if (now - lastLogoTapMillis > 3000L) 1 else logoTapCount + 1
                          lastLogoTapMillis = now
                          if (next >= 7) {
                            logoTapCount = 0
                            lastLogoTapMillis = 0L
                            onLogoSecretTap()
                          } else {
                            logoTapCount = next
                          }
                        }
                        .testTag("login_logo_secret_admin_trigger")
                    } else Modifier,
                  ),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = roleIcon,
                  contentDescription = null,
                  tint = accentColor,
                  modifier = Modifier.size(if (isCompact) 26.dp else 30.dp),
                )
              }
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = title,
                  style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = subtitle,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          // Main Form Card
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.subtleBorder),
            shadowElevation = 4.dp,
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(cardPadding),
            ) {
              if (showAuthInfoBanner) {
                AquaNoticeBanner(
                  kind = AuthNoticeKind.INFO,
                  title = strings.authNoticeTitle,
                  message = strings.authNoticeBody,
                  testTag = "auth_phase_banner",
                )
              }

              if (authErrorMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                AquaNoticeBanner(
                  kind = AuthNoticeKind.WARNING,
                  title = strings.ownerActionNeededTitle,
                  message = authErrorMessage,
                  testTag = "auth_error_banner",
                )
              }

              if (onGoogleSignIn != null) {
                Spacer(modifier = Modifier.height(16.dp))
                GoogleSignInButton(
                  onClick = onGoogleSignIn,
                  isLoading = isGoogleSignInLoading,
                  testTag = "google_sign_in_button",
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = extended.subtleBorder,
                  )
                  Text(
                    text = strings.authOrEmailSeparator,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = extended.subtleBorder,
                  )
                }
              }

              Spacer(modifier = Modifier.height(16.dp))

              formFields()

              Spacer(modifier = Modifier.height(10.dp))

              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onRememberDeviceChange(!rememberDevice) }
                    .heightIn(min = 48.dp)
                    .padding(end = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Checkbox(
                    checked = rememberDevice,
                    onCheckedChange = onRememberDeviceChange,
                    colors = CheckboxDefaults.colors(
                      checkedColor = accentColor,
                      checkmarkColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                  )
                  Text(
                    text = strings.authRememberMe,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 185.dp),
                  )
                }

                TextButton(
                  onClick = onForgotPassword,
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("forgot_password_button"),
                ) {
                  Text(
                    text = strings.authForgotPassword,
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                  )
                }
              }

              AnimatedVisibility(
                visible = notice != null,
                enter = fadeIn(),
                exit = fadeOut(),
              ) {
                if (notice != null) {
                  Column {
                    Spacer(modifier = Modifier.height(10.dp))
                    AquaNoticeBanner(
                      kind = notice.kind,
                      title = notice.rawTitle ?: notice.titleRes?.let { localizedString(it) }.orEmpty(),
                      message = notice.rawMessage ?: notice.messageRes?.let { localizedString(it) }.orEmpty(),
                      onDismiss = onDismissNotice,
                      testTag = "auth_feedback_banner",
                    )
                  }
                }
              }

              Spacer(modifier = Modifier.height(18.dp))

              AquaPrimaryButton(
                text = ctaLabel,
                onClick = onSubmit,
                isLoading = isSubmitting,
                containerColor = accentColor,
                testTag = "login_submit_button",
              )
            }
          }

          if (footerContent != null) {
            Spacer(modifier = Modifier.height(18.dp))
            Column(
              modifier = Modifier.fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
              content = footerContent,
            )
          }

          Spacer(modifier = Modifier.height(12.dp))

          TextButton(
            onClick = onSwitchRole,
            shape = CircleShape,
            colors = ButtonDefaults.textButtonColors(
              containerColor = MaterialTheme.colorScheme.surface,
              contentColor = MaterialTheme.colorScheme.primary,
            ),
            border = BorderStroke(1.dp, extended.subtleBorder),
            modifier = Modifier
              .align(Alignment.CenterHorizontally)
              .heightIn(min = 48.dp)
              .testTag("switch_role_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.SwapHoriz,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = strings.authSwitchRole,
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.primary,
            )
          }

          Spacer(modifier = Modifier.height(16.dp))
        }
      }

      AnimatedVisibility(
        visible = showLogoLoader,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        AquaLogoLoadingOverlay(
          message = logoLoaderMessage ?: strings.authSigningInLoader,
        )
      }
    }
  }
}
