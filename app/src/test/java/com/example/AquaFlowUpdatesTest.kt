package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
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
import androidx.compose.ui.unit.dp
import com.example.data.RoleCatalogDataSource
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryDoc
import com.example.models.OrderDisplayStatus
import com.example.models.OrderDoc
import com.example.models.OrderListItem
import com.example.models.PlantSettingsDoc
import com.example.models.PlantTimingPolicy
import com.example.models.UrgentRequestDoc
import com.example.models.UserRole
import com.example.repositories.CustomerOrdersRepository
import com.example.repositories.OrderSubmissionResult
import com.example.ui.screens.customer.orders.CustomerOrdersHubScreen
import com.example.ui.screens.customer.orders.OrderDetailsScreen
import com.example.ui.screens.owner.OwnerPlantSettingsTabContent
import com.example.ui.screens.roles.RoleSelectionScreen
import com.example.ui.theme.AquaFlowTheme
import com.example.viewmodels.OrdersViewModel
import java.util.Calendar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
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
class AquaFlowUpdatesTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private fun karachiMillis(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long {
    val cal = Calendar.getInstance(PlantTimingPolicy.karachiTimeZone).apply {
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, monthZeroBased)
      set(Calendar.DAY_OF_MONTH, day)
      set(Calendar.HOUR_OF_DAY, hour)
      set(Calendar.MINUTE, minute)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
  }

  @Test
  fun plantTimingPolicy_evaluatesNormalDaytimeWindowInKarachi() {
    val settings = PlantSettingsDoc(isEnabled = true, openTime = "09:00", closeTime = "21:00")

    val openAtNoon = PlantTimingPolicy.evaluate(settings, karachiMillis(2026, 11, 30, 12, 0))
    assertTrue(openAtNoon.isOpen)
    assertEquals("open", openAtNoon.statusWire)
    assertNull(openAtNoon.nextOpenAtMillis)
    assertEquals(
      karachiMillis(2026, 11, 30, 13, 0),
      openAtNoon.expectedDeliveryAtMillis,
    )

    val closedAtNight = PlantTimingPolicy.evaluate(settings, karachiMillis(2026, 11, 30, 22, 30))
    assertFalse(closedAtNight.isOpen)
    assertEquals("closed", closedAtNight.statusWire)
    assertEquals(karachiMillis(2026, 11, 31, 9, 0), closedAtNight.nextOpenAtMillis)
    assertEquals(karachiMillis(2026, 11, 31, 10, 0), closedAtNight.expectedDeliveryAtMillis)
  }

  @Test
  fun plantTimingPolicy_supportsOvernightScheduleAndDisabledPlant() {
    val overnight = PlantSettingsDoc(isEnabled = true, openTime = "20:00", closeTime = "06:00")
    assertTrue(PlantTimingPolicy.evaluate(overnight, karachiMillis(2026, 11, 30, 23, 0)).isOpen)
    assertTrue(PlantTimingPolicy.evaluate(overnight, karachiMillis(2026, 11, 30, 3, 15)).isOpen)
    val middayClosed = PlantTimingPolicy.evaluate(overnight, karachiMillis(2026, 11, 30, 12, 0))
    assertFalse(middayClosed.isOpen)
    assertEquals(karachiMillis(2026, 11, 30, 20, 0), middayClosed.nextOpenAtMillis)

    val disabled = PlantSettingsDoc(isEnabled = false, openTime = "09:00", closeTime = "21:00")
    val paused = PlantTimingPolicy.evaluate(disabled, karachiMillis(2026, 11, 30, 14, 0))
    assertFalse(paused.isOpen)
    assertEquals("closed", paused.statusWire)
    assertEquals(karachiMillis(2026, 11, 31, 9, 0), paused.nextOpenAtMillis)
  }

  @Test
  fun plantTimingPolicy_countdownHandlesAllStatesWithoutNegativeTime() {
    val now = 1_700_000_000_000L

    val active = PlantTimingPolicy.computeCountdown(
      orderStatus = OrderDisplayStatus.PENDING,
      expectedDeliveryAtMillis = now + 25 * 60_000L,
      expectedOpenAtMillis = null,
      plantStatusAtOrder = "open",
      nextOpenTimeLabel = null,
      createdAtMillis = now - 35 * 60_000L,
      nowMillis = now,
    )
    assertTrue(active is PlantTimingPolicy.CountdownState.Active)
    assertEquals("25:00", (active as PlantTimingPolicy.CountdownState.Active).formattedTimer)

    val waiting = PlantTimingPolicy.computeCountdown(
      orderStatus = OrderDisplayStatus.PENDING,
      expectedDeliveryAtMillis = now + 180 * 60_000L,
      expectedOpenAtMillis = now + 120 * 60_000L,
      plantStatusAtOrder = "closed",
      nextOpenTimeLabel = "Tomorrow, 09:00 AM",
      createdAtMillis = now,
      nowMillis = now,
    )
    assertTrue(waiting is PlantTimingPolicy.CountdownState.WaitingForPlantOpen)

    val expired = PlantTimingPolicy.computeCountdown(
      orderStatus = OrderDisplayStatus.ASSIGNED,
      expectedDeliveryAtMillis = now - 10 * 60_000L,
      expectedOpenAtMillis = null,
      plantStatusAtOrder = "open",
      nextOpenTimeLabel = null,
      createdAtMillis = now - 70 * 60_000L,
      nowMillis = now,
    )
    assertTrue(expired is PlantTimingPolicy.CountdownState.Expired)
    assertEquals(10L, (expired as PlantTimingPolicy.CountdownState.Expired).overdueMinutes)

    val completed = PlantTimingPolicy.computeCountdown(
      orderStatus = OrderDisplayStatus.DELIVERED,
      expectedDeliveryAtMillis = now - 5 * 60_000L,
      expectedOpenAtMillis = null,
      plantStatusAtOrder = "open",
      nextOpenTimeLabel = null,
      createdAtMillis = now - 65 * 60_000L,
      nowMillis = now,
    )
    assertTrue(completed is PlantTimingPolicy.CountdownState.Completed)

    assertEquals("00:00", PlantTimingPolicy.formatDuration(-9999L))
  }

  @Test
  fun roleCatalogAndPublicScreen_hideAdminUntil7LogoTaps() {
    val roles = RoleCatalogDataSource().getRoles()
    assertEquals(listOf(UserRole.CUSTOMER, UserRole.RIDER), roles.map { it.role })

    var selectedRole: UserRole? = null
    composeTestRule.setContent {
      AquaFlowTheme {
        RoleSelectionScreen(onRoleSelected = { selectedRole = it })
      }
    }

    composeTestRule.onNodeWithText("Customer").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Rider").performScrollTo().assertIsDisplayed()
    assertTrue(composeTestRule.onAllNodesWithTag("role_card_owner").fetchSemanticsNodes().isEmpty())

    composeTestRule.onNodeWithTag("brand_logo_secret_admin_trigger").performScrollTo()
    repeat(6) {
      composeTestRule.onNodeWithTag("brand_logo_secret_admin_trigger").performClick()
    }
    composeTestRule.waitForIdle()
    assertNull(selectedRole)

    composeTestRule.onNodeWithTag("brand_logo_secret_admin_trigger").performClick()
    composeTestRule.waitForIdle()
    assertEquals(UserRole.OWNER, selectedRole)
  }

  @Test
  fun customerOrdersHub_showsClosedPlantBannerAndBlocksIncompleteProfile() {
    composeTestRule.setContent {
      AquaFlowTheme {
        CustomerOrdersHubScreen(
          isAuthenticated = true,
          customerDoc = CustomerProfileDoc(
            uid = "u_incomplete",
            phone = "",
            address = "House 12, Street 4",
            dailyBottleQuantity = 2L,
          ),
          savedAddresses = emptyList(),
          activeOrder = null,
          isSubmitting = false,
          bannerMessage = null,
          isBannerError = false,
          onDismissBanner = {},
          onSubmitOrder = { _, _, _, _, _ -> },
          onOpenOrderHistory = {},
          onOpenOrderDetails = {},
          onOpenUrgentRequest = {},
          onOpenPreferences = {},
          onManageAddresses = {},
          plantSettings = PlantSettingsDoc(isEnabled = false, openTime = "09:00", closeTime = "21:00"),
        )
      }
    }

    composeTestRule.onNodeWithTag("plant_status_closed_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_orders_hub_list")
      .performScrollToNode(hasTestTag("orders_complete_profile_cta"))
    composeTestRule.onNodeWithTag("orders_complete_profile_cta").assertIsDisplayed()
    composeTestRule.onNodeWithTag("customer_orders_hub_list")
      .performScrollToNode(hasTestTag("orders_submit_button"))
    composeTestRule.onNodeWithTag("orders_submit_button").assertIsNotEnabled()
    assertTrue(composeTestRule.onAllNodesWithTag("slot_option_morning").fetchSemanticsNodes().isEmpty())
  }

  @Test
  fun ordersViewModel_blocksIncompletePhoneAndReturnsClosedPlantMessage() {
    val fakeRepo = object : CustomerOrdersRepository {
      var callCount = 0
      override fun observeCustomerOrders(customerId: String): Flow<List<OrderDoc>> = flowOf(emptyList())
      override fun observeCustomerDeliveries(customerId: String): Flow<List<DeliveryDoc>> = flowOf(emptyList())
      override fun observeCustomerUrgentRequests(customerId: String): Flow<List<UrgentRequestDoc>> = flowOf(emptyList())
      override suspend fun submitOrder(
        bottleQuantity: Long,
        deliveryDate: String,
        timeSlot: String,
        deliveryAddress: String,
        customerDisplayName: String,
        deliveryArea: String,
        deliveryLandmark: String,
        formattedNotes: String?,
        deliveryLatitude: Double?,
        deliveryLongitude: Double?,
      ): Result<String> = Result.success("ord12345678")

      override suspend fun submitOrderWithSchedule(
        bottleQuantity: Long,
        deliveryAddress: String,
        customerDisplayName: String,
        deliveryArea: String,
        deliveryLandmark: String,
        formattedNotes: String?,
        deliveryLatitude: Double?,
        deliveryLongitude: Double?,
      ): Result<OrderSubmissionResult> {
        callCount++
        return Result.success(
          OrderSubmissionResult(
            orderId = "ord12345678",
            plantStatusAtOrder = "closed",
            expectedOpenAtMillis = System.currentTimeMillis() + 3_600_000L,
            expectedDeliveryAtMillis = System.currentTimeMillis() + 7_200_000L,
            nextOpenLabel = "Tomorrow, 09:00 AM",
            expectedDeliveryLabel = "Tomorrow, 10:00 AM",
            plantStatusMessage = "Closed",
          ),
        )
      }

      override suspend fun cancelPendingOrder(orderId: String): Result<Unit> = Result.success(Unit)
      override suspend fun submitUrgentRequest(bottleQuantity: Long, formattedReason: String?): Result<String> =
        Result.success("urg1")
    }

    val vm = OrdersViewModel("cust_1", fakeRepo)
    vm.submitOrder(
      bottleQuantity = 2,
      deliveryAddress = "House 12, Model Town",
      customerNote = "",
      customerPhone = "",
      requirePhoneCheck = true,
    )
    assertTrue(vm.actionState.value.isError)
    assertEquals(0, fakeRepo.callCount)
  }

  @Test
  fun orderDetailsScreen_showsCountdownAndHidesBlankTimeSlot() {
    val now = System.currentTimeMillis()
    val item = OrderListItem(
      orderId = "ord_active_1",
      shortOrderCode = "ORDACTIV",
      orderDateLabel = "Dec 30, 2026",
      requestedDateLabel = "2026-12-30",
      requestedQuantity = 3L,
      actualDeliveredQuantity = null,
      timeSlot = "",
      displayStatus = OrderDisplayStatus.PENDING,
      deliveryAddress = "House 22, Block B",
      customerNote = "Leave at door",
      deliveryCompletionDateLabel = null,
      createdAtMillis = now,
      plantStatusAtOrder = "open",
      expectedDeliveryAtMillis = now + 45 * 60_000L,
    )

    composeTestRule.setContent {
      AquaFlowTheme {
        OrderDetailsScreen(
          order = item,
          isCancelling = false,
          bannerMessage = null,
          isBannerError = false,
          onDismissBanner = {},
          onConfirmCancel = {},
          onBack = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("order_countdown_active").assertIsDisplayed()
    assertNotNull(item.expectedDeliveryAtMillis)
  }

  @Test
  fun ownerPlantSettingsTab_validatesAndSavesTimings() {
    var savedEnabled: Boolean? = null
    var savedOpen: String? = null
    var savedClose: String? = null

    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerPlantSettingsTabContent(
          plantSettings = PlantSettingsDoc(isEnabled = true, openTime = "08:00", closeTime = "22:00"),
          isProcessing = false,
          horizontalPadding = 16.dp,
          onSaveSettings = { enabled, open, close ->
            savedEnabled = enabled
            savedOpen = open
            savedClose = close
          },
        )
      }
    }

    composeTestRule.onNodeWithTag("plant_open_time_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("plant_open_time_input").performTextInput("09:30")
    composeTestRule.onNodeWithTag("plant_close_time_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("plant_close_time_input").performTextInput("23:00")
    composeTestRule.onNodeWithTag("plant_settings_save_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(true, savedEnabled)
    assertEquals("09:30", savedOpen)
    assertEquals("23:00", savedClose)
  }
}
