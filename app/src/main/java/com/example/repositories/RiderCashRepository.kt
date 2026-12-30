package com.example.repositories

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.CashCollectionDoc
import com.example.models.CashCollectionType
import com.example.models.FirestoreCollections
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

data class CashCollectionWriteResult(
  val referenceId: String,
  val duplicateSkipped: Boolean = false,
)

interface RiderCashRepository {
  fun observeRiderCashCollections(riderId: String): Flow<List<CashCollectionDoc>>
  suspend fun submitCashCollection(
    referenceId: String,
    customerId: String,
    customerDisplayName: String,
    deliveryId: String?,
    collectionType: CashCollectionType,
    cashReceivedFlag: Boolean,
    amountReceived: Double,
    paymentDate: String,
    note: String?,
    paymentMethod: String = "cash",
    transactionRef: String? = null,
  ): Result<CashCollectionWriteResult>
}

/**
 * Firestore repository for rider cash collection logging.
 * CRITICAL SECURITY BOUNDARY:
 * - Never reads customer bottle rates, outstanding/advance balances, bills, or financial ledgers.
 * - Never marks collections as verified; owner verifies collections during end-of-day handover.
 */
class FirestoreRiderCashRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) : RiderCashRepository {

  private fun requireRiderUid(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Please sign in as a delivery rider.")

  override fun observeRiderCashCollections(riderId: String): Flow<List<CashCollectionDoc>> = flow {
    emitAll(
      db.collection(FirestoreCollections.CASH_COLLECTIONS)
        .whereEqualTo("riderId", riderId)
        .snapshots()
        .map { it.toObjects(CashCollectionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { e ->
          val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
          if (fsErr == null && e is CancellationException) throw e
          if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            emit(emptyList())
          } else {
            throw e
          }
        },
    )
  }

  override suspend fun submitCashCollection(
    referenceId: String,
    customerId: String,
    customerDisplayName: String,
    deliveryId: String?,
    collectionType: CashCollectionType,
    cashReceivedFlag: Boolean,
    amountReceived: Double,
    paymentDate: String,
    note: String?,
    paymentMethod: String,
    transactionRef: String?,
  ): Result<CashCollectionWriteResult> = try {
    val uid = requireRiderUid()
    val cleanRef = referenceId.trim()
    require(cleanRef.isNotEmpty() && customerId.isNotBlank()) { "Valid reference and customer are required." }
    require(amountReceived >= 0.0 && amountReceived <= 1_000_000.0) { "Amount must be between PKR 0 and PKR 1,000,000." }
    if (cashReceivedFlag) {
      require(amountReceived > 0.0) { "Enter the amount received or turn off Payment Received." }
    }
    val safeMethod = when (paymentMethod.trim().lowercase()) {
      "easypaisa" -> "easypaisa"
      "jazzcash" -> "jazzcash"
      else -> "cash"
    }

    val docRef = db.collection(FirestoreCollections.CASH_COLLECTIONS).document(cleanRef)
    val existing = docRef.get().await()
    if (existing.exists()) {
      Result.success(CashCollectionWriteResult(referenceId = cleanRef, duplicateSkipped = true))
    } else {
      val payload = mapOf(
        "referenceId" to cleanRef,
        "riderId" to uid,
        "customerId" to customerId.trim(),
        "customerDisplayName" to customerDisplayName.trim().take(100),
        "deliveryId" to deliveryId?.trim()?.ifBlank { null },
        "collectionType" to collectionType.wireValue,
        "paymentMethod" to safeMethod,
        "transactionRef" to transactionRef?.trim()?.take(120)?.ifBlank { null },
        "cashReceivedFlag" to cashReceivedFlag,
        "amountReceived" to if (cashReceivedFlag) amountReceived else 0.0,
        "paymentDate" to paymentDate.trim().take(20),
        "note" to note?.trim()?.take(240)?.ifBlank { null },
        "status" to "submitted",
        "createdAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
      docRef.set(payload).await()
      Result.success(CashCollectionWriteResult(referenceId = cleanRef, duplicateSkipped = false))
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: FirebaseFirestoreException) {
    handleFirestoreError(e, OperationType.CREATE, "${FirestoreCollections.CASH_COLLECTIONS}/$referenceId")
    if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
      Result.failure(
        RiderRulesConstraintException(
          "Cash collection logging is currently unavailable. Please contact the plant owner.",
        ),
      )
    } else {
      Result.failure(e)
    }
  } catch (e: Exception) {
    Result.failure(e)
  }
}
