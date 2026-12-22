package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.models.AccountRole
import com.example.models.AdminProfileDoc
import com.example.models.CashCollectionDoc
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.PaymentSubmissionDoc
import com.example.models.RiderCashHandoverDoc
import com.example.models.RiderCashReconciliation
import com.example.models.RoleResolutionPolicy
import com.example.models.UserRole
import com.example.repositories.AdminManagementRepository
import com.example.repositories.OwnerPaymentsRepository
import com.google.firebase.auth.FirebaseUser
import com.example.ui.screens.auth.OwnerLoginScreen
import com.example.ui.screens.owner.OwnerPaymentsConsoleContent
import com.example.ui.theme.AquaFlowTheme
import com.example.viewmodels.LoginViewModel
import com.example.viewmodels.OwnerActionState
import com.example.viewmodels.OwnerConsoleTab
import com.example.viewmodels.OwnerPaymentsViewModel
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

  private class FakeAdminManagementRepository : AdminManagementRepository {
    val adminsFlow = MutableStateFlow<List<AdminProfileDoc>>(emptyList())
    val singleProfileFlow = MutableStateFlow<AdminProfileDoc?>(null)
    var createCalls = 0
    var statusUpdates = 0

    override fun observeAdmins(): Flow<List<AdminProfileDoc>> = adminsFlow
    override fun observeAdminProfile(uid: String): Flow<AdminProfileDoc?> = singleProfileFlow
    override suspend fun getAdminProfileOnce(uid: String): AdminProfileDoc? = singleProfileFlow.value
    override suspend fun ensurePrimaryOwnerRecord(user: FirebaseUser): Result<AdminProfileDoc?> =
      Result.success(singleProfileFlow.value)

    override suspend fun createAdminAccount(
      email: String,
      password: String,
      fullName: String,
      permissions: Map<String, Boolean>,
    ): Result<Unit> {
      createCalls += 1
      return Result.success(Unit)
    }

    override suspend fun updateAdminStatus(uid: String, newStatus: String): Result<Unit> {
      statusUpdates += 1
      return Result.success(Unit)
    }

    override suspend fun updateAdminPermissions(uid: String, permissions: Map<String, Boolean>) = Result.success(Unit)
    override suspend fun sendPasswordReset(email: String) = Result.success(Unit)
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
  fun primaryOwner_seesAdminsTabAndCanOpenCreateAdminDialog() {
    val sampleAdmin = AdminProfileDoc(
      uid = "adm_1",
      fullName = "Bilal Supervisor",
      email = "bilal@aquaflow.pk",
      role = "admin",
      accountStatus = "active",
      permissions = mapOf("customers" to true, "orders" to true, "payments" to false),
    )

    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerPaymentsConsoleContent(
          ownerName = "Plant Owner",
          isPrimaryOwner = true,
          selectedTab = OwnerConsoleTab.ADMINS,
          actionState = OwnerActionState(),
          customers = emptyList(),
          submissions = emptyList(),
          cashCollections = emptyList(),
          monthlyBills = emptyList(),
          handovers = emptyList(),
          admins = listOf(sampleAdmin),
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

    composeTestRule.onNodeWithTag("owner_tabs_row").performScrollToNode(hasTestTag("owner_tab_admins"))
    composeTestRule.onNodeWithTag("owner_tab_admins").assertIsDisplayed()
    composeTestRule.onNodeWithTag("create_admin_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_card_adm_1").assertIsDisplayed()

    // Open create admin dialog
    composeTestRule.onNodeWithTag("create_admin_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("create_admin_name_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("create_admin_email_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("create_admin_password_input").assertIsDisplayed()
  }

  @Test
  fun subordinateAdmin_onlySeesPermittedTabsAndCannotManageAdmins() {
    composeTestRule.setContent {
      AquaFlowTheme {
        OwnerPaymentsConsoleContent(
          ownerName = "Subordinate Admin",
          isPrimaryOwner = false,
          adminPermissions = mapOf(
            "customers" to true,
            "payments" to false,
            "riders" to false,
            "reports" to false,
          ),
          selectedTab = OwnerConsoleTab.RATES,
          actionState = OwnerActionState(),
          customers = emptyList(),
          submissions = emptyList(),
          cashCollections = emptyList(),
          monthlyBills = emptyList(),
          handovers = emptyList(),
          admins = emptyList(),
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

    // Permitted tab for "customers"
    composeTestRule.onNodeWithTag("owner_tab_rates").assertIsDisplayed()
    // Restricted tabs must not appear
    assertEquals(0, composeTestRule.onAllNodesWithTag("owner_tab_approvals").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("owner_tab_admins").fetchSemanticsNodes().size)
    assertEquals(0, composeTestRule.onAllNodesWithTag("owner_tab_handover").fetchSemanticsNodes().size)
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
  fun ownerPaymentsViewModel_enforcesPrimaryOwnerAndPermissionGuards() {
    val fakePayments = FakeOwnerPaymentsRepository()
    val fakeAdminRepo = FakeAdminManagementRepository()

    val subordinateVm = OwnerPaymentsViewModel(
      repository = fakePayments,
      adminRepository = fakeAdminRepo,
      currentUid = "sub_1",
      isPrimaryOwner = false,
    )

    // Subordinate admin cannot create admins or verify payments without permission
    subordinateVm.createAdmin("x@test.com", "secret123", "Test", mapOf("payments" to true))
    assertTrue(subordinateVm.actionState.value.isError)
    assertEquals(0, fakeAdminRepo.createCalls)

    subordinateVm.updateAdminStatus("sub_2", "inactive")
    assertTrue(subordinateVm.actionState.value.isError)
    assertEquals(0, fakeAdminRepo.statusUpdates)

    subordinateVm.updateBottleRate("cust_1", 150.0)
    assertTrue(subordinateVm.actionState.value.isError)

    // Primary owner can create admins
    val ownerVm = OwnerPaymentsViewModel(
      repository = fakePayments,
      adminRepository = fakeAdminRepo,
      currentUid = "owner_1",
      isPrimaryOwner = true,
    )
    ownerVm.createAdmin("newadmin@aquaflow.pk", "secret123", "New Admin", mapOf("customers" to true))
    assertFalse(ownerVm.actionState.value.isError)
    assertEquals(1, fakeAdminRepo.createCalls)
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

    // 2. Same email under a different UID must NOT qualify as primary owner candidate
    assertFalse(
      RoleResolutionPolicy.isPrimaryOwnerBootstrapCandidate(
        uid = "wrong_uid_attacker",
        email = "hunainhaider811@gmail.com",
        isEmailVerified = true,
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
}
