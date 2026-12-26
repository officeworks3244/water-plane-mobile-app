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
import com.example.models.RiderProfileDoc
import com.example.models.formatDateOnly
import com.example.ui.theme.AquaFlowThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerOrdersTabContent(
  orders: List<OrderDoc>,
  deliveries: List<DeliveryDoc>,
  riders: List<RiderProfileDoc>,
  isProcessing: Boolean,
  horizontalPadding: Dp,
  onAssignOrder: (OrderDoc, RiderProfileDoc) -> Unit,
  onUpdateStatus: (String, String) -> Unit,
) {
  val extended = AquaFlowThemeTokens.extended
  val today = remember { formatDateOnly(System.currentTimeMillis()) }
  var filter by rememberSaveable { mutableStateOf("all") }
  var assignTarget by remember { mutableStateOf<OrderDoc?>(null) }

  val riderNames = remember(riders) { riders.associate { it.uid to it.fullName.ifBlank { it.email } } }
  val delByOrder = remember(deliveries) { deliveries.filter { !it.orderId.isNullOrBlank() }.associateBy { it.orderId!! } }

  val filtered = remember(orders, filter, today) {
    orders.filter { o ->
      when (filter) {
        "today" -> o.deliveryDate == today
        "upcoming" -> (o.deliveryDate ?: "") > today
        "pending" -> o.status.equals("pending", true)
        "assigned" -> o.status.equals("assigned", true) || o.status.equals("out_for_delivery", true)
        "delivered" -> o.status.equals("delivered", true)
        "failed" -> o.status.equals("cancelled", true) || o.status.equals("failed", true)
        else -> true
      }
    }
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
          text = "Orders (${orders.size})",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "Assign pending orders to riders and track fulfillment status.",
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
      listOf("all" to "All", "today" to "Today", "upcoming" to "Upcoming", "pending" to "Pending", "assigned" to "Assigned", "delivered" to "Delivered", "failed" to "Cancelled").forEach { (k, label) ->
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
          modifier = Modifier.heightIn(min = 48.dp),
        )
      }
    }

    if (filtered.isEmpty()) {
      AquaEmptyView(
        title = "No Orders Found",
        subtitle = "No matching orders exist in Firestore for this filter.",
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
          val riderName = order.riderId?.let { riderNames[it] } ?: "Unassigned"
          val canAssign = order.status !in listOf("delivered", "cancelled")
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.subtleBorder),
            shadowElevation = 1.dp,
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
                    text = "${order.customerDisplayName?.ifBlank { "Customer" } ?: "Customer"} • ${order.bottleQuantity} bottle(s)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  )
                  Text(
                    text = "${order.deliveryDate ?: "Date TBD"} • ${order.timeSlot} • ${order.deliveryArea.orEmpty()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                  Text(
                    text = order.status.replace("_", " ").replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }
              Text("Rider: $riderName • Address: ${order.deliveryAddress.orEmpty().ifBlank { "Not specified" }}", style = MaterialTheme.typography.labelSmall)
              if (com.example.models.DeliveryCoordinates.isValid(order.deliveryLatitude, order.deliveryLongitude)) {
                com.example.components.CoordinatesBadgeRow(
                  latitude = order.deliveryLatitude!!,
                  longitude = order.deliveryLongitude!!,
                  label = order.customerDisplayName?.ifBlank { "Delivery Stop" } ?: "Delivery Stop",
                )
              }
              if (linkedDel != null) {
                Text(
                  text = "Delivery: ${linkedDel.status} | Delivered: ${linkedDel.bottlesDelivered} | Empties: ${linkedDel.emptiesCollected}${linkedDel.failedReason?.let { " | Reason: $it" }.orEmpty()}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              if (!order.notes.isNullOrBlank()) {
                Text("Note: ${order.notes}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              if (!order.previousDeliveryNote.isNullOrBlank()) {
                Text("Previous Note: ${order.previousDeliveryNote}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              if (canAssign) {
                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  TextButton(onClick = { assignTarget = order }, enabled = !isProcessing, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (order.riderId.isNullOrBlank()) "Assign Rider" else "Reassign")
                  }
                  TextButton(onClick = { onUpdateStatus(order.id, "cancelled") }, enabled = !isProcessing, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel")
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
    AssignRiderDialog(
      title = "Assign Order (${order.bottleQuantity} bottles)",
      riders = riders.filter { it.accountStatus.equals("active", true) },
      currentRiderId = order.riderId,
      onDismiss = { assignTarget = null },
      onSelect = { rider ->
        assignTarget = null
        onAssignOrder(order, rider)
      },
    )
  }
}
