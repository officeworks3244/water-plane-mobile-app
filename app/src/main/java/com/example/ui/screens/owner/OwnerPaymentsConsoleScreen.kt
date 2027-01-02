package com.example.ui.screens.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.components.AquaAppBackground
import com.example.components.AquaBackdropVariant
import com.example.components.AquaEmptyView
import com.example.components.AquaErrorView
import com.example.components.AquaLanguageSelector
import com.example.components.AquaLoadingView
import com.example.components.AquaNoticeBanner
import com.example.components.AquaPrimaryButton
import com.example.components.AquaSecondaryButton
import com.example.components.LiveNotificationsDialog
import com.example.components.NotificationBellButton
import com.example.components.NotificationPermissionRequestEffect
import com.example.components.PaymentStatusChip
import com.example.components.adaptiveHorizontalPadding
import com.example.firebase.NotificationRouter
import com.example.firebase.PendingNotificationNav
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.localization.cashCollectionTypeLabel
import com.example.localization.digitalMethodLabel
import com.example.localization.formatBidiPkr
import com.example.localization.ownerTabLabel
import com.example.models.AuthNoticeKind
import com.example.models.BillingRunDoc
import com.example.models.BottleBalanceDoc
import com.example.models.CashCollectionDoc
import com.example.models.CashCollectionType
import com.example.models.ComplaintDoc
import com.example.models.CreatedRiderCredentialHandoff
import com.example.models.CustomerProfileDoc
import com.example.models.DailyStockRecordDoc
import com.example.models.DeliveryDoc
import com.example.models.LedgerEntryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.OrderDoc
import com.example.models.OwnerCalculations
import com.example.models.PaymentCalculator
import com.example.models.PaymentDoc
import com.example.models.PaymentSubmissionDoc
import com.example.models.PlantSettingsDoc
import com.example.models.RiderCashHandoverDoc
import com.example.models.RiderDutyRecordDoc
import com.example.models.RiderLocationDoc
import com.example.models.RiderProfileDoc
import com.example.models.UrgentRequestDoc
import com.example.models.UserDocument
import com.example.models.currentYearMonth
import com.example.models.formatDateOnly
import com.example.models.previousYearMonthKarachi
import com.example.ui.theme.AquaFlowThemeTokens
import com.example.viewmodels.OwnerActionState
import com.example.viewmodels.OwnerConsoleTab
import com.example.viewmodels.OwnerDataLoadState
import com.example.viewmodels.OwnerOperationsViewModel
import com.example.viewmodels.OwnerPaymentsViewModel

@Composable
fun OwnerPaymentsConsoleScreen(
  viewModel: OwnerPaymentsViewModel,
  userDoc: UserDocument,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
  operationsViewModel: OwnerOperationsViewModel? = null,
  pendingNotificationNav: PendingNotificationNav? = null,
  onConsumeNotificationNav: () -> Unit = {},
  onNotificationPermissionGranted: () -> Unit = {},
) {
  NotificationPermissionRequestEffect(
    userId = userDoc.uid,
    onPermissionGranted = onNotificationPermissionGranted,
  )

  val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
  val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
  val unreadNotificationCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
  val showNotificationsSheet by viewModel.showNotificationsSheet.collectAsStateWithLifecycle()
  val highlightedItemId by viewModel.highlightedItemId.collectAsStateWithLifecycle()
  val actionState by viewModel.actionState.collectAsStateWithLifecycle()
  val customers by viewModel.customers.collectAsStateWithLifecycle()
  val deliveries by viewModel.deliveries.collectAsStateWithLifecycle()
  val submissions by viewModel.submissions.collectAsStateWithLifecycle()
  val cashCollections by viewModel.cashCollections.collectAsStateWithLifecycle()
  val monthlyBills by viewModel.monthlyBills.collectAsStateWithLifecycle()
  val billingRuns by viewModel.billingRuns.collectAsStateWithLifecycle()
  val handovers by viewModel.handovers.collectAsStateWithLifecycle()
  val currentAdminProfile by viewModel.currentAdminProfile.collectAsStateWithLifecycle()
  val plantSettings by viewModel.plantSettings.collectAsStateWithLifecycle()
  val payLoadState by viewModel.dataLoadState.collectAsStateWithLifecycle()
  val isPrimaryOwner = userDoc.role.equals("owner", ignoreCase = true)

  val opsBanner = operationsViewModel?.opsBanner?.collectAsStateWithLifecycle()?.value ?: OwnerActionState()
  val opsLoadState = operationsViewModel?.dataLoadState?.collectAsStateWithLifecycle()?.value ?: OwnerDataLoadState.Ready
  val riders = operationsViewModel?.riders?.collectAsStateWithLifecycle()?.value ?: emptyList()
  val orders = operationsViewModel?.orders?.collectAsStateWithLifecycle()?.value ?: emptyList()
  val payments = operationsViewModel?.payments?.collectAsStateWithLifecycle()?.value ?: emptyList()
  val bottleBalances = operationsViewModel?.bottleBalances?.collectAsStateWithLifecycle()?.value ?: emptyList()
  val complaints = operationsViewModel?.complaints?.collectAsStateWithLifecycle()?.value ?: emptyList()
  val urgentRequests = operationsViewModel?.urgentRequests?.collectAsStateWithLifecycle()?.value ?: emptyList()
  val dailyStockRecords = operationsViewModel?.dailyStockRecords?.collectAsStateWithLifecycle()?.value ?: emptyList()
  val ledgerEntries = operationsViewModel?.ledgerEntries?.collectAsStateWithLifecycle()?.value ?: emptyList()
  val riderDutyRecords = operationsViewModel?.riderDutyRecords?.collectAsStateWithLifecycle()?.value ?: emptyList()
  val riderLocations = operationsViewModel?.riderLocations?.collectAsStateWithLifecycle()?.value ?: emptyList()
  val createdRiderHandoff = operationsViewModel?.lastCreatedRider?.collectAsStateWithLifecycle()?.value

  val mergedBanner = if (opsBanner.bannerMessage != null) opsBanner else actionState
  val mergedLoadState = when {
    payLoadState is OwnerDataLoadState.Error -> payLoadState
    opsLoadState is OwnerDataLoadState.Error -> opsLoadState
    payLoadState is OwnerDataLoadState.Loading && opsLoadState is OwnerDataLoadState.Loading -> OwnerDataLoadState.Loading
    else -> OwnerDataLoadState.Ready
  }

  val handleNotificationNavigation: (category: String, targetTab: String, relatedId: String) -> Unit = { category, targetTab, relatedId ->
    val resolvedTab = NotificationRouter.resolveOwnerTab(targetTab, category)
    viewModel.selectTab(resolvedTab)
    viewModel.highlightItem(relatedId)
  }

  LaunchedEffect(pendingNotificationNav) {
    val nav = pendingNotificationNav ?: return@LaunchedEffect
    if (!NotificationRouter.matchesSession(userDoc.uid, userDoc.role, nav.recipientUid, nav.targetRole)) {
      onConsumeNotificationNav()
      return@LaunchedEffect
    }
    if (nav.notificationId.isNotBlank()) {
      viewModel.markNotificationRead(nav.notificationId)
    }
    viewModel.closeNotifications()
    handleNotificationNavigation(nav.category, nav.targetTab, nav.relatedId)
    onConsumeNotificationNav()
  }

  OwnerPaymentsConsoleContent(
    ownerName = userDoc.fullName.ifBlank { userDoc.email },
    isPrimaryOwner = isPrimaryOwner,
    isAccountSuspended = !isPrimaryOwner && currentAdminProfile != null &&
      !currentAdminProfile!!.accountStatus.equals("active", ignoreCase = true),
    dataLoadState = mergedLoadState,
    selectedTab = selectedTab,
    actionState = mergedBanner.copy(isProcessing = actionState.isProcessing || opsBanner.isProcessing),
    customers = customers,
    submissions = submissions,
    cashCollections = cashCollections,
    monthlyBills = monthlyBills,
    billingRuns = billingRuns,
    handovers = handovers,
    deliveries = deliveries,
    riders = riders,
    orders = orders,
    payments = payments,
    bottleBalances = bottleBalances,
    complaints = complaints,
    urgentRequests = urgentRequests,
    dailyStockRecords = dailyStockRecords,
    ledgerEntries = ledgerEntries,
    riderDutyRecords = riderDutyRecords,
    riderLocations = riderLocations,
    createdRiderHandoff = createdRiderHandoff,
    onSelectTab = viewModel::selectTab,
    onRetryDataLoad = {
      viewModel.retryDataLoad()
      operationsViewModel?.retryDataLoad()
    },
    onDismissBanner = {
      viewModel.clearBanner()
      operationsViewModel?.clearBanner()
    },
    onVerifySubmission = viewModel::verifySubmission,
    onRejectSubmission = viewModel::rejectSubmission,
    onUpdateRate = viewModel::updateBottleRate,
    onGenerateBill = viewModel::generateMonthlyBillForCustomer,
    onGenerateMonthBatch = { month ->
      viewModel.generateMonthlyBillsForMonth(
        billingMonth = month,
        payments = payments,
        ledgerEntries = ledgerEntries,
      )
    },
    onSubmitHandover = viewModel::submitRiderHandover,
    onToggleCustomerStatus = { uid, st -> operationsViewModel?.updateCustomerStatus(uid, st) },
    onAssignCustomerRider = { cust, rider -> operationsViewModel?.assignCustomerToRider(cust, rider) },
    onCreateRider = { name, email, pass, phone, area -> operationsViewModel?.createRiderAccount(name, email, pass, phone, area) },
    onUpdateRider = { uid, name, phone, area -> operationsViewModel?.updateRiderProfile(uid, name, phone, area) },
    onToggleRiderStatus = { uid, st -> operationsViewModel?.updateRiderStatus(uid, st) },
    onRecordRiderStock = { id, loaded, returned -> operationsViewModel?.recordRiderLoadedStock(id, loaded, returned) },
    onResetRiderPassword = { email -> operationsViewModel?.sendRiderPasswordReset(email) },
    onDismissRiderHandoff = { operationsViewModel?.clearCreatedRiderHandoff() },
    onAssignOrder = { ord, rider -> operationsViewModel?.assignOrderToRider(ord, rider) },
    onUpdateOrderStatus = { id, st -> operationsViewModel?.updateOrderStatus(id, st) },
    onConfirmOrder = { id -> operationsViewModel?.confirmOrder(id) },
    onSavePlantStock = { date, filled, empty, damaged -> operationsViewModel?.recordPlantStock(date, filled, empty, damaged) },
    onResolveComplaint = { id, st, note -> operationsViewModel?.resolveComplaint(id, st, note) },
    onAssignUrgent = { req, rider -> operationsViewModel?.assignUrgentRequest(req, rider) },
    onUpdateUrgentStatus = { id, st -> operationsViewModel?.updateUrgentRequestStatus(id, st) },
    unreadNotificationCount = unreadNotificationCount,
    highlightedItemId = highlightedItemId,
    onOpenNotifications = viewModel::openNotifications,
    plantSettings = plantSettings,
    onSavePlantSettings = viewModel::savePlantSettings,
    onSaveFullPlantSettings = viewModel::saveFullPlantSettings,
    onSignOut = onSignOut,
    modifier = modifier,
  )

  if (showNotificationsSheet) {
    LiveNotificationsDialog(
      notificationsState = notificationsState,
      onDismiss = viewModel::closeNotifications,
      onMarkAllRead = viewModel::markAllNotificationsRead,
      onNotificationClick = { doc ->
        if (!doc.readFlag) viewModel.markNotificationRead(doc.id)
        viewModel.closeNotifications()
        handleNotificationNavigation(doc.category.orEmpty(), doc.targetTab.orEmpty(), doc.relatedId.orEmpty())
      },
      title = "Owner Notifications",
      emptySubtitle = "Customer registrations, orders, urgent requests, complaints, and payment alerts appear here.",
      testTagPrefix = "owner_notifications",
    )
  }
}

@Composable
fun OwnerPaymentsConsoleContent(
  ownerName: String,
  isPrimaryOwner: Boolean = true,
  isAccountSuspended: Boolean = false,
  dataLoadState: OwnerDataLoadState = OwnerDataLoadState.Ready,
  selectedTab: OwnerConsoleTab,
  actionState: OwnerActionState,
  customers: List<CustomerProfileDoc>,
  submissions: List<PaymentSubmissionDoc>,
  cashCollections: List<CashCollectionDoc>,
  monthlyBills: List<MonthlyBillDoc>,
  billingRuns: List<BillingRunDoc> = emptyList(),
  handovers: List<RiderCashHandoverDoc>,
  deliveries: List<DeliveryDoc> = emptyList(),
  riders: List<RiderProfileDoc> = emptyList(),
  orders: List<OrderDoc> = emptyList(),
  payments: List<PaymentDoc> = emptyList(),
  bottleBalances: List<BottleBalanceDoc> = emptyList(),
  complaints: List<ComplaintDoc> = emptyList(),
  urgentRequests: List<UrgentRequestDoc> = emptyList(),
  dailyStockRecords: List<DailyStockRecordDoc> = emptyList(),
  ledgerEntries: List<LedgerEntryDoc> = emptyList(),
  riderDutyRecords: List<RiderDutyRecordDoc> = emptyList(),
  riderLocations: List<RiderLocationDoc> = emptyList(),
  createdRiderHandoff: CreatedRiderCredentialHandoff? = null,
  onSelectTab: (OwnerConsoleTab) -> Unit,
  onRetryDataLoad: () -> Unit = {},
  onDismissBanner: () -> Unit,
  onVerifySubmission: (PaymentSubmissionDoc, String) -> Unit,
  onRejectSubmission: (PaymentSubmissionDoc, String) -> Unit,
  onUpdateRate: (String, Double) -> Unit,
  onGenerateBill: (CustomerProfileDoc, String, Double) -> Unit,
  onGenerateMonthBatch: (String) -> Unit = {},
  onSubmitHandover: (String, Double, String, String) -> Unit,
  onToggleCustomerStatus: (String, String) -> Unit = { _, _ -> },
  onAssignCustomerRider: (CustomerProfileDoc, RiderProfileDoc) -> Unit = { _, _ -> },
  onCreateRider: (String, String, String, String?, String) -> Unit = { _, _, _, _, _ -> },
  onUpdateRider: (String, String, String?, String) -> Unit = { _, _, _, _ -> },
  onToggleRiderStatus: (String, String) -> Unit = { _, _ -> },
  onRecordRiderStock: (String, Long, Long?) -> Unit = { _, _, _ -> },
  onResetRiderPassword: (String) -> Unit = {},
  onDismissRiderHandoff: () -> Unit = {},
  onAssignOrder: (OrderDoc, RiderProfileDoc) -> Unit = { _, _ -> },
  onUpdateOrderStatus: (String, String) -> Unit = { _, _ -> },
  onConfirmOrder: (String) -> Unit = { orderId -> onUpdateOrderStatus(orderId, "confirmed") },
  onSavePlantStock: (String, Long, Long, Long) -> Unit = { _, _, _, _ -> },
  onResolveComplaint: (String, String, String) -> Unit = { _, _, _ -> },
  onAssignUrgent: (UrgentRequestDoc, RiderProfileDoc) -> Unit = { _, _ -> },
  onUpdateUrgentStatus: (String, String) -> Unit = { _, _ -> },
  unreadNotificationCount: Int = 0,
  highlightedItemId: String? = null,
  onOpenNotifications: () -> Unit = {},
  plantSettings: PlantSettingsDoc? = null,
  onSavePlantSettings: (Boolean, String, String) -> Unit = { _, _, _ -> },
  onSaveFullPlantSettings: ((PlantSettingsDoc) -> Unit)? = null,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val visibleTabs = OwnerConsoleTab.entries
  val effectiveTab = if (selectedTab in visibleTabs) selectedTab else OwnerConsoleTab.DASHBOARD
  val pendingCount = remember(submissions) {
    submissions.count { it.status.equals("pending_verification", ignoreCase = true) }
  }
  val snackbarHostState = remember { androidx.compose.material3.SnackbarHostState() }
  LaunchedEffect(actionState.bannerMessage, actionState.isError) {
    val msg = actionState.bannerMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(
      message = msg,
      duration = androidx.compose.material3.SnackbarDuration.Short,
    )
  }

  var verifyTarget by remember { mutableStateOf<PaymentSubmissionDoc?>(null) }
  var rejectTarget by remember { mutableStateOf<PaymentSubmissionDoc?>(null) }
  var rateEditTarget by remember { mutableStateOf<CustomerProfileDoc?>(null) }

  AquaAppBackground(
    variant = AquaBackdropVariant.LIGHT,
    modifier = modifier,
  ) {
    BoxWithConstraints(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.TopCenter,
    ) {
      val isCompact = maxWidth < 340.dp
      val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 12.dp, standard = 16.dp, expanded = 24.dp)
      Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = {
          androidx.compose.material3.SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.testTag("owner_snackbar_host"),
          )
        },
        topBar = {
          // Opaque crisp top header & navigation strip so text never overlaps artwork splashes
          Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp,
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
              contentAlignment = Alignment.TopCenter,
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .widthIn(max = 960.dp),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = strings.ownerConsoleTitle,
                      style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = strings.ownerConsoleSubtitle(ownerName, pendingCount),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  NotificationBellButton(
                    unreadCount = unreadNotificationCount,
                    onClick = onOpenNotifications,
                    contentDescription = strings.cdNotifications,
                    testTag = "owner_notifications_button",
                  )
                  IconButton(
                    onClick = onRetryDataLoad,
                    modifier = Modifier.testTag("owner_refresh_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Refresh,
                      contentDescription = strings.stateRetry,
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                  IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("owner_sign_out_button"),
                  ) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Outlined.Logout,
                      contentDescription = strings.riderSignOutCta,
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                  AquaLanguageSelector(compact = true)
                }

                HorizontalDivider(color = extended.subtleBorder, thickness = 1.dp)
              }
            }
          }
        },
        bottomBar = {
          if (!isAccountSuspended) {
            OwnerFloatingBottomBar(
              selectedTab = effectiveTab,
              onSelectTab = onSelectTab,
            )
          }
        },
      ) { innerPadding ->
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .imePadding(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .widthIn(max = 960.dp),
          ) {
            if (isAccountSuspended) {
              AquaErrorView(
                title = strings.authAccessDenied,
                subtitle = strings.ownerOnlyAdminCreationError,
                retryLabel = strings.riderSignOutCta,
                onRetry = onSignOut,
                modifier = Modifier
                  .padding(top = 16.dp)
                  .testTag("owner_suspended_banner"),
              )
            } else {
          if (actionState.bannerMessage != null) {
            Box(modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 6.dp)) {
              AquaNoticeBanner(
                kind = if (actionState.isError) AuthNoticeKind.WARNING else AuthNoticeKind.INFO,
                title = if (actionState.isError) strings.ownerActionNeededTitle else strings.ownerUpdatedTitle,
                message = actionState.bannerMessage,
                onDismiss = onDismissBanner,
                testTag = "owner_action_banner",
              )
            }
          }

          if (dataLoadState is OwnerDataLoadState.Error) {
            Box(modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 6.dp)) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("owner_data_error_banner"),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = dataLoadState.message,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f),
                  )
                  TextButton(
                    onClick = onRetryDataLoad,
                    modifier = Modifier
                      .heightIn(min = 48.dp)
                      .testTag("owner_data_retry_button"),
                  ) {
                    Text(strings.stateRetry, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }

          if (dataLoadState is OwnerDataLoadState.Loading && customers.isEmpty() && riders.isEmpty() && orders.isEmpty() && deliveries.isEmpty()) {
            AquaLoadingView(
              message = strings.stateLoadingDefault,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("owner_data_loading_view"),
            )
          } else {
            when (effectiveTab) {
            OwnerConsoleTab.DASHBOARD -> {
              val today = remember { formatDateOnly(System.currentTimeMillis()) }
              val month = remember { currentYearMonth() }
              val kpis = remember(
                customers, riders, orders, deliveries, payments, cashCollections,
                monthlyBills, bottleBalances, dailyStockRecords, complaints, urgentRequests, submissions,
              ) {
                OwnerCalculations.computeDashboardKpis(
                  todayDate = today,
                  currentMonth = month,
                  customers = customers,
                  riders = riders,
                  orders = orders,
                  deliveries = deliveries,
                  payments = payments,
                  cashCollections = cashCollections,
                  monthlyBills = monthlyBills,
                  bottleBalances = bottleBalances,
                  dailyStockRecords = dailyStockRecords,
                  complaints = complaints,
                  urgentRequests = urgentRequests,
                  paymentSubmissions = submissions,
                )
              }
              OwnerDashboardTabContent(
                kpis = kpis,
                riders = riders,
                horizontalPadding = horizontalPadding,
                onNavigateTab = onSelectTab,
                orders = orders,
                isProcessing = actionState.isProcessing,
                onConfirmOrder = onConfirmOrder,
              )
            }
            OwnerConsoleTab.CUSTOMERS -> OwnerCustomersTabContent(
              customers = customers,
              riders = riders,
              deliveries = deliveries,
              bottleBalances = bottleBalances,
              monthlyBills = monthlyBills,
              payments = payments,
              isProcessing = actionState.isProcessing,
              horizontalPadding = horizontalPadding,
              onToggleStatus = onToggleCustomerStatus,
              onAssignRider = onAssignCustomerRider,
            )
            OwnerConsoleTab.RIDERS -> OwnerRidersTabContent(
              riders = riders,
              orders = orders,
              deliveries = deliveries,
              dutyRecords = riderDutyRecords,
              createdHandoff = createdRiderHandoff,
              isProcessing = actionState.isProcessing,
              horizontalPadding = horizontalPadding,
              onCreateRider = onCreateRider,
              onUpdateRider = onUpdateRider,
              onToggleStatus = onToggleRiderStatus,
              onRecordStock = onRecordRiderStock,
              onResetPassword = onResetRiderPassword,
              onDismissHandoff = onDismissRiderHandoff,
            )
            OwnerConsoleTab.ORDERS -> OwnerOrdersTabContent(
              orders = orders,
              deliveries = deliveries,
              riders = riders,
              customers = customers,
              isProcessing = actionState.isProcessing,
              horizontalPadding = horizontalPadding,
              onAssignOrder = onAssignOrder,
              onUpdateStatus = onUpdateOrderStatus,
              onConfirmOrder = onConfirmOrder,
              onUpdateRate = onUpdateRate,
            )
            OwnerConsoleTab.DELIVERIES -> OwnerDeliveriesTabContent(
              deliveries = deliveries,
              riders = riders,
              horizontalPadding = horizontalPadding,
            )
            OwnerConsoleTab.STOCK -> OwnerStockTabContent(
              stockRecords = dailyStockRecords,
              riders = riders,
              deliveries = deliveries,
              dutyRecords = riderDutyRecords,
              customers = customers,
              bottleBalances = bottleBalances,
              isProcessing = actionState.isProcessing,
              horizontalPadding = horizontalPadding,
              onSavePlantStock = onSavePlantStock,
              onRecordRiderStock = onRecordRiderStock,
              lowStockThreshold = plantSettings?.lowStockThreshold ?: 20L,
            )
            OwnerConsoleTab.APPROVALS -> ApprovalsTabContent(
              submissions = submissions,
              customers = customers,
              isProcessing = actionState.isProcessing,
              isCompact = isCompact,
              horizontalPadding = horizontalPadding,
              onOpenVerify = { verifyTarget = it },
              onOpenReject = { rejectTarget = it },
            )
            OwnerConsoleTab.RATES -> RatesTabContent(
              customers = customers,
              horizontalPadding = horizontalPadding,
              onEditRate = { rateEditTarget = it },
            )
            OwnerConsoleTab.BILLING -> BillingTabContent(
              customers = customers,
              monthlyBills = monthlyBills,
              billingRuns = billingRuns,
              isProcessing = actionState.isProcessing,
              horizontalPadding = horizontalPadding,
              onGenerateBill = onGenerateBill,
              onGenerateMonthBatch = onGenerateMonthBatch,
            )
            OwnerConsoleTab.LEDGER -> OwnerLedgerTabContent(
              ledgerEntries = ledgerEntries,
              payments = payments,
              customers = customers,
              horizontalPadding = horizontalPadding,
              monthlyBills = monthlyBills,
              riders = riders,
              deliveries = deliveries,
              cashCollections = cashCollections,
            )
            OwnerConsoleTab.HANDOVER -> HandoverTabContent(
              cashCollections = cashCollections,
              handovers = handovers,
              isProcessing = actionState.isProcessing,
              horizontalPadding = horizontalPadding,
              onSubmitHandover = onSubmitHandover,
            )
            OwnerConsoleTab.COMPLAINTS -> OwnerComplaintsUrgentTabContent(
              complaints = complaints,
              urgentRequests = urgentRequests,
              customers = customers,
              riders = riders,
              isProcessing = actionState.isProcessing,
              horizontalPadding = horizontalPadding,
              onResolveComplaint = onResolveComplaint,
              onAssignUrgent = onAssignUrgent,
              onUpdateUrgentStatus = onUpdateUrgentStatus,
              highlightedItemId = highlightedItemId,
            )
            OwnerConsoleTab.LOCATION -> OwnerLocationTabContent(
              riders = riders,
              locations = riderLocations,
              horizontalPadding = horizontalPadding,
            )
            OwnerConsoleTab.SETTINGS -> OwnerPlantSettingsTabContent(
              plantSettings = plantSettings,
              isProcessing = actionState.isProcessing,
              horizontalPadding = horizontalPadding,
              onSaveSettings = onSavePlantSettings,
              onSaveFullSettings = onSaveFullPlantSettings,
            )
            OwnerConsoleTab.REPORTS -> OwnerReportsTabContent(
              customers = customers,
              riders = riders,
              orders = orders,
              deliveries = deliveries,
              payments = payments,
              monthlyBills = monthlyBills,
              cashCollections = cashCollections,
              handovers = handovers,
              bottleBalances = bottleBalances,
              stockRecords = dailyStockRecords,
              ledgerEntries = ledgerEntries,
              complaints = complaints,
              urgentRequests = urgentRequests,
              horizontalPadding = horizontalPadding,
            )
            OwnerConsoleTab.MORE -> OwnerMoreTabContent(
              horizontalPadding = horizontalPadding,
              onNavigateTab = onSelectTab,
            )
            }
          }
        }
      }
    }
  }
  }
  }

  verifyTarget?.let { target ->
    VerifySubmissionDialog(
      submission = target,
      onConfirm = { colType ->
        verifyTarget = null
        onVerifySubmission(target, colType.wireValue)
      },
      onDismiss = { verifyTarget = null },
    )
  }

  rejectTarget?.let { target ->
    RejectSubmissionDialog(
      submission = target,
      onConfirm = { reason ->
        rejectTarget = null
        onRejectSubmission(target, reason)
      },
      onDismiss = { rejectTarget = null },
    )
  }

  rateEditTarget?.let { customer ->
    EditCustomerRateDialog(
      customer = customer,
      onSave = { newRate ->
        rateEditTarget = null
        onUpdateRate(customer.uid, newRate)
      },
      onDismiss = { rateEditTarget = null },
    )
  }
}

@Composable
private fun OwnerMoreTabContent(
  horizontalPadding: Dp,
  onNavigateTab: (OwnerConsoleTab) -> Unit,
) {
  val strings = LocalAppStrings.current
  val moreTabs = listOf(
    OwnerConsoleTab.DELIVERIES,
    OwnerConsoleTab.STOCK,
    OwnerConsoleTab.APPROVALS,
    OwnerConsoleTab.RATES,
    OwnerConsoleTab.BILLING,
    OwnerConsoleTab.LEDGER,
    OwnerConsoleTab.HANDOVER,
    OwnerConsoleTab.COMPLAINTS,
    OwnerConsoleTab.LOCATION,
    OwnerConsoleTab.SETTINGS,
    OwnerConsoleTab.REPORTS,
  )
  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = horizontalPadding, vertical = 16.dp)
      .testTag("owner_more_options_list"),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Text(
      text = strings.ownerTabLabel(OwnerConsoleTab.MORE),
      style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurface,
    )
    LazyVerticalGrid(
      columns = GridCells.Fixed(2),
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(bottom = 24.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(moreTabs.size) { index ->
        val tab = moreTabs[index]
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clickable { onNavigateTab(tab) }
            .testTag("owner_more_${tab.name.lowercase()}"),
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, AquaFlowThemeTokens.extended.subtleBorder),
          shadowElevation = 2.dp,
        ) {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Icon(
                imageVector = tabIcon(tab),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(14.dp).size(30.dp),
              )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
              text = strings.ownerTabLabel(tab),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

private fun tabIcon(tab: OwnerConsoleTab): ImageVector = when (tab) {
  OwnerConsoleTab.DASHBOARD -> Icons.Outlined.Dashboard
  OwnerConsoleTab.CUSTOMERS -> Icons.Outlined.Group
  OwnerConsoleTab.RIDERS -> Icons.Outlined.LocalShipping
  OwnerConsoleTab.ORDERS -> Icons.Outlined.ShoppingBag
  OwnerConsoleTab.DELIVERIES -> Icons.Outlined.FactCheck
  OwnerConsoleTab.STOCK -> Icons.Outlined.Inventory2
  OwnerConsoleTab.APPROVALS -> Icons.Outlined.CheckCircle
  OwnerConsoleTab.RATES -> Icons.Outlined.Sell
  OwnerConsoleTab.BILLING -> Icons.Outlined.ReceiptLong
  OwnerConsoleTab.LEDGER -> Icons.Outlined.MenuBook
  OwnerConsoleTab.HANDOVER -> Icons.Outlined.AccountBalanceWallet
  OwnerConsoleTab.COMPLAINTS -> Icons.Outlined.ReportProblem
  OwnerConsoleTab.LOCATION -> Icons.Outlined.LocationOn
  OwnerConsoleTab.SETTINGS -> Icons.Outlined.Schedule
  OwnerConsoleTab.REPORTS -> Icons.Outlined.Assessment
  OwnerConsoleTab.MORE -> Icons.Outlined.MenuBook
}

@Composable
private fun ApprovalsTabContent(
  submissions: List<PaymentSubmissionDoc>,
  customers: List<CustomerProfileDoc>,
  isProcessing: Boolean,
  isCompact: Boolean,
  horizontalPadding: Dp,
  onOpenVerify: (PaymentSubmissionDoc) -> Unit,
  onOpenReject: (PaymentSubmissionDoc) -> Unit,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val nameMap = remember(customers) { customers.associate { it.uid to it.fullName.ifBlank { it.email } } }
  val sorted = remember(submissions) {
    submissions.sortedBy { if (it.status.equals("pending_verification", true)) 0 else 1 }
  }

  if (sorted.isEmpty()) {
    AquaEmptyView(
      title = strings.ownerNoSubmissionsTitle,
      subtitle = strings.ownerNoSubmissionsSub,
    )
    return
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("owner_approvals_list"),
    contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    items(sorted, key = { it.id.ifBlank { it.referenceId } }) { sub ->
      val isPending = sub.status.equals("pending_verification", ignoreCase = true)
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        shadowElevation = 1.dp,
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = nameMap[sub.customerId] ?: strings.roleCustomerTitle,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            PaymentStatusChip(statusWire = sub.status)
          }
          Text(
            text = "${strings.digitalMethodLabel(sub.method)} • ${formatBidiPkr(sub.amount, language)} • ${strings.dateWord}: ${bidiLtr(sub.paymentDate, language)}",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "${strings.tidPrefix}: ${bidiLtr(sub.transactionRef, language)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (!sub.note.isNullOrBlank()) {
            Text(
              text = "${strings.ownerNotePrefix}: ${sub.note}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (!sub.rejectionReason.isNullOrBlank()) {
            Text(
              text = "${strings.ownerRejectionReasonPrefix}: ${sub.rejectionReason}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
          if (isPending) {
            if (isCompact) {
              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                AquaPrimaryButton(
                  text = strings.ownerVerifyCta,
                  onClick = { onOpenVerify(sub) },
                  enabled = !isProcessing,
                  containerColor = extended.success,
                  leadingIcon = Icons.Outlined.CheckCircle,
                  testTag = "owner_verify_${sub.referenceId}",
                )
                AquaSecondaryButton(
                  text = strings.ownerRejectCta,
                  onClick = { onOpenReject(sub) },
                  enabled = !isProcessing,
                  leadingIcon = Icons.Outlined.Close,
                  testTag = "owner_reject_${sub.referenceId}",
                )
              }
            } else {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                AquaPrimaryButton(
                  text = strings.ownerVerifyCta,
                  onClick = { onOpenVerify(sub) },
                  enabled = !isProcessing,
                  containerColor = extended.success,
                  leadingIcon = Icons.Outlined.CheckCircle,
                  modifier = Modifier.weight(1f),
                  testTag = "owner_verify_${sub.referenceId}",
                )
                AquaSecondaryButton(
                  text = strings.ownerRejectCta,
                  onClick = { onOpenReject(sub) },
                  enabled = !isProcessing,
                  leadingIcon = Icons.Outlined.Close,
                  modifier = Modifier.weight(1f),
                  testTag = "owner_reject_${sub.referenceId}",
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RatesTabContent(
  customers: List<CustomerProfileDoc>,
  horizontalPadding: Dp,
  onEditRate: (CustomerProfileDoc) -> Unit,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  if (customers.isEmpty()) {
    AquaEmptyView(
      title = strings.ownerNoCustomersTitle,
      subtitle = strings.ownerNoCustomersSub,
    )
    return
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    items(customers, key = { it.uid }) { customer ->
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = customer.fullName.ifBlank { customer.email },
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = customer.area?.takeIf { it.isNotBlank() } ?: strings.ownerNoAreaAssigned,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = if (customer.bottleRate > 0.0) {
                strings.ownerRateLine(formatBidiPkr(customer.bottleRate, language))
              } else {
                strings.ownerRateNotSet
              },
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              color = if (customer.bottleRate > 0.0) MaterialTheme.colorScheme.primary else extended.warning,
            )
          }
          IconButton(
            onClick = { onEditRate(customer) },
            modifier = Modifier.testTag("owner_edit_rate_${customer.uid}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = strings.ownerEditRateCd,
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun BillingTabContent(
  customers: List<CustomerProfileDoc>,
  monthlyBills: List<MonthlyBillDoc>,
  billingRuns: List<BillingRunDoc> = emptyList(),
  isProcessing: Boolean,
  horizontalPadding: Dp,
  onGenerateBill: (CustomerProfileDoc, String, Double) -> Unit,
  onGenerateMonthBatch: (String) -> Unit = {},
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val nameMap = remember(customers) { customers.associate { it.uid to it.fullName.ifBlank { it.email } } }
  var selectedCustomerId by rememberSaveable { mutableStateOf(customers.firstOrNull()?.uid.orEmpty()) }
  val selectedCustomer = customers.firstOrNull { it.uid == selectedCustomerId } ?: customers.firstOrNull()
  val prevMonth = remember { previousYearMonthKarachi() }
  val currMonth = remember { currentYearMonth() }
  var billingMonth by rememberSaveable { mutableStateOf(currMonth) }
  var advanceText by rememberSaveable { mutableStateOf("0") }
  val monthTotals = remember(monthlyBills, billingMonth) {
    PaymentCalculator.computeMonthlyTotals(monthlyBills, billingMonth.trim())
  }
  val latestRun = remember(billingRuns, billingMonth) {
    billingRuns.firstOrNull { it.billingMonth == billingMonth.trim() }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("owner_billing_summary_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        shadowElevation = 1.dp,
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Monthly Billing Summary (${bidiLtr(billingMonth.ifBlank { currMonth }, language)})",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Total Payable", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(
                text = formatBidiPkr(monthTotals.totalFinalPayable, language),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text("Collected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(
                text = formatBidiPkr(monthTotals.totalCollected, language),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = extended.success,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text("Remaining", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(
                text = formatBidiPkr(monthTotals.totalRemaining, language),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (monthTotals.totalRemaining > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
              )
            }
          }
          Text(
            text = "${monthTotals.billCount} bill(s) • ${monthTotals.paidCount} paid • ${monthTotals.unpaidCount} pending • ${monthTotals.totalBottles} bottles",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (latestRun != null) {
            Text(
              text = "Last run (${latestRun.source}): ${latestRun.generatedCount} generated, ${latestRun.skippedDuplicateCount} skipped, ${latestRun.failedCount} failed • Status: ${latestRun.status}",
              style = MaterialTheme.typography.labelSmall,
              color = if (latestRun.failedCount > 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = billingMonth == prevMonth,
              onClick = { billingMonth = prevMonth },
              label = { Text("Prev: $prevMonth") },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("owner_billing_prev_month_chip"),
            )
            FilterChip(
              selected = billingMonth == currMonth,
              onClick = { billingMonth = currMonth },
              label = { Text("Current: $currMonth") },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("owner_billing_curr_month_chip"),
            )
          }
          AquaSecondaryButton(
            text = "Generate / Retry All Monthly Bills",
            onClick = { onGenerateMonthBatch(billingMonth.trim()) },
            enabled = !isProcessing && customers.isNotEmpty(),
            leadingIcon = Icons.Outlined.Refresh,
            testTag = "owner_generate_month_batch_button",
          )
        }
      }
    }

    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        shadowElevation = 1.dp,
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = strings.ownerGenerateBillTitle,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = strings.ownerGenerateBillSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (customers.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(customers, key = { it.uid }) { cust ->
                val isSel = selectedCustomer?.uid == cust.uid
                FilterChip(
                  selected = isSel,
                  onClick = { selectedCustomerId = cust.uid },
                  label = { Text(cust.fullName.ifBlank { cust.email.ifBlank { strings.roleCustomerTitle } }, maxLines = 1) },
                  colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  ),
                  border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSel,
                    borderColor = MaterialTheme.colorScheme.outline,
                    selectedBorderColor = MaterialTheme.colorScheme.primary,
                  ),
                  modifier = Modifier.heightIn(min = 48.dp),
                )
              }
            }
          }
          val billingFieldColors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = billingMonth,
            onValueChange = { billingMonth = it.trim().take(7) },
            label = { Text(strings.ownerBillingMonthLabel) },
            singleLine = true,
            colors = billingFieldColors,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("owner_billing_month_input"),
          )
          OutlinedTextField(
            value = advanceText,
            onValueChange = { raw -> advanceText = raw.filter { it.isDigit() || it == '.' } },
            label = { Text(strings.ownerAdvanceCreditLabel) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = billingFieldColors,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("owner_billing_advance_input"),
          )
          AquaPrimaryButton(
            text = strings.ownerGenerateBillCta,
            onClick = {
              selectedCustomer?.let {
                onGenerateBill(it, billingMonth.trim(), advanceText.toDoubleOrNull() ?: 0.0)
              }
            },
            enabled = selectedCustomer != null && !isProcessing,
            leadingIcon = Icons.Outlined.ReceiptLong,
            testTag = "owner_generate_bill_button",
          )
        }
      }
    }

    if (monthlyBills.isEmpty()) {
      item {
        AquaEmptyView(
          title = strings.ownerNoBillsTitle,
          subtitle = strings.ownerNoBillsSub,
        )
      }
    } else {
      items(monthlyBills, key = { it.id.ifBlank { "${it.customerId}_${it.billingMonth}" } }) { bill ->
        val sourceTag = when (bill.generationSource.lowercase()) {
          "scheduled" -> "Auto"
          "manual_retry" -> "Batch Retry"
          else -> "Manual"
        }
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "${nameMap[bill.customerId] ?: bill.customerName ?: strings.roleCustomerTitle} • ${bidiLtr(bill.billingMonth, language)}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              PaymentStatusChip(statusWire = bill.status)
            }
            Text(
              text = strings.ownerBillFormula(
                bottles = bill.totalBottles,
                rateDisplay = formatBidiPkr(bill.appliedRate, language),
                totalDisplay = formatBidiPkr(bill.totalAmount, language),
              ),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (bill.previousOutstandingBalance > 0.0 || bill.adjustmentsAmount != 0.0) {
              Text(
                text = "Prev Due: ${formatBidiPkr(bill.previousOutstandingBalance, language)} • Adj: ${formatBidiPkr(bill.adjustmentsAmount, language)} • Payable: ${formatBidiPkr(bill.effectiveFinalPayable, language)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = "Paid: ${formatBidiPkr(bill.paidAmount, language)} • ${strings.ownerBillAdvanceRemaining(
                advanceDisplay = formatBidiPkr(bill.advanceAdjusted, language),
                remainingDisplay = formatBidiPkr(bill.remainingAmount, language),
              )}",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "Source: $sourceTag${bill.dueDate?.takeIf { it.isNotBlank() }?.let { " • Due: $it" }.orEmpty()}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HandoverTabContent(
  cashCollections: List<CashCollectionDoc>,
  handovers: List<RiderCashHandoverDoc>,
  isProcessing: Boolean,
  horizontalPadding: Dp,
  onSubmitHandover: (String, Double, String, String) -> Unit,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val riderIds = remember(cashCollections) {
    cashCollections.map { it.riderId }.filter { it.isNotBlank() }.distinct()
  }
  var selectedRiderId by rememberSaveable { mutableStateOf(riderIds.firstOrNull().orEmpty()) }
  val activeRiderId = if (selectedRiderId in riderIds) selectedRiderId else riderIds.firstOrNull().orEmpty()
  var handoverDate by rememberSaveable { mutableStateOf(formatDateOnly(System.currentTimeMillis())) }
  var actualCashText by rememberSaveable { mutableStateOf("") }
  var ownerNote by rememberSaveable { mutableStateOf("") }

  val actualCash = actualCashText.toDoubleOrNull() ?: 0.0
  val reconciliation = remember(activeRiderId, handoverDate, cashCollections, actualCash) {
    PaymentCalculator.reconcileRiderHandover(
      riderId = activeRiderId,
      handoverDate = handoverDate,
      collections = cashCollections,
      actualCashHandedOver = actualCash,
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("owner_handover_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        shadowElevation = 1.dp,
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = strings.ownerHandoverTitle,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (riderIds.isEmpty()) {
            Text(
              text = strings.ownerNoCashCollectionsYet,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(riderIds.indices.toList(), key = { idx -> riderIds[idx] }) { idx ->
                val rid = riderIds[idx]
                FilterChip(
                  selected = activeRiderId == rid,
                  onClick = { selectedRiderId = rid },
                  label = { Text(strings.riderIndexedLabel(idx + 1)) },
                  colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  ),
                  border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = activeRiderId == rid,
                    borderColor = MaterialTheme.colorScheme.outline,
                    selectedBorderColor = MaterialTheme.colorScheme.primary,
                  ),
                  modifier = Modifier.heightIn(min = 48.dp),
                )
              }
            }
          }

          val handoverFieldColors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = handoverDate,
            onValueChange = { handoverDate = it.trim().take(10) },
            label = { Text(strings.ownerHandoverDateLabel) },
            singleLine = true,
            colors = handoverFieldColors,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("owner_handover_date_input"),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            HandoverStatBox(
              label = strings.ownerDailyBottleSaleCashLabel,
              value = formatBidiPkr(reconciliation.dailySaleCash, language),
              modifier = Modifier
                .weight(1f)
                .testTag("owner_handover_daily_sale_total"),
            )
            HandoverStatBox(
              label = strings.ownerMonthlyBillCashLabel,
              value = formatBidiPkr(reconciliation.monthlyBillCash, language),
              modifier = Modifier
                .weight(1f)
                .testTag("owner_handover_monthly_bill_total"),
            )
          }

          HorizontalDivider(color = extended.subtleBorder)

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = strings.ownerTotalExpectedCashLabel,
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            Text(
              text = formatBidiPkr(reconciliation.totalExpected, language),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.testTag("owner_handover_total_expected"),
            )
          }

          OutlinedTextField(
            value = actualCashText,
            onValueChange = { raw -> actualCashText = raw.filter { it.isDigit() || it == '.' } },
            label = { Text(strings.ownerActualCashLabel) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = handoverFieldColors,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("owner_handover_actual_input"),
          )

          if (actualCashText.isNotBlank()) {
            val diffLabel = when {
              reconciliation.isBalanced -> strings.ownerHandoverBalanced(formatBidiPkr(0.0, language))
              reconciliation.hasShortage -> strings.ownerHandoverShortage(formatBidiPkr(reconciliation.differenceAmount, language))
              else -> strings.ownerHandoverSurplus(formatBidiPkr(reconciliation.differenceAmount, language))
            }
            val diffColor = when {
              reconciliation.isBalanced -> extended.success
              reconciliation.hasShortage -> MaterialTheme.colorScheme.error
              else -> extended.warning
            }
            Text(
              text = diffLabel,
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = diffColor,
              modifier = Modifier.testTag("owner_handover_diff_text"),
            )
          }

          OutlinedTextField(
            value = ownerNote,
            onValueChange = { ownerNote = it.take(200) },
            label = { Text(strings.ownerVerificationNoteLabel) },
            maxLines = 2,
            colors = handoverFieldColors,
            modifier = Modifier.fillMaxWidth(),
          )

          AquaPrimaryButton(
            text = strings.ownerSaveHandoverCta,
            onClick = {
              if (activeRiderId.isNotBlank()) {
                onSubmitHandover(activeRiderId, actualCash, handoverDate, ownerNote.trim())
              }
            },
            enabled = activeRiderId.isNotBlank() && actualCashText.isNotBlank() && !isProcessing,
            leadingIcon = Icons.Outlined.AccountBalanceWallet,
            testTag = "owner_save_handover_button",
          )
        }
      }
    }

    if (reconciliation.customerCollections.isNotEmpty()) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Text(
            text = strings.ownerCustomerCollectionsTitle(reconciliation.customerCollections.size),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          )
        }
      }
      items(reconciliation.customerCollections, key = { it.id.ifBlank { it.referenceId } }) { col ->
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = col.customerDisplayName.ifBlank { strings.roleCustomerTitle },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "${strings.cashCollectionTypeLabel(CashCollectionType.fromWire(col.collectionType))} • ${bidiLtr(col.paymentDate, language)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = formatBidiPkr(col.amountReceived, language),
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }

    if (handovers.isNotEmpty()) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Text(
            text = strings.ownerSavedHandoversTitle,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
          )
        }
      }
      items(handovers, key = { it.id.ifBlank { it.referenceId } }) { ho ->
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              val riderIdx = riderIds.indexOf(ho.riderId)
              val riderLabel = if (riderIdx >= 0) strings.riderIndexedLabel(riderIdx + 1) else strings.riderGenericLabel
              Text(
                text = "$riderLabel • ${bidiLtr(ho.handoverDate, language)}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f),
              )
              PaymentStatusChip(statusWire = ho.status)
            }
            Text(
              text = strings.ownerHandoverDailyMonthlyLine(
                dailyDisplay = formatBidiPkr(ho.dailySaleCashExpected, language),
                monthlyDisplay = formatBidiPkr(ho.monthlyBillCashExpected, language),
              ),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = strings.ownerHandoverExpectedDiffLine(
                expectedDisplay = formatBidiPkr(ho.totalExpected, language),
                handedOverDisplay = formatBidiPkr(ho.actualCashHandedOver, language),
                diffDisplay = formatBidiPkr(ho.differenceAmount, language),
              ),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HandoverStatBox(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.primaryContainer,
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
      )
    }
  }
}

@Composable
private fun VerifySubmissionDialog(
  submission: PaymentSubmissionDoc,
  onConfirm: (CashCollectionType) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  var selected by remember { mutableStateOf(CashCollectionType.MONTHLY_BILL) }
  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .widthIn(max = 480.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text(strings.ownerVerifyDialogTitle, fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          strings.ownerVerifyDialogBody(
            amountDisplay = formatBidiPkr(submission.amount, language),
            method = strings.digitalMethodLabel(submission.method),
            tid = submission.transactionRef,
          ),
        )
        CashCollectionType.entries.forEach { type ->
          FilterChip(
            selected = selected == type,
            onClick = { selected = type },
            label = { Text(strings.cashCollectionTypeLabel(type)) },
            colors = FilterChipDefaults.filterChipColors(
              containerColor = MaterialTheme.colorScheme.surface,
              labelColor = MaterialTheme.colorScheme.onSurface,
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            border = FilterChipDefaults.filterChipBorder(
              enabled = true,
              selected = selected == type,
              borderColor = MaterialTheme.colorScheme.outline,
              selectedBorderColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp),
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onConfirm(selected) },
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(strings.ownerConfirmVerifyCta, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(strings.cancelCta)
      }
    },
  )
}







@Composable
private fun RejectSubmissionDialog(
  submission: PaymentSubmissionDoc,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  var reason by rememberSaveable { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .widthIn(max = 480.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text(strings.ownerRejectDialogTitle, fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          strings.ownerRejectDialogBody(
            amountDisplay = formatBidiPkr(submission.amount, language),
            tid = submission.transactionRef,
          ),
        )
        OutlinedTextField(
          value = reason,
          onValueChange = { reason = it.take(180) },
          label = { Text(strings.ownerRejectReasonLabel) },
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
          ),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onConfirm(reason.trim().ifBlank { strings.ownerRejectDefaultReason }) },
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(strings.ownerRejectCta, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(strings.cancelCta)
      }
    },
  )
}

@Composable
fun EditCustomerRateDialog(
  customer: CustomerProfileDoc,
  onSave: (Double) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  var rateText by rememberSaveable {
    mutableStateOf(if (customer.bottleRate > 0.0) customer.bottleRate.toString() else "")
  }
  var err by rememberSaveable { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .widthIn(max = 480.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text(strings.ownerSetRateDialogTitle, fontWeight = FontWeight.Bold) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(strings.ownerSetRateDialogBody(customer.fullName.ifBlank { customer.email }))
        OutlinedTextField(
          value = rateText,
          onValueChange = { raw ->
            rateText = raw.filter { it.isDigit() || it == '.' }
            err = null
          },
          label = { Text(strings.ownerSetRateFieldLabel) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("owner_rate_dialog_input"),
        )
        if (err != null) {
          Text(err.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          val parsed = rateText.toDoubleOrNull()
          if (parsed == null || parsed <= 0.0 || parsed > 10_000.0) {
            err = strings.ownerSetRateErrInvalid
          } else {
            onSave(parsed)
          }
        },
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("owner_rate_dialog_save_button"),
      ) {
        Text(strings.ownerSaveRateCta, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(strings.cancelCta)
      }
    },
  )
}
