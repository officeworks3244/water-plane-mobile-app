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
import com.example.models.AuthNoticeKind
import com.example.models.CustomerFinancialSummary
import com.example.models.CustomerProfileDoc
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
) {
  val extended = AquaFlowThemeTokens.extended
  var showSubmitDialog by rememberSaveable { mutableStateOf(false) }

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
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Payments & Bills",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "View your balances, monthly bills, payments, and digital transfer submissions.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (bannerMessage != null) {
        item {
          AquaNoticeBanner(
            kind = if (isBannerError) AuthNoticeKind.WARNING else AuthNoticeKind.INFO,
            title = if (isBannerError) "Payment Notice" else "Payment Update",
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
                    text = "Account Balance",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = if (customerDoc?.paymentPlan?.lowercase() == "daily") "Daily Plan" else "Monthly Plan",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              if ((customerDoc?.bottleRate ?: 0.0) > 0.0) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                  Text(
                    text = "${formatPkr(customerDoc!!.bottleRate)} / bottle",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              BalanceMetricTile(
                label = "Outstanding",
                value = formatPkr(summary.outstandingBalance),
                valueColor = if (summary.outstandingBalance > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                  .weight(1f)
                  .testTag("customer_outstanding_balance"),
              )
              BalanceMetricTile(
                label = "Advance",
                value = formatPkr(summary.advanceBalance),
                valueColor = extended.success,
                modifier = Modifier
                  .weight(1f)
                  .testTag("customer_advance_balance"),
              )
            }

            if (summary.pendingSubmissionCount > 0) {
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = extended.warningContainer,
              ) {
                Text(
                  text = "${summary.pendingSubmissionCount} payment(s) (${formatPkr(summary.pendingSubmissionAmount)}) pending verification. Balances update once confirmed.",
                  style = MaterialTheme.typography.labelSmall,
                  color = extended.onWarningContainer,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
              }
            }

            AquaPrimaryButton(
              text = "Submit Easypaisa / JazzCash",
              onClick = { showSubmitDialog = true },
              isLoading = isSubmitting,
              leadingIcon = Icons.Outlined.Add,
              testTag = "submit_digital_payment_button",
            )
            Text(
              text = "Rates and verified balances are managed by the plant owner.",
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
                  text = tab.label,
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
          is UiState.Idle, is UiState.Loading -> item { AquaLoadingView(message = "Loading monthly bills...") }
          is UiState.Error -> item { AquaErrorView(title = "Bills Unavailable", subtitle = billsState.message ?: "Unable to load bills.") }
          is UiState.Empty -> item {
            AquaEmptyView(
              title = "No Monthly Bills Yet",
              subtitle = "Your monthly bills will appear here once issued.",
            )
          }
          is UiState.Success -> items(billsState.data, key = { it.id.ifBlank { "${it.customerId}_${it.billingMonth}" } }) { bill ->
            MonthlyBillCard(bill = bill)
          }
        }

        CustomerPaymentsTab.PAYMENTS -> when (paymentsState) {
          is UiState.Idle, is UiState.Loading -> item { AquaLoadingView(message = "Loading payments...") }
          is UiState.Error -> item { AquaErrorView(title = "Payments Unavailable", subtitle = paymentsState.message ?: "Unable to load payments.") }
          is UiState.Empty -> item {
            AquaEmptyView(
              title = "No Verified Payments Yet",
              subtitle = "Cash collections and verified digital payments will appear here.",
            )
          }
          is UiState.Success -> items(paymentsState.data, key = { it.id.ifBlank { it.referenceId.orEmpty() } }) { payment ->
            PaymentRecordCard(payment = payment)
          }
        }

        CustomerPaymentsTab.DIGITAL -> when (submissionsState) {
          is UiState.Idle, is UiState.Loading -> item { AquaLoadingView(message = "Loading digital submissions...") }
          is UiState.Error -> item { AquaErrorView(title = "Submissions Unavailable", subtitle = submissionsState.message ?: "Unable to load submissions.") }
          is UiState.Empty -> item {
            AquaEmptyView(
              title = "No Digital Submissions",
              subtitle = "Submit your Easypaisa or JazzCash transaction details above for owner review.",
            )
          }
          is UiState.Success -> items(submissionsState.data, key = { it.referenceId.ifBlank { it.id } }) { sub ->
            DigitalSubmissionCard(submission = sub)
          }
        }

        CustomerPaymentsTab.LEDGER -> when (ledgerState) {
          is UiState.Idle, is UiState.Loading -> item { AquaLoadingView(message = "Loading ledger...") }
          is UiState.Error -> item { AquaErrorView(title = "Ledger Unavailable", subtitle = ledgerState.message ?: "Unable to load ledger.") }
          is UiState.Empty -> item {
            AquaEmptyView(
              title = "No Ledger Entries Yet",
              subtitle = "Your charges, bills, and verified payments will appear here.",
            )
          }
          is UiState.Success -> items(ledgerState.data, key = { it.id.ifBlank { it.referenceId.orEmpty() } }) { entry ->
            LedgerEntryCard(entry = entry)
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
            text = "Bill ${bill.billingMonth}",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        PaymentStatusChip(statusWire = bill.status)
      }
      BillDetailRow("Delivered Bottles", "${bill.totalBottles} × 19L")
      if (bill.appliedRate > 0.0) {
        BillDetailRow("Rate per Bottle", formatPkr(bill.appliedRate))
      }
      BillDetailRow("Current Month Charges", formatPkr(bill.totalAmount))
      if (bill.previousOutstandingBalance > 0.0) {
        BillDetailRow("Previous Balance", formatPkr(bill.previousOutstandingBalance))
      }
      if (bill.adjustmentsAmount != 0.0) {
        BillDetailRow("Adjustments", formatPkr(bill.adjustmentsAmount))
      }
      if (bill.previousOutstandingBalance > 0.0 || bill.adjustmentsAmount != 0.0) {
        BillDetailRow("Final Payable", formatPkr(finalPayable))
      }
      BillDetailRow("Verified Paid", formatPkr(bill.paidAmount))
      if (bill.advanceAdjusted > 0.0) {
        BillDetailRow("Advance Adjusted", formatPkr(bill.advanceAdjusted))
      }
      if (!bill.dueDate.isNullOrBlank()) {
        BillDetailRow("Due Date", bill.dueDate)
      }
      HorizontalDivider(color = extended.subtleBorder)
      BillDetailRow("Remaining Due", formatPkr(remaining), emphasize = true)
    }
  }
}

@Composable
private fun PaymentRecordCard(payment: PaymentDoc) {
  val extended = AquaFlowThemeTokens.extended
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
            text = formatPkr(payment.amount),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        PaymentStatusChip(statusWire = payment.status)
      }
      val typeLabel = when (payment.collectionType) {
        "daily_sale" -> "Daily Sale"
        "monthly_bill" -> "Monthly Bill"
        "advance" -> "Advance Credit"
        else -> "Payment"
      }
      Text(
        text = "${payment.method.replaceFirstChar { it.uppercase() }} • $typeLabel",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (!payment.reference.isNullOrBlank()) {
        Text(
          text = "Ref: ${payment.reference}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = payment.paymentDate?.takeIf { it.isNotBlank() } ?: formatTimeMillis(payment.createdAt?.toDate()?.time),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun DigitalSubmissionCard(submission: PaymentSubmissionDoc) {
  val extended = AquaFlowThemeTokens.extended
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
          text = "${submission.method.replaceFirstChar { it.uppercase() }} • ${formatPkr(submission.amount)}",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        PaymentStatusChip(statusWire = submission.status)
      }
      Text(
        text = "TID: ${submission.transactionRef} • Date: ${submission.paymentDate}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (!submission.proofImageUrl.isNullOrBlank()) {
        Text(
          text = "Proof attached",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      if (!submission.rejectionReason.isNullOrBlank()) {
        Text(
          text = "Reason: ${submission.rejectionReason}",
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
          text = (if (isCredit) "- " else "+ ") + formatPkr(kotlin.math.abs(entry.amount)),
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
          text = formatTimeMillis(entry.createdAt?.toDate()?.time),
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
