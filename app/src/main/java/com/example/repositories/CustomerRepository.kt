package com.example.repositories

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.BottleBalanceDoc
import com.example.models.BottleExchangeTransactionDoc
import com.example.models.ComplaintDoc
import com.example.models.DeliveryDoc
import com.example.models.FirestoreCollections
import com.example.models.NotificationDoc
import com.example.models.PaymentDoc
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface CustomerDashboardRepository {
  fun observeBottleBalance(customerId: String): Flow<BottleBalanceDoc?>
  fun observeDeliveries(customerId: String): Flow<List<DeliveryDoc>>
  fun observePayments(customerId: String): Flow<List<PaymentDoc>>
  fun observeNotifications(userId: String): Flow<List<NotificationDoc>>
  fun observeComplaints(customerId: String): Flow<List<ComplaintDoc>>
  fun observeBottleExchangeTransactions(customerId: String): Flow<List<BottleExchangeTransactionDoc>>
  suspend fun submitComplaint(category: String, message: String): Result<String>
  suspend fun submitComplaintDetailed(
    category: String,
    message: String,
    waterQuality: String? = null,
    bottleCondition: String? = null,
    photoUrl: String? = null,
  ): Result<String> = submitComplaint(category, message)
  suspend fun markNotificationRead(notificationId: String): Result<Unit>
  suspend fun markAllNotificationsRead(userId: String, notificationIds: List<String>): Result<Unit> =
    Result.success(Unit)
}

/**
 * Live Firestore implementation for the Customer Dashboard, Bottle Balance,
 * Delivery History, Notifications, and Complaints.
 */
class FirestoreCustomerDashboardRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) : CustomerDashboardRepository {

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Please sign in to access your account data.")

  override fun observeBottleBalance(customerId: String): Flow<BottleBalanceDoc?> =
    db.collection(FirestoreCollections.BOTTLE_BALANCES)
      .document(customerId)
      .snapshots()
      .map { snap ->
        snap.toObject(BottleBalanceDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  override fun observeDeliveries(customerId: String): Flow<List<DeliveryDoc>> =
    db.collection(FirestoreCollections.DELIVERIES)
      .whereEqualTo("customerId", customerId)
      .snapshots()
      .map { snap ->
        snap.toObjects(DeliveryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  override fun observePayments(customerId: String): Flow<List<PaymentDoc>> =
    db.collection(FirestoreCollections.PAYMENTS)
      .whereEqualTo("customerId", customerId)
      .snapshots()
      .map { snap ->
        snap.toObjects(PaymentDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  override fun observeNotifications(userId: String): Flow<List<NotificationDoc>> =
    db.collection(FirestoreCollections.NOTIFICATIONS)
      .whereEqualTo("userId", userId)
      .snapshots()
      .map { snap ->
        snap.toObjects(NotificationDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  override fun observeComplaints(customerId: String): Flow<List<ComplaintDoc>> =
    db.collection(FirestoreCollections.COMPLAINTS)
      .whereEqualTo("customerId", customerId)
      .snapshots()
      .map { snap ->
        snap.toObjects(ComplaintDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  override fun observeBottleExchangeTransactions(customerId: String): Flow<List<BottleExchangeTransactionDoc>> =
    db.collection(FirestoreCollections.BOTTLE_EXCHANGE_TRANSACTIONS)
      .whereEqualTo("customerId", customerId)
      .snapshots()
      .map { snap ->
        snap.toObjects(BottleExchangeTransactionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  override suspend fun submitComplaint(category: String, message: String): Result<String> =
    submitComplaintDetailed(category, message, null, null, null)

  override suspend fun submitComplaintDetailed(
    category: String,
    message: String,
    waterQuality: String?,
    bottleCondition: String?,
    photoUrl: String?,
  ): Result<String> =
    try {
      val uid = requireUserId()
      val cleanCategory = category.trim().take(60)
      val cleanMessage = message.trim().take(1000)
      val cleanQuality = waterQuality?.trim()?.take(40)?.ifBlank { null }
      val cleanCondition = bottleCondition?.trim()?.take(40)?.ifBlank { null }
      val cleanPhotoUrl = photoUrl?.trim()?.take(1000)?.ifBlank { null }
      require(cleanCategory.isNotEmpty()) { "Please select an issue category." }
      require(cleanMessage.isNotEmpty()) { "Please describe your complaint before submitting." }

      val docRef = db.collection(FirestoreCollections.COMPLAINTS).document()
      val payload = mutableMapOf<String, Any>(
        "customerId" to uid,
        "category" to cleanCategory,
        "message" to cleanMessage,
        "status" to "open",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      cleanQuality?.let { payload["waterQuality"] = it }
      cleanCondition?.let { payload["bottleCondition"] = it }
      cleanPhotoUrl?.let { payload["photoUrl"] = it }
      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, FirestoreCollections.COMPLAINTS)
      Result.failure(e)
    }

  override suspend fun markNotificationRead(notificationId: String): Result<Unit> =
    try {
      val uid = requireUserId()
      val cleanId = notificationId.trim()
      require(cleanId.isNotEmpty()) { "Invalid notification reference." }
      val ref = db.collection(FirestoreCollections.NOTIFICATIONS).document(cleanId)
      val snap = ref.get().await()
      if (!snap.exists()) {
        return Result.success(Unit)
      }
      if (snap.getString("userId") != uid) {
        return Result.failure(SecurityException("You can only update your own notifications."))
      }
      if (snap.getBoolean("readFlag") == true) {
        return Result.success(Unit)
      }
      ref.update("readFlag", true).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "${FirestoreCollections.NOTIFICATIONS}/$notificationId")
      Result.failure(e)
    }

  override suspend fun markAllNotificationsRead(userId: String, notificationIds: List<String>): Result<Unit> =
    try {
      val uid = requireUserId()
      if (uid != userId || notificationIds.isEmpty()) {
        return Result.success(Unit)
      }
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
