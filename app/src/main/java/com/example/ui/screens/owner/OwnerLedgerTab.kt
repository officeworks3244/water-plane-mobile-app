package com.example.ui.screens.owner

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.components.AquaEmptyView
import com.example.components.AquaNoticeBanner
import com.example.localization.LocalAppLanguage
import com.example.localization.formatBidiPkr
import com.example.models.AuthNoticeKind
import com.example.models.CustomerProfileDoc
import com.example.models.CashCollectionDoc
import com.example.models.DeliveryDoc
import com.example.models.LedgerEntryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.PaymentDoc
import com.example.models.RiderProfileDoc
import com.example.models.formatDateOnly
import com.example.ui.theme.AquaFlowThemeTokens
import com.example.utils.OwnerExportUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerLedgerTabContent(
  ledgerEntries: List<LedgerEntryDoc>,
  payments: List<PaymentDoc>,
  customers: List<CustomerProfileDoc>,
  horizontalPadding: Dp,
  monthlyBills: List<MonthlyBillDoc> = emptyList(),
  riders: List<RiderProfileDoc> = emptyList(),
  deliveries: List<DeliveryDoc> = emptyList(),
  cashCollections: List<CashCollectionDoc> = emptyList(),
) {
  val extended = AquaFlowThemeTokens.extended
  val language = LocalAppLanguage.current
  val context = LocalContext.current

  val customerMap = remember(customers) { customers.associateBy { it.uid } }
  val customerNames = remember(customers) { customers.associate { it.uid to it.fullName.ifBlank { it.email } } }
  val areas = remember(customers) {
    customers.mapNotNull { it.area?.trim()?.takeIf(String::isNotEmpty) }.distinct().sorted()
  }
  val riderList = remember(riders) { riders.sortedBy { it.fullName.ifBlank { it.email }.lowercase() } }

  var query by rememberSaveable { mutableStateOf("") }
  var typeFilter by rememberSaveable { mutableStateOf("all") }
  var paidStatusFilter by rememberSaveable { mutableStateOf("all") } // all | paid | unpaid
  var selectedArea by rememberSaveable { mutableStateOf("") }
  var selectedRiderId by rememberSaveable { mutableStateOf("") }
  var fromDate by rememberSaveable { mutableStateOf("") }
  var toDate by rememberSaveable { mutableStateOf("") }
  var exportStatus by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

  val totalCollections = remember(payments, cashCollections) {
    payments.filter { it.status.equals("verified", true) || it.status.equals("recorded", true) }.sumOf { it.amount } +
      cashCollections.filter { it.cashReceivedFlag && !it.status.equals("flagged", true) }.sumOf { it.amountReceived.coerceAtLeast(0.0) }
  }
  val totalOutstanding = remember(monthlyBills) {
    monthlyBills.sumOf { it.remainingAmount.coerceAtLeast(0.0) }
  }
  val totalPaidBills = remember(monthlyBills) {
    monthlyBills.count { it.status.equals("paid", true) || it.remainingAmount <= 0.0 }
  }
  val totalUnpaidBills = remember(monthlyBills) {
    monthlyBills.count { !it.status.equals("paid", true) && it.remainingAmount > 0.0 }
  }

  val riderCustomerIds = remember(selectedRiderId, customers, deliveries) {
    if (selectedRiderId.isBlank()) null
    else buildSet<String> {
      customers.filter { it.assignedRiderId == selectedRiderId }.forEach { add(it.uid) }
      deliveries.filter { it.riderId == selectedRiderId }.forEach { add(it.customerId) }
    }
  }

  val filtered = remember(
    ledgerEntries, query, typeFilter, paidStatusFilter, selectedArea, riderCustomerIds, fromDate, toDate, customerNames, customerMap,
  ) {
    ledgerEntries.filter { entry ->
      val q = query.trim().lowercase()
      val cust = customerMap[entry.customerId]
      val cname = customerNames[entry.customerId].orEmpty().lowercase()
      val matchesQuery = q.isBlank() ||
        cname.contains(q) ||
        entry.description.lowercase().contains(q) ||
        entry.referenceId.orEmpty().lowercase().contains(q)
      val matchesType = typeFilter == "all" || entry.entryType.equals(typeFilter, true)
      val matchesArea = selectedArea.isBlank() || cust?.area?.trim().equals(selectedArea, true)
      val matchesRider = riderCustomerIds == null || entry.customerId in riderCustomerIds
      val isPaidEntry = entry.status.equals("verified", true) || entry.entryType.equals("verified_payment", true)
      val matchesPaid = when (paidStatusFilter) {
        "paid" -> isPaidEntry
        "unpaid" -> !isPaidEntry
        else -> true
      }
      val entryDate = entry.createdAt?.toDate()?.time?.let(::formatDateOnly).orEmpty()
      val matchesFrom = fromDate.isBlank() || (entryDate.isNotEmpty() && entryDate >= fromDate.trim())
      val matchesTo = toDate.isBlank() || (entryDate.isNotEmpty() && entryDate <= toDate.trim())
      matchesQuery && matchesType && matchesArea && matchesRider && matchesPaid && matchesFrom && matchesTo
    }
  }

  val filteredCashCollections = remember(
    cashCollections, query, typeFilter, paidStatusFilter, selectedArea, selectedRiderId, fromDate, toDate, customerMap,
  ) {
    cashCollections.filter { collection ->
      val q = query.trim().lowercase()
      val matchesQuery = q.isBlank() ||
        collection.customerDisplayName.lowercase().contains(q) ||
        collection.customerId.lowercase().contains(q) ||
        collection.referenceId.lowercase().contains(q) ||
        collection.note.orEmpty().lowercase().contains(q)
      val matchesType = typeFilter == "all" || collection.collectionType.equals(typeFilter, true)
      val matchesArea = selectedArea.isBlank() || customerMap[collection.customerId]?.area?.trim().equals(selectedArea, true)
      val matchesRider = selectedRiderId.isBlank() || collection.riderId == selectedRiderId
      val matchesPaid = when (paidStatusFilter) {
        "paid" -> collection.cashReceivedFlag && collection.amountReceived > 0.0
        "unpaid" -> !collection.cashReceivedFlag || collection.amountReceived <= 0.0
        else -> true
      }
      val matchesFrom = fromDate.isBlank() || collection.paymentDate >= fromDate.trim()
      val matchesTo = toDate.isBlank() || collection.paymentDate <= toDate.trim()
      matchesQuery && matchesType && matchesArea && matchesRider && matchesPaid && matchesFrom && matchesTo
    }.distinctBy { it.referenceId.ifBlank { it.id } }
  }

  val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
    if (uri != null) {
      val headers = listOf("Date", "Customer", "Area", "Type", "Method", "Status", "Amount (PKR)", "Reference", "Description")
      val ledgerRows = filtered.map { e ->
        val d = e.createdAt?.toDate()?.time?.let(::formatDateOnly).orEmpty()
        listOf(
          d,
          customerNames[e.customerId] ?: e.customerId,
          customerMap[e.customerId]?.area.orEmpty(),
          e.entryType,
          e.paymentMethod.orEmpty(),
          e.status,
          e.amount,
          e.referenceId.orEmpty(),
          e.description,
        )
      }
      val cashRows = filteredCashCollections.map { c ->
        listOf(
          c.paymentDate,
          customerNames[c.customerId] ?: c.customerDisplayName,
          customerMap[c.customerId]?.area.orEmpty(),
          c.collectionType,
          "cash",
          if (c.cashReceivedFlag) c.status else "not_received",
          c.amountReceived,
          c.referenceId,
          c.note.orEmpty().ifBlank { "Rider delivery cash collection" },
        )
      }
      val rows = ledgerRows + cashRows
      OwnerExportUtils.writeCsvToUri(context, uri, headers, rows)
        .onSuccess { exportStatus = "Excel-compatible CSV exported (${rows.size} rows)." to false }
        .onFailure { exportStatus = (it.localizedMessage ?: "CSV export failed.") to true }
    }
  }

  val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
    if (uri != null) {
      val ledgerLines = filtered.map { e ->
        val d = e.createdAt?.toDate()?.time?.let(::formatDateOnly).orEmpty()
        "$d | ${customerNames[e.customerId] ?: e.customerId} | ${e.entryType} | ${e.status} | PKR ${e.amount} | Ref: ${e.referenceId ?: "-"}"
      }
      val cashLines = filteredCashCollections.map { c ->
        "${c.paymentDate} | ${customerNames[c.customerId] ?: c.customerDisplayName} | ${c.collectionType} | ${if (c.cashReceivedFlag) c.status else "not_received"} | PKR ${c.amountReceived} | Ref: ${c.referenceId}"
      }
      val lines = ledgerLines + cashLines
      OwnerExportUtils.writePdfToUri(
        context = context,
        uri = uri,
        reportTitle = "AquaFlow Financial Ledger",
        subtitle = "Entries: ${filtered.size + filteredCashCollections.size} • Collections: PKR $totalCollections • Outstanding: PKR $totalOutstanding",
        sections = listOf("Filtered Ledger Entries" to lines),
      )
        .onSuccess { exportStatus = "PDF ledger exported (${lines.size} rows)." to false }
        .onFailure { exportStatus = (it.localizedMessage ?: "PDF export failed.") to true }
    }
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = horizontalPadding)
      .testTag("owner_ledger_list"),
    contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    item(key = "ledger_hdr") {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              "Financial Ledger (${filtered.size}/${ledgerEntries.size})",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
          }
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            OutlinedButton(
              onClick = { csvLauncher.launch("aquaflow_ledger_${formatDateOnly(System.currentTimeMillis())}.csv") },
              modifier = Modifier.heightIn(min = 48.dp).testTag("owner_ledger_export_csv"),
            ) {
              Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Excel CSV")
            }
            OutlinedButton(
              onClick = { pdfLauncher.launch("aquaflow_ledger_${formatDateOnly(System.currentTimeMillis())}.pdf") },
              modifier = Modifier.heightIn(min = 48.dp).testTag("owner_ledger_export_pdf"),
            ) {
              Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("PDF Report")
            }
          }
        }
      }
    }

    exportStatus?.let { (msg, isErr) ->
      item(key = "export_status") {
        AquaNoticeBanner(
          kind = if (isErr) AuthNoticeKind.ERROR else AuthNoticeKind.SUCCESS,
          title = if (isErr) "Export Failed" else "Export Complete",
          message = msg,
          onDismiss = { exportStatus = null },
        )
      }
    }

    item(key = "ledger_kpis") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, extended.subtleBorder), modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(10.dp)) {
              Text("Total Collections", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(formatBidiPkr(totalCollections, language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = extended.success)
            }
          }
          Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, extended.subtleBorder), modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(10.dp)) {
              Text("Total Outstanding", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(formatBidiPkr(totalOutstanding, language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
            }
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, extended.subtleBorder), modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(10.dp)) {
              Text("Paid Bills", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(totalPaidBills.toString(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = extended.success)
            }
          }
          Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, extended.subtleBorder), modifier = Modifier.weight(1f)) {
            Column(modifier = Modifier.padding(10.dp)) {
              Text("Unpaid Bills", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(totalUnpaidBills.toString(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
          }
        }
      }
    }

    item(key = "ledger_filters") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("Search customer, description, reference...", color = MaterialTheme.colorScheme.onSurfaceVariant) },
          leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
          singleLine = true,
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
          ),
          modifier = Modifier.fillMaxWidth().testTag("owner_ledger_search_input"),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = fromDate,
            onValueChange = { fromDate = it.take(10) },
            label = { Text("From (YYYY-MM-DD)") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surface,
              unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = toDate,
            onValueChange = { toDate = it.take(10) },
            label = { Text("To (YYYY-MM-DD)") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surface,
              unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
            modifier = Modifier.weight(1f),
          )
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("all" to "All Status", "paid" to "Paid", "unpaid" to "Unpaid").forEach { (k, label) ->
            FilterChip(
              selected = paidStatusFilter == k,
              onClick = { paidStatusFilter = k },
              label = { Text(label, fontWeight = FontWeight.SemiBold) },
              modifier = Modifier.heightIn(min = 48.dp),
            )
          }
          listOf("all" to "All Types", "verified_payment" to "Verified", "monthly_bill" to "Bills", "daily_sale" to "Daily", "advance_adjustment" to "Advance").forEach { (k, label) ->
            val isSel = typeFilter == k
            FilterChip(
              selected = isSel,
              onClick = { typeFilter = k },
              label = { Text(label, fontWeight = FontWeight.SemiBold) },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surface,
                labelColor = MaterialTheme.colorScheme.onSurface,
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
              modifier = Modifier.heightIn(min = 48.dp),
            )
          }
        }
        if (areas.isNotEmpty()) {
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = selectedArea.isBlank(), onClick = { selectedArea = "" }, label = { Text("All Areas") }, modifier = Modifier.heightIn(min = 48.dp))
            areas.forEach { area ->
              FilterChip(selected = selectedArea == area, onClick = { selectedArea = area }, label = { Text(area) }, modifier = Modifier.heightIn(min = 48.dp))
            }
          }
        }
        if (riderList.isNotEmpty()) {
          Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = selectedRiderId.isBlank(), onClick = { selectedRiderId = "" }, label = { Text("All Riders") }, modifier = Modifier.heightIn(min = 48.dp))
            riderList.forEach { rider ->
              FilterChip(
                selected = selectedRiderId == rider.uid,
                onClick = { selectedRiderId = rider.uid },
                label = { Text(rider.fullName.ifBlank { rider.email }) },
                modifier = Modifier.heightIn(min = 48.dp),
              )
            }
          }
        }
      }
    }

    if (filtered.isEmpty() && filteredCashCollections.isEmpty()) {
      item(key = "ledger_empty") {
        AquaEmptyView(title = "No Ledger Entries", subtitle = "Ledger transactions appear automatically as bills and verified payments are posted.")
      }
    } else {
      items(filteredCashCollections, key = { "cash_${it.id.ifBlank { it.referenceId }}" }) { collection ->
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                customerNames[collection.customerId] ?: collection.customerDisplayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
              )
              Text(
                formatBidiPkr(collection.amountReceived, language),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (collection.cashReceivedFlag) extended.success else MaterialTheme.colorScheme.error,
              )
            }
            Text(
              if (collection.cashReceivedFlag) "Rider cash collection • ${collection.status}"
              else "Cash not received • ${collection.status}",
              style = MaterialTheme.typography.bodySmall,
            )
            Text(
              listOf(collection.paymentDate, collection.collectionType, "Rider: ${riders.firstOrNull { it.uid == collection.riderId }?.fullName ?: collection.riderId}", "Ref: ${collection.referenceId}")
                .joinToString(" • "),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      items(filtered, key = { it.id.ifBlank { "${it.customerId}_${it.referenceId}" } }) { entry ->
        val area = customerMap[entry.customerId]?.area.orEmpty()
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(customerNames[entry.customerId] ?: entry.customerId, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
              Text(formatBidiPkr(entry.amount, language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Text(entry.description, style = MaterialTheme.typography.bodySmall)
            val meta = listOfNotNull(
              entry.entryType,
              entry.status,
              area.takeIf(String::isNotBlank),
              entry.paymentMethod?.takeIf(String::isNotBlank),
              entry.referenceId?.takeIf(String::isNotBlank)?.let { "Ref: $it" },
            ).joinToString(" • ")
            Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }
  }
}
