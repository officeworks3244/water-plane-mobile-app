package com.example.firebase

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.models.DeliveryCoordinates
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class CapturedLocation(
  val latitude: Double,
  val longitude: Double,
  val accuracyMeters: Float? = null,
  val streetAddress: String = "",
  val area: String = "",
  val landmark: String = "",
)

sealed interface LocationFetchResult {
  data class Success(val location: CapturedLocation) : LocationFetchResult
  data object PermissionDenied : LocationFetchResult
  data object GpsDisabled : LocationFetchResult
  data object Unavailable : LocationFetchResult
}

/**
 * Single-shot device location helper for Customer Delivery Address pinning.
 * Uses Google Play Services FusedLocationProviderClient with fine or approximate
 * runtime permissions, honest error states, and no default/fake coordinates.
 */
object CustomerLocationHelper {
  private const val FETCH_TIMEOUT_MS = 12_000L

  val requiredPermissions: Array<String> = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
  )

  fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  fun hasFineLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED

  fun isLocationEnabled(context: Context): Boolean {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      lm.isLocationEnabled
    } else {
      @Suppress("DEPRECATION")
      lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
        lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }
  }

  @SuppressLint("MissingPermission")
  suspend fun fetchCurrentLocation(context: Context): LocationFetchResult {
    if (!hasLocationPermission(context)) return LocationFetchResult.PermissionDenied
    if (!isLocationEnabled(context)) return LocationFetchResult.GpsDisabled

    val appContext = context.applicationContext
    val client = LocationServices.getFusedLocationProviderClient(appContext)
    val priority = if (hasFineLocationPermission(appContext)) {
      Priority.PRIORITY_HIGH_ACCURACY
    } else {
      Priority.PRIORITY_BALANCED_POWER_ACCURACY
    }

    val rawLocation = withTimeoutOrNull(FETCH_TIMEOUT_MS) {
      suspendCancellableCoroutine<android.location.Location?> { cont ->
        val cts = CancellationTokenSource()
        cont.invokeOnCancellation { cts.cancel() }
        try {
          client.getCurrentLocation(priority, cts.token)
            .addOnSuccessListener { loc ->
              if (cont.isActive) cont.resume(loc)
            }
            .addOnFailureListener {
              if (cont.isActive) cont.resume(null)
            }
            .addOnCanceledListener {
              if (cont.isActive) cont.resume(null)
            }
        } catch (_: SecurityException) {
          if (cont.isActive) cont.resume(null)
        } catch (_: Exception) {
          if (cont.isActive) cont.resume(null)
        }
      }
    } ?: withTimeoutOrNull(3_000L) {
      suspendCancellableCoroutine<android.location.Location?> { cont ->
        try {
          client.lastLocation
            .addOnSuccessListener { loc -> if (cont.isActive) cont.resume(loc) }
            .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        } catch (_: Exception) {
          if (cont.isActive) cont.resume(null)
        }
      }
    }

    if (rawLocation == null || !DeliveryCoordinates.isValid(rawLocation.latitude, rawLocation.longitude)) {
      return LocationFetchResult.Unavailable
    }

    val geocoded = reverseGeocode(appContext, rawLocation.latitude, rawLocation.longitude)
    val streetLine = buildString {
      val feature = geocoded?.featureName?.trim().orEmpty()
      val thoroughfare = geocoded?.thoroughfare?.trim().orEmpty()
      if (thoroughfare.isNotEmpty()) {
        if (feature.isNotEmpty() && !thoroughfare.contains(feature, ignoreCase = true) && feature.length <= 24) {
          append(feature).append(" ").append(thoroughfare)
        } else {
          append(thoroughfare)
        }
      } else if (geocoded != null) {
        val fullLine = geocoded.getAddressLine(0)?.trim().orEmpty()
        append(fullLine)
      }
    }.trim().take(160)

    val area = listOfNotNull(
      geocoded?.subLocality?.trim()?.takeIf { it.isNotEmpty() },
      geocoded?.locality?.trim()?.takeIf { it.isNotEmpty() },
      geocoded?.subAdminArea?.trim()?.takeIf { it.isNotEmpty() },
    ).distinct().joinToString(", ").take(80)

    return LocationFetchResult.Success(
      CapturedLocation(
        latitude = rawLocation.latitude,
        longitude = rawLocation.longitude,
        accuracyMeters = if (rawLocation.hasAccuracy()) rawLocation.accuracy else null,
        streetAddress = streetLine,
        area = area,
        landmark = geocoded?.premises?.trim().orEmpty().take(100),
      ),
    )
  }

  private val readableAddressCache = java.util.concurrent.ConcurrentHashMap<String, String>()

  /**
   * Resolves a human-readable address string for display.
   * Priority:
   * 1. Valid manually entered saved address (never replaced with an incomplete geocoded result).
   * 2. Cached or live reverse-geocoded address from valid coordinates.
   * 3. Blank string if unavailable (never returns raw latitude/longitude numbers).
   */
  suspend fun resolveReadableAddress(
    context: Context,
    latitude: Double,
    longitude: Double,
    preferredAddress: String = "",
  ): String {
    val cleanSaved = preferredAddress.trim()
    val looksLikeRawCoords = cleanSaved.matches(Regex("^-?\\d+(\\.\\d+)?\\s*,\\s*-?\\d+(\\.\\d+)?$"))
    if (cleanSaved.length >= 6 && !looksLikeRawCoords) {
      return cleanSaved
    }
    if (!DeliveryCoordinates.isValid(latitude, longitude)) {
      return if (looksLikeRawCoords) "" else cleanSaved
    }
    val key = "${"%.4f".format(Locale.US, latitude)},${"%.4f".format(Locale.US, longitude)}"
    readableAddressCache[key]?.let { if (it.isNotBlank()) return it }

    val geocoded = reverseGeocode(context.applicationContext, latitude, longitude)
    val resolved = buildReadableFromAddress(geocoded)
    if (resolved.isNotBlank()) {
      readableAddressCache[key] = resolved
      return resolved
    }
    return if (looksLikeRawCoords) "" else cleanSaved
  }

  private fun buildReadableFromAddress(address: Address?): String {
    if (address == null) return ""
    val fullLine = address.getAddressLine(0)?.trim().orEmpty()
    if (fullLine.isNotBlank()) {
      return fullLine.take(200)
    }
    return listOfNotNull(
      address.featureName?.trim()?.takeIf { it.isNotBlank() },
      address.thoroughfare?.trim()?.takeIf { it.isNotBlank() },
      address.subLocality?.trim()?.takeIf { it.isNotBlank() },
      address.locality?.trim()?.takeIf { it.isNotBlank() },
      address.adminArea?.trim()?.takeIf { it.isNotBlank() },
    ).distinct().joinToString(", ").take(200)
  }

  private suspend fun reverseGeocode(
    context: Context,
    latitude: Double,
    longitude: Double,
  ): Address? = withContext(Dispatchers.IO) {
    if (!Geocoder.isPresent()) return@withContext null
    runCatching {
      val geocoder = Geocoder(context, Locale.getDefault())
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        withTimeoutOrNull(4_000L) {
          suspendCancellableCoroutine<Address?> { cont ->
            try {
              geocoder.getFromLocation(latitude, longitude, 1) { list ->
                if (cont.isActive) cont.resume(list.firstOrNull())
              }
            } catch (_: Exception) {
              if (cont.isActive) cont.resume(null)
            }
          }
        }
      } else {
        @Suppress("DEPRECATION")
        geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
      }
    }.getOrNull()
  }

  fun openInMaps(context: Context, latitude: Double, longitude: Double, label: String): Boolean {
    // External map launching intentionally disabled: maps must open inside AquaFlow via InAppMapDialog.
    return DeliveryCoordinates.isValid(latitude, longitude)
  }
}
