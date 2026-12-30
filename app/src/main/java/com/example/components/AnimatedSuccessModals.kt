package com.example.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.models.OrderListItem
import com.example.models.formatPkr
import com.example.ui.theme.AquaFlowThemeTokens

/**
 * Animated checkmark badge drawn with Canvas for crisp rendering at all densities.
 */
@Composable
fun AnimatedSuccessCheckmark(
  ringColor: Color,
  bgColor: Color,
  modifier: Modifier = Modifier,
) {
  val scale = remember { Animatable(0.4f) }
  val checkProgress = remember { Animatable(0f) }

  LaunchedEffect(Unit) {
    scale.animateTo(
      targetValue = 1f,
      animationSpec = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow,
      ),
    )
    checkProgress.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
    )
  }

  Box(
    modifier = modifier
      .size(84.dp)
      .scale(scale.value)
      .background(bgColor, CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.size(64.dp)) {
      val strokeWidth = 5.dp.toPx()
      drawCircle(
        color = ringColor.copy(alpha = 0.25f),
        style = Stroke(width = 3.dp.toPx()),
      )
      drawArc(
        color = ringColor,
        startAngle = -90f,
        sweepAngle = 360f * checkProgress.value,
        useCenter = false,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
      )

      val p1 = Offset(size.width * 0.28f, size.height * 0.52f)
      val p2 = Offset(size.width * 0.44f, size.height * 0.68f)
      val p3 = Offset(size.width * 0.74f, size.height * 0.36f)

      val progress = checkProgress.value
      if (progress > 0f) {
        val seg1 = (progress * 2f).coerceIn(0f, 1f)
        val midEnd = Offset(
          p1.x + (p2.x - p1.x) * seg1,
          p1.y + (p2.y - p1.y) * seg1,
        )
        val path = androidx.compose.ui.graphics.Path().apply {
          moveTo(p1.x, p1.y)
          lineTo(midEnd.x, midEnd.y)
          if (progress > 0.5f) {
            val seg2 = ((progress - 0.5f) * 2f).coerceIn(0f, 1f)
            lineTo(
              p2.x + (p3.x - p2.x) * seg2,
              p2.y + (p3.y - p2.y) * seg2,
            )
          }
        }
        drawPath(
          path = path,
          color = ringColor,
          style = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
          ),
        )
      }
    }
  }
}

/**
 * Customer order confirmation modal shown ONLY after Firestore write succeeds.
 * Displays the real persisted order details and live Firebase-backed countdown card.
 */
@Composable
fun OrderSuccessModal(
  order: OrderListItem,
  onViewOrderDetails: () -> Unit,
  onDismiss: () -> Unit,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 460.dp)
        .testTag("order_success_modal"),
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, extended.subtleBorder),
      shadowElevation = 8.dp,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        AnimatedSuccessCheckmark(
          ringColor = MaterialTheme.colorScheme.primary,
          bgColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        )
        Text(
          text = strings.orderSuccessModalTitle,
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
        )
        Text(
          text = strings.orderSuccessModalSubtitle(bidiLtr(order.shortOrderCode, language)),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SuccessSummaryRow(
              icon = Icons.Outlined.WaterDrop,
              label = strings.riderRequestedQtyLabel,
              value = strings.bottles19LCount(order.requestedQuantity),
            )
            SuccessSummaryRow(
              icon = Icons.Outlined.LocationOn,
              label = strings.deliveryAddressLabel,
              value = order.deliveryAddress,
            )
          }
        }

        OrderCountdownCard(order = order)

        HorizontalDivider(color = extended.subtleBorder)

        Button(
          onClick = onViewOrderDetails,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag("order_success_view_details_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Text(
            text = strings.orderSuccessViewDetailsCta,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          )
        }
        TextButton(
          onClick = onDismiss,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("order_success_close_button"),
        ) {
          Text(strings.closeLabel)
        }
      }
    }
  }
}

/**
 * Summary data shown in the Rider Delivery Completion animated success modal.
 * Populated ONLY after the Firestore delivery write succeeds.
 */
data class DeliveryCompletionSummary(
  val deliveryShortCode: String,
  val customerLabel: String,
  val bottlesDelivered: Long,
  val emptiesCollected: Long,
  val completedAtLabel: String,
  val isPartial: Boolean,
  val collectedCashAmount: Double? = null,
)

/**
 * Rider Delivery Completion animated success modal.
 */
@Composable
fun DeliveryCompletedSuccessModal(
  summary: DeliveryCompletionSummary,
  onDismiss: () -> Unit,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 440.dp)
        .testTag("delivery_completed_success_modal"),
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, extended.subtleBorder),
      shadowElevation = 8.dp,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        AnimatedSuccessCheckmark(
          ringColor = extended.success,
          bgColor = extended.successContainer,
        )
        Text(
          text = if (summary.isPartial) {
            strings.deliveryPartialSuccessTitle
          } else {
            strings.deliverySuccessTitle
          },
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
        )
        Text(
          text = strings.deliverySuccessSubtitle(
            bidiLtr(summary.deliveryShortCode, language),
            summary.customerLabel,
          ),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SuccessSummaryRow(
              icon = Icons.Outlined.WaterDrop,
              label = strings.riderStatDelivered,
              value = strings.bottles19LCount(summary.bottlesDelivered),
            )
            SuccessSummaryRow(
              icon = Icons.Outlined.WaterDrop,
              label = strings.riderStatEmpties,
              value = bidiLtr(summary.emptiesCollected.toString(), language),
            )
            SuccessSummaryRow(
              icon = Icons.Outlined.Schedule,
              label = strings.riderDeliveredAtLabel,
              value = bidiLtr(summary.completedAtLabel, language),
            )
            if (summary.collectedCashAmount != null && summary.collectedCashAmount > 0.0) {
              SuccessSummaryRow(
                icon = Icons.Outlined.Payments,
                label = strings.riderPaymentCollectedLabel,
                value = bidiLtr(formatPkr(summary.collectedCashAmount), language),
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(2.dp))
        Button(
          onClick = onDismiss,
          colors = ButtonDefaults.buttonColors(
            containerColor = extended.success,
            contentColor = Color.White,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag("delivery_success_done_button"),
          shape = RoundedCornerShape(14.dp),
        ) {
          Text(
            text = strings.doneLabel,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          )
        }
      }
    }
  }
}

@Composable
private fun SuccessSummaryRow(
  icon: ImageVector,
  label: String,
  value: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier
        .padding(top = 2.dp)
        .size(18.dp),
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
