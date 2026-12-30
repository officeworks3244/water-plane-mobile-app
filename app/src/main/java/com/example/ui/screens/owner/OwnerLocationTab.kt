package com.example.ui.screens.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.GpsOff
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.components.AquaEmptyView
import com.example.components.AquaErrorView
import com.example.components.AquaLoadingView
import com.example.components.AquaNoticeBanner
import com.example.components.InAppMapDialog
import com.example.components.MapPinMarker
import com.example.firebase.CustomerLocationHelper
import com.example.localization.LocalAppStrings
import com.example.models.AuthNoticeKind
import com.example.models.DeliveryCoordinates
import com.example.models.RiderLocationDoc
import com.example.models.RiderProfileDoc
import com.example.models.formatTimeMillis
import com.example.ui.theme.AquaFlowThemeTokens

/**
 * Displays real rider GPS locations resolved to readable addresses inside the AquaFlow app.
 * Opens an interactive in-app OpenStreetMap/Leaflet map — never external Google Maps and never raw lat/lng.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerLocationTabContent(
  riders: List<RiderProfileDoc>,
  locations: List<RiderLocationDoc>,
  horizontalPadding: Dp,
  isLoading: Boolean = false,
  errorMessage: String? = null,
  mapsConfigured: Boolean = true,
  onOpenExternalMap: ((lat: Double, lng: Double, label: String) -> Unit)? = null,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val context = LocalContext.current
  val locationMap = remember(locations) { locations.associateBy { it.riderId } }
  val resolvedAddresses = remember { mutableStateMapOf<String, String>() }

  var mapDialogTitle by remember { mutableStateOf<String?>(null) }
  var mapDialogMarkers by remember { mutableStateOf<List<MapPinMarker>>(emptyList()) }

  val activeCount = remember(riders, locationMap) {
    riders.count { r ->
      val loc = locationMap[r.uid]
      r.dutyStatus.equals("on_duty", true) &&
        DeliveryCoordinates.isValid(loc?.latitude, loc?.longitude) &&
        loc?.locationStatus.equals("active", true)
    }
  }

  val allValidMarkers = remember(riders, locationMap, resolvedAddresses.toMap()) {
    riders.mapNotNull { rider ->
      val loc = locationMap[rider.uid] ?: return@mapNotNull null
      val lat = loc.latitude ?: return@mapNotNull null
      val lng = loc.longitude ?: return@mapNotNull null
      if (!DeliveryCoordinates.isValid(lat, lng)) return@mapNotNull null
      val riderName = rider.fullName.ifBlank { rider.email.ifBlank { strings.roleRiderShort } }
      val areaText = resolvedAddresses[rider.uid]
        ?: rider.assignedArea.ifBlank { loc.assignedArea.orEmpty() }
          .ifBlank { strings.locationPinSavedLabel }
      MapPinMarker(
        id = rider.uid,
        latitude = lat,
        longitude = lng,
        title = riderName,
        subtitle = areaText,
        isLiveRider = rider.dutyStatus.equals("on_duty", true) && loc.locationStatus.equals("active", true),
      )
    }
  }

  LaunchedEffect(locations) {
    locations.forEach { loc ->
      val lat = loc.latitude
      val lng = loc.longitude
      if (DeliveryCoordinates.isValid(lat, lng)) {
        val text = CustomerLocationHelper.resolveReadableAddress(
          context = context,
          latitude = lat!!,
          longitude = lng!!,
          preferredAddress = "",
        )
        if (text.isNotBlank()) {
          resolvedAddresses[loc.riderId] = text
        }
      }
    }
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("owner_location_list"),
    contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item(key = "loc_notice") {
      AquaNoticeBanner(
        kind = AuthNoticeKind.INFO,
        title = strings.ownerLiveTrackingTitle(activeCount),
        message = strings.ownerLiveTrackingSubtitle,
        testTag = "owner_location_notice",
      )
    }

    if (allValidMarkers.isNotEmpty()) {
      item(key = "view_all_map_btn") {
        Button(
          onClick = {
            mapDialogTitle = strings.ownerViewAllRidersMap
            mapDialogMarkers = allValidMarkers
          },
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("owner_view_all_riders_map_button"),
        ) {
          Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "${strings.ownerViewAllRidersMap} (${allValidMarkers.size})",
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }

    when {
      isLoading -> item(key = "loc_loading") {
        AquaLoadingView(message = strings.ownerLoadingLocations)
      }
      errorMessage != null -> item(key = "loc_error") {
        AquaErrorView(
          title = strings.ownerLocationErrorTitle,
          subtitle = errorMessage,
        )
      }
      riders.isEmpty() -> item(key = "loc_empty") {
        AquaEmptyView(
          title = strings.ownerNoRidersTitle,
          subtitle = strings.ownerNoRidersLocationSub,
        )
      }
      else -> {
        items(riders, key = { "loc_${it.uid}" }) { rider ->
          val loc = locationMap[rider.uid]
          val riderName = rider.fullName.ifBlank { rider.email.ifBlank { strings.roleRiderShort } }
          val isOnDuty = rider.dutyStatus.equals("on_duty", true)
          val hasCoords = DeliveryCoordinates.isValid(loc?.latitude, loc?.longitude)
          val isLive = isOnDuty && hasCoords && loc?.locationStatus.equals("active", true)
          val isStaleLastKnown = !isLive && hasCoords
          val areaText = rider.assignedArea.ifBlank { loc?.assignedArea.orEmpty() }
          val readableAddress = resolvedAddresses[rider.uid].orEmpty().ifBlank { areaText }

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
              width = 1.dp,
              color = if (isLive) extended.success else extended.subtleBorder,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("owner_location_card_${rider.uid}"),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
              ) {
                Icon(
                  imageVector = when {
                    isLive -> Icons.Outlined.GpsFixed
                    isStaleLastKnown -> Icons.Outlined.Map
                    else -> Icons.Outlined.GpsOff
                  },
                  contentDescription = null,
                  tint = when {
                    isLive -> extended.success
                    loc?.locationStatus == "permission_denied" -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                  },
                  modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = riderName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (areaText.isNotBlank()) {
                    Text(
                      text = "${strings.riderAreaLabel}: $areaText",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }

              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                StatusPill(
                  label = if (isOnDuty) strings.riderOnDutyBadge else strings.riderOffDutyBadge,
                  isPositive = isOnDuty,
                  isError = false,
                )
                when {
                  isLive -> StatusPill(label = strings.ownerLiveGpsBadge, isPositive = true, isError = false)
                  isStaleLastKnown -> StatusPill(
                    label = if (isOnDuty) strings.ownerLastKnownPending else strings.ownerLastKnownOffDuty,
                    isPositive = false,
                    isError = false,
                  )
                  loc?.locationStatus == "permission_denied" -> StatusPill(
                    label = strings.locationPermissionDeniedShort,
                    isPositive = false,
                    isError = true,
                  )
                  loc?.locationStatus == "gps_disabled" -> StatusPill(
                    label = strings.locationGpsDisabledShort,
                    isPositive = false,
                    isError = true,
                  )
                  else -> StatusPill(
                    label = if (isOnDuty) strings.ownerWaitingGps else strings.ownerTrackingStopped,
                    isPositive = false,
                    isError = false,
                  )
                }
              }

              when {
                hasCoords -> {
                  val lat = loc!!.latitude!!
                  val lng = loc.longitude!!
                  Text(
                    text = readableAddress.ifBlank { strings.locationPinSavedLabel },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                  )
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                      Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                      Text(
                        text = if (loc.lastUpdatedMillis > 0L) formatTimeMillis(loc.lastUpdatedMillis) else strings.orderFilterPending,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    loc.accuracyMeters?.let { acc ->
                      Text(
                        text = strings.locationAccuracyLabel(acc.toInt()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    loc.speedMps?.takeIf { it > 0.2f }?.let { spd ->
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Outlined.Speed, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                          text = "${"%.1f".format(spd * 3.6f)} km/h",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                  OutlinedButton(
                    onClick = {
                      mapDialogTitle = riderName
                      mapDialogMarkers = listOf(
                        MapPinMarker(
                          id = rider.uid,
                          latitude = lat,
                          longitude = lng,
                          title = riderName,
                          subtitle = readableAddress.ifBlank { strings.locationPinSavedLabel },
                          isLiveRider = isLive,
                        ),
                      )
                    },
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("owner_open_map_${rider.uid}"),
                  ) {
                    Icon(Icons.Outlined.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.locationViewOnInAppMap)
                  }
                }
                loc?.locationStatus == "permission_denied" -> Text(
                  text = strings.ownerRiderPermissionDeniedHint,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
                loc?.locationStatus == "gps_disabled" -> Text(
                  text = strings.ownerRiderGpsOffHint,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
                isOnDuty -> Text(
                  text = strings.ownerWaitingGpsHint,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> Text(
                  text = strings.ownerTrackingStoppedHint,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }

  if (mapDialogTitle != null && mapDialogMarkers.isNotEmpty()) {
    InAppMapDialog(
      title = mapDialogTitle.orEmpty(),
      markers = mapDialogMarkers,
      onDismiss = {
        mapDialogTitle = null
        mapDialogMarkers = emptyList()
      },
    )
  }
}

@Composable
private fun StatusPill(
  label: String,
  isPositive: Boolean,
  isError: Boolean,
) {
  val extended = AquaFlowThemeTokens.extended
  val bgColor = when {
    isError -> MaterialTheme.colorScheme.errorContainer
    isPositive -> extended.successContainer
    else -> MaterialTheme.colorScheme.surfaceVariant
  }
  val textColor = when {
    isError -> MaterialTheme.colorScheme.onErrorContainer
    isPositive -> extended.onSuccessContainer
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = bgColor,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = textColor,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}
