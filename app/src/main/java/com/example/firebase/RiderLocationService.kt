package com.example.firebase

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.repositories.RiderLocationRepository
import com.example.repositories.RiderLocationSample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Duty-scoped foreground location tracking status.
 * GPS tracking operates ONLY while the rider is actively on duty,
 * and stops immediately when duty ends or the user signs out.
 * No background location permission (ACCESS_BACKGROUND_LOCATION) is requested.
 */
sealed interface RiderLocationState {
  data object Stopped : RiderLocationState
  data class AwaitingPermissionOrSetup(val reason: String) : RiderLocationState
  data class PermissionDenied(val reason: String) : RiderLocationState
  data class GpsDisabled(val reason: String) : RiderLocationState
  data class Error(val reason: String) : RiderLocationState
  data class Active(
    val latitude: Double,
    val longitude: Double,
    val updatedAtMillis: Long,
    val accuracyMeters: Float? = null,
    val speedMps: Float? = null,
    val syncPending: Boolean = false,
  ) : RiderLocationState
}

/**
 * Shared process-level state holder so the foreground service can publish real GPS updates
 * directly to active Rider UI screens without binding leaks.
 */
object RiderLocationStateHolder {
  private val _state = MutableStateFlow<RiderLocationState>(RiderLocationState.Stopped)
  val state: StateFlow<RiderLocationState> = _state.asStateFlow()

  internal fun update(newState: RiderLocationState) {
    _state.value = newState
  }

  internal fun reset() {
    _state.value = RiderLocationState.Stopped
  }
}

interface RiderLocationService {
  val locationState: StateFlow<RiderLocationState>
  fun startDutyTracking(
    riderId: String = "",
    riderName: String = "",
    assignedArea: String? = null,
  )
  fun stopDutyTracking()
}

/**
 * Abstraction over device GPS settings and runtime permissions for clean JVM unit testing.
 */
interface LocationEnvironment {
  fun hasLocationPermission(): Boolean
  fun isLocationEnabled(): Boolean
}

class AndroidLocationEnvironment(private val context: Context) : LocationEnvironment {
  override fun hasLocationPermission(): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  override fun isLocationEnabled(): Boolean {
    val lm = context.getSystemService(LocationManager::class.java) ?: return false
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      lm.isLocationEnabled
    } else {
      @Suppress("DEPRECATION")
      lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
        lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }
  }
}

/**
 * Abstraction over FusedLocationProviderClient so unit tests can simulate real callbacks,
 * location unavailability, and stop verification without hardware GPS.
 */
interface LocationUpdateSource {
  fun startUpdates(
    intervalMillis: Long,
    minUpdateIntervalMillis: Long,
    minDistanceMeters: Float,
    onLocation: (RiderLocationSample) -> Unit,
    onAvailabilityChanged: (available: Boolean) -> Unit,
    onError: (Throwable) -> Unit,
  )
  fun stopUpdates()
}

/**
 * Reusable tracking state machine enforcing:
 * - No tracking when permissions are denied or GPS is disabled.
 * - Zero Firestore writes after stopDutyTracking() is called.
 * - Honest offline/error reporting (never fabricates coordinates or write success).
 */
class RiderLocationTracker(
  private val environment: LocationEnvironment,
  private val source: LocationUpdateSource,
  private val repository: RiderLocationRepository,
  private val scope: CoroutineScope,
  private val intervalMillis: Long = DEFAULT_INTERVAL_MILLIS,
  private val minUpdateIntervalMillis: Long = DEFAULT_MIN_UPDATE_INTERVAL_MILLIS,
  private val minDistanceMeters: Float = DEFAULT_MIN_DISTANCE_METERS,
  private val initialFixTimeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
  private val onStateChanged: (RiderLocationState) -> Unit = {},
) {
  private val _state = MutableStateFlow<RiderLocationState>(RiderLocationState.Stopped)
  val state: StateFlow<RiderLocationState> = _state.asStateFlow()

  @Volatile
  private var isTrackingActive: Boolean = false
  @Volatile
  private var activeRiderId: String = ""
  @Volatile
  private var activeRiderName: String = ""
  @Volatile
  private var activeArea: String? = null
  @Volatile
  private var hasReceivedFix: Boolean = false

  private var timeoutJob: Job? = null
  private var syncJob: Job? = null

  private fun emit(newState: RiderLocationState) {
    _state.value = newState
    onStateChanged(newState)
  }

  fun start(riderId: String, riderName: String, assignedArea: String?): Boolean {
    if (riderId.isBlank()) {
      emit(RiderLocationState.Error("Signed-in rider ID is missing. Unable to start GPS tracking."))
      return false
    }
    if (!environment.hasLocationPermission()) {
      isTrackingActive = false
      emit(
        RiderLocationState.PermissionDenied(
          "Location permission is required during active duty to share live delivery coordinates.",
        ),
      )
      scope.launch {
        repository.markLocationStatus(
          riderId = riderId,
          riderName = riderName,
          dutyStatus = "on_duty",
          locationStatus = "permission_denied",
        )
      }
      return false
    }
    if (!environment.isLocationEnabled()) {
      isTrackingActive = false
      emit(
        RiderLocationState.GpsDisabled(
          "Device GPS / Location services are turned off. Enable Location to report your duty position.",
        ),
      )
      scope.launch {
        repository.markLocationStatus(
          riderId = riderId,
          riderName = riderName,
          dutyStatus = "on_duty",
          locationStatus = "gps_disabled",
        )
      }
      return false
    }

    activeRiderId = riderId
    activeRiderName = riderName.ifBlank { "Delivery Rider" }
    activeArea = assignedArea
    hasReceivedFix = false
    isTrackingActive = true

    emit(RiderLocationState.AwaitingPermissionOrSetup("Acquiring real GPS fix..."))
    timeoutJob?.cancel()
    timeoutJob = scope.launch {
      delay(initialFixTimeoutMillis)
      if (isTrackingActive && !hasReceivedFix) {
        emit(
          RiderLocationState.AwaitingPermissionOrSetup(
            "GPS signal timed out. Move to an open area or check Location settings.",
          ),
        )
        repository.markLocationStatus(
          riderId = riderId,
          riderName = activeRiderName,
          dutyStatus = "on_duty",
          locationStatus = "unavailable",
        )
      }
    }

    try {
      source.startUpdates(
        intervalMillis = intervalMillis,
        minUpdateIntervalMillis = minUpdateIntervalMillis,
        minDistanceMeters = minDistanceMeters,
        onLocation = { sample -> handleLocationSample(sample) },
        onAvailabilityChanged = { available -> handleAvailabilityChanged(available) },
        onError = { err -> handleSourceError(err) },
      )
      return true
    } catch (se: SecurityException) {
      isTrackingActive = false
      timeoutJob?.cancel()
      emit(
        RiderLocationState.PermissionDenied(
          "Location permission was revoked. Grant permission to resume duty tracking.",
        ),
      )
      return false
    } catch (t: Throwable) {
      isTrackingActive = false
      timeoutJob?.cancel()
      emit(
        RiderLocationState.Error(
          t.localizedMessage ?: "Unable to start device GPS updates.",
        ),
      )
      return false
    }
  }

  private fun handleLocationSample(sample: RiderLocationSample) {
    if (!isTrackingActive || activeRiderId.isBlank()) return
    if (!sample.isValid()) return

    hasReceivedFix = true
    timeoutJob?.cancel()
    val riderId = activeRiderId
    val riderName = activeRiderName
    val area = activeArea

    emit(
      RiderLocationState.Active(
        latitude = sample.latitude,
        longitude = sample.longitude,
        updatedAtMillis = sample.timestampMillis,
        accuracyMeters = sample.accuracyMeters,
        speedMps = sample.speedMps,
        syncPending = false,
      ),
    )

    syncJob?.cancel()
    syncJob = scope.launch {
      if (!isTrackingActive) return@launch
      val result = repository.upsertActiveLocation(
        riderId = riderId,
        riderName = riderName,
        assignedArea = area,
        sample = sample,
      )
      if (!isTrackingActive) return@launch
      if (result.isFailure) {
        val current = _state.value
        if (current is RiderLocationState.Active) {
          emit(current.copy(syncPending = true))
        }
      }
    }
  }

  private fun handleAvailabilityChanged(available: Boolean) {
    if (!isTrackingActive) return
    if (!available && !hasReceivedFix) {
      emit(
        RiderLocationState.AwaitingPermissionOrSetup(
          "GPS location is temporarily unavailable. Waiting for satellite/network signal.",
        ),
      )
    }
  }

  private fun handleSourceError(error: Throwable) {
    if (!isTrackingActive) return
    timeoutJob?.cancel()
    val newState = if (error is SecurityException) {
      RiderLocationState.PermissionDenied("Location permission was revoked while on duty.")
    } else {
      RiderLocationState.Error(error.localizedMessage ?: "GPS tracking encountered an error.")
    }
    emit(newState)
  }

  fun stop(reasonStatus: String = "stopped", notifyRepository: Boolean = true) {
    val wasActive = isTrackingActive
    val lastRiderId = activeRiderId
    val lastRiderName = activeRiderName

    isTrackingActive = false
    timeoutJob?.cancel()
    timeoutJob = null
    syncJob?.cancel()
    syncJob = null
    runCatching { source.stopUpdates() }
    activeRiderId = ""
    hasReceivedFix = false

    emit(RiderLocationState.Stopped)

    if (notifyRepository && (wasActive || lastRiderId.isNotBlank()) && lastRiderId.isNotBlank()) {
      scope.launch {
        repository.markDutyStopped(
          riderId = lastRiderId,
          riderName = lastRiderName,
          locationStatus = reasonStatus,
        )
      }
    }
  }

  fun isActive(): Boolean = isTrackingActive

  companion object {
    const val DEFAULT_INTERVAL_MILLIS = 15_000L
    const val DEFAULT_MIN_UPDATE_INTERVAL_MILLIS = 10_000L
    const val DEFAULT_MIN_DISTANCE_METERS = 10f
    const val DEFAULT_TIMEOUT_MILLIS = 25_000L
  }
}

/**
 * Production controller bridging RiderViewModel with RiderLocationForegroundService.
 * Foreground tracking continues when the app is backgrounded during active duty,
 * and stops immediately on endDuty() or sign-out.
 */
class AndroidRiderLocationController(
  private val appContext: Context,
) : RiderLocationService {

  override val locationState: StateFlow<RiderLocationState> = RiderLocationStateHolder.state

  override fun startDutyTracking(
    riderId: String,
    riderName: String,
    assignedArea: String?,
  ) {
    val env = AndroidLocationEnvironment(appContext)
    if (!env.hasLocationPermission()) {
      RiderLocationStateHolder.update(
        RiderLocationState.PermissionDenied(
          "Grant location permission in order to start live duty GPS tracking.",
        ),
      )
      return
    }
    if (!env.isLocationEnabled()) {
      RiderLocationStateHolder.update(
        RiderLocationState.GpsDisabled(
          "Enable device Location / GPS services to share your active delivery position.",
        ),
      )
      return
    }
    if (riderId.isBlank()) {
      RiderLocationStateHolder.update(
        RiderLocationState.Error("Signed-in rider ID is unavailable."),
      )
      return
    }

    val intent = Intent(appContext, RiderLocationForegroundService::class.java).apply {
      action = RiderLocationForegroundService.ACTION_START_TRACKING
      putExtra(RiderLocationForegroundService.EXTRA_RIDER_ID, riderId)
      putExtra(RiderLocationForegroundService.EXTRA_RIDER_NAME, riderName)
      putExtra(RiderLocationForegroundService.EXTRA_ASSIGNED_AREA, assignedArea.orEmpty())
    }
    try {
      ContextCompat.startForegroundService(appContext, intent)
    } catch (e: Throwable) {
      Log.w("RiderLocationCtrl", "Unable to start location foreground service", e)
      RiderLocationStateHolder.update(
        RiderLocationState.Error(
          "Android blocked background location start. Keep the app open and tap Start Duty again.",
        ),
      )
    }
  }

  override fun stopDutyTracking() {
    RiderLocationForegroundService.stop(appContext)
  }
}

/**
 * Minimal no-op fallback retained only for preview/isolated unit test defaults.
 */
class UnconfiguredRiderLocationService : RiderLocationService {
  private val _state = MutableStateFlow<RiderLocationState>(RiderLocationState.Stopped)
  override val locationState: StateFlow<RiderLocationState> = _state.asStateFlow()

  override fun startDutyTracking(riderId: String, riderName: String, assignedArea: String?) {
    _state.value = RiderLocationState.AwaitingPermissionOrSetup(
      "Location updates are currently unavailable for this shift.",
    )
  }

  override fun stopDutyTracking() {
    _state.value = RiderLocationState.Stopped
  }
}
