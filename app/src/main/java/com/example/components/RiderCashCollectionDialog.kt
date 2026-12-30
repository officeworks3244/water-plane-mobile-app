package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.localization.LocalAppStrings
import com.example.models.CashCollectionType
import com.example.models.formatDateOnly
import com.example.models.formatPkr
import com.example.models.generatePaymentReference
import com.example.ui.theme.AquaFlowThemeTokens

/**
 * Rider payment collection dialog supporting Cash, Easypaisa, and JazzCash.
 * Digital methods are strictly submitted as pending Admin verification.
 * Riders cannot modify customer bottle rates or bill totals here.
 */
@Composable
fun RiderCashCollectionDialog(
  deliveryId: String,
  customerLabel: String,
  onConfirm: (
    collectionType: CashCollectionType,
    cashReceived: Boolean,
    amountReceived: Double,
    paymentDate: String,
    note: String,
    referenceId: String,
  ) -> Unit,
  onDismiss: () -> Unit,
  suggestedAmount: Double = 0.0,
  onConfirmWithMethod: ((
    collectionType: CashCollectionType,
    paymentMethod: String,
    transactionRef: String,
    cashReceived: Boolean,
    amountReceived: Double,
    paymentDate: String,
    note: String,
    referenceId: String,
  ) -> Unit)? = null,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val referenceId = remember(deliveryId) { generatePaymentReference("cash", deliveryId) }
  var selectedTypeName by rememberSaveable { mutableStateOf(CashCollectionType.DAILY_SALE.name) }
  val selectedType = CashCollectionType.valueOf(selectedTypeName)
  var selectedMethod by rememberSaveable { mutableStateOf("cash") }
  val isDigital = selectedMethod != "cash"
  var txRefText by rememberSaveable { mutableStateOf("") }
  var cashReceived by rememberSaveable { mutableStateOf(true) }
  val defaultAmountText = remember(suggestedAmount) {
    if (suggestedAmount > 0.0) {
      if (suggestedAmount % 1.0 == 0.0) suggestedAmount.toLong().toString() else String.format("%.2f", suggestedAmount)
    } else ""
  }
  var amountText by rememberSaveable(deliveryId) { mutableStateOf(defaultAmountText) }
  var dateText by rememberSaveable { mutableStateOf(formatDateOnly(System.currentTimeMillis())) }
  var noteText by rememberSaveable { mutableStateOf("") }
  var errorText by rememberSaveable { mutableStateOf<String?>(null) }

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
        text = strings.riderCashDialogTitle,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        modifier = Modifier.testTag("rider_cash_dialog_title"),
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "${strings.stopLabel}: $customerLabel",
          style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
        )

        if (suggestedAmount > 0.0) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = strings.riderRemainingPayableHint(formatPkr(suggestedAmount)),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        Text(
          text = strings.collectionCategoryLabel,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          CashCollectionType.entries.forEach { type ->
            val selected = type == selectedType
            val label = when (type) {
              CashCollectionType.DAILY_SALE -> strings.paymentTypeDailySale
              CashCollectionType.MONTHLY_BILL -> strings.paymentTypeMonthlyBill
            }
            FilterChip(
              selected = selected,
              onClick = { selectedTypeName = type.name },
              label = {
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
              },
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("rider_cash_type_${type.wireValue}"),
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.primary,
              ),
            )
          }
        }

        Text(
          text = strings.paymentMethodLabel,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(
            "cash" to strings.paymentMethodCash,
            "easypaisa" to "Easypaisa",
            "jazzcash" to "JazzCash",
          ).forEach { (wire, label) ->
            FilterChip(
              selected = selectedMethod == wire,
              onClick = {
                selectedMethod = wire
                errorText = null
              },
              label = { Text(label, fontWeight = FontWeight.SemiBold) },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("rider_payment_method_$wire"),
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
            )
          }
        }

        if (isDigital) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = extended.warningContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = strings.digitalPendingVerificationNote,
              style = MaterialTheme.typography.labelSmall,
              color = extended.onWarningContainer,
              modifier = Modifier.padding(10.dp),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = strings.paymentReceivedToggleLabel,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Switch(
            checked = cashReceived,
            onCheckedChange = {
              cashReceived = it
              if (!it) {
                amountText = ""
                errorText = null
              }
            },
            modifier = Modifier.testTag("rider_cash_received_switch"),
          )
        }

        if (cashReceived) {
          OutlinedTextField(
            value = amountText,
            onValueChange = { raw ->
              amountText = raw.filter { ch -> ch.isDigit() || ch == '.' }
              errorText = null
            },
            label = { Text(strings.amountReceivedPkrLabel) },
            placeholder = { Text(strings.enterAmountPkrHint) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("rider_cash_amount_input"),
          )

          if (isDigital) {
            OutlinedTextField(
              value = txRefText,
              onValueChange = {
                txRefText = it.trim().take(60)
                errorText = null
              },
              label = { Text(strings.transactionRefOptionalLabel) },
              singleLine = true,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("rider_digital_tx_ref_input"),
            )
          }
        }

        OutlinedTextField(
          value = dateText,
          onValueChange = {
            dateText = it.trim()
            errorText = null
          },
          label = { Text(strings.collectionDateLabel) },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("rider_cash_date_input"),
        )

        OutlinedTextField(
          value = noteText,
          onValueChange = { noteText = it.take(200) },
          label = { Text(strings.optionalNoteLabel) },
          maxLines = 2,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("rider_cash_note_input"),
        )

        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Text(
            text = "${strings.refPrefix} #${referenceId.takeLast(8).uppercase()}\n${strings.submittedForAdminReviewNote}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(10.dp),
          )
        }

        if (errorText != null) {
          Text(
            text = errorText.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("rider_cash_error_text"),
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          val cleanDate = dateText.trim()
          if (!cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
            errorText = strings.invalidDateFormatError
            return@TextButton
          }
          val parsedAmount = if (cashReceived) amountText.trim().toDoubleOrNull() else 0.0
          if (cashReceived && (parsedAmount == null || parsedAmount <= 0.0 || parsedAmount > 1_000_000.0)) {
            errorText = strings.invalidAmountRangeError
            return@TextButton
          }
          val methodCallback = onConfirmWithMethod
          if (methodCallback != null) {
            methodCallback(
              selectedType,
              selectedMethod,
              txRefText.trim(),
              cashReceived,
              parsedAmount ?: 0.0,
              cleanDate,
              noteText.trim(),
              referenceId,
            )
          } else {
            onConfirm(selectedType, cashReceived, parsedAmount ?: 0.0, cleanDate, noteText.trim(), referenceId)
          }
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("rider_cash_confirm_button"),
      ) {
        Text(strings.saveCollectionCta, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("rider_cash_cancel_button"),
      ) {
        Text(strings.cancelCta)
      }
    },
  )
}
