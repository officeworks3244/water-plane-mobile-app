package com.example.ui.screens.rider

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.components.AquaLanguageSelector
import com.example.components.AquaSecondaryButton
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppStrings
import com.example.localization.riderTabLabel
import com.example.models.AccountRole
import com.example.models.RiderDeliveryItem
import com.example.models.RiderTab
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

  val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
  val deliveryFilter by viewModel.deliveryFilter.collectAsStateWithLifecycle()
  val riderProfileState by viewModel.riderProfileState.collectAsStateWithLifecycle()
  val deliveriesState by viewModel.deliveriesState.collectAsStateWithLifecycle()
  val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
  val stockSummary by viewModel.stockSummary.collectAsStateWithLifecycle()
  val actionState by viewModel.actionState.collectAsStateWithLifecycle()
  val locationState by viewModel.locationState.collectAsStateWithLifecycle()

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
              AquaLanguageSelector(compact = true)
            }
            HorizontalDivider(color = extended.subtleBorder, thickness = 1.dp)
          }
        }
      },
      bottomBar = {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          color = MaterialTheme.colorScheme.surface,
          shadowElevation = 6.dp,
          border = BorderStroke(0.5.dp, extended.subtleBorder),
        ) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
          ) {
            RiderTab.entries.forEach { tab ->
              val selected = selectedTab == tab
              val icon = when (tab) {
                RiderTab.DASHBOARD -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
                RiderTab.DELIVERIES -> if (selected) Icons.Rounded.LocalShipping else Icons.Outlined.LocalShipping
                RiderTab.STOCK -> if (selected) Icons.Rounded.Inventory2 else Icons.Outlined.Inventory2
                RiderTab.PROFILE -> if (selected) Icons.Rounded.Badge else Icons.Outlined.Badge
              }
              val tabLabel = strings.riderTabLabel(tab)
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(tab) },
                icon = {
                  Icon(
                    imageVector = icon,
                    contentDescription = tabLabel,
                    modifier = Modifier.size(22.dp),
                  )
                },
                label = {
                  Text(
                    text = tabLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                colors = NavigationBarItemDefaults.colors(
                  selectedIconColor = MaterialTheme.colorScheme.primary,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                ),
                modifier = Modifier.testTag("rider_nav_${tab.name.lowercase()}"),
              )
            }
          }
        }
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
          onStartDuty = viewModel::startDuty,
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
          onStartDuty = viewModel::startDuty,
          onEndDuty = viewModel::endDuty,
          onSignOut = onSignOut,
          sessionLoadedBottles = actionState.sessionLoadedBottles,
        )
      }
    }
  }
  }
}
