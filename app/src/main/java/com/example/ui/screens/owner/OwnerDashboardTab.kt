package com.example.ui.screens.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.PriorityHigh
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.components.AquaEmptyView
import com.example.localization.LocalAppLanguage
import com.example.localization.formatBidiPkr
import com.example.models.DashboardKpiSummary
import com.example.models.RiderProfileDoc
import com.example.ui.theme.AquaFlowThemeTokens
import com.example.viewmodels.OwnerConsoleTab

@Composable
fun OwnerDashboardTabContent(
  kpis: DashboardKpiSummary,
  riders: List<RiderProfileDoc>,
  horizontalPadding: Dp,
  onNavigateTab: (OwnerConsoleTab) -> Unit,
) {
  val extended = AquaFlowThemeTokens.extended
  val language = LocalAppLanguage.current
  val kpiTiles = remember(kpis, language) {
    listOf(
      KpiCardData("Total Customers", "${kpis.totalCustomers} (${kpis.activeCustomers} active)", Icons.Outlined.Group, Color(0xFF1677D2), OwnerConsoleTab.CUSTOMERS),
      KpiCardData("Active Riders", "${kpis.activeRiders} (${kpis.onDutyRiders} on duty)", Icons.Outlined.LocalShipping, Color(0xFF00838F), OwnerConsoleTab.RIDERS),
      KpiCardData("Today's Orders", "${kpis.todayOrders}", Icons.Outlined.Schedule, Color(0xFF1565C0), OwnerConsoleTab.ORDERS),
      KpiCardData("Completed Deliveries", "${kpis.completedDeliveries}", Icons.Outlined.CheckCircle, extended.success, OwnerConsoleTab.DELIVERIES),
      KpiCardData("Pending Deliveries", "${kpis.pendingDeliveries}", Icons.Outlined.PendingActions, Color(0xFFEF6C00), OwnerConsoleTab.DELIVERIES),
      KpiCardData("Failed Deliveries", "${kpis.failedDeliveries}", Icons.Outlined.ErrorOutline, Color(0xFFC62828), OwnerConsoleTab.DELIVERIES),
      KpiCardData("Daily Collections", formatBidiPkr(kpis.dailyCollectionsAmount, language), Icons.Outlined.AccountBalanceWallet, extended.success, OwnerConsoleTab.LEDGER),
      KpiCardData("Monthly Billing", formatBidiPkr(kpis.monthlyBilledAmount, language), Icons.Outlined.ReceiptLong, Color(0xFF1677D2), OwnerConsoleTab.BILLING),
      KpiCardData("Outstanding Amount", formatBidiPkr(kpis.outstandingAmount, language), Icons.Outlined.AccountBalanceWallet, Color(0xFFD84315), OwnerConsoleTab.LEDGER),
      KpiCardData("Full Bottle Stock", "${kpis.fullBottleStock}", Icons.Outlined.Inventory2, Color(0xFF0277BD), OwnerConsoleTab.STOCK),
      KpiCardData("Pending Empties", "${kpis.emptyBottlePendingBalance}", Icons.Outlined.WaterDrop, Color(0xFF00695C), OwnerConsoleTab.STOCK),
      KpiCardData("Payment Approvals", "${kpis.pendingPaymentApprovals}", Icons.Outlined.PendingActions, Color(0xFF6A1B9A), OwnerConsoleTab.APPROVALS),
      KpiCardData("Open Complaints", "${kpis.openComplaints}", Icons.Outlined.ReportProblem, Color(0xFFC62828), OwnerConsoleTab.COMPLAINTS),
      KpiCardData("Urgent Requests", "${kpis.pendingUrgentRequests}", Icons.Outlined.PriorityHigh, Color(0xFFEF6C00), OwnerConsoleTab.COMPLAINTS),
    )
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val columns = when {
      maxWidth < 300.dp -> 1
      maxWidth < 620.dp -> 2
      else -> 3
    }
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .testTag("owner_dashboard_list"),
      contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      item(key = "header") {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Plant Overview (Live Firestore Data)",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          )
        }
      }

      val grouped = kpiTiles.chunked(columns)
      items(grouped.indices.toList(), key = { "row_$it" }) { rowIdx ->
        val rowCards = grouped[rowIdx]
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          rowCards.forEach { card ->
            DashboardKpiCard(
              data = card,
              modifier = Modifier.weight(1f),
              onClick = { onNavigateTab(card.targetTab) },
            )
          }
          repeat(columns - rowCards.size) {
            Surface(modifier = Modifier.weight(1f), color = Color.Transparent) {}
          }
        }
      }

    item(key = "rider_duty_heading") {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 4.dp),
      ) {
        Text(
          text = "Rider Duty Status",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }
    }

    if (riders.isEmpty()) {
      item(key = "riders_empty") {
        AquaEmptyView(
          title = "No Riders Added Yet",
          subtitle = "Create a rider account in the Riders tab to monitor live duty status.",
        )
      }
    } else {
      items(riders, key = { "duty_${it.uid}" }) { rider ->
        val onDuty = rider.dutyStatus.equals("on_duty", ignoreCase = true)
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
          modifier = Modifier
            .fillMaxWidth()
            .clickable { onNavigateTab(OwnerConsoleTab.RIDERS) },
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 56.dp)
              .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = rider.fullName.ifBlank { rider.email },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "${rider.assignedArea.ifBlank { "No area" }} • Loaded: ${rider.loadedFullBottles}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = if (onDuty) extended.successContainer else MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Text(
                text = if (onDuty) "On Duty" else "Off Duty",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (onDuty) extended.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          }
        }
      }
    }
  }
  }
}

private data class KpiCardData(
  val title: String,
  val value: String,
  val icon: ImageVector,
  val accent: Color,
  val targetTab: OwnerConsoleTab,
)

@Composable
private fun DashboardKpiCard(
  data: KpiCardData,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val extended = AquaFlowThemeTokens.extended
  Surface(
    modifier = modifier
      .heightIn(min = 84.dp)
      .clickable(onClick = onClick)
      .testTag("owner_kpi_${data.title.lowercase().replace(" ", "_").replace("'", "")}"),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
    shadowElevation = 2.dp,
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = data.icon,
        contentDescription = null,
        tint = data.accent,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = data.value,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = data.title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
