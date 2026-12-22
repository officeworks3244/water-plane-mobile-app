package com.example.ui.screens.customer.orders

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
          eyebrow = "ORDER TRACKING",
          title = stringResource(R.string.order_history_title),
          subtitle = stringResource(R.string.order_history_subtitle),
          onBack = onBack,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OrderHistoryFilter.entries.forEach { filter ->
            val selected = filter == selectedFilter
            FilterChip(
              selected = selected,
              onClick = { onSelectFilter(filter) },
              label = {
                Text(
                  text = filter.label,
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
      }

      when (ordersState) {
        is UiState.Idle, is UiState.Loading -> AquaLoadingView()
        is UiState.Error -> AquaErrorView(
          subtitle = ordersState.message ?: "Unable to load order history.",
          onRetry = onBack,
        )
        is UiState.Empty -> AquaEmptyView(
          title = stringResource(R.string.order_history_empty_title),
          subtitle = stringResource(R.string.order_history_empty_sub),
          actionLabel = stringResource(R.string.orders_place_new_title),
          onAction = onPlaceOrderClick,
        )
        is UiState.Success -> {
          val filtered = ordersState.data.filter { selectedFilter.matches(it.displayStatus) }
          if (filtered.isEmpty()) {
            AquaEmptyView(
              title = stringResource(R.string.order_history_empty_title),
              subtitle = stringResource(R.string.order_history_empty_sub),
              actionLabel = "Show All Orders",
              onAction = { onSelectFilter(OrderHistoryFilter.ALL) },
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
