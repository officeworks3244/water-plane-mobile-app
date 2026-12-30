package com.example

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.models.AccountRole
import com.example.models.BottleExchangeTransactionDoc
import com.example.models.CustomerProfileDoc
import com.example.models.CustomerRegistrationDraft
import com.example.models.DeliveryAddress
import com.example.models.DeliveryDoc
import com.example.models.OrderDisplayStatus
import com.example.models.OrderDoc
import com.example.models.OrderHistoryFilter
import com.example.models.OrderListItem
import com.example.models.PaymentSubmissionDoc
import com.example.models.RiderDeliveryItem
import com.example.models.RiderDeliveryStatus
import com.example.models.RiderProfileDoc
import com.example.models.UiState
import com.example.models.UserDocument
import com.example.repositories.BottleTxWriteResult
import com.example.repositories.DeliveryWriteResult
import com.example.repositories.DutyPersistResult
import com.example.repositories.RiderOperationsRepository
import com.example.repositories.RiderRepository
import com.example.ui.screens.auth.CustomerLoginScreen
import com.example.ui.screens.auth.CustomerRegistrationScreen
import com.example.ui.screens.auth.OwnerLoginScreen
import com.example.ui.screens.auth.RiderLoginScreen
import com.example.models.ActivityType
import com.example.models.BottleAccountSummary
import com.example.models.CustomerDashboardSnapshot
import com.example.models.CustomerProfilePreview
import com.example.models.DeliveryStatus
import com.example.models.HistoryFilter
import com.example.models.PaymentPlan
import com.example.models.PaymentSummary
import com.example.models.TodayDelivery
import com.example.ui.screens.customer.CustomerHistoryScreen
import com.example.ui.screens.customer.CustomerHomeDashboardContent
import com.example.ui.screens.customer.CustomerProfileCompletionScreen
import com.example.ui.screens.customer.EditProfileScreen
import com.example.ui.screens.customer.OrderPreferencesScreen
import com.example.ui.screens.customer.orders.OrderDetailsScreen
import com.example.ui.screens.customer.orders.OrderHistoryScreen
import com.example.ui.screens.customer.orders.UrgentWaterRequestScreen
import com.example.ui.screens.dashboards.OwnerDashboardPlaceholderScreen
import com.example.ui.screens.dashboards.RiderDashboardPlaceholderScreen
import com.example.ui.screens.owner.OwnerPaymentsConsoleContent
import com.example.ui.screens.rider.RiderDeliveryDetailsScreen
import com.example.ui.screens.rider.RiderPortalScreen
import com.example.ui.screens.roles.RoleSelectionScreen
import com.example.ui.screens.splash.SplashScreen
import com.example.ui.theme.AquaFlowTheme
import com.example.viewmodels.OwnerActionState
import com.example.viewmodels.OwnerConsoleTab
import com.example.viewmodels.RiderViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AquaFlowResponsiveTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Composable
  private fun ScaledTheme(
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
  ) {
    val currentDensity = LocalDensity.current
    CompositionLocalProvider(
      LocalDensity provides Density(density = currentDensity.density, fontScale = fontScale),
    ) {
      AquaFlowTheme(content = content)
    }
  }

  private fun sampleOrder(id: String = "ord_resp_1"): OrderListItem = OrderListItem(
    orderId = id,
    shortOrderCode = id.takeLast(6).uppercase(),
    orderDateLabel = "Dec 21, 2026",
    requestedDateLabel = "Dec 22, 2026",
    requestedQuantity = 3L,
    actualDeliveredQuantity = null,
    timeSlot = "Morning (8 AM – 12 PM)",
    displayStatus = OrderDisplayStatus.PENDING,
    deliveryAddress = "House 14, Block C, Model Town, Near Central Park",
    customerNote = "Please call at gate",
    deliveryCompletionDateLabel = null,
    createdAtMillis = 1_700_000_000_000L,
  )

  private fun sampleRiderDelivery(id: String = "del_resp_1"): RiderDeliveryItem = RiderDeliveryItem(
    deliveryId = id,
    customerId = "cust_1",
    orderId = "ord_1",
    shortCode = "RESP01",
    customerLabel = "Ali Khan • Sector F-10",
    deliveryAddress = "House 22, Street 9, Sector F-10/3",
    area = "Sector F-10",
    landmark = "Near Green Market",
    deliveryDate = "2026-12-22",
    requestedQuantity = 4L,
    bottlesDelivered = 0L,
    emptiesCollected = 0L,
    extraFullBottles = 0L,
    timeSlot = "Morning (8 AM – 12 PM)",
    customerNote = "Ring bell once",
    previousIssueNote = null,
    deliveryNote = "",
    failedReason = null,
    failedOtherNote = null,
    deliveryPhotoUrl = null,
    deliveredAtMillis = null,
    status = RiderDeliveryStatus.SCHEDULED,
    updatedAtMillis = 1_700_000_000_000L,
  )

  private fun fakeRiderViewModel(): RiderViewModel {
    val profile = RiderProfileDoc(
      uid = "rider_1",
      fullName = "Bilal Ahmed",
      assignedArea = "Sector F-10",
      dutyStatus = "off_duty",
      loadedFullBottles = 12L,
    )
    val fakeProfileRepo = object : RiderRepository {
      override fun observeRiderProfile(uid: String): Flow<RiderProfileDoc?> = flowOf(profile)
      override suspend fun updateOwnDutyStatus(dutyStatus: String, loadedFullBottles: Long?) =
        Result.success(DutyPersistResult(true, true, 1_700_000_000_000L))
    }
    val fakeOpsRepo = object : RiderOperationsRepository {
      override fun observeAssignedDeliveries(riderId: String): Flow<List<DeliveryDoc>> = flowOf(
        listOf(
          DeliveryDoc(
            id = "del_resp_1",
            orderId = "ord_1",
            customerId = "cust_1",
            riderId = "rider_1",
            status = "scheduled",
            deliveryDate = "2026-12-22",
          ),
        ),
      )

      override fun observeAssignedOrders(riderId: String): Flow<List<OrderDoc>> = flowOf(
        listOf(
          OrderDoc(
            id = "ord_1",
            customerId = "cust_1",
            riderId = "rider_1",
            bottleQuantity = 4L,
            timeSlot = "Morning",
            status = "assigned",
          ),
        ),
      )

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
    return RiderViewModel("rider_1", fakeProfileRepo, fakeOpsRepo)
  }

  @Test
  @Config(qualifiers = "w320dp-h568dp")
  fun splashAndLoginScreens_compactPortraitHighFontScale_useDarkOverlayAndRemainInteractive() {
    var stage by mutableIntStateOf(0)
    composeTestRule.setContent {
      ScaledTheme(fontScale = 1.5f) {
        when (stage) {
          0 -> SplashScreen(onNavigateToWelcome = {})
          1 -> CustomerLoginScreen(onBack = {}, onSwitchRole = {})
          2 -> RiderLoginScreen(onBack = {}, onSwitchRole = {})
          else -> OwnerLoginScreen(onBack = {}, onSwitchRole = {})
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_dark").assertIsDisplayed()

    stage = 1
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_dark").assertIsDisplayed()
    composeTestRule.onNodeWithTag("login_submit_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("login_submit_button").assertHeightIsAtLeast(48.dp)

    stage = 2
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_dark").assertIsDisplayed()
    composeTestRule.onNodeWithTag("login_submit_button").performScrollTo().assertIsDisplayed()

    stage = 3
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_dark").assertIsDisplayed()
    composeTestRule.onNodeWithTag("login_submit_button").performScrollTo().assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w320dp-h568dp")
  fun roleSelectionAndRegistration_compactPortraitHighFontScale_useLightOverlay() {
    var stage by mutableIntStateOf(0)

    composeTestRule.setContent {
      ScaledTheme(fontScale = 1.5f) {
        when (stage) {
          0 -> RoleSelectionScreen(onBack = null, onRoleSelected = {})
          else -> CustomerRegistrationScreen(
            initialDraft = CustomerRegistrationDraft(),
            isAuthenticating = false,
            authErrorMessage = null,
            onBack = {},
            onNavigateToLogin = {},
            onValidatedGoogleSignIn = {},
            onValidatedEmailPassword = { _, _ -> },
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_light").assertIsDisplayed()
    composeTestRule.onNodeWithTag("role_card_customer").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("role_card_rider").performScrollTo().assertIsDisplayed()
    org.junit.Assert.assertTrue(
      composeTestRule.onAllNodesWithTag("role_card_owner").fetchSemanticsNodes().isEmpty(),
    )

    stage = 1
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_light").assertIsDisplayed()
    composeTestRule.onNodeWithTag("reg_submit_button").performScrollTo()
      .assertIsDisplayed()
      .assertHeightIsAtLeast(48.dp)
  }

  @Test
  @Config(qualifiers = "w840dp-h600dp-land")
  fun tabletLandscape_adaptsLoginRoleAndOwnerLayoutsWithAppropriateBackdrops() {
    var stage by mutableIntStateOf(0)
    val ownerUser = UserDocument(uid = "o1", role = AccountRole.OWNER.wireValue, accountStatus = "active", fullName = "Plant Owner")

    composeTestRule.setContent {
      ScaledTheme {
        when (stage) {
          0 -> OwnerLoginScreen(onBack = {}, onSwitchRole = {})
          1 -> RoleSelectionScreen(onBack = null, onRoleSelected = {})
          2 -> RiderDashboardPlaceholderScreen(userDoc = ownerUser, onSignOut = {})
          else -> OwnerDashboardPlaceholderScreen(userDoc = ownerUser, onSignOut = {})
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_dark").assertIsDisplayed()
    composeTestRule.onNodeWithTag("login_submit_button").performScrollTo().assertIsDisplayed()

    stage = 1
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_light").assertIsDisplayed()
    composeTestRule.onNodeWithTag("role_card_customer").performScrollTo().assertIsDisplayed()

    stage = 2
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_light").assertIsDisplayed()

    stage = 3
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_light").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w320dp-h568dp")
  fun customerPortalAndSubScreens_compactHighFontScale_useLightOverlayAndRemainNavigable() {
    var stage by mutableIntStateOf(0)
    val customerDoc = CustomerProfileDoc(uid = "c1", fullName = "Amina Tariq", phone = "03001234567", area = "Model Town")
    val emptySnapshot = CustomerDashboardSnapshot(
      isSamplePreviewData = false,
      profile = CustomerProfilePreview("Amina Tariq", "Verified", "H-14, Model Town", "03001234567", PaymentPlan.MONTHLY),
      todayDelivery = TodayDelivery(0, 19, "Morning", DeliveryStatus.PENDING, "Not Set"),
      bottleSummary = BottleAccountSummary(1, 0, 0, "PKR 0"),
      paymentSummary = PaymentSummary("PKR 0", "PKR 0", PaymentPlan.MONTHLY, "Managed by Plant Owner"),
      recentActivities = emptyList(),
      notifications = emptyList(),
    )

    composeTestRule.setContent {
      ScaledTheme(fontScale = 1.5f) {
        when (stage) {
          0 -> CustomerHomeDashboardContent(
            snapshot = emptySnapshot,
            statusMessage = null,
            onDismissStatus = {},
            onNavigateTab = {},
            onOpenComplaint = {},
          )
          1 -> CustomerHistoryScreen(
            snapshot = emptySnapshot,
            selectedFilter = HistoryFilter.ALL,
            onFilterChange = {},
          )
          2 -> OrderHistoryScreen(
            ordersState = UiState.Success(listOf(sampleOrder())),
            selectedFilter = OrderHistoryFilter.ALL,
            onSelectFilter = {},
            onSelectOrder = {},
            onBack = {},
            onPlaceOrderClick = {},
          )
          3 -> OrderDetailsScreen(
            order = sampleOrder(),
            isCancelling = false,
            bannerMessage = null,
            isBannerError = false,
            onDismissBanner = {},
            onConfirmCancel = {},
            onBack = {},
          )
          4 -> UrgentWaterRequestScreen(
            savedAddresses = listOf(
              DeliveryAddress("a1", "Home", "H-14", "Model Town", "Sector C", "Park", isDefault = true),
            ),
            fallbackAddress = "H-14, Model Town",
            requestsState = UiState.Empty,
            isSubmitting = false,
            bannerMessage = null,
            isBannerError = false,
            onDismissBanner = {},
            onSubmitUrgent = { _, _, _, _ -> },
            onBack = {},
          )
          5 -> EditProfileScreen(
            customerDoc = customerDoc,
            isSaving = false,
            actionMessage = null,
            isActionError = false,
            onDismissMessage = {},
            onBack = {},
            onSaveProfile = { _, _, _, _, _, _ -> },
          )
          6 -> OrderPreferencesScreen(
            customerDoc = customerDoc,
            isSaving = false,
            actionMessage = null,
            isActionError = false,
            onDismissMessage = {},
            onBack = {},
            onSavePreferences = { _, _, _ -> },
          )
          else -> CustomerProfileCompletionScreen(
            authenticatedUser = UserDocument(uid = "c1", fullName = "Amina Tariq", email = "amina@example.com"),
            draft = CustomerRegistrationDraft(fullName = "Amina Tariq"),
            isSaving = false,
            actionMessage = null,
            isActionError = false,
            onDismissMessage = {},
            onSaveProfile = { _, _, _, _, _, _, _, _, _ -> },
            onSignOut = {},
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("customer_home_list").performScrollToNode(hasTestTag("customer_home_empty_activity"))
    composeTestRule.onNodeWithTag("customer_home_empty_activity").assertIsDisplayed()

    stage = 1
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("customer_history_empty_card").assertIsDisplayed()

    for (nextStage in 2..7) {
      stage = nextStage
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("aqua_app_background_light").assertIsDisplayed()
    }
  }

  @Test
  @Config(qualifiers = "w320dp-h568dp")
  fun riderAndOwnerScreens_compactHighFontScale_useLightOverlayAndProperTouchTargets() {
    val riderVm = fakeRiderViewModel()
    val pendingSubmission = PaymentSubmissionDoc(
      id = "sub_1",
      referenceId = "ep_ref_1",
      customerId = "cust_1",
      method = "easypaisa",
      transactionRef = "EP-998877",
      amount = 1500.0,
      paymentDate = "2026-12-21",
      status = "pending_verification",
    )
    var stage by mutableIntStateOf(0)

    composeTestRule.setContent {
      ScaledTheme(fontScale = 1.5f) {
        when (stage) {
          0 -> RiderPortalScreen(
            userDoc = UserDocument(uid = "rider_1", role = AccountRole.RIDER.wireValue, accountStatus = "active", fullName = "Bilal Ahmed"),
            viewModel = riderVm,
            onOpenDeliveryDetails = {},
            onSignOut = {},
          )
          1 -> RiderPortalScreen(
            userDoc = UserDocument(uid = "c1", role = AccountRole.CUSTOMER.wireValue, accountStatus = "active"),
            viewModel = riderVm,
            onOpenDeliveryDetails = {},
            onSignOut = {},
          )
          2 -> RiderDeliveryDetailsScreen(
            item = sampleRiderDelivery(),
            isUpdating = false,
            bannerMessage = null,
            isBannerError = false,
            onDismissBanner = {},
            onMarkOutForDelivery = {},
            onCompleteDelivery = { _, _, _, _, _ -> },
            onMarkFailed = { _, _ -> },
            onRecordExtraFullBottles = { _, _, _ -> },
            onRecordEmptyReturn = { _, _, _ -> },
            onBack = {},
          )
          else -> OwnerPaymentsConsoleContent(
            ownerName = "Plant Owner",
            selectedTab = OwnerConsoleTab.APPROVALS,
            actionState = OwnerActionState(),
            customers = listOf(CustomerProfileDoc(uid = "cust_1", fullName = "Ali Khan")),
            submissions = listOf(pendingSubmission),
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
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_light").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rider_start_duty_button").performScrollTo().assertHeightIsAtLeast(48.dp)

    composeTestRule.onNodeWithTag("rider_nav_deliveries").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Assigned Deliveries").assertIsDisplayed()

    composeTestRule.onNodeWithTag("rider_nav_stock").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rider_stock_summary_card").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("rider_nav_profile").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rider_profile_start_duty_button").performScrollTo()
      .assertHeightIsAtLeast(48.dp)
      .assertWidthIsAtLeast(180.dp)

    stage = 1
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_light").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rider_access_denied_sign_out_button").assertHeightIsAtLeast(48.dp)

    stage = 2
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_light").assertIsDisplayed()

    stage = 3
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("aqua_app_background_light").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_approvals_list").performScrollToNode(hasTestTag("owner_reject_ep_ref_1"))
    composeTestRule.onNodeWithTag("owner_verify_ep_ref_1").assertHeightIsAtLeast(48.dp)
    composeTestRule.onNodeWithTag("owner_reject_ep_ref_1").assertHeightIsAtLeast(48.dp)

    val bgNode = composeTestRule.onNodeWithTag("aqua_app_background_light").fetchSemanticsNode()
    assertTrue(!bgNode.config.contains(SemanticsActions.OnClick))
  }
}
