package com.example.ui.screens.rider

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.components.AquaAppBackground
import com.example.components.AquaBackdropVariant
import com.example.components.AquaBrandMark
import com.example.components.AquaErrorView
import com.example.components.AquaFloatingBottomBar
import com.example.components.AquaFloatingNavItem
import com.example.components.AquaLanguageSelector
import com.example.components.AquaSecondaryButton
import com.example.components.LiveNotificationsDialog
import com.example.components.NotificationBellButton
import com.example.components.NotificationPermissionRequestEffect
import com.example.components.adaptiveHorizontalPadding
import com.example.firebase.NotificationRouter
import com.example.firebase.PendingNotificationNav
import com.example.localization.LocalAppStrings
import com.example.localization.riderTabLabel
import com.example.models.AccountRole
import com.example.models.RiderDeliveryItem
import com.example.models.RiderTab
import com.example.models.UiState
import com.example.models.UserDocument
import com.example.ui.theme.AquaFlowThemeTokens
import com.example.viewmodels.RiderViewModel

@Composable
fun RiderPortalScreen(
  userDoc: UserDocument,
  viewModel: RiderViewModel,
  onOpenDeliveryDetails: (RiderDeliveryItem) -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
  pendingNotificationNav: PendingNotificationNav? = null,
  onConsumeNotificationNav: () -> Unit = {},
  onNotificationPermissionGranted: () -> Unit = {},
) {
  val strings = LocalAppStrings.current
  val extended = AquaFlowThemeTokens.extended
  val verifiedRole = AccountRole.fromWire(userDoc.role)
  val isActiveAccount = userDoc.accountStatus.trim().lowercase() == "active"

  // Defense-in-depth role guard: strictly reject non-rider or inactive accounts.
  if (verifiedRole != AccountRole.RIDER || !isActiveAccount) {
    AquaAppBackground(
      variant = AquaBackdropVariant.LIGHT,
      modifier = modifier,
    ) {
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing),
      ) {
        val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 16.dp, standard = 24.dp, expanded = 32.dp)
        AquaLanguageSelector(
          compact = true,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(horizontal = horizontalPadding, vertical = 12.dp),
        )
        Column(
          modifier = Modifier
            .align(Alignment.Center)
            .widthIn(max = 460.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = horizontalPadding, vertical = 24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          AquaErrorView(
            title = strings.riderPortalAccessDeniedTitle,
            subtitle = strings.riderPortalAccessDeniedSubtitle,
          )
          AquaSecondaryButton(
            text = strings.riderSignOutCta,
            onClick = onSignOut,
            leadingIcon = Icons.AutoMirrored.Outlined.Logout,
            testTag = "rider_access_denied_sign_out_button",
          )
        }
      }
    }
    return
  }

  NotificationPermissionRequestEffect(
    userId = userDoc.uid,
    onPermissionGranted = onNotificationPermissionGranted,
  )

  val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
  val deliveryFilter by viewModel.deliveryFilter.collectAsStateWithLifecycle()
  val riderProfileState by viewModel.riderProfileState.collectAsStateWithLifecycle()
  val deliveriesState by viewModel.deliveriesState.collectAsStateWithLifecycle()
  val urgentRequestsState by viewModel.urgentRequestsState.collectAsStateWithLifecycle()
  val highlightedUrgentId by viewModel.highlightedUrgentRequestId.collectAsStateWithLifecycle()
  val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
  val unreadNotificationCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
  val showNotificationsSheet by viewModel.showNotificationsSheet.collectAsStateWithLifecycle()
  val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
  val stockSummary by viewModel.stockSummary.collectAsStateWithLifecycle()
  val actionState by viewModel.actionState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val locationState by viewModel.locationState.collectAsStateWithLifecycle()
  var pendingLoadedBottles by remember { mutableStateOf<Long?>(null) }
  var showLocationRationale by remember { mutableStateOf(false) }
  var isRetryingLocationPermission by remember { mutableStateOf(false) }

  val handleNotificationNavigation: (category: String, targetTab: String, relatedId: String) -> Unit = { category, targetTab, relatedId ->
    val resolvedTab = NotificationRouter.resolveRiderTab(targetTab, category)
    viewModel.selectTab(resolvedTab)
    val isUrgent = category.equals("urgent_requests", ignoreCase = true) ||
      targetTab.equals("urgent", ignoreCase = true)
    viewModel.highlightUrgentRequest(if (isUrgent) relatedId else null)
    val isOrderOrDelivery = category.equals("orders", ignoreCase = true) ||
      category.equals("deliveries", ignoreCase = true)
    if (!isUrgent && isOrderOrDelivery && relatedId.isNotBlank()) {
      val normalizedDeliveryId = if (relatedId.startsWith("del_")) relatedId else "del_$relatedId"
      val currentItems = (deliveriesState as? UiState.Success)?.data.orEmpty()
      val matchedItem = currentItems.firstOrNull {
        it.deliveryId == relatedId || it.orderId == relatedId || it.deliveryId == normalizedDeliveryId
      }
      if (matchedItem != null) {
        onOpenDeliveryDetails(matchedItem)
      }
    }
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

  val requiredPermissions = remember {
    buildList {
      add(Manifest.permission.ACCESS_FINE_LOCATION)
      add(Manifest.permission.ACCESS_COARSE_LOCATION)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
      }
    }.toTypedArray()
  }

  val hasLocationPermission: () -> Boolean = {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    fine || coarse
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions(),
  ) {
    if (isRetryingLocationPermission) {
      isRetryingLocationPermission = false
      viewModel.retryDutyLocationTracking()
    } else {
      val loaded = pendingLoadedBottles
      pendingLoadedBottles = null
      viewModel.startDuty(loaded)
    }
  }

  val startDutyWithPermissionCheck: (Long?) -> Unit = { loadedBottles ->
    if (hasLocationPermission()) {
      viewModel.startDuty(loadedBottles)
    } else {
      pendingLoadedBottles = loadedBottles
      showLocationRationale = true
    }
  }

  val requestOrRetryLocationPermission: () -> Unit = {
    if (hasLocationPermission()) {
      viewModel.retryDutyLocationTracking()
    } else {
      isRetryingLocationPermission = true
      permissionLauncher.launch(requiredPermissions)
    }
  }

  val openLocationSettings: () -> Unit = {
    runCatching {
      context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
  }

  val openAppSettings: () -> Unit = {
    runCatching {
      context.startActivity(
        Intent(
          Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
          Uri.fromParts("package", context.packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
      )
    }
  }

  AquaAppBackground(
    variant = AquaBackdropVariant.LIGHT,
    modifier = modifier,
  ) {
    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = Color.Transparent,
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      topBar = {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          color = MaterialTheme.colorScheme.surface,
        ) {
          Column(
            modifier = Modifier.windowInsetsPadding(
              WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              AquaBrandMark(
                containerSize = 38.dp,
                iconSize = 20.dp,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                iconColor = MaterialTheme.colorScheme.primary,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = strings.appName,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = strings.riderDashboardLabel,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              NotificationBellButton(
                unreadCount = unreadNotificationCount,
                onClick = viewModel::openNotifications,
                contentDescription = strings.cdNotifications,
                testTag = "rider_notifications_button",
              )
              AquaLanguageSelector(compact = true)
            }
            HorizontalDivider(color = extended.subtleBorder, thickness = 1.dp)
          }
        }
      },
      bottomBar = {
        fun riderNavItem(tab: RiderTab): AquaFloatingNavItem {
          val (selectedIcon, unselectedIcon) = when (tab) {
            RiderTab.DASHBOARD -> Icons.Rounded.Dashboard to Icons.Outlined.Dashboard
            RiderTab.DELIVERIES -> Icons.Rounded.LocalShipping to Icons.Outlined.LocalShipping
            RiderTab.STOCK -> Icons.Rounded.Inventory2 to Icons.Outlined.Inventory2
            RiderTab.PROFILE -> Icons.Rounded.Badge to Icons.Outlined.Badge
          }
          val key = tab.name.lowercase()
          return AquaFloatingNavItem(
            label = strings.riderTabLabel(tab),
            selectedIcon = selectedIcon,
            unselectedIcon = unselectedIcon,
            isSelected = selectedTab == tab,
            onClick = { viewModel.selectTab(tab) },
            testTag = "rider_nav_$key",
            dotTestTag = "rider_dot_$key",
          )
        }

        AquaFloatingBottomBar(
          leftItems = listOf(
            riderNavItem(RiderTab.DASHBOARD),
            riderNavItem(RiderTab.DELIVERIES),
          ),
          rightItems = listOf(
            riderNavItem(RiderTab.STOCK),
            riderNavItem(RiderTab.PROFILE),
          ),
          centerItem = null,
          barTestTag = "rider_floating_bottom_bar",
        )
      },
    ) { innerPadding ->
      Crossfade(
        targetState = selectedTab,
        animationSpec = tween(durationMillis = 200),
        label = "rider_tab_crossfade",
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .consumeWindowInsets(innerPadding)
          .imePadding(),
      ) { tab ->
      when (tab) {
        RiderTab.DASHBOARD -> RiderDashboardTab(
          userDoc = userDoc,
          riderProfileState = riderProfileState,
          deliveriesState = deliveriesState,
          metrics = metrics,
          isUpdatingDuty = actionState.isUpdatingDuty,
          dutyStartTimeMillis = actionState.dutyStartTimeMillis,
          dutyEndTimeMillis = actionState.dutyEndTimeMillis,
          bannerMessage = actionState.bannerMessage,
          isBannerError = actionState.isError,
          onDismissBanner = viewModel::clearBanner,
          onStartDuty = startDutyWithPermissionCheck,
          onEndDuty = viewModel::endDuty,
          onOpenDeliveries = { viewModel.selectTab(RiderTab.DELIVERIES) },
          onOpenStock = { viewModel.selectTab(RiderTab.STOCK) },
          onSelectDelivery = { item ->
            viewModel.selectDelivery(item.deliveryId)
            onOpenDeliveryDetails(item)
          },
          sessionLoadedBottles = actionState.sessionLoadedBottles,
        )
        RiderTab.DELIVERIES -> RiderAssignedDeliveriesTab(
          deliveriesState = deliveriesState,
          selectedFilter = deliveryFilter,
          onSelectFilter = viewModel::selectFilter,
          onSelectDelivery = { item ->
            viewModel.selectDelivery(item.deliveryId)
            onOpenDeliveryDetails(item)
          },
          urgentRequests = (urgentRequestsState as? UiState.Success)?.data.orEmpty(),
          highlightedUrgentRequestId = highlightedUrgentId,
          isUpdatingUrgent = actionState.isUpdatingDelivery,
          onUpdateUrgentStatus = viewModel::advanceUrgentRequestStatus,
        )
        RiderTab.STOCK -> RiderStockTab(
          deliveriesState = deliveriesState,
          stockSummary = stockSummary,
        )
        RiderTab.PROFILE -> RiderDutyProfileTab(
          userDoc = userDoc,
          riderProfileState = riderProfileState,
          locationState = locationState,
          isUpdatingDuty = actionState.isUpdatingDuty,
          dutyStartTimeMillis = actionState.dutyStartTimeMillis,
          dutyEndTimeMillis = actionState.dutyEndTimeMillis,
          bannerMessage = actionState.bannerMessage,
          isBannerError = actionState.isError,
          onDismissBanner = viewModel::clearBanner,
          onStartDuty = startDutyWithPermissionCheck,
          onEndDuty = viewModel::endDuty,
          onSignOut = onSignOut,
          sessionLoadedBottles = actionState.sessionLoadedBottles,
          onRetryLocationPermission = requestOrRetryLocationPermission,
          onOpenLocationSettings = openLocationSettings,
          onOpenAppSettings = openAppSettings,
        )
      }
    }
  }
  }

  if (showLocationRationale) {
    AlertDialog(
      onDismissRequest = {
        showLocationRationale = false
        val loaded = pendingLoadedBottles
        pendingLoadedBottles = null
        viewModel.startDuty(loaded)
      },
      properties = DialogProperties(usePlatformDefaultWidth = false),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 480.dp),
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Active-Duty Location Access", fontWeight = FontWeight.Bold) },
      text = {
        Text(
          text = "To help the plant owner track active deliveries, The Mineral Water Shop requests location access ONLY while you are on duty. Tracking stops automatically as soon as you tap End Duty or sign out. A persistent notification stays visible while tracking is active.",
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            showLocationRationale = false
            permissionLauncher.launch(requiredPermissions)
          },
          modifier = Modifier.testTag("rider_location_rationale_allow"),
        ) {
          Text("Continue", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            showLocationRationale = false
            val loaded = pendingLoadedBottles
            pendingLoadedBottles = null
            viewModel.startDuty(loaded)
          },
          modifier = Modifier.testTag("rider_location_rationale_skip"),
        ) {
          Text("Not Now")
        }
      },
    )
  }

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
      title = "Rider Notifications",
      emptySubtitle = "Assigned orders, urgent water requests, and handover alerts appear here.",
      testTagPrefix = "rider_notifications",
    )
  }
}
