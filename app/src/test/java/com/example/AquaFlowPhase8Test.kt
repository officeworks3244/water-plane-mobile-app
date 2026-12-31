package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.components.BottleExchangeActionDialog
import com.example.components.BottleExchangeActionMode
import com.example.components.StartDutyDialog
import com.example.models.BottleExchangeTransactionDoc
import com.example.models.CustomerBottleBalanceView
import com.example.models.DeliveryDoc
import com.example.models.OrderDoc
import com.example.models.OrderNotesCodec
import com.example.models.RiderDeliveryItem
import com.example.models.RiderDeliveryStatus
import com.example.models.RiderProfileDoc
import com.example.models.RiderStockSummary
import com.example.models.UiState
import com.example.models.generateBottleTxReference
import com.example.repositories.BottleTxWriteResult
import com.example.repositories.DeliveryWriteResult
import com.example.repositories.DutyPersistResult
import com.example.repositories.RiderOperationsRepository
import com.example.repositories.RiderRepository
import com.example.ui.screens.rider.RiderDeliveryDetailsScreen
import com.example.ui.screens.rider.RiderStockTab
import com.example.ui.theme.AquaFlowTheme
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
import org.junit.Assert.assertNull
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
class AquaFlowPhase8Test {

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
  fun orderNotesCodec_roundTripsSanitizedSnapshotAndStaysBackwardsCompatible() {
    val encoded = OrderNotesCodec.format(
      deliveryDate = "2026-12-25",
      deliveryAddress = "House 9, Street 3, Canal View",
      customerNote = "Leave by porch",
      customerName = "Usman Tariq",
      area = "Canal View",
      landmark = "Blue Mosque Gate",
    )
    val parsed = OrderNotesCodec.parse(encoded)
    assertEquals("Usman Tariq", parsed.customerName)
    assertEquals("Canal View", parsed.area)
    assertEquals("Blue Mosque Gate", parsed.landmark)
    assertEquals("2026-12-25", parsed.deliveryDate)
    assertEquals("House 9, Street 3, Canal View", parsed.deliveryAddress)
    assertEquals("Leave by porch", parsed.customerNote)

    // Backwards compatibility with legacy Phase 05 formatted notes
    val legacy = OrderNotesCodec.parse("Date: 2026-12-20 | Addr: Block A | Note: Call gate")
    assertEquals("", legacy.customerName)
    assertEquals("", legacy.area)
    assertEquals("", legacy.landmark)
    assertEquals("2026-12-20", legacy.deliveryDate)
    assertEquals("Block A", legacy.deliveryAddress)
    assertEquals("Call gate", legacy.customerNote)
  }

  @Test
  fun riderDeliveryItem_prefersExplicitNonPiiSnapshotFieldsAndIncludesPartiallyDeliveredWireStatus() {
    val delivery = DeliveryDoc(
      id = "del_p8_001",
      customerId = "cust_999",
      riderId = "rider_111",
      orderId = "ord_p8_001",
      requestedQuantity = 5L,
      bottlesDelivered = 3L,
      emptiesCollected = 1L,
      extraFullBottles = 2L,
      customerDisplayName = "Sara Ahmed",
      deliveryAddress = "Flat 4B, Garden Heights",
      deliveryArea = "Garden Town",
      deliveryLandmark = "Opposite Central Mall",
      deliveryDate = "2026-12-21",
      previousDeliveryNote = "Customer owed 1 empty",
      deliveryNote = "Partial drop — 2 remaining",
      deliveryPhotoUrl = "content://picker/123",
      status = "partially_delivered",
    )
    val mapped = RiderDeliveryItem.fromFirestore(delivery, linkedOrder = null, riderAssignedArea = "Fallback Area")
    assertEquals("Sara Ahmed", mapped.customerLabel)
    assertEquals("Flat 4B, Garden Heights", mapped.deliveryAddress)
    assertEquals("Garden Town", mapped.area)
    assertEquals("Opposite Central Mall", mapped.landmark)
    assertEquals("2026-12-21", mapped.deliveryDate)
    assertEquals("Customer owed 1 empty", mapped.previousIssueNote)
    assertEquals("Partial drop — 2 remaining", mapped.deliveryNote)
    assertEquals(RiderDeliveryStatus.PARTIALLY_DELIVERED, mapped.status)
    assertEquals(2L, mapped.extraFullBottles)
  }

  @Test
  fun customerBottleBalance_deduplicatesByReferenceIdAndTracksExtraAndLaterReturns() {
    val deliveries = listOf(
      DeliveryDoc(
        id = "d1",
        customerId = "c1",
        status = "delivered",
        bottlesDelivered = 4L,
        emptiesCollected = 2L,
        extraFullBottles = 2L,
      ),
      DeliveryDoc(
        id = "d2",
        customerId = "c1",
        status = "partially_delivered",
        bottlesDelivered = 2L,
        emptiesCollected = 2L,
        extraFullBottles = 0L,
      ),
      // Another customer's delivery must be excluded
      DeliveryDoc(id = "d3", customerId = "c2", status = "delivered", bottlesDelivered = 9L, emptiesCollected = 0L),
    )
    val duplicateRef = "ret_c1_d1_100"
    val txs = listOf(
      BottleExchangeTransactionDoc(
        id = "ext_c1_d1_200",
        referenceId = "ext_c1_d1_200",
        customerId = "c1",
        riderId = "r1",
        txType = "extra_full_issued",
        fullDelivered = 1L,
        extraFullIssued = 1L,
      ),
      BottleExchangeTransactionDoc(
        id = duplicateRef,
        referenceId = duplicateRef,
        customerId = "c1",
        riderId = "r1",
        txType = "empty_return",
        emptiesReturned = 2L,
      ),
      // Exact duplicate referenceId must NOT be double counted
      BottleExchangeTransactionDoc(
        id = "copy_$duplicateRef",
        referenceId = duplicateRef,
        customerId = "c1",
        riderId = "r1",
        txType = "empty_return",
        emptiesReturned = 2L,
      ),
    )

    val balance = CustomerBottleBalanceView.computeForCustomer("c1", "Sara Ahmed", deliveries, txs)
    assertEquals(6L, balance.totalFullDelivered)
    assertEquals(4L, balance.totalEmptiesAtDelivery)
    assertEquals(3L, balance.extraFullBottlesIssued) // 2 shortfall + 1 tx extra
    assertEquals(2L, balance.laterEmptyReturns) // duplicate ignored!
    assertEquals(1L, balance.netPendingEmptyBottles) // (6 + 1) - 4 - 2 = 1
  }

  @Test
  fun riderStockSummary_reconcilesAllSevenFieldsWithDutyStartLoadAndTransactions() {
    val items = listOf(
      sampleItem("s1", requested = 5L, delivered = 5L, empties = 3L, status = RiderDeliveryStatus.DELIVERED),
      sampleItem("s2", requested = 3L, delivered = 0L, empties = 0L, status = RiderDeliveryStatus.FAILED),
    )
    val txs = listOf(
      BottleExchangeTransactionDoc(
        id = "ext_1",
        referenceId = "ext_1",
        customerId = "cust_s1",
        riderId = "r1",
        txType = "extra_full_issued",
        fullDelivered = 2L,
        extraFullIssued = 2L,
      ),
      BottleExchangeTransactionDoc(
        id = "ret_1",
        referenceId = "ret_1",
        customerId = "cust_s1",
        riderId = "r1",
        txType = "empty_return",
        emptiesReturned = 4L,
      ),
      // Duplicate ref must not double count
      BottleExchangeTransactionDoc(
        id = "ret_1_dup",
        referenceId = "ret_1",
        customerId = "cust_s1",
        riderId = "r1",
        txType = "empty_return",
        emptiesReturned = 4L,
      ),
    )

    val summary = RiderStockSummary.compute(items, dutyStartLoadedBottles = 20L, transactions = txs)
    assertTrue(summary.loadedFromDutyStart)
    assertEquals(20L, summary.fullBottlesLoaded)
    assertEquals(5L, summary.fullBottlesDelivered)
    assertEquals(3L, summary.fullBottlesReturned)
    assertEquals(3L, summary.emptyBottlesCollected)
    assertEquals(4L, summary.extraFullBottlesIssued) // 2 delivery shortfall + 2 tx extra
    assertEquals(4L, summary.extraEmptyBottlesReturned)
    assertEquals(10L, summary.remainingFullBottles) // 20 - 5 - 3 - 2 = 10
    assertTrue(summary.isReconciled)

    // Oversold load flags isReconciled == false and clamps remaining >= 0
    val over = RiderStockSummary.compute(items, dutyStartLoadedBottles = 4L, transactions = txs)
    assertEquals(0L, over.remainingFullBottles)
    assertFalse(over.isReconciled)
  }

  @Test
  fun generateBottleTxReference_isSanitizedAndDeterministic() {
    val ref = generateBottleTxReference("ret", "cust-123!@", "del/456", salt = 999L)
    assertEquals("ret_cust123_del456_999", ref)
  }

  @Test
  fun startDutyDialog_allowsBlankOptionalOrValidCount() {
    var result: Long? = -1L
    composeTestRule.setContent {
      AquaFlowTheme {
        StartDutyDialog(
          onConfirm = { result = it },
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("start_duty_confirm_button").performClick()
    assertNull(result)

    composeTestRule.onNodeWithTag("start_duty_loaded_bottles_input").performTextInput("18")
    composeTestRule.onNodeWithTag("start_duty_confirm_button").performClick()
    assertEquals(18L, result)
  }

  @Test
  fun bottleExchangeActionDialog_validatesQuantityAndDisplaysIdempotentRef() {
    var capturedQty = 0L
    var capturedNote = ""
    var capturedRef = ""

    composeTestRule.setContent {
      AquaFlowTheme {
        BottleExchangeActionDialog(
          mode = BottleExchangeActionMode.EMPTY_RETURN,
          customerId = "cust_42",
          customerLabel = "Sara Ahmed",
          deliveryId = "del_9",
          pendingEmpties = 3L,
          onConfirm = { qty, note, ref ->
            capturedQty = qty
            capturedNote = note
            capturedRef = ref
          },
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("bottle_exchange_reference_text").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("bottle_exchange_confirm_button").performClick()
    composeTestRule.onNodeWithText("Enter a valid quantity between 1 and 200.").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("bottle_exchange_qty_input").performScrollTo().performTextInput("2")
    composeTestRule.onNodeWithTag("bottle_exchange_note_input").performScrollTo().performTextInput("Evening pickup")
    composeTestRule.onNodeWithTag("bottle_exchange_confirm_button").performClick()

    assertEquals(2L, capturedQty)
    assertEquals("Evening pickup", capturedNote)
    assertTrue(capturedRef.startsWith("ret_cust42_del9_"))
  }

  @Test
  fun riderViewModel_preventsDuplicateTransactionSubmissionWithSameReferenceId() = runTest {
    var repoCreateCalls = 0
    val fakeProfileRepo = object : RiderRepository {
      override fun observeRiderProfile(uid: String): Flow<RiderProfileDoc?> = flowOf(null)
      override suspend fun updateOwnDutyStatus(dutyStatus: String, loadedFullBottles: Long?): Result<DutyPersistResult> =
        Result.success(DutyPersistResult(true, true, 100L))
    }
    val fakeOpsRepo = object : RiderOperationsRepository {
      override fun observeAssignedDeliveries(riderId: String): Flow<List<DeliveryDoc>> = flowOf(emptyList())
      override fun observeAssignedOrders(riderId: String): Flow<List<OrderDoc>> = flowOf(emptyList())
      override fun observeRiderExchangeTransactions(riderId: String): Flow<List<BottleExchangeTransactionDoc>> =
        flowOf(emptyList())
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
      ): Result<DeliveryWriteResult> = Result.success(DeliveryWriteResult(true, 100L))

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
      ): Result<BottleTxWriteResult> {
        repoCreateCalls += 1
        return Result.success(BottleTxWriteResult(referenceId = referenceId))
      }

      override suspend fun recordExtraOrEmptyBalanceUpdate(
        customerId: String,
        extraFullGiven: Long,
        emptiesReturned: Long,
      ): Result<Unit> = Result.success(Unit)
    }

    val vm = RiderViewModel("r1", fakeProfileRepo, fakeOpsRepo)
    val item = sampleItem("d1", 4L, 4L, 2L, RiderDeliveryStatus.DELIVERED)

    vm.recordLaterEmptyBottleReturn(item, emptiesReturned = 2L, note = "First", referenceId = "ret_fixed_1")
    advanceUntilIdle()
    vm.recordLaterEmptyBottleReturn(item, emptiesReturned = 2L, note = "Duplicate", referenceId = "ret_fixed_1")
    advanceUntilIdle()

    assertEquals(1, repoCreateCalls)
    assertTrue(vm.actionState.value.bannerMessage?.contains("Duplicate transaction ignored") == true)
  }

  @Test
  fun riderDeliveryDetails_showsBalanceCardLandmarkAndExtraFullButton() {
    val item = sampleItem("d_ui", requested = 4L, delivered = 4L, empties = 2L, status = RiderDeliveryStatus.DELIVERED)
    val balance = CustomerBottleBalanceView(
      customerId = item.customerId,
      customerLabel = item.customerLabel,
      totalFullDelivered = 4L,
      totalEmptiesAtDelivery = 2L,
      extraFullBottlesIssued = 2L,
      laterEmptyReturns = 0L,
      netPendingEmptyBottles = 2L,
    )

    composeTestRule.setContent {
      AquaFlowTheme {
        RiderDeliveryDetailsScreen(
          item = item,
          customerBottleBalance = balance,
          isUpdating = false,
          bannerMessage = null,
          isBannerError = false,
          onDismissBanner = {},
          onMarkOutForDelivery = {},
          onCompleteDelivery = { _, _, _, _, _, _, _ -> },
          onMarkFailed = { _, _ -> },
          onRecordExtraFullBottles = { _, _, _ -> },
          onRecordEmptyReturn = { _, _, _ -> },
          onBack = {},
        )
      }
    }

    composeTestRule.onNodeWithText("Near City Park").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_bottle_balance_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("rider_issue_extra_full_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("rider_record_empty_return_button").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun riderStockTab_showsReconciliationBadgeAndExtraEmptiesTile() {
    val items = listOf(sampleItem("s1", requested = 5L, delivered = 5L, empties = 3L, status = RiderDeliveryStatus.DELIVERED))
    val summary = RiderStockSummary.compute(items, dutyStartLoadedBottles = 10L)

    composeTestRule.setContent {
      AquaFlowTheme {
        RiderStockTab(
          deliveriesState = UiState.Success(items),
          stockSummary = summary,
        )
      }
    }

    composeTestRule.onNodeWithTag("stock_reconciliation_badge").assertIsDisplayed()
    composeTestRule.onNodeWithText("Reconciled").assertIsDisplayed()
    composeTestRule.onNodeWithTag("stock_extra_empties_tile").performScrollTo().assertIsDisplayed()
  }

  private fun sampleItem(
    id: String,
    requested: Long,
    delivered: Long,
    empties: Long,
    status: RiderDeliveryStatus,
  ) = RiderDeliveryItem(
    deliveryId = id,
    customerId = "cust_$id",
    orderId = "ord_$id",
    shortCode = id.take(8).uppercase(),
    customerLabel = "Customer #${id.take(4).uppercase()}",
    deliveryAddress = "House 12, Street 5, Model Town",
    area = "Model Town",
    landmark = "Near City Park",
    deliveryDate = "2026-12-21",
    requestedQuantity = requested,
    bottlesDelivered = delivered,
    emptiesCollected = empties,
    extraFullBottles = (delivered - empties).coerceAtLeast(0L),
    timeSlot = "09:00 AM – 11:00 AM",
    customerNote = "Ring bell twice",
    previousIssueNote = null,
    deliveryNote = "",
    failedReason = null,
    failedOtherNote = null,
    deliveryPhotoUrl = null,
    deliveredAtMillis = null,
    status = status,
    updatedAtMillis = 1_700_000_000_000L,
  )
}
