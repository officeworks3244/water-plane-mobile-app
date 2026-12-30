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
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AquaPrimaryButton(
          text = strings.actionOrderWater,
          onClick = { onNavigateTab(CustomerTab.ORDERS) },
          leadingIcon = Icons.Outlined.WaterDrop,
          modifier = Modifier.weight(1f),
          testTag = "home_primary_order_water",
        )
        AquaSecondaryButton(
          text = strings.ordersUrgentTileTitle,
          onClick = onOpenUrgentRequest,
          modifier = Modifier.weight(0.68f),
          testTag = "home_urgent_water_button",
        )
      }
    }

    // Bottle balance
    // 3. Bottle Information
    item {
      Column {
        SectionHeaderRow(title = strings.bottleAccountBalance)
        Spacer(modifier = Modifier.height(10.dp))
        BottleBalanceCard(summary = snapshot.bottleSummary)
      }
    }

    // 4. Payment Overview
    item {
      Column {
        SectionHeaderRow(title = strings.paymentOutstandingLabel)
        Spacer(modifier = Modifier.height(10.dp))
        PaymentSummaryCard(
          summary = snapshot.paymentSummary,
          onViewBill = { onNavigateTab(CustomerTab.PAYMENTS) },
        )
      }
    }

    item {
      Spacer(modifier = Modifier.height(8.dp))
    }
  }
  }
}
