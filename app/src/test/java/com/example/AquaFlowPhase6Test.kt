package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.models.BottleExchangeSummary
import com.example.models.BottleExchangeTransactionDoc
import com.example.models.DeliveryDoc
import com.example.models.FailedDeliveryReason
import com.example.models.OrderDoc
import com.example.models.OrderNotesCodec
import com.example.models.RiderDashboardMetrics
import com.example.models.RiderDeliveryFilter
import com.example.models.RiderDeliveryItem
import com.example.models.RiderDeliveryStatus
import com.example.models.RiderProfileDoc
import com.example.models.RiderStockSummary
import com.example.models.UiState
import com.example.models.UserDocument
import com.example.repositories.BottleTxWriteResult
import com.example.repositories.DeliveryWriteResult
import com.example.repositories.DutyPersistResult
import com.example.repositories.RiderOperationsRepository
import com.example.repositories.RiderRepository
import com.example.ui.screens.rider.RiderAssignedDeliveriesTab
import com.example.ui.screens.rider.RiderDashboardTab
import com.example.ui.screens.rider.RiderDeliveryDetailsScreen
import com.example.ui.screens.rider.RiderPortalScreen
import com.example.ui.screens.rider.RiderStockTab
import com.example.ui.theme.AquaFlowTheme
import com.example.viewmodels.RiderViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AquaFlowPhase6Test {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun bottleExchange_calculatesBalancedExtraRecoveredAndClampsNegative() {
    val balanced = BottleExchangeSummary.calculate(fullDelivered = 4L, emptiesCollected = 4L)
    assertEquals(0L, balanced.extraFullBottlesGiven)
    assertEquals(0L, balanced.previousEmptiesRecovered)

    val extra = BottleExchangeSummary.calculate(fullDelivered = 5L, emptiesCollected = 2L)
    assertEquals(3L, extra.extraFullBottlesGiven)
    assertEquals(0L, extra.previousEmptiesRecovered)

    val recovered = BottleExchangeSummary.calculate(fullDelivered = 2L, emptiesCollected = 4L)
    assertEquals(0L, recovered.extraFullBottlesGiven)
    assertEquals(2L, recovered.previousEmptiesRecovered)

    val clamped = BottleExchangeSummary.calculate(fullDelivered = -3L, emptiesCollected = -1L)
    assertEquals(0L, clamped.fullDelivered)
    assertEquals(0L, clamped.emptiesCollected)
    assertEquals(0L, clamped.extraFullBottlesGiven)
  }

  @Test
  fun deliveryStatusResolve_handlesAllStatesAndPartialRule() {
    val order = OrderDoc(id = "ord1", bottleQuantity = 4L)

    assertEquals(
      RiderDeliveryStatus.SCHEDULED,
      RiderDeliveryStatus.resolve(DeliveryDoc(id = "d1", status = "scheduled"), order),
    )
    assertEquals(
      RiderDeliveryStatus.OUT_FOR_DELIVERY,
      RiderDeliveryStatus.resolve(DeliveryDoc(id = "d2", status = "out_for_delivery"), order),
    )
    assertEquals(
      RiderDeliveryStatus.DELIVERED,
      RiderDeliveryStatus.resolve(DeliveryDoc(id = "d3", status = "delivered", bottlesDelivered = 4L), order),
    )
    assertEquals(
      RiderDeliveryStatus.PARTIALLY_DELIVERED,
      RiderDeliveryStatus.resolve(DeliveryDoc(id = "d4", status = "delivered", bottlesDelivered = 2L), order),
    )
    assertEquals(
      RiderDeliveryStatus.FAILED,
      RiderDeliveryStatus.resolve(DeliveryDoc(id = "d5", status = "missed"), order),
    )
  }

  @Test
  fun stockSummaryCompute_handlesLoadedDeliveredReturnedEmptiesAndNeverNegative() {
    val items = listOf(
      sampleItem("d1", requested = 4L, delivered = 4L, empties = 2L, status = RiderDeliveryStatus.DELIVERED),
      sampleItem("d2", requested = 3L, delivered = 2L, empties = 2L, status = RiderDeliveryStatus.PARTIALLY_DELIVERED),
      sampleItem("d3", requested = 2L, delivered = 0L, empties = 0L, status = RiderDeliveryStatus.FAILED),
      sampleItem("d4", requested = 5L, delivered = 0L, empties = 0L, status = RiderDeliveryStatus.SCHEDULED),
    )
    val stock = RiderStockSummary.compute(items)
    assertEquals(14L, stock.fullBottlesLoaded)
    assertEquals(6L, stock.fullBottlesDelivered)
    assertEquals(2L, stock.fullBottlesReturned)
    assertEquals(4L, stock.emptyBottlesCollected)
    assertEquals(2L, stock.extraFullBottlesIssued)
    assertEquals(6L, stock.remainingFullBottles)
  }

  @Test
  fun deliveryItemFromFirestore_parsesNotesAndUsesPhoneFreeCustomerLabel() {
    val notes = OrderNotesCodec.format(
      deliveryDate = "2026-12-22",
      deliveryAddress = "House 14, Block C, Gulberg",
      customerNote = "Leave near gate",
    )
    val delivery = DeliveryDoc(id = "del987654", customerId = "cust123456", riderId = "rid1", orderId = "ord1", status = "scheduled")
    val order = OrderDoc(id = "ord1", bottleQuantity = 3L, timeSlot = "09:00 AM – 11:00 AM", notes = notes)

    val mapped = RiderDeliveryItem.fromFirestore(delivery, order, riderAssignedArea = "Gulberg Zone")
    assertEquals("Customer #CUST12", mapped.customerLabel)
    assertEquals("House 14, Block C, Gulberg", mapped.deliveryAddress)
    assertEquals("Leave near gate", mapped.customerNote)
    assertEquals("Gulberg Zone", mapped.area)
    assertEquals(3L, mapped.requestedQuantity)
    assertFalse(mapped.customerLabel.contains("+92"))
  }

  @Test
  fun riderDashboardTab_displaysKpisAndTriggersStartDuty() {
    var startClicked = false
    val riderDoc = RiderProfileDoc(uid = "r1", fullName = "Tariq Mahmood", assignedArea = "North Sector", dutyStatus = "off_duty")
    val userDoc = UserDocument(uid = "r1", fullName = "Tariq Mahmood", email = "tariq@aquaflow.test", role = "rider")
    val metrics = RiderDashboardMetrics(
      totalAssignedOrders = 8,
      pendingDeliveries = 3,
      completedDeliveries = 4,
      failedDeliveries = 1,
      totalBottlesToDeliver = 20L,
      currentLoadedStock = 9L,
    )

    composeTestRule.setContent {
      AquaFlowTheme {
        RiderDashboardTab(
          userDoc = userDoc,
          riderProfileState = UiState.Success(riderDoc),
          deliveriesState = UiState.Success(listOf(sampleItem("d1", 4L, 0L, 0L, RiderDeliveryStatus.SCHEDULED))),
          metrics = metrics,
          isUpdatingDuty = false,
          dutyStartTimeMillis = null,
          dutyEndTimeMillis = null,
          bannerMessage = null,
          isBannerError = false,
          onDismissBanner = {},
          onStartDuty = { startClicked = true },
          onEndDuty = {},
          onOpenDeliveries = {},
          onOpenStock = {},
          onSelectDelivery = {},
        )
      }
    }

    composeTestRule.onNodeWithText("Tariq Mahmood").assertIsDisplayed()
    composeTestRule.onNodeWithText("Off Duty").assertIsDisplayed()
    composeTestRule.onNodeWithText("8").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("3").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("9").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("rider_start_duty_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("start_duty_confirm_button").performClick()
    assertTrue(startClicked)
  }

  @Test
  fun assignedDeliveriesTab_filtersStopsAndShowsPrivacyNotice() {
    val scheduled = sampleItem("sched01", 3L, 0L, 0L, RiderDeliveryStatus.SCHEDULED)
    val failed = sampleItem("fail02", 2L, 0L, 0L, RiderDeliveryStatus.FAILED)

    composeTestRule.setContent {
      AquaFlowTheme {
        RiderAssignedDeliveriesTab(
          deliveriesState = UiState.Success(listOf(scheduled, failed)),
          selectedFilter = RiderDeliveryFilter.FAILED,
          onSelectFilter = {},
          onSelectDelivery = {},
        )
      }
    }

    composeTestRule.onNodeWithText("Privacy-Protected Route Sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rider_delivery_card_${failed.shortCode}").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rider_delivery_card_${scheduled.shortCode}").assertDoesNotExist()
  }

  @Test
  fun deliveryDetails_completeDialogEnforcesBlankDefaultAndAllowsMissingEmpties() {
    var capturedDelivered = -1L
    var capturedEmpties = -1L
    var capturedPartial = true
    val item = sampleItem("det01", requested = 4L, delivered = 0L, empties = 0L, status = RiderDeliveryStatus.OUT_FOR_DELIVERY)

    composeTestRule.setContent {
      AquaFlowTheme {
        RiderDeliveryDetailsScreen(
          item = item,
          isUpdating = false,
          bannerMessage = null,
          isBannerError = false,
          onDismissBanner = {},
          onMarkOutForDelivery = {},
          onCompleteDelivery = { del, emp, _, _, isPartial, _, _ ->
            capturedDelivered = del
            capturedEmpties = emp
            capturedPartial = isPartial
          },
          onMarkFailed = { _, _ -> },
          onRecordExtraFullBottles = { _, _, _ -> },
          onRecordEmptyReturn = { _, _, _ -> },
          onBack = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("rider_mark_delivered_button").performScrollTo().performClick()
    // Confirming with blank actual delivered should show validation error (never pre-filled to requested).
    composeTestRule.onNodeWithTag("rider_complete_confirm_button").performClick()
    composeTestRule.onNodeWithText("Enter actual delivered bottles (1–200).").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("rider_actual_delivered_input").performScrollTo().performTextInput("4")
    composeTestRule.onNodeWithTag("rider_empties_collected_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("rider_empties_collected_input").performScrollTo().performTextInput("1")
    composeTestRule.onNodeWithText("Extra full bottles given: 3").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("rider_complete_confirm_button").performClick()

    assertEquals(4L, capturedDelivered)
    assertEquals(1L, capturedEmpties)
    assertFalse(capturedPartial)
  }

  @Test
  fun deliveryDetails_partialModeRejectsFullQuantityAndFailedDialogCapturesOtherReason() {
    var failedReason: FailedDeliveryReason? = null
    var failedNote = ""
    val item = sampleItem("det02", requested = 4L, delivered = 0L, empties = 0L, status = RiderDeliveryStatus.SCHEDULED)

    composeTestRule.setContent {
      AquaFlowTheme {
        RiderDeliveryDetailsScreen(
          item = item,
          isUpdating = false,
          bannerMessage = null,
          isBannerError = false,
          onDismissBanner = {},
          onMarkOutForDelivery = {},
          onCompleteDelivery = { _, _, _, _, _, _, _ -> },
          onMarkFailed = { reason, note ->
            failedReason = reason
            failedNote = note
          },
          onRecordExtraFullBottles = { _, _, _ -> },
          onRecordEmptyReturn = { _, _, _ -> },
          onBack = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("rider_mark_partial_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("rider_actual_delivered_input").performScrollTo().performTextInput("4")
    composeTestRule.onNodeWithTag("rider_complete_confirm_button").performClick()
    composeTestRule.onNodeWithText("Partial delivery must be less than 4 bottles.").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Cancel").performClick()

    composeTestRule.onNodeWithTag("rider_mark_failed_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("failed_reason_door_locked").performClick()
    composeTestRule.onNodeWithTag("failed_other_note_input").performTextInput("Gate locked")
    composeTestRule.onNodeWithTag("rider_failed_confirm_button").performClick()

    assertEquals(FailedDeliveryReason.DOOR_LOCKED, failedReason)
    assertEquals("Gate locked", failedNote)
  }

  @Test
  fun riderStockTab_displaysComputedBottleStockSummary() {
    val items = listOf(
      sampleItem("s1", requested = 6L, delivered = 4L, empties = 2L, status = RiderDeliveryStatus.PARTIALLY_DELIVERED),
      sampleItem("s2", requested = 2L, delivered = 0L, empties = 0L, status = RiderDeliveryStatus.FAILED),
    )
    val summary = RiderStockSummary.compute(items)

    composeTestRule.setContent {
      AquaFlowTheme {
        RiderStockTab(
          deliveriesState = UiState.Success(items),
          stockSummary = summary,
        )
      }
    }

    composeTestRule.onNodeWithTag("rider_stock_summary_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("stock_remaining_value").assertIsDisplayed()
    composeTestRule.onNodeWithText("4 / 8 delivered").assertIsDisplayed()
  }

  @Test
  fun riderPortalScreen_deniesAccessToCustomerRole() {
    val fakeProfileRepo = object : RiderRepository {
      override fun observeRiderProfile(uid: String): Flow<RiderProfileDoc?> = flowOf(null)
      override suspend fun updateOwnDutyStatus(
        dutyStatus: String,
        loadedFullBottles: Long?,
      ): Result<DutyPersistResult> = Result.success(
        DutyPersistResult(timestampsPersistedServerSide = true, loadedStockPersistedServerSide = true, recordedAtMillis = 1L),
      )
    }
    val fakeOpsRepo = object : RiderOperationsRepository {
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
      ): Result<DeliveryWriteResult> = Result.success(
        DeliveryWriteResult(persistedExtendedFields = true, recordedAtMillis = 1L),
      )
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
      ): Result<BottleTxWriteResult> = Result.success(BottleTxWriteResult(referenceId = referenceId))
      override suspend fun recordExtraOrEmptyBalanceUpdate(
        customerId: String,
        extraFullGiven: Long,
        emptiesReturned: Long,
      ): Result<Unit> = Result.success(Unit)
    }
    val vm = RiderViewModel(uid = "cust1", riderProfileRepo = fakeProfileRepo, riderOpsRepo = fakeOpsRepo)
    val customerUser = UserDocument(uid = "cust1", fullName = "Ali", email = "ali@test.com", role = "customer")

    composeTestRule.setContent {
      AquaFlowTheme {
        RiderPortalScreen(
          userDoc = customerUser,
          viewModel = vm,
          onOpenDeliveryDetails = {},
          onSignOut = {},
        )
      }
    }

    composeTestRule.onNodeWithText("Access Denied").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rider_access_denied_sign_out_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rider_nav_dashboard").assertDoesNotExist()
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
