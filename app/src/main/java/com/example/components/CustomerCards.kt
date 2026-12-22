package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Recycling
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.localization.deliveryStatusLabel
import com.example.localization.displayTimeSlot
import com.example.localization.localizedString
import com.example.localization.paymentPlanLabel
import com.example.models.ActivityType
import com.example.models.BottleAccountSummary
import com.example.models.DeliveryStatus
import com.example.models.PaymentSummary
import com.example.models.RecentActivity
import com.example.models.TodayDelivery
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun DeliveryStatusCard(
  delivery: TodayDelivery,
  onViewOrder: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val (statusBg, statusFg, dotColor) = when (delivery.status) {
    DeliveryStatus.DELIVERED -> Triple(
      extended.successContainer,
      extended.onSuccessContainer,
      extended.success,
    )
    DeliveryStatus.OUT_FOR_DELIVERY -> Triple(
      MaterialTheme.colorScheme.primaryContainer,
      MaterialTheme.colorScheme.primary,
      MaterialTheme.colorScheme.primary,
    )
    DeliveryStatus.SCHEDULED -> Triple(
      MaterialTheme.colorScheme.secondaryContainer,
      MaterialTheme.colorScheme.secondary,
      MaterialTheme.colorScheme.secondary,
    )
    DeliveryStatus.PENDING -> Triple(
      extended.warningContainer,
      extended.onWarningContainer,
      extended.warning,
    )
  }

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("delivery_status_card"),
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
    shadowElevation = 2.dp,
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val imageTileSize = if (maxWidth < 340.dp) 84.dp else 112.dp
      Column(modifier = Modifier.padding(18.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
          // Status Indicator Pill
          Surface(
            shape = CircleShape,
            color = statusBg,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(dotColor),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = strings.deliveryStatusLabel(delivery.status),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = statusFg,
                maxLines = 1,
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          Text(
            text = localizedString(R.string.delivery_card_title),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )

          Spacer(modifier = Modifier.height(4.dp))

          Text(
            text = strings.deliveryCardBottlesUnit(delivery.bottleCount),
            style = MaterialTheme.typography.headlineSmall.copy(
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
            ),
          )

          Spacer(modifier = Modifier.height(8.dp))

          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.Schedule,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = strings.displayTimeSlot(delivery.timeSlot, language),
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Spacer(modifier = Modifier.height(4.dp))

          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Outlined.LocalShipping,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = bidiLtr(delivery.riderLabel, language),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Crisp Water Bottle Illustration Container
        Surface(
          modifier = Modifier.size(imageTileSize),
          shape = RoundedCornerShape(22.dp),
          color = extended.bottleTileBg,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_delivery_bottle),
            contentDescription = localizedString(R.string.cd_delivery_bottle),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      HorizontalDivider(color = extended.subtleBorder, thickness = 1.dp)
      Spacer(modifier = Modifier.height(6.dp))

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .clip(MaterialTheme.shapes.small)
          .clickable(onClick = onViewOrder)
          .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = localizedString(R.string.delivery_card_action_track),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        Box(
          modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
        }
      }
      }
    }
  }
}

@Composable
fun QuickActionCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  iconTint: Color,
  iconBackground: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String? = null,
) {
  val extended = AquaFlowThemeTokens.extended

  Surface(
    modifier = modifier
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
      .clip(MaterialTheme.shapes.large)
      .clickable(onClick = onClick),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
    shadowElevation = 1.dp,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      horizontalAlignment = Alignment.Start,
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(iconBackground),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.size(22.dp),
        )
      }
      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun BottleBalanceCard(
  summary: BottleAccountSummary,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("bottle_balance_card"),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
    shadowElevation = 1.dp,
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        BottleMetricTile(
          label = localizedString(R.string.bottle_daily_qty),
          value = strings.bottlesPerDayShort(summary.dailyQuantity.toLong()),
          icon = Icons.Outlined.WaterDrop,
          tint = MaterialTheme.colorScheme.primary,
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.weight(1f),
        )
        BottleMetricTile(
          label = localizedString(R.string.bottle_extra_held),
          value = bidiLtr(summary.extraBottlesHeld.toString(), language),
          icon = Icons.Outlined.Inventory2,
          tint = MaterialTheme.colorScheme.secondary,
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.weight(1f),
        )
      }
      Spacer(modifier = Modifier.height(10.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        BottleMetricTile(
          label = localizedString(R.string.bottle_pending_empty),
          value = bidiLtr(summary.pendingEmptyBottles.toString(), language),
          icon = Icons.Outlined.Recycling,
          tint = extended.warning,
          containerColor = extended.warningContainer,
          modifier = Modifier.weight(1f),
        )
        BottleMetricTile(
          label = localizedString(R.string.bottle_account_balance),
          value = bidiLtr(summary.accountBalanceDisplay, language),
          icon = Icons.Outlined.AccountBalanceWallet,
          tint = extended.success,
          containerColor = extended.successContainer,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun BottleMetricTile(
  label: String,
  value: String,
  icon: ImageVector,
  tint: Color,
  containerColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.background,
    border = BorderStroke(0.5.dp, AquaFlowThemeTokens.extended.subtleBorder),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(containerColor),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(18.dp),
        )
      }
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun PaymentSummaryCard(
  summary: PaymentSummary,
  onViewBill: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("payment_summary_card"),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
    shadowElevation = 1.dp,
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(38.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.CalendarMonth,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = localizedString(R.string.payment_plan_label),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = strings.paymentPlanLabel(summary.paymentPlan),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }

        Surface(
          shape = CircleShape,
          color = extended.successContainer,
        ) {
          Text(
            text = bidiLtr(summary.billingPeriodLabel, language),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = extended.onSuccessContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(
          modifier = Modifier
            .weight(1f)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.background)
            .padding(12.dp),
        ) {
          Text(
            text = localizedString(R.string.payment_outstanding_label),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = bidiLtr(summary.outstandingDisplay, language),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }

        Column(
          modifier = Modifier
            .weight(1f)
            .clip(MaterialTheme.shapes.medium)
            .background(extended.successContainer)
            .padding(12.dp),
        ) {
          Text(
            text = localizedString(R.string.payment_advance_label),
            style = MaterialTheme.typography.bodySmall,
            color = extended.onSuccessContainer,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = bidiLtr(summary.advanceDisplay, language),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = extended.onSuccessContainer,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = strings.paymentsOwnerManagedNote,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(14.dp))

      PrimaryButton(
        text = localizedString(R.string.payment_view_bill),
        onClick = onViewBill,
        leadingIcon = Icons.Outlined.Payments,
        testTag = "view_bill_button",
      )
    }
  }
}

@Composable
fun RecentActivityItem(
  activity: RecentActivity,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val language = LocalAppLanguage.current
  val (icon, iconTint, iconBg, statusBg, statusFg) = when (activity.type) {
    ActivityType.DELIVERY -> ActivityVisuals(
      icon = Icons.Outlined.WaterDrop,
      tint = MaterialTheme.colorScheme.primary,
      bg = MaterialTheme.colorScheme.primaryContainer,
      statusBg = extended.successContainer,
      statusFg = extended.onSuccessContainer,
    )
    ActivityType.PAYMENT -> ActivityVisuals(
      icon = Icons.Outlined.Payments,
      tint = extended.success,
      bg = extended.successContainer,
      statusBg = MaterialTheme.colorScheme.primaryContainer,
      statusFg = MaterialTheme.colorScheme.primary,
    )
    ActivityType.BOTTLE_RETURN -> ActivityVisuals(
      icon = Icons.Outlined.Recycling,
      tint = extended.warning,
      bg = extended.warningContainer,
      statusBg = extended.warningContainer,
      statusFg = extended.onWarningContainer,
    )
  }

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.large)
      .clickable(onClick = onClick),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(iconBg),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.size(22.dp),
        )
      }

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = activity.title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = activity.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = bidiLtr(activity.dateLabel, language),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
        )
      }

      Spacer(modifier = Modifier.width(8.dp))

      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = bidiLtr(activity.metricLabel, language),
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
          shape = CircleShape,
          color = statusBg,
        ) {
          Text(
            text = activity.statusLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = statusFg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
          )
        }
      }
    }
  }
}

private data class ActivityVisuals(
  val icon: ImageVector,
  val tint: Color,
  val bg: Color,
  val statusBg: Color,
  val statusFg: Color,
)
