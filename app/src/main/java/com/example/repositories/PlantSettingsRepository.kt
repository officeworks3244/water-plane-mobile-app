package com.example.repositories

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.FirestoreCollections
import com.example.models.PlantSettingsDoc
import com.example.models.PlantTimingPolicy
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface PlantSettingsRepository {
  fun observePlantSettings(): Flow<PlantSettingsDoc?>
  suspend fun getPlantSettingsOnce(): Result<PlantSettingsDoc?>
  suspend fun savePlantSettings(
    isEnabled: Boolean,
    openTime: String,
    closeTime: String,
  ): Result<Unit>
}

class FirestorePlantSettingsRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) : PlantSettingsRepository {

  private val docPath = "${FirestoreCollections.PLANT_SETTINGS}/${PlantTimingPolicy.PLANT_SETTINGS_DOC_ID}"

  override fun observePlantSettings(): Flow<PlantSettingsDoc?> = flow {
    emitAll(
      db.document(docPath)
        .snapshots()
        .map { snap ->
          if (snap.exists()) {
            snap.toObject(PlantSettingsDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error ->
          if (error is CancellationException) throw error
          (error as? Exception)?.let { handleFirestoreError(it, OperationType.GET, docPath) }
          emit(null)
        },
    )
  }

  override suspend fun getPlantSettingsOnce(): Result<PlantSettingsDoc?> = try {
    val snap = db.document(docPath).get().await()
    val doc = if (snap.exists()) {
      snap.toObject(PlantSettingsDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    } else {
      null
    }
    Result.success(doc)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.GET, docPath)
    Result.failure(e)
  }

  override suspend fun savePlantSettings(
    isEnabled: Boolean,
    openTime: String,
    closeTime: String,
  ): Result<Unit> = try {
    val uid = auth.currentUser?.uid
      ?: return Result.failure(IllegalStateException("Please sign in as Admin to update plant timings."))
    val cleanOpen = openTime.trim()
    val cleanClose = closeTime.trim()
    require(PlantTimingPolicy.isValidTimeString(cleanOpen)) { "Opening time must be in HH:mm format (e.g., 09:00)." }
    require(PlantTimingPolicy.isValidTimeString(cleanClose)) { "Closing time must be in HH:mm format (e.g., 21:00)." }
    val payload = mapOf(
      "isEnabled" to isEnabled,
      "openTime" to cleanOpen,
      "closeTime" to cleanClose,
      "timezone" to PlantTimingPolicy.PLANT_TIMEZONE_ID,
      "updatedBy" to uid,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    db.document(docPath).set(payload, SetOptions.merge()).await()
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.UPDATE, docPath)
    Result.failure(e)
  }
}
