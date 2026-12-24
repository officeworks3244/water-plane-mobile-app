package com.example.models

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

enum class DigitalPaymentMethod(val wireValue: String, val label: String) {
  EASYPAISA("easypaisa", "Easypaisa"),
  JAZZCASH("jazzcash", "JazzCash");

  companion object {
    fun fromWire(raw: String?): DigitalPaymentMethod =
      entries.firstOrNull { it.wireValue == raw?.trim()?.lowercase() } ?: EASYPAISA
  }
}

enum class CashCollectionType(val wireValue: String, val label: String) {
  DAILY_SALE("daily_sale", "Daily Bottle Sale"),
  MONTHLY_BILL("monthly_bill", "Monthly Bill Payment");

  companion object {
    fun fromWire(raw: String?): CashCollectionType =
      if (raw?.trim()?.lowercase() == "monthly_bill") MONTHLY_BILL else DAILY_SALE
  }
}

enum class PaymentStatusLabel(val label: String) {
  PENDING_VERIFICATION("Pending Verification"),
  VERIFIED("Verified"),
  RECORDED("Recorded"),
  REJECTED("Rejected"),
  VOIDED("Voided"),
  SUBMITTED("Submitted"),
  FLAGGED("Flagged"),
  DRAFT("Draft"),
  ISSUED("Issued"),
  PAID("Paid"),
  OVERDUE("Overdue"),
  POSTED("Posted"),
  REVERSED("Reversed");

  companion object {
    fun fromWire(raw: String?): PaymentStatusLabel = when (raw?.trim()?.lowercase()) {
      "pending_verification", "pending_review" -> PENDING_VERIFICATION
      "verified" -> VERIFIED
      "recorded" -> RECORDED
      "rejected" -> REJECTED
      "voided" -> VOIDED
      "submitted" -> SUBMITTED
      "flagged", "discrepancy" -> FLAGGED
      "draft" -> DRAFT
      "issued" -> ISSUED
      "paid" -> PAID
      "overdue" -> OVERDUE
      "reversed" -> REVERSED
      else -> POSTED
    }
  }
}

data class CustomerFinancialSummary(
  val outstandingBalance: Double = 0.0,
  val advanceBalance: Double = 0.0,
  val totalCharges: Double = 0.0,
  val totalVerifiedPayments: Double = 0.0,
  val totalCredits: Double = 0.0,
  val pendingSubmissionAmount: Double = 0.0,
  val pendingSubmissionCount: Int = 0,
) {
  val netBalance: Double
    get() = roundMoney(outstandingBalance - advanceBalance)
}

sealed interface MonthlyBillGenerationResult {
  data class Success(val bill: MonthlyBillDoc, val newAdvanceRemaining: Double) : MonthlyBillGenerationResult
  data class DuplicateBill(val billingMonth: String) : MonthlyBillGenerationResult
  data object MissingCustomerRate : MonthlyBillGenerationResult
  data object NoCompletedDeliveries : MonthlyBillGenerationResult
  data class InvalidBillingMonth(val billingMonth: String) : MonthlyBillGenerationResult
}

data class RiderCashReconciliation(
  val riderId: String,
  val handoverDate: String,
  val dailySaleCash: Double = 0.0,
  val monthlyBillCash: Double = 0.0,
  val totalExpected: Double = 0.0,
  val actualCashHandedOver: Double = 0.0,
  val differenceAmount: Double = 0.0,
  val customerCollections: List<CashCollectionDoc> = emptyList(),
) {
  val hasShortage: Boolean get() = differenceAmount < -0.005
  val hasSurplus: Boolean get() = differenceAmount > 0.005
  val isBalanced: Boolean get() = abs(differenceAmount) <= 0.005
}

fun roundMoney(amount: Double): Double = (amount * 100.0).roundToLong() / 100.0

fun formatPkr(amount: Double): String {
  val safe = roundMoney(amount)
  val pattern = if (abs(safe - safe.roundToLong().toDouble()) < 0.005) "#,##0" else "#,##0.00"
  val formatted = DecimalFormat(pattern).format(abs(safe))
  return if (safe < -0.005) "-PKR $formatted" else "PKR $formatted"
}

data class MonthlyBillingTotals(
  val billingMonth: String,
  val billCount: Int = 0,
  val paidCount: Int = 0,
  val unpaidCount: Int = 0,
  val totalBottles: Long = 0L,
  val totalCharges: Double = 0.0,
  val totalFinalPayable: Double = 0.0,
  val totalCollected: Double = 0.0,
  val totalRemaining: Double = 0.0,
)

data class MonthlyBillingBatchResult(
  val billingMonth: String,
  val generatedCount: Int = 0,
  val skippedDuplicateCount: Int = 0,
  val skippedNoRateCount: Int = 0,
  val skippedNoDeliveriesCount: Int = 0,
  val failedCount: Int = 0,
)

fun currentYearMonth(millis: Long = System.currentTimeMillis()): String =
  SimpleDateFormat("yyyy-MM", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("Asia/Karachi")
  }.format(Date(millis))

fun previousYearMonthKarachi(millis: Long = System.currentTimeMillis()): String {
  val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Karachi")).apply {
    timeInMillis = millis
    set(Calendar.DAY_OF_MONTH, 1)
    add(Calendar.MONTH, -1)
  }
  return SimpleDateFormat("yyyy-MM", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("Asia/Karachi")
  }.format(cal.time)
}

fun defaultBillDueDate(billingMonth: String): String {
  val clean = billingMonth.trim()
  if (!clean.matches(Regex("^\\d{4}-\\d{2}$"))) return ""
  var year = clean.substring(0, 4).toInt()
  var month = clean.substring(5, 7).toInt() + 1
  if (month > 12) {
    year += 1
    month = 1
  }
  return "%04d-%02d-10".format(Locale.US, year, month)
}

fun generatePaymentReference(
  prefix: String,
  subjectId: String,
  salt: Long = System.currentTimeMillis(),
): String {
  val cleanPrefix = prefix.replace(Regex("[^a-zA-Z0-9]"), "").lowercase().ifBlank { "tx" }
  val cleanSubject = subjectId.replace(Regex("[^a-zA-Z0-9]"), "").take(10).ifBlank { "ref" }
  return "${cleanPrefix}_${cleanSubject}_${salt}"
}

fun monthlyBillDocId(customerId: String, billingMonth: String): String {
  val cleanCust = customerId.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(80)
  val cleanMonth = billingMonth.replace(Regex("[^0-9\\-]"), "").take(7)
  return "${cleanCust}_${cleanMonth}"
}

object PaymentCalculator {

  fun computeDeliveryAmount(deliveredBottles: Long, customerRate: Double): Double {
    if (deliveredBottles <= 0L || customerRate <= 0.0) return 0.0
    return roundMoney(deliveredBottles.toDouble() * customerRate)
  }

  /**
   * Computes customer outstanding & advance balances strictly from authoritative ledger entries
   * and pending manual submissions. Pending or rejected entries never reduce outstanding dues.
   */
  fun computeCustomerBalance(
    ledgerEntries: List<LedgerEntryDoc>,
    submissions: List<PaymentSubmissionDoc> = emptyList(),
  ): CustomerFinancialSummary {
    val distinctEntries = ledgerEntries.distinctBy { it.referenceId?.takeIf { ref -> ref.isNotBlank() } ?: it.id }
    var charges = 0.0
    var payments = 0.0
    var credits = 0.0

    for (entry in distinctEntries) {
      val status = entry.status.trim().lowercase()
      if (status == "pending_verification" || status == "rejected" || status == "reversed") continue
      val amt = entry.amount
      when (entry.entryType.trim().lowercase()) {
        "charge", "daily_sale", "monthly_bill" -> if (amt > 0.0) charges += amt
        "payment", "verified_payment" -> if (amt > 0.0) payments += amt
        "credit", "refund", "advance_adjustment" -> if (amt > 0.0) credits += amt
        "adjustment", "correction" -> {
          if (amt >= 0.0) charges += amt else credits += abs(amt)
        }
      }
    }

    val net = roundMoney(charges - payments - credits)
    val outstanding = if (net > 0.0) net else 0.0
    val advance = if (net < 0.0) abs(net) else 0.0

    val pendingSubs = submissions
      .distinctBy { it.referenceId.ifBlank { it.id } }
      .filter { it.status.trim().lowercase() == "pending_verification" }

    return CustomerFinancialSummary(
      outstandingBalance = outstanding,
      advanceBalance = advance,
      totalCharges = roundMoney(charges),
      totalVerifiedPayments = roundMoney(payments),
      totalCredits = roundMoney(credits),
      pendingSubmissionAmount = roundMoney(pendingSubs.sumOf { it.amount.coerceAtLeast(0.0) }),
      pendingSubmissionCount = pendingSubs.size,
    )
  }

  /**
   * Generates a duplicate-safe monthly bill strictly from completed deliveries
   * (`delivered` or `partially_delivered`) using the owner-configured customer bottle rate.
   */
  fun generateMonthlyBill(
    customerId: String,
    customerRate: Double,
    billingMonth: String,
    deliveries: List<DeliveryDoc>,
    existingBills: List<MonthlyBillDoc>,
    verifiedPaymentsForMonth: Double = 0.0,
    availableAdvance: Double = 0.0,
    dueDate: String? = null,
    customerName: String? = null,
    previousOutstandingBalance: Double = 0.0,
    adjustmentsAmount: Double = 0.0,
    generationSource: String = "manual",
  ): MonthlyBillGenerationResult {
    val cleanMonth = billingMonth.trim()
    if (!cleanMonth.matches(Regex("^\\d{4}-\\d{2}$"))) {
      return MonthlyBillGenerationResult.InvalidBillingMonth(cleanMonth)
    }
    if (customerRate <= 0.0) {
      return MonthlyBillGenerationResult.MissingCustomerRate
    }
    val billId = monthlyBillDocId(customerId, cleanMonth)
    val duplicateExists = existingBills.any {
      (it.customerId == customerId && it.billingMonth == cleanMonth) || it.id == billId
    }
    if (duplicateExists) {
      return MonthlyBillGenerationResult.DuplicateBill(cleanMonth)
    }

    val monthDeliveries = deliveries.filter { del ->
      if (del.customerId != customerId) return@filter false
      val status = del.status.trim().lowercase()
      if (status != "delivered" && status != "partially_delivered") return@filter false
      val dateStr = del.deliveryDate?.takeIf { it.isNotBlank() }
        ?: del.deliveredAt?.toDate()?.time?.let { formatDateOnly(it) }
        ?: del.createdAt?.toDate()?.time?.let { formatDateOnly(it) }
      dateStr?.startsWith(cleanMonth) == true
    }

    val totalBottles = monthDeliveries.sumOf { it.bottlesDelivered.coerceAtLeast(0L) }
    val safePrevBalance = roundMoney(previousOutstandingBalance.coerceAtLeast(0.0))
    if (totalBottles <= 0L && safePrevBalance <= 0.005) {
      return MonthlyBillGenerationResult.NoCompletedDeliveries
    }

    val totalAmount = computeDeliveryAmount(totalBottles, customerRate)
    val safeAdjustments = roundMoney(adjustmentsAmount)
    val finalPayable = roundMoney((totalAmount + safePrevBalance + safeAdjustments).coerceAtLeast(0.0))
    val safePaid = roundMoney(verifiedPaymentsForMonth.coerceAtLeast(0.0))
    val afterPaid = (finalPayable - safePaid).coerceAtLeast(0.0)
    val advanceApplied = minOf(availableAdvance.coerceAtLeast(0.0), afterPaid)
    val remaining = roundMoney((afterPaid - advanceApplied).coerceAtLeast(0.0))
    val newAdvance = roundMoney((availableAdvance.coerceAtLeast(0.0) - advanceApplied).coerceAtLeast(0.0))
    val status = if (remaining <= 0.005) "paid" else "issued"

    return MonthlyBillGenerationResult.Success(
      bill = MonthlyBillDoc(
        id = billId,
        customerId = customerId,
        customerName = customerName?.trim()?.ifBlank { null },
        billingMonth = cleanMonth,
        totalBottles = totalBottles,
        appliedRate = roundMoney(customerRate),
        totalAmount = totalAmount,
        previousOutstandingBalance = safePrevBalance,
        verifiedPaymentsAmount = safePaid,
        paidAmount = safePaid,
        adjustmentsAmount = safeAdjustments,
        advanceAdjusted = roundMoney(advanceApplied),
        finalPayableAmount = finalPayable,
        remainingAmount = remaining,
        billReferenceId = billId,
        dueDate = dueDate ?: defaultBillDueDate(cleanMonth),
        generationSource = generationSource,
        status = status,
      ),
      newAdvanceRemaining = newAdvance,
    )
  }

  /**
   * Computes accurate monthly billing totals strictly from persisted bills.
   */
  fun computeMonthlyTotals(
    bills: List<MonthlyBillDoc>,
    billingMonth: String? = null,
  ): MonthlyBillingTotals {
    val cleanMonth = billingMonth?.trim().orEmpty()
    val filtered = if (cleanMonth.isBlank()) bills else bills.filter { it.billingMonth == cleanMonth }
    return MonthlyBillingTotals(
      billingMonth = cleanMonth.ifBlank { "All" },
      billCount = filtered.size,
      paidCount = filtered.count { it.status.equals("paid", ignoreCase = true) },
      unpaidCount = filtered.count { !it.status.equals("paid", ignoreCase = true) },
      totalBottles = filtered.sumOf { it.totalBottles.coerceAtLeast(0L) },
      totalCharges = roundMoney(filtered.sumOf { it.totalAmount.coerceAtLeast(0.0) }),
      totalFinalPayable = roundMoney(filtered.sumOf { it.effectiveFinalPayable }),
      totalCollected = roundMoney(filtered.sumOf { it.paidAmount.coerceAtLeast(0.0) }),
      totalRemaining = roundMoney(filtered.sumOf { it.remainingAmount.coerceAtLeast(0.0) }),
    )
  }

  /**
   * Reconciles a rider's end-of-day cash handover keeping daily bottle-sale collections
   * strictly separate from monthly bill collections.
   */
  fun reconcileRiderHandover(
    riderId: String,
    handoverDate: String,
    collections: List<CashCollectionDoc>,
    actualCashHandedOver: Double,
  ): RiderCashReconciliation {
    val relevant = collections
      .distinctBy { it.referenceId.ifBlank { it.id } }
      .filter { it.riderId == riderId && it.paymentDate == handoverDate && it.cashReceivedFlag }

    val dailySaleCash = roundMoney(
      relevant.filter { it.collectionType == "daily_sale" }
        .sumOf { it.amountReceived.coerceAtLeast(0.0) },
    )
    val monthlyBillCash = roundMoney(
      relevant.filter { it.collectionType == "monthly_bill" }
        .sumOf { it.amountReceived.coerceAtLeast(0.0) },
    )
    val totalExpected = roundMoney(dailySaleCash + monthlyBillCash)
    val safeActual = roundMoney(actualCashHandedOver.coerceAtLeast(0.0))
    val diff = roundMoney(safeActual - totalExpected)

    return RiderCashReconciliation(
      riderId = riderId,
      handoverDate = handoverDate,
      dailySaleCash = dailySaleCash,
      monthlyBillCash = monthlyBillCash,
      totalExpected = totalExpected,
      actualCashHandedOver = safeActual,
      differenceAmount = diff,
      customerCollections = relevant,
    )
  }

  fun isDuplicateDigitalSubmission(
    existing: List<PaymentSubmissionDoc>,
    method: DigitalPaymentMethod,
    transactionRef: String,
    referenceId: String,
  ): Boolean {
    val cleanTxRef = transactionRef.trim().lowercase()
    return existing.any {
      it.referenceId == referenceId ||
        it.id == referenceId ||
        (cleanTxRef.isNotEmpty() &&
          it.method.trim().lowercase() == method.wireValue &&
          it.transactionRef.trim().lowercase() == cleanTxRef &&
          it.status.trim().lowercase() != "rejected")
    }
  }
}
