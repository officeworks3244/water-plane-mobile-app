package com.example.repositories

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.FirestoreCollections
import com.example.models.RiderProfileDoc
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class DutyPersistResult(
  val timestampsPersistedServerSide: Boolean,
  val loadedStockPersistedServerSide: Boolean,
  val recordedAtMillis: Long,
)

interface RiderRepository {
  fun observeRiderProfile(uid: String): Flow<RiderProfileDoc?>
  suspend fun updateOwnDutyStatus(
    dutyStatus: String,
    loadedFullBottles: Long? = null,
  ): Result<DutyPersistResult>
}

class FirestoreRiderRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) : RiderRepository {

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in before accessing rider profile.")

  override fun observeRiderProfile(uid: String): Flow<RiderProfileDoc?> = flow {
    val path = "${FirestoreCollections.RIDERS}/$uid"
    emitAll(
      db.collection(FirestoreCollections.RIDERS).document(uid)
        .snapshots()
        .map { snapshot ->
          snapshot.toObject(RiderProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        },
    )
  }

  override suspend fun updateOwnDutyStatus(
    dutyStatus: String,
    loadedFullBottles: Long?,
  ): Result<DutyPersistResult> {
    var path = FirestoreCollections.RIDERS
    return try {
      val uid = requireUserId()
      val normalized = if (dutyStatus == "on_duty") "on_duty" else "off_duty"
      if (loadedFullBottles != null && loadedFullBottles !in 0L..1000L) {
        return Result.failure(IllegalArgumentException("Loaded bottle stock must be between 0 and 1000."))
      }

      path = "${FirestoreCollections.RIDERS}/$uid"
      val docRef = db.document(path)
      val snap = docRef.get().await()
      if (!snap.exists()) {
        return Result.failure(IllegalStateException("Rider profile record not found. Contact the plant owner."))
      }
      val docUid = snap.getString("uid")
      if (!docUid.isNullOrBlank() && docUid != uid) {
        return Result.failure(IllegalStateException("Riders can only modify their own duty record."))
      }
      val status = snap.getString("accountStatus")?.trim()?.lowercase().orEmpty()
      if (status != "active") {
        return Result.failure(IllegalStateException("Only active rider accounts can start or end duty."))
      }

      val nowMillis = System.currentTimeMillis()
      val fullPayload = mutableMapOf<String, Any>(
        "dutyStatus" to normalized,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (normalized == "on_duty") {
        fullPayload["dutyStartTime"] = FieldValue.serverTimestamp()
        if (loadedFullBottles != null) {
          fullPayload["loadedFullBottles"] = loadedFullBottles
        }
      } else {
        fullPayload["dutyEndTime"] = FieldValue.serverTimestamp()
      }

      try {
        docRef.update(fullPayload).await()
        Result.success(
          DutyPersistResult(
            timestampsPersistedServerSide = true,
            loadedStockPersistedServerSide = normalized == "on_duty" && loadedFullBottles != null,
            recordedAtMillis = nowMillis,
          ),
        )
      } catch (e: FirebaseFirestoreException) {
        // Graceful compatibility while Phase 03 deployed rules are still active pending approval.
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
          docRef.update(
            mapOf(
              "dutyStatus" to normalized,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          ).await()
          Result.success(
            DutyPersistResult(
              timestampsPersistedServerSide = false,
              loadedStockPersistedServerSide = false,
              recordedAtMillis = nowMillis,
            ),
          )
        } else {
          throw e
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }
}
