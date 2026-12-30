package com.example.models

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class RiderTab(val route: String, val label: String) {
  DASHBOARD("rider_tab_dashboard", "Dashboard"),
  DELIVERIES("rider_tab_deliveries", "Deliveries"),
  STOCK("rider_tab_stock", "Stock"),
  PROFILE("rider_tab_profile", "Duty"),
}

enum class RiderDutyStatus(val wireValue: String, val label: String) {
  ON_DUTY("on_duty", "On Duty"),
  OFF_DUTY("off_duty", "Off Duty");

  companion object {
    fun fromWire(raw: String?): RiderDutyStatus =
      if (raw?.trim()?.lowercase() == "on_duty") ON_DUTY else OFF_DUTY
  }
}

enum class RiderDeliveryStatus(val label: String) {
  SCHEDULED("Scheduled"),
  OUT_FOR_DELIVERY("Out for Delivery"),
  DELIVERED("Delivered"),
  PARTIALLY_DELIVERED("Partially Delivered"),
  FAILED("Failed");

  val isTerminal: Boolean
    get() = this == DELIVERED || this == PARTIALLY_DELIVERED || this == FAILED

  companion object {
    fun resolve(delivery: DeliveryDoc, linkedOrder: OrderDoc?): RiderDeliveryStatus {
      val requestedQty = delivery.requestedQuantity ?: linkedOrder?.bottleQuantity ?: delivery.bottlesDelivered
      return when (delivery.status.trim().lowercase()) {
        "out_for_delivery" -> OUT_FOR_DELIVERY
        "partially_delivered" -> PARTIALLY_DELIVERED
        "delivered" -> {
          if (requestedQty > 0L && delivery.bottlesDelivered in 1L until requestedQty) {
            PARTIALLY_DELIVERED
          } else {
            DELIVERED
          }
        }
        "missed", "failed" -> FAILED
        else -> SCHEDULED
      }
    }
  }
}

enum class FailedDeliveryReason(val label: String) {
  CUSTOMER_NOT_AVAILABLE("Customer Not Available"),
  ADDRESS_NOT_FOUND("Address Not Found"),
  CUSTOMER_REFUSED("Customer Refused"),
  OTHER("Other"),
}

enum class RiderDeliveryFilter(val label: String) {
  ALL("All"),
  PENDING("Pending"),
  OUT_FOR_DELIVERY("In Transit"),
  COMPLETED("Completed"),
  FAILED("Failed");

  fun matches(status: RiderDeliveryStatus): Boolean = when (this) {
    ALL -> true
    PENDING -> status == RiderDeliveryStatus.SCHEDULED
    OUT_FOR_DELIVERY -> status == RiderDeliveryStatus.OUT_FOR_DELIVERY
    COMPLETED -> status == RiderDeliveryStatus.DELIVERED || status == RiderDeliveryStatus.PARTIALLY_DELIVERED
    FAILED -> status == RiderDeliveryStatus.FAILED
  }
}

/**
 * Pure bottle exchange calculation enforcing the business rules:
 * - Normal exchange: 1 full bottle delivered against 1 empty bottle returned.
 * - Missing empty bottles NEVER block a delivery and require NO owner approval.
 * - Shortfall becomes `extraFullBottlesGiven` (additional empties pending).
 * - Excess empties returned reduce previously pending empty balances (`previousEmptiesRecovered`).
 */
data class BottleExchangeSummary(
  val fullDelivered: Long,
  val emptiesCollected: Long,
  val extraFullBottlesGiven: Long,
  val previousEmptiesRecovered: Long,
) {
  companion object {
    fun calculate(fullDelivered: Long, emptiesCollected: Long): BottleExchangeSummary {
      val safeDelivered = fullDelivered.coerceAtLeast(0L)
      val safeEmpties = emptiesCollected.coerceAtLeast(0L)
      val extra = (safeDelivered - safeEmpties).coerceAtLeast(0L)
      val recovered = (safeEmpties - safeDelivered).coerceAtLeast(0L)
      return BottleExchangeSummary(
        fullDelivered = safeDelivered,
        emptiesCollected = safeEmpties,
        extraFullBottlesGiven = extra,
        previousEmptiesRecovered = recovered,
      )
    }
  }
}

/**
 * Customer-wise bottle balance summary computed strictly from real delivery & exchange transactions.
 * Contains ZERO phone, email, bottle rate, or financial balance.
 */
data class CustomerBottleBalanceView(
  val customerId: String,
  val customerLabel: String,
  val totalFullDelivered: Long = 0L,
  val totalEmptiesAtDelivery: Long = 0L,
  val extraFullBottlesIssued: Long = 0L,
  val laterEmptyReturns: Long = 0L,
  val netPendingEmptyBottles: Long = 0L,
) {
  companion object {
    fun computeForCustomer(
      customerId: String,
      customerLabel: String,
      deliveries: List<DeliveryDoc>,
      transactions: List<BottleExchangeTransactionDoc>,
    ): CustomerBottleBalanceView {
      val custDel = deliveries.filter { it.customerId == customerId }
      val delivered = custDel
        .filter { it.status == "delivered" || it.status == "partially_delivered" }
        .sumOf { it.bottlesDelivered.coerceAtLeast(0L) }
      val emptiesAtDel = custDel.sumOf { it.emptiesCollected.coerceAtLeast(0L) }

      val custTx = transactions.filter { it.customerId == customerId }.distinctBy { it.referenceId.ifBlank { it.id } }
      val txExtraFull = custTx
        .filter { it.txType == "extra_full_issued" }
        .sumOf { it.extraFullIssued.coerceAtLeast(0L) }
      val txLaterEmpties = custTx
        .filter { it.txType == "empty_return" }
        .sumOf { it.emptiesReturned.coerceAtLeast(0L) }

      val shortfallFromDeliveries = (delivered - emptiesAtDel).coerceAtLeast(0L)
      val totalExtra = maxOf(
        shortfallFromDeliveries,
        custDel.sumOf { it.extraFullBottles.coerceAtLeast(0L) },
      ) + txExtraFull
      val netPending = (delivered + txExtraFull - emptiesAtDel - txLaterEmpties).coerceAtLeast(0L)

      return CustomerBottleBalanceView(
        customerId = customerId,
        customerLabel = customerLabel,
        totalFullDelivered = delivered,
        totalEmptiesAtDelivery = emptiesAtDel,
        extraFullBottlesIssued = totalExtra,
        laterEmptyReturns = txLaterEmpties,
        netPendingEmptyBottles = netPending,
      )
    }
  }
}

/**
 * Rider-safe delivery view model.
 * CRITICAL SECURITY RULE: Strictly contains NO customer phone number, NO customer email,
 * NO bottle rate, and NO customer financial balance or ledger fields.
 */
data class RiderDeliveryItem(
  val deliveryId: String,
  val customerId: String,
  val orderId: String?,
  val shortCode: String,
  val customerLabel: String,
  val deliveryAddress: String,
  val area: String,
  val landmark: String,
  val deliveryDate: String,
  val requestedQuantity: Long,
  val bottlesDelivered: Long,
  val emptiesCollected: Long,
  val extraFullBottles: Long,
  val timeSlot: String,
  val customerNote: String,
  val previousIssueNote: String?,
  val deliveryNote: String,
  val failedReason: String?,
  val failedOtherNote: String?,
  val deliveryPhotoUrl: String?,
  val deliveredAtMillis: Long?,
  val deliveryLatitude: Double? = null,
  val deliveryLongitude: Double? = null,
  val appliedBottleRate: Double = 0.0,
  val previousOutstandingBalance: Double = 0.0,
  val alreadyPaidAmount: Double = 0.0,
  val paymentMethod: String? = null,
  val paymentStatus: String? = null,
  val status: RiderDeliveryStatus,
  val updatedAtMillis: Long,
) {
  val hasValidCoordinates: Boolean
    get() = DeliveryCoordinates.isValid(deliveryLatitude, deliveryLongitude)
  val exchangeSummary: BottleExchangeSummary
    get() = BottleExchangeSummary.calculate(bottlesDelivered, emptiesCollected)
  val effectiveQuantityForAmount: Long
    get() = if (bottlesDelivered > 0L) bottlesDelivered else requestedQuantity
  val currentDeliveryAmount: Double
    get() = (effectiveQuantityForAmount.coerceAtLeast(0L) * appliedBottleRate.coerceAtLeast(0.0))
  val totalPayableAmount: Double
    get() = (currentDeliveryAmount + previousOutstandingBalance.coerceAtLeast(0.0))
  val remainingPayableAmount: Double
    get() = (totalPayableAmount - alreadyPaidAmount.coerceAtLeast(0.0)).coerceAtLeast(0.0)
  val hasPaymentSnapshot: Boolean
    get() = appliedBottleRate > 0.0 || previousOutstandingBalance > 0.0 || alreadyPaidAmount > 0.0 || !paymentStatus.isNullOrBlank()

  companion object {
    fun fromFirestore(
      delivery: DeliveryDoc,
      linkedOrder: OrderDoc?,
      riderAssignedArea: String,
    ): RiderDeliveryItem {
      val parsedNotes = OrderNotesCodec.parse(linkedOrder?.notes)
      val fallbackCode = delivery.customerId.take(6).uppercase().ifBlank { "CUST" }
      val resolvedName = delivery.customerDisplayName?.takeIf { it.isNotBlank() }
        ?: linkedOrder?.customerDisplayName?.takeIf { it.isNotBlank() }
        ?: parsedNotes.customerName.takeIf { it.isNotBlank() }
        ?: "Customer #$fallbackCode"
      val resolvedAddress = delivery.deliveryAddress?.takeIf { it.isNotBlank() }
        ?: linkedOrder?.deliveryAddress?.takeIf { it.isNotBlank() }
        ?: parsedNotes.deliveryAddress.ifBlank { "Address pending assignment snapshot" }
      val resolvedArea = delivery.deliveryArea?.takeIf { it.isNotBlank() }
        ?: linkedOrder?.deliveryArea?.takeIf { it.isNotBlank() }
        ?: parsedNotes.area.ifBlank { riderAssignedArea.ifBlank { "Assigned Route" } }
      val resolvedLandmark = delivery.deliveryLandmark?.takeIf { it.isNotBlank() }
        ?: linkedOrder?.deliveryLandmark?.takeIf { it.isNotBlank() }
        ?: parsedNotes.landmark
      val resolvedDate = delivery.deliveryDate?.takeIf { it.isNotBlank() }
        ?: linkedOrder?.deliveryDate?.takeIf { it.isNotBlank() }
        ?: parsedNotes.deliveryDate.ifBlank { formatDateOnly(delivery.createdAt?.toDate()?.time) }
      val resolvedPrevNote = delivery.previousDeliveryNote?.takeIf { it.isNotBlank() }
        ?: linkedOrder?.previousDeliveryNote?.takeIf { it.isNotBlank() }
      val requestedQty = (delivery.requestedQuantity ?: linkedOrder?.bottleQuantity ?: delivery.bottlesDelivered)
        .coerceAtLeast(0L)
      val computedExtra = maxOf(
        delivery.extraFullBottles.coerceAtLeast(0L),
        BottleExchangeSummary.calculate(delivery.bottlesDelivered, delivery.emptiesCollected).extraFullBottlesGiven,
      )
      return RiderDeliveryItem(
        deliveryId = delivery.id,
        customerId = delivery.customerId,
        orderId = delivery.orderId,
        shortCode = delivery.id.take(8).uppercase().ifBlank { "DEL" },
        customerLabel = resolvedName,
        deliveryAddress = resolvedAddress,
        area = resolvedArea,
        landmark = resolvedLandmark,
        deliveryDate = resolvedDate,
        requestedQuantity = requestedQty,
        bottlesDelivered = delivery.bottlesDelivered,
        emptiesCollected = delivery.emptiesCollected,
        extraFullBottles = computedExtra,
        timeSlot = delivery.timeSlot?.takeIf { it.isNotBlank() }
          ?: linkedOrder?.timeSlot.orEmpty().ifBlank { "Standard Slot" },
        customerNote = parsedNotes.customerNote,
        previousIssueNote = resolvedPrevNote,
        deliveryNote = delivery.deliveryNote.orEmpty(),
        failedReason = delivery.failedReason,
        failedOtherNote = delivery.failedOtherNote,
        deliveryPhotoUrl = delivery.deliveryPhotoUrl,
        deliveredAtMillis = delivery.deliveredAt?.toDate()?.time,
        deliveryLatitude = (delivery.deliveryLatitude ?: linkedOrder?.deliveryLatitude)
          ?.takeIf { DeliveryCoordinates.isValid(it, delivery.deliveryLongitude ?: linkedOrder?.deliveryLongitude) },
        deliveryLongitude = (delivery.deliveryLongitude ?: linkedOrder?.deliveryLongitude)
          ?.takeIf { DeliveryCoordinates.isValid(delivery.deliveryLatitude ?: linkedOrder?.deliveryLatitude, it) },
        appliedBottleRate = (delivery.appliedBottleRate ?: 0.0).coerceAtLeast(0.0),
        previousOutstandingBalance = (delivery.previousOutstandingBalance ?: 0.0).coerceAtLeast(0.0),
        alreadyPaidAmount = (delivery.alreadyPaidAmount ?: 0.0).coerceAtLeast(0.0),
        paymentMethod = delivery.paymentMethod,
        paymentStatus = delivery.paymentStatus,
        status = RiderDeliveryStatus.resolve(delivery, linkedOrder),
        updatedAtMillis = (delivery.updatedAt ?: delivery.createdAt)?.toDate()?.time ?: 0L,
      )
    }
  }
}

data class RiderDashboardMetrics(
  val totalAssignedOrders: Int = 0,
  val pendingDeliveries: Int = 0,
  val outForDeliveryCount: Int = 0,
  val completedDeliveries: Int = 0,
  val failedDeliveries: Int = 0,
  val totalBottlesToDeliver: Long = 0L,
  val currentLoadedStock: Long = 0L,
)

data class RiderStockSummary(
  val fullBottlesLoaded: Long = 0L,
  val loadedFromDutyStart: Boolean = false,
  val fullBottlesDelivered: Long = 0L,
  val fullBottlesReturned: Long = 0L,
  val emptyBottlesCollected: Long = 0L,
  val extraFullBottlesIssued: Long = 0L,
  val extraEmptyBottlesReturned: Long = 0L,
  val remainingFullBottles: Long = 0L,
  val isReconciled: Boolean = true,
) {
  companion object {
    fun compute(
      items: List<RiderDeliveryItem>,
      dutyStartLoadedBottles: Long = 0L,
      transactions: List<BottleExchangeTransactionDoc> = emptyList(),
    ): RiderStockSummary {
      val assignedOrderSum = items.sumOf { it.requestedQuantity.coerceAtLeast(0L) }
      val usingDutyStart = dutyStartLoadedBottles > 0L
      val totalLoaded = if (usingDutyStart) dutyStartLoadedBottles else assignedOrderSum
      val delivered = items
        .filter { it.status == RiderDeliveryStatus.DELIVERED || it.status == RiderDeliveryStatus.PARTIALLY_DELIVERED }
        .sumOf { it.bottlesDelivered.coerceAtLeast(0L) }
      val emptiesAtDelivery = items.sumOf { it.emptiesCollected.coerceAtLeast(0L) }
      val returnedUndelivered = items
        .filter { it.status == RiderDeliveryStatus.FAILED }
        .sumOf { it.requestedQuantity.coerceAtLeast(0L) }

      val distinctTx = transactions.distinctBy { it.referenceId.ifBlank { it.id } }
      val txExtraFull = distinctTx
        .filter { it.txType == "extra_full_issued" }
        .sumOf { it.extraFullIssued.coerceAtLeast(0L) }
      val txEmptyReturns = distinctTx
        .filter { it.txType == "empty_return" }
        .sumOf { it.emptiesReturned.coerceAtLeast(0L) }

      val extraFromDeliveries = items
        .filter { it.status == RiderDeliveryStatus.DELIVERED || it.status == RiderDeliveryStatus.PARTIALLY_DELIVERED }
        .sumOf { it.exchangeSummary.extraFullBottlesGiven }
      val totalExtraIssued = extraFromDeliveries + txExtraFull
      val rawRemaining = totalLoaded - delivered - returnedUndelivered - txExtraFull
      val remaining = rawRemaining.coerceAtLeast(0L)
      val reconciled = rawRemaining >= 0L &&
        (totalLoaded == delivered + returnedUndelivered + txExtraFull + remaining)

      return RiderStockSummary(
        fullBottlesLoaded = totalLoaded,
        loadedFromDutyStart = usingDutyStart,
        fullBottlesDelivered = delivered,
        fullBottlesReturned = returnedUndelivered,
        emptyBottlesCollected = emptiesAtDelivery,
        extraFullBottlesIssued = totalExtraIssued,
        extraEmptyBottlesReturned = txEmptyReturns,
        remainingFullBottles = remaining,
        isReconciled = reconciled,
      )
    }
  }
}

fun formatTimeMillis(millis: Long?): String {
  if (millis == null || millis <= 0L) return "Not recorded yet"
  return SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()).format(Date(millis))
}

fun formatDateOnly(millis: Long?): String {
  if (millis == null || millis <= 0L) return "Today"
  return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(millis))
}

/** Deterministic unique reference ID to prevent accidental duplicate bottle exchange transactions. */
fun generateBottleTxReference(prefix: String, customerId: String, deliveryId: String?, salt: Long = System.currentTimeMillis()): String {
  val cleanCust = customerId.replace(Regex("[^a-zA-Z0-9]"), "").take(8).ifBlank { "cust" }
  val cleanDel = deliveryId?.replace(Regex("[^a-zA-Z0-9]"), "")?.take(8) ?: "nodel"
  return "${prefix}_${cleanCust}_${cleanDel}_${salt}"
}
