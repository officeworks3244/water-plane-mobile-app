package com.example.ui.screens.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.components.AquaEmptyView
import com.example.components.AquaNoticeBanner
import com.example.components.AquaPrimaryButton
import com.example.models.AuthNoticeKind
import com.example.models.BottleBalanceDoc
import com.example.models.CustomerProfileDoc
import com.example.models.DailyStockRecordDoc
import com.example.models.DeliveryDoc
import com.example.models.OwnerCalculations
import com.example.models.RiderDutyRecordDoc
import com.example.models.RiderProfileDoc
import com.example.models.formatDateOnly
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun OwnerStockTabContent(
  stockRecords: List<DailyStockRecordDoc>,
  riders: List<RiderProfileDoc>,
  deliveries: List<DeliveryDoc>,
  dutyRecords: List<RiderDutyRecordDoc>,
  customers: List<CustomerProfileDoc>,
  bottleBalances: List<BottleBalanceDoc>,
  isProcessing: Boolean,
  horizontalPadding: Dp,
  onSavePlantStock: (date: String, filled: Long, empty: Long, damaged: Long) -> Unit,
  onRecordRiderStock: (riderId: String, loaded: Long, returned: Long?) -> Unit,
  lowStockThreshold: Long = 20L,
) {
  val extended = AquaFlowThemeTokens.extended
  val customerNames = remember(customers) { customers.associate { it.uid to it.fullName.ifBlank { it.email } } }
  val latest = stockRecords.maxByOrNull { it.recordDate }
  val isLowStock = latest != null && latest.filledBottles <= lowStockThreshold.coerceAtLeast(1L)
  val discrepancyRiders = remember(riders, deliveries, dutyRecords) {
    riders.count { r ->
      val latestDuty = dutyRecords.filter { it.riderId == r.uid }.maxByOrNull { it.dutyDate }
      !OwnerCalculations.computeRiderStockReconciliation(r, deliveries, latestDuty).isBalanced
    }
  }
  var showPlantDialog by remember { mutableStateOf(false) }
  var riderStockTarget by remember { mutableStateOf<RiderProfileDoc?>(null) }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("owner_stock_list"),
    contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item(key = "plant_summary") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ConsoleSectionHeader(
          title = "Plant Bottle Stock",
          count = stockRecords.size,
          actionLabel = "Record",
          onActionClick = { showPlantDialog = true },
          actionTestTag = "owner_record_plant_stock_button",
        )
        if (latest == null) {
          Text("No daily plant stock record yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
          Text("Latest (${latest.recordDate}): Filled ${latest.filledBottles} • Empty ${latest.emptyBottles} • Damaged ${latest.damagedBottles}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        if (isLowStock && latest != null) {
          AquaNoticeBanner(
            kind = AuthNoticeKind.WARNING,
            title = "Low Stock Shortage Alert",
            message = "Filled bottle stock (${latest.filledBottles}) is at or below the alert threshold ($lowStockThreshold). Refill production soon.",
            testTag = "owner_low_stock_alert_banner",
          )
        }
        if (discrepancyRiders > 0) {
          AquaNoticeBanner(
            kind = AuthNoticeKind.ERROR,
            title = "Rider Stock Discrepancy Warning",
            message = "$discrepancyRiders rider(s) have a mismatch between loaded, delivered, and returned bottles.",
            testTag = "owner_rider_discrepancy_alert_banner",
          )
        }
      }
    }

    item(key = "rider_recon_heading") {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          "Rider Stock Reconciliation (Loaded = Delivered + Returned)",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }
    }

    if (riders.isEmpty()) {
      item(key = "no_riders_stock") {
        AquaEmptyView(
          title = "No Riders Yet",
          subtitle = "Add riders to track loaded, delivered, and returned bottle stock.",
        )
      }
    } else {
      items(riders, key = { "recon_${it.uid}" }) { rider ->
        val latestDuty = dutyRecords.filter { it.riderId == rider.uid }.maxByOrNull { it.dutyDate }
        val recon = OwnerCalculations.computeRiderStockReconciliation(rider, deliveries, latestDuty)
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(recon.riderName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
              TextButton(onClick = { riderStockTarget = rider }, enabled = !isProcessing, modifier = Modifier.heightIn(min = 48.dp)) { Text("Update") }
            }
            Text("Loaded: ${recon.loadedFullBottles} | Delivered: ${recon.fullDelivered} | Returned: ${recon.returnedFullBottles} | Empties: ${recon.emptiesCollected}", style = MaterialTheme.typography.bodySmall)
            Text(
              text = if (recon.isBalanced) "Balanced (0 discrepancy)" else "Discrepancy: ${recon.discrepancy} bottle(s)",
              style = MaterialTheme.typography.labelSmall,
              color = if (recon.isBalanced) extended.success else MaterialTheme.colorScheme.error,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
    }

    item(key = "customer_empties_heading") {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 4.dp),
      ) {
        Text(
          "Customer-Wise Pending Empty Bottles",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }
    }

    val pendingBalances = bottleBalances.filter { it.pendingEmptyBottles > 0L || it.extraBottlesHeld > 0L }
    if (pendingBalances.isEmpty()) {
      item(key = "no_pending_empties") {
        AquaEmptyView(
          title = "No Pending Empties",
          subtitle = "All customers currently have 0 pending empty bottles.",
        )
      }
    } else {
      items(pendingBalances, key = { "bal_${it.customerId}" }) { bal ->
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(customerNames[bal.customerId] ?: bal.customerId, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("Pending: ${bal.pendingEmptyBottles} • Extra: ${bal.extraBottlesHeld}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }
  }

  if (showPlantDialog) {
    var date by rememberSaveable { mutableStateOf(formatDateOnly(System.currentTimeMillis())) }
    var filled by rememberSaveable { mutableStateOf((latest?.filledBottles ?: 0L).toString()) }
    var empty by rememberSaveable { mutableStateOf((latest?.emptyBottles ?: 0L).toString()) }
    var damaged by rememberSaveable { mutableStateOf((latest?.damagedBottles ?: 0L).toString()) }
    AlertDialog(
      onDismissRequest = { showPlantDialog = false },
      properties = DialogProperties(usePlatformDefaultWidth = false),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 480.dp),
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Record Daily Plant Stock", fontWeight = FontWeight.Bold) },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(filled, { filled = it }, label = { Text("Filled Bottles") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(empty, { empty = it }, label = { Text("Empty Bottles") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(damaged, { damaged = it }, label = { Text("Damaged Bottles") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            showPlantDialog = false
            onSavePlantStock(date.trim(), filled.toLongOrNull() ?: 0L, empty.toLongOrNull() ?: 0L, damaged.toLongOrNull() ?: 0L)
          },
          modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Save", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { showPlantDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } },
    )
  }

  riderStockTarget?.let { rider ->
    var loaded by rememberSaveable { mutableStateOf(rider.loadedFullBottles.toString()) }
    var returned by rememberSaveable { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { riderStockTarget = null },
      properties = DialogProperties(usePlatformDefaultWidth = false),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 480.dp),
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Update Rider Stock — ${rider.fullName}", fontWeight = FontWeight.Bold) },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(loaded, { loaded = it }, label = { Text("Loaded Full Bottles") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(returned, { returned = it }, label = { Text("Returned Full Bottles") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            riderStockTarget = null
            onRecordRiderStock(rider.uid, loaded.toLongOrNull() ?: 0L, returned.toLongOrNull())
          },
          modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Save", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { riderStockTarget = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } },
    )
  }
}
