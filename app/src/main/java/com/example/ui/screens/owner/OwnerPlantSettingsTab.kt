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
) {
  val extended = AquaFlowThemeTokens.extended
  var isEnabled by rememberSaveable { mutableStateOf(plantSettings?.isEnabled ?: true) }
  var openTime by rememberSaveable { mutableStateOf(plantSettings?.openTime.orEmpty()) }
  var closeTime by rememberSaveable { mutableStateOf(plantSettings?.closeTime.orEmpty()) }
  var validationError by rememberSaveable { mutableStateOf<String?>(null) }

  LaunchedEffect(plantSettings?.openTime, plantSettings?.closeTime, plantSettings?.isEnabled) {
    if (plantSettings != null) {
      isEnabled = plantSettings.isEnabled
      if (plantSettings.openTime.isNotBlank()) openTime = plantSettings.openTime
      if (plantSettings.closeTime.isNotBlank()) closeTime = plantSettings.closeTime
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

    // Operating hours editor card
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
          text = "Plant Timings / Settings",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "Customer orders automatically check these hours in Asia/Karachi (PKT). Supports overnight schedules (for example 20:00 to 06:00).",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        if (!validationError.isNullOrBlank()) {
          AquaNoticeBanner(
            kind = AuthNoticeKind.ERROR,
            title = "Invalid Time Format",
            message = validationError.orEmpty(),
            onDismiss = { validationError = null },
          )
        }

        AquaNoticeBanner(
          kind = AuthNoticeKind.INFO,
          title = "Preview With These Settings",
          message = previewStatus.reason,
        )

        AquaPrimaryButton(
          text = "Save Plant Timings",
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
                onSaveSettings(isEnabled, cleanOpen, cleanClose)
              }
            }
          },
          isLoading = isProcessing,
          leadingIcon = Icons.Outlined.Schedule,
          testTag = "plant_settings_save_button",
        )
      }
    }

    Spacer(modifier = Modifier.height(20.dp))
  }
}
