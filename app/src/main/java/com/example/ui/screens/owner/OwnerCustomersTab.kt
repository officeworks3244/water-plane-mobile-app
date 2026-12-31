package com.example.ui.screens.owner

import com.example.ui.theme.AquaFlowThemeTokens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.components.AquaEmptyView
import com.example.models.BottleBalanceDoc
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.PaymentDoc
import com.example.models.RiderProfileDoc
import coil.compose.AsyncImage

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
  onToggleStatus: (String, String) -> Unit,
  onAssignRider: (CustomerProfileDoc, RiderProfileDoc) -> Unit,
) {
  val extended = AquaFlowThemeTokens.extended
  var query by rememberSaveable { mutableStateOf("") }
  var planFilter by rememberSaveable { mutableStateOf("all") }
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
    ConsoleSectionHeader(
      title = "Customers",
      count = customers.size,
    )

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
        subtitle = "Customers appear here after they sign up in the app."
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

  assignTarget?.let { cust ->
    AssignRiderDialog(
      title = "Assign Rider to ${cust.fullName}",
      riders = riders.filter { it.accountStatus.equals("active", true) },
      currentRiderId = cust.assignedRiderId,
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
    val isActive = cust.accountStatus.equals("active", ignoreCase = true)
    val hasCoords = com.example.models.DeliveryCoordinates.isValid(cust.defaultLatitude, cust.defaultLongitude)
    val riderName = cust.assignedRiderId?.let { id -> riders.firstOrNull { it.uid == id }?.fullName } ?: "Unassigned"

    androidx.compose.ui.window.Dialog(
      onDismissRequest = { detailTarget = null },
      properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 24.dp)
          .widthIn(max = 520.dp)
          .testTag("owner_customer_detail_modal"),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        shadowElevation = 6.dp,
      ) {
        Column(modifier = Modifier.padding(20.dp)) {
          // Header with avatar initial, name, email, and status pill
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Surface(
              modifier = Modifier.size(48.dp),
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = cust.fullName.trim().take(1).uppercase().ifBlank { "C" },
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = cust.fullName.ifBlank { cust.email },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = cust.email,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Surface(
              shape = RoundedCornerShape(50),
              color = if (isActive) extended.successContainer else extended.warningContainer,
            ) {
              Text(
                text = cust.accountStatus.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (isActive) extended.onSuccessContainer else extended.onWarningContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }

          Spacer(modifier = Modifier.height(14.dp))
          Column(
            modifier = Modifier
              .weight(1f, fill = false)
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            // Section 1: Contact & Address
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, extended.subtleBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = "Contact & Address",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                )
                CustomerDetailModalRow("Phone", cust.phone.orEmpty().ifBlank { "Not set" })
                CustomerDetailModalRow("Address", cust.address.orEmpty().ifBlank { "Not set" })
                val areaLandmark = listOf(cust.area.orEmpty(), cust.landmark.orEmpty())
                  .filter { it.isNotBlank() }
                  .joinToString(" • ")
                CustomerDetailModalRow("Area / Landmark", areaLandmark.ifBlank { "Not set" })
                CustomerDetailModalRow("Assigned Rider", riderName)
                if (hasCoords) {
                  Spacer(modifier = Modifier.height(2.dp))
                  com.example.components.CoordinatesBadgeRow(
                    latitude = cust.defaultLatitude!!,
                    longitude = cust.defaultLongitude!!,
                    label = cust.fullName.ifBlank { "Customer Location" },
                    addressHint = listOfNotNull(
                      cust.address?.takeIf { it.isNotBlank() },
                      cust.area?.takeIf { it.isNotBlank() },
                    ).joinToString(", "),
                  )
                }
              }
            }

            // Section 2: Subscription Plan
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, extended.subtleBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = "Subscription Plan",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                )
                CustomerDetailModalRow("Billing Plan", cust.paymentPlan.replaceFirstChar { it.uppercase() })
                CustomerDetailModalRow("Daily Quantity", "${cust.dailyBottleQuantity} × 19L bottle(s)")
                CustomerDetailModalRow("Preferred Slot", cust.preferredTimeSlot.orEmpty().ifBlank { "Not set" })
                if (!cust.defaultDeliveryInstructions.isNullOrBlank()) {
                  CustomerDetailModalRow("Delivery Note", cust.defaultDeliveryInstructions)
                }
              }
            }

            // Section 3: Bottle & Billing Summary
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = "Bottle & Billing Summary",
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                )
                CustomerDetailModalRow("Bottle Rate", "PKR ${cust.bottleRate}", emphasize = true)
                CustomerDetailModalRow("Pending Empties", "${bal?.pendingEmptyBottles ?: 0}")
                CustomerDetailModalRow("Extra Bottles Held", "${bal?.extraBottlesHeld ?: 0}")
                CustomerDetailModalRow("Deliveries Recorded", "${custDeliveries.size}")
                CustomerDetailModalRow("Verified Paid", "PKR $verifiedPaid")
                CustomerDetailModalRow("Outstanding Bills", "PKR $outstanding", emphasize = true)
              }
            }
          }

          Spacer(modifier = Modifier.height(14.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
          ) {
            Button(
              onClick = { detailTarget = null },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("owner_customer_detail_close_button"),
            ) {
              Text("Close")
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CustomerDetailModalRow(
  label: String,
  value: String,
  emphasize: Boolean = false,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.44f),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall.copy(
        fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium,
      ),
      color = if (emphasize) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(0.56f),
    )
  }
}

@Composable
fun AssignRiderDialog(
  title: String,
  riders: List<RiderProfileDoc>,
  onDismiss: () -> Unit,
  onSelect: (RiderProfileDoc) -> Unit,
  currentRiderId: String? = null,
) {
  val strings = com.example.localization.LocalAppStrings.current
  val currentRider = remember(riders, currentRiderId) {
    if (currentRiderId.isNullOrBlank()) null else riders.firstOrNull { it.uid == currentRiderId }
  }
  var pendingReassignRider by remember { mutableStateOf<RiderProfileDoc?>(null) }

  if (pendingReassignRider != null) {
    val target = pendingReassignRider!!
    AlertDialog(
      onDismissRequest = { pendingReassignRider = null },
      properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 460.dp)
        .testTag("confirm_reassign_rider_dialog"),
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text(strings.reassignConfirmTitle, fontWeight = FontWeight.Bold) },
      text = {
        Text(
          text = strings.reassignConfirmBody(
            currentRider?.fullName?.ifBlank { currentRider.email } ?: strings.roleRiderShort,
            target.fullName.ifBlank { target.email },
          ),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            pendingReassignRider = null
            onSelect(target)
          },
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("confirm_reassign_rider_button"),
        ) {
          Text(strings.confirmCta, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingReassignRider = null },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(strings.cancelCta)
        }
      },
    )
    return
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .widthIn(max = 480.dp)
      .testTag("assign_rider_dialog"),
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text(title, fontWeight = FontWeight.Bold) },
    text = {
      if (riders.isEmpty()) {
        Text(strings.noActiveRidersAvailable)
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
          if (currentRider != null) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = strings.currentlyAssignedRiderLine(currentRider.fullName.ifBlank { currentRider.email }),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              )
            }
          }
          riders.forEach { rider ->
            val isCurrent = !currentRiderId.isNullOrBlank() && rider.uid == currentRiderId
            val dutyLabel = if (rider.dutyStatus.equals("on_duty", true)) strings.riderOnDutyBadge else strings.riderOffDutyBadge
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
              border = BorderStroke(
                width = if (isCurrent) 1.5.dp else 1.dp,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable {
                  if (!currentRiderId.isNullOrBlank() && !isCurrent) {
                    pendingReassignRider = rider
                  } else {
                    onSelect(rider)
                  }
                }
                .testTag("assign_rider_option_${rider.uid}"),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                if (!rider.profileImageUrl.isNullOrBlank()) {
                  AsyncImage(
                    model = rider.profileImageUrl,
                    contentDescription = rider.fullName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(CircleShape),
                  )
                } else {
                  Surface(
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = rider.fullName.ifBlank { rider.email },
                    fontWeight = FontWeight.SemiBold,
                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                  )
                  val details = buildList {
                    add(rider.assignedArea.ifBlank { strings.noAreaLabel })
                    rider.phone?.takeIf { it.isNotBlank() }?.let { add(it) }
                    add(dutyLabel)
                  }.joinToString(" • ")
                  Text(
                    text = details,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (isCurrent) {
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primary,
                  ) {
                    Text(
                      text = strings.currentLabel,
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.onPrimary,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(strings.closeLabel) }
    },
  )
}
