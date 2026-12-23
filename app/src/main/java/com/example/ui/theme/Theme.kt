package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.AppLanguage
import com.example.localization.AppLanguageState
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.LocalOnLanguageChange

@Immutable
data class AquaExtendedColors(
  val success: Color,
  val onSuccess: Color,
  val successContainer: Color,
  val onSuccessContainer: Color,
  val warning: Color,
  val onWarning: Color,
  val warningContainer: Color,
  val onWarningContainer: Color,
  val customerAccent: Color,
  val customerContainer: Color,
  val riderAccent: Color,
  val riderContainer: Color,
  val ownerAccent: Color,
  val ownerContainer: Color,
  val brandDeep: Color,
  val brandGlow: Color,
  val subtleBorder: Color,
  val bottleTileBg: Color,
)

private val LightExtendedColors = AquaExtendedColors(
  success = AquaSuccess,
  onSuccess = PureWhite,
  successContainer = AquaSuccessContainer,
  onSuccessContainer = AquaSuccessOnContainer,
  warning = AquaWarning,
  onWarning = PureWhite,
  warningContainer = AquaWarningContainer,
  onWarningContainer = AquaWarningOnContainer,
  customerAccent = RoleCustomerAccent,
  customerContainer = RoleCustomerContainer,
  riderAccent = RoleRiderAccent,
  riderContainer = RoleRiderContainer,
  ownerAccent = RoleOwnerAccent,
  ownerContainer = RoleOwnerContainer,
  brandDeep = AquaPrimaryBlue,
  brandGlow = AquaSecondaryBlue,
  subtleBorder = AquaBorderMedium,
  bottleTileBg = BottleTileBg,
)

val LocalAquaColors = staticCompositionLocalOf { LightExtendedColors }

private val AquaLightColorScheme = lightColorScheme(
  primary = AquaPrimaryBlue,
  onPrimary = PureWhite,
  primaryContainer = AquaLightBlue,
  onPrimaryContainer = AquaPrimaryBlue,
  secondary = AquaSecondaryBlue,
  onSecondary = PureWhite,
  secondaryContainer = AquaLightBlueTint,
  onSecondaryContainer = AquaPrimaryText,
  tertiary = AquaSuccess,
  onTertiary = PureWhite,
  tertiaryContainer = AquaSuccessContainer,
  onTertiaryContainer = AquaSuccessOnContainer,
  background = AquaVeryLightBg,
  onBackground = AquaPrimaryText,
  surface = PureWhite,
  onSurface = AquaPrimaryText,
  surfaceVariant = AquaSurfaceContainer,
  onSurfaceVariant = AquaSecondaryText,
  surfaceContainerLowest = PureWhite,
  surfaceContainerLow = AquaVeryLightBg,
  surfaceContainer = AquaSurfaceContainer,
  surfaceContainerHigh = AquaSurfaceContainerHigh,
  outline = AquaBorderMedium,
  outlineVariant = AquaBorderLight,
  error = AquaError,
  onError = PureWhite,
  errorContainer = AquaErrorContainer,
  onErrorContainer = AquaErrorOnContainer,
)

/**
 * Light-only AquaFlow Material 3 theme with reactive multi-language and RTL support.
 * Dark mode is intentionally disabled across the entire application.
 */
@Composable
fun AquaFlowTheme(
  content: @Composable () -> Unit,
) {
  val view = LocalView.current
  val context = LocalContext.current
  val currentLanguage by AppLanguageState.currentLanguage.collectAsStateWithLifecycle()
  val strings = AppLanguageState.stringsFor(currentLanguage)
  val typography = if (currentLanguage == AppLanguage.URDU) {
    AquaFlowUrduTypography
  } else {
    AquaFlowTypography
  }

  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = true
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = true
      }
    }
  }

  CompositionLocalProvider(
    LocalAquaColors provides LightExtendedColors,
    LocalAppLanguage provides currentLanguage,
    LocalAppStrings provides strings,
    LocalOnLanguageChange provides { selected ->
      AppLanguageState.setLanguage(selected, context.applicationContext)
    },
    LocalLayoutDirection provides currentLanguage.layoutDirection,
  ) {
    MaterialTheme(
      colorScheme = AquaLightColorScheme,
      typography = typography,
      shapes = AquaFlowShapes,
      content = content,
    )
  }
}

object AquaFlowThemeTokens {
  val extended: AquaExtendedColors
    @Composable
    get() = LocalAquaColors.current
}
