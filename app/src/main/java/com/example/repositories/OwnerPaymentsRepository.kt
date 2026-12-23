package com.example.repositories

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.CashCollectionDoc
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryDoc
import com.example.models.FirestoreCollections
import com.example.models.MonthlyBillDoc
import com.example.models.PaymentSubmissionDoc
import com.example.models.RiderCashHandoverDoc
import com.example.models.RiderCashReconciliation
import com.example.models.generatePaymentReference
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

interface OwnerPaymentsRepository {
  fun observeAllCustomers(): Flow<List<CustomerProfileDoc>>
  fun observeAllDeliveries(): Flow<List<DeliveryDoc>>
  fun observeAllPaymentSubmissions(): Flow<List<PaymentSubmissionDoc>>
  fun observeAllCashCollections(): Flow<List<CashCollectionDoc>>
  fun observeAllMonthlyBills(): Flow<List<MonthlyBillDoc>>
  fun observeAllHandovers(): Flow<List<RiderCashHandoverDoc>>

  suspend fun updateCustomerBottleRate(customerId: String, newRate: Double): Result<Unit>

  suspend fun verifyDigitalPaymentSubmission(
    submission: PaymentSubmissionDoc,
    collectionType: String,
  ): Result<Unit>

  suspend fun rejectDigitalPaymentSubmission(
    submission: PaymentSubmissionDoc,
    reason: String,
  ): Result<Unit>

  suspend fun saveGeneratedMonthlyBill(
    bill: MonthlyBillDoc,
    advanceApplied: Double,
  ): Result<Unit>

  suspend fun recordRiderCashHandover(
    reconciliation: RiderCashReconciliation,
    ownerNote: String?,
  ): Result<Unit>
}

class FirestoreOwnerPaymentsRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth,
  private val onStreamLoaded: (String) -> Unit = {},
  private val onStreamError: (String, Throwable) -> Unit = { _, _ -> },
) : OwnerPaymentsRepository {

  private fun requireOwnerUid(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Owner authentication is required.")

  override fun observeAllCustomers(): Flow<List<CustomerProfileDoc>> = safeListFlow(FirestoreCollections.CUSTOMERS)
  override fun observeAllDeliveries(): Flow<List<DeliveryDoc>> = safeListFlow(FirestoreCollections.DELIVERIES)
  override fun observeAllPaymentSubmissions(): Flow<List<PaymentSubmissionDoc>> = safeListFlow(FirestoreCollections.PAYMENT_SUBMISSIONS)
  override fun observeAllCashCollections(): Flow<List<CashCollectionDoc>> = safeListFlow(FirestoreCollections.CASH_COLLECTIONS)
  override fun observeAllMonthlyBills(): Flow<List<MonthlyBillDoc>> = safeListFlow(FirestoreCollections.MONTHLY_BILLS)
  override fun observeAllHandovers(): Flow<List<RiderCashHandoverDoc>> = safeListFlow(FirestoreCollections.RIDER_CASH_HANDOVERS)

  private inline fun <reified T : Any> safeListFlow(collection: String): Flow<List<T>> = flow {
    emitAll(
      db.collection(collection)
        .snapshots()
        .map { snapshot ->
          val items = snapshot.toObjects(T::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          onStreamLoaded(collection)
          items
        }
        .catch { e ->
          val fsErr = generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
          if (fsErr == null && e is CancellationException) throw e
          val reported = fsErr ?: e
          handleFirestoreError(reported, OperationType.LIST, collection)
          onStreamError(collection, reported)
          emit(emptyList())
        },
    )
  }

  override suspend fun updateCustomerBottleRate(customerId: String, newRate: Double): Result<Unit> = try {
    requireOwnerUid()
    require(customerId.isNotBlank()) { "Customer ID is required." }
    require(newRate in 0.0..10_000.0) { "Bottle rate must be between PKR 0 and PKR 10,000." }
    db.collection(FirestoreCollections.CUSTOMERS).document(customerId)
      .update(
        mapOf(
          "bottleRate" to newRate,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.UPDATE, "${FirestoreCollections.CUSTOMERS}/$customerId")
    Result.failure(e)
  }

  override suspend fun verifyDigitalPaymentSubmission(
    submission: PaymentSubmissionDoc,
    collectionType: String,
  ): Result<Unit> = try {
    val ownerUid = requireOwnerUid()
    val refId = submission.referenceId.ifBlank { submission.id }
    val subRef = db.collection(FirestoreCollections.PAYMENT_SUBMISSIONS).document(refId)
    val payRef = db.collection(FirestoreCollections.PAYMENTS).document("pay_$refId")
    val ledgerRef = db.collection(FirestoreCollections.LEDGER_ENTRIES).document("led_$refId")

    db.runTransaction { tx ->
      val subSnap = tx.get(subRef)
      val currentStatus = subSnap.getString("status").orEmpty()
      if (currentStatus != "pending_verification") {
        throw IllegalStateException("This payment submission has already been reviewed ($currentStatus).")
      }
      if (tx.get(payRef).exists() || tx.get(ledgerRef).exists()) {
        throw IllegalStateException("A verified payment record already exists for reference $refId.")
      }

      tx.set(
        payRef,
        mapOf(
          "customerId" to submission.customerId,
          "amount" to submission.amount,
          "method" to submission.method,
          "reference" to submission.transactionRef,
          "referenceId" to refId,
          "collectionType" to collectionType,
          "billingMonth" to submission.billingMonth,
          "paymentDate" to submission.paymentDate,
          "proofImageUrl" to submission.proofImageUrl,
          "verifiedBy" to ownerUid,
          "verifiedAt" to FieldValue.serverTimestamp(),
          "status" to "verified",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null },
      )
      tx.set(
        ledgerRef,
        mapOf(
          "customerId" to submission.customerId,
          "entryType" to "verified_payment",
          "amount" to submission.amount,
          "description" to "Verified ${submission.method.replaceFirstChar { it.uppercase() }} payment (${submission.transactionRef})",
          "referenceId" to refId,
          "status" to "verified",
          "createdBy" to ownerUid,
          "billingMonth" to submission.billingMonth,
          "paymentMethod" to submission.method,
          "createdAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null },
      )
      tx.update(
        subRef,
        mapOf(
          "status" to "verified",
          "reviewedBy" to ownerUid,
          "reviewedAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
    }.await()
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.WRITE, "${FirestoreCollections.PAYMENT_SUBMISSIONS}/${submission.id}")
    Result.failure(e)
  }

  override suspend fun rejectDigitalPaymentSubmission(
    submission: PaymentSubmissionDoc,
    reason: String,
  ): Result<Unit> = try {
    val ownerUid = requireOwnerUid()
    val cleanReason = reason.trim().take(240).ifBlank { "Transaction could not be verified." }
    val refId = submission.referenceId.ifBlank { submission.id }
    val subRef = db.collection(FirestoreCollections.PAYMENT_SUBMISSIONS).document(refId)
    db.runTransaction { tx ->
      val currentStatus = tx.get(subRef).getString("status").orEmpty()
      if (currentStatus != "pending_verification") {
        throw IllegalStateException("This submission has already been reviewed ($currentStatus).")
      }
      tx.update(
        subRef,
        mapOf(
          "status" to "rejected",
          "reviewedBy" to ownerUid,
          "reviewedAt" to FieldValue.serverTimestamp(),
          "rejectionReason" to cleanReason,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
    }.await()
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.UPDATE, "${FirestoreCollections.PAYMENT_SUBMISSIONS}/${submission.id}")
    Result.failure(e)
  }

  override suspend fun saveGeneratedMonthlyBill(
    bill: MonthlyBillDoc,
    advanceApplied: Double,
  ): Result<Unit> = try {
    val ownerUid = requireOwnerUid()
    val billRef = db.collection(FirestoreCollections.MONTHLY_BILLS).document(bill.id)
    val ledgerRef = db.collection(FirestoreCollections.LEDGER_ENTRIES).document("bill_${bill.id}")
    val advLedgerRef = db.collection(FirestoreCollections.LEDGER_ENTRIES).document("adv_${bill.id}")

    db.runTransaction { tx ->
      if (tx.get(billRef).exists()) {
        throw IllegalStateException("Monthly bill for ${bill.billingMonth} already exists for this customer.")
      }
      tx.set(
        billRef,
        mapOf(
          "customerId" to bill.customerId,
          "billingMonth" to bill.billingMonth,
          "totalBottles" to bill.totalBottles,
          "appliedRate" to bill.appliedRate,
          "totalAmount" to bill.totalAmount,
          "paidAmount" to bill.paidAmount,
          "advanceAdjusted" to bill.advanceAdjusted,
          "remainingAmount" to bill.remainingAmount,
          "billReferenceId" to bill.id,
          "dueDate" to bill.dueDate,
          "status" to bill.status,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null },
      )
      tx.set(
        ledgerRef,
        mapOf(
          "customerId" to bill.customerId,
          "entryType" to "monthly_bill",
          "amount" to bill.totalAmount,
          "description" to "Monthly bill ${bill.billingMonth} (${bill.totalBottles} × PKR ${bill.appliedRate})",
          "referenceId" to bill.id,
          "status" to "posted",
          "createdBy" to ownerUid,
          "billingMonth" to bill.billingMonth,
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      if (advanceApplied > 0.0) {
        tx.set(
          advLedgerRef,
          mapOf(
            "customerId" to bill.customerId,
            "entryType" to "advance_adjustment",
            "amount" to advanceApplied,
            "description" to "Advance balance applied to ${bill.billingMonth} bill",
            "referenceId" to "adv_${bill.id}",
            "status" to "posted",
            "createdBy" to ownerUid,
            "billingMonth" to bill.billingMonth,
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
    }.await()
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.WRITE, "${FirestoreCollections.MONTHLY_BILLS}/${bill.id}")
    Result.failure(e)
  }

  override suspend fun recordRiderCashHandover(
    reconciliation: RiderCashReconciliation,
    ownerNote: String?,
  ): Result<Unit> = try {
    val ownerUid = requireOwnerUid()
    val refId = generatePaymentReference("ho", "${reconciliation.riderId}_${reconciliation.handoverDate}")
    val handoverRef = db.collection(FirestoreCollections.RIDER_CASH_HANDOVERS).document(refId)
    val finalStatus = if (reconciliation.isBalanced) "verified" else "discrepancy"

    db.runTransaction { tx ->
      tx.set(
        handoverRef,
        mapOf(
          "referenceId" to refId,
          "riderId" to reconciliation.riderId,
          "handoverDate" to reconciliation.handoverDate,
          "dailySaleCashExpected" to reconciliation.dailySaleCash,
          "monthlyBillCashExpected" to reconciliation.monthlyBillCash,
          "totalExpected" to reconciliation.totalExpected,
          "actualCashHandedOver" to reconciliation.actualCashHandedOver,
          "differenceAmount" to reconciliation.differenceAmount,
          "status" to finalStatus,
          "verifiedBy" to ownerUid,
          "verifiedAt" to FieldValue.serverTimestamp(),
          "ownerNote" to ownerNote?.trim()?.take(240)?.ifBlank { null },
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null },
      )
    }.await()
    Result.success(Unit)
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.CREATE, FirestoreCollections.RIDER_CASH_HANDOVERS)
    Result.failure(e)
  }
}
