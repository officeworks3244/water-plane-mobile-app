package com.example.ui.screens.owner

import com.example.ui.theme.AquaFlowThemeTokens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.components.AquaEmptyView
import com.example.models.CreatedRiderCredentialHandoff
import com.example.models.DeliveryDoc
import com.example.models.OrderDoc
import com.example.models.OwnerCalculations
import com.example.models.RiderDutyRecordDoc
import com.example.models.RiderProfileDoc

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerRidersTabContent(
  riders: List<RiderProfileDoc>,
  orders: List<OrderDoc>,
  deliveries: List<DeliveryDoc>,
  dutyRecords: List<RiderDutyRecordDoc>,
  createdHandoff: CreatedRiderCredentialHandoff?,
  isProcessing: Boolean,
  horizontalPadding: Dp,
  onCreateRider: (name: String, email: String, tempPassword: String, phone: String?, area: String) -> Unit,
  onUpdateRider: (uid: String, name: String, phone: String?, area: String) -> Unit,
  onToggleStatus: (uid: String, newStatus: String) -> Unit,
  onRecordStock: (riderId: String, loaded: Long, returned: Long?) -> Unit,
  onResetPassword: (email: String) -> Unit,
  onDismissHandoff: () -> Unit,
) {
  val extended = AquaFlowThemeTokens.extended
  val clipboard = LocalClipboardManager.current
  var showCreateDialog by remember { mutableStateOf(false) }
  var editTarget by remember { mutableStateOf<RiderProfileDoc?>(null) }
  var stockTarget by remember { mutableStateOf<RiderProfileDoc?>(null) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = horizontalPadding, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    ConsoleSectionHeader(
      title = "Riders",
      count = riders.size,
      actionLabel = "Add Rider",
      onActionClick = { showCreateDialog = true },
      actionTestTag = "owner_add_rider_button",
    )

    if (riders.isEmpty()) {
      AquaEmptyView(
        title = "No Riders Found",
        subtitle = "Tap Add Rider to create a Rider account with email & temporary password.",
      )
    } else {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .testTag("owner_riders_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(riders, key = { it.uid }) { rider ->
          val isActive = rider.accountStatus.equals("active", true)
          val onDuty = rider.dutyStatus.equals("on_duty", true)
          val metrics = OwnerCalculations.computeRiderPerformance(rider, orders, deliveries)
          val latestDuty = dutyRecords.filter { it.riderId == rider.uid }.maxByOrNull { it.dutyDate }
          val recon = OwnerCalculations.computeRiderStockReconciliation(rider, deliveries, latestDuty)

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.subtleBorder),
            shadowElevation = 1.dp,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("owner_rider_card_${rider.uid}"),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(rider.fullName.ifBlank { rider.email }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                  Text("${rider.email} • ${rider.phone.orEmpty().ifBlank { "No phone" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text("Area: ${rider.assignedArea.ifBlank { "Unassigned" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Surface(shape = RoundedCornerShape(6.dp), color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer) {
                    Text(
                      if (isActive) "Active" else "Inactive",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                  Surface(shape = RoundedCornerShape(6.dp), color = if (onDuty) extended.successContainer else MaterialTheme.colorScheme.surfaceVariant) {
                    Text(
                      if (onDuty) "On Duty" else "Off Duty",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = if (onDuty) extended.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }
              }

              Text(
                text = "Assigned: ${metrics.assignedOrders} • Done: ${metrics.completedDeliveries} • Partial: ${metrics.partialDeliveries} • Failed: ${metrics.failedDeliveries} (${metrics.completionRatePercent}%)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = "Stock: Loaded ${recon.loadedFullBottles} | Delivered ${recon.fullDelivered} | Returned ${recon.returnedFullBottles} | Empties ${recon.emptiesCollected} | Diff ${recon.discrepancy}",
                style = MaterialTheme.typography.labelSmall,
                color = if (recon.isBalanced) extended.success else MaterialTheme.colorScheme.error,
              )

              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                TextButton(onClick = { stockTarget = rider }, enabled = !isProcessing, modifier = Modifier.heightIn(min = 48.dp)) {
                  Text("Stock")
                }
                TextButton(onClick = { editTarget = rider }, enabled = !isProcessing, modifier = Modifier.heightIn(min = 48.dp)) {
                  Text("Edit")
                }
                TextButton(onClick = { onResetPassword(rider.email) }, enabled = !isProcessing, modifier = Modifier.heightIn(min = 48.dp)) {
                  Text("Reset Pwd")
                }
                TextButton(onClick = { onToggleStatus(rider.uid, if (isActive) "inactive" else "active") }, enabled = !isProcessing, modifier = Modifier.heightIn(min = 48.dp)) {
                  Text(if (isActive) "Deactivate" else "Activate")
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCreateDialog) {
    CreateRiderDialog(
      onDismiss = { showCreateDialog = false },
      onSubmit = { name, email, pass, phone, area ->
        showCreateDialog = false
        onCreateRider(name, email, pass, phone, area)
      },
    )
  }

  editTarget?.let { rider ->
    var name by rememberSaveable { mutableStateOf(rider.fullName) }
    var phone by rememberSaveable { mutableStateOf(rider.phone.orEmpty()) }
    var area by rememberSaveable { mutableStateOf(rider.assignedArea) }
    var editError by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
      onDismissRequest = { editTarget = null },
      properties = DialogProperties(usePlatformDefaultWidth = false),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 480.dp),
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Edit Rider Profile", fontWeight = FontWeight.Bold) },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(rider.email, {}, enabled = false, label = { Text("Email Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(name, { name = it; editError = null }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(
            value = phone,
            onValueChange = { phone = it; editError = null },
            label = { Text("Phone Number *") },
            placeholder = { Text("e.g. 0300-1234567") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth().testTag("edit_rider_phone_input"),
          )
          OutlinedTextField(area, { area = it }, label = { Text("Assigned Area") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          if (editError != null) Text(editError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            if (name.trim().length < 2) {
              editError = "Enter a valid rider full name."
            } else if (!com.example.utils.PhoneNormalizer.isValidPhone(phone)) {
              editError = "Enter a valid phone number (required for phone sign-in)."
            } else {
              editTarget = null
              onUpdateRider(rider.uid, name.trim(), phone.trim(), area.trim())
            }
          },
          modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Save", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { editTarget = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } },
    )
  }

  stockTarget?.let { rider ->
    var loaded by rememberSaveable { mutableStateOf(rider.loadedFullBottles.toString()) }
    var returned by rememberSaveable { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { stockTarget = null },
      properties = DialogProperties(usePlatformDefaultWidth = false),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 480.dp),
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Load / Reconcile Stock — ${rider.fullName}", fontWeight = FontWeight.Bold) },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(loaded, { loaded = it }, label = { Text("Full Bottles Loaded") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(returned, { returned = it }, label = { Text("Full Bottles Returned (optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            stockTarget = null
            onRecordStock(rider.uid, loaded.toLongOrNull() ?: 0L, returned.toLongOrNull())
          },
          modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Save Stock", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { stockTarget = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } },
    )
  }

  createdHandoff?.let { handoff ->
    AlertDialog(
      onDismissRequest = onDismissHandoff,
      properties = DialogProperties(usePlatformDefaultWidth = false),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 480.dp),
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Rider Account Created", fontWeight = FontWeight.Bold) },
      text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Share these credentials securely with ${handoff.fullName}. For security, this password is NOT stored in Firestore or logs and will not be shown again.", style = MaterialTheme.typography.bodySmall)
          Text("Email: ${handoff.email}", fontWeight = FontWeight.SemiBold)
          Text("Temp Password: ${handoff.temporaryPassword}", fontWeight = FontWeight.SemiBold)
          TextButton(
            onClick = {
              clipboard.setText(AnnotatedString("Email: ${handoff.email}\nPassword: ${handoff.temporaryPassword}"))
            },
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = null)
            Text("  Copy Credentials")
          }
          TextButton(
            onClick = { onResetPassword(handoff.email) },
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("Send Password Reset Email")
          }
        }
      },
      confirmButton = {
        TextButton(onClick = onDismissHandoff, modifier = Modifier.heightIn(min = 48.dp)) { Text("Done", fontWeight = FontWeight.Bold) }
      },
    )
  }
}

@Composable
fun CreateRiderDialog(
  onDismiss: () -> Unit,
  onSubmit: (String, String, String, String?, String) -> Unit,
) {
  var name by rememberSaveable { mutableStateOf("") }
  var email by rememberSaveable { mutableStateOf("") }
  var password by rememberSaveable { mutableStateOf("") }
  var phone by rememberSaveable { mutableStateOf("") }
  var area by rememberSaveable { mutableStateOf("") }
  var passwordVisible by rememberSaveable { mutableStateOf(false) }
  var error by rememberSaveable { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .widthIn(max = 480.dp)
      .testTag("create_rider_dialog"),
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text("Create Rider Account", fontWeight = FontWeight.Bold) },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(name, { name = it; error = null }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("create_rider_name_input"))
        OutlinedTextField(email, { email = it; error = null }, label = { Text("Email Address *") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth().testTag("create_rider_email_input"))
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it; error = null },
          label = { Text("Phone Number *") },
          placeholder = { Text("e.g. 0300-1234567") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          modifier = Modifier.fillMaxWidth().testTag("create_rider_phone_input"),
        )
        OutlinedTextField(
          value = password,
          onValueChange = { password = it; error = null },
          label = { Text("Temporary Password (min 6 chars) *") },
          singleLine = true,
          visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
              Icon(
                imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                contentDescription = if (passwordVisible) "Hide password" else "Show password",
              )
            }
          },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          modifier = Modifier.fillMaxWidth().testTag("create_rider_password_input"),
        )
        OutlinedTextField(area, { area = it }, label = { Text("Assigned Area") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall, modifier = Modifier.testTag("create_rider_error_text"))
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          val cleanEmail = email.trim()
          val cleanName = name.trim()
          val cleanPhone = phone.trim()
          when {
            cleanName.length < 2 -> error = "Enter rider full name."
            !cleanEmail.contains("@") || !cleanEmail.contains(".") -> error = "Enter a valid email address (required)."
            !com.example.utils.PhoneNormalizer.isValidPhone(cleanPhone) -> error = "Enter a valid phone number (required)."
            password.length < 6 -> error = "Temporary password must be at least 6 characters."
            else -> onSubmit(cleanName, cleanEmail, password, cleanPhone, area.trim())
          }
        },
        modifier = Modifier.heightIn(min = 48.dp).testTag("create_rider_submit_button"),
      ) { Text("Create Rider", fontWeight = FontWeight.Bold) }
    },
    dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } },
  )
}
