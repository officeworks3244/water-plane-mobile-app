package com.example.repositories

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.CustomerProfileDoc
import com.example.models.DigitalPaymentMethod
import com.example.models.FirestoreCollections
import com.example.models.LedgerEntryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.PaymentDoc
import com.example.models.PaymentSubmissionDoc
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

class PaymentRulesConstraintException(message: String) : IllegalStateException(message)

data class PaymentSubmissionResult(
  val referenceId: String,
  val duplicateSkipped: Boolean = false,
)

interface CustomerPaymentsRepository {
  fun observeCustomerProfile(uid: String): Flow<CustomerProfileDoc?>
  fun observeCustomerPayments(uid: String): Flow<List<PaymentDoc>>
  fun observeCustomerMonthlyBills(uid: String): Flow<List<MonthlyBillDoc>>
  fun observeCustomerLedgerEntries(uid: String): Flow<List<LedgerEntryDoc>>
  fun observeCustomerPaymentSubmissions(uid: String): Flow<List<PaymentSubmissionDoc>>

  suspend fun submitDigitalPayment(
    referenceId: String,
    method: DigitalPaymentMethod,
    transactionRef: String,
    amount: Double,
    paymentDate: String,
    billingMonth: String?,
    proofImageUrl: String?,
    note: String?,
  ): Result<PaymentSubmissionResult>
}

class FirestoreCustomerPaymentsRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
) : CustomerPaymentsRepository {

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Please sign in to view or submit payments.")

  override fun observeCustomerProfile(uid: String): Flow<CustomerProfileDoc?> = flow {
    emitAll(
      db.collection(FirestoreCollections.CUSTOMERS).document(uid)
        .snapshots()
        .map { it.toObject(CustomerProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { e -> handleStreamError(e, OperationType.GET, "${FirestoreCollections.CUSTOMERS}/$uid") },
    )
  }

  override fun observeCustomerPayments(uid: String): Flow<List<PaymentDoc>> = flow {
    emitAll(
      db.collection(FirestoreCollections.PAYMENTS)
        .whereEqualTo("customerId", uid)
        .snapshots()
        .map { it.toObjects(PaymentDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { e -> handleStreamError(e, OperationType.LIST, FirestoreCollections.PAYMENTS) },
    )
  }

  override fun observeCustomerMonthlyBills(uid: String): Flow<List<MonthlyBillDoc>> = flow {
    emitAll(
      db.collection(FirestoreCollections.MONTHLY_BILLS)
        .whereEqualTo("customerId", uid)
        .snapshots()
        .map { it.toObjects(MonthlyBillDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { e -> handleStreamError(e, OperationType.LIST, FirestoreCollections.MONTHLY_BILLS) },
    )
  }

  override fun observeCustomerLedgerEntries(uid: String): Flow<List<LedgerEntryDoc>> = flow {
    emitAll(
      db.collection(FirestoreCollections.LEDGER_ENTRIES)
        .whereEqualTo("customerId", uid)
        .snapshots()
        .map { it.toObjects(LedgerEntryDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { e -> handleStreamError(e, OperationType.LIST, FirestoreCollections.LEDGER_ENTRIES) },
    )
  }

  override fun observeCustomerPaymentSubmissions(uid: String): Flow<List<PaymentSubmissionDoc>> = flow {
    emitAll(
      db.collection(FirestoreCollections.PAYMENT_SUBMISSIONS)
        .whereEqualTo("customerId", uid)
        .snapshots()
        .map { it.toObjects(PaymentSubmissionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { e ->
          val fsErr = unwrapFirestoreError(e)
          if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            emit(emptyList())
          } else {
            handleStreamError(e, OperationType.LIST, FirestoreCollections.PAYMENT_SUBMISSIONS)
          }
        },
    )
  }

  override suspend fun submitDigitalPayment(
    referenceId: String,
    method: DigitalPaymentMethod,
    transactionRef: String,
    amount: Double,
    paymentDate: String,
    billingMonth: String?,
    proofImageUrl: String?,
    note: String?,
  ): Result<PaymentSubmissionResult> = try {
    val uid = requireUserId()
    val cleanRef = referenceId.trim()
    val cleanTxRef = transactionRef.trim().take(80)
    require(cleanRef.isNotEmpty() && cleanTxRef.isNotEmpty()) {
      "Transaction reference is required."
    }
    require(amount > 0.0 && amount <= 1_000_000.0) {
      "Enter a valid amount between PKR 1 and PKR 1,000,000."
    }

    val docRef = db.collection(FirestoreCollections.PAYMENT_SUBMISSIONS).document(cleanRef)
    val existing = docRef.get().await()
    if (existing.exists()) {
      Result.success(PaymentSubmissionResult(referenceId = cleanRef, duplicateSkipped = true))
    } else {
      val payload = mapOf(
        "referenceId" to cleanRef,
        "customerId" to uid,
        "method" to method.wireValue,
        "transactionRef" to cleanTxRef,
        "amount" to amount,
        "paymentDate" to paymentDate.trim().take(20),
        "billingMonth" to billingMonth?.trim()?.take(7)?.ifBlank { null },
        "proofImageUrl" to proofImageUrl?.trim()?.take(500)?.ifBlank { null },
        "note" to note?.trim()?.take(240)?.ifBlank { null },
        "status" to "pending_verification",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
      docRef.set(payload).await()
      Result.success(PaymentSubmissionResult(referenceId = cleanRef, duplicateSkipped = false))
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: FirebaseFirestoreException) {
    handleFirestoreError(e, OperationType.CREATE, "${FirestoreCollections.PAYMENT_SUBMISSIONS}/$referenceId")
    if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
      Result.failure(
        PaymentRulesConstraintException(
          "Digital payment submissions are currently unavailable. Please contact the plant office.",
        ),
      )
    } else {
      Result.failure(e)
    }
  } catch (e: Exception) {
    Result.failure(e)
  }

  private suspend fun <T> kotlinx.coroutines.flow.FlowCollector<T>.handleStreamError(
    error: Throwable,
    op: OperationType,
    path: String,
  ) {
    val fsErr = unwrapFirestoreError(error)
    if (fsErr == null && error is CancellationException) throw error
    if (fsErr != null) handleFirestoreError(fsErr, op, path)
    throw error
  }

  private fun unwrapFirestoreError(error: Throwable?): FirebaseFirestoreException? =
    generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
}
