package com.example.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.models.DigitalPaymentMethod
import com.example.models.PaymentStatusLabel
import com.example.models.formatDateOnly
import com.example.models.generatePaymentReference
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun PaymentStatusChip(
  statusWire: String,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val parsed = PaymentStatusLabel.fromWire(statusWire)
  val (bg, fg) = when (parsed) {
    PaymentStatusLabel.VERIFIED, PaymentStatusLabel.PAID -> extended.successContainer to extended.onSuccessContainer
    PaymentStatusLabel.PENDING_VERIFICATION, PaymentStatusLabel.SUBMITTED, PaymentStatusLabel.ISSUED, PaymentStatusLabel.DRAFT ->
      extended.warningContainer to extended.onWarningContainer
    PaymentStatusLabel.REJECTED, PaymentStatusLabel.FLAGGED, PaymentStatusLabel.OVERDUE, PaymentStatusLabel.VOIDED, PaymentStatusLabel.REVERSED ->
      MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    PaymentStatusLabel.RECORDED, PaymentStatusLabel.POSTED ->
      MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
  }
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.small,
    color = bg,
  ) {
    Text(
      text = parsed.label,
      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
      color = fg,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}

/**
 * Manual Easypaisa / JazzCash payment submission dialog.
 * Never marks a payment as paid automatically — every entry starts as Pending Verification.
 */
@Composable
fun DigitalPaymentSubmissionDialog(
  customerId: String,
  defaultBillingMonth: String,
  onConfirm: (
    method: DigitalPaymentMethod,
    transactionRef: String,
    amount: Double,
    paymentDate: String,
    billingMonth: String?,
    proofUri: String?,
    note: String,
    referenceId: String,
  ) -> Unit,
  onDismiss: () -> Unit,
) {
  var method by rememberSaveable { mutableStateOf(DigitalPaymentMethod.EASYPAISA) }
  var txRef by rememberSaveable { mutableStateOf("") }
  var amountText by rememberSaveable { mutableStateOf("") }
  var dateText by rememberSaveable { mutableStateOf(formatDateOnly(System.currentTimeMillis())) }
  var noteText by rememberSaveable { mutableStateOf("") }
  var proofUri by rememberSaveable { mutableStateOf<String?>(null) }
  var errorText by rememberSaveable { mutableStateOf<String?>(null) }
  val referenceId = remember(customerId, method) {
    generatePaymentReference(method.wireValue, customerId)
  }

  val photoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    proofUri = uri?.toString()
  }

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
        text = "Submit Digital Payment",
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
          text = "Enter your transfer details below. Payments remain Pending Verification until confirmed by the plant owner.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          DigitalPaymentMethod.entries.forEach { option ->
            val selected = method == option
            Surface(
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable { method = option }
                .testTag("payment_method_${option.wireValue}"),
              shape = MaterialTheme.shapes.medium,
              color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
              border = BorderStroke(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else AquaFlowThemeTokens.extended.subtleBorder,
              ),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = option.label,
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        AquaTextField(
          label = "Transaction Reference / TID",
          value = txRef,
          onValueChange = {
            txRef = it.take(80)
            errorText = null
          },
          placeholder = "e.g., EP-1234567890",
          leadingIcon = Icons.Outlined.ReceiptLong,
          testTag = "digital_payment_txref_input",
        )
        AquaTextField(
          label = "Amount Paid (PKR)",
          value = amountText,
          onValueChange = { raw ->
            if (raw.length <= 9 && raw.all { it.isDigit() || it == '.' }) {
              amountText = raw
              errorText = null
            }
          },
          placeholder = "Enter PKR amount",
          leadingIcon = Icons.Outlined.Payments,
          keyboardType = KeyboardType.Decimal,
          testTag = "digital_payment_amount_input",
        )
        AquaTextField(
          label = "Transaction Date (YYYY-MM-DD)",
          value = dateText,
          onValueChange = { dateText = it.take(10) },
          placeholder = "YYYY-MM-DD",
          leadingIcon = Icons.Outlined.CalendarToday,
          testTag = "digital_payment_date_input",
        )
        AquaTextField(
          label = "Optional Note",
          value = noteText,
          onValueChange = { noteText = it.take(180) },
          placeholder = "Optional sender name or note",
          leadingIcon = Icons.Outlined.Notes,
          singleLine = false,
          testTag = "digital_payment_note_input",
        )
        AquaSecondaryButton(
          text = if (proofUri != null) "Payment Proof Attached" else "Attach Payment Proof (Optional)",
          onClick = {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          leadingIcon = Icons.Outlined.AddPhotoAlternate,
          testTag = "digital_payment_proof_button",
        )

        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Text(
            text = "Submission Ref: #${referenceId.takeLast(8).uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
              .padding(horizontal = 10.dp, vertical = 8.dp)
              .testTag("digital_payment_ref_text"),
          )
        }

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
          val cleanTx = txRef.trim()
          val amt = amountText.trim().toDoubleOrNull()
          val cleanDate = dateText.trim()
          when {
            cleanTx.length < 4 -> errorText = "Enter a valid transaction reference ID (min 4 characters)."
            amt == null || amt <= 0.0 || amt > 1_000_000.0 -> errorText = "Enter a valid PKR amount (1–1,000,000)."
            !cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) -> errorText = "Use YYYY-MM-DD date format."
            else -> onConfirm(
              method,
              cleanTx,
              amt,
              cleanDate,
              defaultBillingMonth.ifBlank { null },
              proofUri,
              noteText.trim(),
              referenceId,
            )
          }
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("digital_payment_submit_button"),
      ) {
        Text("Submit for Review", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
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
