package com.example.ui.screens.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.components.AquaEmptyView
import com.example.components.AquaPrimaryButton
import com.example.models.BottleBalanceDoc
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.PaymentDoc
import com.example.models.RiderProfileDoc
import com.example.ui.theme.AquaFlowThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerCustomersTabContent(
  customers: List<CustomerProfileDoc>,
  riders: List<RiderProfileDoc>,
  deliveries: List<DeliveryDoc>,
  bottleBalances: List<BottleBalanceDoc>,
  monthlyBills: List<MonthlyBillDoc>,
  payments: List<PaymentDoc>,
  isProcessing: Boolean,
  horizontalPadding: Dp,
  onSaveCustomer: (CustomerProfileDoc, Boolean) -> Unit,
  onToggleStatus: (String, String) -> Unit,
  onAssignRider: (CustomerProfileDoc, RiderProfileDoc) -> Unit,
) {
  val extended = AquaFlowThemeTokens.extended
  var query by rememberSaveable { mutableStateOf("") }
  var planFilter by rememberSaveable { mutableStateOf("all") }
  var showFormDialog by remember { mutableStateOf(false) }
  var editingCustomer by remember { mutableStateOf<CustomerProfileDoc?>(null) }
  var detailTarget by remember { mutableStateOf<CustomerProfileDoc?>(null) }
  var assignTarget by remember { mutableStateOf<CustomerProfileDoc?>(null) }

  val riderNameMap = remember(riders) { riders.associate { it.uid to it.fullName.ifBlank { it.email } } }
  val filtered = remember(customers, query, planFilter) {
    customers.filter { c ->
      val q = query.trim().lowercase()
      val matchesQuery = q.isBlank() ||
        c.fullName.lowercase().contains(q) ||
        c.email.lowercase().contains(q) ||
        c.area.orEmpty().lowercase().contains(q) ||
        c.phone.orEmpty().lowercase().contains(q)
      val matchesPlan = planFilter == "all" || c.paymentPlan.equals(planFilter, true) ||
        (planFilter == "inactive" && !c.accountStatus.equals("active", true))
      matchesQuery && matchesPlan
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = horizontalPadding, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, extended.subtleBorder),
      shadowElevation = 1.dp,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Customers (${customers.size})",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Manage plans, rates, addresses & rider assignments",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        AquaPrimaryButton(
          text = "Add",
          onClick = {
            editingCustomer = null
            showFormDialog = true
          },
          leadingIcon = Icons.Outlined.Add,
          testTag = "owner_add_customer_button",
        )
      }
    }

    OutlinedTextField(
      value = query,
      onValueChange = { query = it },
      placeholder = { Text("Search name, email, area, phone...") },
      leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
      singleLine = true,
      colors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
        focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
      ),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("owner_customer_search_input"),
    )

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      listOf("all" to "All", "daily" to "Daily", "monthly" to "Monthly", "inactive" to "Suspended").forEach { (key, label) ->
        FilterChip(
          selected = planFilter == key,
          onClick = { planFilter = key },
          label = { Text(label) },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
          border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = planFilter == key,
            borderColor = MaterialTheme.colorScheme.outline,
            selectedBorderColor = MaterialTheme.colorScheme.primary,
          ),
          modifier = Modifier.heightIn(min = 48.dp),
        )
      }
    }

    if (filtered.isEmpty()) {
      AquaEmptyView(
        title = "No Customers Found",
        subtitle = "Add a customer or adjust your search filter.",
      )
    } else {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .testTag("owner_customers_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(filtered, key = { it.uid }) { cust ->
          val isActive = cust.accountStatus.equals("active", true)
          val bal = bottleBalances.firstOrNull { it.customerId == cust.uid }
          val assignedName = cust.assignedRiderId?.let { riderNameMap[it] } ?: "Unassigned"
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.subtleBorder),
            shadowElevation = 1.dp,
            modifier = Modifier
              .fillMaxWidth()
              .clickable { detailTarget = cust }
              .testTag("owner_customer_card_${cust.uid}"),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(cust.fullName.ifBlank { cust.email }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                  Text("${cust.area.orEmpty().ifBlank { "No area" }} • ${cust.paymentPlan.replaceFirstChar { it.uppercase() }} • ${cust.dailyBottleQuantity}/day", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text("Rate: PKR ${cust.bottleRate.toInt()} • Rider: $assignedName • Pending Empties: ${bal?.pendingEmptyBottles ?: 0}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                ) {
                  Text(
                    text = if (isActive) "Active" else "Suspended",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                TextButton(onClick = { assignTarget = cust }, enabled = !isProcessing && riders.isNotEmpty(), modifier = Modifier.heightIn(min = 48.dp)) {
                  Text("Assign Rider")
                }
                TextButton(onClick = { editingCustomer = cust; showFormDialog = true }, enabled = !isProcessing, modifier = Modifier.heightIn(min = 48.dp)) {
                  Text("Edit")
                }
                TextButton(onClick = { onToggleStatus(cust.uid, if (isActive) "suspended" else "active") }, enabled = !isProcessing, modifier = Modifier.heightIn(min = 48.dp)) {
                  Text(if (isActive) "Deactivate" else "Activate")
                }
              }
            }
          }
        }
      }
    }
  }

  if (showFormDialog) {
    CustomerFormDialog(
      initial = editingCustomer,
      onDismiss = { showFormDialog = false },
      onSave = { doc, isNew ->
        showFormDialog = false
        onSaveCustomer(doc, isNew)
      },
    )
  }

  assignTarget?.let { cust ->
    AssignRiderDialog(
      title = "Assign Rider to ${cust.fullName}",
      riders = riders.filter { it.accountStatus.equals("active", true) },
      onDismiss = { assignTarget = null },
      onSelect = { rider ->
        assignTarget = null
        onAssignRider(cust, rider)
      },
    )
  }

  detailTarget?.let { cust ->
    val custDeliveries = deliveries.filter { it.customerId == cust.uid }
    val custBills = monthlyBills.filter { it.customerId == cust.uid }
    val custPayments = payments.filter { it.customerId == cust.uid }
    val bal = bottleBalances.firstOrNull { it.customerId == cust.uid }
    val outstanding = custBills.sumOf { it.remainingAmount.coerceAtLeast(0.0) }
    val verifiedPaid = custPayments.filter { it.status.equals("verified", true) }.sumOf { it.amount }
    AlertDialog(
      onDismissRequest = { detailTarget = null },
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text(cust.fullName.ifBlank { cust.email }, fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
          Text("Email: ${cust.email}", style = MaterialTheme.typography.bodySmall)
          Text("Phone: ${cust.phone.orEmpty().ifBlank { "Not set" }}", style = MaterialTheme.typography.bodySmall)
          Text("Address: ${cust.address.orEmpty().ifBlank { "Not set" }}", style = MaterialTheme.typography.bodySmall)
          Text("Area / Landmark: ${cust.area.orEmpty()} ${cust.landmark.orEmpty()}", style = MaterialTheme.typography.bodySmall)
          Text("Plan: ${cust.paymentPlan} • ${cust.dailyBottleQuantity} bottle(s) • ${cust.preferredTimeSlot.orEmpty()}", style = MaterialTheme.typography.bodySmall)
          Text("Bottle Rate: PKR ${cust.bottleRate}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
          Text("Pending Empties: ${bal?.pendingEmptyBottles ?: 0} • Extra Held: ${bal?.extraBottlesHeld ?: 0}", style = MaterialTheme.typography.bodySmall)
          Text("Deliveries Recorded: ${custDeliveries.size}", style = MaterialTheme.typography.bodySmall)
          Text("Verified Paid: PKR $verifiedPaid", style = MaterialTheme.typography.bodySmall)
          Text("Outstanding Bills: PKR $outstanding", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }
      },
      confirmButton = {
        TextButton(onClick = { detailTarget = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close") }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomerFormDialog(
  initial: CustomerProfileDoc?,
  onDismiss: () -> Unit,
  onSave: (CustomerProfileDoc, Boolean) -> Unit,
) {
  var fullName by rememberSaveable { mutableStateOf(initial?.fullName.orEmpty()) }
  var email by rememberSaveable { mutableStateOf(initial?.email.orEmpty()) }
  var phone by rememberSaveable { mutableStateOf(initial?.phone.orEmpty()) }
  var address by rememberSaveable { mutableStateOf(initial?.address.orEmpty()) }
  var area by rememberSaveable { mutableStateOf(initial?.area.orEmpty()) }
  var landmark by rememberSaveable { mutableStateOf(initial?.landmark.orEmpty()) }
  var dailyQty by rememberSaveable { mutableStateOf((initial?.dailyBottleQuantity ?: 1L).toString()) }
  var slot by rememberSaveable { mutableStateOf(initial?.preferredTimeSlot ?: "Morning") }
  var plan by rememberSaveable { mutableStateOf(initial?.paymentPlan ?: "monthly") }
  var rate by rememberSaveable { mutableStateOf((initial?.bottleRate ?: 0.0).toString()) }
  var error by rememberSaveable { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text(if (initial == null) "Add Customer" else "Edit Customer", fontWeight = FontWeight.Bold) },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(fullName, { fullName = it; error = null }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(email, { email = it; error = null }, label = { Text("Email") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(phone, { phone = it }, label = { Text("Phone (Owner Only)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(address, { address = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(area, { area = it }, label = { Text("Area") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(landmark, { landmark = it }, label = { Text("Landmark") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(dailyQty, { dailyQty = it }, label = { Text("Daily Qty") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
          OutlinedTextField(rate, { rate = it }, label = { Text("Rate (PKR)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
        }
        OutlinedTextField(slot, { slot = it }, label = { Text("Time Slot") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("daily" to "Daily", "monthly" to "Monthly").forEach { (k, label) ->
            FilterChip(
              selected = plan == k,
              onClick = { plan = k },
              label = { Text(label) },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surface,
                labelColor = MaterialTheme.colorScheme.onSurface,
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = plan == k,
                borderColor = MaterialTheme.colorScheme.outline,
                selectedBorderColor = MaterialTheme.colorScheme.primary,
              ),
              modifier = Modifier.heightIn(min = 48.dp),
            )
          }
        }
        if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          if (fullName.isBlank() || email.isBlank()) {
            error = "Name and email are required."
          } else {
            val doc = (initial ?: CustomerProfileDoc()).copy(
              fullName = fullName.trim(),
              email = email.trim(),
              phone = phone.trim().ifBlank { null },
              address = address.trim().ifBlank { null },
              area = area.trim().ifBlank { null },
              landmark = landmark.trim().ifBlank { null },
              dailyBottleQuantity = dailyQty.toLongOrNull()?.coerceIn(0L, 200L) ?: 1L,
              preferredTimeSlot = slot.trim().ifBlank { "Morning" },
              paymentPlan = plan,
              bottleRate = rate.toDoubleOrNull()?.coerceIn(0.0, 10_000.0) ?: 0.0,
            )
            onSave(doc, initial == null)
          }
        },
        modifier = Modifier.heightIn(min = 48.dp),
      ) { Text("Save", fontWeight = FontWeight.Bold) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
    },
  )
}

@Composable
fun AssignRiderDialog(
  title: String,
  riders: List<RiderProfileDoc>,
  onDismiss: () -> Unit,
  onSelect: (RiderProfileDoc) -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text(title, fontWeight = FontWeight.Bold) },
    text = {
      if (riders.isEmpty()) {
        Text("No active riders available. Add or activate a rider first.")
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
          riders.forEach { rider ->
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { onSelect(rider) },
            ) {
              Column(modifier = Modifier.padding(12.dp)) {
                Text(rider.fullName.ifBlank { rider.email }, fontWeight = FontWeight.SemiBold)
                Text("${rider.assignedArea.ifBlank { "No area" }} • ${rider.dutyStatus}", style = MaterialTheme.typography.labelSmall)
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close") }
    },
  )
}
