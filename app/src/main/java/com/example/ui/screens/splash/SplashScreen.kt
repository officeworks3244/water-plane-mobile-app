package com.example.ui.screens.splash

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.widthIn
import androidx.core.view.WindowCompat
import com.example.R
import com.example.audio.AppOpenSoundPlayer
import com.example.components.AquaAppBackground
import com.example.components.AquaBackdropVariant
import com.example.components.AquaBrandHeaderPill
import com.example.components.AquaLanguageSelector
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppStrings
import com.example.ui.theme.AquaFlowTheme
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
  onNavigateToWelcome: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val logoScale = remember { Animatable(0.84f) }
  val contentAlpha = remember { Animatable(0f) }
  val view = LocalView.current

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

  LaunchedEffect(Unit) {
    if (!view.isInEditMode) {
      AppOpenSoundPlayer.playOnceOnLaunch(view.context)
    }
    logoScale.animateTo(
      targetValue = 1f,
      animationSpec = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessLow,
      ),
    )
    contentAlpha.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
    )
    delay(1500L)
    onNavigateToWelcome()
  }

  AquaAppBackground(
    variant = AquaBackdropVariant.DARK,
    modifier = modifier.fillMaxSize(),
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
      val isCompact = maxWidth < 360.dp || maxHeight < 580.dp
      val hPad = adaptiveHorizontalPadding(maxWidth, compact = 16.dp, standard = 24.dp, expanded = 40.dp)

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = maxHeight)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = hPad, vertical = if (isCompact) 14.dp else 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          AquaBrandHeaderPill(
            lightOnDark = false,
            modifier = Modifier.weight(1f, fill = false),
          )
          Spacer(modifier = Modifier.width(8.dp))
          AquaLanguageSelector(
            lightOnDark = false,
            compact = isCompact,
          )
        }

        Spacer(modifier = Modifier.height(if (isCompact) 16.dp else 24.dp))

        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Surface(
            modifier = Modifier
              .scale(logoScale.value)
              .fillMaxWidth()
              .widthIn(max = 360.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = Color.White,
            border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f)),
            shadowElevation = 8.dp,
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(
                  horizontal = if (isCompact) 18.dp else 26.dp,
                  vertical = if (isCompact) 20.dp else 28.dp,
                ),
              contentAlignment = Alignment.Center,
            ) {
              Image(
                painter = painterResource(id = R.drawable.ic_brand_logo_full),
                contentDescription = strings.cdBrandLogo,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(if (isCompact) 118.dp else 148.dp),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(if (isCompact) 16.dp else 24.dp))

        Column(
          modifier = Modifier
            .padding(bottom = 12.dp)
            .alpha(contentAlpha.value),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          LinearProgressIndicator(
            modifier = Modifier
              .width(148.dp)
              .height(4.dp)
              .clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
          )
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = strings.splashStatus,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = strings.splashVersion,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun SplashScreenPreview() {
  AquaFlowTheme {
    SplashScreen(onNavigateToWelcome = {})
  }
}
