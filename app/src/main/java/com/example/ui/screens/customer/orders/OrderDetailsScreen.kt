package com.example.ui.screens.customer.orders

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.components.AquaAppBackground
import com.example.components.AquaBackdropVariant
import com.example.components.AquaNoticeBanner
import com.example.components.CancelOrderConfirmDialog
import com.example.components.CustomerPageHeader
import com.example.components.OrderCountdownCard
import com.example.components.OrderStatusBadge
import com.example.components.ProfileStatusBanner
import com.example.components.SectionCard
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.localization.displayTimeSlot
import com.example.localization.localizedString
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
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  var showCancelDialog by rememberSaveable { mutableStateOf(false) }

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
        eyebrow = bidiLtr("${strings.orderCardIdPrefix}${order.shortOrderCode}", language),
        title = localizedString(R.string.order_details_title),
        subtitle = localizedString(R.string.order_details_subtitle),
        onBack = onBack,
      )

      if (!bannerMessage.isNullOrBlank()) {
        ProfileStatusBanner(
          message = bannerMessage,
          isError = isBannerError,
          onDismiss = onDismissBanner,
        )
      }

      OrderCountdownCard(order = order)

      SectionCard(
        title = localizedString(R.string.order_details_title),
        icon = Icons.Outlined.WaterDrop,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = localizedString(R.string.profile_status_label),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.weight(1f),
            )
            OrderStatusBadge(status = order.displayStatus)
          }
          HorizontalDivider(color = extended.subtleBorder)
          OrderDetailRow(localizedString(R.string.order_details_id), bidiLtr("#${order.shortOrderCode}", language))
          OrderDetailRow(localizedString(R.string.order_details_date), bidiLtr(order.orderDateLabel, language))
          OrderDetailRow(localizedString(R.string.order_details_requested_date), bidiLtr(order.requestedDateLabel, language))
          OrderDetailRow(localizedString(R.string.order_details_requested_qty), bidiLtr("${order.requestedQuantity} × 19L", language))
          OrderDetailRow(
            localizedString(R.string.order_details_actual_qty),
            order.actualDeliveredQuantity?.let { bidiLtr("$it × 19L", language) } ?: "—",
          )
        }
      }

      SectionCard(
        title = localizedString(R.string.order_details_subtitle),
        icon = Icons.Outlined.LocalShipping,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (order.timeSlot.isNotBlank()) {
            OrderDetailRow(
              localizedString(R.string.order_details_slot),
              strings.displayTimeSlot(order.timeSlot, language),
            )
          }
          if (order.plantStatusAtOrder.equals("closed", ignoreCase = true)) {
            OrderDetailRow(
              "Plant Status at Order",
              buildString {
                append("Closed")
                order.nextOpenTimeLabel?.takeIf { it.isNotBlank() }?.let { append(" — opens $it") }
              },
            )
          }
          OrderDetailRow(localizedString(R.string.order_details_address), order.deliveryAddress)
          OrderDetailRow(
            localizedString(R.string.order_details_customer_note),
            order.customerNote.ifBlank { "—" },
          )
          if (order.deliveryCompletionDateLabel != null) {
            OrderDetailRow(
              localizedString(R.string.order_details_completion_date),
              bidiLtr(order.deliveryCompletionDateLabel, language),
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
            text = if (isCancelling) strings.stateLoadingDefault else localizedString(R.string.order_details_cancel_cta),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(vertical = 8.dp),
          )
        }
      } else {
        AquaNoticeBanner(
          kind = AuthNoticeKind.INFO,
          title = localizedString(R.string.order_details_cancel_blocked_title),
          message = localizedString(R.string.order_details_cancel_blocked_body),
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
