package com.example.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/**
 * Shared operation feedback: short messages auto-dismiss; long messages expose a View action.
 * The host receives the real operation result message and its source clears it after display.
 */
@Composable
fun AquaOperationSnackbarHost(
  message: String?,
  isError: Boolean,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val hostState = remember { SnackbarHostState() }
  var expandedMessage by remember { mutableStateOf<String?>(null) }
  var expandedError by remember { mutableStateOf(false) }

  LaunchedEffect(message) {
    if (!message.isNullOrBlank()) {
      val needsView = message.length > 110
      val result = hostState.showSnackbar(
        message = (if (isError) "Failed: " else "Success: ") + message,
        actionLabel = if (needsView) "View" else null,
        withDismissAction = true,
        duration = if (needsView) SnackbarDuration.Indefinite else SnackbarDuration.Short,
      )
      if (result == SnackbarResult.ActionPerformed) {
        expandedMessage = message
        expandedError = isError
      }
      onDismiss()
    }
  }

  SnackbarHost(hostState = hostState, modifier = modifier)
  expandedMessage?.let { fullMessage ->
    AlertDialog(
      onDismissRequest = { expandedMessage = null },
      title = { Text(if (expandedError) "Operation failed" else "Operation successful") },
      text = { Text(fullMessage) },
      confirmButton = {
        TextButton(onClick = { expandedMessage = null }) { Text("Close") }
      },
    )
  }
}
