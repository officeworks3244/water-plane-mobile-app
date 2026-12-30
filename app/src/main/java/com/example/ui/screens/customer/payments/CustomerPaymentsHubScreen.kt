package com.example.ui.screens.customer.payments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import com.example.components.AquaEmptyView
import com.example.components.AquaErrorView
import com.example.components.AquaLoadingView
import com.example.components.AquaNoticeBanner
import com.example.components.AquaPrimaryButton
import com.example.components.DigitalPaymentSubmissionDialog
import com.example.components.PaymentStatusChip
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.localization.paymentsTabLabel
import com.example.models.AuthNoticeKind
import com.example.models.BillingPeriodFilter
import com.example.models.CustomerFinancialSummary
import com.example.models.CustomerProfileDoc
import com.example.models.DeliveryDoc
import com.example.models.DigitalPaymentMethod
import com.example.models.LedgerEntryDoc
import com.example.models.MonthlyBillDoc
import com.example.models.PaymentDoc
import com.example.models.PaymentSubmissionDoc
import com.example.models.UiState
import com.example.models.currentYearMonth
import com.example.models.formatPkr
import com.example.models.formatTimeMillis
import com.example.ui.theme.AquaFlowThemeTokens
import com.example.viewmodels.CustomerPaymentsTab
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.runtime.remember

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerPaymentsHubScreen(
  customerId: String,
  customerDoc: CustomerProfileDoc?,
  summary: CustomerFinancialSummary,
  selectedTab: CustomerPaymentsTab,
  onSelectTab: (CustomerPaymentsTab) -> Unit,
  billsState: UiState<List<MonthlyBillDoc>>,
  paymentsState: UiState<List<PaymentDoc>>,
  submissionsState: UiState<List<PaymentSubmissionDoc>>,
  ledgerState: UiState<List<LedgerEntryDoc>>,
  isSubmitting: Boolean,
  bannerMessage: String?,
  isBannerError: Boolean,
  onDismissBanner: () -> Unit,
  onSubmitDigitalPayment: (
    method: DigitalPaymentMethod,
    transactionRef: String,
    amount: Double,
    paymentDate: String,
    billingMonth: String?,
    proofUri: String?,
    note: String,
    referenceId: String,
  ) -> Unit,
  modifier: Modifier = Modifier,
  deliveries: List<DeliveryDoc> = emptyList(),
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  var showSubmitDialog by rememberSaveable { mutableStateOf(false) }
  var selectedPeriodName by rememberSaveable { mutableStateOf(BillingPeriodFilter.ALL.name) }
  val selectedPeriod = remember(selectedPeriodName) {
    runCatching { BillingPeriodFilter.valueOf(selectedPeriodName) }.getOrDefault(BillingPeriodFilter.ALL)
  }
  val customerRate = customerDoc?.bottleRate ?: 0.0

  val filteredBills = remember(billsState, selectedPeriod) {
    (billsState as? UiState.Success)?.data.orEmpty().filter {
      selectedPeriod.matchesIsoDate(it.billingMonth)
    }
  }
  val filteredPayments = remember(paymentsState, selectedPeriod) {
    (paymentsState as? UiState.Success)?.data.orEmpty().filter { pay ->
      val ms = pay.createdAt?.toDate()?.time ?: 0L
      if (!pay.paymentDate.isNullOrBlank()) selectedPeriod.matchesIsoDate(pay.paymentDate)
      else selectedPeriod.matchesMillis(ms)
    }
  }
  val filteredSubmissions = remember(submissionsState, selectedPeriod) {
    (submissionsState as? UiState.Success)?.data.orEmpty().filter { sub ->
      val ms = sub.createdAt?.toDate()?.time ?: 0L
      if (sub.paymentDate.isNotBlank()) selectedPeriod.matchesIsoDate(sub.paymentDate)
      else selectedPeriod.matchesMillis(ms)
    }
  }
  val filteredLedger = remember(ledgerState, selectedPeriod) {
    (ledgerState as? UiState.Success)?.data.orEmpty().filter { entry ->
      selectedPeriod.matchesMillis(entry.createdAt?.toDate()?.time ?: 0L)
    }
  }
  val periodDeliveredBottles = remember(deliveries, filteredBills, selectedPeriod) {
    val fromDeliveries = deliveries
      .filter { del ->
        val s = del.status.trim().lowercase()
        (s == "delivered" || s == "partially_delivered") && del.bottlesDelivered > 0L
      }
      .filter { del ->
        val ms = (del.deliveredAt ?: del.updatedAt ?: del.createdAt)?.toDate()?.time ?: 0L
        if (!del.deliveryDate.isNullOrBlank()) selectedPeriod.matchesIsoDate(del.deliveryDate)
        else selectedPeriod.matchesMillis(ms)
      }
      .sumOf { it.bottlesDelivered }
    if (fromDeliveries > 0L) fromDeliveries else filteredBills.sumOf { it.totalBottles }
  }
  val periodChargedAmount = remember(periodDeliveredBottles, customerRate, filteredBills) {
    if (customerRate > 0.0 && periodDeliveredBottles > 0L) {
      periodDeliveredBottles * customerRate
    } else {
      filteredBills.sumOf { it.totalAmount }
    }
  }
  val periodVerifiedPaid = remember(filteredPayments) {
    filteredPayments
      .filter { it.status.trim().lowercase() in setOf("verified", "paid", "completed", "approved") }
      .sumOf { it.amount }
  }
  val periodRemainingDue = remember(selectedPeriod, summary.outstandingBalance, periodChargedAmount, periodVerifiedPaid) {
    if (selectedPeriod == BillingPeriodFilter.ALL) {
      summary.outstandingBalance
    } else {
      (periodChargedAmount - periodVerifiedPaid).coerceAtLeast(0.0)
    }
  }

  BoxWithConstraints(
    modifier = modifier.fillMaxSize(),
  ) {
    val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 14.dp, standard = 18.dp, expanded = 24.dp)

    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .align(Alignment.TopCenter),
      contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
          border = BorderStroke(1.dp, extended.subtleBorder),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = strings.navPayments,
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = strings.paymentsSubtitleLive,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (bannerMessage != null) {
        item {
          AquaNoticeBanner(
            kind = if (isBannerError) AuthNoticeKind.WARNING else AuthNoticeKind.INFO,
            title = if (isBannerError) strings.paymentsBannerNotice else strings.paymentsBannerUpdate,
            message = bannerMessage,
            onDismiss = onDismissBanner,
            testTag = "customer_payments_banner",
          )
        }
      }

      // Summary Balance Card
      item {
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_balance_summary_card"),
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
          shadowElevation = 2.dp,
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Outlined.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                  )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                  Text(
                    text = strings.paymentsAccountBalance,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = if (customerDoc?.paymentPlan?.lowercase() == "daily") strings.prefsPlanDailyTitle else strings.prefsPlanMonthlyTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              if ((customerDoc?.bottleRate ?: 0.0) > 0.0) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                  Text(
                    text = strings.ratePerBottleChip(bidiLtr(formatPkr(customerDoc!!.bottleRate))),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }
            }

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              BillingPeriodFilter.entries.forEach { period ->
                val isSelected = selectedPeriod == period
                val label = when (period) {
                  BillingPeriodFilter.ALL -> strings.periodFilterAll
                  BillingPeriodFilter.WEEKLY -> strings.periodFilterWeekly
                  BillingPeriodFilter.MONTHLY -> strings.periodFilterMonthly
                  BillingPeriodFilter.YEARLY -> strings.periodFilterYearly
                }
                FilterChip(
                  selected = isSelected,
                  onClick = { selectedPeriodName = period.name },
                  label = {
                    Text(
                      text = label,
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                      maxLines = 1,
                    )
                  },
                  colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                  ),
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("billing_period_${period.name.lowercase()}"),
                )
              }
            }

            if (selectedPeriod != BillingPeriodFilter.ALL) {
              Text(
                text = bidiLtr(selectedPeriod.rangeLabel()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                BalanceMetricTile(
                  label = strings.billingDeliveredQtyLabel,
                  value = bidiLtr("$periodDeliveredBottles × 19L"),
                  valueColor = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.weight(1f),
                )
                BalanceMetricTile(
                  label = strings.billingChargedAmountLabel,
                  value = bidiLtr(formatPkr(periodChargedAmount)),
                  valueColor = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f),
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                BalanceMetricTile(
                  label = strings.billVerifiedPaid,
                  value = bidiLtr(formatPkr(periodVerifiedPaid)),
                  valueColor = extended.success,
                  modifier = Modifier.weight(1f),
                )
                BalanceMetricTile(
                  label = strings.billRemainingDue,
                  value = bidiLtr(formatPkr(periodRemainingDue)),
                  valueColor = if (periodRemainingDue > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.weight(1f),
                )
              }
            } else {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                BalanceMetricTile(
                  label = strings.paymentsOutstandingShort,
                  value = bidiLtr(formatPkr(summary.outstandingBalance)),
                  valueColor = if (summary.outstandingBalance > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier
                    .weight(1f)
                    .testTag("customer_outstanding_balance"),
                )
                BalanceMetricTile(
                  label = strings.paymentsAdvanceShort,
                  value = bidiLtr(formatPkr(summary.advanceBalance)),
                  valueColor = extended.success,
                  modifier = Modifier
                    .weight(1f)
                    .testTag("customer_advance_balance"),
                )
              }
            }

            if (summary.pendingSubmissionCount > 0) {
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = extended.warningContainer,
              ) {
                Text(
                  text = strings.paymentsPendingVerificationBanner(
                    summary.pendingSubmissionCount,
                    bidiLtr(formatPkr(summary.pendingSubmissionAmount)),
                  ),
                  style = MaterialTheme.typography.labelSmall,
                  color = extended.onWarningContainer,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
              }
            }

            AquaPrimaryButton(
              text = strings.paymentsSubmitDigitalCta,
              onClick = { showSubmitDialog = true },
              isLoading = isSubmitting,
              leadingIcon = Icons.Outlined.Add,
              testTag = "submit_digital_payment_button",
            )
            Text(
              text = strings.paymentsOwnerManagedNote,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Section Tabs
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          CustomerPaymentsTab.entries.forEach { tab ->
            val active = selectedTab == tab
            Surface(
              modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .clickable { onSelectTab(tab) }
                .testTag("payments_tab_${tab.name.lowercase()}"),
              shape = CircleShape,
              color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
              border = if (active) null else BorderStroke(1.dp, extended.subtleBorder),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = strings.paymentsTabLabel(tab),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      when (selectedTab) {
        CustomerPaymentsTab.BILLS -> when (billsState) {
          is UiState.Idle, is UiState.Loading -> item { AquaLoadingView(message = strings.paymentsLoadingBills) }
          is UiState.Error -> item { AquaErrorView(title = strings.paymentsBillsUnavailable, subtitle = billsState.message ?: strings.paymentsBillsLoadError) }
          is UiState.Empty -> item {
            AquaEmptyView(
              title = strings.paymentsNoBillsTitle,
              subtitle = strings.paymentsNoBillsSub,
            )
          }
          is UiState.Success -> {
            if (filteredBills.isEmpty()) {
              item {
                AquaEmptyView(
                  title = strings.paymentsNoBillsTitle,
                  subtitle = strings.billingEmptyForPeriodSub,
                )
              }
            } else {
              items(filteredBills, key = { it.id.ifBlank { "${it.customerId}_${it.billingMonth}" } }) { bill ->
                MonthlyBillCard(bill = bill)
              }
            }
          }
        }

        CustomerPaymentsTab.PAYMENTS -> when (paymentsState) {
          is UiState.Idle, is UiState.Loading -> item { AquaLoadingView(message = strings.paymentsLoadingPayments) }
          is UiState.Error -> item { AquaErrorView(title = strings.paymentsUnavailable, subtitle = paymentsState.message ?: strings.paymentsLoadError) }
          is UiState.Empty -> item {
            AquaEmptyView(
              title = strings.paymentsNoPaymentsTitle,
              subtitle = strings.paymentsNoPaymentsSub,
            )
          }
          is UiState.Success -> {
            if (filteredPayments.isEmpty()) {
              item {
                AquaEmptyView(
                  title = strings.paymentsNoPaymentsTitle,
                  subtitle = strings.billingEmptyForPeriodSub,
                )
              }
            } else {
              items(filteredPayments, key = { it.id.ifBlank { it.referenceId.orEmpty() } }) { payment ->
                PaymentRecordCard(payment = payment)
              }
            }
          }
        }

        CustomerPaymentsTab.DIGITAL -> when (submissionsState) {
          is UiState.Idle, is UiState.Loading -> item { AquaLoadingView(message = strings.paymentsLoadingDigital) }
          is UiState.Error -> item { AquaErrorView(title = strings.paymentsDigitalUnavailable, subtitle = submissionsState.message ?: strings.paymentsDigitalLoadError) }
          is UiState.Empty -> item {
            AquaEmptyView(
              title = strings.paymentsNoDigitalTitle,
              subtitle = strings.paymentsNoDigitalSub,
            )
          }
          is UiState.Success -> {
            if (filteredSubmissions.isEmpty()) {
              item {
                AquaEmptyView(
                  title = strings.paymentsNoDigitalTitle,
                  subtitle = strings.billingEmptyForPeriodSub,
                )
              }
            } else {
              items(filteredSubmissions, key = { it.referenceId.ifBlank { it.id } }) { sub ->
                DigitalSubmissionCard(submission = sub)
              }
            }
          }
        }

        CustomerPaymentsTab.LEDGER -> when (ledgerState) {
          is UiState.Idle, is UiState.Loading -> item { AquaLoadingView(message = strings.paymentsLoadingLedger) }
          is UiState.Error -> item { AquaErrorView(title = strings.paymentsLedgerUnavailable, subtitle = ledgerState.message ?: strings.paymentsLedgerLoadError) }
          is UiState.Empty -> item {
            AquaEmptyView(
              title = strings.paymentsNoLedgerTitle,
              subtitle = strings.paymentsNoLedgerSub,
            )
          }
          is UiState.Success -> {
            if (filteredLedger.isEmpty()) {
              item {
                AquaEmptyView(
                  title = strings.paymentsNoLedgerTitle,
                  subtitle = strings.billingEmptyForPeriodSub,
                )
              }
            } else {
              items(filteredLedger, key = { it.id.ifBlank { it.referenceId.orEmpty() } }) { entry ->
                LedgerEntryCard(entry = entry)
              }
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(12.dp)) }
    }
  }

  if (showSubmitDialog) {
    DigitalPaymentSubmissionDialog(
      customerId = customerId,
      defaultBillingMonth = currentYearMonth(),
      onConfirm = { method, txRef, amount, date, month, proofUri, note, refId ->
        showSubmitDialog = false
        onSubmitDigitalPayment(method, txRef, amount, date, month, proofUri, note, refId)
      },
      onDismiss = { showSubmitDialog = false },
    )
  }
}

@Composable
private fun BalanceMetricTile(
  label: String,
  value: String,
  valueColor: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceVariant,
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = valueColor,
        maxLines = 2,
      )
    }
  }
}

@Composable
private fun MonthlyBillCard(bill: MonthlyBillDoc) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val finalPayable = bill.effectiveFinalPayable
  val remaining = if (bill.remainingAmount > 0.0 || bill.status == "paid") {
    bill.remainingAmount
  } else {
    (finalPayable - bill.paidAmount - bill.advanceAdjusted).coerceAtLeast(0.0)
  }
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("monthly_bill_card_${bill.billingMonth}"),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Outlined.ReceiptLong, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = strings.billMonthTitle(bidiLtr(bill.billingMonth)),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        PaymentStatusChip(statusWire = bill.status)
      }
      BillDetailRow(strings.billDeliveredBottles, bidiLtr("${bill.totalBottles} × 19L"))
      if (bill.appliedRate > 0.0) {
        BillDetailRow(strings.billRatePerBottle, bidiLtr(formatPkr(bill.appliedRate)))
      }
      BillDetailRow(strings.billCurrentMonthCharges, bidiLtr(formatPkr(bill.totalAmount)))
      if (bill.previousOutstandingBalance > 0.0) {
        BillDetailRow(strings.billPreviousBalance, bidiLtr(formatPkr(bill.previousOutstandingBalance)))
      }
      if (bill.adjustmentsAmount != 0.0) {
        BillDetailRow(strings.billAdjustments, bidiLtr(formatPkr(bill.adjustmentsAmount)))
      }
      if (bill.previousOutstandingBalance > 0.0 || bill.adjustmentsAmount != 0.0) {
        BillDetailRow(strings.billFinalPayable, bidiLtr(formatPkr(finalPayable)))
      }
      BillDetailRow(strings.billVerifiedPaid, bidiLtr(formatPkr(bill.paidAmount)))
      if (bill.advanceAdjusted > 0.0) {
        BillDetailRow(strings.billAdvanceAdjusted, bidiLtr(formatPkr(bill.advanceAdjusted)))
      }
      if (!bill.dueDate.isNullOrBlank()) {
        BillDetailRow(strings.billDueDate, bidiLtr(bill.dueDate))
      }
      HorizontalDivider(color = extended.subtleBorder)
      BillDetailRow(strings.billRemainingDue, bidiLtr(formatPkr(remaining)), emphasize = true)
    }
  }
}

@Composable
private fun PaymentRecordCard(payment: PaymentDoc) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Outlined.Payments, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = bidiLtr(formatPkr(payment.amount)),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        PaymentStatusChip(statusWire = payment.status)
      }
      val typeLabel = when (payment.collectionType) {
        "daily_sale" -> strings.paymentTypeDailySale
        "monthly_bill" -> strings.paymentTypeMonthlyBill
        "advance" -> strings.paymentTypeAdvanceCredit
        else -> strings.paymentTypeGeneric
      }
      Text(
        text = "${bidiLtr(payment.method.replaceFirstChar { it.uppercase() })} • $typeLabel",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (!payment.reference.isNullOrBlank()) {
        Text(
          text = "${strings.refPrefix} ${bidiLtr(payment.reference)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = bidiLtr(payment.paymentDate?.takeIf { it.isNotBlank() } ?: formatTimeMillis(payment.createdAt?.toDate()?.time)),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun DigitalSubmissionCard(submission: PaymentSubmissionDoc) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("digital_submission_card_${submission.transactionRef}"),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${bidiLtr(submission.method.replaceFirstChar { it.uppercase() })} • ${bidiLtr(formatPkr(submission.amount))}",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        PaymentStatusChip(statusWire = submission.status)
      }
      Text(
        text = "${strings.tidPrefix} ${bidiLtr(submission.transactionRef)} • ${strings.dateWord}: ${bidiLtr(submission.paymentDate)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (!submission.proofImageUrl.isNullOrBlank()) {
        Text(
          text = strings.proofAttachedLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      if (!submission.rejectionReason.isNullOrBlank()) {
        Text(
          text = "${strings.reasonPrefix} ${submission.rejectionReason}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

@Composable
private fun LedgerEntryCard(entry: LedgerEntryDoc) {
  val extended = AquaFlowThemeTokens.extended
  val isCredit = entry.entryType.lowercase() in setOf("payment", "verified_payment", "credit", "refund", "advance_adjustment") || entry.amount < 0.0
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = entry.entryType.replace("_", " ").replaceFirstChar { it.uppercase() },
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = bidiLtr((if (isCredit) "- " else "+ ") + formatPkr(kotlin.math.abs(entry.amount))),
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = if (isCredit) extended.success else MaterialTheme.colorScheme.error,
        )
      }
      Text(
        text = entry.description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = bidiLtr(formatTimeMillis(entry.createdAt?.toDate()?.time)),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.weight(1f),
        )
        PaymentStatusChip(statusWire = entry.status)
      }
    }
  }
}

@Composable
private fun BillDetailRow(label: String, value: String, emphasize: Boolean = false) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = label,
      style = if (emphasize) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f),
    )
    Text(
      text = value,
      style = if (emphasize) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
      color = if (emphasize) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
    )
  }
}
