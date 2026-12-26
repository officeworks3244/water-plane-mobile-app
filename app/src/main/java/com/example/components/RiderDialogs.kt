package com.example.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.models.generateBottleTxReference
import com.example.ui.theme.AquaFlowThemeTokens

enum class BottleExchangeActionMode(
  val title: String,
  val quantityLabel: String,
  val confirmLabel: String,
  val refPrefix: String,
) {
  EXTRA_FULL(
    title = "Issue Extra Full Bottles",
    quantityLabel = "Extra Full Bottles Issued",
    confirmLabel = "Issue Bottles",
    refPrefix = "ext",
  ),
  EMPTY_RETURN(
    title = "Record Empty Bottle Return",
    quantityLabel = "Empty Bottles Returned",
    confirmLabel = "Record Return",
    refPrefix = "ret",
  ),
}

/**
 * Dialog shown when a rider starts duty.
 * Loaded full bottles starts blank (optional) so stock counts are never fabricated.
 */
@Composable
fun StartDutyDialog(
  onConfirm: (loadedFullBottles: Long?) -> Unit,
  onDismiss: () -> Unit,
) {
  var loadedText by rememberSaveable { mutableStateOf("") }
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
        text = "Start Duty Shift",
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
          text = "Optionally enter the exact number of full 19L bottles loaded onto your vehicle at duty start. Leave blank if loading is not recorded yet.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AquaTextField(
          label = "Full Bottles Loaded (Optional)",
          value = loadedText,
          onValueChange = { raw ->
            if (raw.length <= 4 && raw.all { it.isDigit() }) {
              loadedText = raw
              errorText = null
            }
          },
          placeholder = "e.g., 20 (optional)",
          leadingIcon = Icons.Outlined.Inventory2,
          keyboardType = KeyboardType.Number,
          testTag = "start_duty_loaded_bottles_input",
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
          val trimmed = loadedText.trim()
          if (trimmed.isEmpty()) {
            onConfirm(null)
          } else {
            val parsed = trimmed.toLongOrNull()
            if (parsed == null || parsed < 0L || parsed > 1000L) {
              errorText = "Enter a valid loaded bottle count between 0 and 1000."
            } else {
              onConfirm(parsed)
            }
          }
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("start_duty_confirm_button"),
      ) {
        Text("Start Duty", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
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

/**
 * Dialog for recording either extra full bottles issued or later empty bottle returns.
 * Generates an idempotent referenceId shown to the rider to prevent duplicate double-counting.
 */
@Composable
fun BottleExchangeActionDialog(
  mode: BottleExchangeActionMode,
  customerId: String,
  customerLabel: String,
  deliveryId: String?,
  pendingEmpties: Long,
  onConfirm: (quantity: Long, note: String, referenceId: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val referenceId = remember(mode, customerId, deliveryId) {
    generateBottleTxReference(mode.refPrefix, customerId, deliveryId)
  }
  var quantityText by rememberSaveable { mutableStateOf("") }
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
        text = mode.title,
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
          text = "Customer: $customerLabel • Current pending empties: $pendingEmpties",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AquaTextField(
          label = mode.quantityLabel,
          value = quantityText,
          onValueChange = { raw ->
            if (raw.length <= 3 && raw.all { it.isDigit() }) {
              quantityText = raw
              errorText = null
            }
          },
          placeholder = "Enter quantity (1–200)",
          leadingIcon = Icons.Outlined.WaterDrop,
          keyboardType = KeyboardType.Number,
          testTag = "bottle_exchange_qty_input",
        )
        AquaTextField(
          label = "Optional Note",
          value = noteText,
          onValueChange = { noteText = it.take(180) },
          placeholder = "Optional remarks",
          leadingIcon = Icons.Outlined.Notes,
          singleLine = false,
          testTag = "bottle_exchange_note_input",
        )
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Text(
            text = "Reference: #${referenceId.takeLast(8).uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
              .padding(horizontal = 10.dp, vertical = 8.dp)
              .testTag("bottle_exchange_reference_text"),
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
          val qty = quantityText.trim().toLongOrNull()
          if (qty == null || qty < 1L || qty > 200L) {
            errorText = "Enter a valid quantity between 1 and 200."
          } else {
            onConfirm(qty, noteText.trim(), referenceId)
          }
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("bottle_exchange_confirm_button"),
      ) {
        Text(mode.confirmLabel, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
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
