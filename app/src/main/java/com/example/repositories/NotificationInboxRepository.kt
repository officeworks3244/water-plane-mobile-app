package com.example.repositories

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.FirestoreCollections
import com.example.models.NotificationDoc
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface NotificationInboxRepository {
  fun observeNotifications(userId: String): Flow<List<NotificationDoc>>
  suspend fun markAsRead(notificationId: String): Result<Unit>
  suspend fun markAllAsRead(userId: String, notificationIds: List<String>): Result<Unit>
}

class FirestoreNotificationInboxRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) : NotificationInboxRepository {

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Please sign in to access notifications.")

  override fun observeNotifications(userId: String): Flow<List<NotificationDoc>> =
    db.collection(FirestoreCollections.NOTIFICATIONS)
      .whereEqualTo("userId", userId)
      .snapshots()
      .map { snap ->
        snap.toObjects(NotificationDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
      }

  override suspend fun markAsRead(notificationId: String): Result<Unit> =
    try {
      val uid = requireUserId()
      val cleanId = notificationId.trim()
      if (cleanId.isEmpty()) return Result.success(Unit)
      val ref = db.collection(FirestoreCollections.NOTIFICATIONS).document(cleanId)
      val snap = ref.get().await()
      if (!snap.exists()) return Result.success(Unit)
      if (snap.getString("userId") != uid) {
        return Result.failure(SecurityException("You can only update your own notifications."))
      }
      if (snap.getBoolean("readFlag") == true) return Result.success(Unit)
      ref.update("readFlag", true).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "${FirestoreCollections.NOTIFICATIONS}/$notificationId")
      Result.failure(e)
    }

  override suspend fun markAllAsRead(userId: String, notificationIds: List<String>): Result<Unit> =
    try {
      val uid = requireUserId()
      if (uid != userId || notificationIds.isEmpty()) return Result.success(Unit)
      val col = db.collection(FirestoreCollections.NOTIFICATIONS)
      val chunks = notificationIds.distinct().filter { it.isNotBlank() }.chunked(400)
      for (chunk in chunks) {
        val batch = db.batch()
        for (id in chunk) {
          batch.update(col.document(id), "readFlag", true)
        }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, FirestoreCollections.NOTIFICATIONS)
      Result.failure(e)
    }
}
