package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.components.LiveNotificationsDialog
import com.example.components.NotificationDisabledBanner
import com.example.components.NotificationPermissionExplanationDialog
import com.example.components.formatNotificationCategoryLabel
import com.example.firebase.AquaFirebaseMessagingService
import com.example.firebase.FirestoreNotificationTokenService
import com.example.firebase.NotificationChannels
import com.example.firebase.NotificationPermissionState
import com.example.firebase.NotificationRouter
import com.example.firebase.PendingNotificationNav
import com.example.models.BottleBalanceDoc
import com.example.models.BottleExchangeTransactionDoc
import com.example.models.CashCollectionDoc
import com.example.models.ComplaintDoc
import com.example.models.CustomerProfileDoc
import com.example.models.CustomerTab
import com.example.models.DeliveryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.NotificationDoc
import com.example.models.OrderDoc
import com.example.models.PaymentDoc
import com.example.models.PaymentSubmissionDoc
import com.example.models.RiderCashHandoverDoc
import com.example.models.RiderCashReconciliation
import com.example.models.RiderDeliveryFilter
import com.example.models.RiderProfileDoc
import com.example.models.RiderTab
import com.example.models.UiState
import com.example.models.UrgentRequestDoc
import com.example.repositories.BottleTxWriteResult
import com.example.repositories.CustomerDashboardRepository
import com.example.repositories.DeliveryWriteResult
import com.example.repositories.DutyPersistResult
import com.example.repositories.NotificationInboxRepository
import com.example.repositories.OwnerPaymentsRepository
import com.example.repositories.RiderOperationsRepository
import com.example.repositories.RiderRepository
import com.example.ui.screens.rider.RiderAssignedDeliveriesTab
import com.example.ui.theme.AquaFlowTheme
import com.example.viewmodels.CustomerDashboardViewModel
import com.example.viewmodels.OwnerConsoleTab
import com.example.viewmodels.OwnerDataLoadState
import com.example.viewmodels.OwnerPaymentsViewModel
import com.example.viewmodels.RiderViewModel
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationFlowTest {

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
  fun notificationRouter_roundTripsIntentAndResolvesRoleTabs() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val nav = PendingNotificationNav(
      notificationId = "notif_cmp_1",
      category = "complaints",
      eventType = "complaint_created",
      relatedId = "cmp_42",
      targetRole = "owner",
      targetTab = "complaints",
    )
    val intent = NotificationRouter.toLaunchIntent(context, nav)
    val parsed = NotificationRouter.fromIntent(intent)
    assertNotNull(parsed)
    assertEquals("notif_cmp_1", parsed?.notificationId)
    assertEquals("complaints", parsed?.category)
    assertEquals("cmp_42", parsed?.relatedId)
    assertEquals("owner", parsed?.targetRole)
    assertEquals("complaints", parsed?.targetTab)

    assertEquals(OwnerConsoleTab.COMPLAINTS, NotificationRouter.resolveOwnerTab("complaints", "complaints"))
    assertEquals(OwnerConsoleTab.COMPLAINTS, NotificationRouter.resolveOwnerTab("", "urgent_requests"))
    assertEquals(OwnerConsoleTab.APPROVALS, NotificationRouter.resolveOwnerTab("", "payments"))
    assertEquals(OwnerConsoleTab.HANDOVER, NotificationRouter.resolveOwnerTab("handover", "handover"))

    assertEquals(RiderTab.DELIVERIES, NotificationRouter.resolveRiderTab("", "urgent_requests"))
    assertEquals(RiderTab.DELIVERIES, NotificationRouter.resolveRiderTab("deliveries", "orders"))
    assertEquals(RiderTab.PROFILE, NotificationRouter.resolveRiderTab("duty", ""))

    assertEquals(CustomerTab.HISTORY, NotificationRouter.resolveCustomerTab("history", "complaints"))
    assertEquals(CustomerTab.PAYMENTS, NotificationRouter.resolveCustomerTab("", "payments"))
    assertEquals(CustomerTab.ORDERS, NotificationRouter.resolveCustomerTab("", "orders"))
    assertEquals(CustomerTab.PROFILE, NotificationRouter.resolveCustomerTab("", "account"))
  }

  @Test
  fun notificationChannels_mapsCategoriesAndPersistsDeviceId() {
    assertEquals(NotificationChannels.CHANNEL_COMPLAINTS, NotificationChannels.channelForCategory("complaints"))
    assertEquals(NotificationChannels.CHANNEL_URGENT, NotificationChannels.channelForCategory("urgent_requests"))
    assertEquals(NotificationChannels.CHANNEL_PAYMENTS, NotificationChannels.channelForCategory("payments"))
    assertEquals(NotificationChannels.CHANNEL_ORDERS, NotificationChannels.channelForCategory("orders"))
    assertEquals(NotificationChannels.CHANNEL_DELIVERIES, NotificationChannels.channelForCategory("deliveries"))
    assertEquals(NotificationChannels.CHANNEL_PAYMENTS, NotificationChannels.channelForCategory("billing"))
    assertEquals(NotificationChannels.CHANNEL_PAYMENTS, NotificationChannels.channelForCategory("cash_collections"))
    assertEquals(NotificationChannels.CHANNEL_PAYMENTS, NotificationChannels.channelForCategory("reminders"))
    assertEquals(NotificationChannels.CHANNEL_ANNOUNCEMENTS, NotificationChannels.channelForCategory("announcements"))
    assertEquals(NotificationChannels.CHANNEL_ALERTS, NotificationChannels.channelForCategory("stock"))
    assertEquals(NotificationChannels.CHANNEL_ALERTS, NotificationChannels.channelForCategory("unknown"))

    assertEquals(
      androidx.core.app.NotificationCompat.PRIORITY_DEFAULT,
      NotificationChannels.priorityForChannel(NotificationChannels.CHANNEL_PAYMENTS),
    )
    assertEquals(
      androidx.core.app.NotificationCompat.PRIORITY_DEFAULT,
      NotificationChannels.priorityForChannel(NotificationChannels.CHANNEL_ANNOUNCEMENTS),
    )
    assertEquals(
      androidx.core.app.NotificationCompat.PRIORITY_HIGH,
      NotificationChannels.priorityForChannel(NotificationChannels.CHANNEL_URGENT),
    )

    val context = ApplicationProvider.getApplicationContext<Context>()
    val firstId = FirestoreNotificationTokenService.getOrCreateDeviceId(context)
    val secondId = FirestoreNotificationTokenService.getOrCreateDeviceId(context)
    assertTrue(firstId.isNotBlank())
    assertEquals(firstId, secondId)
  }

  @Test
  fun notificationRouter_guardsSessionAndResolvesExpandedCategories() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val nav = PendingNotificationNav(
      notificationId = "n_stock_1",
      category = "stock",
      eventType = "stock_low_alert",
      relatedId = "stk_20270102",
      targetRole = "owner",
      targetTab = "stock",
      recipientUid = "owner_1",
    )
    val parsed = NotificationRouter.fromIntent(NotificationRouter.toLaunchIntent(context, nav))
    assertEquals("owner_1", parsed?.recipientUid)
    assertEquals(OwnerConsoleTab.STOCK, NotificationRouter.resolveOwnerTab("stock", "stock"))
    assertEquals(OwnerConsoleTab.HANDOVER, NotificationRouter.resolveOwnerTab("cash_collections", "cash_collections"))
    assertEquals(OwnerConsoleTab.BILLING, NotificationRouter.resolveOwnerTab("reminders", "reminders"))
    assertEquals(OwnerConsoleTab.DASHBOARD, NotificationRouter.resolveOwnerTab("announcements", "announcements"))
    assertEquals(RiderTab.DASHBOARD, NotificationRouter.resolveRiderTab("announcements", "announcements"))
    assertEquals(CustomerTab.HOME, NotificationRouter.resolveCustomerTab("announcements", "announcements"))
    assertEquals(CustomerTab.PAYMENTS, NotificationRouter.resolveCustomerTab("reminders", "reminders"))

    // Session mismatch guards
    assertFalse(NotificationRouter.matchesSession(null, "customer", "c1", "customer"))
    assertFalse(NotificationRouter.matchesSession("c2", "customer", "c1", "customer"))
    assertFalse(NotificationRouter.matchesSession("r1", "rider", "r1", "owner"))
    assertTrue(NotificationRouter.matchesSession("c1", "customer", "c1", "customer"))
    assertTrue(NotificationRouter.matchesSession("adm1", "admin", "adm1", "owner"))
    assertTrue(NotificationRouter.matchesSession("r1", "rider", "r1", "all"))

    // Labels
    assertEquals("Stock", formatNotificationCategoryLabel("stock"))
    assertEquals("Announcement", formatNotificationCategoryLabel("announcements"))
    assertEquals("Collection", formatNotificationCategoryLabel("cash_collections"))
    assertEquals("Reminder", formatNotificationCategoryLabel("reminders"))
  }

  @Test
  fun messagingService_deduplicatesWithinWindowAndClearsOnLogout() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    AquaFirebaseMessagingService.clearRecentCache(context)

    val t0 = 1_000_000L
    assertFalse(AquaFirebaseMessagingService.shouldSkipDuplicate(context, "notif_dup_1", t0))
    assertTrue(AquaFirebaseMessagingService.shouldSkipDuplicate(context, "notif_dup_1", t0 + 30_000L))
    // After 5-minute deduplication window expires, allow again
    assertFalse(AquaFirebaseMessagingService.shouldSkipDuplicate(context, "notif_dup_1", t0 + 6 * 60_000L))

    // Logout cleanup wipes cached role/token and dedup state
    val prefs = context.getSharedPreferences("aquaflow_fcm_prefs", Context.MODE_PRIVATE)
    prefs.edit()
      .putString("last_known_app_role", "rider")
      .putString("last_known_fcm_token", "fake_test_token_1234567890")
      .apply()
    FirestoreNotificationTokenService.clearLocalNotificationState(context)

    assertNull(prefs.getString("last_known_app_role", null))
    assertNull(prefs.getString("last_known_fcm_token", null))
    assertFalse(AquaFirebaseMessagingService.shouldSkipDuplicate(context, "notif_dup_1", t0 + 6 * 60_000L + 1000L))
  }

  @Test
  fun customerViewModel_marksSingleAndAllNotificationsReadAndHighlightsComplaint() = runTest {
    val flow = MutableStateFlow(
      listOf(
        NotificationDoc(
          id = "n1",
          userId = "cust_1",
          title = "Complaint Resolved",
          body = "Replacement bottle dispatched.",
          category = "complaints",
          relatedId = "cmp_99",
          targetTab = "history",
          readFlag = false,
          createdAt = Timestamp.now(),
        ),
        NotificationDoc(
          id = "n2",
          userId = "cust_1",
          title = "Urgent Rider Assigned",
          body = "Ali is on the way.",
          category = "urgent_requests",
          relatedId = "urg_12",
          targetTab = "urgent",
          readFlag = false,
          createdAt = Timestamp.now(),
        ),
      ),
    )
    val markedSingle = mutableListOf<String>()
    val markedAll = mutableListOf<List<String>>()
    val repo = object : CustomerDashboardRepository {
      override fun observeBottleBalance(customerId: String): Flow<BottleBalanceDoc?> = flowOf(null)
      override fun observeDeliveries(customerId: String): Flow<List<DeliveryDoc>> = flowOf(emptyList())
      override fun observePayments(customerId: String): Flow<List<PaymentDoc>> = flowOf(emptyList())
      override fun observeNotifications(userId: String): Flow<List<NotificationDoc>> = flow
      override fun observeComplaints(customerId: String): Flow<List<ComplaintDoc>> = flowOf(emptyList())
      override fun observeBottleExchangeTransactions(customerId: String): Flow<List<BottleExchangeTransactionDoc>> = flowOf(emptyList())
      override suspend fun submitComplaint(category: String, message: String): Result<String> = Result.success("cmp_1")
      override suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        markedSingle += notificationId
        return Result.success(Unit)
      }
      override suspend fun markAllNotificationsRead(userId: String, notificationIds: List<String>): Result<Unit> {
        markedAll += notificationIds
        return Result.success(Unit)
      }
    }

    val vm = CustomerDashboardViewModel("cust_1", repo)
    val job = backgroundScope.launch { vm.notificationsState.collect { } }
    advanceUntilIdle()

    vm.markNotificationRead("n1")
    vm.markAllNotificationsRead()
    vm.highlightComplaint("cmp_99")
    advanceUntilIdle()

    assertEquals(listOf("n1"), markedSingle)
    assertEquals(listOf(listOf("n1", "n2")), markedAll)
    assertEquals("cmp_99", vm.uiState.value.highlightedComplaintId)
    job.cancel()
  }

  @Test
  fun riderViewModel_observesUrgentRequestsAndNotificationsAndUpdatesStatus() = runTest {
    val urgentFlow = MutableStateFlow(
      listOf(
        UrgentRequestDoc(
          id = "urg_101",
          customerId = "cust_7",
          riderId = "rider_1",
          bottleQuantity = 3L,
          reason = "Need urgently before evening",
          status = "accepted",
        ),
      ),
    )
    val updatedUrgent = mutableListOf<Pair<String, String>>()
    val markedAll = mutableListOf<List<String>>()
    val notifFlow = MutableStateFlow(
      listOf(
        NotificationDoc(
          id = "rn_1",
          userId = "rider_1",
          title = "Urgent Water Request Assigned",
          body = "3 bottles to Model Town",
          category = "urgent_requests",
          relatedId = "urg_101",
          targetTab = "deliveries",
          readFlag = false,
        ),
      ),
    )

    val riderRepo = object : RiderRepository {
      override fun observeRiderProfile(uid: String): Flow<RiderProfileDoc?> = flowOf(RiderProfileDoc(uid = uid, fullName = "Usman"))
      override suspend fun updateOwnDutyStatus(dutyStatus: String, loadedFullBottles: Long?): Result<DutyPersistResult> =
        Result.success(DutyPersistResult(true, true, 100L))
    }
    val opsRepo = object : RiderOperationsRepository {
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
      ): Result<DeliveryWriteResult> = Result.success(DeliveryWriteResult(true, 1L))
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
      ): Result<BottleTxWriteResult> = Result.success(BottleTxWriteResult(referenceId))
      override suspend fun recordExtraOrEmptyBalanceUpdate(
        customerId: String,
        extraFullGiven: Long,
        emptiesReturned: Long,
      ): Result<Unit> = Result.success(Unit)
      override fun observeAssignedUrgentRequests(riderId: String): Flow<List<UrgentRequestDoc>> = urgentFlow
      override suspend fun updateAssignedUrgentRequestStatus(requestId: String, nextStatus: String): Result<Unit> {
        updatedUrgent += requestId to nextStatus
        return Result.success(Unit)
      }
    }
    val inboxRepo = object : NotificationInboxRepository {
      override fun observeNotifications(userId: String): Flow<List<NotificationDoc>> = notifFlow
      override suspend fun markAsRead(notificationId: String): Result<Unit> = Result.success(Unit)
      override suspend fun markAllAsRead(userId: String, notificationIds: List<String>): Result<Unit> {
        markedAll += notificationIds
        return Result.success(Unit)
      }
    }

    val vm = RiderViewModel(
      uid = "rider_1",
      riderProfileRepo = riderRepo,
      riderOpsRepo = opsRepo,
      notificationRepo = inboxRepo,
    )
    val job1 = backgroundScope.launch { vm.urgentRequestsState.collect { } }
    val job2 = backgroundScope.launch { vm.unreadNotificationCount.collect { } }
    advanceUntilIdle()

    assertEquals(1, vm.unreadNotificationCount.value)
    val req = (vm.urgentRequestsState.value as UiState.Success).data.first()
    vm.advanceUrgentRequestStatus(req, "out_for_delivery")
    vm.markAllNotificationsRead()
    advanceUntilIdle()

    assertEquals(listOf("urg_101" to "out_for_delivery"), updatedUrgent)
    assertEquals(listOf(listOf("rn_1")), markedAll)
    assertFalse(vm.actionState.value.isError)
    job1.cancel()
    job2.cancel()
  }

  @Test
  fun ownerViewModel_observesInboxAndHighlightsTappedComplaint() = runTest {
    val notifFlow = MutableStateFlow(
      listOf(
        NotificationDoc(
          id = "on_1",
          userId = "owner_1",
          title = "New Customer Complaint",
          body = "Water taste issue reported",
          category = "complaints",
          relatedId = "cmp_55",
          targetTab = "complaints",
          readFlag = false,
        ),
        NotificationDoc(
          id = "on_2",
          userId = "owner_1",
          title = "Already Read",
          body = "Older alert",
          category = "orders",
          readFlag = true,
        ),
      ),
    )
    val markedSingle = mutableListOf<String>()
    val fakePaymentsRepo = object : OwnerPaymentsRepository {
      override fun observeAllCustomers(): Flow<List<CustomerProfileDoc>> = flowOf(emptyList())
      override fun observeAllDeliveries(): Flow<List<DeliveryDoc>> = flowOf(emptyList())
      override fun observeAllPaymentSubmissions(): Flow<List<PaymentSubmissionDoc>> = flowOf(emptyList())
      override fun observeAllCashCollections(): Flow<List<CashCollectionDoc>> = flowOf(emptyList())
      override fun observeAllMonthlyBills(): Flow<List<MonthlyBillDoc>> = flowOf(emptyList())
      override fun observeAllHandovers(): Flow<List<RiderCashHandoverDoc>> = flowOf(emptyList())
      override suspend fun updateCustomerBottleRate(customerId: String, newRate: Double): Result<Unit> = Result.success(Unit)
      override suspend fun verifyDigitalPaymentSubmission(submission: PaymentSubmissionDoc, collectionType: String): Result<Unit> = Result.success(Unit)
      override suspend fun rejectDigitalPaymentSubmission(submission: PaymentSubmissionDoc, reason: String): Result<Unit> = Result.success(Unit)
      override suspend fun saveGeneratedMonthlyBill(bill: MonthlyBillDoc, advanceUsed: Double): Result<Unit> = Result.success(Unit)
      override suspend fun recordRiderCashHandover(reconciliation: RiderCashReconciliation, ownerNote: String?): Result<Unit> = Result.success(Unit)
    }
    val inboxRepo = object : NotificationInboxRepository {
      override fun observeNotifications(userId: String): Flow<List<NotificationDoc>> = notifFlow
      override suspend fun markAsRead(notificationId: String): Result<Unit> {
        markedSingle += notificationId
        return Result.success(Unit)
      }
      override suspend fun markAllAsRead(userId: String, notificationIds: List<String>): Result<Unit> = Result.success(Unit)
    }

    val vm = OwnerPaymentsViewModel(
      repository = fakePaymentsRepo,
      currentUid = "owner_1",
      isPrimaryOwner = true,
      initialLoadState = OwnerDataLoadState.Ready,
      notificationRepo = inboxRepo,
    )
    val job = backgroundScope.launch { vm.unreadNotificationCount.collect { } }
    advanceUntilIdle()

    assertEquals(1, vm.unreadNotificationCount.value)
    vm.openNotifications()
    assertTrue(vm.showNotificationsSheet.value)
    vm.markNotificationRead("on_1")
    vm.highlightItem("cmp_55")
    vm.closeNotifications()
    advanceUntilIdle()

    assertEquals(listOf("on_1"), markedSingle)
    assertEquals("cmp_55", vm.highlightedItemId.value)
    assertFalse(vm.showNotificationsSheet.value)
    vm.clearHighlightedItem()
    assertNull(vm.highlightedItemId.value)
    job.cancel()
  }

  @Test
  fun liveNotificationsDialog_and_riderUrgentCards_supportActionsAndNavigation() {
    var clickedId: String? = null
    var markedAll = false
    var updatedUrgentStatus: String? = null

    val docs = listOf(
      NotificationDoc(
        id = "doc_1",
        userId = "u1",
        title = "Urgent Water Request Assigned",
        body = "2 bottles needed now.",
        category = "urgent_requests",
        relatedId = "urg_8",
        readFlag = false,
      ),
    )

    composeTestRule.setContent {
      AquaFlowTheme {
        LiveNotificationsDialog(
          notificationsState = UiState.Success(docs),
          onDismiss = {},
          onNotificationClick = { clickedId = it.id },
          onMarkAllRead = { markedAll = true },
          testTagPrefix = "test_notif",
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Urgent Water Request Assigned").assertIsDisplayed()
    composeTestRule.onNodeWithTag("test_notif_mark_all_button").performClick()
    composeTestRule.onNodeWithTag("test_notif_item_doc_1").performClick()
    assertTrue(markedAll)
    assertEquals("doc_1", clickedId)
  }

  @Test
  fun riderAssignedDeliveriesTab_displaysUrgentCardAndTriggersStatusTransition() {
    var transition: String? = null
    val urgent = UrgentRequestDoc(
      id = "urg_22",
      customerId = "cust_9",
      riderId = "rider_1",
      bottleQuantity = 4L,
      reason = "Guest event today",
      status = "accepted",
    )

    composeTestRule.setContent {
      AquaFlowTheme {
        RiderAssignedDeliveriesTab(
          deliveriesState = UiState.Empty,
          selectedFilter = RiderDeliveryFilter.ALL,
          onSelectFilter = {},
          onSelectDelivery = {},
          urgentRequests = listOf(urgent),
          highlightedUrgentRequestId = "urg_22",
          onUpdateUrgentStatus = { _, next -> transition = next },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("rider_urgent_card_urg_22").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rider_urgent_out_urg_22").performClick()
    assertEquals("out_for_delivery", transition)
  }

  @Test
  fun notificationPermissionState_handlesFirstTimeGrantedDeniedAndPerUidOnboarding() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val shadowApp = Shadows.shadowOf(context as Application)
    NotificationPermissionState.clearForTest(context)

    // Denied initially: first-time dialog shows for a signed-in user, skipped for blank UID
    shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
    assertFalse(NotificationPermissionState.isPermissionGranted(context))
    assertFalse(NotificationPermissionState.shouldShowOnboardingDialog(context, ""))
    assertTrue(NotificationPermissionState.shouldShowOnboardingDialog(context, "cust_1"))
    assertFalse(NotificationPermissionState.hasRequestedSystemPermission(context))

    // Dismissing or completing onboarding stops repeat prompts for cust_1, not for cust_2
    NotificationPermissionState.markOnboardingCompleted(context, "cust_1")
    NotificationPermissionState.markSystemPermissionRequested(context)
    assertFalse(NotificationPermissionState.shouldShowOnboardingDialog(context, "cust_1"))
    assertTrue(NotificationPermissionState.hasRequestedSystemPermission(context))
    assertTrue(NotificationPermissionState.shouldShowOnboardingDialog(context, "cust_2"))

    // Once granted, onboarding dialog and settings redirect are both skipped
    shadowApp.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    assertTrue(NotificationPermissionState.isPermissionGranted(context))
    assertFalse(NotificationPermissionState.shouldShowOnboardingDialog(context, "cust_2"))
    assertFalse(NotificationPermissionState.shouldOpenSettingsDirectly(context))
  }

  @Test
  fun notificationPermissionDialog_triggersEnableAndDismissActions() {
    var enabledClicked = false
    var dismissed = false

    composeTestRule.setContent {
      AquaFlowTheme {
        NotificationPermissionExplanationDialog(
          openSettingsDirectly = false,
          onEnableClick = { enabledClicked = true },
          onDismiss = { dismissed = true },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("notif_perm_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notif_perm_enable_button").performClick()
    composeTestRule.onNodeWithTag("notif_perm_not_now_button").performClick()
    assertTrue(enabledClicked)
    assertTrue(dismissed)
  }

  @Test
  fun notificationDisabledBanner_triggersOpenSettingsAction() {
    var settingsOpened = false

    composeTestRule.setContent {
      AquaFlowTheme {
        NotificationDisabledBanner(
          onOpenSettings = { settingsOpened = true },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("notif_disabled_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("notif_disabled_open_settings_button").performClick()
    assertTrue(settingsOpened)
  }

  @Test
  fun notificationTokenCache_bindsRoleToUidAndClearsOnAccountSwitch() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    FirestoreNotificationTokenService.clearLocalNotificationState(context)

    // Pre-login token refresh caches token safely without assigning a role
    FirestoreNotificationTokenService.cacheLastToken(context, "fcm_tok_prelogin_123456")
    assertEquals("fcm_tok_prelogin_123456", FirestoreNotificationTokenService.getLastCachedToken(context))
    assertNull(FirestoreNotificationTokenService.getCachedRoleForUid(context, "admin_1"))

    // Binding role to admin_1 must not leak to cust_2 during account switch
    FirestoreNotificationTokenService.cacheLastKnownRole(context, "ADMIN", uid = "admin_1")
    assertEquals("admin", FirestoreNotificationTokenService.getCachedRoleForUid(context, "admin_1"))
    assertNull(FirestoreNotificationTokenService.getCachedRoleForUid(context, "cust_2"))

    // Verify all 4 role values normalize properly
    FirestoreNotificationTokenService.cacheLastKnownRole(context, "owner", uid = "owner_1")
    assertEquals("owner", FirestoreNotificationTokenService.getCachedRoleForUid(context, "owner_1"))
    FirestoreNotificationTokenService.cacheLastKnownRole(context, "rider", uid = "rider_1")
    assertEquals("rider", FirestoreNotificationTokenService.getCachedRoleForUid(context, "rider_1"))
    FirestoreNotificationTokenService.cacheLastKnownRole(context, "customer", uid = "cust_1")
    assertEquals("customer", FirestoreNotificationTokenService.getCachedRoleForUid(context, "cust_1"))

    // Logout clears cached uid, role, and token while keeping deviceId stable
    val deviceIdBefore = FirestoreNotificationTokenService.getOrCreateDeviceId(context)
    FirestoreNotificationTokenService.clearLocalNotificationState(context)
    assertNull(FirestoreNotificationTokenService.getLastCachedToken(context))
    assertNull(FirestoreNotificationTokenService.getCachedRoleForUid(context, "cust_1"))
    assertEquals(deviceIdBefore, FirestoreNotificationTokenService.getOrCreateDeviceId(context))
  }

  @Test
  fun messagingService_fallbackDedupKey_handlesDelimitersSafely() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    AquaFirebaseMessagingService.clearRecentCache(context)

    val keyFromId = AquaFirebaseMessagingService.buildDedupKey(
      notificationId = "n_42",
      messageId = "msg_99",
      title = "Order Update",
      body = "Delivered",
      relatedId = "ord_1",
      eventType = "order_delivered",
    )
    assertEquals("n_42", keyFromId)

    val fallbackKey = AquaFirebaseMessagingService.buildDedupKey(
      notificationId = "",
      messageId = null,
      title = "Order: #104; Ready",
      body = "Time: 10:30 AM; Rider assigned",
      relatedId = "ord_104",
      eventType = "order_assigned",
    )
    assertTrue(fallbackKey.startsWith("Order: #104; Ready|"))

    val t0 = 2_000_000L
    assertFalse(AquaFirebaseMessagingService.shouldSkipDuplicate(context, fallbackKey, t0))
    assertTrue(AquaFirebaseMessagingService.shouldSkipDuplicate(context, fallbackKey, t0 + 15_000L))
    assertFalse(AquaFirebaseMessagingService.shouldSkipDuplicate(context, fallbackKey, t0 + 6 * 60_000L))
  }
}
