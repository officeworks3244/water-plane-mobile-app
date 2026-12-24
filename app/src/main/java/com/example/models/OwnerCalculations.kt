package com.example.models

import java.util.Locale

data class DashboardKpiSummary(
  val totalCustomers: Int = 0,
  val activeCustomers: Int = 0,
  val activeRiders: Int = 0,
  val onDutyRiders: Int = 0,
  val todayOrders: Int = 0,
  val completedDeliveries: Int = 0,
  val pendingDeliveries: Int = 0,
  val failedDeliveries: Int = 0,
  val dailyCollectionsAmount: Double = 0.0,
  val monthlyBilledAmount: Double = 0.0,
  val outstandingAmount: Double = 0.0,
  val fullBottleStock: Long = 0L,
  val emptyBottlePendingBalance: Long = 0L,
  val openComplaints: Int = 0,
  val pendingUrgentRequests: Int = 0,
  val pendingPaymentApprovals: Int = 0,
)

data class RiderStockReconciliationSummary(
  val riderId: String,
  val riderName: String,
  val loadedFullBottles: Long,
  val fullDelivered: Long,
  val returnedFullBottles: Long,
  val emptiesCollected: Long,
  val extraFullIssued: Long,
  val expectedRemaining: Long,
  val discrepancy: Long,
) {
  val isBalanced: Boolean get() = discrepancy == 0L
}

data class RiderPerformanceMetrics(
  val riderId: String,
  val riderName: String,
  val assignedArea: String,
  val accountStatus: String,
  val dutyStatus: String,
  val assignedOrders: Int,
  val completedDeliveries: Int,
  val partialDeliveries: Int,
  val failedDeliveries: Int,
  val bottlesDelivered: Long,
  val emptiesCollected: Long,
  val completionRatePercent: Int,
)

data class CreatedRiderCredentialHandoff(
  val uid: String,
  val fullName: String,
  val email: String,
  val temporaryPassword: String,
  val provisionedViaBackend: Boolean = false,
)

/**
 * Pure, testable aggregations calculated exclusively from live Firestore collections.
 * Never invents default statistics.
 */
object OwnerCalculations {

  fun computeDashboardKpis(
    todayDate: String,
    currentMonth: String,
    customers: List<CustomerProfileDoc>,
    riders: List<RiderProfileDoc>,
    orders: List<OrderDoc>,
    deliveries: List<DeliveryDoc>,
    payments: List<PaymentDoc>,
    cashCollections: List<CashCollectionDoc>,
    monthlyBills: List<MonthlyBillDoc>,
    bottleBalances: List<BottleBalanceDoc>,
    dailyStockRecords: List<DailyStockRecordDoc>,
    complaints: List<ComplaintDoc>,
    urgentRequests: List<UrgentRequestDoc>,
    paymentSubmissions: List<PaymentSubmissionDoc>,
  ): DashboardKpiSummary {
    val activeCustomers = customers.count { it.accountStatus.equals("active", ignoreCase = true) }
    val activeRiders = riders.count { it.accountStatus.equals("active", ignoreCase = true) }
    val onDutyRiders = riders.count {
      it.accountStatus.equals("active", ignoreCase = true) &&
        it.dutyStatus.equals("on_duty", ignoreCase = true)
    }

    val todayOrders = orders.count { it.deliveryDate == todayDate }
    val todayDeliveries = deliveries.filter {
      it.deliveryDate == todayDate || (todayDate.isBlank())
    }
    val completedDeliveries = todayDeliveries.count {
      val s = it.status.lowercase(Locale.US)
      s == "delivered" || s == "partially_delivered"
    }
    val pendingDeliveries = todayDeliveries.count {
      val s = it.status.lowercase(Locale.US)
      s == "scheduled" || s == "out_for_delivery"
    }
    val failedDeliveries = todayDeliveries.count {
      val s = it.status.lowercase(Locale.US)
      s == "missed" || s == "failed"
    }

    val todayVerifiedDigital = payments
      .filter {
        it.paymentDate == todayDate &&
          it.status.equals("verified", ignoreCase = true)
      }
      .sumOf { it.amount }
    val todayCash = cashCollections
      .filter {
        it.paymentDate == todayDate && it.cashReceivedFlag
      }
      .sumOf { it.amountReceived }

    val monthlyBilled = monthlyBills
      .filter { it.billingMonth == currentMonth }
      .sumOf { it.effectiveFinalPayable }
    val outstanding = monthlyBills
      .filter { !it.status.equals("paid", ignoreCase = true) }
      .sumOf { it.remainingAmount.coerceAtLeast(0.0) }

    val latestStock = dailyStockRecords.maxByOrNull { it.recordDate }
    val fullStock = latestStock?.filledBottles ?: 0L
    val pendingEmpties = bottleBalances.sumOf { it.pendingEmptyBottles.coerceAtLeast(0L) }

    return DashboardKpiSummary(
      totalCustomers = customers.size,
      activeCustomers = activeCustomers,
      activeRiders = activeRiders,
      onDutyRiders = onDutyRiders,
      todayOrders = todayOrders,
      completedDeliveries = completedDeliveries,
      pendingDeliveries = pendingDeliveries,
      failedDeliveries = failedDeliveries,
      dailyCollectionsAmount = todayVerifiedDigital + todayCash,
      monthlyBilledAmount = monthlyBilled,
      outstandingAmount = outstanding,
      fullBottleStock = fullStock,
      emptyBottlePendingBalance = pendingEmpties,
      openComplaints = complaints.count {
        val s = it.status.lowercase(Locale.US)
        s == "open" || s == "in_review"
      },
      pendingUrgentRequests = urgentRequests.count {
        it.status.equals("pending", ignoreCase = true)
      },
      pendingPaymentApprovals = paymentSubmissions.count {
        it.status.equals("pending_verification", ignoreCase = true)
      },
    )
  }

  /**
   * Reconciles rider stock using the exact plant formula:
   * loaded = delivered + returned (discrepancy = loaded - delivered - returned).
   */
  fun computeRiderStockReconciliation(
    rider: RiderProfileDoc,
    deliveries: List<DeliveryDoc>,
    dutyRecord: RiderDutyRecordDoc? = null,
    targetDate: String? = null,
  ): RiderStockReconciliationSummary {
    val relevant = deliveries.filter { d ->
      d.riderId == rider.uid && (targetDate.isNullOrBlank() || d.deliveryDate == targetDate)
    }
    val loaded = dutyRecord?.loadedFullBottles ?: rider.loadedFullBottles
    val delivered = relevant
      .filter {
        val s = it.status.lowercase(Locale.US)
        s == "delivered" || s == "partially_delivered"
      }
      .sumOf { it.bottlesDelivered.coerceAtLeast(0L) }
    val returned = dutyRecord?.fullReturned ?: (loaded - delivered).coerceAtLeast(0L)
    val empties = relevant.sumOf { it.emptiesCollected.coerceAtLeast(0L) }
    val extraFull = relevant.sumOf { it.extraFullBottles.coerceAtLeast(0L) }
    val expectedRemaining = (loaded - delivered).coerceAtLeast(0L)
    val discrepancy = loaded - (delivered + returned)
    return RiderStockReconciliationSummary(
      riderId = rider.uid,
      riderName = rider.fullName.ifBlank { rider.email },
      loadedFullBottles = loaded,
      fullDelivered = delivered,
      returnedFullBottles = returned,
      emptiesCollected = empties,
      extraFullIssued = extraFull,
      expectedRemaining = expectedRemaining,
      discrepancy = discrepancy,
    )
  }

  fun computeRiderPerformance(
    rider: RiderProfileDoc,
    orders: List<OrderDoc>,
    deliveries: List<DeliveryDoc>,
  ): RiderPerformanceMetrics {
    val riderOrders = orders.count { it.riderId == rider.uid }
    val riderDeliveries = deliveries.filter { it.riderId == rider.uid }
    val completed = riderDeliveries.count { it.status.equals("delivered", ignoreCase = true) }
    val partial = riderDeliveries.count { it.status.equals("partially_delivered", ignoreCase = true) }
    val failed = riderDeliveries.count {
      val s = it.status.lowercase(Locale.US)
      s == "missed" || s == "failed"
    }
    val totalHandled = completed + partial + failed
    val rate = if (totalHandled == 0) 0 else (((completed + partial) * 100.0) / totalHandled).toInt()
    return RiderPerformanceMetrics(
      riderId = rider.uid,
      riderName = rider.fullName.ifBlank { rider.email },
      assignedArea = rider.assignedArea,
      accountStatus = rider.accountStatus,
      dutyStatus = rider.dutyStatus,
      assignedOrders = riderOrders,
      completedDeliveries = completed,
      partialDeliveries = partial,
      failedDeliveries = failed,
      bottlesDelivered = riderDeliveries.sumOf { it.bottlesDelivered.coerceAtLeast(0L) },
      emptiesCollected = riderDeliveries.sumOf { it.emptiesCollected.coerceAtLeast(0L) },
      completionRatePercent = rate,
    )
  }

  fun csvEscape(value: Any?): String {
    val text = value?.toString().orEmpty()
    val safe = if (text.isNotEmpty() && text[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
      "'$text"
    } else {
      text
    }
    return if (safe.contains(',') || safe.contains('"') || safe.contains('\n')) {
      "\"${safe.replace("\"", "\"\"")}\""
    } else {
      safe
    }
  }
}
