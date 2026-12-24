package com.example.ui.screens.customer.orders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.components.AquaOperationSnackbarHost
import com.example.components.AquaAppBackground
import com.example.components.AquaBackdropVariant
import com.example.components.AquaNoticeBanner
import com.example.components.CancelOrderConfirmDialog
import com.example.components.CustomerPageHeader
import com.example.components.OrderStatusBadge
import com.example.components.ProfileStatusBanner
import com.example.components.SectionCard
import com.example.components.adaptiveHorizontalPadding
import com.example.models.AuthNoticeKind
import com.example.models.OrderListItem
import com.example.ui.theme.AquaFlowThemeTokens

/**
 * Customer Order Details screen.
 * Intentionally excludes internal rider names, IDs, phone numbers, and confidential business data.
 * Allows cancelling strictly when status is Pending (per deployed Phase 03 firestore.rules).
 */
@Composable
fun OrderDetailsScreen(
  order: OrderListItem,
  isCancelling: Boolean,
  bannerMessage: String?,
  isBannerError: Boolean,
  onDismissBanner: () -> Unit,
  onConfirmCancel: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  var showCancelDialog by rememberSaveable { mutableStateOf(false) }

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
      val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 14.dp, standard = 20.dp, expanded = 28.dp)

      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 600.dp)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = horizontalPadding, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
      CustomerPageHeader(
        eyebrow = "ORDER #${order.shortOrderCode}",
        title = stringResource(R.string.order_details_title),
        subtitle = stringResource(R.string.order_details_subtitle),
        onBack = onBack,
      )

      AquaOperationSnackbarHost(
        message = bannerMessage,
        isError = isBannerError,
        onDismiss = onDismissBanner,
        modifier = Modifier.fillMaxWidth(),
      )

      SectionCard(
        title = "Status & Quantities",
        icon = Icons.Outlined.WaterDrop,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Current Status",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f),
            )
            OrderStatusBadge(status = order.displayStatus)
          }
          HorizontalDivider(color = extended.subtleBorder)
          OrderDetailRow(stringResource(R.string.order_details_id), "#${order.shortOrderCode}")
          OrderDetailRow(stringResource(R.string.order_details_date), order.orderDateLabel)
          OrderDetailRow(stringResource(R.string.order_details_requested_date), order.requestedDateLabel)
          OrderDetailRow(stringResource(R.string.order_details_requested_qty), "${order.requestedQuantity} × 19L bottles")
          OrderDetailRow(
            stringResource(R.string.order_details_actual_qty),
            order.actualDeliveredQuantity?.let { "$it × 19L bottles" } ?: "Not recorded yet",
          )
        }
      }

      SectionCard(
        title = "Delivery Information",
        icon = Icons.Outlined.LocalShipping,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OrderDetailRow(stringResource(R.string.order_details_slot), order.timeSlot)
          OrderDetailRow(stringResource(R.string.order_details_address), order.deliveryAddress)
          OrderDetailRow(
            stringResource(R.string.order_details_customer_note),
            order.customerNote.ifBlank { "No customer note added." },
          )
          if (order.deliveryCompletionDateLabel != null) {
            OrderDetailRow(
              stringResource(R.string.order_details_completion_date),
              order.deliveryCompletionDateLabel,
            )
          }
        }
      }

      if (order.displayStatus.isCancellableByCustomer) {
        OutlinedButton(
          onClick = { showCancelDialog = true },
          enabled = !isCancelling,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
          colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.error,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("order_cancel_button"),
        ) {
          Text(
            text = if (isCancelling) "Cancelling Order…" else stringResource(R.string.order_details_cancel_cta),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(vertical = 8.dp),
          )
        }
      } else {
        AquaNoticeBanner(
          kind = AuthNoticeKind.INFO,
          title = stringResource(R.string.order_details_cancel_blocked_title),
          message = stringResource(R.string.order_details_cancel_blocked_body),
          testTag = "order_cancel_blocked_banner",
        )
      }

      Spacer(modifier = Modifier.height(12.dp))
    }
    }
  }

  if (showCancelDialog) {
    CancelOrderConfirmDialog(
      shortOrderCode = order.shortOrderCode,
      onConfirm = {
        showCancelDialog = false
        onConfirmCancel(order.orderId)
      },
      onDismiss = { showCancelDialog = false },
    )
  }
}

@Composable
private fun OrderDetailRow(label: String, value: String) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
