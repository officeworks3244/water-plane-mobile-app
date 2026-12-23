package com.example.ui.screens.owner

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.example.models.AuthNoticeKind
import com.example.models.RiderLocationDoc
import com.example.models.RiderProfileDoc
import com.example.models.formatTimeMillis
import com.example.ui.theme.AquaFlowThemeTokens

/**
 * Displays ONLY real coordinates reported by Riders in Firestore `riderLocations/{riderId}`.
 * Never fabricates maps, simulated pins, or placeholder coordinates.
 * Provides an "Open in Maps" action using the device Maps app when real coordinates exist.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerLocationTabContent(
  riders: List<RiderProfileDoc>,
  locations: List<RiderLocationDoc>,
  horizontalPadding: Dp,
  isLoading: Boolean = false,
  errorMessage: String? = null,
  mapsConfigured: Boolean = false,
  onOpenExternalMap: ((lat: Double, lng: Double, label: String) -> Unit)? = null,
) {
  val extended = AquaFlowThemeTokens.extended
  val context = LocalContext.current
  val locationMap = remember(locations) { locations.associateBy { it.riderId } }
  val activeCount = remember(riders, locationMap) {
    riders.count { r ->
      val loc = locationMap[r.uid]
      r.dutyStatus.equals("on_duty", true) &&
        loc?.latitude != null && loc.longitude != null &&
        loc.locationStatus.equals("active", true)
    }
  }

  val openInMaps: (Double, Double, String) -> Unit = onOpenExternalMap ?: { lat, lng, label ->
    val encodedLabel = Uri.encode(label)
    val geoUri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($encodedLabel)")
    val intent = Intent(Intent.ACTION_VIEW, geoUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val opened = runCatching { context.startActivity(intent) }.isSuccess
    if (!opened) {
      val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lng")
      runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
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
        title = "Duty-Scoped Live Tracking ($activeCount live)",
        message = "Coordinates appear strictly from real rider device GPS while on duty. Last-known positions remain clearly labeled when a rider goes off duty or offline. No simulated pins are shown.",
        testTag = "owner_location_notice",
      )
    }

    if (!mapsConfigured) {
      item(key = "maps_setup_notice") {
        AquaNoticeBanner(
          kind = AuthNoticeKind.PENDING_INTEGRATION,
          title = "Embedded Google Map Not Configured",
          message = "Add Maps SDK for Android (play-services-maps / maps-compose) and configure MAPS_API_KEY in AI Studio Secrets to embed a live map here. You can still tap \"Open in Maps\" on any rider with real GPS coordinates.",
          testTag = "owner_maps_config_notice",
        )
      }
    }

    when {
      isLoading -> item(key = "loc_loading") {
        AquaLoadingView(message = "Loading rider locations...")
      }
      errorMessage != null -> item(key = "loc_error") {
        AquaErrorView(
          title = "Unable to Load Locations",
          subtitle = errorMessage,
        )
      }
      riders.isEmpty() -> item(key = "loc_empty") {
        AquaEmptyView(
          title = "No Riders Configured",
          subtitle = "Add riders in the Riders tab to view live duty location updates.",
        )
      }
      else -> {
        items(riders, key = { "loc_${it.uid}" }) { rider ->
          val loc = locationMap[rider.uid]
          val riderName = rider.fullName.ifBlank { rider.email.ifBlank { "Delivery Rider" } }
          val isOnDuty = rider.dutyStatus.equals("on_duty", true)
          val hasCoords = loc?.latitude != null && loc.longitude != null
          val isLive = isOnDuty && hasCoords && loc?.locationStatus.equals("active", true)
          val isStaleLastKnown = !isLive && hasCoords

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
                  val areaText = rider.assignedArea.ifBlank { loc?.assignedArea.orEmpty() }
                  if (areaText.isNotBlank()) {
                    Text(
                      text = "Area: $areaText",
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
                  label = if (isOnDuty) "On Duty" else "Off Duty",
                  isPositive = isOnDuty,
                  isError = false,
                )
                when {
                  isLive -> StatusPill(label = "Live GPS", isPositive = true, isError = false)
                  isStaleLastKnown -> StatusPill(
                    label = if (isOnDuty) "Last Known (Offline/Pending)" else "Last Known (Off Duty)",
                    isPositive = false,
                    isError = false,
                  )
                  loc?.locationStatus == "permission_denied" -> StatusPill(
                    label = "Permission Denied",
                    isPositive = false,
                    isError = true,
                  )
                  loc?.locationStatus == "gps_disabled" -> StatusPill(
                    label = "GPS Disabled",
                    isPositive = false,
                    isError = true,
                  )
                  else -> StatusPill(
                    label = if (isOnDuty) "Waiting for GPS" else "Tracking Stopped",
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
                    text = "Lat: ${"%.5f".format(lat)}  •  Lng: ${"%.5f".format(lng)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isLive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                      Icon(Icons.Outlined.Schedule, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                      Text(
                        text = if (loc.lastUpdatedMillis > 0L) formatTimeMillis(loc.lastUpdatedMillis) else "Pending",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    loc.accuracyMeters?.let { acc ->
                      Text(
                        text = "Accuracy: ±${"%.0f".format(acc)} m",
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
                  if (isStaleLastKnown) {
                    Text(
                      text = if (isOnDuty) {
                        "Showing last known position while waiting for a fresh GPS update."
                      } else {
                        "Rider is off duty. Tracking is stopped; showing last recorded shift position."
                      },
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  OutlinedButton(
                    onClick = { openInMaps(lat, lng, riderName) },
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("owner_open_map_${rider.uid}"),
                  ) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isLive) "Open Live Pin in Maps" else "View Last Known in Maps")
                  }
                }
                loc?.locationStatus == "permission_denied" -> Text(
                  text = "Location permission was denied on the rider's device. Ask the rider to grant permission to share GPS during duty.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
                loc?.locationStatus == "gps_disabled" -> Text(
                  text = "Device Location / GPS is turned off on the rider's phone.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.error,
                )
                isOnDuty -> Text(
                  text = "Rider is on duty, waiting for a real GPS fix from the device.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> Text(
                  text = "Tracking stopped — rider is off duty and no previous GPS position is recorded.",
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
