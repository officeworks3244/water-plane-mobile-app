package com.example.models

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Firestore collection name constants shared 1:1 with firebase-blueprint.json and firestore.rules.
 */
object FirestoreCollections {
  const val USERS = "users"
  const val CUSTOMERS = "customers"
  const val RIDERS = "riders"
  const val ORDERS = "orders"
  const val DELIVERIES = "deliveries"
  const val PAYMENTS = "payments"
  const val BOTTLE_BALANCES = "bottleBalances"
  const val COMPLAINTS = "complaints"
  const val URGENT_REQUESTS = "urgentRequests"
  const val NOTIFICATIONS = "notifications"
  const val BRANCHES = "branches"
  const val DAILY_STOCK_RECORDS = "dailyStockRecords"
  const val MONTHLY_BILLS = "monthlyBills"
  const val BILLING_RUNS = "billingRuns"
  const val LEDGER_ENTRIES = "ledgerEntries"
  const val BOTTLE_EXCHANGE_TRANSACTIONS = "bottleExchangeTransactions"
  const val PAYMENT_SUBMISSIONS = "paymentSubmissions"
  const val CASH_COLLECTIONS = "cashCollections"
  const val RIDER_CASH_HANDOVERS = "riderCashHandovers"
  const val ADMINS = "admins"
  const val RIDER_DUTY_RECORDS = "riderDutyRecords"
  const val RIDER_LOCATIONS = "riderLocations"
  const val ADMIN_PERMISSIONS = "adminPermissions"
  const val CUSTOMER_RIDER_ASSIGNMENTS = "customerRiderAssignments"
  const val RIDER_LOGIN_LOOKUP = "riderLoginLookup"
  const val PLANT_SETTINGS = "plantSettings"
  const val AUDIT_LOGS = "auditLogs"
}

enum class AccountRole(val wireValue: String) {
  CUSTOMER("customer"),
  RIDER("rider"),
  OWNER("owner"),
  ADMIN("admin");

  companion object {
    fun fromWire(raw: String?): AccountRole = when (raw?.lowercase()?.trim()) {
      "owner" -> OWNER
      "admin" -> ADMIN
      "rider" -> RIDER
      else -> CUSTOMER
    }
  }
}

@Keep
@IgnoreExtraProperties
data class UserDocument(
  val uid: String = "",
  val fullName: String = "",
  val email: String = "",
  val role: String = "customer",
  val accountStatus: String = "active",
  val profileImageUrl: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminProfileDoc(
  val uid: String = "",
  val fullName: String = "",
  val email: String = "",
  val role: String = "admin", // owner or admin
  val accountStatus: String = "active", // active or inactive
  val permissions: Map<String, Boolean> = emptyMap(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CustomerProfileDoc(
  val uid: String = "",
  val fullName: String = "",
  val email: String = "",
  val phone: String? = null,
  val address: String? = null,
  val area: String? = null,
  val landmark: String? = null,
  val assignedRiderId: String? = null,
  val dailyBottleQuantity: Long = 1L,
  val recurringEnabled: Boolean = true,
  val preferredTimeSlot: String? = "09:00 AM – 11:00 AM",
  val defaultDeliveryInstructions: String? = null,
  val defaultLatitude: Double? = null,
  val defaultLongitude: Double? = null,
  val paymentPlan: String = "monthly",
  val bottleRate: Double = 0.0, // Owner-controlled
  val accountStatus: String = "active",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RiderProfileDoc(
  val uid: String = "",
  val fullName: String = "",
  val email: String = "",
  val phone: String? = null,
  val profileImageUrl: String? = null,
  val assignedArea: String = "",
  val accountStatus: String = "active",
  val dutyStatus: String = "off_duty",
  val dutyStartTime: Timestamp? = null,
  val dutyEndTime: Timestamp? = null,
  val loadedFullBottles: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class OrderDoc(
  @DocumentId val id: String = "",
  val customerId: String = "",
  val riderId: String? = null,
  val branchId: String? = null,
  val bottleQuantity: Long = 1L,
  val timeSlot: String = "",
  val notes: String? = null,
  // Sanitized non-PII delivery snapshot (strictly NO phone, email, bottleRate, or balance)
  val customerDisplayName: String? = null,
  val deliveryAddress: String? = null,
  val deliveryArea: String? = null,
  val deliveryLandmark: String? = null,
  val deliveryLatitude: Double? = null,
  val deliveryLongitude: Double? = null,
  val deliveryDate: String? = null,
  val previousDeliveryNote: String? = null,
  val status: String = "pending",
  val plantStatusAtOrder: String? = null, // "open" | "closed"
  val expectedOpenAt: Timestamp? = null,
  val expectedDeliveryAt: Timestamp? = null,
  val deliveryWindowMinutes: Long? = null,
  val nextOpenTimeLabel: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PlantSettingsDoc(
  val isEnabled: Boolean = true,
  val openTime: String = "",
  val closeTime: String = "",
  val timezone: String = PlantTimingPolicy.PLANT_TIMEZONE_ID,
  val plantName: String = "The Mineral Water Shop",
  val defaultBottleRate: Double = 0.0,
  val lowStockThreshold: Long = 20L,
  val deliveryWindowMinutes: Long = 60L,
  val easypaisaNumber: String = "",
  val easypaisaTitle: String = "",
  val jazzcashNumber: String = "",
  val jazzcashTitle: String = "",
  val serviceAreas: List<String> = emptyList(),
  val notificationsEnabled: Boolean = true,
  val updatedBy: String? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DeliveryDoc(
  @DocumentId val id: String = "",
  val customerId: String = "",
  val riderId: String = "",
  val orderId: String? = null,
  val requestedQuantity: Long? = null,
  val bottlesDelivered: Long = 0L,
  val emptiesCollected: Long = 0L,
  val extraFullBottles: Long = 0L,
  val timeSlot: String? = null,
  // Sanitized non-PII delivery snapshot (strictly NO phone or email)
  val customerDisplayName: String? = null,
  val deliveryAddress: String? = null,
  val deliveryArea: String? = null,
  val deliveryLandmark: String? = null,
  val deliveryLatitude: Double? = null,
  val deliveryLongitude: Double? = null,
  val deliveryDate: String? = null,
  // Read-only payment snapshot populated by Owner on assignment (Riders cannot edit)
  val appliedBottleRate: Double? = null,
  val previousOutstandingBalance: Double? = null,
  val alreadyPaidAmount: Double? = null,
  val paymentMethod: String? = null,
  val paymentStatus: String? = null,
  val previousDeliveryNote: String? = null,
  val deliveryNote: String? = null,
  val failedReason: String? = null,
  val failedOtherNote: String? = null,
  val deliveryPhotoUrl: String? = null,
  val deliveredAt: Timestamp? = null,
  val status: String = "scheduled",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PaymentDoc(
  @DocumentId val id: String = "",
  val customerId: String = "",
  val amount: Double = 0.0,
  val method: String = "cash", // cash | easypaisa | jazzcash | bank_transfer | online | adjustment
  val reference: String? = null,
  val referenceId: String? = null,
  val collectionType: String? = null, // daily_sale | monthly_bill | advance
  val billingMonth: String? = null,
  val deliveryId: String? = null,
  val riderId: String? = null,
  val paymentDate: String? = null,
  val proofImageUrl: String? = null,
  val verifiedBy: String? = null,
  val verifiedAt: Timestamp? = null,
  val rejectionReason: String? = null,
  val status: String = "recorded", // recorded | pending_verification | verified | rejected | voided
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BottleBalanceDoc(
  val customerId: String = "",
  val dailyQuantity: Long = 0L,
  val extraBottlesHeld: Long = 0L,
  val pendingEmptyBottles: Long = 0L,
  val accountBalance: Double = 0.0,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ComplaintDoc(
  @DocumentId val id: String = "",
  val customerId: String = "",
  val category: String = "",
  val waterQuality: String? = null,
  val bottleCondition: String? = null,
  val photoUrl: String? = null,
  val message: String = "",
  val status: String = "open",
  val resolutionNote: String? = null,
  val resolvedBy: String? = null,
  val resolvedAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UrgentRequestDoc(
  @DocumentId val id: String = "",
  val customerId: String = "",
  val riderId: String? = null,
  val bottleQuantity: Long = 1L,
  val reason: String? = null,
  val status: String = "pending",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NotificationDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val body: String = "",
  val category: String? = null,
  val eventType: String? = null,
  val relatedId: String? = null,
  val relatedCollection: String? = null,
  val targetRole: String? = null,
  val targetTab: String? = null,
  val data: Map<String, String> = emptyMap(),
  val readFlag: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BranchDoc(
  @DocumentId val id: String = "",
  val name: String = "",
  val code: String = "",
  val address: String? = null,
  val activeFlag: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DailyStockRecordDoc(
  @DocumentId val id: String = "",
  val branchId: String = "",
  val recordDate: String = "",
  val filledBottles: Long = 0L,
  val emptyBottles: Long = 0L,
  val damagedBottles: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MonthlyBillDoc(
  @DocumentId val id: String = "",
  val customerId: String = "",
  val customerName: String? = null,
  val billingMonth: String = "",
  val totalBottles: Long = 0L,
  val appliedRate: Double = 0.0,
  val totalAmount: Double = 0.0,
  val previousOutstandingBalance: Double = 0.0,
  val verifiedPaymentsAmount: Double = 0.0,
  val paidAmount: Double = 0.0,
  val adjustmentsAmount: Double = 0.0,
  val advanceAdjusted: Double = 0.0,
  val finalPayableAmount: Double = 0.0,
  val remainingAmount: Double = 0.0,
  val billReferenceId: String? = null,
  val dueDate: String? = null,
  val generationSource: String = "manual", // scheduled | manual_retry | manual
  val status: String = "draft", // draft | issued | paid | overdue
  @ServerTimestamp val generatedAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  /** Authoritative total payable (handles legacy docs written before finalPayableAmount existed). */
  val effectiveFinalPayable: Double
    get() = if (finalPayableAmount > 0.0 || previousOutstandingBalance > 0.0 || adjustmentsAmount != 0.0) {
      finalPayableAmount.coerceAtLeast(0.0)
    } else {
      totalAmount.coerceAtLeast(0.0)
    }
}

@Keep
@IgnoreExtraProperties
data class BillingRunDoc(
  @DocumentId val id: String = "",
  val billingMonth: String = "",
  val source: String = "scheduled",
  val triggeredBy: String = "",
  val eligibleCount: Long = 0L,
  val generatedCount: Long = 0L,
  val skippedDuplicateCount: Long = 0L,
  val skippedNoRateCount: Long = 0L,
  val skippedNoDeliveriesCount: Long = 0L,
  val failedCount: Long = 0L,
  val totalBilledAmount: Double = 0.0,
  val totalPayableAmount: Double = 0.0,
  val totalCollectedAmount: Double = 0.0,
  val totalRemainingAmount: Double = 0.0,
  val status: String = "completed",
  @ServerTimestamp val lastRunAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LedgerEntryDoc(
  @DocumentId val id: String = "",
  val customerId: String = "",
  val entryType: String = "charge", // charge | daily_sale | monthly_bill | payment | verified_payment | digital_submission | advance_adjustment | credit | refund | adjustment | correction
  val amount: Double = 0.0,
  val description: String = "",
  val referenceId: String? = null,
  val status: String = "posted", // posted | pending_verification | verified | rejected | reversed
  val createdBy: String? = null,
  val deliveryId: String? = null,
  val billingMonth: String? = null,
  val paymentMethod: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

/**
 * Append-only, idempotent bottle exchange transaction (doc ID == referenceId).
 * Strictly contains NO customer phone, email, bottleRate, or financial balance.
 */
@Keep
@IgnoreExtraProperties
data class BottleExchangeTransactionDoc(
  @DocumentId val id: String = "",
  val referenceId: String = "",
  val customerId: String = "",
  val riderId: String = "",
  val deliveryId: String? = null,
  val orderId: String? = null,
  val txType: String = "delivery_exchange", // delivery_exchange | extra_full_issued | empty_return
  val fullDelivered: Long = 0L,
  val emptiesReturned: Long = 0L,
  val extraFullIssued: Long = 0L,
  val note: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

/**
 * Customer-submitted manual Easypaisa/JazzCash payment awaiting owner verification.
 * Never automatically marked as paid.
 */
@Keep
@IgnoreExtraProperties
data class PaymentSubmissionDoc(
  @DocumentId val id: String = "",
  val referenceId: String = "",
  val customerId: String = "",
  val method: String = "easypaisa", // easypaisa | jazzcash
  val transactionRef: String = "",
  val amount: Double = 0.0,
  val paymentDate: String = "",
  val billingMonth: String? = null,
  val proofImageUrl: String? = null,
  val note: String? = null,
  val status: String = "pending_verification", // pending_verification | verified | rejected
  val reviewedBy: String? = null,
  val reviewedAt: Timestamp? = null,
  val rejectionReason: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

/**
 * Rider-entered cash collection record.
 * CRITICAL SECURITY RULE: Strictly contains NO bottleRate, bill total, outstanding balance, or advance balance.
 * Daily bottle-sale collections and monthly bill collections remain strictly separated.
 */
@Keep
@IgnoreExtraProperties
data class CashCollectionDoc(
  @DocumentId val id: String = "",
  val referenceId: String = "",
  val riderId: String = "",
  val customerId: String = "",
  val customerDisplayName: String = "",
  val deliveryId: String? = null,
  val collectionType: String = "daily_sale", // daily_sale | monthly_bill
  val cashReceivedFlag: Boolean = true,
  val amountReceived: Double = 0.0,
  val paymentDate: String = "",
  val note: String? = null,
  val status: String = "submitted", // submitted | verified | flagged
  val verifiedBy: String? = null,
  val verifiedAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

/**
 * Owner-reviewed end-of-day rider cash handover reconciliation.
 * Daily bottle-sale cash and monthly bill collections are kept separate.
 */
@Keep
@IgnoreExtraProperties
data class RiderCashHandoverDoc(
  @DocumentId val id: String = "",
  val referenceId: String = "",
  val riderId: String = "",
  val handoverDate: String = "",
  val dailySaleCashExpected: Double = 0.0,
  val monthlyBillCashExpected: Double = 0.0,
  val totalExpected: Double = 0.0,
  val actualCashHandedOver: Double = 0.0,
  val differenceAmount: Double = 0.0,
  val status: String = "pending_review", // pending_review | verified | discrepancy
  val verifiedBy: String? = null,
  val verifiedAt: Timestamp? = null,
  val ownerNote: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RiderDutyRecordDoc(
  @DocumentId val id: String = "",
  val riderId: String = "",
  val dutyDate: String = "",
  val dutyStatus: String = "off_duty", // on_duty | off_duty
  val loadedFullBottles: Long = 0L,
  val fullReturned: Long = 0L,
  val emptiesCollected: Long = 0L,
  val startedAt: Timestamp? = null,
  val endedAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RiderLocationDoc(
  @DocumentId val id: String = "",
  val riderId: String = "",
  val riderName: String = "",
  val assignedArea: String? = null,
  val dutyStatus: String = "off_duty",
  val latitude: Double? = null,
  val longitude: Double? = null,
  val accuracyMeters: Float? = null,
  val speedMps: Float? = null,
  val locationStatus: String = "unavailable", // active | permission_denied | gps_disabled | unavailable | stopped
  val lastUpdatedMillis: Long = 0L,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CustomerRiderAssignmentDoc(
  @DocumentId val id: String = "",
  val customerId: String = "",
  val customerName: String = "",
  val customerArea: String = "",
  val riderId: String = "",
  val riderName: String = "",
  val assignedBy: String = "",
  val activeFlag: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminPermissionsDoc(
  @DocumentId val id: String = "",
  val adminUid: String = "",
  val permissions: Map<String, Boolean> = emptyMap(),
  val updatedBy: String = "",
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLogDoc(
  @DocumentId val id: String = "",
  val actorUid: String = "",
  val actorRole: String = "",
  val action: String = "",
  val targetCollection: String = "",
  val targetId: String = "",
  val summary: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)
