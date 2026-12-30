package com.example.ui.screens.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.components.AquaEmptyView
import com.example.models.DeliveryDoc
import com.example.models.RiderProfileDoc
import com.example.ui.theme.AquaFlowThemeTokens

/**
 * Dedicated Owner/Admin Deliveries section showing Completed, Pending, Partial, and Failed
 * deliveries from live Firestore records with solid high-contrast surfaces.
 */
@Composable
fun OwnerDeliveriesTabContent(
  deliveries: List<DeliveryDoc>,
  riders: List<RiderProfileDoc>,
  horizontalPadding: Dp,
) {
  val extended = AquaFlowThemeTokens.extended
  var filter by rememberSaveable { mutableStateOf("all") }
  val riderNames = remember(riders) {
    riders.associate { it.uid to it.fullName.ifBlank { it.email } }
  }

  val counts = remember(deliveries) {
    var completed = 0
    var pending = 0
    var partial = 0
    var failed = 0
    deliveries.forEach { d ->
      when (d.status.lowercase()) {
        "delivered" -> completed += 1
        "partially_delivered" -> partial += 1
        "missed", "failed" -> failed += 1
        else -> pending += 1
      }
    }
    DeliveryCounts(completed, pending, partial, failed)
  }

  val filtered = remember(deliveries, filter) {
    deliveries.filter { d ->
      val status = d.status.lowercase()
      when (filter) {
        "completed" -> status == "delivered"
        "pending" -> status == "scheduled" || status == "out_for_delivery"
        "partial" -> status == "partially_delivered"
        "failed" -> status == "missed" || status == "failed"
        else -> true
      }
    }.sortedByDescending { it.deliveryDate.orEmpty() }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = horizontalPadding, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, extended.subtleBorder),
      shadowElevation = 1.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "Deliveries (${deliveries.size})",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "Track completed, pending, partial, and failed deliveries across riders.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          DeliveryStatPill("Completed", counts.completed, extended.success, Modifier.weight(1f))
          DeliveryStatPill("Pending", counts.pending, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
          DeliveryStatPill("Partial", counts.partial, extended.onWarningContainer, Modifier.weight(1f))
          DeliveryStatPill("Failed", counts.failed, MaterialTheme.colorScheme.error, Modifier.weight(1f))
        }
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      listOf(
        "all" to "All (${deliveries.size})",
        "completed" to "Completed (${counts.completed})",
        "pending" to "Pending (${counts.pending})",
        "partial" to "Partial (${counts.partial})",
        "failed" to "Failed (${counts.failed})",
      ).forEach { (key, label) ->
        val isSelected = filter == key
        FilterChip(
          selected = isSelected,
          onClick = { filter = key },
          label = { Text(label, fontWeight = FontWeight.SemiBold) },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
          ),
          border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = isSelected,
            borderColor = MaterialTheme.colorScheme.outline,
            selectedBorderColor = MaterialTheme.colorScheme.primary,
          ),
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("owner_delivery_filter_$key"),
        )
      }
    }

    if (filtered.isEmpty()) {
      AquaEmptyView(
        title = "No Deliveries Found",
        subtitle = "No matching delivery records exist in Firestore for this filter.",
      )
    } else {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .testTag("owner_deliveries_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(filtered, key = { it.id.ifBlank { "${it.customerId}_${it.orderId}_${it.deliveryDate}" } }) { del ->
          val statusLower = del.status.lowercase()
          val (badgeBg, badgeFg, badgeLabel) = when (statusLower) {
            "delivered" -> Triple(extended.successContainer, extended.onSuccessContainer, "Completed")
            "partially_delivered" -> Triple(extended.warningContainer, extended.onWarningContainer, "Partial")
            "missed", "failed" -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, "Failed")
            "out_for_delivery" -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, "Out for Delivery")
            else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurface, "Pending")
          }
          val riderName = riderNames[del.riderId] ?: "Rider"

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.subtleBorder),
            shadowElevation = 1.dp,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("owner_delivery_card_${del.id}"),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = del.customerDisplayName?.takeIf { it.isNotBlank() } ?: "Customer",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${del.deliveryDate ?: "Date TBD"} • ${del.timeSlot.orEmpty().ifBlank { "Any slot" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                  Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
              }

              Text(
                text = "Rider: $riderName • Area: ${del.deliveryArea.orEmpty().ifBlank { "Not specified" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (!del.deliveryAddress.isNullOrBlank()) {
                Text(
                  text = "Address: ${del.deliveryAddress}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (com.example.models.DeliveryCoordinates.isValid(del.deliveryLatitude, del.deliveryLongitude)) {
                val hint = listOfNotNull(
                  del.deliveryAddress?.takeIf { it.isNotBlank() },
                  del.deliveryArea?.takeIf { it.isNotBlank() },
                ).joinToString(", ")
                com.example.components.CoordinatesBadgeRow(
                  latitude = del.deliveryLatitude!!,
                  longitude = del.deliveryLongitude!!,
                  label = del.customerDisplayName?.ifBlank { "Delivery Stop" } ?: "Delivery Stop",
                  addressHint = hint,
                )
              }
              Text(
                text = "Delivered: ${del.bottlesDelivered} | Requested: ${del.requestedQuantity ?: 0L} | Empties: ${del.emptiesCollected} | Extra: ${del.extraFullBottles}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
              )
              if (!del.deliveryNote.isNullOrBlank()) {
                Text(
                  text = "Note: ${del.deliveryNote}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (!del.failedReason.isNullOrBlank()) {
                val extra = del.failedOtherNote?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
                Text(
                  text = "Failure reason: ${del.failedReason}$extra",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DeliveryStatPill(
  label: String,
  count: Int,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(10.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = "$count",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = accent,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

private data class DeliveryCounts(
  val completed: Int,
  val pending: Int,
  val partial: Int,
  val failed: Int,
)
