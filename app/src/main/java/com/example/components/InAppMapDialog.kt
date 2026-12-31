package com.example.components

import android.annotation.SuppressLint
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.localization.LocalAppStrings
import com.example.models.DeliveryCoordinates
import com.example.ui.theme.AquaFlowThemeTokens
import org.json.JSONArray
import org.json.JSONObject

data class MapPinMarker(
  val id: String,
  val latitude: Double,
  val longitude: Double,
  val title: String,
  val subtitle: String = "",
  val isLiveRider: Boolean = false,
)

/**
 * Interactive OpenStreetMap / Leaflet map modal that ALWAYS opens inside the AquaFlow app.
 * Never launches external Google Maps and never prints raw latitude/longitude numbers.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppMapDialog(
  title: String,
  markers: List<MapPinMarker>,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val extended = AquaFlowThemeTokens.extended
  val validMarkers = remember(markers) {
    markers.filter { DeliveryCoordinates.isValid(it.latitude, it.longitude) }
  }
  var isPageLoaded by remember { mutableStateOf(false) }
  var hasLoadError by remember { mutableStateOf(false) }
  var webViewRef by remember { mutableStateOf<WebView?>(null) }

  val leafletHtml = remember(validMarkers) {
    buildLeafletHtml(validMarkers)
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 24.dp)
        .widthIn(max = 720.dp)
        .heightIn(min = 420.dp, max = 640.dp)
        .testTag("in_app_map_dialog"),
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, extended.subtleBorder),
      shadowElevation = 8.dp,
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.Map,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = title,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val subtitleText = validMarkers.firstOrNull()?.subtitle?.takeIf { it.isNotBlank() }
              ?: strings.inAppMapSubtitle
            Text(
              text = subtitleText,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(
            onClick = { webViewRef?.evaluateJavascript("if (window.recenterMap) window.recenterMap();", null) },
            modifier = Modifier.testTag("in_app_map_recenter_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.MyLocation,
              contentDescription = strings.inAppMapRecenter,
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("in_app_map_close_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Close,
              contentDescription = strings.closeLabel,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Interactive Map Body
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .padding(horizontal = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
        ) {
          if (validMarkers.isEmpty()) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Outlined.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp),
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = strings.locationUnavailableShort,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            AndroidView(
              modifier = Modifier
                .fillMaxSize()
                .testTag("in_app_map_webview"),
              factory = { context ->
                WebView(context).apply {
                  settings.javaScriptEnabled = true
                  settings.domStorageEnabled = true
                  settings.allowFileAccess = false
                  settings.allowContentAccess = false
                  settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                  settings.builtInZoomControls = false
                  settings.displayZoomControls = false
                  webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                      view: WebView?,
                      request: WebResourceRequest?,
                    ): Boolean = request?.isForMainFrame == true // Block external page navigation, allow map tiles, scripts and iframe resources.

                    override fun onPageFinished(view: WebView?, url: String?) {
                      super.onPageFinished(view, url)
                      isPageLoaded = true
                    }

                    override fun onReceivedError(
                      view: WebView?,
                      request: WebResourceRequest?,
                      error: WebResourceError?,
                    ) {
                      super.onReceivedError(view, request, error)
                      if (request?.isForMainFrame == true) {
                        hasLoadError = true
                      }
                    }
                  }
                  loadDataWithBaseURL(
                    "https://openstreetmap.org/",
                    leafletHtml,
                    "text/html",
                    "UTF-8",
                    null,
                  )
                  webViewRef = this
                }
              },
              update = { view ->
                webViewRef = view
              },
              onRelease = { view ->
                runCatching {
                  view.stopLoading()
                  view.destroy()
                }
                webViewRef = null
              },
            )

            if (!isPageLoaded && !hasLoadError) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
              ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                  Spacer(modifier = Modifier.height(8.dp))
                  Text(
                    text = strings.inAppMapLoading,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            if (hasLoadError) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.95f))
                  .padding(20.dp),
                contentAlignment = Alignment.Center,
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                  )
                  Text(
                    text = strings.inAppMapOfflineHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        // Readable address footer
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.LocationOn,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              val primaryPin = validMarkers.firstOrNull()
              Text(
                text = if (validMarkers.size > 1) {
                  strings.inAppMapMarkerCount(validMarkers.size)
                } else {
                  primaryPin?.title?.ifBlank { strings.deliveryAddressLabel } ?: strings.deliveryAddressLabel
                },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (validMarkers.size == 1 && !primaryPin?.subtitle.isNullOrBlank()) {
                Text(
                  text = primaryPin!!.subtitle,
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

private fun buildLeafletHtml(markers: List<MapPinMarker>): String {
  if (markers.isEmpty()) {
    return """
      <!DOCTYPE html>
      <html>
      <head><meta name="viewport" content="width=device-width, initial-scale=1.0" />
        <style>html,body{height:100%;margin:0;background:#EAF5FF;font-family:sans-serif;color:#35536B}
        body{display:flex;align-items:center;justify-content:center;text-align:center;padding:24px;box-sizing:border-box}</style>
      </head>
      <body>Location pin is not available for this address. Please edit the saved address and select a map pin.</body>
      </html>
    """.trimIndent()
  }
  val jsonArray = JSONArray()
  markers.forEach { marker ->
    jsonArray.put(
      JSONObject().apply {
        put("lat", marker.latitude)
        put("lng", marker.longitude)
        put("title", marker.title)
        put("subtitle", marker.subtitle)
        put("isRider", marker.isLiveRider)
      },
    )
  }
  val safeMarkersJson = jsonArray.toString().replace("</", "<\\/")
  val first = markers.first()
  val delta = 0.015
  val fallbackBounds = listOf(
    first.longitude - delta,
    first.latitude - delta,
    first.longitude + delta,
    first.latitude + delta,
  ).joinToString(",")
  val fallbackUrl = "https://www.openstreetmap.org/export/embed.html?bbox=$fallbackBounds&layer=mapnik&marker=${first.latitude},${first.longitude}"

  return """
    <!DOCTYPE html>
    <html>
    <head>
      <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
      <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
      <style>
        html, body, #map { height: 100%; width: 100%; margin: 0; padding: 0; background: #EAF5FF; font-family: sans-serif; }
        #map iframe { width: 100%; height: 100%; border: 0; }
        .leaflet-popup-content { font-size: 13px; line-height: 1.35; }
        .popup-title { font-weight: 700; color: #0B4F8A; margin-bottom: 2px; }
        .popup-sub { color: #3A506B; }
      </style>
    </head>
    <body>
      <div id="map"><iframe title="Delivery location map" src="$fallbackUrl" loading="eager"></iframe></div>
      <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
      <script>
        (function() {
          function escapeHtml(value) {
            return String(value || '')
              .replace(/&/g, '&amp;')
              .replace(/</g, '&lt;')
              .replace(/>/g, '&gt;')
              .replace(/"/g, '&quot;')
              .replace(/'/g, '&#39;');
          }
          var markersData = $safeMarkersJson;
          var first = markersData[0];
          var mapContainer = document.getElementById('map');
          function renderLeaflet() {
            if (!window.L) return false;
            mapContainer.innerHTML = '';
            var map = L.map('map', { zoomControl: true }).setView([first.lat, first.lng], markersData.length > 1 ? 13 : 16);
            L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
              maxZoom: 19,
              attribution: '© OpenStreetMap'
            }).addTo(map);
            var bounds = [];
            markersData.forEach(function(m) {
              var color = m.isRider ? '#0E9F6E' : '#1677D2';
              var marker = L.circleMarker([m.lat, m.lng], {
                radius: 10,
                fillColor: color,
                color: '#FFFFFF',
                weight: 3,
                opacity: 1,
                fillOpacity: 0.95
              }).addTo(map);
              var html = '<div class="popup-title">' + escapeHtml(m.title) + '</div>' +
                         (m.subtitle ? '<div class="popup-sub">' + escapeHtml(m.subtitle) + '</div>' : '');
              marker.bindPopup(html);
              if (markersData.length === 1) marker.openPopup();
              bounds.push([m.lat, m.lng]);
            });
            window.recenterMap = function() {
              if (bounds.length > 1) map.fitBounds(bounds, { padding: [36, 36], maxZoom: 16 });
              else if (bounds.length === 1) map.setView(bounds[0], 16);
            };
            if (bounds.length > 1) map.fitBounds(bounds, { padding: [36, 36], maxZoom: 16 });
            return true;
          }
          var attempts = 0;
          function tryLeaflet() {
            if (renderLeaflet()) return;
            if (attempts++ < 8) setTimeout(tryLeaflet, 250);
            // The OpenStreetMap iframe remains visible when the Leaflet CDN is unavailable.
          }
          tryLeaflet();
        })();
      </script>
    </body>
    </html>
  """.trimIndent()
}
