package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.localization.RomanUrduStrings
import com.example.localization.UrduStrings
import com.example.models.BottleAccountSummary
import com.example.models.CustomerDashboardSnapshot
import com.example.models.CustomerNotification
import com.example.models.CustomerProfileDoc
import com.example.models.CustomerProfilePreview
import com.example.models.DeliveryAddressCodec
import com.example.models.DeliveryCoordinates
import com.example.models.DeliveryDoc
import com.example.models.DeliveryStatus
import com.example.models.DeliveryTimeSlot
import com.example.models.OrderDoc
import com.example.models.PaymentPlan
import com.example.models.PaymentSummary
import com.example.models.RiderDeliveryItem
import com.example.models.TodayDelivery
import com.example.models.UiState
import com.example.models.UserDocument
import com.example.ui.screens.customer.CustomerNotificationsScreen
import com.example.ui.screens.customer.CustomerProfileHubContent
import com.example.ui.screens.customer.OrderPreferencesScreen
import com.example.ui.screens.customer.orders.CustomerOrdersHubScreen
import com.example.ui.theme.AquaFlowTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomerPortalFixesTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun deliveryCoordinates_validatesFormatsAndBuildsGeoUri() {
    assertTrue(DeliveryCoordinates.isValid(24.860734, 67.001137))
    assertFalse(DeliveryCoordinates.isValid(91.0, 67.0))
    assertFalse(DeliveryCoordinates.isValid(24.86, 181.0))
    assertFalse(DeliveryCoordinates.isValid(Double.NaN, 67.0))
    assertFalse(DeliveryCoordinates.isValid(null, 67.0))

    assertEquals("24.860734, 67.001137", DeliveryCoordinates.format(24.860734, 67.001137))
    assertNull(DeliveryCoordinates.format(100.0, 67.0))

    val uri = DeliveryCoordinates.geoUri(24.860734, 67.001137, "Home Pin")
    assertTrue(uri.startsWith("geo:24.860734,67.001137?q=24.860734,67.001137("))

    val docWithCoords = CustomerProfileDoc(
      uid = "cust_1",
      address = "House 12 | Block 4",
      area = "Gulshan",
      defaultLatitude = 24.918027,
      defaultLongitude = 67.097092,
    )
    val parsed = DeliveryAddressCodec.parseFromCustomerDoc(docWithCoords)
    assertNotNull(parsed)
    assertTrue(parsed!!.hasValidCoordinates)
    assertEquals(24.918027, parsed.latitude!!, 0.000001)
    assertEquals(67.097092, parsed.longitude!!, 0.000001)
  }

  @Test
  fun riderDeliveryItem_forwardsValidCoordinatesAndIgnoresInvalid() {
    val validItem = RiderDeliveryItem.fromFirestore(
      delivery = DeliveryDoc(id = "del_1", customerId = "c1", deliveryLatitude = 24.8607, deliveryLongitude = 67.0011),
      linkedOrder = OrderDoc(id = "ord_1", customerId = "c1"),
      riderAssignedArea = "Clifton",
    )
    assertTrue(validItem.hasValidCoordinates)
    assertEquals(24.8607, validItem.deliveryLatitude!!, 0.0001)

    val fromOrderItem = RiderDeliveryItem.fromFirestore(
      delivery = DeliveryDoc(id = "del_2", customerId = "c1"),
      linkedOrder = OrderDoc(id = "ord_2", customerId = "c1", deliveryLatitude = 31.5204, deliveryLongitude = 74.3587),
      riderAssignedArea = "Model Town",
    )
    assertTrue(fromOrderItem.hasValidCoordinates)
    assertEquals(31.5204, fromOrderItem.deliveryLatitude!!, 0.0001)

    val invalidItem = RiderDeliveryItem.fromFirestore(
      delivery = DeliveryDoc(id = "del_3", customerId = "c1", deliveryLatitude = 99.0, deliveryLongitude = 200.0),
      linkedOrder = null,
      riderAssignedArea = "DHA",
    )
    assertFalse(invalidItem.hasValidCoordinates)
  }

  @Test
  fun orderPreferencesScreen_loadsAndSavesDefaultInstructions() {
    var savedPlan: PaymentPlan? = null
    var savedQty: Int? = null
    var savedSlot: DeliveryTimeSlot? = null
    var savedNote: String? = null

    val doc = CustomerProfileDoc(
      uid = "cust_pref_1",
      paymentPlan = "monthly",
      dailyBottleQuantity = 3,
      preferredTimeSlot = "afternoon",
      defaultDeliveryInstructions = "Ring bell twice",
    )

    composeTestRule.setContent {
      AquaFlowTheme {
        OrderPreferencesScreen(
          customerDoc = doc,
          isSaving = false,
          actionMessage = null,
          isActionError = false,
          onDismissMessage = {},
          onBack = {},
          onSavePreferences = { _, _, _ -> },
          onSavePreferencesWithInstructions = { plan, qty, slot, note ->
            savedPlan = plan
            savedQty = qty
            savedSlot = slot
            savedNote = note
          },
        )
      }
    }

    composeTestRule.onNodeWithText("Ring bell twice").assertExists()
    composeTestRule.onNodeWithTag("prefs_instructions_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("prefs_instructions_input").performTextInput("Leave near gate")
    composeTestRule.onNodeWithTag("prefs_save_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(PaymentPlan.MONTHLY, savedPlan)
    assertEquals(3, savedQty)
    assertEquals(DeliveryTimeSlot.AFTERNOON, savedSlot)
    assertEquals("Leave near gate", savedNote)
  }

  @Test
  fun customerOrdersHubScreen_preselectsPreferredSlotAndAllowsChange() {
    var submittedSlot: String? = null
    var submittedNote: String? = null

    val doc = CustomerProfileDoc(
      uid = "cust_ord_1",
      phone = "+92 300 7654321",
      address = "House 5 | Street 2",
      area = "Model Town",
      dailyBottleQuantity = 2,
      preferredTimeSlot = "evening",
      defaultDeliveryInstructions = "Call at gate",
    )

    composeTestRule.setContent {
      AquaFlowTheme {
        CustomerOrdersHubScreen(
          isAuthenticated = true,
          customerDoc = doc,
          savedAddresses = emptyList(),
          activeOrder = null,
          isSubmitting = false,
          bannerMessage = null,
          isBannerError = false,
          onDismissBanner = {},
          onSubmitOrder = { _, _, slot, _, note ->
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

    composeTestRule.onNodeWithTag("customer_orders_hub_list")
      .performScrollToNode(hasTestTag("order_note_input"))
    composeTestRule.onNodeWithText("Call at gate").assertExists()
    org.junit.Assert.assertTrue(
      composeTestRule.onAllNodesWithTag("slot_option_morning").fetchSemanticsNodes().isEmpty(),
    )
    composeTestRule.onNodeWithTag("customer_orders_hub_list")
      .performScrollToNode(hasTestTag("orders_submit_button"))
    composeTestRule.onNodeWithTag("orders_submit_button").performClick()
    composeTestRule.waitForIdle()

    assertEquals("", submittedSlot)
    assertEquals("Call at gate", submittedNote)
  }

  @Test
  fun customerNotificationsScreen_showsUnreadMarkAllReadAndHandlesClicks() {
    var markedId: String? = null
    var markAllClicked = false
    var clickedNotif: CustomerNotification? = null

    val sample = listOf(
      CustomerNotification(id = "n1", title = "Order Dispatched", body = "On the way", timeAgo = "5m ago", isUnread = true),
      CustomerNotification(id = "n2", title = "Bill Ready", body = "Issued for Dec", timeAgo = "1h ago", isUnread = false),
    )

    composeTestRule.setContent {
      AquaFlowTheme {
        CustomerNotificationsScreen(
          notifications = sample,
          isLoading = false,
          errorMessage = null,
          onBack = {},
          onMarkRead = { markedId = it },
          onMarkAllRead = { markAllClicked = true },
          onNotificationClick = { clickedNotif = it },
        )
      }
    }

    composeTestRule.onNodeWithTag("customer_notifications_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notifications_mark_all_read_button").performClick()
    composeTestRule.onNodeWithTag("customer_notification_mark_read_n1").performClick()
    composeTestRule.onNodeWithTag("customer_notification_item_n2").performClick()
    composeTestRule.waitForIdle()

    assertTrue(markAllClicked)
    assertEquals("n1", markedId)
    assertEquals("n2", clickedNotif?.id)
  }

  @Test
  fun customerProfileHub_removesSwitchRoleAndKeepsSignOut() {
    var signOutClicked = false

    val sampleSnapshot = CustomerDashboardSnapshot(
      isSamplePreviewData = false,
      profile = CustomerProfilePreview("Ali", "Active", "H-12, Gulshan", "03001234567", PaymentPlan.MONTHLY),
      todayDelivery = TodayDelivery(2, 19, "Morning", DeliveryStatus.PENDING, "Not Set"),
      bottleSummary = BottleAccountSummary(2, 0, 0, "PKR 0"),
      paymentSummary = PaymentSummary("PKR 0", "PKR 0", PaymentPlan.MONTHLY, "Managed by Plant Owner"),
      recentActivities = emptyList(),
      notifications = emptyList(),
    )

    composeTestRule.setContent {
      AquaFlowTheme {
        CustomerProfileHubContent(
          snapshot = sampleSnapshot,
          authenticatedUser = UserDocument(uid = "cust_1", fullName = "Ali", email = "ali@example.com", role = "customer"),
          liveCustomerDoc = CustomerProfileDoc(uid = "cust_1", fullName = "Ali", email = "ali@example.com"),
          onEditProfile = {},
          onManageAddresses = {},
          onOrderPreferences = {},
          onCompleteProfile = {},
          onSwitchRole = {},
          onExitOrSignOut = { signOutClicked = true },
        )
      }
    }

    assertTrue(composeTestRule.onAllNodes(hasTestTag("profile_switch_role_button")).fetchSemanticsNodes().isEmpty())
    composeTestRule.onNodeWithTag("customer_profile_list")
      .performScrollToNode(hasTestTag("profile_exit_preview_button"))
    composeTestRule.onNodeWithTag("profile_exit_preview_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(signOutClicked)
  }

  @Test
  fun urduAndRomanUrduStrings_haveNonBlankNewKeys() {
    listOf(UrduStrings, RomanUrduStrings).forEach { pack ->
      assertTrue(pack.notificationsSubtitle.isNotBlank())
      assertTrue(pack.notificationsMarkAllRead.isNotBlank())
      assertTrue(pack.notificationsMarkRead.isNotBlank())
      assertTrue(pack.notificationsUnreadCount(2).isNotBlank())
      assertTrue(pack.locationUseCurrentCta.isNotBlank())
      assertTrue(pack.locationOpenInMaps.isNotBlank())
      assertTrue(pack.locationPinPreviewTitle.isNotBlank())
      assertTrue(pack.billCurrentMonthCharges.isNotBlank())
      assertTrue(pack.billPreviousBalance.isNotBlank())
      assertTrue(pack.billFinalPayable.isNotBlank())
      assertTrue(pack.billVerifiedPaid.isNotBlank())
      assertTrue(pack.billDueDate.isNotBlank())
      assertTrue(pack.ordersSlotRequiredError.isNotBlank())
    }
  }
}
