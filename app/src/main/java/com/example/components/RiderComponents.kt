package com.example.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.models.BottleExchangeSummary
import com.example.models.FailedDeliveryReason
import com.example.models.RiderDeliveryItem
import com.example.models.RiderDeliveryStatus
import com.example.models.RiderDutyStatus
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun RiderDutyBadge(
  status: RiderDutyStatus,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val isOn = status == RiderDutyStatus.ON_DUTY
  Surface(
    modifier = modifier,
    shape = CircleShape,
    color = if (isOn) extended.successContainer else MaterialTheme.colorScheme.surfaceVariant,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Box(
        modifier = Modifier
          .size(8.dp)
          .clip(CircleShape)
          .background(if (isOn) extended.success else MaterialTheme.colorScheme.onSurfaceVariant),
      )
      Text(
        text = status.label,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = if (isOn) extended.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun RiderDeliveryStatusBadge(
  status: RiderDeliveryStatus,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val (bg, fg) = when (status) {
    RiderDeliveryStatus.SCHEDULED -> extended.warningContainer to extended.onWarningContainer
    RiderDeliveryStatus.OUT_FOR_DELIVERY -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
    RiderDeliveryStatus.DELIVERED -> extended.successContainer to extended.onSuccessContainer
    RiderDeliveryStatus.PARTIALLY_DELIVERED -> extended.warningContainer to extended.onWarningContainer
    RiderDeliveryStatus.FAILED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
  }
  Surface(
    modifier = modifier,
    shape = CircleShape,
    color = bg,
  ) {
    Text(
      text = status.label,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
      color = fg,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
    )
  }
}

@Composable
fun RiderKpiTile(
  label: String,
  value: String,
  accentColor: Color,
  containerColor: Color,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
    shadowElevation = 1.dp,
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Box(
        modifier = Modifier
          .size(10.dp)
          .clip(CircleShape)
          .background(accentColor),
      )
      Spacer(modifier = Modifier.height(10.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/**
 * Rider order card — strictly excludes customer phone numbers, bottle rates, and financial balances.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RiderDeliveryCard(
  item: RiderDeliveryItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.large)
      .clickable(onClick = onClick)
      .testTag("rider_delivery_card_${item.shortCode}"),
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
            text = item.customerLabel,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Area: ${item.area}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        RiderDeliveryStatusBadge(status = item.status)
      }
      Spacer(modifier = Modifier.height(10.dp))
      Row(verticalAlignment = Alignment.Top) {
        Icon(
          imageVector = Icons.Outlined.LocationOn,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier
            .padding(top = 2.dp)
            .size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = item.deliveryAddress,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (item.landmark.isNotBlank()) {
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Landmark: ${item.landmark}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        if (item.deliveryDate.isNotBlank()) {
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "Date: ${item.deliveryDate}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }
      Spacer(modifier = Modifier.height(10.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FlowRow(
          modifier = Modifier.weight(1f),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.WaterDrop, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "${item.requestedQuantity} × 19L",
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Schedule, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = item.timeSlot,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(13.dp),
        )
      }
      if (!item.previousIssueNote.isNullOrBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "Previous issue: ${item.previousIssueNote}",
          style = MaterialTheme.typography.labelSmall,
          color = extended.warning,
        )
      }
    }
  }
}

/**
 * Dialog for entering explicit Actual Full Bottles Delivered, Empty Bottles Collected,
 * auto-computed extra bottles, optional note, and optional zero-permission Photo Picker.
 */
@Composable
fun CompleteDeliveryDialog(
  requestedQuantity: Long,
  isPartialMode: Boolean,
  onConfirm: (actualDelivered: Long, emptiesCollected: Long, note: String, photoUri: String?) -> Unit,
  onDismiss: () -> Unit,
  collectCashAtCompletion: Boolean = false,
  bottleRateForCollection: Double = 0.0,
  onConfirmWithCash: ((
    actualDelivered: Long,
    emptiesCollected: Long,
    note: String,
    photoUri: String?,
    cashReceived: Boolean,
    amountReceived: Double,
  ) -> Unit)? = null,
) {
  val extended = AquaFlowThemeTokens.extended
  var deliveredText by rememberSaveable(requestedQuantity, isPartialMode) {
    mutableStateOf(
      if (isPartialMode) (requestedQuantity - 1L).coerceAtLeast(1L).toString()
      else requestedQuantity.coerceIn(1L, 200L).toString(),
    )
  }
  var emptiesText by rememberSaveable { mutableStateOf("0") }
  var noteText by rememberSaveable { mutableStateOf("") }
  var selectedPhotoUri by rememberSaveable { mutableStateOf<String?>(null) }
  var cashReceived by rememberSaveable(requestedQuantity, isPartialMode) { mutableStateOf(true) }
  var cashAmountManuallyEdited by rememberSaveable(requestedQuantity, isPartialMode) { mutableStateOf(false) }
  var cashAmountText by rememberSaveable(requestedQuantity, isPartialMode) {
    mutableStateOf(
      ((if (isPartialMode) (requestedQuantity - 1L).coerceAtLeast(1L) else requestedQuantity) * bottleRateForCollection)
        .let { if (it % 1.0 == 0.0) it.toLong().toString() else String.format(java.util.Locale.US, "%.2f", it) },
    )
  }
  var errorText by rememberSaveable { mutableStateOf<String?>(null) }
  val expectedCashAmount = (deliveredText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L) * bottleRateForCollection
  val expectedCashAmountLabel = if (expectedCashAmount % 1.0 == 0.0) expectedCashAmount.toLong().toString()
  else String.format(java.util.Locale.US, "%.2f", expectedCashAmount)

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    selectedPhotoUri = uri?.toString()
  }

  val parsedDel = deliveredText.toLongOrNull() ?: 0L
  val parsedEmp = emptiesText.toLongOrNull() ?: 0L
  val exchange = BottleExchangeSummary.calculate(parsedDel, parsedEmp)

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
        text = if (isPartialMode) "Mark Partially Delivered" else "Mark Delivered",
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Requested quantity: $requestedQuantity × 19L. Enter the exact delivered and empty bottle counts below.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AquaTextField(
          label = "Actual Full Bottles Delivered",
          value = deliveredText,
          onValueChange = { raw ->
            if (raw.length <= 3 && raw.all { it.isDigit() }) {
              deliveredText = raw
              if (!cashAmountManuallyEdited) {
                val qty = raw.toLongOrNull() ?: 0L
                val due = qty * bottleRateForCollection
                cashAmountText = if (due % 1.0 == 0.0) due.toLong().toString()
                else String.format(java.util.Locale.US, "%.2f", due)
              }
              errorText = null
            }
          },
          placeholder = requestedQuantity.toString(),
          leadingIcon = Icons.Outlined.WaterDrop,
          keyboardType = KeyboardType.Number,
          testTag = "rider_actual_delivered_input",
        )
        AquaTextField(
          label = "Empty Bottles Collected",
          value = emptiesText,
          onValueChange = { raw ->
            if (raw.length <= 3 && raw.all { it.isDigit() }) {
              emptiesText = raw
              errorText = null
            }
          },
          placeholder = "Enter 0 if none returned",
          leadingIcon = Icons.Outlined.WaterDrop,
          keyboardType = KeyboardType.Number,
          testTag = "rider_empties_collected_input",
        )

        if (parsedDel > 0L) {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (exchange.extraFullBottlesGiven > 0L) extended.warningContainer else extended.successContainer,
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = when {
                  exchange.extraFullBottlesGiven > 0L ->
                    "Extra full bottles given: ${exchange.extraFullBottlesGiven}"
                  exchange.previousEmptiesRecovered > 0L ->
                    "Previous empty bottles recovered: ${exchange.previousEmptiesRecovered}"
                  else -> "Balanced 1:1 exchange"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (exchange.extraFullBottlesGiven > 0L) extended.onWarningContainer else extended.onSuccessContainer,
              )
            }
          }
        }

        if (collectCashAtCompletion && bottleRateForCollection > 0.0) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = "Cash collection for this delivery",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Amount to collect: PKR $expectedCashAmountLabel",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("Cash received", style = MaterialTheme.typography.bodyMedium)
                Switch(
                  checked = cashReceived,
                  onCheckedChange = { cashReceived = it },
                  modifier = Modifier.testTag("delivery_cash_received_switch"),
                )
              }
              if (cashReceived) {
                AquaTextField(
                  label = "Amount actually received (PKR)",
                  value = cashAmountText,
                  placeholder = "0",
                  onValueChange = {
                    cashAmountText = it.filter { ch -> ch.isDigit() || ch == '.' }
                    cashAmountManuallyEdited = true
                    errorText = null
                  },
                  keyboardType = KeyboardType.Decimal,
                  testTag = "delivery_cash_amount_input",
                )
              }
            }
          }
        }

        AquaTextField(
          label = "Optional Delivery Note",
          value = noteText,
          onValueChange = { noteText = it.take(180) },
          placeholder = "Optional remarks",
          leadingIcon = Icons.Outlined.Notes,
          singleLine = false,
          testTag = "rider_delivery_note_input",
        )

        AquaSecondaryButton(
          text = if (selectedPhotoUri != null) "Photo Attached" else "Attach Photo (Optional)",
          onClick = {
            photoPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
          },
          leadingIcon = Icons.Outlined.AddPhotoAlternate,
          testTag = "rider_attach_photo_button",
        )

        if (errorText != null) {
          Text(
            text = errorText!!,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          val del = deliveredText.trim().toLongOrNull()
          val emp = emptiesText.trim().toLongOrNull() ?: 0L
          when {
            del == null || del < 1L || del > 200L -> errorText = "Enter actual delivered bottles (1–200)."
            emp < 0L || emp > 200L -> errorText = "Enter valid empty bottles collected (0–200)."
            isPartialMode && requestedQuantity > 0L && del >= requestedQuantity ->
              errorText = "Partial delivery must be less than $requestedQuantity bottles."
            else -> {
              val cashAmount = if (cashReceived) cashAmountText.toDoubleOrNull() else 0.0
              if (collectCashAtCompletion && cashReceived && (cashAmount == null || cashAmount <= 0.0)) {
                errorText = "Enter the cash amount received, or switch Cash received off."
              } else if (onConfirmWithCash != null) {
                onConfirmWithCash(del, emp, noteText.trim(), selectedPhotoUri, cashReceived, cashAmount ?: 0.0)
              } else {
                onConfirm(del, emp, noteText.trim(), selectedPhotoUri)
              }
            }
          }
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("rider_complete_confirm_button"),
      ) {
        Text("Confirm", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text("Cancel")
      }
    },
  )
}

@Composable
fun FailedDeliveryReasonDialog(
  onConfirm: (FailedDeliveryReason, String) -> Unit,
  onDismiss: () -> Unit,
) {
  var selected by rememberSaveable { mutableStateOf(FailedDeliveryReason.DOOR_LOCKED) }
  var otherNote by rememberSaveable { mutableStateOf("") }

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
        text = "Mark Delivery Failed",
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Select the reason this delivery could not be completed:",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FailedDeliveryReason.entries.forEach { reason ->
          val active = selected == reason
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .clip(MaterialTheme.shapes.medium)
              .clickable { selected = reason }
              .testTag("failed_reason_${reason.name.lowercase()}"),
            shape = MaterialTheme.shapes.medium,
            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
              width = if (active) 1.5.dp else 1.dp,
              color = if (active) MaterialTheme.colorScheme.primary else AquaFlowThemeTokens.extended.subtleBorder,
            ),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = reason.label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              if (active) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
        AquaTextField(
          label = "Optional Note",
          value = otherNote,
          onValueChange = { otherNote = it.take(150) },
          placeholder = "Add any helpful note (optional)",
          singleLine = false,
          testTag = "failed_other_note_input",
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onConfirm(selected, otherNote.trim()) },
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("rider_failed_confirm_button"),
      ) {
        Text("Mark Failed", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text("Cancel")
      }
    },
  )
}
