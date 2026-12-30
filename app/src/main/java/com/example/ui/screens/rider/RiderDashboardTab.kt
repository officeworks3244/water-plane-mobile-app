package com.example.ui.screens.rider

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.components.AquaEmptyView
import com.example.components.AquaErrorView
import com.example.components.AquaLoadingView
import com.example.components.AquaNoticeBanner
import com.example.components.AquaPrimaryButton
import com.example.components.AquaSecondaryButton
import com.example.components.RiderDeliveryCard
import com.example.components.RiderDutyBadge
import com.example.components.RiderKpiTile
import com.example.components.StartDutyDialog
import com.example.components.adaptiveHorizontalPadding
import com.example.models.AuthNoticeKind
import com.example.models.RiderDashboardMetrics
import com.example.models.RiderDeliveryItem
import com.example.models.RiderDutyStatus
import com.example.models.RiderProfileDoc
import com.example.models.UiState
import com.example.models.UserDocument
import com.example.models.formatTimeMillis
import com.example.ui.theme.AquaFlowThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RiderDashboardTab(
  userDoc: UserDocument,
  riderProfileState: UiState<RiderProfileDoc>,
  deliveriesState: UiState<List<RiderDeliveryItem>>,
  metrics: RiderDashboardMetrics,
  isUpdatingDuty: Boolean,
  dutyStartTimeMillis: Long?,
  dutyEndTimeMillis: Long?,
  bannerMessage: String?,
  isBannerError: Boolean,
  onDismissBanner: () -> Unit,
  onStartDuty: (Long?) -> Unit,
  onEndDuty: () -> Unit,
  onOpenDeliveries: () -> Unit,
  onOpenStock: () -> Unit,
  onSelectDelivery: (RiderDeliveryItem) -> Unit,
  modifier: Modifier = Modifier,
  sessionLoadedBottles: Long = 0L,
) {
  val extended = AquaFlowThemeTokens.extended
  val riderProfile = (riderProfileState as? UiState.Success)?.data
  val displayName = riderProfile?.fullName?.takeIf { it.isNotBlank() } ?: userDoc.fullName.ifBlank { "Delivery Rider" }
  val area = riderProfile?.assignedArea?.takeIf { it.isNotBlank() } ?: "Assigned Route"
  val dutyStatus = RiderDutyStatus.fromWire(riderProfile?.dutyStatus)
  val isOnDuty = dutyStatus == RiderDutyStatus.ON_DUTY
  val effectiveDutyStart = riderProfile?.dutyStartTime?.toDate()?.time ?: dutyStartTimeMillis
  val effectiveDutyEnd = riderProfile?.dutyEndTime?.toDate()?.time ?: dutyEndTimeMillis
  val effectiveLoadedBottles = maxOf(riderProfile?.loadedFullBottles ?: 0L, sessionLoadedBottles)
  var showStartDutyDialog by rememberSaveable { mutableStateOf(false) }

  BoxWithConstraints(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    val isExtraNarrow = maxWidth < 300.dp
    val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 12.dp, standard = 16.dp, expanded = 24.dp)
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 640.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = horizontalPadding, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Hero greeting + duty status card
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        shadowElevation = 2.dp,
      ) {
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .background(extended.riderContainer),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.DeliveryDining,
                  contentDescription = null,
                  tint = extended.riderAccent,
                  modifier = Modifier.size(26.dp),
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(
                  text = "Rider Dashboard",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = displayName,
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "Route: $area",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            Spacer(modifier = Modifier.width(8.dp))
            RiderDutyBadge(
              status = dutyStatus,
              modifier = Modifier.testTag("rider_dashboard_duty_badge"),
            )
          }

          if (effectiveDutyStart != null || effectiveDutyEnd != null || effectiveLoadedBottles > 0L) {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = "Started: ${formatTimeMillis(effectiveDutyStart)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "Ended: ${formatTimeMillis(effectiveDutyEnd)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (effectiveLoadedBottles > 0L) {
                  Text(
                    text = "Loaded at duty start: $effectiveLoadedBottles × 19L",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }

          AquaPrimaryButton(
            text = if (isOnDuty) "End Duty" else "Start Duty",
            onClick = { if (isOnDuty) onEndDuty() else showStartDutyDialog = true },
            isLoading = isUpdatingDuty,
            enabled = riderProfile != null,
            containerColor = if (isOnDuty) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            leadingIcon = if (isOnDuty) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
            testTag = if (isOnDuty) "rider_end_duty_button" else "rider_start_duty_button",
          )
        }
      }

      // Highlighted Next Delivery card with large View Order action
      val nextActiveDelivery = (deliveriesState as? UiState.Success)?.data
        ?.firstOrNull { !it.status.isTerminal }
      if (nextActiveDelivery != null) {
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("rider_next_delivery_highlight_card"),
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
          border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Next Delivery",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "${nextActiveDelivery.requestedQuantity} × 19L",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
            Text(
              text = nextActiveDelivery.customerLabel,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
              text = nextActiveDelivery.deliveryAddress.ifBlank { "Open order to view delivery address" },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            )
            AquaPrimaryButton(
              text = "View Order",
              onClick = { onSelectDelivery(nextActiveDelivery) },
              leadingIcon = Icons.Outlined.LocalShipping,
              testTag = "rider_next_delivery_view_button",
            )
          }
        }
      }

      if (bannerMessage != null) {
        AquaNoticeBanner(
          kind = if (isBannerError) AuthNoticeKind.WARNING else AuthNoticeKind.INFO,
          title = if (isBannerError) "Action Notice" else "Updated",
          message = bannerMessage,
          onDismiss = onDismissBanner,
          testTag = "rider_dashboard_banner",
        )
      }

      if (riderProfileState is UiState.Empty) {
        AquaNoticeBanner(
          kind = AuthNoticeKind.PENDING_INTEGRATION,
          title = "Rider Profile Pending",
          message = "Your rider profile has not been set up by the plant owner yet. Duty controls remain unavailable until setup is complete.",
          testTag = "rider_profile_missing_banner",
        )
      } else if (riderProfileState is UiState.Error) {
        AquaNoticeBanner(
          kind = AuthNoticeKind.WARNING,
          title = "Profile Load Error",
          message = riderProfileState.message ?: "Unable to load rider profile.",
        )
      }

      // 6 KPI Summary Tiles
      Text(
        text = "Today's Route Overview",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
      )

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (isExtraNarrow) {
          RiderKpiTile(
            label = "Assigned Orders",
            value = metrics.totalAssignedOrders.toString(),
            accentColor = MaterialTheme.colorScheme.primary,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth().testTag("kpi_assigned_orders"),
          )
          RiderKpiTile(
            label = "Pending",
            value = metrics.pendingDeliveries.toString(),
            accentColor = extended.warning,
            containerColor = extended.warningContainer,
            modifier = Modifier.fillMaxWidth().testTag("kpi_pending_deliveries"),
          )
          RiderKpiTile(
            label = "Completed",
            value = metrics.completedDeliveries.toString(),
            accentColor = extended.success,
            containerColor = extended.successContainer,
            modifier = Modifier.fillMaxWidth().testTag("kpi_completed_deliveries"),
          )
          RiderKpiTile(
            label = "Failed",
            value = metrics.failedDeliveries.toString(),
            accentColor = MaterialTheme.colorScheme.error,
            containerColor = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth().testTag("kpi_failed_deliveries"),
          )
          RiderKpiTile(
            label = "Bottles to Deliver",
            value = metrics.totalBottlesToDeliver.toString(),
            accentColor = MaterialTheme.colorScheme.secondary,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth().testTag("kpi_total_bottles"),
          )
          RiderKpiTile(
            label = "Loaded Stock Left",
            value = metrics.currentLoadedStock.toString(),
            accentColor = extended.ownerAccent,
            containerColor = extended.ownerContainer,
            modifier = Modifier.fillMaxWidth().testTag("kpi_loaded_stock"),
          )
        } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          RiderKpiTile(
            label = "Assigned Orders",
            value = metrics.totalAssignedOrders.toString(),
            accentColor = MaterialTheme.colorScheme.primary,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
              .weight(1f)
              .testTag("kpi_assigned_orders"),
          )
          RiderKpiTile(
            label = "Pending",
            value = metrics.pendingDeliveries.toString(),
            accentColor = extended.warning,
            containerColor = extended.warningContainer,
            modifier = Modifier
              .weight(1f)
              .testTag("kpi_pending_deliveries"),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          RiderKpiTile(
            label = "Completed",
            value = metrics.completedDeliveries.toString(),
            accentColor = extended.success,
            containerColor = extended.successContainer,
            modifier = Modifier
              .weight(1f)
              .testTag("kpi_completed_deliveries"),
          )
          RiderKpiTile(
            label = "Failed",
            value = metrics.failedDeliveries.toString(),
            accentColor = MaterialTheme.colorScheme.error,
            containerColor = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier
              .weight(1f)
              .testTag("kpi_failed_deliveries"),
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          RiderKpiTile(
            label = "Bottles to Deliver",
            value = metrics.totalBottlesToDeliver.toString(),
            accentColor = MaterialTheme.colorScheme.secondary,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier
              .weight(1f)
              .testTag("kpi_total_bottles"),
          )
          RiderKpiTile(
            label = "Loaded Stock Left",
            value = metrics.currentLoadedStock.toString(),
            accentColor = extended.ownerAccent,
            containerColor = extended.ownerContainer,
            modifier = Modifier
              .weight(1f)
              .testTag("kpi_loaded_stock"),
          )
        }
        }
      }

      // Quick navigation actions
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        AquaSecondaryButton(
          text = "Deliveries",
          onClick = onOpenDeliveries,
          leadingIcon = Icons.Outlined.LocalShipping,
          modifier = Modifier.weight(1f),
          testTag = "rider_quick_deliveries_button",
        )
        AquaSecondaryButton(
          text = "Bottle Stock",
          onClick = onOpenStock,
          leadingIcon = Icons.Outlined.Inventory2,
          modifier = Modifier.weight(1f),
          testTag = "rider_quick_stock_button",
        )
      }

      // Active preview of next deliveries
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Next Assigned Deliveries",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.weight(1f),
        )
        if (metrics.outForDeliveryCount > 0) {
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "${metrics.outForDeliveryCount} in transit",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.secondary,
          )
        }
      }

      when (deliveriesState) {
        is UiState.Idle, is UiState.Loading -> AquaLoadingView(message = "Loading assigned route...")
        is UiState.Empty -> AquaEmptyView(
          title = "No Assigned Deliveries",
          subtitle = "Once the plant owner assigns orders to your account, they will appear here.",
        )
        is UiState.Error -> AquaErrorView(
          title = "Unable to Load Route",
          subtitle = deliveriesState.message ?: "Check your internet connection and try again.",
        )
        is UiState.Success -> {
          val previewItems = deliveriesState.data
            .sortedBy { if (it.status.isTerminal) 1 else 0 }
            .take(3)
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            previewItems.forEach { item ->
              RiderDeliveryCard(
                item = item,
                onClick = { onSelectDelivery(item) },
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
  }

  if (showStartDutyDialog) {
    StartDutyDialog(
      onConfirm = { loadedBottles ->
        showStartDutyDialog = false
        onStartDuty(loadedBottles)
      },
      onDismiss = { showStartDutyDialog = false },
    )
  }
}
