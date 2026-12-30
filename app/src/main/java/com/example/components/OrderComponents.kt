package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.localization.localizedString
import com.example.localization.orderStatusLabel
import com.example.models.DeliveryAddress
import com.example.models.OrderDisplayStatus
import com.example.models.OrderListItem
import com.example.models.UrgentRequestListItem
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun OrderStatusBadge(
  status: OrderDisplayStatus,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val (bg, fg) = when (status) {
    OrderDisplayStatus.PENDING -> extended.warningContainer to extended.onWarningContainer
    OrderDisplayStatus.CONFIRMED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
    OrderDisplayStatus.ASSIGNED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
    OrderDisplayStatus.OUT_FOR_DELIVERY -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
    OrderDisplayStatus.DELIVERED -> extended.successContainer to extended.onSuccessContainer
    OrderDisplayStatus.PARTIALLY_DELIVERED -> extended.warningContainer to extended.onWarningContainer
    OrderDisplayStatus.FAILED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    OrderDisplayStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
  }
  Surface(
    modifier = modifier,
    shape = CircleShape,
    color = bg,
  ) {
    Text(
      text = strings.orderStatusLabel(status),
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
      color = fg,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
  }
}

@Composable
fun UrgentStatusBadge(
  rawStatus: String,
  label: String,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val (bg, fg) = when (rawStatus.lowercase()) {
    "accepted" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
    "fulfilled" -> extended.successContainer to extended.onSuccessContainer
    "rejected" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    else -> extended.warningContainer to extended.onWarningContainer
  }
  Surface(
    modifier = modifier,
    shape = CircleShape,
    color = bg,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
      color = fg,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OrderSummaryCard(
  item: OrderListItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.large)
      .clickable(onClick = onClick)
      .testTag("order_card_${item.shortOrderCode}"),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
    shadowElevation = 1.dp,
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(38.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.WaterDrop,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = "${strings.orderCardIdPrefix}${bidiLtr(item.shortOrderCode, language)}",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = bidiLtr(item.orderDateLabel, language),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        OrderStatusBadge(status = item.displayStatus)
      }

      Spacer(modifier = Modifier.height(12.dp))
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        OrderMetaChip(
          icon = Icons.Outlined.WaterDrop,
          text = "${strings.orderCardReqPrefix} ${bidiLtr(item.requestedQuantity.toString(), language)}" +
            (item.actualDeliveredQuantity?.let { " · ${strings.orderCardDelPrefix} ${bidiLtr(it.toString(), language)}" } ?: ""),
        )
        val dateText = item.deliveryCompletionDateLabel?.takeIf { it.isNotBlank() }
          ?: item.requestedDateLabel.takeIf { it.isNotBlank() }
        if (!dateText.isNullOrBlank()) {
          OrderMetaChip(
            icon = Icons.Outlined.Schedule,
            text = bidiLtr(dateText, language),
          )
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.LocationOn,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = item.deliveryAddress,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(13.dp),
        )
      }
    }
  }
}

@Composable
private fun OrderMetaChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  text: String,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(15.dp),
    )
    Spacer(modifier = Modifier.width(5.dp))
    Text(
      text = text,
      style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun UrgentRequestCard(
  item: UrgentRequestListItem,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("urgent_card_${item.shortCode}"),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
    shadowElevation = 1.dp,
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${strings.urgentCardIdPrefix}${bidiLtr(item.shortCode, language)}",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = bidiLtr(item.createdDateLabel, language),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        UrgentStatusBadge(rawStatus = item.rawStatus, label = item.statusLabel)
      }
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = bidiLtr("${item.bottleQuantity} × 19L", language),
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (item.deliveryAddress.isNotBlank()) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = item.deliveryAddress,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (item.reasonNote.isNotBlank()) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "${strings.urgentCardNotePrefix} ${item.reasonNote}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeliveryDateChipRow(
  selectedDateIso: String,
  todayIso: String,
  tomorrowIso: String,
  onSelectDate: (String) -> Unit,
  onPickCustomDate: () -> Unit,
  modifier: Modifier = Modifier,
) {
  FlowRow(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    val isCustom = selectedDateIso != todayIso && selectedDateIso != tomorrowIso
    OrderSelectChip(
      label = localizedString(R.string.orders_date_today),
      selected = selectedDateIso == todayIso,
      onClick = { onSelectDate(todayIso) },
      testTag = "date_chip_today",
    )
    OrderSelectChip(
      label = localizedString(R.string.orders_date_tomorrow),
      selected = selectedDateIso == tomorrowIso,
      onClick = { onSelectDate(tomorrowIso) },
      testTag = "date_chip_tomorrow",
    )
    FilterChip(
      selected = isCustom,
      onClick = onPickCustomDate,
      leadingIcon = {
        Icon(
          imageVector = Icons.Outlined.CalendarToday,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
      },
      label = {
        Text(
          text = if (isCustom) selectedDateIso else localizedString(R.string.orders_date_pick),
          style = MaterialTheme.typography.labelMedium,
          maxLines = 1,
        )
      },
      colors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surface,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        iconColor = MaterialTheme.colorScheme.primary,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
      ),
      border = FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = isCustom,
        borderColor = AquaFlowThemeTokens.extended.subtleBorder,
      ),
      modifier = Modifier
        .heightIn(min = 48.dp)
        .testTag("date_chip_custom"),
    )
  }
}

@Composable
private fun OrderSelectChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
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
      .testTag(testTag),
  )
}

@Composable
fun SavedAddressPicker(
  addresses: List<DeliveryAddress>,
  selectedAddressId: String?,
  onSelectAddress: (DeliveryAddress) -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    addresses.forEach { addr ->
      val selected = addr.id == selectedAddressId || (selectedAddressId == null && addr.isDefault)
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clip(MaterialTheme.shapes.medium)
          .clickable { onSelectAddress(addr) }
          .testTag("order_address_option_${addr.id}"),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
          width = if (selected) 1.5.dp else 1.dp,
          color = if (selected) MaterialTheme.colorScheme.primary else extended.subtleBorder,
        ),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.LocationOn,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = addr.label,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = listOf(addr.displaySummary(), addr.area).filter { it.isNotBlank() }.joinToString(" · "),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (selected) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
fun CancelOrderConfirmDialog(
  shortOrderCode: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .widthIn(max = 480.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Text(
        text = localizedString(R.string.order_cancel_dialog_title),
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
    },
    text = {
      Text(
        text = strings.orderCancelDialogBody(shortOrderCode),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    },
    confirmButton = {
      TextButton(
        onClick = onConfirm,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("confirm_cancel_order_button"),
      ) {
        Text(
          text = localizedString(R.string.order_cancel_confirm),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        )
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("keep_order_button"),
      ) {
        Text(
          text = localizedString(R.string.order_cancel_keep),
          style = MaterialTheme.typography.labelLarge,
        )
      }
    },
  )
}
