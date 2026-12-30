package com.example.ui.screens.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.components.AquaNoticeBanner
import com.example.components.AquaPrimaryButton
import com.example.components.AquaSecondaryButton
import com.example.components.BottleBalanceCard
import com.example.components.DeliveryStatusCard
import com.example.components.OrderCountdownCard
import com.example.components.PaymentSummaryCard
import com.example.components.QuickActionCard
import com.example.components.RecentActivityItem
import com.example.components.SectionHeaderRow
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppStrings
import com.example.localization.localizedString
import com.example.models.AuthNoticeKind
import com.example.models.CustomerDashboardSnapshot
import com.example.models.CustomerTab
import com.example.models.OrderListItem
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun CustomerHomeDashboardContent(
  snapshot: CustomerDashboardSnapshot,
  statusMessage: String?,
  isStatusError: Boolean = false,
  onDismissStatus: () -> Unit,
  onNavigateTab: (CustomerTab) -> Unit,
  onOpenComplaint: () -> Unit,
  modifier: Modifier = Modifier,
  activeOrder: OrderListItem? = null,
  onOpenOrderDetails: (OrderListItem) -> Unit = {},
  onOpenUrgentRequest: () -> Unit = {},
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 14.dp, standard = 20.dp, expanded = 24.dp)

    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .align(Alignment.TopCenter)
        .testTag("customer_home_list"),
      contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
    if (statusMessage != null) {
      item {
        AquaNoticeBanner(
          kind = if (isStatusError) AuthNoticeKind.ERROR else AuthNoticeKind.SUCCESS,
          title = strings.updateBannerTitle,
          message = statusMessage,
          onDismiss = onDismissStatus,
        )
      }
    }

    // 1. Live active order countdown + large primary action
    if (activeOrder != null) {
      item {
        OrderCountdownCard(order = activeOrder)
      }
    }

    item {
      DeliveryStatusCard(
        delivery = snapshot.todayDelivery,
        onViewOrder = {
          if (activeOrder != null) onOpenOrderDetails(activeOrder)
          else onNavigateTab(CustomerTab.ORDERS)
        },
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AquaPrimaryButton(
          text = "Order Water",
          onClick = { onNavigateTab(CustomerTab.ORDERS) },
          leadingIcon = Icons.Outlined.WaterDrop,
          modifier = Modifier.weight(1f),
          testTag = "home_primary_order_water",
        )
        AquaSecondaryButton(
          text = "Urgent",
          onClick = onOpenUrgentRequest,
          modifier = Modifier.weight(0.68f),
          testTag = "home_urgent_water_button",
        )
      }
    }

    // 2. Quick Actions Grid (2x2)
    item {
      Column {
        SectionHeaderRow(title = localizedString(R.string.section_quick_actions))
        Spacer(modifier = Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          QuickActionCard(
            title = localizedString(R.string.action_order_water),
            subtitle = localizedString(R.string.action_order_water_sub),
            icon = Icons.Outlined.WaterDrop,
            iconTint = MaterialTheme.colorScheme.primary,
            iconBackground = MaterialTheme.colorScheme.primaryContainer,
            onClick = { onNavigateTab(CustomerTab.ORDERS) },
            modifier = Modifier.weight(1f),
            testTag = "quick_action_order_water",
          )
          QuickActionCard(
            title = localizedString(R.string.action_payment_bills),
            subtitle = localizedString(R.string.action_payment_bills_sub),
            icon = Icons.Outlined.Payments,
            iconTint = extended.success,
            iconBackground = extended.successContainer,
            onClick = { onNavigateTab(CustomerTab.PAYMENTS) },
            modifier = Modifier.weight(1f),
            testTag = "quick_action_payments",
          )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          QuickActionCard(
            title = localizedString(R.string.action_delivery_history),
            subtitle = localizedString(R.string.action_delivery_history_sub),
            icon = Icons.Outlined.History,
            iconTint = MaterialTheme.colorScheme.secondary,
            iconBackground = MaterialTheme.colorScheme.secondaryContainer,
            onClick = { onNavigateTab(CustomerTab.HISTORY) },
            modifier = Modifier.weight(1f),
            testTag = "quick_action_history",
          )
          QuickActionCard(
            title = localizedString(R.string.action_raise_complaint),
            subtitle = localizedString(R.string.action_raise_complaint_sub),
            icon = Icons.Outlined.SupportAgent,
            iconTint = extended.warning,
            iconBackground = extended.warningContainer,
            onClick = onOpenComplaint,
            modifier = Modifier.weight(1f),
            testTag = "quick_action_complaint",
          )
        }
      }
    }

    // 3. Bottle Information
    item {
      Column {
        SectionHeaderRow(title = localizedString(R.string.section_bottle_info))
        Spacer(modifier = Modifier.height(10.dp))
        BottleBalanceCard(summary = snapshot.bottleSummary)
      }
    }

    // 4. Payment Overview
    item {
      Column {
        SectionHeaderRow(title = localizedString(R.string.section_payment_overview))
        Spacer(modifier = Modifier.height(10.dp))
        PaymentSummaryCard(
          summary = snapshot.paymentSummary,
          onViewBill = { onNavigateTab(CustomerTab.PAYMENTS) },
        )
      }
    }

    // 5. Recent Activity Header
    item {
      SectionHeaderRow(
        title = localizedString(R.string.section_recent_activity),
        actionLabel = localizedString(R.string.section_view_all),
        onAction = { onNavigateTab(CustomerTab.HISTORY) },
      )
    }

    // Recent Activity Items or honest empty state
    if (snapshot.recentActivities.isEmpty()) {
      item {
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_home_empty_activity"),
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Outlined.History,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = strings.stateEmptyTitle,
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = strings.stateEmptySubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
      }
    } else {
      items(
        items = snapshot.recentActivities.take(5),
        key = { it.id },
      ) { activity ->
        RecentActivityItem(
          activity = activity,
          onClick = { onNavigateTab(CustomerTab.HISTORY) },
        )
      }
    }

    item {
      Spacer(modifier = Modifier.height(8.dp))
    }
  }
  }
}
