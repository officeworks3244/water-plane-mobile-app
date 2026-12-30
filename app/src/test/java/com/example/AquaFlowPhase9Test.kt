package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.example.components.DigitalPaymentSubmissionDialog
import com.example.components.PaymentStatusChip
import com.example.components.RiderCashCollectionDialog
import com.example.models.BottleExchangeTransactionDoc
import com.example.models.CashCollectionDoc
import com.example.models.CashCollectionType
import com.example.models.CustomerFinancialSummary
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryDoc
import com.example.models.DigitalPaymentMethod
import com.example.models.LedgerEntryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.MonthlyBillGenerationResult
import com.example.models.OrderDoc
import com.example.models.PaymentCalculator
import com.example.models.PaymentDoc
import com.example.models.PaymentSubmissionDoc
import com.example.models.RiderDeliveryItem
import com.example.models.RiderDeliveryStatus
import com.example.models.RiderProfileDoc
import com.example.models.UiState
import com.example.models.formatPkr
import com.example.repositories.BottleTxWriteResult
import com.example.repositories.CashCollectionWriteResult
import com.example.repositories.DeliveryWriteResult
import com.example.repositories.DutyPersistResult
import com.example.repositories.RiderCashRepository
import com.example.repositories.RiderOperationsRepository
import com.example.repositories.RiderRepository
import com.example.ui.screens.customer.payments.CustomerPaymentsHubScreen
import com.example.ui.screens.owner.OwnerPaymentsConsoleContent
import com.example.ui.theme.AquaFlowTheme
import com.example.viewmodels.CustomerPaymentsTab
import com.example.viewmodels.OwnerActionState
import com.example.viewmodels.OwnerConsoleTab
import com.example.viewmodels.RiderViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AquaFlowPhase9Test {

  @get:Rule
  val composeTestRule = createComposeRule()

  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun formatPkr_formatsWholeDecimalAndNegativeAmounts() {
    assertEquals("PKR 0", formatPkr(0.0))
    assertEquals("PKR 1,500", formatPkr(1500.0))
    assertEquals("PKR 1,250.50", formatPkr(1250.5))
    assertEquals("-PKR 300", formatPkr(-300.0))
  }

  @Test
  fun computeDeliveryAmount_multipliesDeliveredBottlesByRateAndGuardsNonPositive() {
    assertEquals(600.0, PaymentCalculator.computeDeliveryAmount(4L, 150.0), 0.001)
    assertEquals(0.0, PaymentCalculator.computeDeliveryAmount(0L, 150.0), 0.001)
    assertEquals(0.0, PaymentCalculator.computeDeliveryAmount(3L, 0.0), 0.001)
    assertEquals(0.0, PaymentCalculator.computeDeliveryAmount(-2L, 150.0), 0.001)
  }

  @Test
  fun computeCustomerBalance_ignoresPendingRejectedReversedAndDeduplicatesReferenceId() {
    val ledger = listOf(
      LedgerEntryDoc(id = "l1", customerId = "c1", entryType = "monthly_bill", amount = 3000.0, referenceId = "bill_1", status = "posted"),
      LedgerEntryDoc(id = "l1_dup", customerId = "c1", entryType = "monthly_bill", amount = 3000.0, referenceId = "bill_1", status = "posted"),
      LedgerEntryDoc(id = "l2", customerId = "c1", entryType = "verified_payment", amount = 1200.0, referenceId = "pay_1", status = "verified"),
      LedgerEntryDoc(id = "l3", customerId = "c1", entryType = "verified_payment", amount = 500.0, referenceId = "pay_pending", status = "pending_verification"),
      LedgerEntryDoc(id = "l4", customerId = "c1", entryType = "verified_payment", amount = 800.0, referenceId = "pay_rej", status = "rejected"),
      LedgerEntryDoc(id = "l5", customerId = "c1", entryType = "credit", amount = 300.0, referenceId = "cred_1", status = "posted"),
      LedgerEntryDoc(id = "l6", customerId = "c1", entryType = "charge", amount = 900.0, referenceId = "chg_rev", status = "reversed"),
    )
    val submissions = listOf(
      PaymentSubmissionDoc(id = "s1", referenceId = "s1", customerId = "c1", method = "easypaisa", transactionRef = "EP100", amount = 700.0, status = "pending_verification"),
      PaymentSubmissionDoc(id = "s1_dup", referenceId = "s1", customerId = "c1", method = "easypaisa", transactionRef = "EP100", amount = 700.0, status = "pending_verification"),
      PaymentSubmissionDoc(id = "s2", referenceId = "s2", customerId = "c1", method = "jazzcash", transactionRef = "JC200", amount = 400.0, status = "rejected"),
    )

    val summary = PaymentCalculator.computeCustomerBalance(ledger, submissions)
    assertEquals(3000.0, summary.totalCharges, 0.001)
    assertEquals(1200.0, summary.totalVerifiedPayments, 0.001)
    assertEquals(300.0, summary.totalCredits, 0.001)
    assertEquals(1500.0, summary.outstandingBalance, 0.001)
    assertEquals(0.0, summary.advanceBalance, 0.001)
    assertEquals(700.0, summary.pendingSubmissionAmount, 0.001)
    assertEquals(1, summary.pendingSubmissionCount)

    // Overpayment yields advance balance and zero outstanding
    val overpaid = PaymentCalculator.computeCustomerBalance(
      listOf(
        LedgerEntryDoc(id = "o1", customerId = "c1", entryType = "monthly_bill", amount = 1000.0, referenceId = "b1", status = "posted"),
        LedgerEntryDoc(id = "o2", customerId = "c1", entryType = "verified_payment", amount = 1600.0, referenceId = "p1", status = "verified"),
      ),
    )
    assertEquals(0.0, overpaid.outstandingBalance, 0.001)
    assertEquals(600.0, overpaid.advanceBalance, 0.001)
    assertEquals(-600.0, overpaid.netBalance, 0.001)
  }

  @Test
  fun generateMonthlyBill_usesCompletedDeliveriesAppliesAdvanceAndBlocksDuplicates() {
    val deliveries = listOf(
      DeliveryDoc(id = "d1", customerId = "c1", status = "delivered", bottlesDelivered = 6L, deliveryDate = "2026-12-05"),
      DeliveryDoc(id = "d2", customerId = "c1", status = "partially_delivered", bottlesDelivered = 4L, deliveryDate = "2026-12-12"),
      DeliveryDoc(id = "d3", customerId = "c1", status = "scheduled", bottlesDelivered = 5L, deliveryDate = "2026-12-15"),
      DeliveryDoc(id = "d4", customerId = "c1", status = "missed", bottlesDelivered = 2L, deliveryDate = "2026-12-18"),
      DeliveryDoc(id = "d5", customerId = "c1", status = "delivered", bottlesDelivered = 8L, deliveryDate = "2026-11-28"),
      DeliveryDoc(id = "d6", customerId = "c2", status = "delivered", bottlesDelivered = 9L, deliveryDate = "2026-12-10"),
    )

    // Missing rate blocked
    assertTrue(
      PaymentCalculator.generateMonthlyBill("c1", 0.0, "2026-12", deliveries, emptyList())
        is MonthlyBillGenerationResult.MissingCustomerRate,
    )

    // Invalid month blocked
    assertTrue(
      PaymentCalculator.generateMonthlyBill("c1", 150.0, "12-2026", deliveries, emptyList())
        is MonthlyBillGenerationResult.InvalidBillingMonth,
    )

    // Normal generation: 6 + 4 = 10 bottles × PKR 150 = PKR 1,500; advance 500 -> remaining 1,000
    val generated = PaymentCalculator.generateMonthlyBill(
      customerId = "c1",
      customerRate = 150.0,
      billingMonth = "2026-12",
      deliveries = deliveries,
      existingBills = emptyList(),
      availableAdvance = 500.0,
    ) as MonthlyBillGenerationResult.Success

    assertEquals("c1_2026-12", generated.bill.id)
    assertEquals(10L, generated.bill.totalBottles)
    assertEquals(150.0, generated.bill.appliedRate, 0.001)
    assertEquals(1500.0, generated.bill.totalAmount, 0.001)
    assertEquals(500.0, generated.bill.advanceAdjusted, 0.001)
    assertEquals(1000.0, generated.bill.remainingAmount, 0.001)
    assertEquals(0.0, generated.newAdvanceRemaining, 0.001)
    assertEquals("issued", generated.bill.status)

    // Full advance coverage marks bill paid and preserves excess advance
    val paidByAdv = PaymentCalculator.generateMonthlyBill(
      customerId = "c1",
      customerRate = 150.0,
      billingMonth = "2026-12",
      deliveries = deliveries,
      existingBills = emptyList(),
      availableAdvance = 2000.0,
    ) as MonthlyBillGenerationResult.Success
    assertEquals(0.0, paidByAdv.bill.remainingAmount, 0.001)
    assertEquals(500.0, paidByAdv.newAdvanceRemaining, 0.001)
    assertEquals("paid", paidByAdv.bill.status)

    // Duplicate bill blocked
    assertTrue(
      PaymentCalculator.generateMonthlyBill("c1", 150.0, "2026-12", deliveries, listOf(generated.bill))
        is MonthlyBillGenerationResult.DuplicateBill,
    )
  }

  @Test
  fun isDuplicateDigitalSubmission_blocksActiveDuplicatesButAllowsResubmitAfterRejection() {
    val existing = listOf(
      PaymentSubmissionDoc(id = "s1", referenceId = "s1", method = "easypaisa", transactionRef = "EP-111", status = "pending_verification"),
      PaymentSubmissionDoc(id = "s2", referenceId = "s2", method = "jazzcash", transactionRef = "JC-222", status = "rejected"),
    )
    assertTrue(PaymentCalculator.isDuplicateDigitalSubmission(existing, DigitalPaymentMethod.EASYPAISA, "ep-111", "new_ref"))
    assertTrue(PaymentCalculator.isDuplicateDigitalSubmission(existing, DigitalPaymentMethod.EASYPAISA, "EP-999", "s1"))
    assertFalse(PaymentCalculator.isDuplicateDigitalSubmission(existing, DigitalPaymentMethod.JAZZCASH, "JC-222", "new_jc"))
    assertFalse(PaymentCalculator.isDuplicateDigitalSubmission(existing, DigitalPaymentMethod.JAZZCASH, "JC-333", "new_jc_2"))
  }

  @Test
  fun reconcileRiderHandover_separatesDailySaleAndMonthlyBillCashAndDetectsDiscrepancy() {
    val collections = listOf(
      CashCollectionDoc(id = "c1", referenceId = "c1", riderId = "r1", customerId = "u1", collectionType = "daily_sale", cashReceivedFlag = true, amountReceived = 450.0, paymentDate = "2026-12-21"),
      CashCollectionDoc(id = "c1_dup", referenceId = "c1", riderId = "r1", customerId = "u1", collectionType = "daily_sale", cashReceivedFlag = true, amountReceived = 450.0, paymentDate = "2026-12-21"),
      CashCollectionDoc(id = "c2", referenceId = "c2", riderId = "r1", customerId = "u2", collectionType = "monthly_bill", cashReceivedFlag = true, amountReceived = 2000.0, paymentDate = "2026-12-21"),
      CashCollectionDoc(id = "c3", referenceId = "c3", riderId = "r1", customerId = "u3", collectionType = "daily_sale", cashReceivedFlag = false, amountReceived = 300.0, paymentDate = "2026-12-21"),
      CashCollectionDoc(id = "c4", referenceId = "c4", riderId = "r2", customerId = "u4", collectionType = "monthly_bill", cashReceivedFlag = true, amountReceived = 900.0, paymentDate = "2026-12-21"),
    )

    val balanced = PaymentCalculator.reconcileRiderHandover("r1", "2026-12-21", collections, 2450.0)
    assertEquals(450.0, balanced.dailySaleCash, 0.001)
    assertEquals(2000.0, balanced.monthlyBillCash, 0.001)
    assertEquals(2450.0, balanced.totalExpected, 0.001)
    assertEquals(0.0, balanced.differenceAmount, 0.001)
    assertTrue(balanced.isBalanced)
    assertEquals(2, balanced.customerCollections.size)

    val shortage = PaymentCalculator.reconcileRiderHandover("r1", "2026-12-21", collections, 2200.0)
    assertTrue(shortage.hasShortage)
    assertEquals(-250.0, shortage.differenceAmount, 0.001)

    val surplus = PaymentCalculator.reconcileRiderHandover("r1", "2026-12-21", collections, 2600.0)
    assertTrue(surplus.hasSurplus)
    assertEquals(150.0, surplus.differenceAmount, 0.001)
  }

  @Test
  fun riderViewModel_preventsDuplicateCashCollectionWithSameReferenceId() = runTest {
    var calls = 0
    val fakeProfile = object : RiderRepository {
      override fun observeRiderProfile(uid: String): Flow<RiderProfileDoc?> = flowOf(null)
      override suspend fun updateOwnDutyStatus(dutyStatus: String, loadedFullBottles: Long?) =
        Result.success(DutyPersistResult(true, true, 1L))
    }
    val fakeOps = object : RiderOperationsRepository {
      override fun observeAssignedDeliveries(riderId: String): Flow<List<DeliveryDoc>> = flowOf(emptyList())
      override fun observeAssignedOrders(riderId: String): Flow<List<OrderDoc>> = flowOf(emptyList())
      override fun observeRiderExchangeTransactions(riderId: String): Flow<List<BottleExchangeTransactionDoc>> = flowOf(emptyList())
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
      ) = Result.success(DeliveryWriteResult(true, 1L))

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
      ) = Result.success(BottleTxWriteResult(referenceId))

      override suspend fun recordExtraOrEmptyBalanceUpdate(
        customerId: String,
        extraFullGiven: Long,
        emptiesReturned: Long,
      ) = Result.success(Unit)
    }
    val fakeCash = object : RiderCashRepository {
      override fun observeRiderCashCollections(riderId: String): Flow<List<CashCollectionDoc>> = flowOf(emptyList())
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
      ): Result<CashCollectionWriteResult> {
        calls += 1
        return Result.success(CashCollectionWriteResult(referenceId))
      }
    }

    val vm = RiderViewModel("r1", fakeProfile, fakeOps, riderCashRepo = fakeCash)
    val item = RiderDeliveryItem(
      deliveryId = "del_cash",
      customerId = "cust_1",
      orderId = "ord_1",
      shortCode = "DELCASH",
      customerLabel = "Ali Khan",
      deliveryAddress = "Street 1",
      area = "North",
      landmark = "",
      deliveryDate = "2026-12-21",
      requestedQuantity = 2L,
      bottlesDelivered = 2L,
      emptiesCollected = 2L,
      extraFullBottles = 0L,
      timeSlot = "09:00 AM",
      customerNote = "",
      previousIssueNote = null,
      deliveryNote = "",
      failedReason = null,
      failedOtherNote = null,
      deliveryPhotoUrl = null,
      deliveredAtMillis = null,
      status = RiderDeliveryStatus.DELIVERED,
      updatedAtMillis = 100L,
    )

    vm.submitCashCollection(item, CashCollectionType.DAILY_SALE, true, 300.0, "2026-12-21", "Paid", "cash_fixed_1")
    advanceUntilIdle()
    vm.submitCashCollection(item, CashCollectionType.DAILY_SALE, true, 300.0, "2026-12-21", "Dup", "cash_fixed_1")
    advanceUntilIdle()

    assertEquals(1, calls)
    assertTrue(vm.actionState.value.bannerMessage?.contains("Duplicate payment collection ignored") == true)
  }

  @Test
  fun paymentStatusChip_andDigitalSubmissionDialog_submitPendingVerificationPayload() {
    var capturedMethod: DigitalPaymentMethod? = null
    var capturedRef = ""
    var capturedAmount = 0.0

    composeTestRule.setContent {
      AquaFlowTheme {
        PaymentStatusChip(statusWire = "pending_verification")
        DigitalPaymentSubmissionDialog(
          customerId = "cust_99",
          defaultBillingMonth = "2026-12",
          onConfirm = { method, txRef, amount, _, _, _, _, _ ->
            capturedMethod = method
            capturedRef = txRef
            capturedAmount = amount
          },
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithText("Pending Verification").assertIsDisplayed()
    composeTestRule.onNodeWithTag("payment_method_jazzcash").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("digital_payment_txref_input").performScrollTo().performTextInput("JC-778899")
    composeTestRule.onNodeWithTag("digital_payment_amount_input").performScrollTo().performTextInput("1500")
    composeTestRule.onNodeWithTag("digital_payment_submit_button").performClick()

    assertEquals(DigitalPaymentMethod.JAZZCASH, capturedMethod)
    assertEquals("JC-778899", capturedRef)
    assertEquals(1500.0, capturedAmount, 0.001)
  }

  @Test
  fun customerPaymentsHubScreen_displaysBalancesPendingBannerAndTabs() {
    composeTestRule.setContent {
      AquaFlowTheme {
        CustomerPaymentsHubScreen(
          customerId = "cust_1",
          customerDoc = CustomerProfileDoc(uid = "cust_1", fullName = "Amina", bottleRate = 150.0, paymentPlan = "monthly"),
          summary = CustomerFinancialSummary(
            outstandingBalance = 1800.0,
            advanceBalance = 0.0,
            pendingSubmissionAmount = 600.0,
            pendingSubmissionCount = 1,
          ),
          selectedTab = CustomerPaymentsTab.BILLS,
          onSelectTab = {},
          billsState = UiState.Success(
            listOf(
              MonthlyBillDoc(
                id = "cust_1_2026-12",
                customerId = "cust_1",
                billingMonth = "2026-12",
                totalBottles = 12L,
                appliedRate = 150.0,
                totalAmount = 1800.0,
                remainingAmount = 1800.0,
                status = "issued",
              ),
            ),
          ),
          paymentsState = UiState.Success(emptyList<PaymentDoc>()),
          submissionsState = UiState.Success(emptyList()),
          ledgerState = UiState.Success(emptyList()),
          isSubmitting = false,
          bannerMessage = null,
          isBannerError = false,
          onDismissBanner = {},
          onSubmitDigitalPayment = { _, _, _, _, _, _, _, _ -> },
        )
      }
    }

    composeTestRule.onNodeWithTag("customer_balance_summary_card").assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithText("PKR 1,800").fetchSemanticsNodes().isNotEmpty())
    composeTestRule.onNodeWithText("PKR 150 / bottle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("submit_digital_payment_button").assertIsDisplayed()
    composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("monthly_bill_card_2026-12"))
    composeTestRule.onNodeWithTag("monthly_bill_card_2026-12").assertIsDisplayed()
  }

  @Test
  fun riderCashCollectionDialog_separatesTypesAndShowsNoRateOrBalance() {
    var capturedType: CashCollectionType? = null
    var capturedAmount = 0.0
    var capturedDate = ""

    composeTestRule.setContent {
      AquaFlowTheme {
        RiderCashCollectionDialog(
          deliveryId = "del_42",
          customerLabel = "House 14, Block C",
          onConfirm = { type, received, amount, date, _, _ ->
            capturedType = type
            capturedAmount = if (received) amount else 0.0
            capturedDate = date
          },
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("rider_cash_type_daily_sale").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("rider_cash_type_monthly_bill").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("rider_cash_amount_input").performScrollTo().performTextInput("1200")
    composeTestRule.onNodeWithTag("rider_cash_date_input").performScrollTo().performTextReplacement("2026-12-21")
    assertTrue(composeTestRule.onAllNodesWithText("Outstanding", substring = true).fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithText("/ bottle", substring = true).fetchSemanticsNodes().isEmpty())

    composeTestRule.onNodeWithTag("rider_cash_confirm_button").performClick()
    assertEquals(CashCollectionType.MONTHLY_BILL, capturedType)
    assertEquals(1200.0, capturedAmount, 0.001)
    assertEquals("2026-12-21", capturedDate)
  }

  @Test
  fun ownerPaymentsConsole_handoverDisplaysSeparateDailyAndMonthlyTotals() {
    val collections = listOf(
      CashCollectionDoc(
        id = "col1",
        referenceId = "col1",
        riderId = "rider_123456",
        customerId = "c1",
        customerDisplayName = "Ali",
        collectionType = "daily_sale",
        cashReceivedFlag = true,
        amountReceived = 750.0,
        paymentDate = "2026-12-21",
      ),
      CashCollectionDoc(
        id = "col2",
        referenceId = "col2",
        riderId = "rider_123456",
        customerId = "c2",
        customerDisplayName = "Sara",
        collectionType = "monthly_bill",
        cashReceivedFlag = true,
        amountReceived = 2500.0,
        paymentDate = "2026-12-21",
      ),
    )

    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerPaymentsConsoleContent(
          ownerName = "Plant Owner",
          selectedTab = OwnerConsoleTab.HANDOVER,
          actionState = OwnerActionState(),
          customers = emptyList(),
          submissions = emptyList(),
          cashCollections = collections,
          monthlyBills = emptyList(),
          handovers = emptyList(),
          onSelectTab = {},
          onDismissBanner = {},
          onVerifySubmission = { _, _ -> },
          onRejectSubmission = { _, _ -> },
          onUpdateRate = { _, _ -> },
          onGenerateBill = { _, _, _ -> },
          onSubmitHandover = { _, _, _, _ -> },
          onSignOut = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("owner_handover_date_input").performTextReplacement("2026-12-21")
    composeTestRule.onNodeWithTag("owner_handover_daily_sale_total").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Daily Bottle Sale Cash").assertIsDisplayed()
    composeTestRule.onNodeWithText("PKR 750").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_handover_monthly_bill_total").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Monthly Bill Cash").assertIsDisplayed()
    composeTestRule.onNodeWithText("PKR 2,500").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_handover_total_expected").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("PKR 3,250").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_sign_out_button").assertIsDisplayed()
  }
}
