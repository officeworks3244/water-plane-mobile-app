package com.example.ui.screens.customer.orders

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.components.AquaAppBackground
import com.example.components.AquaBackdropVariant
import com.example.components.AquaEmptyView
import com.example.components.AquaErrorView
import com.example.components.AquaLoadingView
import com.example.components.CustomerPageHeader
import com.example.components.OrderSummaryCard
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppStrings
import com.example.localization.localizedString
import com.example.models.BillingPeriodFilter
import com.example.models.OrderHistoryFilter
import com.example.models.OrderListItem
import com.example.models.UiState
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun OrderHistoryScreen(
  ordersState: UiState<List<OrderListItem>>,
  selectedFilter: OrderHistoryFilter,
  onSelectFilter: (OrderHistoryFilter) -> Unit,
  onSelectOrder: (OrderListItem) -> Unit,
  onBack: () -> Unit,
  onPlaceOrderClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  var selectedPeriod by rememberSaveable { mutableStateOf(BillingPeriodFilter.ALL) }
  BackHandler { onBack() }

  AquaAppBackground(
    variant = AquaBackdropVariant.LIGHT,
    modifier = modifier,
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing),
      contentAlignment = Alignment.TopCenter,
    ) {
      val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 14.dp, standard = 20.dp, expanded = 24.dp)

      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 680.dp),
      ) {
        Column(modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 16.dp)) {
          CustomerPageHeader(
            eyebrow = strings.ordersHistoryTileTitle,
            title = localizedString(R.string.order_history_title),
            subtitle = localizedString(R.string.order_history_subtitle),
            onBack = onBack,
          )
          Spacer(modifier = Modifier.height(12.dp))
          // Period Filter Chips: Weekly / Monthly / Yearly / All Orders
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            BillingPeriodFilter.entries.forEach { period ->
              val selected = period == selectedPeriod
              val periodLabel = when (period) {
                BillingPeriodFilter.ALL -> strings.periodFilterAllOrders
                BillingPeriodFilter.WEEKLY -> strings.periodFilterWeekly
                BillingPeriodFilter.MONTHLY -> strings.periodFilterMonthly
                BillingPeriodFilter.YEARLY -> strings.periodFilterYearly
              }
              FilterChip(
                selected = selected,
                onClick = { selectedPeriod = period },
                label = {
                  Text(
                    text = periodLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                  )
                },
                colors = FilterChipDefaults.filterChipColors(
                  containerColor = MaterialTheme.colorScheme.surface,
                  labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = selected,
                  borderColor = AquaFlowThemeTokens.extended.subtleBorder,
                ),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("order_period_${period.name.lowercase()}"),
              )
            }
          }
          Spacer(modifier = Modifier.height(6.dp))
          // Status Filter Chips
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OrderHistoryFilter.entries.forEach { filter ->
              val selected = filter == selectedFilter
              val filterLabel = when (filter) {
                OrderHistoryFilter.ALL -> strings.orderFilterAll
                OrderHistoryFilter.PENDING -> strings.orderFilterPending
                OrderHistoryFilter.DELIVERED -> strings.orderFilterDelivered
                OrderHistoryFilter.FAILED -> strings.orderFilterFailed
                OrderHistoryFilter.CANCELLED -> strings.orderFilterCancelled
              }
              FilterChip(
                selected = selected,
                onClick = { onSelectFilter(filter) },
                label = {
                  Text(
                    text = filterLabel,
                    style = MaterialTheme.typography.labelMedium,
                  )
                },
                colors = FilterChipDefaults.filterChipColors(
                  containerColor = MaterialTheme.colorScheme.surface,
                  labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  selectedContainerColor = MaterialTheme.colorScheme.primary,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = selected,
                  borderColor = AquaFlowThemeTokens.extended.subtleBorder,
                ),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("order_filter_${filter.name.lowercase()}"),
              )
            }
          }
          if (selectedPeriod != BillingPeriodFilter.ALL) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = selectedPeriod.rangeLabel(),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        when (ordersState) {
          is UiState.Idle, is UiState.Loading -> AquaLoadingView()
          is UiState.Error -> AquaErrorView(
            subtitle = ordersState.message ?: strings.stateErrorSubtitle,
            onRetry = onBack,
          )
          is UiState.Empty -> AquaEmptyView(
            title = localizedString(R.string.order_history_empty_title),
            subtitle = localizedString(R.string.order_history_empty_sub),
            actionLabel = localizedString(R.string.orders_place_new_title),
            onAction = onPlaceOrderClick,
          )
          is UiState.Success -> {
            val filtered = remember(ordersState.data, selectedFilter, selectedPeriod) {
              ordersState.data
                .filter { selectedFilter.matches(it.displayStatus) && selectedPeriod.matchesMillis(it.createdAtMillis) }
                .sortedByDescending { it.createdAtMillis }
            }
            if (filtered.isEmpty()) {
              AquaEmptyView(
                title = localizedString(R.string.order_history_empty_title),
                subtitle = localizedString(R.string.order_history_empty_sub),
                actionLabel = strings.periodFilterAllOrders,
                onAction = {
                  selectedPeriod = BillingPeriodFilter.ALL
                  onSelectFilter(OrderHistoryFilter.ALL)
                },
              )
            } else {
              LazyColumn(
                modifier = Modifier
                  .fillMaxSize()
                  .testTag("order_history_list"),
                contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                items(filtered, key = { it.orderId }) { item ->
                  OrderSummaryCard(
                    item = item,
                    onClick = { onSelectOrder(item) },
                  )
                }
                item { Spacer(modifier = Modifier.height(12.dp)) }
              }
            }
          }
        }
      }
    }
  }
}
