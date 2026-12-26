package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.DialogProperties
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
import com.example.models.CashCollectionType
import com.example.models.formatDateOnly
import com.example.models.generatePaymentReference
import com.example.ui.theme.AquaFlowThemeTokens

/**
 * Rider-facing cash collection dialog.
 * Strictly displays zero bottle rates, monthly bill totals, or customer financial balances.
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
) {
  val extended = AquaFlowThemeTokens.extended
  val referenceId = remember(deliveryId) { generatePaymentReference("cash", deliveryId) }
  var selectedTypeName by rememberSaveable { mutableStateOf(CashCollectionType.DAILY_SALE.name) }
  val selectedType = CashCollectionType.valueOf(selectedTypeName)
  var cashReceived by rememberSaveable { mutableStateOf(true) }
  var amountText by rememberSaveable { mutableStateOf("") }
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
        text = "Record Cash Collected",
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
          text = "Stop: $customerLabel",
          style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
        )

        Text(
          text = "Collection Category",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          CashCollectionType.entries.forEach { type ->
            val selected = type == selectedType
            FilterChip(
              selected = selected,
              onClick = { selectedTypeName = type.name },
              label = {
                Text(
                  text = type.label,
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

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Cash Received",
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
            label = { Text("Amount Actually Received (PKR)") },
            placeholder = { Text("Enter PKR amount") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("rider_cash_amount_input"),
          )
        }

        OutlinedTextField(
          value = dateText,
          onValueChange = {
            dateText = it.trim()
            errorText = null
          },
          label = { Text("Collection Date (YYYY-MM-DD)") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("rider_cash_date_input"),
        )

        OutlinedTextField(
          value = noteText,
          onValueChange = { noteText = it.take(200) },
          label = { Text("Optional Note") },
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
            text = "Reference: #${referenceId.takeLast(8).uppercase()}\nSubmitted for end-of-day handover.",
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
            errorText = "Use YYYY-MM-DD format for the date."
            return@TextButton
          }
          val parsedAmount = if (cashReceived) amountText.trim().toDoubleOrNull() else 0.0
          if (cashReceived && (parsedAmount == null || parsedAmount <= 0.0 || parsedAmount > 1_000_000.0)) {
            errorText = "Enter a valid PKR amount between 1 and 1,000,000."
            return@TextButton
          }
          onConfirm(selectedType, cashReceived, parsedAmount ?: 0.0, cleanDate, noteText.trim(), referenceId)
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("rider_cash_confirm_button"),
      ) {
        Text("Save Collection", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("rider_cash_cancel_button"),
      ) {
        Text("Cancel")
      }
    },
  )
}
