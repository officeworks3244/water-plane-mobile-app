package com.example

import com.example.models.BottleBalanceDoc
import com.example.models.CashCollectionDoc
import com.example.models.ComplaintDoc
import com.example.models.CustomerProfileDoc
import com.example.models.DailyStockRecordDoc
import com.example.models.DeliveryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.OrderDoc
import com.example.models.OwnerCalculations
import com.example.models.PaymentDoc
import com.example.models.PaymentSubmissionDoc
import com.example.models.RiderDutyRecordDoc
import com.example.models.RiderProfileDoc
import com.example.models.UrgentRequestDoc
import com.example.utils.OwnerExportUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnerOperationsLogicTest {

  @Test
  fun dashboardKpis_aggregateOnlyProvidedRealRecords() {
    val summary = OwnerCalculations.computeDashboardKpis(
      todayDate = "2026-12-22",
      currentMonth = "2026-12",
      customers = listOf(
        CustomerProfileDoc(uid = "c1", accountStatus = "active"),
        CustomerProfileDoc(uid = "c2", accountStatus = "suspended"),
      ),
      riders = listOf(
        RiderProfileDoc(uid = "r1", accountStatus = "active", dutyStatus = "on_duty"),
        RiderProfileDoc(uid = "r2", accountStatus = "active", dutyStatus = "off_duty"),
        RiderProfileDoc(uid = "r3", accountStatus = "inactive", dutyStatus = "off_duty"),
      ),
      orders = listOf(
        OrderDoc(id = "o1", deliveryDate = "2026-12-22"),
        OrderDoc(id = "o2", deliveryDate = "2026-12-21"),
      ),
      deliveries = listOf(
        DeliveryDoc(id = "d1", deliveryDate = "2026-12-22", status = "delivered", bottlesDelivered = 3),
        DeliveryDoc(id = "d2", deliveryDate = "2026-12-22", status = "scheduled"),
        DeliveryDoc(id = "d3", deliveryDate = "2026-12-22", status = "missed"),
      ),
      payments = listOf(
        PaymentDoc(id = "p1", paymentDate = "2026-12-22", status = "verified", amount = 500.0),
        PaymentDoc(id = "p2", paymentDate = "2026-12-22", status = "pending_verification", amount = 900.0),
      ),
      cashCollections = listOf(
        CashCollectionDoc(id = "cc1", paymentDate = "2026-12-22", cashReceivedFlag = true, amountReceived = 250.0),
      ),
      monthlyBills = listOf(
        MonthlyBillDoc(id = "b1", billingMonth = "2026-12", totalAmount = 1200.0, remainingAmount = 400.0, status = "issued"),
        MonthlyBillDoc(id = "b2", billingMonth = "2026-11", totalAmount = 800.0, remainingAmount = 0.0, status = "paid"),
      ),
      bottleBalances = listOf(BottleBalanceDoc(customerId = "c1", pendingEmptyBottles = 4)),
      dailyStockRecords = listOf(DailyStockRecordDoc(id = "s1", recordDate = "2026-12-22", filledBottles = 120)),
      complaints = listOf(
        ComplaintDoc(id = "cmp1", status = "open"),
        ComplaintDoc(id = "cmp2", status = "resolved"),
      ),
      urgentRequests = listOf(UrgentRequestDoc(id = "u1", status = "pending")),
      paymentSubmissions = listOf(PaymentSubmissionDoc(id = "ps1", status = "pending_verification")),
    )

    assertEquals(2, summary.totalCustomers)
    assertEquals(1, summary.activeCustomers)
    assertEquals(2, summary.activeRiders)
    assertEquals(1, summary.onDutyRiders)
    assertEquals(1, summary.todayOrders)
    assertEquals(1, summary.completedDeliveries)
    assertEquals(1, summary.pendingDeliveries)
    assertEquals(1, summary.failedDeliveries)
    assertEquals(750.0, summary.dailyCollectionsAmount, 0.001)
    assertEquals(1200.0, summary.monthlyBilledAmount, 0.001)
    assertEquals(400.0, summary.outstandingAmount, 0.001)
    assertEquals(120L, summary.fullBottleStock)
    assertEquals(4L, summary.emptyBottlePendingBalance)
    assertEquals(1, summary.openComplaints)
    assertEquals(1, summary.pendingUrgentRequests)
    assertEquals(1, summary.pendingPaymentApprovals)
  }

  @Test
  fun riderStockReconciliation_detectsBalancedAndDiscrepancy() {
    val rider = RiderProfileDoc(uid = "r1", fullName = "Usman", loadedFullBottles = 20L)
    val deliveries = listOf(
      DeliveryDoc(id = "d1", riderId = "r1", status = "delivered", bottlesDelivered = 8L, emptiesCollected = 6L, extraFullBottles = 2L),
      DeliveryDoc(id = "d2", riderId = "r1", status = "partially_delivered", bottlesDelivered = 4L, emptiesCollected = 4L),
    )

    val balanced = OwnerCalculations.computeRiderStockReconciliation(
      rider = rider,
      deliveries = deliveries,
      dutyRecord = RiderDutyRecordDoc(riderId = "r1", loadedFullBottles = 20L, fullReturned = 8L),
    )
    assertTrue(balanced.isBalanced)
    assertEquals(0L, balanced.discrepancy)
    assertEquals(12L, balanced.fullDelivered)
    assertEquals(10L, balanced.emptiesCollected)
    assertEquals(2L, balanced.extraFullIssued)

    val shortage = OwnerCalculations.computeRiderStockReconciliation(
      rider = rider,
      deliveries = deliveries,
      dutyRecord = RiderDutyRecordDoc(riderId = "r1", loadedFullBottles = 20L, fullReturned = 6L),
    )
    assertFalse(shortage.isBalanced)
    assertEquals(2L, shortage.discrepancy)
  }

  @Test
  fun riderPerformance_computesCompletionRateCorrectly() {
    val rider = RiderProfileDoc(uid = "r1", fullName = "Bilal", assignedArea = "F-10")
    val metrics = OwnerCalculations.computeRiderPerformance(
      rider = rider,
      orders = listOf(OrderDoc(id = "o1", riderId = "r1"), OrderDoc(id = "o2", riderId = "r1"), OrderDoc(id = "o3", riderId = "r2")),
      deliveries = listOf(
        DeliveryDoc(id = "d1", riderId = "r1", status = "delivered", bottlesDelivered = 5L, emptiesCollected = 5L),
        DeliveryDoc(id = "d2", riderId = "r1", status = "partially_delivered", bottlesDelivered = 2L, emptiesCollected = 1L),
        DeliveryDoc(id = "d3", riderId = "r1", status = "missed", bottlesDelivered = 0L, emptiesCollected = 0L),
      ),
    )
    assertEquals(2, metrics.assignedOrders)
    assertEquals(1, metrics.completedDeliveries)
    assertEquals(1, metrics.partialDeliveries)
    assertEquals(1, metrics.failedDeliveries)
    assertEquals(7L, metrics.bottlesDelivered)
    assertEquals(6L, metrics.emptiesCollected)
    assertEquals(66, metrics.completionRatePercent)
  }

  @Test
  fun csvExport_includesUtf8BomAndNeutralizesFormulaInjection() {
    val bytes = OwnerExportUtils.buildCsvBytes(
      headers = listOf("Name", "Note"),
      rows = listOf(listOf("Ali, Khan", "=SUM(A1:A2)")),
    )
    val text = bytes.toString(Charsets.UTF_8)
    assertTrue(text.startsWith("\uFEFF"))
    assertTrue(text.contains("\"Ali, Khan\""))
    assertTrue(text.contains("'=SUM(A1:A2)"))
  }
}
