package com.example.ui.screens.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.components.AquaNoticeBanner
import com.example.components.AquaPrimaryButton
import com.example.localization.LocalAppStrings
import com.example.models.AdminProfileDoc
import com.example.models.AuthNoticeKind

@Composable
fun AdminsTabContent(
  admins: List<AdminProfileDoc>,
  isPrimaryOwner: Boolean,
  isProcessing: Boolean,
  horizontalPadding: Dp,
  onCreateAdmin: (String, String, String, Map<String, Boolean>) -> Unit,
  onUpdateStatus: (String, String) -> Unit,
  onUpdatePermissions: (String, Map<String, Boolean>) -> Unit,
  onResetPassword: (String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var showCreateDialog by remember { mutableStateOf(false) }
  var editPermissionsTarget by remember { mutableStateOf<AdminProfileDoc?>(null) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = horizontalPadding, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = strings.adminManagementTitle,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = if (isPrimaryOwner) strings.adminManagementSubtitle else strings.ownerOnlyAdminCreationError,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (isPrimaryOwner) {
        AquaPrimaryButton(
          text = strings.adminCreateCta,
          onClick = { showCreateDialog = true },
          testTag = "create_admin_button",
        )
      }
    }

    if (!isPrimaryOwner) {
      AquaNoticeBanner(
        kind = AuthNoticeKind.WARNING,
        title = strings.authAccessDenied,
        message = strings.ownerOnlyAdminCreationError,
        testTag = "admin_access_warning",
      )
    }

    if (admins.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = strings.adminEmptyListMessage,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
      ) {
        items(admins, key = { it.uid }) { admin ->
          AdminAccountCard(
            admin = admin,
            isPrimaryOwner = isPrimaryOwner,
            isProcessing = isProcessing,
            onToggleStatus = { newStatus -> onUpdateStatus(admin.uid, newStatus) },
            onEditPermissions = { editPermissionsTarget = admin },
            onResetPassword = { onResetPassword(admin.email) },
          )
        }
      }
    }
  }

  if (showCreateDialog) {
    CreateAdminDialog(
      onDismiss = { showCreateDialog = false },
      onSubmit = { email, pass, name, perms ->
        showCreateDialog = false
        onCreateAdmin(email, pass, name, perms)
      },
    )
  }

  editPermissionsTarget?.let { admin ->
    EditAdminPermissionsDialog(
      admin = admin,
      onDismiss = { editPermissionsTarget = null },
      onSave = { perms ->
        editPermissionsTarget = null
        onUpdatePermissions(admin.uid, perms)
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminAccountCard(
  admin: AdminProfileDoc,
  isPrimaryOwner: Boolean,
  isProcessing: Boolean,
  onToggleStatus: (String) -> Unit,
  onEditPermissions: () -> Unit,
  onResetPassword: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val isActive = admin.accountStatus.equals("active", ignoreCase = true)
  val permissionLabels = mapOf(
    "customers" to strings.adminPermCustomers,
    "riders" to strings.adminPermRiders,
    "orders" to strings.adminPermOrders,
    "deliveries" to strings.adminPermDeliveries,
    "stock" to strings.adminPermStock,
    "payments" to strings.adminPermPayments,
    "reports" to strings.adminPermReports,
    "complaints" to strings.adminPermComplaints,
    "notifications" to strings.adminPermNotifications,
  )

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("admin_card_${admin.uid}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = admin.fullName.ifBlank { admin.email },
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = admin.email,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.padding(start = 8.dp),
        ) {
          Text(
            text = if (isActive) strings.adminStatusActive else strings.adminStatusInactive,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      val activePerms = admin.permissions
        .filter { it.value }
        .keys
        .map { key -> permissionLabels[key] ?: key }
      if (activePerms.isNotEmpty()) {
        Text(
          text = "${strings.adminPermissionsTitle}: ${activePerms.joinToString(", ")}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      if (isPrimaryOwner) {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          TextButton(
            onClick = onEditPermissions,
            enabled = !isProcessing,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("admin_edit_perms_${admin.uid}"),
          ) {
            Text(strings.adminEditPermissionsTitle)
          }
          TextButton(
            onClick = onResetPassword,
            enabled = !isProcessing,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("admin_reset_pwd_${admin.uid}"),
          ) {
            Text(strings.adminResetPasswordCta)
          }
          TextButton(
            onClick = { onToggleStatus(if (isActive) "inactive" else "active") },
            enabled = !isProcessing,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("admin_toggle_status_${admin.uid}"),
          ) {
            Text(if (isActive) strings.adminDeactivateCta else strings.adminActivateCta)
          }
        }
      }
    }
  }
}

@Composable
fun CreateAdminDialog(
  onDismiss: () -> Unit,
  onSubmit: (String, String, String, Map<String, Boolean>) -> Unit,
) {
  val strings = LocalAppStrings.current
  var fullName by rememberSaveable { mutableStateOf("") }
  var email by rememberSaveable { mutableStateOf("") }
  var password by rememberSaveable { mutableStateOf("") }
  var passwordVisible by rememberSaveable { mutableStateOf(false) }
  val permissionsState = remember {
    mutableStateMapOf(
      "customers" to true,
      "riders" to true,
      "orders" to true,
      "deliveries" to true,
      "stock" to false,
      "payments" to false,
      "reports" to false,
      "complaints" to true,
      "notifications" to true,
    )
  }
  var err by rememberSaveable { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .widthIn(max = 480.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text(strings.adminCreateCta, fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = fullName,
          onValueChange = { fullName = it; err = null },
          label = { Text(strings.adminNameLabel) },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("create_admin_name_input"),
        )
        OutlinedTextField(
          value = email,
          onValueChange = { email = it; err = null },
          label = { Text(strings.adminEmailLabel) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("create_admin_email_input"),
        )
        OutlinedTextField(
          value = password,
          onValueChange = { password = it; err = null },
          label = { Text(strings.adminPasswordLabel) },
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
          modifier = Modifier
            .fillMaxWidth()
            .testTag("create_admin_password_input"),
        )

        Text(strings.adminPermissionsTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        val permOptions = listOf(
          "customers" to strings.adminPermCustomers,
          "riders" to strings.adminPermRiders,
          "orders" to strings.adminPermOrders,
          "deliveries" to strings.adminPermDeliveries,
          "stock" to strings.adminPermStock,
          "payments" to strings.adminPermPayments,
          "reports" to strings.adminPermReports,
          "complaints" to strings.adminPermComplaints,
          "notifications" to strings.adminPermNotifications,
        )
        permOptions.forEach { (key, label) ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .clickable { permissionsState[key] = !(permissionsState[key] == true) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Checkbox(
              checked = permissionsState[key] == true,
              onCheckedChange = { checked -> permissionsState[key] = checked },
            )
          }
        }

        if (err != null) {
          Text(err.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          if (fullName.isBlank() || email.isBlank() || password.length < 6) {
            err = strings.adminValidationError
          } else {
            onSubmit(email, password, fullName, permissionsState.toMap())
          }
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("create_admin_submit_button"),
      ) {
        Text(strings.adminCreateCta, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("create_admin_cancel_button"),
      ) {
        Text(strings.cancelCta)
      }
    },
  )
}

@Composable
fun EditAdminPermissionsDialog(
  admin: AdminProfileDoc,
  onDismiss: () -> Unit,
  onSave: (Map<String, Boolean>) -> Unit,
) {
  val strings = LocalAppStrings.current
  val permissionsState = remember {
    mutableStateMapOf<String, Boolean>().apply {
      putAll(admin.permissions)
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .widthIn(max = 480.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text(strings.adminEditPermissionsTitle, fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val permOptions = listOf(
          "customers" to strings.adminPermCustomers,
          "riders" to strings.adminPermRiders,
          "orders" to strings.adminPermOrders,
          "deliveries" to strings.adminPermDeliveries,
          "stock" to strings.adminPermStock,
          "payments" to strings.adminPermPayments,
          "reports" to strings.adminPermReports,
          "complaints" to strings.adminPermComplaints,
          "notifications" to strings.adminPermNotifications,
        )
        permOptions.forEach { (key, label) ->
          val isChecked = permissionsState[key] == true
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .clickable { permissionsState[key] = !isChecked },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Checkbox(
              checked = isChecked,
              onCheckedChange = { checked -> permissionsState[key] = checked },
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onSave(permissionsState.toMap()) },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("edit_admin_perms_save_button"),
      ) {
        Text(strings.adminSaveCta, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(strings.cancelCta)
      }
    },
  )
}

