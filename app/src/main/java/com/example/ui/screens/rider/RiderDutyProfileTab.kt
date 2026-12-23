package com.example.ui.screens.rider

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.components.AquaNoticeBanner
import com.example.components.AquaPrimaryButton
import com.example.components.AquaSecondaryButton
import com.example.components.RiderDutyBadge
import com.example.components.StartDutyDialog
import com.example.components.adaptiveHorizontalPadding
import com.example.firebase.RiderLocationState
import com.example.models.AuthNoticeKind
import com.example.models.RiderDutyStatus
import com.example.models.RiderProfileDoc
import com.example.models.UiState
import com.example.models.UserDocument
import com.example.models.formatTimeMillis
import com.example.ui.theme.AquaFlowThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RiderDutyProfileTab(
  userDoc: UserDocument,
  riderProfileState: UiState<RiderProfileDoc>,
  locationState: RiderLocationState,
  isUpdatingDuty: Boolean,
  dutyStartTimeMillis: Long?,
  dutyEndTimeMillis: Long?,
  bannerMessage: String?,
  isBannerError: Boolean,
  onDismissBanner: () -> Unit,
  onStartDuty: (Long?) -> Unit,
  onEndDuty: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
  sessionLoadedBottles: Long = 0L,
  onRetryLocationPermission: () -> Unit = {},
  onOpenLocationSettings: () -> Unit = {},
  onOpenAppSettings: () -> Unit = {},
) {
  val extended = AquaFlowThemeTokens.extended
  val riderProfile = (riderProfileState as? UiState.Success)?.data
  val dutyStatus = RiderDutyStatus.fromWire(riderProfile?.dutyStatus)
  val isOnDuty = dutyStatus == RiderDutyStatus.ON_DUTY
  val displayName = riderProfile?.fullName?.takeIf { it.isNotBlank() } ?: userDoc.fullName.ifBlank { "Delivery Rider" }
  val area = riderProfile?.assignedArea?.takeIf { it.isNotBlank() } ?: "Not assigned"
  val effectiveDutyStart = riderProfile?.dutyStartTime?.toDate()?.time ?: dutyStartTimeMillis
  val effectiveDutyEnd = riderProfile?.dutyEndTime?.toDate()?.time ?: dutyEndTimeMillis
  val effectiveLoadedBottles = maxOf(riderProfile?.loadedFullBottles ?: 0L, sessionLoadedBottles)
  var showStartDutyDialog by rememberSaveable { mutableStateOf(false) }

  BoxWithConstraints(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    val isCompactScreen = maxWidth < 340.dp
    val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 12.dp, standard = 16.dp, expanded = 24.dp)
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 640.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = horizontalPadding, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = "Duty & Profile",
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
      )

      if (bannerMessage != null) {
        AquaNoticeBanner(
          kind = if (isBannerError) AuthNoticeKind.WARNING else AuthNoticeKind.INFO,
          title = if (isBannerError) "Action Notice" else "Updated",
          message = bannerMessage,
          onDismiss = onDismissBanner,
        )
      }

      // Rider Identity Card
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        shadowElevation = 1.dp,
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Box(
                modifier = Modifier
                  .size(46.dp)
                  .clip(CircleShape)
                  .background(extended.riderContainer),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Badge,
                  contentDescription = null,
                  tint = extended.riderAccent,
                  modifier = Modifier.size(24.dp),
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(
                  text = displayName,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = userDoc.email,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            RiderDutyBadge(status = dutyStatus)
          }

          HorizontalDivider(color = extended.subtleBorder)
          ProfileRow("Assigned Area", area)
          ProfileRow("Role", "Delivery Rider (verified)")
          ProfileRow("Account Status", userDoc.accountStatus.replaceFirstChar { it.uppercase() })
          ProfileRow("Duty Start Time", formatTimeMillis(effectiveDutyStart))
          ProfileRow("Duty End Time", formatTimeMillis(effectiveDutyEnd))
          ProfileRow(
            "Loaded Full Bottles",
            if (effectiveLoadedBottles > 0L) "$effectiveLoadedBottles × 19L" else "Not entered yet",
          )
        }
      }

      // Duty Management Controls
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        shadowElevation = 1.dp,
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "Shift Control",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Duty status, shift timestamps, and loaded bottle count update your rider profile.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (isCompactScreen) {
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              AquaPrimaryButton(
                text = "Start Duty",
                onClick = { showStartDutyDialog = true },
                enabled = riderProfile != null && !isOnDuty,
                isLoading = isUpdatingDuty && !isOnDuty,
                leadingIcon = Icons.Outlined.PlayArrow,
                testTag = "rider_profile_start_duty_button",
              )
              AquaSecondaryButton(
                text = "End Duty",
                onClick = onEndDuty,
                enabled = riderProfile != null && isOnDuty && !isUpdatingDuty,
                leadingIcon = Icons.Outlined.Stop,
                testTag = "rider_profile_end_duty_button",
              )
            }
          } else {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              AquaPrimaryButton(
                text = "Start Duty",
                onClick = { showStartDutyDialog = true },
                enabled = riderProfile != null && !isOnDuty,
                isLoading = isUpdatingDuty && !isOnDuty,
                leadingIcon = Icons.Outlined.PlayArrow,
                modifier = Modifier.weight(1f),
                testTag = "rider_profile_start_duty_button",
              )
              AquaSecondaryButton(
                text = "End Duty",
                onClick = onEndDuty,
                enabled = riderProfile != null && isOnDuty && !isUpdatingDuty,
                leadingIcon = Icons.Outlined.Stop,
                modifier = Modifier.weight(1f),
                testTag = "rider_profile_end_duty_button",
              )
            }
          }
        }
      }

      // Foreground-only Location Tracking Card (real GPS state, no fake coordinates)
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("rider_location_status_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Outlined.LocationOn,
              contentDescription = null,
              tint = when (locationState) {
                is RiderLocationState.Active -> extended.success
                is RiderLocationState.PermissionDenied, is RiderLocationState.Error -> MaterialTheme.colorScheme.error
                is RiderLocationState.GpsDisabled -> extended.warning
                else -> MaterialTheme.colorScheme.primary
              },
              modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
              Text(
                text = "Duty GPS Location",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              val description = when (locationState) {
                is RiderLocationState.Stopped ->
                  "Location updates are only active while you are on duty."
                is RiderLocationState.AwaitingPermissionOrSetup ->
                  locationState.reason
                is RiderLocationState.PermissionDenied ->
                  locationState.reason
                is RiderLocationState.GpsDisabled ->
                  locationState.reason
                is RiderLocationState.Error ->
                  locationState.reason
                is RiderLocationState.Active -> buildString {
                  append("Active: ${"%.5f".format(locationState.latitude)}, ${"%.5f".format(locationState.longitude)}")
                  locationState.accuracyMeters?.let { append(" • Accuracy ±${"%.0f".format(it)} m") }
                  locationState.speedMps?.takeIf { it > 0.2f }?.let {
                    val kmh = it * 3.6f
                    append(" • Speed ${"%.1f".format(kmh)} km/h")
                  }
                  append("\nUpdated: ${formatTimeMillis(locationState.updatedAtMillis)}")
                  if (locationState.syncPending) {
                    append("\nOffline: waiting to sync with server")
                  }
                }
              }
              Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = when (locationState) {
                  is RiderLocationState.PermissionDenied, is RiderLocationState.Error -> MaterialTheme.colorScheme.error
                  else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
              )
            }
          }

          if (isOnDuty && (locationState is RiderLocationState.PermissionDenied || locationState is RiderLocationState.GpsDisabled || locationState is RiderLocationState.Error)) {
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              when (locationState) {
                is RiderLocationState.PermissionDenied -> {
                  AquaSecondaryButton(
                    text = "Grant Permission",
                    onClick = onRetryLocationPermission,
                    testTag = "rider_grant_location_button",
                  )
                  AquaSecondaryButton(
                    text = "App Settings",
                    onClick = onOpenAppSettings,
                    testTag = "rider_open_app_settings_button",
                  )
                }
                is RiderLocationState.GpsDisabled -> {
                  AquaSecondaryButton(
                    text = "Turn On GPS",
                    onClick = onOpenLocationSettings,
                    testTag = "rider_open_gps_settings_button",
                  )
                  AquaSecondaryButton(
                    text = "Retry GPS",
                    onClick = onRetryLocationPermission,
                    testTag = "rider_retry_gps_button",
                  )
                }
                is RiderLocationState.Error -> {
                  AquaSecondaryButton(
                    text = "Retry GPS",
                    onClick = onRetryLocationPermission,
                    testTag = "rider_retry_gps_button",
                  )
                }
                else -> Unit
              }
            }
          }
        }
      }

      AquaSecondaryButton(
        text = "Sign Out",
        onClick = onSignOut,
        leadingIcon = Icons.AutoMirrored.Outlined.Logout,
        testTag = "rider_sign_out_button",
      )

      Spacer(modifier = Modifier.height(8.dp))
    }
  }

  if (showStartDutyDialog) {
    StartDutyDialog(
      onConfirm = { loadedBottles ->
        showStartDutyDialog = false
        onStartDuty(loadedBottles)
      },
      onDismiss = { showStartDutyDialog = false },
    )
  }
}

@Composable
private fun ProfileRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.45f),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.End,
      modifier = Modifier.weight(0.55f),
    )
  }
}
