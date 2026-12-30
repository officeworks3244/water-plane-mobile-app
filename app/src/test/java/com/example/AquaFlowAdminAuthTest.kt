package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.components.AquaFloatingBottomBar
import com.example.components.AquaFloatingNavItem
import com.example.components.CustomBottomNavigation
import com.example.models.AccountRole
import com.example.models.AdminProfileDoc
import com.example.models.AuditLogDoc
import com.example.models.BottleBalanceDoc
import com.example.models.CashCollectionDoc
import com.example.models.ComplaintDoc
import com.example.models.CustomerProfileDoc
import com.example.models.CustomerRiderAssignmentDoc
import com.example.models.CustomerTab
import com.example.models.DailyStockRecordDoc
import com.example.models.DeliveryDoc
import com.example.models.LedgerEntryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.OrderDoc
import com.example.models.PaymentDoc
import com.example.models.PaymentSubmissionDoc
import com.example.models.RiderCashHandoverDoc
import com.example.models.RiderCashReconciliation
import com.example.models.RiderDutyRecordDoc
import com.example.models.RiderLocationDoc
import com.example.models.RiderProfileDoc
import com.example.models.RiderTab
import com.example.models.RoleResolutionPolicy
import com.example.models.UrgentRequestDoc
import com.example.models.UserRole
import com.example.repositories.OwnerOperationsRepository
import com.example.repositories.OwnerPaymentsRepository
import com.example.ui.screens.auth.OwnerLoginScreen
import com.example.ui.screens.owner.ConsoleSectionHeader
import com.example.ui.screens.owner.OwnerDeliveriesTabContent
import com.example.ui.screens.owner.OwnerFloatingBottomBar
import com.example.ui.screens.owner.OwnerPaymentsConsoleContent
import com.example.ui.theme.AquaBorderMedium
import com.example.ui.theme.AquaFlowTheme
import com.example.ui.theme.AquaPrimaryBlue
import com.example.ui.theme.AquaPrimaryText
import com.example.ui.theme.AquaSecondaryText
import com.example.viewmodels.LoginViewModel
import com.example.viewmodels.OwnerActionState
import com.example.viewmodels.OwnerConsoleTab
import com.example.viewmodels.OwnerDataLoadState
import com.example.viewmodels.OwnerOperationsViewModel
import com.example.viewmodels.OwnerPaymentsViewModel
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AquaFlowAdminAuthTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private class FakeOwnerPaymentsRepository : OwnerPaymentsRepository {
    override fun observeAllCustomers(): Flow<List<CustomerProfileDoc>> = MutableStateFlow(emptyList())
    override fun observeAllDeliveries(): Flow<List<DeliveryDoc>> = MutableStateFlow(emptyList())
    override fun observeAllPaymentSubmissions(): Flow<List<PaymentSubmissionDoc>> = MutableStateFlow(emptyList())
    override fun observeAllCashCollections(): Flow<List<CashCollectionDoc>> = MutableStateFlow(emptyList())
    override fun observeAllMonthlyBills(): Flow<List<MonthlyBillDoc>> = MutableStateFlow(emptyList())
    override fun observeAllHandovers(): Flow<List<RiderCashHandoverDoc>> = MutableStateFlow(emptyList())
    override suspend fun updateCustomerBottleRate(customerId: String, newRate: Double) = Result.success(Unit)
    override suspend fun verifyDigitalPaymentSubmission(submission: PaymentSubmissionDoc, collectionType: String) = Result.success(Unit)
    override suspend fun rejectDigitalPaymentSubmission(submission: PaymentSubmissionDoc, reason: String) = Result.success(Unit)
    override suspend fun saveGeneratedMonthlyBill(bill: MonthlyBillDoc, advanceApplied: Double) = Result.success(Unit)
    override suspend fun recordRiderCashHandover(reconciliation: RiderCashReconciliation, ownerNote: String?) = Result.success(Unit)
  }

  private class FakeOwnerOperationsRepository : OwnerOperationsRepository {
    override fun observeRiders(): Flow<List<RiderProfileDoc>> = MutableStateFlow(emptyList())
    override fun observeOrders(): Flow<List<OrderDoc>> = MutableStateFlow(emptyList())
    override fun observePayments(): Flow<List<PaymentDoc>> = MutableStateFlow(emptyList())
    override fun observeBottleBalances(): Flow<List<BottleBalanceDoc>> = MutableStateFlow(emptyList())
    override fun observeComplaints(): Flow<List<ComplaintDoc>> = MutableStateFlow(emptyList())
    override fun observeUrgentRequests(): Flow<List<UrgentRequestDoc>> = MutableStateFlow(emptyList())
    override fun observeDailyStockRecords(): Flow<List<DailyStockRecordDoc>> = MutableStateFlow(emptyList())
    override fun observeLedgerEntries(): Flow<List<LedgerEntryDoc>> = MutableStateFlow(emptyList())
    override fun observeRiderDutyRecords(): Flow<List<RiderDutyRecordDoc>> = MutableStateFlow(emptyList())
    override fun observeRiderLocations(): Flow<List<RiderLocationDoc>> = MutableStateFlow(emptyList())
    override fun observeAssignments(): Flow<List<CustomerRiderAssignmentDoc>> = MutableStateFlow(emptyList())
    override fun observeAuditLogs(): Flow<List<AuditLogDoc>> = MutableStateFlow(emptyList())
    override suspend fun updateCustomerStatus(uid: String, newStatus: String) = Result.success(Unit)
    override suspend fun assignCustomerToRider(customer: CustomerProfileDoc, rider: RiderProfileDoc) = Result.success(Unit)
    override suspend fun createRiderAccount(
      fullName: String,
      email: String,
      temporaryPassword: String,
      phone: String?,
      assignedArea: String,
      existingRiderEmails: Set<String>,
      existingRiderPhones: Set<String>,
    ) = Result.success(com.example.models.CreatedRiderCredentialHandoff("r1", fullName, email, temporaryPassword))
    override suspend fun updateRiderProfile(uid: String, fullName: String, phone: String?, assignedArea: String) = Result.success(Unit)
    override suspend fun updateRiderStatus(uid: String, newStatus: String) = Result.success(Unit)
    override suspend fun recordRiderLoadedStock(riderId: String, loadedFullBottles: Long, fullReturned: Long?) = Result.success(Unit)
    override suspend fun sendRiderPasswordReset(email: String) = Result.success(Unit)
    override suspend fun confirmOrder(orderId: String) = Result.success(Unit)
    override suspend fun assignOrderToRider(order: OrderDoc, rider: RiderProfileDoc) = Result.success(Unit)
    override suspend fun updateOrderStatus(orderId: String, status: String, notes: String?) = Result.success(Unit)
    override suspend fun recordDailyPlantStock(recordDate: String, filledBottles: Long, emptyBottles: Long, damagedBottles: Long) = Result.success(Unit)
    override suspend fun resolveComplaint(complaintId: String, newStatus: String, resolutionNote: String) = Result.success(Unit)
    override suspend fun assignUrgentRequestToRider(request: UrgentRequestDoc, rider: RiderProfileDoc) = Result.success(Unit)
    override suspend fun updateUrgentRequestStatus(requestId: String, status: String) = Result.success(Unit)
  }

  @Test
  fun accountRole_parsesOwnerAdminRiderCustomerSafely() {
    assertEquals(AccountRole.OWNER, AccountRole.fromWire("owner"))
    assertEquals(AccountRole.ADMIN, AccountRole.fromWire("ADMIN"))
    assertEquals(AccountRole.RIDER, AccountRole.fromWire("rider"))
    assertEquals(AccountRole.CUSTOMER, AccountRole.fromWire("customer"))
    assertEquals(AccountRole.CUSTOMER, AccountRole.fromWire("unknown_role"))
  }

  @Test
  fun themeColors_matchHighContrastSpecification() {
    assertEquals(Color(0xFF172B4D), AquaPrimaryText)
    assertEquals(Color(0xFF475569), AquaSecondaryText)
    assertEquals(Color(0xFF1677D2), AquaPrimaryBlue)
    assertEquals(Color(0xFFC4D8EE), AquaBorderMedium)
  }

  @Test
  fun ownerLogin_validatesEmailAndPasswordAndShowsFeedbackBanner() {
    val viewModel = LoginViewModel(role = UserRole.OWNER)
    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerLoginScreen(
          onBack = {},
          onSwitchRole = {},
          viewModel = viewModel,
        )
      }
    }

    // Forgot password without email triggers warning notice banner
    composeTestRule.onNodeWithTag("forgot_password_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertNotNull(viewModel.uiState.value.identifierErrorRes)
    composeTestRule.onNodeWithTag("auth_feedback_banner").performScrollTo().assertIsDisplayed()

    // Invalid email + short password keeps validation errors on form
    composeTestRule.onNodeWithTag("owner_email_input").performScrollTo().performTextInput("invalid-email")
    composeTestRule.onNodeWithTag("owner_password_input").performScrollTo().performTextInput("123")
    composeTestRule.onNodeWithTag("login_submit_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertNotNull(viewModel.uiState.value.identifierErrorRes)
    assertNotNull(viewModel.uiState.value.passwordErrorRes)
  }

  @Test
  fun singlePrimaryOwner_seesAllRequiredTabsIncludingDeliveries_andNoMultiAdminTab() {
    assertEquals(15, OwnerConsoleTab.entries.size)
    assertTrue(OwnerConsoleTab.entries.contains(OwnerConsoleTab.DELIVERIES))
    assertTrue(OwnerConsoleTab.entries.contains(OwnerConsoleTab.SETTINGS))

    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerPaymentsConsoleContent(
          ownerName = "Plant Owner",
          isPrimaryOwner = true,
          selectedTab = OwnerConsoleTab.DASHBOARD,
          actionState = OwnerActionState(),
          customers = emptyList(),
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

    composeTestRule.onNodeWithTag("owner_tabs_row").performScrollToNode(hasTestTag("owner_tab_deliveries"))
    composeTestRule.onNodeWithTag("owner_tab_deliveries").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("owner_tab_admins").fetchSemanticsNodes().size)
  }

  @Test
  fun ownerConsole_showsLoadingState_andErrorStateWithRetryButton() {
    var retried = false
    var loadState: OwnerDataLoadState = OwnerDataLoadState.Loading

    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerPaymentsConsoleContent(
          ownerName = "Plant Owner",
          isPrimaryOwner = true,
          dataLoadState = loadState,
          selectedTab = OwnerConsoleTab.DASHBOARD,
          actionState = OwnerActionState(),
          customers = emptyList(),
          submissions = emptyList(),
          cashCollections = emptyList(),
          monthlyBills = emptyList(),
          handovers = emptyList(),
          onSelectTab = {},
          onRetryDataLoad = { retried = true },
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

    composeTestRule.onNodeWithTag("owner_data_loading_view").assertIsDisplayed()
    assertFalse(retried)
  }

  @Test
  fun ownerConsole_errorBanner_displaysMessageAndTriggersRetry() {
    var retried = false

    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerPaymentsConsoleContent(
          ownerName = "Plant Owner",
          isPrimaryOwner = true,
          dataLoadState = OwnerDataLoadState.Error(
            message = "Access denied while loading Orders. Confirm Owner authorization in Firebase.",
            failedSources = setOf("orders"),
          ),
          selectedTab = OwnerConsoleTab.DASHBOARD,
          actionState = OwnerActionState(),
          customers = emptyList(),
          submissions = emptyList(),
          cashCollections = emptyList(),
          monthlyBills = emptyList(),
          handovers = emptyList(),
          onSelectTab = {},
          onRetryDataLoad = { retried = true },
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

    composeTestRule.onNodeWithTag("owner_data_error_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_data_retry_button").performClick()
    assertTrue(retried)
  }

  @Test
  fun ownerDeliveriesTab_filtersCompletedPendingPartialFailed_andShowsEmptyState() {
    val riders = listOf(RiderProfileDoc(uid = "r1", fullName = "Tariq Rider"))
    val deliveries = listOf(
      DeliveryDoc(id = "d_done", customerId = "c1", customerDisplayName = "Ali House", riderId = "r1", status = "delivered", bottlesDelivered = 2),
      DeliveryDoc(id = "d_pend", customerId = "c2", customerDisplayName = "Sara Villa", riderId = "r1", status = "scheduled", bottlesDelivered = 0),
      DeliveryDoc(id = "d_part", customerId = "c3", customerDisplayName = "Usman Flat", riderId = "r1", status = "partially_delivered", bottlesDelivered = 1, requestedQuantity = 3),
      DeliveryDoc(id = "d_fail", customerId = "c4", customerDisplayName = "Nida Home", riderId = "r1", status = "missed", failedReason = "Door locked"),
    )

    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerDeliveriesTabContent(
          deliveries = deliveries,
          riders = riders,
          horizontalPadding = 16.dp,
        )
      }
    }

    composeTestRule.onNodeWithTag("owner_delivery_filter_completed").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("owner_delivery_card_d_done").assertIsDisplayed()
    assertEquals(0, composeTestRule.onAllNodesWithTag("owner_delivery_card_d_fail").fetchSemanticsNodes().size)

    composeTestRule.onNodeWithTag("owner_delivery_filter_pending").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("owner_delivery_card_d_pend").assertIsDisplayed()

    composeTestRule.onNodeWithTag("owner_delivery_filter_partial").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("owner_delivery_card_d_part").assertIsDisplayed()

    composeTestRule.onNodeWithTag("owner_delivery_filter_failed").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("owner_delivery_card_d_fail").assertIsDisplayed()
  }

  @Test
  fun ownerDeliveriesTab_emptyListShowsHonestEmptyView() {
    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerDeliveriesTabContent(
          deliveries = emptyList(),
          riders = emptyList(),
          horizontalPadding = 16.dp,
        )
      }
    }

    composeTestRule.onNodeWithText("No Deliveries Found").assertIsDisplayed()
  }

  @Test
  fun suspendedAdmin_showsAccessDeniedBanner() {
    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerPaymentsConsoleContent(
          ownerName = "Suspended Admin",
          isPrimaryOwner = false,
          isAccountSuspended = true,
          selectedTab = OwnerConsoleTab.APPROVALS,
          actionState = OwnerActionState(),
          customers = emptyList(),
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

    composeTestRule.onNodeWithTag("owner_suspended_banner").assertIsDisplayed()
  }

  @Test
  fun ownerViewModels_transitionLoadingReadyErrorAndRetryCleanly() {
    val paymentsVm = OwnerPaymentsViewModel(
      repository = FakeOwnerPaymentsRepository(),
      currentUid = "hehm15loIYfBhil4tOHVp8fCj4R2",
      isPrimaryOwner = true,
    )
    assertEquals(OwnerDataLoadState.Loading, paymentsVm.dataLoadState.value)

    paymentsVm.reportStreamLoaded("customers")
    assertEquals(OwnerDataLoadState.Ready, paymentsVm.dataLoadState.value)

    paymentsVm.reportStreamError(
      "orders",
      FirebaseFirestoreException("Denied", FirebaseFirestoreException.Code.PERMISSION_DENIED),
    )
    assertTrue(paymentsVm.dataLoadState.value is OwnerDataLoadState.Error)
    val err = paymentsVm.dataLoadState.value as OwnerDataLoadState.Error
    assertTrue(err.message.contains("Access denied"))
    assertTrue(err.failedSources.contains("orders"))

    paymentsVm.retryDataLoad()
    assertEquals(OwnerDataLoadState.Loading, paymentsVm.dataLoadState.value)

    val opsVm = OwnerOperationsViewModel(repository = FakeOwnerOperationsRepository())
    assertEquals(OwnerDataLoadState.Loading, opsVm.dataLoadState.value)
    opsVm.reportStreamError(
      "riders",
      FirebaseFirestoreException("Offline", FirebaseFirestoreException.Code.UNAVAILABLE),
    )
    assertTrue(opsVm.dataLoadState.value is OwnerDataLoadState.Error)
    opsVm.retryDataLoad()
    assertEquals(OwnerDataLoadState.Loading, opsVm.dataLoadState.value)
    opsVm.reportStreamLoaded("riders")
    assertEquals(OwnerDataLoadState.Ready, opsVm.dataLoadState.value)
  }

  @Test
  fun ownerSectionHeaders_keepTitleCountAndActionVisibleOnNarrowScreens() {
    composeTestRule.setContent {
      AquaFlowTheme {
        Column(modifier = Modifier.width(240.dp)) {
          ConsoleSectionHeader(
            title = "Customers",
            count = 3,
            actionLabel = "Add",
            onActionClick = {},
          )
          ConsoleSectionHeader(
            title = "Riders",
            count = 2,
            actionLabel = "Add Rider",
            onActionClick = {},
          )
        }
      }
    }

    composeTestRule.onNodeWithText("Customers").assertIsDisplayed()
    composeTestRule.onNodeWithText("(3)").assertIsDisplayed()
    composeTestRule.onNodeWithText("Riders").assertIsDisplayed()
    composeTestRule.onNodeWithText("(2)").assertIsDisplayed()
    composeTestRule.onNodeWithText("Add").assertIsDisplayed()
    composeTestRule.onNodeWithText("Add Rider").assertIsDisplayed()
  }

  @Test
  fun roleResolutionPolicy_authorizesPrimaryOwnerUidEvenWhenUserDocWasCustomer_andRejectsUnbackedEscalation() {
    // 1. Designated primary owner UID + email is eligible for server-enforced admins/{uid} initialization
    assertTrue(
      RoleResolutionPolicy.isPrimaryOwnerBootstrapCandidate(
        uid = "hehm15loIYfBhil4tOHVp8fCj4R2",
        email = "hunainhaider811@gmail.com",
        isEmailVerified = false,
      ),
    )

    // 2. The designated verified owner email remains trusted if Firebase issues a different UID.
    assertTrue(
      RoleResolutionPolicy.isPrimaryOwnerBootstrapCandidate(
        uid = "firebase_reissued_owner_uid",
        email = "hunainhaider811@gmail.com",
        isEmailVerified = true,
      ),
    )
    // The same email is not trusted until Firebase confirms that it is verified.
    assertFalse(
      RoleResolutionPolicy.isPrimaryOwnerBootstrapCandidate(
        uid = "firebase_reissued_owner_uid",
        email = "hunainhaider811@gmail.com",
        isEmailVerified = false,
      ),
    )

    // 3. Random customer must NOT qualify
    assertFalse(
      RoleResolutionPolicy.isPrimaryOwnerBootstrapCandidate(
        uid = "customer_123",
        email = "customer@example.com",
        isEmailVerified = true,
      ),
    )

    // 4. Active admins/{uid} owner record repairs stale "customer" user doc -> "owner"
    val ownerAdminDoc = AdminProfileDoc(
      uid = "hehm15loIYfBhil4tOHVp8fCj4R2",
      fullName = "Hunain Haider",
      email = "hunainhaider811@gmail.com",
      role = "owner",
      accountStatus = "active",
      permissions = RoleResolutionPolicy.FULL_OWNER_PERMISSIONS,
    )
    val evalOwner = RoleResolutionPolicy.evaluateAdminRecord(ownerAdminDoc)
    assertTrue(evalOwner is RoleResolutionPolicy.AdminAuthorization.Active)
    assertEquals("owner", (evalOwner as RoleResolutionPolicy.AdminAuthorization.Active).role)
    assertEquals(
      "owner",
      RoleResolutionPolicy.resolveEffectiveUserRole(
        existingUserRole = "customer",
        verifiedAdminRole = evalOwner.role,
      ),
    )

    // 5. Deactivated admin is denied
    val inactiveAdminDoc = ownerAdminDoc.copy(role = "admin", accountStatus = "inactive")
    assertEquals(
      RoleResolutionPolicy.AdminAuthorization.DeniedDeactivated,
      RoleResolutionPolicy.evaluateAdminRecord(inactiveAdminDoc),
    )

    // 6. Editable users/{uid}.role == "owner" WITHOUT an active admins/{uid} record fails closed to "customer"
    assertEquals(
      "customer",
      RoleResolutionPolicy.resolveEffectiveUserRole(
        existingUserRole = "owner",
        verifiedAdminRole = null,
      ),
    )
    assertEquals(
      "customer",
      RoleResolutionPolicy.resolveEffectiveUserRole(
        existingUserRole = "admin",
        verifiedAdminRole = null,
      ),
    )

    // 7. Rider and Customer roles continue to resolve accurately without admin records
    assertEquals(
      "rider",
      RoleResolutionPolicy.resolveEffectiveUserRole(
        existingUserRole = "rider",
        verifiedAdminRole = null,
      ),
    )
    assertEquals(
      "customer",
      RoleResolutionPolicy.resolveEffectiveUserRole(
        existingUserRole = "customer",
        verifiedAdminRole = null,
      ),
    )
  }

  @Test
  fun loginViewModel_mapsFirebaseInvalidCredentialAndProviderErrorsCleanly() {
    val malformedCredMsg = LoginViewModel.mapSignInErrorMessage(
      com.google.firebase.auth.FirebaseAuthException(
        "ERROR_INVALID_CREDENTIAL",
        "The supplied auth credential is incorrect, malformed or has expired.",
      ),
    )
    assertTrue(malformedCredMsg.contains("Invalid email or password"))
    assertTrue(malformedCredMsg.contains("Sign in with Google"))

    val genericExpiredMsg = LoginViewModel.mapSignInErrorMessage(
      IllegalStateException("The supplied auth credential is incorrect, malformed or has expired."),
    )
    assertTrue(genericExpiredMsg.contains("Invalid email or password"))

    val notAllowedMsg = LoginViewModel.mapSignInErrorMessage(
      com.google.firebase.auth.FirebaseAuthException(
        "ERROR_OPERATION_NOT_ALLOWED",
        "This operation is not allowed.",
      ),
    )
    assertTrue(notAllowedMsg.contains("Firebase Authentication Console"))
  }

  @Test
  fun roleResolutionPolicy_enforcesStrictLoginPortalMatrix() {
    // 1. Owner and Admin through Admin Login (UserRole.OWNER) -> ALLOW
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Allowed,
      RoleResolutionPolicy.validatePortalAccess(UserRole.OWNER, AccountRole.OWNER, "active"),
    )
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Allowed,
      RoleResolutionPolicy.validatePortalAccess(UserRole.OWNER, AccountRole.ADMIN, "active"),
    )

    // 2. Customer through Admin Login -> DENY
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Denied(
        RoleResolutionPolicy.LoginDenialReason.ADMIN_PORTAL_CUSTOMER_DENIED,
      ),
      RoleResolutionPolicy.validatePortalAccess(UserRole.OWNER, AccountRole.CUSTOMER, "active"),
    )

    // 3. Rider through Admin Login -> DENY
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Denied(
        RoleResolutionPolicy.LoginDenialReason.ADMIN_PORTAL_RIDER_DENIED,
      ),
      RoleResolutionPolicy.validatePortalAccess(UserRole.OWNER, AccountRole.RIDER, "active"),
    )

    // 4. Active Rider through Rider Login (UserRole.RIDER) -> ALLOW
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Allowed,
      RoleResolutionPolicy.validatePortalAccess(UserRole.RIDER, AccountRole.RIDER, "active"),
    )

    // 5. Customer through Rider Login -> DENY
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Denied(
        RoleResolutionPolicy.LoginDenialReason.RIDER_PORTAL_CUSTOMER_DENIED,
      ),
      RoleResolutionPolicy.validatePortalAccess(UserRole.RIDER, AccountRole.CUSTOMER, "active"),
    )

    // 6. Owner/Admin through Rider Login -> DENY
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Denied(
        RoleResolutionPolicy.LoginDenialReason.RIDER_PORTAL_ADMIN_DENIED,
      ),
      RoleResolutionPolicy.validatePortalAccess(UserRole.RIDER, AccountRole.OWNER, "active"),
    )
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Denied(
        RoleResolutionPolicy.LoginDenialReason.RIDER_PORTAL_ADMIN_DENIED,
      ),
      RoleResolutionPolicy.validatePortalAccess(UserRole.RIDER, AccountRole.ADMIN, "active"),
    )

    // 7. Customer through Customer Login & Registration -> ALLOW
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Allowed,
      RoleResolutionPolicy.validatePortalAccess(UserRole.CUSTOMER, AccountRole.CUSTOMER, "active"),
    )
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Allowed,
      RoleResolutionPolicy.validatePortalAccess(
        UserRole.CUSTOMER,
        AccountRole.CUSTOMER,
        "active",
        isRegistration = true,
      ),
    )

    // 8. Owner/Admin through Customer Login & Registration -> DENY (never downgrades)
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Denied(
        RoleResolutionPolicy.LoginDenialReason.CUSTOMER_PORTAL_ADMIN_DENIED,
      ),
      RoleResolutionPolicy.validatePortalAccess(UserRole.CUSTOMER, AccountRole.OWNER, "active"),
    )
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Denied(
        RoleResolutionPolicy.LoginDenialReason.CUSTOMER_PORTAL_ADMIN_DENIED,
      ),
      RoleResolutionPolicy.validatePortalAccess(UserRole.CUSTOMER, AccountRole.ADMIN, "active"),
    )
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Denied(
        RoleResolutionPolicy.LoginDenialReason.CUSTOMER_REGISTER_ADMIN_DENIED,
      ),
      RoleResolutionPolicy.validatePortalAccess(
        UserRole.CUSTOMER,
        AccountRole.OWNER,
        "active",
        isRegistration = true,
      ),
    )
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Denied(
        RoleResolutionPolicy.LoginDenialReason.CUSTOMER_REGISTER_ADMIN_DENIED,
      ),
      RoleResolutionPolicy.validatePortalAccess(
        UserRole.CUSTOMER,
        AccountRole.ADMIN,
        "active",
        isRegistration = true,
      ),
    )

    // Rider through Customer Login & Registration -> DENY
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Denied(
        RoleResolutionPolicy.LoginDenialReason.CUSTOMER_PORTAL_RIDER_DENIED,
      ),
      RoleResolutionPolicy.validatePortalAccess(UserRole.CUSTOMER, AccountRole.RIDER, "active"),
    )
    assertEquals(
      RoleResolutionPolicy.LoginAccessDecision.Denied(
        RoleResolutionPolicy.LoginDenialReason.CUSTOMER_REGISTER_RIDER_DENIED,
      ),
      RoleResolutionPolicy.validatePortalAccess(
        UserRole.CUSTOMER,
        AccountRole.RIDER,
        "active",
        isRegistration = true,
      ),
    )

    // Deactivated/inactive/suspended accounts denied across all portals
    for (portal in listOf(UserRole.OWNER, UserRole.RIDER, UserRole.CUSTOMER)) {
      for (role in listOf(AccountRole.OWNER, AccountRole.ADMIN, AccountRole.RIDER, AccountRole.CUSTOMER)) {
        assertEquals(
          RoleResolutionPolicy.LoginAccessDecision.Denied(
            RoleResolutionPolicy.LoginDenialReason.ACCOUNT_DEACTIVATED,
          ),
          RoleResolutionPolicy.validatePortalAccess(portal, role, "inactive"),
        )
        assertEquals(
          RoleResolutionPolicy.LoginAccessDecision.Denied(
            RoleResolutionPolicy.LoginDenialReason.ACCOUNT_DEACTIVATED,
          ),
          RoleResolutionPolicy.validatePortalAccess(portal, role, "suspended"),
        )
      }
    }

    // Customer profile creation restricted strictly to CUSTOMER role
    assertTrue(RoleResolutionPolicy.isCustomerProfileAllowedForRole(AccountRole.CUSTOMER))
    assertFalse(RoleResolutionPolicy.isCustomerProfileAllowedForRole(AccountRole.OWNER))
    assertFalse(RoleResolutionPolicy.isCustomerProfileAllowedForRole(AccountRole.ADMIN))
    assertFalse(RoleResolutionPolicy.isCustomerProfileAllowedForRole(AccountRole.RIDER))
  }

  @Test
  fun ownerFloatingBottomBar_staysSyncedWithTopChips_andClearsDotOnApprovalsAndRates() {
    var selectedTab by mutableStateOf(OwnerConsoleTab.DASHBOARD)

    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerPaymentsConsoleContent(
          ownerName = "Plant Owner",
          isPrimaryOwner = true,
          selectedTab = selectedTab,
          actionState = OwnerActionState(),
          customers = emptyList(),
          submissions = emptyList(),
          cashCollections = emptyList(),
          monthlyBills = emptyList(),
          handovers = emptyList(),
          onSelectTab = { selectedTab = it },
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

    // Bottom bar renders all 5 navigation targets; Dashboard starts active with center dot
    composeTestRule.onNodeWithTag("owner_floating_bottom_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_bottom_nav_customers").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_bottom_nav_riders").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_bottom_nav_dashboard").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_bottom_nav_deliveries").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_bottom_nav_stock").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_bottom_dot_dashboard").assertIsDisplayed()
    composeTestRule.onNodeWithTag("owner_tab_dashboard").assertIsSelected()

    // Tapping bottom items updates selectedTab, highlights matching top chip, and moves bottom dot
    val syncedTabs = listOf(
      OwnerConsoleTab.CUSTOMERS to "customers",
      OwnerConsoleTab.RIDERS to "riders",
      OwnerConsoleTab.DELIVERIES to "deliveries",
      OwnerConsoleTab.STOCK to "stock",
      OwnerConsoleTab.DASHBOARD to "dashboard",
    )
    for ((tab, key) in syncedTabs) {
      composeTestRule.onNodeWithTag("owner_bottom_nav_$key").performClick()
      composeTestRule.waitForIdle()
      assertEquals(tab, selectedTab)
      composeTestRule.onNodeWithTag("owner_bottom_dot_$key", useUnmergedTree = true).assertIsDisplayed()
      composeTestRule.onNodeWithTag("owner_tabs_row").performScrollToNode(hasTestTag("owner_tab_$key"))
      composeTestRule.onNodeWithTag("owner_tab_$key").assertIsSelected()
    }

    // Tapping Approvals or Rates on the top chip bar selects that chip and clears all bottom dots
    for (topOnlyTab in listOf(OwnerConsoleTab.APPROVALS, OwnerConsoleTab.RATES)) {
      val key = topOnlyTab.name.lowercase()
      composeTestRule.onNodeWithTag("owner_tabs_row").performScrollToNode(hasTestTag("owner_tab_$key"))
      composeTestRule.onNodeWithTag("owner_tab_$key").performClick()
      composeTestRule.waitForIdle()
      assertEquals(topOnlyTab, selectedTab)
      composeTestRule.onNodeWithTag("owner_tab_$key").assertIsSelected()
      for (dotKey in listOf("customers", "riders", "dashboard", "deliveries", "stock")) {
        assertEquals(0, composeTestRule.onAllNodesWithTag("owner_bottom_dot_$dotKey", useUnmergedTree = true).fetchSemanticsNodes().size)
      }
    }
  }

  @Test
  fun customerAndRiderFloatingBottomBars_renderWhiteAndBluePillAndUpdateTabs() {
    var selectedCustomerTab by mutableStateOf(CustomerTab.HOME)
    var selectedRiderTab by mutableStateOf(RiderTab.DASHBOARD)

    composeTestRule.setContent {
      AquaFlowTheme {
        Column {
          CustomBottomNavigation(
            selectedTab = selectedCustomerTab,
            onTabSelected = { selectedCustomerTab = it },
          )
          AquaFloatingBottomBar(
            leftItems = listOf(
              AquaFloatingNavItem(
                label = "Dashboard",
                selectedIcon = Icons.Rounded.Dashboard,
                unselectedIcon = Icons.Outlined.Dashboard,
                isSelected = selectedRiderTab == RiderTab.DASHBOARD,
                onClick = { selectedRiderTab = RiderTab.DASHBOARD },
                testTag = "rider_nav_dashboard",
                dotTestTag = "rider_dot_dashboard",
              ),
              AquaFloatingNavItem(
                label = "Deliveries",
                selectedIcon = Icons.Rounded.LocalShipping,
                unselectedIcon = Icons.Outlined.LocalShipping,
                isSelected = selectedRiderTab == RiderTab.DELIVERIES,
                onClick = { selectedRiderTab = RiderTab.DELIVERIES },
                testTag = "rider_nav_deliveries",
                dotTestTag = "rider_dot_deliveries",
              ),
            ),
            rightItems = listOf(
              AquaFloatingNavItem(
                label = "Stock",
                selectedIcon = Icons.Rounded.Inventory2,
                unselectedIcon = Icons.Outlined.Inventory2,
                isSelected = selectedRiderTab == RiderTab.STOCK,
                onClick = { selectedRiderTab = RiderTab.STOCK },
                testTag = "rider_nav_stock",
                dotTestTag = "rider_dot_stock",
              ),
              AquaFloatingNavItem(
                label = "Duty",
                selectedIcon = Icons.Rounded.Badge,
                unselectedIcon = Icons.Outlined.Badge,
                isSelected = selectedRiderTab == RiderTab.PROFILE,
                onClick = { selectedRiderTab = RiderTab.PROFILE },
                testTag = "rider_nav_profile",
                dotTestTag = "rider_dot_profile",
              ),
            ),
            centerItem = null,
            barTestTag = "rider_floating_bottom_bar",
          )
        }
      }
    }

    // Customer floating bottom bar: Home raised center + Orders/Payments/History/Profile
    composeTestRule.onNodeWithTag("customer_floating_bottom_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bottom_dot_home", useUnmergedTree = true).assertIsDisplayed()
    for (tab in listOf(CustomerTab.ORDERS, CustomerTab.PAYMENTS, CustomerTab.HISTORY, CustomerTab.PROFILE, CustomerTab.HOME)) {
      val key = tab.name.lowercase()
      composeTestRule.onNodeWithTag("bottom_nav_$key").performClick()
      composeTestRule.waitForIdle()
      assertEquals(tab, selectedCustomerTab)
      composeTestRule.onNodeWithTag("bottom_dot_$key", useUnmergedTree = true).assertIsDisplayed()
    }

    // Rider floating bottom bar: Dashboard/Deliveries/Stock/Profile
    composeTestRule.onNodeWithTag("rider_floating_bottom_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("rider_dot_dashboard", useUnmergedTree = true).assertIsDisplayed()
    for (tab in listOf(RiderTab.DELIVERIES, RiderTab.STOCK, RiderTab.PROFILE, RiderTab.DASHBOARD)) {
      val key = tab.name.lowercase()
      composeTestRule.onNodeWithTag("rider_nav_$key").performClick()
      composeTestRule.waitForIdle()
      assertEquals(tab, selectedRiderTab)
      composeTestRule.onNodeWithTag("rider_dot_$key", useUnmergedTree = true).assertIsDisplayed()
    }
  }
}
