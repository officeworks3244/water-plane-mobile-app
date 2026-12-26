package com.example.ui.screens.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.components.AquaNoticeBanner
import com.example.components.AquaSecondaryButton
import com.example.components.DeliveryStatusCard
import com.example.components.PaymentSummaryCard
import com.example.components.PrimaryButton
import com.example.components.RecentActivityItem
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.localization.localizedString
import com.example.localization.paymentPlanLabel
import com.example.models.ActivityType
import com.example.models.AuthNoticeKind
import com.example.models.CustomerDashboardSnapshot
import com.example.models.ComplaintDoc
import com.example.models.BottleExchangeTransactionDoc
import com.example.models.HistoryFilter
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun CustomerOrdersScreen(
  snapshot: CustomerDashboardSnapshot,
  statusMessage: String?,
  onDismissStatus: () -> Unit,
  onRequestSampleRefill: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .widthIn(max = 680.dp),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      SubScreenHeader(
        title = localizedString(R.string.orders_screen_title),
        subtitle = localizedString(R.string.orders_screen_subtitle),
      )
    }

    if (statusMessage != null) {
      item {
        AquaNoticeBanner(
          kind = AuthNoticeKind.PENDING_INTEGRATION,
          title = strings.ordersSubmitCta,
          message = statusMessage,
          onDismiss = onDismissStatus,
        )
      }
    }

    item {
      DeliveryStatusCard(
        delivery = snapshot.todayDelivery,
        onViewOrder = onRequestSampleRefill,
      )
    }

    item {
      PrimaryButton(
        text = strings.ordersSubmitCta,
        onClick = onRequestSampleRefill,
        leadingIcon = Icons.Outlined.WaterDrop,
        testTag = "orders_sample_refill_button",
      )
    }
  }
}

@Composable
fun CustomerPaymentsScreen(
  snapshot: CustomerDashboardSnapshot,
  statusMessage: String?,
  onDismissStatus: () -> Unit,
  onViewBillAction: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .widthIn(max = 680.dp),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      SubScreenHeader(
        title = localizedString(R.string.payments_screen_title),
        subtitle = localizedString(R.string.payments_screen_subtitle),
      )
    }

    item {
      AquaNoticeBanner(
        kind = AuthNoticeKind.INFO,
        title = strings.managedByPlantOwner,
        message = strings.paymentsOwnerManagedNote,
      )
    }

    if (statusMessage != null) {
      item {
        AquaNoticeBanner(
          kind = AuthNoticeKind.PENDING_INTEGRATION,
          title = localizedString(R.string.payment_view_bill),
          message = statusMessage,
          onDismiss = onDismissStatus,
        )
      }
    }

    item {
      PaymentSummaryCard(
        summary = snapshot.paymentSummary,
        onViewBill = onViewBillAction,
      )
    }

    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = localizedString(R.string.payments_breakdown_title),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Spacer(modifier = Modifier.height(12.dp))
          DetailLine(
            label = strings.bottleDailyQty,
            value = strings.bottlesPerDayShort(snapshot.bottleSummary.dailyQuantity.toLong()),
          )
          HorizontalDivider(color = extended.subtleBorder, modifier = Modifier.padding(vertical = 10.dp))
          DetailLine(
            label = strings.paymentOutstandingLabel,
            value = bidiLtr(snapshot.paymentSummary.outstandingDisplay, language),
          )
          HorizontalDivider(color = extended.subtleBorder, modifier = Modifier.padding(vertical = 10.dp))
          DetailLine(
            label = strings.paymentAdvanceLabel,
            value = bidiLtr(snapshot.paymentSummary.advanceDisplay, language),
          )
        }
      }
    }
  }
}

@Composable
fun CustomerHistoryScreen(
  snapshot: CustomerDashboardSnapshot,
  selectedFilter: HistoryFilter,
  onFilterChange: (HistoryFilter) -> Unit,
  modifier: Modifier = Modifier,
  isLoading: Boolean = false,
  errorMessage: String? = null,
  complaints: List<ComplaintDoc> = emptyList(),
  bottleExchanges: List<BottleExchangeTransactionDoc> = emptyList(),
  highlightedComplaintId: String? = null,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val listState = rememberLazyListState()
  val filtered = when (selectedFilter) {
    HistoryFilter.ALL -> snapshot.recentActivities
    HistoryFilter.DELIVERIES -> snapshot.recentActivities.filter {
      it.type == ActivityType.DELIVERY || it.type == ActivityType.BOTTLE_RETURN
    }
    HistoryFilter.PAYMENTS -> snapshot.recentActivities.filter { it.type == ActivityType.PAYMENT }
  }

  LaunchedEffect(highlightedComplaintId, complaints) {
    val targetId = highlightedComplaintId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
    val idxInComplaints = complaints.indexOfFirst { it.id == targetId }
    if (idxInComplaints >= 0) {
      val headerCountBefore = 2 + (if (errorMessage != null) 1 else 0) +
        (if (isLoading && filtered.isEmpty()) 1 else if (filtered.isEmpty()) 1 else filtered.size) + 1
      listState.animateScrollToItem((headerCountBefore + idxInComplaints).coerceAtLeast(0))
    }
  }

  LazyColumn(
    state = listState,
    modifier = modifier
      .fillMaxSize()
      .widthIn(max = 680.dp)
      .testTag("customer_history_list"),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      SubScreenHeader(
        title = localizedString(R.string.history_screen_title),
        subtitle = localizedString(R.string.history_screen_subtitle),
      )
    }

    item {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        HistoryFilterChip(
          label = localizedString(R.string.history_filter_all),
          selected = selectedFilter == HistoryFilter.ALL,
          onClick = { onFilterChange(HistoryFilter.ALL) },
        )
        HistoryFilterChip(
          label = localizedString(R.string.history_filter_deliveries),
          selected = selectedFilter == HistoryFilter.DELIVERIES,
          onClick = { onFilterChange(HistoryFilter.DELIVERIES) },
        )
        HistoryFilterChip(
          label = localizedString(R.string.history_filter_payments),
          selected = selectedFilter == HistoryFilter.PAYMENTS,
          onClick = { onFilterChange(HistoryFilter.PAYMENTS) },
        )
      }
    }

    if (errorMessage != null) {
      item {
        AquaNoticeBanner(
          kind = AuthNoticeKind.ERROR,
          title = strings.stateErrorTitle,
          message = errorMessage,
        )
      }
    }

    if (isLoading && filtered.isEmpty()) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Text(
            text = strings.stateLoadingDefault,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
          )
        }
      }
    } else if (filtered.isEmpty()) {
      item {
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_history_empty_card"),
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = strings.stateEmptyTitle,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = strings.stateEmptySubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(filtered, key = { it.id }) { activity ->
        RecentActivityItem(activity = activity, onClick = {})
      }
    }

    item {
      SubScreenHeader(
        title = strings.complaintsHistoryTitle,
        subtitle = strings.complaintsHistorySubtitle,
      )
    }
    if (complaints.isEmpty()) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Text(
            text = strings.complaintsEmptyMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(18.dp),
          )
        }
      }
    } else {
      items(complaints, key = { "complaint_${it.id}" }) { complaint ->
        val isHighlighted = !highlightedComplaintId.isNullOrBlank() && complaint.id == highlightedComplaintId
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_complaint_card_${complaint.id}"),
          shape = MaterialTheme.shapes.large,
          color = if (isHighlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
          border = BorderStroke(
            width = if (isHighlighted) 2.dp else 1.dp,
            color = if (isHighlighted) MaterialTheme.colorScheme.primary else extended.subtleBorder,
          ),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = complaint.category,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = complaint.status.replace('_', ' ').replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = when (complaint.status.lowercase()) {
                  "resolved", "closed" -> extended.success
                  "in_review" -> MaterialTheme.colorScheme.primary
                  else -> MaterialTheme.colorScheme.error
                },
              )
            }
            Text(
              text = complaint.message,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!complaint.resolutionNote.isNullOrBlank()) {
              HorizontalDivider(color = extended.subtleBorder)
              Text(
                text = "${strings.complaintsOwnerResponseLabel} ${complaint.resolutionNote}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Text(
              text = "${strings.complaintsSubmittedLabel} ${complaint.createdAt?.toDate()?.toString()?.take(16) ?: strings.complaintsTimestampPending}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    item {
      SubScreenHeader(
        title = strings.exchangeHistoryTitle,
        subtitle = strings.exchangeHistorySubtitle,
      )
    }
    if (bottleExchanges.isEmpty()) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Text(
            text = strings.exchangeEmptyMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(18.dp),
          )
        }
      }
    } else {
      items(bottleExchanges, key = { "bottle_tx_${it.id}" }) { tx ->
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = tx.txType.replace('_', ' ').replaceFirstChar { it.uppercase() },
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            DetailLine(strings.exchangeFullDeliveredLabel, tx.fullDelivered.toString())
            DetailLine(strings.exchangeEmptyReturnedLabel, tx.emptiesReturned.toString())
            DetailLine(strings.exchangeExtraFullLabel, tx.extraFullIssued.toString())
            Text(
              text = tx.createdAt?.toDate()?.toString()?.take(16) ?: strings.exchangeDatePending,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!tx.note.isNullOrBlank()) {
              Text(tx.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    }
  }
}

@Composable
fun CustomerProfileScreen(
  snapshot: CustomerDashboardSnapshot,
  onSwitchRole: () -> Unit,
  onExitPreview: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val profile = snapshot.profile

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .widthIn(max = 680.dp)
      .testTag("customer_profile_list"),
    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      SubScreenHeader(
        title = localizedString(R.string.profile_screen_title),
        subtitle = localizedString(R.string.profile_screen_subtitle),
      )
    }

    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        shadowElevation = 1.dp,
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Box(
            modifier = Modifier
              .size(68.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = profile.customerName.take(1).uppercase(),
              style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = profile.customerName,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Text(
              text = strings.verifiedCustomerBadge,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
          }
        }
      }
    }

    item {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          ProfileDetailRow(Icons.Outlined.LocationOn, localizedString(R.string.profile_address_label), profile.address)
          HorizontalDivider(color = extended.subtleBorder, modifier = Modifier.padding(vertical = 12.dp))
          ProfileDetailRow(Icons.Outlined.Phone, localizedString(R.string.profile_phone_label), bidiLtr(profile.phone, language))
          HorizontalDivider(color = extended.subtleBorder, modifier = Modifier.padding(vertical = 12.dp))
          ProfileDetailRow(Icons.Outlined.CalendarMonth, localizedString(R.string.profile_plan_label), strings.paymentPlanLabel(profile.paymentPlan))
        }
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PrimaryButton(
          text = localizedString(R.string.profile_logout_preview),
          onClick = onExitPreview,
          leadingIcon = Icons.AutoMirrored.Outlined.Logout,
          testTag = "profile_exit_preview_button",
        )
      }
    }
  }
}

@Composable
private fun SubScreenHeader(
  title: String,
  subtitle: String,
) {
  val extended = AquaFlowThemeTokens.extended
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
    border = BorderStroke(1.dp, extended.subtleBorder),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun HistoryFilterChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    modifier = Modifier.heightIn(min = 48.dp),
    label = {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
      )
    },
    colors = FilterChipDefaults.filterChipColors(
      containerColor = MaterialTheme.colorScheme.surface,
      labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
      selectedContainerColor = MaterialTheme.colorScheme.primary,
      selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    ),
    border = FilterChipDefaults.filterChipBorder(
      enabled = true,
      selected = selected,
      borderColor = AquaFlowThemeTokens.extended.subtleBorder,
    ),
  )
}

@Composable
private fun DetailLine(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

@Composable
private fun ProfileDetailRow(
  icon: ImageVector,
  label: String,
  value: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .size(40.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.primaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
