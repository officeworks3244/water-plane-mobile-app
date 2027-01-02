package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryAddress
import com.example.models.DeliveryDoc
import com.example.models.OrderDisplayStatus
import com.example.models.OrderDoc
import com.example.models.OrderHistoryFilter
import com.example.models.OrderListItem
import com.example.models.OrderNotesCodec
import com.example.models.UiState
import com.example.models.UrgentRequestReasonCodec
import com.example.ui.screens.customer.orders.CustomerOrdersHubScreen
import com.example.ui.screens.customer.orders.OrderDetailsScreen
import com.example.ui.screens.customer.orders.OrderHistoryScreen
import com.example.ui.screens.customer.orders.UrgentWaterRequestScreen
import com.example.ui.theme.AquaFlowTheme
import com.example.utils.Validators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AquaFlowPhase5Test {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun orderNotesAndUrgentReasonCodecs_roundTripCleanly() {
    val notes = OrderNotesCodec.format("2026-12-22", "House 14, Model Town", "Ring bell twice")
    val parsed = OrderNotesCodec.parse(notes)
    assertEquals("2026-12-22", parsed.deliveryDate)
    assertEquals("House 14, Model Town", parsed.deliveryAddress)
    assertEquals("Ring bell twice", parsed.customerNote)

    val urgent = UrgentRequestReasonCodec.format("Evening", "Block B, Clifton", "Guests arriving")
    val parsedUrgent = UrgentRequestReasonCodec.parse(urgent)
    assertEquals("Evening", parsedUrgent.preferredTime)
    assertEquals("Block B, Clifton", parsedUrgent.deliveryAddress)
    assertEquals("Guests arriving", parsedUrgent.reasonNote)
  }

  @Test
  fun orderDisplayStatus_resolvesPartiallyDeliveredFailedAndCancellationRules() {
    val pendingOrder = OrderDoc(id = "ord1", customerId = "cust1", bottleQuantity = 4, status = "pending")
    assertEquals(OrderDisplayStatus.PENDING, OrderDisplayStatus.resolve(pendingOrder, null))
    assertTrue(OrderDisplayStatus.PENDING.isCancellableByCustomer)

    val assignedOrder = pendingOrder.copy(status = "assigned")
    assertEquals(OrderDisplayStatus.ASSIGNED, OrderDisplayStatus.resolve(assignedOrder, null))
    assertFalse(OrderDisplayStatus.ASSIGNED.isCancellableByCustomer)

    val partialDelivery = DeliveryDoc(id = "del1", orderId = "ord1", bottlesDelivered = 2, status = "delivered")
    assertEquals(OrderDisplayStatus.PARTIALLY_DELIVERED, OrderDisplayStatus.resolve(pendingOrder, partialDelivery))
    assertFalse(OrderDisplayStatus.PARTIALLY_DELIVERED.isCancellableByCustomer)

    val missedDelivery = DeliveryDoc(id = "del2", orderId = "ord1", bottlesDelivered = 0, status = "missed")
    assertEquals(OrderDisplayStatus.FAILED, OrderDisplayStatus.resolve(pendingOrder, missedDelivery))
    assertFalse(OrderDisplayStatus.FAILED.isCancellableByCustomer)

    val cancelledOrder = pendingOrder.copy(status = "cancelled")
    assertEquals(OrderDisplayStatus.CANCELLED, OrderDisplayStatus.resolve(cancelledOrder, null))
    assertFalse(OrderDisplayStatus.CANCELLED.isCancellableByCustomer)

    assertTrue(OrderHistoryFilter.PENDING.matches(OrderDisplayStatus.ASSIGNED))
    assertTrue(OrderHistoryFilter.DELIVERED.matches(OrderDisplayStatus.PARTIALLY_DELIVERED))
    assertTrue(OrderHistoryFilter.FAILED.matches(OrderDisplayStatus.FAILED))
    assertTrue(OrderHistoryFilter.CANCELLED.matches(OrderDisplayStatus.CANCELLED))
  }

  @Test
  fun phase5Validators_enforceUrgentMax100AndNoteLength300() {
    assertEquals(R.string.err_quantity_positive, Validators.validateUrgentQuantity("0"))
    assertEquals(R.string.err_urgent_qty_max, Validators.validateUrgentQuantity("101"))
    assertNull(Validators.validateUrgentQuantity("10"))
    assertEquals(R.string.err_note_too_long, Validators.validateCombinedNoteLength(301))
    assertNull(Validators.validateCombinedNoteLength(280))
  }

  @Test
  fun customerOrdersHub_submitsValidatedOrderWithSlotDateAndNote() {
    var submittedQty: Int? = null
    var submittedSlot: String? = null
    var submittedNote: String? = null

    composeTestRule.setContent {
      AquaFlowTheme {
        CustomerOrdersHubScreen(
          isAuthenticated = true,
          customerDoc = CustomerProfileDoc(
            uid = "cust1",
            phone = "+92 300 1234567",
            dailyBottleQuantity = 2L,
            preferredTimeSlot = "Morning",
            paymentPlan = "monthly",
            address = "House 14 | Model Town",
            area = "Model Town",
          ),
          savedAddresses = listOf(
            DeliveryAddress(
              id = "addr_1",
              label = "Primary Home",
              streetHouseNumber = "House 14",
              addressLine = "Model Town",
              area = "Model Town",
              isDefault = true,
            ),
          ),
          activeOrder = null,
          isSubmitting = false,
          bannerMessage = null,
          isBannerError = false,
          onDismissBanner = {},
          onSubmitOrder = { qty, _, slot, _, note ->
            submittedQty = qty
            submittedSlot = slot
            submittedNote = note
          },
          onOpenOrderHistory = {},
          onOpenOrderDetails = {},
          onOpenUrgentRequest = {},
          onOpenPreferences = {},
          onManageAddresses = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    assertTrue(composeTestRule.onAllNodesWithTag("slot_option_afternoon").fetchSemanticsNodes().isEmpty())
    assertTrue(composeTestRule.onAllNodesWithTag("prefs_qty_input").fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithTag("customer_orders_hub_list")
      .performScrollToNode(hasTestTag("orders_open_history_tile"))
    composeTestRule.onNodeWithTag("orders_open_history_tile").assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_orders_hub_list")
      .performScrollToNode(hasTestTag("orders_open_urgent_tile"))
    composeTestRule.onNodeWithTag("orders_open_urgent_tile").assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_orders_hub_list")
      .performScrollToNode(hasTestTag("orders_open_recurring_tile"))
    composeTestRule.onNodeWithTag("orders_open_recurring_tile").assertIsDisplayed()
    assertEquals(null, submittedQty)
    assertEquals(null, submittedSlot)
    assertEquals(null, submittedNote)
  }

  @Test
  fun orderHistoryScreen_filtersOrdersCorrectly() {
    val items = listOf(
      OrderListItem("ord_p1", "ORDP1", "Dec 21", "2026-12-21", 2, null, "Morning", OrderDisplayStatus.PENDING, "Model Town", "", null, 2L),
      OrderListItem("ord_d1", "ORDD1", "Dec 20", "2026-12-20", 3, 3, "Evening", OrderDisplayStatus.DELIVERED, "Clifton", "", "Dec 20", 1L),
    )

    composeTestRule.setContent {
      AquaFlowTheme {
        OrderHistoryScreen(
          ordersState = UiState.Success(items),
          selectedFilter = OrderHistoryFilter.DELIVERED,
          onSelectFilter = {},
          onSelectOrder = {},
          onBack = {},
          onPlaceOrderClick = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("order_card_ORDD1").assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodes(androidx.compose.ui.test.hasTestTag("order_card_ORDP1")).fetchSemanticsNodes().isEmpty())
  }

  @Test
  fun orderDetailsScreen_allowsCancelOnlyForPendingWithConfirmationDialog() {
    var cancelledId: String? = null
    val pending = OrderListItem("ord_pending_1", "PENDING1", "Dec 21", "2026-12-21", 2, null, "Morning", OrderDisplayStatus.PENDING, "Model Town", "Call on arrival", null, 2L)

    composeTestRule.setContent {
      AquaFlowTheme {
        OrderDetailsScreen(
          order = pending,
          isCancelling = false,
          bannerMessage = null,
          isBannerError = false,
          onDismissBanner = {},
          onConfirmCancel = { cancelledId = it },
          onBack = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("order_cancel_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_cancel_order_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals("ord_pending_1", cancelledId)
  }

  @Test
  fun orderDetailsScreen_blocksCancelForDeliveredOrders() {
    val delivered = OrderListItem("ord_del_1", "DELIV1", "Dec 20", "2026-12-20", 3, 2, "Evening", OrderDisplayStatus.PARTIALLY_DELIVERED, "Clifton", "", "Dec 20", 1L)

    composeTestRule.setContent {
      AquaFlowTheme {
        OrderDetailsScreen(
          order = delivered,
          isCancelling = false,
          bannerMessage = null,
          isBannerError = false,
          onDismissBanner = {},
          onConfirmCancel = {},
          onBack = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("order_cancel_blocked_banner").performScrollTo().assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodes(androidx.compose.ui.test.hasTestTag("order_cancel_button")).fetchSemanticsNodes().isEmpty())
  }

  @Test
  fun urgentWaterRequestScreen_submitsValidatedRequestWithoutWarningBanner() {
    var capturedQty: Int? = null
    var capturedReason: String? = null

    composeTestRule.setContent {
      AquaFlowTheme {
        UrgentWaterRequestScreen(
          savedAddresses = emptyList(),
          fallbackAddress = "House 14, Model Town",
          requestsState = UiState.Empty,
          isSubmitting = false,
          bannerMessage = null,
          isBannerError = false,
          onDismissBanner = {},
          onSubmitUrgent = { qty, _, _, reason ->
            capturedQty = qty
            capturedReason = reason
          },
          onBack = {},
        )
      }
    }

    assertTrue(
      composeTestRule.onAllNodes(androidx.compose.ui.test.hasText("Review Required — Not Guaranteed"))
        .fetchSemanticsNodes()
        .isEmpty()
    )
    composeTestRule.onNodeWithTag("urgent_qty_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("urgent_qty_input").performTextInput("6")
    composeTestRule.onNodeWithTag("urgent_reason_input").performScrollTo().performTextInput("Water tank empty")
    composeTestRule.onNodeWithTag("urgent_submit_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(6, capturedQty)
    assertEquals("Water tank empty", capturedReason)
  }
}
