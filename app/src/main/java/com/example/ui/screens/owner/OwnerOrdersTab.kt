package com.example.ui.screens.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.components.AquaEmptyView
import com.example.models.DeliveryDoc
import com.example.models.OrderDoc
import com.example.models.CustomerProfileDoc
import com.example.models.RiderProfileDoc
import com.example.models.formatDateOnly
import com.example.ui.theme.AquaFlowThemeTokens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import com.example.localization.LocalAppStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerOrdersTabContent(
  orders: List<OrderDoc>,
  deliveries: List<DeliveryDoc>,
  riders: List<RiderProfileDoc>,
  customers: List<CustomerProfileDoc> = emptyList(),
  isProcessing: Boolean,
  horizontalPadding: Dp,
  onAssignOrder: (OrderDoc, RiderProfileDoc) -> Unit,
  onUpdateStatus: (String, String) -> Unit,
  onConfirmOrder: (String) -> Unit = { orderId -> onUpdateStatus(orderId, "confirmed") },
  onUpdateRate: (String, Double) -> Unit = { _, _ -> },
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val today = remember { formatDateOnly(System.currentTimeMillis()) }
  var filter by rememberSaveable { mutableStateOf("all") }
  var assignTarget by remember { mutableStateOf<OrderDoc?>(null) }
  var rateEditTarget by remember { mutableStateOf<CustomerProfileDoc?>(null) }

  val riderNames = remember(riders) { riders.associate { it.uid to it.fullName.ifBlank { it.email } } }
  val delByOrder = remember(deliveries) { deliveries.filter { !it.orderId.isNullOrBlank() }.associateBy { it.orderId!! } }

  val filtered = remember(orders, filter, today) {
    orders
      .filter { o ->
        when (filter) {
          "today" -> o.deliveryDate == today
          "upcoming" -> (o.deliveryDate ?: "") > today
          "closed_plant" -> o.plantStatusAtOrder.equals("closed", true)
          "pending" -> o.status.equals("pending", true)
          "confirmed" -> o.status.equals("confirmed", true)
          "assigned" -> o.status.equals("assigned", true) || o.status.equals("out_for_delivery", true)
          "delivered" -> o.status.equals("delivered", true)
          "failed" -> o.status.equals("cancelled", true) || o.status.equals("failed", true)
          else -> true
        }
      }
      .sortedWith(
        compareBy<OrderDoc> {
          when (it.status.trim().lowercase()) {
            "pending" -> 0
            "confirmed" -> 1
            "assigned" -> 2
            "out_for_delivery" -> 3
            "delivered" -> 4
            else -> 5
          }
        }.thenByDescending { it.createdAt?.toDate()?.time ?: 0L },
      )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = horizontalPadding, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, extended.subtleBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = "${strings.ownerTabOrders} (${orders.size})",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = strings.ownerOrdersSubtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      listOf(
        "all" to strings.filterAll,
        "pending" to strings.statusPending,
        "confirmed" to strings.statusConfirmed,
        "assigned" to strings.statusAssigned,
        "today" to strings.filterToday,
        "closed_plant" to strings.filterClosedPlant,
        "upcoming" to strings.filterUpcoming,
        "delivered" to strings.statusDelivered,
        "failed" to strings.statusCancelled,
      ).forEach { (k, label) ->
        val isSel = filter == k
        FilterChip(
          selected = isSel,
          onClick = { filter = k },
          label = { Text(label, fontWeight = FontWeight.SemiBold) },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
          ),
          border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = isSel,
            borderColor = MaterialTheme.colorScheme.outline,
            selectedBorderColor = MaterialTheme.colorScheme.primary,
          ),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("owner_order_filter_$k"),
        )
      }
    }

    if (filtered.isEmpty()) {
      AquaEmptyView(
        title = strings.ownerNoOrdersTitle,
        subtitle = strings.ownerNoOrdersSub,
      )
    } else {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .testTag("owner_orders_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(filtered, key = { it.id }) { order ->
          val linkedDel = delByOrder[order.id]
          val riderName = order.riderId?.let { riderNames[it] } ?: strings.unassignedLabel
          val normalizedStatus = order.status.trim().lowercase()
          val isPending = normalizedStatus == "pending"
          val canAssign = normalizedStatus in listOf("confirmed", "assigned", "out_for_delivery")
          val canCancel = normalizedStatus !in listOf("delivered", "cancelled")
          val hasAssignedRider = !order.riderId.isNullOrBlank()
          val readableAddress = order.deliveryAddress.orEmpty().ifBlank { strings.addressNotSpecified }

          val badgeColors = when (normalizedStatus) {
            "pending" -> extended.warningContainer to extended.onWarningContainer
            "confirmed" -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
            "delivered" -> extended.successContainer to extended.onSuccessContainer
            "cancelled", "failed" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
            else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
          }
          val statusLabel = when (normalizedStatus) {
            "pending" -> strings.statusPending
            "confirmed" -> strings.statusConfirmed
            "assigned" -> strings.statusAssigned
            "out_for_delivery" -> strings.statusOutForDelivery
            "delivered" -> strings.statusDelivered
            "partially_delivered" -> strings.statusPartiallyDelivered
            "cancelled" -> strings.statusCancelled
            "failed" -> strings.statusFailed
            else -> order.status.replace("_", " ").replaceFirstChar { it.uppercase() }
          }

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
              width = 1.dp,
              color = if (isPending) extended.warning.copy(alpha = 0.45f) else extended.subtleBorder,
            ),
            shadowElevation = if (isPending) 2.dp else 1.dp,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("owner_order_card_${order.id}"),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${order.customerDisplayName?.ifBlank { strings.roleCustomerShort } ?: strings.roleCustomerShort} • ${strings.bottles19LCount(order.bottleQuantity)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  )
                  val metaParts = buildList {
                    order.deliveryDate?.takeIf { it.isNotBlank() }?.let { add(it) }
                    order.deliveryArea?.takeIf { it.isNotBlank() }?.let { add(it) }
                  }
                  Text(
                    text = metaParts.joinToString(" • ").ifBlank { strings.oneHourDeliveryWindowLabel },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Surface(shape = RoundedCornerShape(6.dp), color = badgeColors.first) {
                  Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = badgeColors.second,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }
              if (order.plantStatusAtOrder.equals("closed", true)) {
                Surface(shape = RoundedCornerShape(6.dp), color = extended.warningContainer) {
                  Text(
                    text = buildString {
                      append(strings.placedWhilePlantClosed)
                      order.nextOpenTimeLabel?.takeIf { it.isNotBlank() }?.let { append(" • ${strings.opensAtShort}: $it") }
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = extended.warning,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }
              Text(
                text = "${strings.roleRiderShort}: $riderName • ${strings.deliveryAddressLabel}: $readableAddress",
                style = MaterialTheme.typography.labelSmall,
              )
              if (com.example.models.DeliveryCoordinates.isValid(order.deliveryLatitude, order.deliveryLongitude)) {
                com.example.components.CoordinatesBadgeRow(
                  latitude = order.deliveryLatitude!!,
                  longitude = order.deliveryLongitude!!,
                  label = order.customerDisplayName?.ifBlank { strings.roleCustomerShort } ?: strings.roleCustomerShort,
                  addressHint = readableAddress,
                )
              }
              if (linkedDel != null) {
                Text(
                  text = "${strings.deliveryWord}: ${linkedDel.status} | ${strings.riderStatDelivered}: ${linkedDel.bottlesDelivered} | ${strings.riderStatEmpties}: ${linkedDel.emptiesCollected}${linkedDel.failedReason?.let { " | ${strings.reasonPrefix} $it" }.orEmpty()}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              if (!order.notes.isNullOrBlank()) {
                Text("${strings.notePrefix} ${order.notes}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              if (!order.previousDeliveryNote.isNullOrBlank()) {
                Text("${strings.riderPreviousNoteLabel}: ${order.previousDeliveryNote}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              if (isPending) {
                Text(
                  text = strings.confirmBeforeAssignHint,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                  color = extended.onWarningContainer,
                )
              }
              if (isPending || canAssign || canCancel) {
                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  if (isPending) {
                    val customer = customers.firstOrNull { it.uid == order.customerId }
                    val needsRate = customer == null || customer.bottleRate <= 0.0
                    Button(
                      onClick = {
                        if (customer != null && needsRate) rateEditTarget = customer
                        else onConfirmOrder(order.id)
                      },
                      enabled = !isProcessing && customer != null,
                      modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_order_button_${order.id}"),
                    ) {
                      if (isProcessing) {
                        CircularProgressIndicator(
                          modifier = Modifier.size(16.dp),
                          strokeWidth = 2.dp,
                          color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                      }
                      Text(
                        if (needsRate) "Set Bottle Rate First" else strings.confirmOrderCta,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  }
                  if (canAssign) {
                    val customer = customers.firstOrNull { it.uid == order.customerId }
                    val needsRate = customer == null || customer.bottleRate <= 0.0
                    Button(
                      onClick = {
                        if (customer != null && needsRate) rateEditTarget = customer
                        else if (customer != null) assignTarget = order
                      },
                      enabled = !isProcessing && customer != null,
                      modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("assign_order_button_${order.id}"),
                    ) {
                      if (isProcessing) {
                        CircularProgressIndicator(
                          modifier = Modifier.size(16.dp),
                          strokeWidth = 2.dp,
                          color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                      }
                      Text(
                        text = if (needsRate) "Set Bottle Rate First"
                        else if (hasAssignedRider) strings.reassignRiderCta else strings.assignRiderCta,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  }
                  if (canCancel) {
                    TextButton(
                      onClick = { onUpdateStatus(order.id, "cancelled") },
                      enabled = !isProcessing,
                      modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("cancel_order_button_${order.id}"),
                    ) {
                      Text(strings.cancelCta)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  assignTarget?.let { order ->
    val isReassign = !order.riderId.isNullOrBlank()
    AssignRiderDialog(
      title = if (isReassign) {
        strings.reassignRiderDialogTitle(order.bottleQuantity)
      } else {
        strings.assignRiderDialogTitle(order.bottleQuantity)
      },
      riders = riders.filter { it.accountStatus.equals("active", true) },
      currentRiderId = order.riderId,
      onDismiss = { assignTarget = null },
      onSelect = { rider ->
        assignTarget = null
        onAssignOrder(order, rider)
      },
    )
  }
  rateEditTarget?.let { customer ->
    EditCustomerRateDialog(
      customer = customer,
      onSave = { rate ->
        rateEditTarget = null
        onUpdateRate(customer.uid, rate)
      },
      onDismiss = { rateEditTarget = null },
    )
  }
}
