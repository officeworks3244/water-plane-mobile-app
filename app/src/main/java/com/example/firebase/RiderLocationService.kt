package com.example.firebase

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Duty-scoped foreground location tracking status.
 * GPS tracking must operate ONLY while the rider is actively on duty,
 * and stop immediately when duty ends. No background location permission is requested.
 */
sealed interface RiderLocationState {
  data object Stopped : RiderLocationState
  data class AwaitingPermissionOrSetup(val reason: String) : RiderLocationState
  data class Active(val latitude: Double, val longitude: Double, val updatedAtMillis: Long) : RiderLocationState
}

interface RiderLocationService {
  val locationState: StateFlow<RiderLocationState>
  fun startDutyTracking()
  fun stopDutyTracking()
}

/**
 * Honest unconfigured implementation — never emits fake GPS coordinates.
 * Attach a foreground-only FusedLocationProviderClient implementation after declaring
 * ACCESS_FINE_LOCATION / ACCESS_COARSE_LOCATION and requesting runtime permission in Compose.
 */
class UnconfiguredRiderLocationService : RiderLocationService {
  private val _state = MutableStateFlow<RiderLocationState>(RiderLocationState.Stopped)
  override val locationState: StateFlow<RiderLocationState> = _state.asStateFlow()

  override fun startDutyTracking() {
    _state.value = RiderLocationState.AwaitingPermissionOrSetup(
      "Location updates are currently unavailable for this shift.",
    )
  }

  override fun stopDutyTracking() {
    _state.value = RiderLocationState.Stopped
  }
}
