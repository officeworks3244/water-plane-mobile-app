package com.example.repositories

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.BottleExchangeTransactionDoc
import com.example.models.DeliveryDoc
import com.example.models.FirestoreCollections
import com.example.models.OrderDoc
import com.example.models.UrgentRequestDoc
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

class RiderRulesConstraintException(message: String) : IllegalStateException(message)

data class DeliveryWriteResult(
  val persistedExtendedFields: Boolean,
  val recordedAtMillis: Long,
)

data class BottleTxWriteResult(
  val referenceId: String,
  val duplicateSkipped: Boolean = false,
  val persistedServerSide: Boolean = true,
)

interface RiderOperationsRepository {
  fun observeAssignedDeliveries(riderId: String): Flow<List<DeliveryDoc>>
  fun observeAssignedOrders(riderId: String): Flow<List<OrderDoc>>
  fun observeRiderExchangeTransactions(riderId: String): Flow<List<BottleExchangeTransactionDoc>>

  suspend fun updateDeliveryStatusAndCounts(
    deliveryId: String,
    orderId: String?,
    requestedQuantity: Long,
    deliveryWireStatus: String,
    bottlesDelivered: Long,
    emptiesCollected: Long,
    extraFullBottles: Long = 0L,
    deliveryNote: String? = null,
    failedReason: String? = null,
    failedOtherNote: String? = null,
    deliveryPhotoUrl: String? = null,
  ): Result<DeliveryWriteResult>

  suspend fun recordBottleExchangeTransaction(
    referenceId: String,
    customerId: String,
    deliveryId: String?,
    orderId: String?,
    txType: String,
    fullDelivered: Long,
    emptiesReturned: Long,
    extraFullIssued: Long,
    note: String?,
  ): Result<BottleTxWriteResult>

  suspend fun recordExtraOrEmptyBalanceUpdate(
    customerId: String,
    extraFullGiven: Long,
    emptiesReturned: Long,
  ): Result<Unit>

  fun observeAssignedUrgentRequests(riderId: String): Flow<List<UrgentRequestDoc>> =
    kotlinx.coroutines.flow.flowOf(emptyList())

  suspend fun updateAssignedUrgentRequestStatus(
    requestId: String,
    nextStatus: String,
  ): Result<Unit> = Result.success(Unit)
}

/**
 * Firestore repository for rider delivery operations:
 * - Reads ONLY deliveries/orders/exchange transactions where riderId == authenticated UID.
 * - Never accesses customer phone, email, bottleRate, financial balances, ledgerEntries, or branch stock.
 * - Supports full Phase 08 fields (deliveryNote, failedReason, failedOtherNote, extraFullBottles,
 *   deliveryPhotoUrl, deliveredAt, partially_delivered) with honest fallback if live rules remain on Phase 03.
 */
class FirestoreRiderOperationsRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) : RiderOperationsRepository {

  private fun requireRiderUid(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Please sign in as a rider to continue.")

  override fun observeAssignedDeliveries(riderId: String): Flow<List<DeliveryDoc>> = flow {
    val path = FirestoreCollections.DELIVERIES
    emitAll(
      db.collection(path)
        .whereEqualTo("riderId", riderId)
        .snapshots()
        .map { snap ->
          snap.toObjects(DeliveryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, riderId)
          throw error
        },
    )
  }

  override fun observeAssignedOrders(riderId: String): Flow<List<OrderDoc>> = flow {
    val path = FirestoreCollections.ORDERS
    emitAll(
      db.collection(path)
        .whereEqualTo("riderId", riderId)
        .snapshots()
        .map { snap ->
          snap.toObjects(OrderDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          logFlowError(error, OperationType.LIST, path, riderId)
          throw error
        },
    )
  }

  override fun observeRiderExchangeTransactions(riderId: String): Flow<List<BottleExchangeTransactionDoc>> = flow {
    val path = FirestoreCollections.BOTTLE_EXCHANGE_TRANSACTIONS
    emitAll(
      db.collection(path)
        .whereEqualTo("riderId", riderId)
        .snapshots()
        .map { snap ->
          snap.toObjects(BottleExchangeTransactionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            emit(emptyList())
          } else {
            logFlowError(error, OperationType.LIST, path, riderId)
            throw error
          }
        },
    )
  }

  override suspend fun updateDeliveryStatusAndCounts(
    deliveryId: String,
    orderId: String?,
    requestedQuantity: Long,
    deliveryWireStatus: String,
    bottlesDelivered: Long,
    emptiesCollected: Long,
    extraFullBottles: Long,
    deliveryNote: String?,
    failedReason: String?,
    failedOtherNote: String?,
    deliveryPhotoUrl: String?,
  ): Result<DeliveryWriteResult> {
    val delPath = "${FirestoreCollections.DELIVERIES}/$deliveryId"
    return try {
      val uid = requireRiderUid()
      require(bottlesDelivered in 0L..200L) { "Delivered bottle quantity must be between 0 and 200." }
      require(emptiesCollected in 0L..200L) { "Empty bottles collected must be between 0 and 200." }
      require(extraFullBottles in 0L..200L) { "Extra full bottles must be between 0 and 200." }
      require(deliveryWireStatus in setOf("scheduled", "out_for_delivery", "delivered", "partially_delivered", "missed")) {
        "Unsupported delivery status."
      }

      val docRef = db.document(delPath)
      val snap = docRef.get().await()
      if (!snap.exists()) {
        return Result.failure(IllegalStateException("Assigned delivery record not found."))
      }
      if (snap.getString("riderId") != uid) {
        return Result.failure(IllegalStateException("You can only update deliveries assigned to you."))
      }

      val nowMillis = System.currentTimeMillis()
      val fullUpdate = mutableMapOf<String, Any>(
        "requestedQuantity" to requestedQuantity.coerceAtLeast(0L),
        "bottlesDelivered" to bottlesDelivered,
        "emptiesCollected" to emptiesCollected,
        "extraFullBottles" to extraFullBottles,
        "status" to deliveryWireStatus,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (!deliveryNote.isNullOrBlank()) fullUpdate["deliveryNote"] = deliveryNote.trim().take(240)
      if (!failedReason.isNullOrBlank()) fullUpdate["failedReason"] = failedReason.trim().take(80)
      if (!failedOtherNote.isNullOrBlank()) fullUpdate["failedOtherNote"] = failedOtherNote.trim().take(200)
      if (!deliveryPhotoUrl.isNullOrBlank()) fullUpdate["deliveryPhotoUrl"] = deliveryPhotoUrl.trim().take(500)
      if (deliveryWireStatus in setOf("delivered", "partially_delivered")) {
        fullUpdate["deliveredAt"] = FieldValue.serverTimestamp()
      }

      val persistedExtended = try {
        docRef.update(fullUpdate).await()
        true
      } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
          val compatStatus = if (deliveryWireStatus == "partially_delivered") "delivered" else deliveryWireStatus
          docRef.update(
            mapOf(
              "bottlesDelivered" to bottlesDelivered,
              "emptiesCollected" to emptiesCollected,
              "status" to compatStatus,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          ).await()
          false
        } else {
          throw e
        }
      }

      // Sync linked order status when allowed (maps partially_delivered -> delivered under Phase 03 compatibility).
      val orderTargetStatus = when (deliveryWireStatus) {
        "out_for_delivery" -> "out_for_delivery"
        "delivered", "partially_delivered" -> "delivered"
        else -> null
      }
      if (!orderId.isNullOrBlank() && orderTargetStatus != null) {
        val ordRef = db.document("${FirestoreCollections.ORDERS}/$orderId")
        val ordSnap = runCatching { ordRef.get().await() }.getOrNull()
        val ordStatus = ordSnap?.getString("status")?.lowercase()
        if (ordSnap != null &&
          ordSnap.getString("riderId") == uid &&
          ordStatus in setOf("assigned", "out_for_delivery")
        ) {
          runCatching {
            ordRef.update(
              mapOf(
                "status" to orderTargetStatus,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            ).await()
          }
        }
      }

      Result.success(DeliveryWriteResult(persistedExtendedFields = persistedExtended, recordedAtMillis = nowMillis))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, delPath)
      Result.failure(e)
    }
  }

  override suspend fun recordBottleExchangeTransaction(
    referenceId: String,
    customerId: String,
    deliveryId: String?,
    orderId: String?,
    txType: String,
    fullDelivered: Long,
    emptiesReturned: Long,
    extraFullIssued: Long,
    note: String?,
  ): Result<BottleTxWriteResult> {
    val cleanRef = referenceId.trim()
    val path = "${FirestoreCollections.BOTTLE_EXCHANGE_TRANSACTIONS}/$cleanRef"
    return try {
      val uid = requireRiderUid()
      require(cleanRef.isNotEmpty() && cleanRef.length <= 128) { "Valid transaction reference is required." }
      require(txType in setOf("delivery_exchange", "extra_full_issued", "empty_return")) {
        "Invalid bottle exchange transaction type."
      }
      require(fullDelivered in 0L..200L && emptiesReturned in 0L..200L && extraFullIssued in 0L..200L) {
        "Bottle counts must be between 0 and 200."
      }

      val docRef = db.document(path)
      val existing = docRef.get().await()
      if (existing.exists()) {
        // Idempotent duplicate protection: never double-count the same referenceId.
        return Result.success(BottleTxWriteResult(referenceId = cleanRef, duplicateSkipped = true))
      }

      val payload = mutableMapOf<String, Any>(
        "referenceId" to cleanRef,
        "customerId" to customerId,
        "riderId" to uid,
        "txType" to txType,
        "fullDelivered" to fullDelivered,
        "emptiesReturned" to emptiesReturned,
        "extraFullIssued" to extraFullIssued,
        "createdAt" to FieldValue.serverTimestamp(),
      )
      if (!deliveryId.isNullOrBlank()) payload["deliveryId"] = deliveryId
      if (!orderId.isNullOrBlank()) payload["orderId"] = orderId
      if (!note.isNullOrBlank()) payload["note"] = note.trim().take(200)

      docRef.set(payload).await()
      Result.success(BottleTxWriteResult(referenceId = cleanRef, duplicateSkipped = false, persistedServerSide = true))
    } catch (e: FirebaseFirestoreException) {
      if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
        Result.failure(
          RiderRulesConstraintException(
            "Unable to record bottle exchange transaction right now. Please contact your plant administrator if this persists.",
          ),
        )
      } else {
        handleFirestoreError(e, OperationType.CREATE, path)
        Result.failure(e)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  override suspend fun recordExtraOrEmptyBalanceUpdate(
    customerId: String,
    extraFullGiven: Long,
    emptiesReturned: Long,
  ): Result<Unit> = Result.failure(
    RiderRulesConstraintException(
      "Direct bottle balance edits are restricted. Use Extra Full Bottles or Record Empty Bottle Return to log this update.",
    ),
  )

  override fun observeAssignedUrgentRequests(riderId: String): Flow<List<UrgentRequestDoc>> = flow {
    val path = FirestoreCollections.URGENT_REQUESTS
    emitAll(
      db.collection(path)
        .whereEqualTo("riderId", riderId)
        .snapshots()
        .map { snap ->
          snap.toObjects(UrgentRequestDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { (it.updatedAt ?: it.createdAt)?.toDate()?.time ?: 0L }
        }
        .catch { error ->
          val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            emit(emptyList())
          } else {
            logFlowError(error, OperationType.LIST, path, riderId)
            throw error
          }
        },
    )
  }

  override suspend fun updateAssignedUrgentRequestStatus(
    requestId: String,
    nextStatus: String,
  ): Result<Unit> {
    val cleanId = requestId.trim()
    val path = "${FirestoreCollections.URGENT_REQUESTS}/$cleanId"
    return try {
      val uid = requireRiderUid()
      require(cleanId.isNotEmpty()) { "Invalid urgent request reference." }
      require(nextStatus in setOf("out_for_delivery", "fulfilled")) {
        "Riders can only update urgent requests to Out for Delivery or Fulfilled."
      }
      val ref = db.document(path)
      val snap = ref.get().await()
      if (!snap.exists()) {
        return Result.failure(IllegalStateException("Assigned urgent request not found."))
      }
      if (snap.getString("riderId") != uid) {
        return Result.failure(IllegalStateException("You can only update urgent requests assigned to you."))
      }
      ref.update(
        mapOf(
          "status" to nextStatus,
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
