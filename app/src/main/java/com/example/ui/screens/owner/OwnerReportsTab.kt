package com.example.ui.screens.owner

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.components.AquaNoticeBanner
import com.example.models.AuthNoticeKind
import com.example.models.BottleBalanceDoc
import com.example.models.CashCollectionDoc
import com.example.models.ComplaintDoc
import com.example.models.CustomerProfileDoc
import com.example.models.DailyStockRecordDoc
import com.example.models.DeliveryDoc
import com.example.models.LedgerEntryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.OrderDoc
import com.example.models.OwnerCalculations
import com.example.models.PaymentDoc
import com.example.models.RiderCashHandoverDoc
import com.example.models.RiderProfileDoc
import com.example.models.UrgentRequestDoc
import com.example.models.formatDateOnly
import com.example.ui.theme.AquaFlowThemeTokens
import com.example.utils.OwnerExportUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerReportsTabContent(
  customers: List<CustomerProfileDoc>,
  riders: List<RiderProfileDoc>,
  orders: List<OrderDoc>,
  deliveries: List<DeliveryDoc>,
  payments: List<PaymentDoc>,
  monthlyBills: List<MonthlyBillDoc>,
  cashCollections: List<CashCollectionDoc>,
  handovers: List<RiderCashHandoverDoc>,
  bottleBalances: List<BottleBalanceDoc>,
  stockRecords: List<DailyStockRecordDoc>,
  ledgerEntries: List<LedgerEntryDoc>,
  complaints: List<ComplaintDoc>,
  urgentRequests: List<UrgentRequestDoc>,
  horizontalPadding: Dp,
) {
  val extended = AquaFlowThemeTokens.extended
  val context = LocalContext.current
  val today = remember { formatDateOnly(System.currentTimeMillis()) }
  var exportStatus by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
  var pendingCsv by remember { mutableStateOf<Pair<List<String>, List<List<Any?>>>?>(null) }
  var pendingPdf by remember { mutableStateOf<Triple<String, String, List<Pair<String, List<String>>>>?>(null) }

  val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
    val payload = pendingCsv
    pendingCsv = null
    if (uri != null && payload != null) {
      OwnerExportUtils.writeCsvToUri(context, uri, payload.first, payload.second)
        .onSuccess { exportStatus = "Excel-compatible CSV exported successfully." to false }
        .onFailure { exportStatus = (it.localizedMessage ?: "CSV export failed.") to true }
    }
  }

  val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
    val payload = pendingPdf
    pendingPdf = null
    if (uri != null && payload != null) {
      OwnerExportUtils.writePdfToUri(context, uri, payload.first, payload.second, payload.third)
        .onSuccess { exportStatus = "PDF report exported successfully." to false }
        .onFailure { exportStatus = (it.localizedMessage ?: "PDF export failed.") to true }
    }
  }

  val reportCards = remember(
    customers, riders, orders, deliveries, payments, monthlyBills,
    cashCollections, handovers, bottleBalances, stockRecords, ledgerEntries, complaints, urgentRequests,
  ) {
    listOf(
      ReportDef("Daily Deliveries", "${deliveries.size} records",
        headers = listOf("ID", "Date", "Customer", "Rider", "Requested", "Delivered", "Empties", "Status"),
        rows = deliveries.map { listOf(it.id, it.deliveryDate, it.customerDisplayName ?: it.customerId, it.riderId, it.requestedQuantity, it.bottlesDelivered, it.emptiesCollected, it.status) }),
      ReportDef("Rider Performance", "${riders.size} riders",
        headers = listOf("Rider", "Area", "Duty", "Assigned", "Completed", "Partial", "Failed", "Delivered", "Rate%"),
        rows = riders.map {
          val m = OwnerCalculations.computeRiderPerformance(it, orders, deliveries)
          listOf(m.riderName, m.assignedArea, m.dutyStatus, m.assignedOrders, m.completedDeliveries, m.partialDeliveries, m.failedDeliveries, m.bottlesDelivered, m.completionRatePercent)
        }),
      ReportDef("Customer Activity", "${customers.size} customers",
        headers = listOf("Name", "Email", "Area", "Plan", "DailyQty", "Rate", "Status"),
        rows = customers.map { listOf(it.fullName, it.email, it.area, it.paymentPlan, it.dailyBottleQuantity, it.bottleRate, it.accountStatus) }),
      ReportDef("Bottle Stock", "${stockRecords.size} records",
        headers = listOf("Date", "Filled", "Empty", "Damaged"),
        rows = stockRecords.map { listOf(it.recordDate, it.filledBottles, it.emptyBottles, it.damagedBottles) }),
      ReportDef("Empty Reconciliation", "${bottleBalances.size} customers",
        headers = listOf("CustomerID", "DailyQty", "ExtraHeld", "PendingEmpties"),
        rows = bottleBalances.map { listOf(it.customerId, it.dailyQuantity, it.extraBottlesHeld, it.pendingEmptyBottles) }),
      ReportDef("Daily Collections", "${payments.size + cashCollections.size} records",
        headers = listOf("Source", "Date", "CustomerID", "Type", "Amount", "Status"),
        rows = payments.map { listOf("Payment", it.paymentDate, it.customerId, it.collectionType, it.amount, it.status) } +
          cashCollections.map { listOf("RiderCash", it.paymentDate, it.customerId, it.collectionType, it.amountReceived, it.status) }),
      ReportDef("Monthly Bills", "${monthlyBills.size} bills",
        headers = listOf("Month", "Customer", "Bottles", "Rate", "Charges", "PrevDue", "Adjustments", "FinalPayable", "Paid", "Remaining", "Source", "Status"),
        rows = monthlyBills.map { listOf(it.billingMonth, it.customerName ?: it.customerId, it.totalBottles, it.appliedRate, it.totalAmount, it.previousOutstandingBalance, it.adjustmentsAmount, it.effectiveFinalPayable, it.paidAmount, it.remainingAmount, it.generationSource, it.status) }),
      ReportDef("Outstanding Balances", "${monthlyBills.count { it.remainingAmount > 0 }} open bills",
        headers = listOf("Customer", "Month", "FinalPayable", "Paid", "Remaining", "DueDate", "Status"),
        rows = monthlyBills.filter { it.remainingAmount > 0 }.map { listOf(it.customerName ?: it.customerId, it.billingMonth, it.effectiveFinalPayable, it.paidAmount, it.remainingAmount, it.dueDate, it.status) }),
      ReportDef("Rider Cash Handovers", "${handovers.size} handovers",
        headers = listOf("Date", "RiderID", "DailyExpected", "MonthlyExpected", "HandedOver", "Diff", "Status"),
        rows = handovers.map { listOf(it.handoverDate, it.riderId, it.dailySaleCashExpected, it.monthlyBillCashExpected, it.actualCashHandedOver, it.differenceAmount, it.status) }),
      ReportDef("Complaints & Urgent", "${complaints.size} complaints / ${urgentRequests.size} urgent",
        headers = listOf("Kind", "ID", "CustomerID", "Detail", "Status"),
        rows = complaints.map { listOf("Complaint", it.id, it.customerId, "${it.category}: ${it.message}", it.status) } +
          urgentRequests.map { listOf("Urgent", it.id, it.customerId, "${it.bottleQuantity} bottles - ${it.reason.orEmpty()}", it.status) }),
    )
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("owner_reports_list"),
    contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item(key = "rep_hdr") {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        shadowElevation = 1.dp,
      ) {
        Text(
          text = "Reports & Exports (PDF / Excel CSV)",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }
    }
    if (exportStatus != null) {
      item(key = "rep_status") {
        AquaNoticeBanner(
          kind = if (exportStatus!!.second) AuthNoticeKind.ERROR else AuthNoticeKind.SUCCESS,
          title = if (exportStatus!!.second) "Export Failed" else "Export Complete",
          message = exportStatus!!.first,
          onDismiss = { exportStatus = null },
        )
      }
    }
    items(reportCards.size, key = { "rep_$it" }) { idx ->
      val r = reportCards[idx]
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(r.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Text(r.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            TextButton(
              onClick = {
                pendingCsv = r.headers to r.rows
                csvLauncher.launch("${r.title.lowercase().replace(" ", "_")}_$today.csv")
              },
              modifier = Modifier.heightIn(min = 48.dp).testTag("export_csv_$idx"),
            ) {
              Icon(Icons.Outlined.TableChart, contentDescription = null)
              Text("  Excel CSV")
            }
            TextButton(
              onClick = {
                val lines = r.rows.map { row -> r.headers.zip(row).joinToString(" | ") { "${it.first}: ${it.second ?: "-"}" } }
                pendingPdf = Triple(r.title, "Generated on $today • ${r.rows.size} row(s)", listOf(r.title to lines))
                pdfLauncher.launch("${r.title.lowercase().replace(" ", "_")}_$today.pdf")
              },
              modifier = Modifier.heightIn(min = 48.dp).testTag("export_pdf_$idx"),
            ) {
              Icon(Icons.Outlined.Description, contentDescription = null)
              Text("  PDF")
            }
          }
        }
      }
    }
  }
}

private data class ReportDef(
  val title: String,
  val summary: String,
  val headers: List<String>,
  val rows: List<List<Any?>>,
)
