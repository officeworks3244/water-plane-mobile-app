package com.example.ui.screens.customer

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.components.AquaAppBackground
import com.example.components.AquaBackdropVariant
import com.example.components.CustomBottomNavigation
import com.example.components.CustomTopBar
import com.example.components.NotificationPermissionRequestEffect
import com.example.components.OrderSuccessModal
import com.example.firebase.NotificationRouter
import com.example.firebase.PendingNotificationNav
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.localization.displayTimeSlot
import com.example.localization.localizedString
import com.example.localization.paymentStatusLabel
import com.example.models.ActivityType
import com.example.models.BottleAccountSummary
import com.example.models.CustomerDashboardSnapshot
import com.example.models.CustomerNotification
import com.example.models.CustomerProfilePreview
import com.example.models.CustomerTab
import com.example.models.DeliveryAddressCodec
import com.example.models.DeliveryDoc
import com.example.models.DeliveryStatus
import com.example.models.DeliveryTimeSlot
import com.example.models.OrderDisplayStatus
import com.example.models.OrderListItem
import com.example.models.PaymentDoc
import com.example.models.PaymentPlan
import com.example.models.PaymentStatusLabel
import com.example.models.PaymentSummary
import com.example.models.RecentActivity
import com.example.models.TodayDelivery
import com.example.models.UiState
import com.example.models.UserDocument
import com.example.models.formatPkr
import com.example.ui.screens.customer.orders.CustomerOrdersHubScreen
import com.example.ui.screens.customer.payments.CustomerPaymentsHubScreen
import com.example.viewmodels.CustomerDashboardViewModel
import com.example.viewmodels.OrdersActionState
import com.example.viewmodels.OrdersViewModel
import com.example.viewmodels.PaymentsViewModel
import com.example.viewmodels.UserViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CustomerPortalScreen(
  authenticatedUser: UserDocument,
  onSwitchRole: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
  onEditProfile: () -> Unit = {},
  onManageAddresses: () -> Unit = {},
  onOrderPreferences: () -> Unit = {},
  onCompleteProfile: () -> Unit = {},
  onOpenOrderHistory: () -> Unit = {},
  onOpenOrderDetails: (OrderListItem) -> Unit = {},
  onOpenUrgentRequest: () -> Unit = {},
  onOpenNotifications: () -> Unit = {},
  pendingNotificationNav: PendingNotificationNav? = null,
  onConsumeNotificationNav: () -> Unit = {},
  onNotificationPermissionGranted: () -> Unit = {},
) {
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val context = LocalContext.current

  val dashboardViewModel: CustomerDashboardViewModel = viewModel(
    key = "dashboard_${authenticatedUser.uid}",
    factory = CustomerDashboardViewModel.Factory(context.applicationContext, authenticatedUser.uid),
  )
  val userViewModel: UserViewModel = viewModel(
    key = "user_${authenticatedUser.uid}",
    factory = UserViewModel.Factory(context.applicationContext, authenticatedUser.uid),
  )
  val ordersViewModel: OrdersViewModel = viewModel(
    key = "orders_${authenticatedUser.uid}",
    factory = OrdersViewModel.Factory(context.applicationContext, authenticatedUser.uid),
  )
  val paymentsViewModel: PaymentsViewModel = viewModel(
    key = "payments_${authenticatedUser.uid}",
    factory = PaymentsViewModel.Factory(context.applicationContext, authenticatedUser.uid),
  )

  NotificationPermissionRequestEffect(
    userId = authenticatedUser.uid,
    onPermissionGranted = onNotificationPermissionGranted,
  )

  val uiState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
  val bottleBalanceState by dashboardViewModel.bottleBalanceState.collectAsStateWithLifecycle()
  val deliveriesState by dashboardViewModel.deliveriesState.collectAsStateWithLifecycle()
  val dashboardPaymentsState by dashboardViewModel.paymentsState.collectAsStateWithLifecycle()
  val notificationsState by dashboardViewModel.notificationsState.collectAsStateWithLifecycle()
  val complaintsState by dashboardViewModel.complaintsState.collectAsStateWithLifecycle()
  val bottleExchangeState by dashboardViewModel.bottleExchangeState.collectAsStateWithLifecycle()

  val liveCustomerState by userViewModel.customerState.collectAsStateWithLifecycle()
  val liveCustomerDoc = (liveCustomerState as? UiState.Success)?.data
  val savedAddresses by userViewModel.savedAddresses.collectAsStateWithLifecycle()

  val ordersState by ordersViewModel.ordersState.collectAsStateWithLifecycle()
  val ordersAction by ordersViewModel.actionState.collectAsStateWithLifecycle()
  val plantSettings by ordersViewModel.plantSettingsState.collectAsStateWithLifecycle()
  val activeOrder = (ordersState as? UiState.Success)?.data?.firstOrNull { item ->
    item.displayStatus == OrderDisplayStatus.PENDING ||
      item.displayStatus == OrderDisplayStatus.CONFIRMED ||
      item.displayStatus == OrderDisplayStatus.ASSIGNED ||
      item.displayStatus == OrderDisplayStatus.OUT_FOR_DELIVERY
  }

  val selectedPayTab by paymentsViewModel.selectedTab.collectAsStateWithLifecycle()
  val paySummary by paymentsViewModel.financialSummary.collectAsStateWithLifecycle()
  val billsUi by paymentsViewModel.monthlyBillsState.collectAsStateWithLifecycle()
  val paysUi by paymentsViewModel.paymentsState.collectAsStateWithLifecycle()
  val subsUi by paymentsViewModel.submissionsState.collectAsStateWithLifecycle()
  val ledgerUi by paymentsViewModel.ledgerState.collectAsStateWithLifecycle()
  val payAction by paymentsViewModel.actionState.collectAsStateWithLifecycle()

  val bottleDoc = (bottleBalanceState as? UiState.Success)?.data
  val deliveries = (deliveriesState as? UiState.Success)?.data.orEmpty()
  val payments = (dashboardPaymentsState as? UiState.Success)?.data.orEmpty()
  val notificationsDocs = (notificationsState as? UiState.Success)?.data.orEmpty()
  val monthlyBills = (billsUi as? UiState.Success)?.data.orEmpty()

  val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
  val dateFormatter = remember { SimpleDateFormat("MMM dd, yyyy", Locale.US) }

  val snapshot = remember(
    authenticatedUser,
    liveCustomerDoc,
    activeOrder,
    bottleDoc,
    deliveries,
    payments,
    notificationsDocs,
    paySummary,
    monthlyBills,
    strings,
    language,
    todayIso,
  ) {
    val plan = if (liveCustomerDoc?.paymentPlan?.lowercase() == "daily") {
      PaymentPlan.DAILY
    } else {
      PaymentPlan.MONTHLY
    }
    val formattedAddress = DeliveryAddressCodec.parseFromCustomerDoc(liveCustomerDoc)?.displaySummary()
    val slot = DeliveryTimeSlot.fromStored(liveCustomerDoc?.preferredTimeSlot)

    val todayDeliveryDoc = deliveries.firstOrNull { it.deliveryDate == todayIso } ?: deliveries.firstOrNull()
    val mappedStatus = when {
      activeOrder?.displayStatus == OrderDisplayStatus.OUT_FOR_DELIVERY -> DeliveryStatus.OUT_FOR_DELIVERY
      activeOrder?.displayStatus == OrderDisplayStatus.ASSIGNED -> DeliveryStatus.SCHEDULED
      activeOrder?.displayStatus == OrderDisplayStatus.CONFIRMED -> DeliveryStatus.SCHEDULED
      activeOrder?.displayStatus == OrderDisplayStatus.PENDING -> DeliveryStatus.PENDING
      todayDeliveryDoc != null -> mapDeliveryWireStatus(todayDeliveryDoc.status)
      else -> DeliveryStatus.PENDING
    }

    val displayedBottleCount = (activeOrder?.requestedQuantity
      ?: todayDeliveryDoc?.requestedQuantity
      ?: todayDeliveryDoc?.bottlesDelivered?.takeIf { it > 0L }
      ?: liveCustomerDoc?.dailyBottleQuantity
      ?: 0L).toInt()

    val deliveryRiderLabel = when {
      todayDeliveryDoc?.riderId?.isNotBlank() == true -> strings.riderGenericLabel
      activeOrder != null -> strings.statusAssigned
      else -> strings.notSetLabel
    }

    val recentDeliveries = deliveries.map { del ->
      val eventDate = del.deliveredAt?.toDate() ?: del.updatedAt?.toDate() ?: del.createdAt?.toDate()
      val dateLabel = del.deliveryDate?.takeIf { it.isNotBlank() }
        ?: eventDate?.let { dateFormatter.format(it) }
        ?: ""
      val statusLabel = when (del.status.lowercase()) {
        "delivered" -> strings.statusDelivered
        "partially_delivered" -> strings.statusPartiallyDelivered
        "out_for_delivery" -> strings.statusOutForDelivery
        "missed" -> strings.statusFailed
        else -> strings.statusScheduled
      }
      val isReturnOnly = del.bottlesDelivered == 0L && del.emptiesCollected > 0L
      val metric = if (isReturnOnly) {
        "${del.emptiesCollected}"
      } else {
        "${del.bottlesDelivered}"
      }
      val timestamp = eventDate?.time ?: 0L
      timestamp to RecentActivity(
        id = "del_${del.id}",
        type = if (isReturnOnly) ActivityType.BOTTLE_RETURN else ActivityType.DELIVERY,
        title = if (isReturnOnly) strings.bottlePendingEmpty else strings.deliveryCardTitle,
        subtitle = del.deliveryNote?.takeIf { it.isNotBlank() }
          ?: del.timeSlot?.takeIf { it.isNotBlank() }?.let { strings.displayTimeSlot(it, language) }
          ?: strings.notRecordedYet,
        dateLabel = dateLabel,
        metricLabel = metric,
        statusLabel = statusLabel,
      )
    }

    val recentPayments = payments.map { pay ->
      val eventDate = pay.createdAt?.toDate()
      val dateLabel = pay.paymentDate?.takeIf { it.isNotBlank() }
        ?: eventDate?.let { dateFormatter.format(it) }
        ?: ""
      val timestamp = eventDate?.time ?: 0L
      timestamp to RecentActivity(
        id = "pay_${pay.id}",
        type = ActivityType.PAYMENT,
        title = formatPaymentMethodTitle(pay, strings),
        subtitle = pay.referenceId?.takeIf { it.isNotBlank() }
          ?: pay.reference?.takeIf { it.isNotBlank() }
          ?: pay.billingMonth.orEmpty(),
        dateLabel = dateLabel,
        metricLabel = formatPkr(pay.amount),
        statusLabel = strings.paymentStatusLabel(PaymentStatusLabel.fromWire(pay.status)),
      )
    }

    val mergedActivities = (recentDeliveries + recentPayments)
      .sortedByDescending { it.first }
      .map { it.second }

    val mappedNotifications = notificationsDocs.map { doc ->
      CustomerNotification(
        id = doc.id,
        title = doc.title,
        body = doc.body,
        timeAgo = doc.createdAt?.toDate()?.let { dateFormatter.format(it) }.orEmpty(),
        isUnread = !doc.readFlag,
        category = doc.category.orEmpty(),
        relatedId = doc.relatedId.orEmpty(),
        targetTab = doc.targetTab.orEmpty(),
        eventType = doc.eventType.orEmpty(),
      )
    }

    val balanceValue = bottleDoc?.accountBalance ?: paySummary.outstandingBalance
    val latestBillMonth = monthlyBills.firstOrNull()?.billingMonth
      ?.takeIf { it.isNotBlank() }
      ?: strings.managedByPlantOwner

    CustomerDashboardSnapshot(
      isSamplePreviewData = false,
      profile = CustomerProfilePreview(
        customerName = liveCustomerDoc?.fullName ?: authenticatedUser.fullName,
        accountCode = strings.verifiedCustomerBadge,
        address = formattedAddress?.takeIf { it.isNotBlank() } ?: strings.updateAddressInProfileHint,
        phone = bidiLtr(liveCustomerDoc?.phone?.takeIf { it.isNotBlank() } ?: authenticatedUser.email, language),
        paymentPlan = plan,
      ),
      todayDelivery = TodayDelivery(
        bottleCount = displayedBottleCount,
        bottleSizeLiters = 19,
        timeSlot = strings.displayTimeSlot(activeOrder?.timeSlot ?: todayDeliveryDoc?.timeSlot ?: slot.wireValue, language),
        status = mappedStatus,
        riderLabel = deliveryRiderLabel,
      ),
      bottleSummary = BottleAccountSummary(
        dailyQuantity = (bottleDoc?.dailyQuantity?.takeIf { it > 0L }
          ?: liveCustomerDoc?.dailyBottleQuantity
          ?: 0L).toInt(),
        extraBottlesHeld = (bottleDoc?.extraBottlesHeld ?: 0L).toInt(),
        pendingEmptyBottles = (bottleDoc?.pendingEmptyBottles ?: 0L).toInt(),
        accountBalanceDisplay = formatPkr(balanceValue),
      ),
      paymentSummary = PaymentSummary(
        outstandingDisplay = formatPkr(paySummary.outstandingBalance),
        advanceDisplay = formatPkr(paySummary.advanceBalance),
        paymentPlan = plan,
        billingPeriodLabel = latestBillMonth,
      ),
      recentActivities = mergedActivities,
      notifications = mappedNotifications,
    )
  }

  val complaintSuccessMsg = localizedString(R.string.complaint_submitted_msg)
  val historyError = (deliveriesState as? UiState.Error)?.message
    ?: (dashboardPaymentsState as? UiState.Error)?.message
  val historyLoading = deliveriesState is UiState.Loading || dashboardPaymentsState is UiState.Loading

  val handleNotificationNavigation: (category: String, targetTab: String, relatedId: String) -> Unit = { category, targetTab, relatedId ->
    val tabNorm = targetTab.lowercase().trim()
    val catNorm = category.lowercase().trim()
    if (tabNorm == "urgent" || tabNorm == "urgent_requests" || catNorm == "urgent_requests") {
      onOpenUrgentRequest()
    } else {
      val resolvedTab = NotificationRouter.resolveCustomerTab(targetTab, category)
      val isComplaintTarget = resolvedTab == CustomerTab.HISTORY &&
        (catNorm == "complaints" || tabNorm == "complaints")
      if (resolvedTab == CustomerTab.HISTORY && !isComplaintTarget) {
        onOpenOrderHistory()
      } else {
        dashboardViewModel.selectTab(resolvedTab)
      }
      if (isComplaintTarget) dashboardViewModel.highlightComplaint(relatedId)
      else dashboardViewModel.highlightComplaint(null)
    }
  }

  LaunchedEffect(pendingNotificationNav) {
    val nav = pendingNotificationNav ?: return@LaunchedEffect
    if (!NotificationRouter.matchesSession(authenticatedUser.uid, authenticatedUser.role, nav.recipientUid, nav.targetRole)) {
      onConsumeNotificationNav()
      return@LaunchedEffect
    }
    if (nav.notificationId.isNotBlank()) {
      dashboardViewModel.markNotificationRead(nav.notificationId)
    }
    dashboardViewModel.closeNotifications()
    handleNotificationNavigation(nav.category, nav.targetTab, nav.relatedId)
    onConsumeNotificationNav()
  }

  AquaAppBackground(
    variant = AquaBackdropVariant.LIGHT,
    modifier = modifier,
  ) {
    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets(0),
      topBar = {
        Box(
          modifier = Modifier
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        ) {
          CustomTopBar(
            greeting = localizedString(R.string.customer_greeting),
            customerName = snapshot.profile.customerName.ifBlank { localizedString(R.string.app_name) },
            hasUnreadNotifications = snapshot.notifications.any { it.isUnread },
            onNotificationClick = onOpenNotifications,
            onProfileClick = { dashboardViewModel.selectTab(CustomerTab.PROFILE) },
          )
        }
      },
      bottomBar = {
        CustomBottomNavigation(
          selectedTab = uiState.selectedTab,
          onTabSelected = { tab ->
            if (tab == CustomerTab.HISTORY) onOpenOrderHistory()
            else dashboardViewModel.selectTab(tab)
          },
        )
      },
    ) { innerPadding ->
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .consumeWindowInsets(innerPadding)
          .imePadding(),
        contentAlignment = Alignment.TopCenter,
      ) {
        Crossfade(
          targetState = uiState.selectedTab,
          animationSpec = tween(200),
          label = "customer_tab_crossfade",
        ) { tab ->
          when (tab) {
            CustomerTab.HOME -> CustomerHomeDashboardContent(
              snapshot = snapshot,
              statusMessage = uiState.statusMessage,
              isStatusError = uiState.isStatusError,
              onDismissStatus = dashboardViewModel::dismissStatusMessage,
              onNavigateTab = { tab ->
                if (tab == CustomerTab.HISTORY) onOpenOrderHistory()
                else dashboardViewModel.selectTab(tab)
              },
              onOpenComplaint = dashboardViewModel::openComplaintDialog,
              activeOrder = activeOrder,
              onOpenOrderDetails = onOpenOrderDetails,
              onOpenUrgentRequest = onOpenUrgentRequest,
              recurringQuantity = liveCustomerDoc?.dailyBottleQuantity,
              recurringSlot = liveCustomerDoc?.preferredTimeSlot,
              recurringEnabled = liveCustomerDoc?.recurringEnabled ?: true,
              onOpenPreferences = onOrderPreferences,
            )
            CustomerTab.ORDERS -> CustomerOrdersHubScreen(
              isAuthenticated = true,
              customerDoc = liveCustomerDoc,
              savedAddresses = savedAddresses,
              activeOrder = activeOrder,
              isSubmitting = ordersAction.isSubmittingOrder,
              bannerMessage = ordersAction.bannerMessage,
              isBannerError = ordersAction.isError,
              onDismissBanner = ordersViewModel::clearBanner,
              onSubmitOrder = { qty, dateIso, timeSlot, address, note ->
                val matchedAddress = savedAddresses.firstOrNull {
                  listOf(it.displaySummary(), it.area)
                    .filter { part -> part.isNotBlank() }
                    .joinToString(", ")
                    .equals(address.trim(), ignoreCase = true)
                } ?: DeliveryAddressCodec.parseFromCustomerDoc(liveCustomerDoc)
                ordersViewModel.submitOrder(
                  bottleQuantity = qty,
                  deliveryDate = dateIso,
                  timeSlot = timeSlot,
                  deliveryAddress = address,
                  customerNote = note,
                  customerDisplayName = liveCustomerDoc?.fullName ?: authenticatedUser.fullName,
                  customerPhone = liveCustomerDoc?.phone,
                  requirePhoneCheck = true,
                  area = matchedAddress?.area?.takeIf { it.isNotBlank() } ?: liveCustomerDoc?.area.orEmpty(),
                  landmark = matchedAddress?.landmark.orEmpty(),
                  deliveryLatitude = matchedAddress?.latitude,
                  deliveryLongitude = matchedAddress?.longitude,
                )
              },
              onOpenOrderHistory = onOpenOrderHistory,
              onOpenOrderDetails = onOpenOrderDetails,
              onOpenUrgentRequest = onOpenUrgentRequest,
              onOpenPreferences = onOrderPreferences,
              onManageAddresses = onManageAddresses,
              plantSettings = plantSettings,
              onCompleteProfile = onCompleteProfile,
            )
            CustomerTab.PAYMENTS -> CustomerPaymentsHubScreen(
              customerId = authenticatedUser.uid,
              customerDoc = liveCustomerDoc,
              summary = paySummary,
              selectedTab = selectedPayTab,
              onSelectTab = paymentsViewModel::selectTab,
              billsState = billsUi,
              paymentsState = paysUi,
              submissionsState = subsUi,
              ledgerState = ledgerUi,
              isSubmitting = payAction.isSubmitting,
              bannerMessage = payAction.bannerMessage,
              isBannerError = payAction.isError,
              onDismissBanner = paymentsViewModel::clearBanner,
              onSubmitDigitalPayment = paymentsViewModel::submitDigitalPayment,
              deliveries = deliveries,
            )
            CustomerTab.HISTORY -> CustomerHistoryScreen(
              snapshot = snapshot,
              selectedFilter = uiState.historyFilter,
              onFilterChange = dashboardViewModel::selectHistoryFilter,
              isLoading = historyLoading,
              errorMessage = historyError,
              complaints = (complaintsState as? UiState.Success)?.data.orEmpty(),
              bottleExchanges = (bottleExchangeState as? UiState.Success)?.data.orEmpty(),
              highlightedComplaintId = uiState.highlightedComplaintId,
            )
            CustomerTab.PROFILE -> CustomerProfileHubContent(
              snapshot = snapshot,
              authenticatedUser = authenticatedUser,
              liveCustomerDoc = liveCustomerDoc,
              onEditProfile = onEditProfile,
              onManageAddresses = onManageAddresses,
              onOpenComplaint = dashboardViewModel::openComplaintDialog,
              onCompleteProfile = onCompleteProfile,
              onSwitchRole = onSwitchRole,
              onExitOrSignOut = onSignOut,
            )
          }
        }
      }
    }
  }

  if (uiState.showComplaintDialog) {
    val activeCategory = if (uiState.complaintCategory in strings.complaintCategories) {
      uiState.complaintCategory
    } else {
      strings.complaintCategories.first()
    }
    ComplaintDialog(
      selectedCategory = activeCategory,
      message = uiState.complaintMessage,
      isSubmitting = uiState.isSubmittingComplaint,
      errorMessage = uiState.complaintError,
      selectedWaterQuality = uiState.complaintWaterQuality,
      selectedBottleCondition = uiState.complaintBottleCondition,
      photoUri = uiState.complaintPhotoUri,
      onWaterQualityChange = dashboardViewModel::onComplaintWaterQualityChange,
      onBottleConditionChange = dashboardViewModel::onComplaintBottleConditionChange,
      onPhotoChange = dashboardViewModel::onComplaintPhotoChange,
      onCategoryChange = dashboardViewModel::onComplaintCategoryChange,
      onMessageChange = dashboardViewModel::onComplaintMessageChange,
      onDismiss = dashboardViewModel::closeComplaintDialog,
      onSubmit = {
        dashboardViewModel.submitComplaint(activeCategory, complaintSuccessMsg)
      },
    )
  }

  ordersAction.lastCreatedOrder?.let { createdOrder ->
    val liveMatch = (ordersState as? UiState.Success)?.data?.firstOrNull { it.orderId == createdOrder.orderId } ?: createdOrder
    OrderSuccessModal(
      order = liveMatch,
      onViewOrderDetails = {
        ordersViewModel.consumeLastCreatedOrder()
        onOpenOrderDetails(liveMatch)
      },
      onDismiss = ordersViewModel::consumeLastCreatedOrder,
    )
  }
}

private fun mapDeliveryWireStatus(wire: String?): DeliveryStatus = when (wire?.lowercase()) {
  "delivered", "partially_delivered" -> DeliveryStatus.DELIVERED
  "out_for_delivery" -> DeliveryStatus.OUT_FOR_DELIVERY
  "scheduled" -> DeliveryStatus.SCHEDULED
  else -> DeliveryStatus.PENDING
}

private fun formatPaymentMethodTitle(
  pay: PaymentDoc,
  strings: com.example.localization.AppStrings,
): String = when (pay.collectionType?.lowercase()) {
  "daily_sale" -> strings.paymentTypeDailySale
  "monthly_bill" -> strings.paymentTypeMonthlyBill
  "advance" -> strings.paymentTypeAdvanceCredit
  else -> strings.paymentTypeGeneric
}
