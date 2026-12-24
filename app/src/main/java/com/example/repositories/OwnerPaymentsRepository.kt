package com.example.repositories

import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.models.BillingRunDoc
import com.example.models.CashCollectionDoc
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryDoc
import com.example.models.FirestoreCollections
import com.example.models.LedgerEntryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.MonthlyBillGenerationResult
import com.example.models.MonthlyBillingBatchResult
import com.example.models.PaymentCalculator
import com.example.models.PaymentDoc
import com.example.models.PaymentSubmissionDoc
import com.example.models.RiderCashHandoverDoc
import com.example.models.RiderCashReconciliation
import com.example.models.generatePaymentReference
import com.example.models.monthlyBillDocId
import com.example.models.roundMoney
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
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

interface OwnerPaymentsRepository {
  fun observeAllCustomers(): Flow<List<CustomerProfileDoc>>
  fun observeAllDeliveries(): Flow<List<DeliveryDoc>>
  fun observeAllPaymentSubmissions(): Flow<List<PaymentSubmissionDoc>>
  fun observeAllCashCollections(): Flow<List<CashCollectionDoc>>
  fun observeAllMonthlyBills(): Flow<List<MonthlyBillDoc>>
  fun observeAllHandovers(): Flow<List<RiderCashHandoverDoc>>
  fun observeBillingRuns(): Flow<List<BillingRunDoc>> = emptyFlow()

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

  suspend fun generateMonthlyBillsBatch(
    billingMonth: String,
    customers: List<CustomerProfileDoc>,
    deliveries: List<DeliveryDoc>,
    existingBills: List<MonthlyBillDoc>,
    payments: List<PaymentDoc> = emptyList(),
    ledgerEntries: List<LedgerEntryDoc> = emptyList(),
  ): Result<MonthlyBillingBatchResult> = Result.success(MonthlyBillingBatchResult(billingMonth = billingMonth))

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
  override fun observeBillingRuns(): Flow<List<BillingRunDoc>> = safeListFlow(FirestoreCollections.BILLING_RUNS)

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
      val finalPayable = bill.effectiveFinalPayable
      tx.set(
        billRef,
        mapOf(
          "customerId" to bill.customerId,
          "customerName" to bill.customerName,
          "billingMonth" to bill.billingMonth,
          "totalBottles" to bill.totalBottles,
          "appliedRate" to bill.appliedRate,
          "totalAmount" to bill.totalAmount,
          "previousOutstandingBalance" to bill.previousOutstandingBalance,
          "verifiedPaymentsAmount" to bill.verifiedPaymentsAmount,
          "paidAmount" to bill.paidAmount,
          "adjustmentsAmount" to bill.adjustmentsAmount,
          "advanceAdjusted" to bill.advanceAdjusted,
          "finalPayableAmount" to finalPayable,
          "remainingAmount" to bill.remainingAmount,
          "billReferenceId" to bill.id,
          "dueDate" to bill.dueDate,
          "generationSource" to bill.generationSource,
          "status" to bill.status,
          "generatedAt" to FieldValue.serverTimestamp(),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null },
      )
      if (bill.totalAmount > 0.0) {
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
      }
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

  override suspend fun generateMonthlyBillsBatch(
    billingMonth: String,
    customers: List<CustomerProfileDoc>,
    deliveries: List<DeliveryDoc>,
    existingBills: List<MonthlyBillDoc>,
    payments: List<PaymentDoc>,
    ledgerEntries: List<LedgerEntryDoc>,
  ): Result<MonthlyBillingBatchResult> = try {
    requireOwnerUid()
    val cleanMonth = billingMonth.trim()
    require(cleanMonth.matches(Regex("^\\d{4}-\\d{2}$"))) { "Use YYYY-MM billing month format." }

    val verifiedMethods = setOf("cash", "easypaisa", "jazzcash", "bank_transfer", "online")
    val verifiedStatuses = setOf("verified", "recorded")
    val ignoredLedgerStatuses = setOf("pending_verification", "rejected", "reversed")

    var generated = 0
    var skippedDup = 0
    var skippedRate = 0
    var skippedDel = 0
    var failed = 0

    val monthlyCustomers = customers.filter {
      it.accountStatus.equals("active", ignoreCase = true) &&
        it.paymentPlan.equals("monthly", ignoreCase = true)
    }

    for (customer in monthlyCustomers) {
      val billId = monthlyBillDocId(customer.uid, cleanMonth)
      val verifiedPaid = payments
        .filter { p ->
          p.customerId == customer.uid &&
            p.status.trim().lowercase() in verifiedStatuses &&
            p.method.trim().lowercase() in verifiedMethods &&
            (p.billingMonth?.takeIf { it.isNotBlank() } ?: p.paymentDate?.take(7)) == cleanMonth
        }
        .distinctBy { it.referenceId?.takeIf { r -> r.isNotBlank() } ?: it.id }
        .sumOf { it.amount.coerceAtLeast(0.0) }

      val custLedger = ledgerEntries
        .filter { entry ->
          entry.customerId == customer.uid &&
            entry.status.trim().lowercase() !in ignoredLedgerStatuses &&
            entry.id != "bill_$billId" &&
            entry.id != "adv_$billId" &&
            entry.referenceId != billId &&
            entry.referenceId != "adv_$billId"
        }
        .distinctBy { it.referenceId?.takeIf { r -> r.isNotBlank() } ?: it.id }

      var priorNet = 0.0
      var adjustments = 0.0
      for (entry in custLedger) {
        val m = entry.billingMonth?.takeIf { it.length >= 7 }?.take(7)
          ?: entry.createdAt?.toDate()?.let { com.example.models.formatDateOnly(it.time).take(7) }
        val t = entry.entryType.trim().lowercase()
        if (m != null && m < cleanMonth) {
          when (t) {
            "charge", "daily_sale", "monthly_bill" -> if (entry.amount > 0.0) priorNet += entry.amount
            "payment", "verified_payment", "credit", "refund", "advance_adjustment" -> if (entry.amount > 0.0) priorNet -= entry.amount
            "adjustment", "correction" -> priorNet += entry.amount
          }
        } else if (m == cleanMonth) {
          when (t) {
            "credit", "refund" -> if (entry.amount > 0.0) adjustments -= entry.amount
            "adjustment", "correction" -> adjustments += entry.amount
          }
        }
      }

      val prevOutstanding = if (priorNet > 0.0) roundMoney(priorNet) else 0.0
      val availableAdvance = if (priorNet < 0.0) roundMoney(abs(priorNet)) else 0.0

      when (
        val calc = PaymentCalculator.generateMonthlyBill(
          customerId = customer.uid,
          customerName = customer.fullName.ifBlank { customer.email },
          customerRate = customer.bottleRate,
          billingMonth = cleanMonth,
          deliveries = deliveries,
          existingBills = existingBills,
          verifiedPaymentsForMonth = verifiedPaid,
          availableAdvance = availableAdvance,
          previousOutstandingBalance = prevOutstanding,
          adjustmentsAmount = adjustments,
          generationSource = "manual_retry",
        )
      ) {
        is MonthlyBillGenerationResult.DuplicateBill -> skippedDup += 1
        is MonthlyBillGenerationResult.MissingCustomerRate -> skippedRate += 1
        is MonthlyBillGenerationResult.NoCompletedDeliveries -> skippedDel += 1
        is MonthlyBillGenerationResult.InvalidBillingMonth -> failed += 1
        is MonthlyBillGenerationResult.Success -> {
          val saveRes = saveGeneratedMonthlyBill(calc.bill, calc.bill.advanceAdjusted)
          if (saveRes.isSuccess) {
            generated += 1
          } else {
            val msg = saveRes.exceptionOrNull()?.message.orEmpty()
            if (msg.contains("already exists", ignoreCase = true)) {
              skippedDup += 1
            } else {
              failed += 1
            }
          }
        }
      }
    }

    Result.success(
      MonthlyBillingBatchResult(
        billingMonth = cleanMonth,
        generatedCount = generated,
        skippedDuplicateCount = skippedDup,
        skippedNoRateCount = skippedRate,
        skippedNoDeliveriesCount = skippedDel,
        failedCount = failed,
      ),
    )
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    handleFirestoreError(e, OperationType.WRITE, FirestoreCollections.MONTHLY_BILLS)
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
