package com.example.ui.screens.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.components.AquaEmptyView
import com.example.components.AquaNoticeBanner
import com.example.models.AuthNoticeKind
import com.example.models.RiderLocationDoc
import com.example.models.RiderProfileDoc
import com.example.models.formatTimeMillis
import com.example.ui.theme.AquaFlowThemeTokens

/**
 * Displays ONLY real coordinates reported by Riders while actively on duty in Firestore `riderLocations`.
 * Never fabricates or mocks GPS pins.
 */
@Composable
fun OwnerLocationTabContent(
  riders: List<RiderProfileDoc>,
  locations: List<RiderLocationDoc>,
  horizontalPadding: Dp,
) {
  val extended = AquaFlowThemeTokens.extended
  val locationMap = remember(locations) { locations.associateBy { it.riderId } }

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
        title = "Duty-Scoped Live Tracking",
        message = "Coordinates appear strictly when a rider is actively on duty with GPS permission granted. No simulated positions are displayed.",
      )
    }

    if (riders.isEmpty()) {
      item(key = "loc_empty") {
        AquaEmptyView(
          title = "No Riders Configured",
          subtitle = "Add riders in the Riders tab to view live duty location updates.",
        )
      }
    } else {
      items(riders, key = { "loc_${it.uid}" }) { rider ->
        val loc = locationMap[rider.uid]
        val isOnDuty = rider.dutyStatus.equals("on_duty", true)
        val hasRealCoords = isOnDuty && loc?.latitude != null && loc.longitude != null &&
          loc.locationStatus.equals("active", true)

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
          border = BorderStroke(1.dp, extended.subtleBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text(rider.fullName.ifBlank { rider.email }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
              Text(
                text = if (isOnDuty) "On Duty" else "Off Duty",
                style = MaterialTheme.typography.labelSmall,
                color = if (isOnDuty) extended.success else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
              )
            }
            when {
              !isOnDuty -> Text("Tracking stopped — rider is off duty.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              hasRealCoords -> {
                Text("Lat: ${"%.5f".format(loc!!.latitude)}  |  Lng: ${"%.5f".format(loc.longitude)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                Text("Last Updated: ${if (loc.lastUpdatedMillis > 0L) formatTimeMillis(loc.lastUpdatedMillis) else "Pending"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              loc?.locationStatus == "permission_denied" -> Text("Location permission denied on rider device.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
              else -> Text("GPS location unavailable (enable foreground location provider on rider app).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    }
  }
}
