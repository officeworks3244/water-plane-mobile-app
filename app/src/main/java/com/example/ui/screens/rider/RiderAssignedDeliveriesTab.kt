package com.example.ui.screens.rider

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.components.AquaEmptyView
import com.example.components.AquaErrorView
import com.example.components.AquaLoadingView
import com.example.components.AquaNoticeBanner
import com.example.components.RiderDeliveryCard
import com.example.components.adaptiveHorizontalPadding
import com.example.models.AuthNoticeKind
import com.example.models.RiderDeliveryFilter
import com.example.models.RiderDeliveryItem
import com.example.models.UiState
import com.example.models.UrgentRequestDoc

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RiderAssignedDeliveriesTab(
  deliveriesState: UiState<List<RiderDeliveryItem>>,
  selectedFilter: RiderDeliveryFilter,
  onSelectFilter: (RiderDeliveryFilter) -> Unit,
  onSelectDelivery: (RiderDeliveryItem) -> Unit,
  modifier: Modifier = Modifier,
  urgentRequests: List<UrgentRequestDoc> = emptyList(),
  highlightedUrgentRequestId: String? = null,
  isUpdatingUrgent: Boolean = false,
  onUpdateUrgentStatus: (UrgentRequestDoc, String) -> Unit = { _, _ -> },
) {
  BoxWithConstraints(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 12.dp, standard = 16.dp, expanded = 24.dp)
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 640.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = horizontalPadding, end = horizontalPadding, top = 16.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Assigned Deliveries",
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "Tap a delivery stop to view address, quantity, time slot, and update delivery status.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          RiderDeliveryFilter.entries.forEach { filter ->
            val selected = selectedFilter == filter
            FilterChip(
              selected = selected,
              onClick = { onSelectFilter(filter) },
              label = {
                Text(
                  text = filter.label,
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                )
              },
              colors = FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surface,
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                selectedLabelColor = MaterialTheme.colorScheme.primary,
              ),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("rider_filter_${filter.name.lowercase()}"),
            )
          }
        }
      }

      val listState = rememberLazyListState()
      LaunchedEffect(highlightedUrgentRequestId, urgentRequests) {
        val targetId = highlightedUrgentRequestId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val idx = urgentRequests.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
          listState.animateScrollToItem(idx + 1)
        }
      }

      if (deliveriesState is UiState.Loading && urgentRequests.isEmpty()) {
        AquaLoadingView(
          message = "Loading assigned deliveries...",
          modifier = Modifier.padding(top = 24.dp),
        )
      } else if (deliveriesState is UiState.Error && urgentRequests.isEmpty()) {
        AquaErrorView(
          title = "Unable to Load Deliveries",
          subtitle = deliveriesState.message ?: "Please check your connection and try again.",
          modifier = Modifier.padding(top = 24.dp),
        )
      } else {
        val itemsList = (deliveriesState as? UiState.Success)?.data.orEmpty()
        val filtered = itemsList.filter { selectedFilter.matches(it.status) }
        if (filtered.isEmpty() && urgentRequests.isEmpty()) {
          if (deliveriesState is UiState.Empty || itemsList.isEmpty()) {
            AquaEmptyView(
              title = "No Deliveries Assigned",
              subtitle = "You currently have no deliveries assigned to your rider account.",
              modifier = Modifier.padding(top = 24.dp),
            )
          } else {
            AquaEmptyView(
              title = "No ${selectedFilter.label} Stops",
              subtitle = "Try selecting another status filter to see your other assigned deliveries.",
              modifier = Modifier.padding(top = 24.dp),
            )
          }
        } else {
          LazyColumn(
            state = listState,
            modifier = Modifier
              .fillMaxSize()
              .testTag("rider_deliveries_list"),
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (urgentRequests.isNotEmpty()) {
              item(key = "rider_urgent_header") {
                Text(
                  text = "Assigned Urgent Water Requests (${urgentRequests.size})",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.error,
                )
              }
              items(items = urgentRequests, key = { "rider_urg_${it.id}" }) { req ->
                val isHighlighted = !highlightedUrgentRequestId.isNullOrBlank() && req.id == highlightedUrgentRequestId
                val normalized = req.status.lowercase().trim()
                Surface(
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rider_urgent_card_${req.id}"),
                  shape = RoundedCornerShape(14.dp),
                  color = if (isHighlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                  border = BorderStroke(
                    width = if (isHighlighted) 2.dp else 1.dp,
                    color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                  ),
                ) {
                  Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = "Urgent • ${req.bottleQuantity} bottle(s)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      Text(
                        text = req.status.replace('_', ' ').replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                    if (!req.reason.isNullOrBlank()) {
                      Text(
                        text = req.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (normalized == "accepted" || normalized == "out_for_delivery") {
                      FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        if (normalized == "accepted") {
                          OutlinedButton(
                            onClick = { onUpdateUrgentStatus(req, "out_for_delivery") },
                            enabled = !isUpdatingUrgent,
                            modifier = Modifier
                              .heightIn(min = 48.dp)
                              .testTag("rider_urgent_out_${req.id}"),
                          ) {
                            Text("Out for Delivery")
                          }
                        }
                        Button(
                          onClick = { onUpdateUrgentStatus(req, "fulfilled") },
                          enabled = !isUpdatingUrgent,
                          modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("rider_urgent_fulfill_${req.id}"),
                        ) {
                          Text("Mark Fulfilled")
                        }
                      }
                    }
                  }
                }
              }
            }

            if (filtered.isNotEmpty()) {
              item(key = "privacy_notice") {
                AquaNoticeBanner(
                  kind = AuthNoticeKind.INFO,
                  title = "Privacy-Protected Route Sheet",
                  message = "Customer phone numbers, bottle rates, and financial balances are hidden from rider accounts.",
                )
              }
              items(items = filtered, key = { it.deliveryId }) { item ->
                RiderDeliveryCard(
                  item = item,
                  onClick = { onSelectDelivery(item) },
                )
              }
            }
          }
        }
      }
    }
  }
}
