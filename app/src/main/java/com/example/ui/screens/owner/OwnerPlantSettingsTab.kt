package com.example.ui.screens.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.components.AquaNoticeBanner
import com.example.components.AquaPrimaryButton
import com.example.models.AuthNoticeKind
import com.example.models.PlantSettingsDoc
import com.example.models.PlantTimingPolicy
import com.example.ui.theme.AquaFlowThemeTokens

/**
 * Admin Plant Operating Hours & Operations Toggle tab.
 * Saves strictly to Firestore `plantSettings/default` in Asia/Karachi timezone (no hardcoded hours).
 */
@Composable
fun OwnerPlantSettingsTabContent(
  plantSettings: PlantSettingsDoc?,
  isProcessing: Boolean,
  horizontalPadding: Dp,
  onSaveSettings: (isEnabled: Boolean, openTime: String, closeTime: String) -> Unit,
  modifier: Modifier = Modifier,
  onSaveFullSettings: ((PlantSettingsDoc) -> Unit)? = null,
) {
  val extended = AquaFlowThemeTokens.extended
  var isEnabled by rememberSaveable { mutableStateOf(plantSettings?.isEnabled ?: true) }
  var openTime by rememberSaveable { mutableStateOf(plantSettings?.openTime.orEmpty()) }
  var closeTime by rememberSaveable { mutableStateOf(plantSettings?.closeTime.orEmpty()) }
  var plantName by rememberSaveable { mutableStateOf(plantSettings?.plantName ?: "The Mineral Water Shop") }
  var defaultBottleRate by rememberSaveable {
    mutableStateOf(plantSettings?.defaultBottleRate?.takeIf { it > 0.0 }?.toString().orEmpty())
  }
  var lowStockThreshold by rememberSaveable { mutableStateOf((plantSettings?.lowStockThreshold ?: 20L).toString()) }
  var deliveryWindowMinutes by rememberSaveable { mutableStateOf((plantSettings?.deliveryWindowMinutes ?: 60L).toString()) }
  var easypaisaNumber by rememberSaveable { mutableStateOf(plantSettings?.easypaisaNumber.orEmpty()) }
  var easypaisaTitle by rememberSaveable { mutableStateOf(plantSettings?.easypaisaTitle.orEmpty()) }
  var jazzcashNumber by rememberSaveable { mutableStateOf(plantSettings?.jazzcashNumber.orEmpty()) }
  var jazzcashTitle by rememberSaveable { mutableStateOf(plantSettings?.jazzcashTitle.orEmpty()) }
  var serviceAreasText by rememberSaveable { mutableStateOf(plantSettings?.serviceAreas?.joinToString(", ").orEmpty()) }
  var notificationsEnabled by rememberSaveable { mutableStateOf(plantSettings?.notificationsEnabled ?: true) }
  var validationError by rememberSaveable { mutableStateOf<String?>(null) }

  LaunchedEffect(plantSettings) {
    if (plantSettings != null) {
      isEnabled = plantSettings.isEnabled
      if (plantSettings.openTime.isNotBlank()) openTime = plantSettings.openTime
      if (plantSettings.closeTime.isNotBlank()) closeTime = plantSettings.closeTime
      if (plantSettings.plantName.isNotBlank()) plantName = plantSettings.plantName
      if (plantSettings.defaultBottleRate > 0.0) defaultBottleRate = plantSettings.defaultBottleRate.toString()
      lowStockThreshold = plantSettings.lowStockThreshold.coerceAtLeast(1L).toString()
      deliveryWindowMinutes = plantSettings.deliveryWindowMinutes.coerceIn(15L, 240L).toString()
      easypaisaNumber = plantSettings.easypaisaNumber
      easypaisaTitle = plantSettings.easypaisaTitle
      jazzcashNumber = plantSettings.jazzcashNumber
      jazzcashTitle = plantSettings.jazzcashTitle
      serviceAreasText = plantSettings.serviceAreas.joinToString(", ")
      notificationsEnabled = plantSettings.notificationsEnabled
    }
  }

  val previewDoc = remember(isEnabled, openTime, closeTime) {
    if (PlantTimingPolicy.isValidTimeString(openTime) && PlantTimingPolicy.isValidTimeString(closeTime)) {
      PlantSettingsDoc(
        isEnabled = isEnabled,
        openTime = openTime.trim(),
        closeTime = closeTime.trim(),
        timezone = PlantTimingPolicy.PLANT_TIMEZONE_ID,
      )
    } else {
      plantSettings
    }
  }
  val liveStatus = remember(plantSettings) { PlantTimingPolicy.evaluate(plantSettings) }
  val previewStatus = remember(previewDoc) { PlantTimingPolicy.evaluate(previewDoc) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = horizontalPadding, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Live saved status card
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = if (liveStatus.isOpen) extended.riderContainer else extended.warningContainer,
      border = BorderStroke(
        1.dp,
        (if (liveStatus.isOpen) extended.riderAccent else extended.warning).copy(alpha = 0.45f),
      ),
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 680.dp)
        .testTag("owner_plant_live_status_card"),
    ) {
      Row(
        modifier = Modifier.padding(16.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          imageVector = if (liveStatus.isOpen) Icons.Outlined.Storefront else Icons.Outlined.Schedule,
          contentDescription = null,
          tint = if (liveStatus.isOpen) extended.riderAccent else extended.warning,
          modifier = Modifier.size(26.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = when {
              !liveStatus.isConfigured && liveStatus.isEnabled -> "Plant Timings Not Set Yet"
              liveStatus.isOpen -> "Plant Status: OPEN (Asia/Karachi)"
              else -> "Plant Status: CLOSED (Asia/Karachi)"
            },
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = liveStatus.reason,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (liveStatus.isConfigured && plantSettings != null) {
            Text(
              text = "Saved hours: ${PlantTimingPolicy.formatTime12Hour(plantSettings.openTime)} – ${PlantTimingPolicy.formatTime12Hour(plantSettings.closeTime)} (PKT)",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }

    // Operating hours & plant identity card
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, extended.subtleBorder),
      shadowElevation = 1.dp,
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 680.dp),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = "Plant Information & Hours",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )

        OutlinedTextField(
          value = plantName,
          onValueChange = { plantName = it.take(80) },
          label = { Text("Plant Name") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("plant_name_input"),
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Plant Operations Enabled",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = if (isEnabled) "Accepting normal 1-hour deliveries during open hours"
              else "Temporarily paused — new orders queue for next opening",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = isEnabled,
            onCheckedChange = {
              isEnabled = it
              validationError = null
            },
            modifier = Modifier.testTag("plant_enabled_switch"),
          )
        }

        OutlinedTextField(
          value = openTime,
          onValueChange = {
            openTime = it
            validationError = null
          },
          label = { Text("Opening Time (24h HH:mm)") },
          placeholder = { Text("09:00") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
          supportingText = {
            if (PlantTimingPolicy.isValidTimeString(openTime)) {
              Text("PKT: ${PlantTimingPolicy.formatTime12Hour(openTime)}")
            } else {
              Text("Use 24-hour format like 08:30 or 09:00")
            }
          },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("plant_open_time_input"),
        )

        OutlinedTextField(
          value = closeTime,
          onValueChange = {
            closeTime = it
            validationError = null
          },
          label = { Text("Closing Time (24h HH:mm)") },
          placeholder = { Text("21:00") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
          supportingText = {
            if (PlantTimingPolicy.isValidTimeString(closeTime)) {
              Text("PKT: ${PlantTimingPolicy.formatTime12Hour(closeTime)}")
            } else {
              Text("Use 24-hour format like 21:00 or 23:30")
            }
          },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("plant_close_time_input"),
        )

        AquaNoticeBanner(
          kind = AuthNoticeKind.INFO,
          title = "Preview With These Settings",
          message = previewStatus.reason,
        )
      }
    }

    // Delivery, Bottle Rates, Stock Alerts & Areas Card
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, extended.subtleBorder),
      shadowElevation = 1.dp,
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 680.dp),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Delivery, Rates & Stock Alerts",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        OutlinedTextField(
          value = defaultBottleRate,
          onValueChange = { defaultBottleRate = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
          label = { Text("Default 19L Bottle Rate (PKR)") },
          placeholder = { Text("e.g. 120") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.fillMaxWidth().testTag("plant_default_rate_input"),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = lowStockThreshold,
            onValueChange = { lowStockThreshold = it.filter(Char::isDigit).take(4) },
            label = { Text("Low Stock Alert") },
            placeholder = { Text("20") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f).testTag("plant_low_stock_input"),
          )
          OutlinedTextField(
            value = deliveryWindowMinutes,
            onValueChange = { deliveryWindowMinutes = it.filter(Char::isDigit).take(3) },
            label = { Text("Window (min)") },
            placeholder = { Text("60") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f).testTag("plant_window_minutes_input"),
          )
        }
        OutlinedTextField(
          value = serviceAreasText,
          onValueChange = { serviceAreasText = it.take(400) },
          label = { Text("Service Areas (comma-separated)") },
          placeholder = { Text("Model Town, Gulberg, DHA Phase 5") },
          minLines = 2,
          maxLines = 3,
          modifier = Modifier.fillMaxWidth().testTag("plant_service_areas_input"),
        )
      }
    }

    // Manual Payment Accounts & Notifications Card
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, extended.subtleBorder),
      shadowElevation = 1.dp,
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 680.dp),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "Manual Payment Accounts",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "Displayed to customers for manual Easypaisa and JazzCash transfers (no payment gateway).",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = easypaisaTitle,
            onValueChange = { easypaisaTitle = it.take(60) },
            label = { Text("Easypaisa Title") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = easypaisaNumber,
            onValueChange = { easypaisaNumber = it.filter { ch -> ch.isDigit() || ch == '+' || ch == '-' }.take(20) },
            label = { Text("Easypaisa No.") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.weight(1f),
          )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = jazzcashTitle,
            onValueChange = { jazzcashTitle = it.take(60) },
            label = { Text("JazzCash Title") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = jazzcashNumber,
            onValueChange = { jazzcashNumber = it.filter { ch -> ch.isDigit() || ch == '+' || ch == '-' }.take(20) },
            label = { Text("JazzCash No.") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.weight(1f),
          )
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Push Notifications Enabled",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Send live alerts for orders, deliveries, complaints, and bills.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = notificationsEnabled,
            onCheckedChange = { notificationsEnabled = it },
            modifier = Modifier.testTag("plant_notifications_switch"),
          )
        }
      }
    }

    if (!validationError.isNullOrBlank()) {
      AquaNoticeBanner(
        kind = AuthNoticeKind.ERROR,
        title = "Invalid Time Format",
        message = validationError.orEmpty(),
        onDismiss = { validationError = null },
      )
    }

    AquaPrimaryButton(
      text = "Save Plant Settings",
      onClick = {
        val cleanOpen = openTime.trim()
        val cleanClose = closeTime.trim()
        when {
          !PlantTimingPolicy.isValidTimeString(cleanOpen) ->
            validationError = "Please enter opening time in HH:mm format (for example 09:00)."
          !PlantTimingPolicy.isValidTimeString(cleanClose) ->
            validationError = "Please enter closing time in HH:mm format (for example 21:00)."
          else -> {
            validationError = null
            if (onSaveFullSettings != null) {
              val areas = serviceAreasText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
              onSaveFullSettings(
                PlantSettingsDoc(
                  isEnabled = isEnabled,
                  openTime = cleanOpen,
                  closeTime = cleanClose,
                  timezone = PlantTimingPolicy.PLANT_TIMEZONE_ID,
                  plantName = plantName.trim().ifBlank { "The Mineral Water Shop" },
                  defaultBottleRate = defaultBottleRate.toDoubleOrNull()?.coerceIn(0.0, 10000.0) ?: 0.0,
                  lowStockThreshold = lowStockThreshold.toLongOrNull()?.coerceIn(1L, 1000L) ?: 20L,
                  deliveryWindowMinutes = deliveryWindowMinutes.toLongOrNull()?.coerceIn(15L, 240L) ?: 60L,
                  easypaisaNumber = easypaisaNumber.trim(),
                  easypaisaTitle = easypaisaTitle.trim(),
                  jazzcashNumber = jazzcashNumber.trim(),
                  jazzcashTitle = jazzcashTitle.trim(),
                  serviceAreas = areas,
                  notificationsEnabled = notificationsEnabled,
                ),
              )
            } else {
              onSaveSettings(isEnabled, cleanOpen, cleanClose)
            }
          }
        }
      },
      isLoading = isProcessing,
      leadingIcon = Icons.Outlined.Schedule,
      testTag = "plant_settings_save_button",
      modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
    )

    Spacer(modifier = Modifier.height(20.dp))
  }
}
