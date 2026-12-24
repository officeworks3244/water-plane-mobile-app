package com.example.components

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.viewinterop.AndroidView

/** In-app OpenStreetMap picker. Taps return coordinates to Compose. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OpenStreetMapPicker(
  latitude: Double?,
  longitude: Double?,
  onLocationPicked: (Double, Double) -> Unit,
  isInteractive: Boolean = true,
  modifier: Modifier = Modifier,
 ) {
  val latestOnLocationPicked = rememberUpdatedState(onLocationPicked)
  AndroidView(
    modifier = modifier.fillMaxWidth().height(260.dp),
    factory = { context ->
      WebView(context).apply {
        val hostView = this
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        webChromeClient = WebChromeClient()
        webViewClient = WebViewClient()
        addJavascriptInterface(object {
          @JavascriptInterface
          fun picked(lat: Double, lng: Double) {
            if (lat.isFinite() && lng.isFinite() && lat in -90.0..90.0 && lng in -180.0..180.0) {
              hostView.post { latestOnLocationPicked.value(lat, lng) }
            }
          }
        }, "AquaFlowMap")
        loadDataWithBaseURL("https://aqua-flow-map.local/", mapHtml(latitude, longitude, isInteractive), "text/html", "UTF-8", null)
      }
    },
    update = { webView ->
      val lat = latitude?.toString() ?: "null"
      val lng = longitude?.toString() ?: "null"
      webView.evaluateJavascript("if(window.setAquaFlowPin){window.setAquaFlowPin($lat,$lng);}", null)
    },
  )
}

private fun mapHtml(latitude: Double?, longitude: Double?, isInteractive: Boolean): String {
  val centerLat = latitude?.toString() ?: "30.3753"
  val centerLng = longitude?.toString() ?: "69.3451"
  val zoom = if (latitude != null && longitude != null) 16 else 5
  val marker = if (latitude != null && longitude != null) "window.setAquaFlowPin($centerLat,$centerLng);" else ""
  val clickHandler = if (isInteractive) "map.on('click',function(e){window.setAquaFlowPin(e.latlng.lat,e.latlng.lng);if(window.AquaFlowMap)window.AquaFlowMap.picked(e.latlng.lat,e.latlng.lng);});" else ""
  return """
    <!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
    <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css">
    <style>html,body,#map{height:100%;width:100%;margin:0;padding:0}.leaflet-control-attribution{font-size:9px}</style>
    </head><body><div id="map"></div>
    <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script><script>
      const map=L.map('map').setView([$centerLat,$centerLng],$zoom);
      L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:19,attribution:'&copy; OpenStreetMap contributors'}).addTo(map);
      let pin=null;
      window.setAquaFlowPin=function(lat,lng){if(lat===null||lng===null)return;const p=[lat,lng];if(!pin)pin=L.marker(p).addTo(map);else pin.setLatLng(p);map.setView(p,16);};
      $clickHandler
      $marker
    </script></body></html>
  """.trimIndent()
}
