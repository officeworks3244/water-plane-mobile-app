package com.example.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

enum class AquaBackdropVariant {
  /**
   * Used on Splash & Login screens: displays the original supplied background image
   * without brightness changes, filters, overlays, or color modifications.
   */
  DARK,

  /**
   * Used on all other screens: displays the exact same background image with reduced
   * brightness applied solely through the UI rendering layer.
   */
  LIGHT,
}

/**
 * Common application background using the original supplied water-ripple artwork
 * (`R.drawable.bg_aquaflow_common`) with responsive aspect-ratio-preserving scaling.
 *
 * Non-interactive so scrolling, touch events, and IME adjustments remain unobstructed.
 */
@Composable
fun AquaAppBackground(
  variant: AquaBackdropVariant,
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val backgroundTag = when (variant) {
    AquaBackdropVariant.DARK -> "aqua_app_background_dark"
    AquaBackdropVariant.LIGHT -> "aqua_app_background_light"
  }

  // Seamless vertical gradient sampled directly from the top, middle, and bottom edges
  // of R.drawable.bg_aquaflow_common (841x1870) so ContentScale.Fit shows zero blank bars.
  val backdropBrush = when (variant) {
    AquaBackdropVariant.DARK -> androidx.compose.ui.graphics.Brush.verticalGradient(
      0.00f to Color(0xFF67BCF7),
      0.25f to Color(0xFFD9EEFD),
      0.50f to Color(0xFFDBEFFD),
      0.78f to Color(0xFFA9D7F6),
      1.00f to Color(0xFF38ABF7),
    )
    AquaBackdropVariant.LIGHT -> androidx.compose.ui.graphics.Brush.verticalGradient(
      0.00f to Color(0xFF59A2D4),
      0.25f to Color(0xFFBBD2E3),
      0.50f to Color(0xFFBCD0DF),
      0.78f to Color(0xFF91B9D4),
      1.00f to Color(0xFF3093D4),
    )
  }

  // Subtle brightness reduction applied strictly in the UI rendering layer for interior screens.
  val colorFilter = when (variant) {
    AquaBackdropVariant.DARK -> null
    AquaBackdropVariant.LIGHT -> ColorFilter.colorMatrix(
      ColorMatrix(
        floatArrayOf(
          0.86f, 0f, 0f, 0f, 0f,
          0f, 0.86f, 0f, 0f, 0f,
          0f, 0f, 0.86f, 0f, 0f,
          0f, 0f, 0f, 1f, 0f,
        ),
      ),
    )
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(backdropBrush),
  ) {
    Image(
      painter = painterResource(id = R.drawable.bg_aquaflow_common),
      contentDescription = null,
      contentScale = ContentScale.Fit,
      alignment = Alignment.Center,
      colorFilter = colorFilter,
      modifier = Modifier
        .matchParentSize()
        .testTag(backgroundTag),
    )

    Box(
      modifier = Modifier.fillMaxSize(),
      content = content,
    )
  }
}

/**
 * Helper for adaptive horizontal screen padding based on available container width.
 */
fun adaptiveHorizontalPadding(availableWidth: Dp, compact: Dp = 14.dp, standard: Dp = 20.dp, expanded: Dp = 28.dp): Dp {
  return when {
    availableWidth < 360.dp -> compact
    availableWidth < 700.dp -> standard
    else -> expanded
  }
}

/**
 * Subtle geometric water ripple overlay drawn via Canvas.
 */
@Composable
fun AquaRippleCanvas(
  modifier: Modifier = Modifier,
  ringColor: Color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
  waveColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
) {
  Canvas(modifier = modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height

    val center = Offset(w * 0.88f, h * 0.08f)
    listOf(0.24f, 0.38f, 0.54f).forEach { factor ->
      drawCircle(
        color = ringColor,
        radius = w * factor,
        center = center,
        style = Stroke(width = 1.6f),
      )
    }

    val wavePath = Path().apply {
      moveTo(0f, h * 0.86f)
      cubicTo(
        w * 0.28f, h * 0.78f,
        w * 0.62f, h * 0.94f,
        w, h * 0.84f,
      )
      lineTo(w, h)
      lineTo(0f, h)
      close()
    }
    drawPath(path = wavePath, color = waveColor)
  }
}

@Composable
fun AquaSplashRings(
  modifier: Modifier = Modifier,
  ringColor: Color = Color.White.copy(alpha = 0.14f),
) {
  Canvas(modifier = modifier.fillMaxSize()) {
    val center = Offset(size.width / 2f, size.height * 0.46f)
    val baseRadius = size.minDimension * 0.26f
    listOf(1f, 1.48f, 1.98f, 2.55f).forEachIndexed { index, multiplier ->
      drawCircle(
        color = ringColor.copy(alpha = (0.16f - index * 0.032f).coerceAtLeast(0.03f)),
        radius = baseRadius * multiplier,
        center = center,
        style = Stroke(width = 1.8f),
      )
    }
  }
}
