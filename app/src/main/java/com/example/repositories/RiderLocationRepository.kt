package com.example.repositories

import com.example.models.FirestoreCollections
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * Validated coordinate payload written ONLY from real device GPS while the rider is on duty.
 */
data class RiderLocationSample(
  val latitude: Double,
  val longitude: Double,
  val accuracyMeters: Float? = null,
  val speedMps: Float? = null,
  val timestampMillis: Long = System.currentTimeMillis(),
) {
  fun isValid(): Boolean =
    latitude.isFinite() && longitude.isFinite() &&
      latitude in -90.0..90.0 && longitude in -180.0..180.0 &&
      (accuracyMeters == null || (accuracyMeters.isFinite() && accuracyMeters >= 0f)) &&
      (speedMps == null || (speedMps.isFinite() && speedMps >= 0f))
}

interface RiderLocationRepository {
  suspend fun upsertActiveLocation(
    riderId: String,
    riderName: String,
    assignedArea: String?,
    sample: RiderLocationSample,
  ): Result<Unit>

  suspend fun markDutyStopped(
    riderId: String,
    riderName: String,
    locationStatus: String = "stopped",
  ): Result<Unit>

  suspend fun markLocationStatus(
    riderId: String,
    riderName: String,
    dutyStatus: String,
    locationStatus: String,
  ): Result<Unit>
}

/**
 * Firestore-backed location writer scoped to `riderLocations/{riderId}`.
 * Enforces:
 * - Authenticated rider UID must match `riderId` (never writes another rider's document).
 * - Uses deterministic document ID (`riderId`) with merge semantics to prevent duplicates.
 * - Preserves last-known coordinates when duty stops or GPS becomes unavailable.
 * - Never fabricates success when network/permissions fail.
 */
class FirestoreRiderLocationRepository(
  private val firestore: FirebaseFirestore,
  private val auth: FirebaseAuth,
) : RiderLocationRepository {

  override suspend fun upsertActiveLocation(
    riderId: String,
    riderName: String,
    assignedArea: String?,
    sample: RiderLocationSample,
  ): Result<Unit> = runCatching {
    val currentUid = auth.currentUser?.uid
      ?: throw IllegalStateException("Rider must be signed in to update location.")
    require(riderId.isNotBlank() && currentUid == riderId) {
      "Authenticated UID does not match rider location document."
    }
    require(sample.isValid()) {
      "Invalid GPS coordinates received."
    }

    val payload = buildMap<String, Any?> {
      put("riderId", riderId)
      put("riderName", riderName.trim().ifBlank { "Delivery Rider" })
      if (!assignedArea.isNullOrBlank()) put("assignedArea", assignedArea.trim())
      put("dutyStatus", "on_duty")
      put("latitude", sample.latitude)
      put("longitude", sample.longitude)
      put("accuracyMeters", sample.accuracyMeters)
      put("speedMps", sample.speedMps)
      put("locationStatus", "active")
      put("lastUpdatedMillis", sample.timestampMillis)
      put("updatedAt", FieldValue.serverTimestamp())
    }

    firestore.collection(FirestoreCollections.RIDER_LOCATIONS)
      .document(riderId)
      .set(payload, SetOptions.merge())
      .await()
  }

  override suspend fun markDutyStopped(
    riderId: String,
    riderName: String,
    locationStatus: String,
  ): Result<Unit> = markLocationStatus(
    riderId = riderId,
    riderName = riderName,
    dutyStatus = "off_duty",
    locationStatus = locationStatus,
  )

  override suspend fun markLocationStatus(
    riderId: String,
    riderName: String,
    dutyStatus: String,
    locationStatus: String,
  ): Result<Unit> = runCatching {
    val currentUid = auth.currentUser?.uid
      ?: throw IllegalStateException("Rider must be signed in to update location status.")
    require(riderId.isNotBlank() && currentUid == riderId) {
      "Authenticated UID does not match rider location document."
    }
    val safeDuty = if (dutyStatus.equals("on_duty", ignoreCase = true)) "on_duty" else "off_duty"
    val safeStatus = when (locationStatus.lowercase()) {
      "active", "permission_denied", "gps_disabled", "unavailable", "stopped" -> locationStatus.lowercase()
      else -> "unavailable"
    }

    // Merge preserves any existing last-known latitude/longitude/lastUpdatedMillis for Admin visibility.
    val payload = mapOf(
      "riderId" to riderId,
      "riderName" to riderName.trim().ifBlank { "Delivery Rider" },
      "dutyStatus" to safeDuty,
      "locationStatus" to safeStatus,
      "updatedAt" to FieldValue.serverTimestamp(),
    )

    firestore.collection(FirestoreCollections.RIDER_LOCATIONS)
      .document(riderId)
      .set(payload, SetOptions.merge())
      .await()
  }
}
