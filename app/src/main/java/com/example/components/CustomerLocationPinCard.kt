package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.firebase.CustomerLocationHelper
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.models.DeliveryCoordinates
import com.example.ui.theme.AquaFlowThemeTokens

private const val NUDGE_STEP_DEGREES = 0.0001

@Composable
fun DeliveryPinPreviewCard(
  latitude: Double,
  longitude: Double,
  accuracyMeters: Float?,
  offsetX: Float,
  offsetY: Float,
  addressLabel: String,
  onNudge: (deltaLat: Double, deltaLng: Double, deltaX: Float, deltaY: Float) -> Unit,
  onClear: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val extended = AquaFlowThemeTokens.extended
  val primary = MaterialTheme.colorScheme.primary
  val primaryContainer = MaterialTheme.colorScheme.primaryContainer
  val formatted = DeliveryCoordinates.format(latitude, longitude).orEmpty()

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("location_pin_preview_card"),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, primary.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier = Modifier
              .size(32.dp)
              .clip(CircleShape)
              .background(primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.LocationOn,
              contentDescription = null,
              tint = primary,
              modifier = Modifier.size(18.dp),
            )
          }
          Column {
            Text(
              text = strings.locationPinPreviewTitle,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (accuracyMeters != null && accuracyMeters > 0f) {
              Text(
                text = strings.locationAccuracyLabel(accuracyMeters.toInt()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        Surface(
          shape = CircleShape,
          color = primaryContainer,
        ) {
          Text(
            text = strings.locationConfirmedBadge,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      // Interactive grid preview showing relative fine-tune offset around captured fix
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(148.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(
            Brush.linearGradient(
              listOf(
                Color(0xFFEAF5FF),
                Color(0xFFF6FBFF),
                Color(0xFFE2F1FC),
              ),
            ),
          ),
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val h = size.height
          val gridStep = 28.dp.toPx()
          val lineColor = primary.copy(alpha = 0.14f)
          val dashed = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)

          var gx = 0f
          while (gx <= w) {
            drawLine(lineColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
            gx += gridStep
          }
          var gy = 0f
          while (gy <= h) {
            drawLine(lineColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            gy += gridStep
          }

          val centerX = (w / 2f + offsetX * 14f).coerceIn(28f, w - 28f)
          val centerY = (h / 2f - offsetY * 14f).coerceIn(28f, h - 28f)

          // Crosshair through pin
          drawLine(
            color = primary.copy(alpha = 0.3f),
            start = Offset(0f, centerY),
            end = Offset(w, centerY),
            strokeWidth = 1.2f,
            pathEffect = dashed,
          )
          drawLine(
            color = primary.copy(alpha = 0.3f),
            start = Offset(centerX, 0f),
            end = Offset(centerX, h),
            strokeWidth = 1.2f,
            pathEffect = dashed,
          )

          // Accuracy halo
          drawCircle(
            color = primary.copy(alpha = 0.18f),
            radius = 28.dp.toPx(),
            center = Offset(centerX, centerY),
          )
          // Pin dot
          drawCircle(
            color = primary,
            radius = 9.dp.toPx(),
            center = Offset(centerX, centerY),
          )
          drawCircle(
            color = Color.White,
            radius = 4.dp.toPx(),
            center = Offset(centerX, centerY),
          )
        }

        // Corner coordinate pill inside preview
        Surface(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(8.dp),
          shape = RoundedCornerShape(8.dp),
          color = Color.White.copy(alpha = 0.94f),
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Text(
            text = bidiLtr(formatted, language),
            style = MaterialTheme.typography.labelSmall.copy(
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Text(
        text = strings.locationAdjustHint,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      // Accessible 48.dp fine-tuning directional controls
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = { onNudge(0.0, -NUDGE_STEP_DEGREES, -1f, 0f) },
          modifier = Modifier.testTag("location_nudge_west"),
        ) {
          Icon(
            imageVector = Icons.Outlined.KeyboardArrowLeft,
            contentDescription = strings.locationNudgeWest,
            tint = primary,
          )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          IconButton(
            onClick = { onNudge(NUDGE_STEP_DEGREES, 0.0, 0f, 1f) },
            modifier = Modifier.testTag("location_nudge_north"),
          ) {
            Icon(
              imageVector = Icons.Outlined.KeyboardArrowUp,
              contentDescription = strings.locationNudgeNorth,
              tint = primary,
            )
          }
          IconButton(
            onClick = { onNudge(-NUDGE_STEP_DEGREES, 0.0, 0f, -1f) },
            modifier = Modifier.testTag("location_nudge_south"),
          ) {
            Icon(
              imageVector = Icons.Outlined.KeyboardArrowDown,
              contentDescription = strings.locationNudgeSouth,
              tint = primary,
            )
          }
        }
        IconButton(
          onClick = { onNudge(0.0, NUDGE_STEP_DEGREES, 1f, 0f) },
          modifier = Modifier.testTag("location_nudge_east"),
        ) {
          Icon(
            imageVector = Icons.Outlined.KeyboardArrowRight,
            contentDescription = strings.locationNudgeEast,
            tint = primary,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(
          onClick = { CustomerLocationHelper.openInMaps(context, latitude, longitude, addressLabel) },
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("location_open_in_maps_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Map,
            contentDescription = null,
            tint = primary,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = strings.locationOpenInMaps,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = primary,
          )
        }
        TextButton(
          onClick = onClear,
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("location_clear_coords_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Clear,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = strings.locationClearCoords,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }
}

/**
 * Compact coordinate readout with optional Open in Maps action for Customer saved cards,
 * Owner Customer Detail Modal, Owner Orders/Deliveries tabs, and Rider Delivery Details.
 */
@Composable
fun CoordinatesBadgeRow(
  latitude: Double,
  longitude: Double,
  label: String,
  modifier: Modifier = Modifier,
) {
  if (!DeliveryCoordinates.isValid(latitude, longitude)) return
  val context = LocalContext.current
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val formatted = DeliveryCoordinates.format(latitude, longitude) ?: return

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.weight(1f),
      ) {
        Icon(
          imageVector = Icons.Outlined.LocationOn,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = bidiLtr(formatted, language),
          style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
          ),
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      TextButton(
        onClick = { CustomerLocationHelper.openInMaps(context, latitude, longitude, label) },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("coordinates_open_maps_button"),
      ) {
        Text(
          text = strings.locationOpenInMaps,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}
