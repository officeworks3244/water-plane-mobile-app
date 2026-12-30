package com.example.repositories

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.DeliveryDoc
import com.example.models.FirestoreCollections
import com.example.models.OrderDoc
import com.example.models.PlantSettingsDoc
import com.example.models.PlantTimingPolicy
import com.example.models.UrgentRequestDoc
import com.google.firebase.Timestamp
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

data class OrderSubmissionResult(
  val orderId: String,
  val plantStatusAtOrder: String,
  val expectedOpenAtMillis: Long?,
  val expectedDeliveryAtMillis: Long,
  val nextOpenLabel: String?,
  val expectedDeliveryLabel: String,
  val plantStatusMessage: String,
)

interface CustomerOrdersRepository {
  fun observeCustomerOrders(customerId: String): Flow<List<OrderDoc>>
  fun observeCustomerDeliveries(customerId: String): Flow<List<DeliveryDoc>>
  fun observeCustomerUrgentRequests(customerId: String): Flow<List<UrgentRequestDoc>>
  suspend fun submitOrder(
    bottleQuantity: Long,
    deliveryDate: String = "",
    timeSlot: String = "",
    deliveryAddress: String,
    customerDisplayName: String,
    deliveryArea: String,
    deliveryLandmark: String,
    formattedNotes: String?,
    deliveryLatitude: Double? = null,
    deliveryLongitude: Double? = null,
  ): Result<String>
  suspend fun submitOrderWithSchedule(
    bottleQuantity: Long,
    deliveryAddress: String,
    customerDisplayName: String,
    deliveryArea: String,
    deliveryLandmark: String,
    formattedNotes: String?,
    deliveryLatitude: Double? = null,
    deliveryLongitude: Double? = null,
  ): Result<OrderSubmissionResult>
  suspend fun cancelPendingOrder(orderId: String): Result<Unit>
  suspend fun submitUrgentRequest(
    bottleQuantity: Long,
    formattedReason: String?,
  ): Result<String>
}

/**
 * Firestore-backed customer orders, deliveries (read-only), and urgent requests repository.
 * Strictly obeys Phase 03 deployed firestore.rules:
 * - Orders create: customerId, bottleQuantity (1..200), timeSlot (1..60), optional notes (<=300), status='pending', timestamps.
 * - Orders cancel: ONLY existing status=='pending' -> status='cancelled' + updatedAt.
 * - Deliveries: read-only for customer.
 * - UrgentRequests create: customerId, bottleQuantity (1..100), optional reason (<=300), status='pending', timestamps.
 */
class FirestoreCustomerOrdersRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) : CustomerOrdersRepository {

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Please sign in to manage your water orders.")

  override fun observeCustomerOrders(customerId: String): Flow<List<OrderDoc>> = flow {
    val path = FirestoreCollections.ORDERS
    emitAll(
      db.collection(path)
        .whereEqualTo("customerId", customerId)
        .snapshots()
        .map { snap ->
          snap.toObjects(OrderDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, customerId)
          throw error
        },
    )
  }

  override fun observeCustomerDeliveries(customerId: String): Flow<List<DeliveryDoc>> = flow {
    val path = FirestoreCollections.DELIVERIES
    emitAll(
      db.collection(path)
        .whereEqualTo("customerId", customerId)
        .snapshots()
        .map { snap ->
          snap.toObjects(DeliveryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, customerId)
          throw error
        },
    )
  }

  override fun observeCustomerUrgentRequests(customerId: String): Flow<List<UrgentRequestDoc>> = flow {
    val path = FirestoreCollections.URGENT_REQUESTS
    emitAll(
      db.collection(path)
        .whereEqualTo("customerId", customerId)
        .snapshots()
        .map { snap ->
          snap.toObjects(UrgentRequestDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, customerId)
          throw error
        },
    )
  }

  override suspend fun submitOrder(
    bottleQuantity: Long,
    deliveryDate: String,
    timeSlot: String,
    deliveryAddress: String,
    customerDisplayName: String,
    deliveryArea: String,
    deliveryLandmark: String,
    formattedNotes: String?,
    deliveryLatitude: Double?,
    deliveryLongitude: Double?,
  ): Result<String> = submitOrderWithSchedule(
    bottleQuantity = bottleQuantity,
    deliveryAddress = deliveryAddress,
    customerDisplayName = customerDisplayName,
    deliveryArea = deliveryArea,
    deliveryLandmark = deliveryLandmark,
    formattedNotes = formattedNotes,
    deliveryLatitude = deliveryLatitude,
    deliveryLongitude = deliveryLongitude,
  ).map { it.orderId }

  override suspend fun submitOrderWithSchedule(
    bottleQuantity: Long,
    deliveryAddress: String,
    customerDisplayName: String,
    deliveryArea: String,
    deliveryLandmark: String,
    formattedNotes: String?,
    deliveryLatitude: Double?,
    deliveryLongitude: Double?,
  ): Result<OrderSubmissionResult> {
    var path = FirestoreCollections.ORDERS
    return try {
      val uid = requireUserId()
      require(bottleQuantity in 1L..200L) { "Bottle quantity must be between 1 and 200." }
      val cleanAddress = deliveryAddress.trim().take(240)
      require(cleanAddress.isNotEmpty()) { "Please add a delivery address before placing an order." }
      val cleanName = customerDisplayName.trim().take(100)
      val cleanArea = deliveryArea.trim().take(80)
      val cleanLandmark = deliveryLandmark.trim().take(100)
      val cleanNotes = formattedNotes?.trim()?.take(300)?.ifBlank { null }

      // Always read the latest Admin-configured plant operating hours from Firestore (no hardcoded schedule).
      val settingsPath = "${FirestoreCollections.PLANT_SETTINGS}/${PlantTimingPolicy.PLANT_SETTINGS_DOC_ID}"
      val plantSettings = runCatching {
        val snap = db.document(settingsPath).get().await()
        if (snap.exists()) snap.toObject(PlantSettingsDoc::class.java) else null
      }.getOrNull()
      val nowMillis = System.currentTimeMillis()
      val evaluated = PlantTimingPolicy.evaluate(plantSettings, nowMillis)
      val deliveryDateIso = PlantTimingPolicy.formatIsoDateKarachi(
        evaluated.nextOpenAtMillis ?: nowMillis,
      )

      val docRef = db.collection(FirestoreCollections.ORDERS).document()
      path = "${FirestoreCollections.ORDERS}/${docRef.id}"
      val payload = mutableMapOf<String, Any>(
        "customerId" to uid,
        "bottleQuantity" to bottleQuantity,
        "deliveryDate" to deliveryDateIso,
        "deliveryAddress" to cleanAddress,
        "customerDisplayName" to cleanName,
        "deliveryArea" to cleanArea,
        "deliveryLandmark" to cleanLandmark,
        "plantStatusAtOrder" to evaluated.statusWire,
        "deliveryWindowMinutes" to PlantTimingPolicy.DEFAULT_DELIVERY_WINDOW_MINUTES,
        "expectedDeliveryAt" to Timestamp(java.util.Date(evaluated.expectedDeliveryAtMillis)),
        "status" to "pending",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      evaluated.nextOpenAtMillis?.let { openMs ->
        payload["expectedOpenAt"] = Timestamp(java.util.Date(openMs))
      }
      evaluated.nextOpenLabel?.take(80)?.let { openLabel ->
        payload["nextOpenTimeLabel"] = openLabel
      }
      if (cleanNotes != null) {
        payload["notes"] = cleanNotes
      }
      if (com.example.models.DeliveryCoordinates.isValid(deliveryLatitude, deliveryLongitude)) {
        payload["deliveryLatitude"] = deliveryLatitude!!
        payload["deliveryLongitude"] = deliveryLongitude!!
      }
      docRef.set(payload).await()
      Result.success(
        OrderSubmissionResult(
          orderId = docRef.id,
          plantStatusAtOrder = evaluated.statusWire,
          expectedOpenAtMillis = evaluated.nextOpenAtMillis,
          expectedDeliveryAtMillis = evaluated.expectedDeliveryAtMillis,
          nextOpenLabel = evaluated.nextOpenLabel,
          expectedDeliveryLabel = evaluated.expectedDeliveryLabel,
          plantStatusMessage = evaluated.reason,
        ),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  override suspend fun cancelPendingOrder(orderId: String): Result<Unit> {
    val path = "${FirestoreCollections.ORDERS}/$orderId"
    return try {
      val uid = requireUserId()
      val docRef = db.document(path)
      val snap = docRef.get().await()
      if (!snap.exists()) {
        return Result.failure(IllegalStateException("Order could not be found."))
      }
      val ownerId = snap.getString("customerId")
      if (ownerId != uid) {
        return Result.failure(IllegalStateException("You can only cancel your own orders."))
      }
      val currentStatus = snap.getString("status")?.lowercase().orEmpty()
      if (currentStatus != "pending") {
        return Result.failure(
          IllegalStateException("Only pending orders can be cancelled. This order is already $currentStatus."),
        )
      }
      docRef.update(
        mapOf(
          "status" to "cancelled",
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  override suspend fun submitUrgentRequest(
    bottleQuantity: Long,
    formattedReason: String?,
  ): Result<String> {
    var path = FirestoreCollections.URGENT_REQUESTS
    return try {
      val uid = requireUserId()
      require(bottleQuantity in 1L..100L) { "Urgent request quantity must be between 1 and 100." }
      val cleanReason = formattedReason?.trim()?.take(300)?.ifBlank { null }

      val docRef = db.collection(FirestoreCollections.URGENT_REQUESTS).document()
      path = "${FirestoreCollections.URGENT_REQUESTS}/${docRef.id}"
      val payload = mutableMapOf<String, Any>(
        "customerId" to uid,
        "bottleQuantity" to bottleQuantity,
        "status" to "pending",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (cleanReason != null) {
        payload["reason"] = cleanReason
      }
      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  private fun logFlowError(
    error: Throwable,
    op: OperationType,
    path: String,
    expectedUid: String,
  ) {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
      handleFirestoreError(exceptionToLog, op, path)
    }
  }
}
