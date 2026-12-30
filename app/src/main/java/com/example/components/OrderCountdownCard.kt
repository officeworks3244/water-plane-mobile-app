package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.localization.LocalAppStrings
import com.example.models.OrderDisplayStatus
import com.example.models.OrderListItem
import com.example.models.PlantSettingsDoc
import com.example.models.PlantTimingPolicy
import com.example.ui.theme.AquaFlowThemeTokens
import kotlinx.coroutines.delay

/**
 * Live server-backed delivery countdown card.
 * Re-computes from persisted Firebase timestamps (`expectedDeliveryAt`, `expectedOpenAt`, `createdAt`)
 * every second so it stays accurate across app restarts, logout/login, and screen navigation.
 * Never displays negative time.
 */
@Composable
fun OrderCountdownCard(
  order: OrderListItem,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val isTerminal = order.displayStatus == OrderDisplayStatus.DELIVERED ||
    order.displayStatus == OrderDisplayStatus.PARTIALLY_DELIVERED ||
    order.displayStatus == OrderDisplayStatus.CANCELLED ||
    order.displayStatus == OrderDisplayStatus.FAILED

  var nowMillis by remember(order.orderId) { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(order.orderId, isTerminal) {
    if (!isTerminal) {
      while (true) {
        nowMillis = System.currentTimeMillis()
        delay(1000L)
      }
    }
  }

  val state = PlantTimingPolicy.computeCountdown(
    orderStatus = order.displayStatus,
    expectedDeliveryAtMillis = order.expectedDeliveryAtMillis,
    expectedOpenAtMillis = order.expectedOpenAtMillis,
    plantStatusAtOrder = order.plantStatusAtOrder,
    nextOpenTimeLabel = order.nextOpenTimeLabel,
    createdAtMillis = order.createdAtMillis,
    deliveryWindowMinutes = order.deliveryWindowMinutes,
    nowMillis = nowMillis,
  ) ?: return

  when (state) {
    is PlantTimingPolicy.CountdownState.Active -> {
      Surface(
        modifier = modifier
          .fillMaxWidth()
          .testTag("order_countdown_active"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.Timer,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(24.dp),
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = strings.countdownActiveLabel,
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
              text = strings.countdownExpectedBy(PlantTimingPolicy.formatKarachiDateTime(state.targetMillis, nowMillis)),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primary,
          ) {
            Text(
              text = state.formattedTimer,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }
      }
    }

    is PlantTimingPolicy.CountdownState.WaitingForPlantOpen -> {
      Surface(
        modifier = modifier
          .fillMaxWidth()
          .testTag("order_countdown_waiting_open"),
        shape = RoundedCornerShape(16.dp),
        color = extended.warningContainer,
        border = BorderStroke(1.dp, extended.warning.copy(alpha = 0.45f)),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
              imageVector = Icons.Outlined.Storefront,
              contentDescription = null,
              tint = extended.warning,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = strings.countdownPlantClosedTitle,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Text(
            text = strings.countdownOpensAt(state.nextOpenLabel, state.formattedUntilOpen),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = strings.countdownClosedDeliveryHint(state.expectedDeliveryLabel),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    is PlantTimingPolicy.CountdownState.Expired -> {
      Surface(
        modifier = modifier
          .fillMaxWidth()
          .testTag("order_countdown_expired"),
        shape = RoundedCornerShape(16.dp),
        color = extended.warningContainer,
        border = BorderStroke(1.dp, extended.warning.copy(alpha = 0.45f)),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.WarningAmber,
            contentDescription = null,
            tint = extended.warning,
            modifier = Modifier.size(24.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = strings.countdownExpiredTitle,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = strings.countdownExpiredBody,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    is PlantTimingPolicy.CountdownState.Completed -> {
      val isSuccess = order.displayStatus == OrderDisplayStatus.DELIVERED ||
        order.displayStatus == OrderDisplayStatus.PARTIALLY_DELIVERED
      val accent: Color = if (isSuccess) extended.riderAccent else MaterialTheme.colorScheme.onSurfaceVariant
      val bg: Color = if (isSuccess) extended.riderContainer else MaterialTheme.colorScheme.surfaceVariant
      val localizedCompleted = when (order.displayStatus) {
        OrderDisplayStatus.DELIVERED -> strings.statusDelivered
        OrderDisplayStatus.PARTIALLY_DELIVERED -> strings.statusPartiallyDelivered
        OrderDisplayStatus.CANCELLED -> strings.statusCancelled
        OrderDisplayStatus.FAILED -> strings.statusFailed
        else -> state.statusLabel
      }
      Surface(
        modifier = modifier
          .fillMaxWidth()
          .testTag("order_countdown_completed"),
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = if (isSuccess) Icons.Outlined.CheckCircle else Icons.Outlined.Schedule,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(22.dp),
          )
          Text(
            text = localizedCompleted,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
  }
}

/**
 * Live Plant Open/Closed banner for Customer order placement screen.
 * Driven strictly by Admin-configured `plantSettings/default` in Asia/Karachi timezone.
 */
@Composable
fun PlantStatusBanner(
  plantSettings: PlantSettingsDoc?,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val evaluated = remember(plantSettings) { PlantTimingPolicy.evaluate(plantSettings) }
  val isOpen = evaluated.isOpen
  val bg = if (isOpen) extended.riderContainer else extended.warningContainer
  val accent = if (isOpen) extended.riderAccent else extended.warning

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag(if (isOpen) "plant_status_open_banner" else "plant_status_closed_banner"),
    shape = RoundedCornerShape(16.dp),
    color = bg,
    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = if (isOpen) Icons.Outlined.Storefront else Icons.Outlined.Schedule,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(22.dp),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (isOpen) strings.plantOpenBannerTitle else strings.plantClosedBannerTitle,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = if (isOpen) {
            if (evaluated.isConfigured && plantSettings != null) {
              strings.plantOpenBannerHours(
                PlantTimingPolicy.formatTime12Hour(plantSettings.openTime),
                PlantTimingPolicy.formatTime12Hour(plantSettings.closeTime),
              )
            } else {
              strings.plantOpenBannerDefault
            }
          } else {
            val openText = evaluated.nextOpenLabel ?: strings.plantNextOpenFallback
            strings.plantClosedBannerBody(openText)
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!isOpen && evaluated.expectedDeliveryLabel.isNotBlank()) {
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = strings.countdownExpectedBy(evaluated.expectedDeliveryLabel),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
  }
}
