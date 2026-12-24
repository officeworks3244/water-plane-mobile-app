package com.example

import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.MonthlyBillGenerationResult
import com.example.models.PaymentCalculator
import com.example.models.CustomerFinancialSummary
import com.example.models.UiState
import com.example.models.defaultBillDueDate
import com.example.models.previousYearMonthKarachi
import com.example.ui.screens.customer.payments.CustomerPaymentsHubScreen
import com.example.ui.screens.owner.OwnerPaymentsConsoleContent
import com.example.ui.theme.AquaFlowTheme
import com.example.viewmodels.CustomerPaymentsTab
import com.example.viewmodels.OwnerActionState
import com.example.viewmodels.OwnerConsoleTab
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h1200dp")
class MonthlyBillingTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun previousYearMonthKarachi_handlesUtcYearRollover() {
    val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
      timeZone = TimeZone.getTimeZone("UTC")
    }
    val dec31Utc = iso.parse("2026-12-31T19:05:00Z")!!.time
    assertEquals("2026-12", previousYearMonthKarachi(dec31Utc))
    assertEquals("2027-01-10", defaultBillDueDate("2026-12"))
  }

  @Test
  fun generateMonthlyBill_includesPreviousBalanceAdjustmentsVerifiedPaymentsAndAdvance() {
    val res = PaymentCalculator.generateMonthlyBill(
      customerId = "cust_1",
      customerName = "Ayesha",
      customerRate = 150.0,
      billingMonth = "2026-11",
      deliveries = listOf(
        DeliveryDoc(id = "d1", customerId = "cust_1", deliveryDate = "2026-11-05", bottlesDelivered = 10, status = "delivered"),
        DeliveryDoc(id = "d2", customerId = "cust_1", deliveryDate = "2026-11-12", bottlesDelivered = 2, status = "partially_delivered"),
        DeliveryDoc(id = "d3", customerId = "cust_1", deliveryDate = "2026-11-18", bottlesDelivered = 5, status = "missed"),
      ),
      existingBills = emptyList(),
      verifiedPaymentsForMonth = 800.0,
      availableAdvance = 200.0,
      previousOutstandingBalance = 500.0,
      adjustmentsAmount = -100.0,
      generationSource = "manual_retry",
    )

    assertTrue(res is MonthlyBillGenerationResult.Success)
    val bill = (res as MonthlyBillGenerationResult.Success).bill
    assertEquals(12L, bill.totalBottles)
    assertEquals(1800.0, bill.totalAmount, 0.001)
    assertEquals(500.0, bill.previousOutstandingBalance, 0.001)
    assertEquals(-100.0, bill.adjustmentsAmount, 0.001)
    assertEquals(2200.0, bill.finalPayableAmount, 0.001)
    assertEquals(800.0, bill.paidAmount, 0.001)
    assertEquals(200.0, bill.advanceAdjusted, 0.001)
    assertEquals(1200.0, bill.remainingAmount, 0.001)
    assertEquals("issued", bill.status)
    assertEquals("2026-12-10", bill.dueDate)
  }

  @Test
  fun generateMonthlyBill_handlesZeroDeliveriesAndDuplicates() {
    val noDel = PaymentCalculator.generateMonthlyBill(
      customerId = "cust_1",
      customerRate = 100.0,
      billingMonth = "2026-11",
      deliveries = emptyList(),
      existingBills = emptyList(),
    )
    assertTrue(noDel is MonthlyBillGenerationResult.NoCompletedDeliveries)

    val carry = PaymentCalculator.generateMonthlyBill(
      customerId = "cust_1",
      customerRate = 100.0,
      billingMonth = "2026-11",
      deliveries = emptyList(),
      existingBills = emptyList(),
      previousOutstandingBalance = 450.0,
    )
    assertTrue(carry is MonthlyBillGenerationResult.Success)
    assertEquals(450.0, (carry as MonthlyBillGenerationResult.Success).bill.finalPayableAmount, 0.001)

    val dup = PaymentCalculator.generateMonthlyBill(
      customerId = "cust_1",
      customerRate = 100.0,
      billingMonth = "2026-11",
      deliveries = listOf(
        DeliveryDoc(id = "d1", customerId = "cust_1", deliveryDate = "2026-11-01", bottlesDelivered = 2, status = "delivered"),
      ),
      existingBills = listOf(MonthlyBillDoc(id = "cust_1_2026-11", customerId = "cust_1", billingMonth = "2026-11")),
    )
    assertTrue(dup is MonthlyBillGenerationResult.DuplicateBill)
  }

  @Test
  fun computeMonthlyTotals_andUiDisplay_workAccurately() {
    val bills = listOf(
      MonthlyBillDoc(
        id = "c1_2026-11",
        customerId = "c1",
        customerName = "Ayesha",
        billingMonth = "2026-11",
        totalBottles = 10,
        appliedRate = 150.0,
        totalAmount = 1500.0,
        previousOutstandingBalance = 300.0,
        paidAmount = 800.0,
        adjustmentsAmount = -100.0,
        finalPayableAmount = 1700.0,
        remainingAmount = 900.0,
        dueDate = "2026-12-10",
        generationSource = "scheduled",
        status = "issued",
      ),
      MonthlyBillDoc(
        id = "c2_2026-11",
        customerId = "c2",
        customerName = "Usman",
        billingMonth = "2026-11",
        totalBottles = 6,
        appliedRate = 100.0,
        totalAmount = 600.0,
        paidAmount = 600.0,
        finalPayableAmount = 600.0,
        remainingAmount = 0.0,
        status = "paid",
      ),
    )

    val totals = PaymentCalculator.computeMonthlyTotals(bills, "2026-11")
    assertEquals(2, totals.billCount)
    assertEquals(1, totals.paidCount)
    assertEquals(1, totals.unpaidCount)
    assertEquals(16L, totals.totalBottles)
    assertEquals(2300.0, totals.totalFinalPayable, 0.001)
    assertEquals(1400.0, totals.totalCollected, 0.001)
    assertEquals(900.0, totals.totalRemaining, 0.001)

    composeTestRule.setContent {
      AquaFlowTheme {
        CustomerPaymentsHubScreen(
          customerId = "c1",
          customerDoc = CustomerProfileDoc(uid = "c1", fullName = "Ayesha", bottleRate = 150.0),
          summary = CustomerFinancialSummary(outstandingBalance = 900.0),
          selectedTab = CustomerPaymentsTab.BILLS,
          onSelectTab = {},
          billsState = UiState.Success(listOf(bills.first())),
          paymentsState = UiState.Empty,
          submissionsState = UiState.Empty,
          ledgerState = UiState.Empty,
          isSubmitting = false,
          bannerMessage = null,
          isBannerError = false,
          onDismissBanner = {},
          onSubmitDigitalPayment = { _, _, _, _, _, _, _, _ -> },
        )
      }
    }

    composeTestRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("monthly_bill_card_2026-11"))
    composeTestRule.onNodeWithTag("monthly_bill_card_2026-11").assertIsDisplayed()
    composeTestRule.onNodeWithText("Previous Balance").assertIsDisplayed()
    composeTestRule.onNodeWithText("Final Payable").assertIsDisplayed()
    composeTestRule.onNodeWithText("Verified Paid").assertIsDisplayed()
    composeTestRule.onNodeWithText("Due Date").assertIsDisplayed()
  }

  @Test
  fun ownerBillingTab_showsSummaryCardAndBatchRetryButton() {
    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerPaymentsConsoleContent(
          ownerName = "Plant Owner",
          selectedTab = OwnerConsoleTab.BILLING,
          actionState = OwnerActionState(),
          customers = listOf(CustomerProfileDoc(uid = "c1", fullName = "Ayesha", bottleRate = 150.0)),
          submissions = emptyList(),
          cashCollections = emptyList(),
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

    composeTestRule.onNodeWithTag("owner_billing_summary_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_generate_month_batch_button").performScrollTo().assertIsDisplayed()
  }
}
