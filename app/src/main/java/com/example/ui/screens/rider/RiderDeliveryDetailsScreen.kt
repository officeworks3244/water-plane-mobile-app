package com.example.ui.screens.rider

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notes
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.components.AquaAppBackground
import com.example.components.AquaBackButton
import com.example.components.AquaBackdropVariant
import com.example.components.AquaLanguageSelector
import com.example.components.AquaNoticeBanner
import com.example.components.AquaPrimaryButton
import com.example.components.AquaSecondaryButton
import com.example.components.BottleExchangeActionDialog
import com.example.components.BottleExchangeActionMode
import com.example.components.CompleteDeliveryDialog
import com.example.components.FailedDeliveryReasonDialog
import com.example.components.RiderCashCollectionDialog
import com.example.components.RiderDeliveryStatusBadge
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.localization.displayTimeSlot
import com.example.localization.riderDeliveryStatusLabel
import com.example.models.AuthNoticeKind
import com.example.models.CashCollectionType
import com.example.models.CustomerBottleBalanceView
import com.example.models.FailedDeliveryReason
import com.example.models.RiderDeliveryItem
import com.example.models.RiderDeliveryStatus
import com.example.models.formatTimeMillis
import com.example.ui.theme.AquaFlowThemeTokens

import com.example.components.DeliveryCompletedSuccessModal
import com.example.components.DeliveryCompletionSummary
import com.example.models.formatPkr

@Composable
fun RiderDeliveryDetailsScreen(
  item: RiderDeliveryItem,
  isUpdating: Boolean,
  bannerMessage: String?,
  isBannerError: Boolean,
  onDismissBanner: () -> Unit,
  onMarkOutForDelivery: () -> Unit,
  onCompleteDelivery: (actualDelivered: Long, emptiesCollected: Long, note: String, photoUri: String?, isPartialMode: Boolean, cashReceived: Boolean, amountReceived: Double) -> Unit,
  onMarkFailed: (reason: FailedDeliveryReason, otherNote: String) -> Unit,
  onRecordExtraFullBottles: (quantity: Long, note: String, referenceId: String) -> Unit,
  onRecordEmptyReturn: (quantity: Long, note: String, referenceId: String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
  customerBottleBalance: CustomerBottleBalanceView? = null,
  isRecordingExchange: Boolean = false,
  isRecordingCash: Boolean = false,
  onRecordCashCollection: ((
    collectionType: CashCollectionType,
    cashReceived: Boolean,
    amountReceived: Double,
    paymentDate: String,
    note: String,
    referenceId: String,
  ) -> Unit)? = null,
  onRecordPaymentWithMethod: ((
    collectionType: CashCollectionType,
    paymentMethod: String,
    transactionRef: String,
    cashReceived: Boolean,
    amountReceived: Double,
    paymentDate: String,
    note: String,
    referenceId: String,
  ) -> Unit)? = null,
  completedDeliverySummary: DeliveryCompletionSummary? = null,
  onDismissCompletionModal: () -> Unit = {},
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  var showOutForDeliveryConfirm by rememberSaveable { mutableStateOf(false) }
  var showCompleteDialog by rememberSaveable { mutableStateOf(false) }
  var completeDialogPartialMode by rememberSaveable { mutableStateOf(false) }
  var showFailedDialog by rememberSaveable { mutableStateOf(false) }
  var showCashDialog by rememberSaveable { mutableStateOf(false) }
  var exchangeDialogMode by rememberSaveable { mutableStateOf<BottleExchangeActionMode?>(null) }

  BackHandler(onBack = onBack)

  val exchange = item.exchangeSummary
  val pendingEmpties = customerBottleBalance?.netPendingEmptyBottles ?: exchange.extraFullBottlesGiven
  val shortCodeDisplay = bidiLtr("#${item.shortCode}", language)

  AquaAppBackground(
    variant = AquaBackdropVariant.LIGHT,
    modifier = modifier,
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .imePadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      val isCompact = maxWidth < 380.dp
      val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 12.dp, standard = 16.dp, expanded = 24.dp)

      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 640.dp),
      ) {
        // Top bar
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            AquaBackButton(onClick = onBack, testTag = "rider_details_back_button")
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = strings.riderDeliveryHeaderTitle(item.shortCode),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = item.customerLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (!isCompact) {
              RiderDeliveryStatusBadge(
                status = item.status,
                modifier = Modifier.testTag("rider_details_status_badge"),
              )
            }
            AquaLanguageSelector(compact = true)
          }
          if (isCompact) {
            RiderDeliveryStatusBadge(
              status = item.status,
              modifier = Modifier
                .padding(start = 52.dp)
                .testTag("rider_details_status_badge"),
            )
          }
        }

        Column(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = horizontalPadding, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        if (bannerMessage != null) {
          AquaNoticeBanner(
            kind = if (isBannerError) AuthNoticeKind.WARNING else AuthNoticeKind.INFO,
            title = if (isBannerError) strings.ownerActionNeededTitle else strings.ownerUpdatedTitle,
            message = bannerMessage,
            onDismiss = onDismissBanner,
            testTag = "rider_details_banner",
          )
        }

        // Stop information card — strictly NO customer phone, email, bottle rate, or financial balance
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, extended.subtleBorder),
          shadowElevation = 1.dp,
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = strings.riderStopInfoTitle,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            DetailInfoRow(Icons.Outlined.LocationOn, strings.riderAddressLabel, item.deliveryAddress)
            DetailInfoRow(Icons.Outlined.LocalShipping, strings.riderAreaLabel, item.area)
            if (item.landmark.isNotBlank()) {
              DetailInfoRow(Icons.Outlined.Place, strings.riderLandmarkLabel, item.landmark)
            }
            if (item.hasValidCoordinates) {
              com.example.components.CoordinatesBadgeRow(
                latitude = item.deliveryLatitude!!,
                longitude = item.deliveryLongitude!!,
                label = item.customerLabel,
                addressHint = item.deliveryAddress,
              )
            }
            if (item.deliveryDate.isNotBlank()) {
              DetailInfoRow(Icons.Outlined.CalendarToday, strings.riderDeliveryDateLabel, bidiLtr(item.deliveryDate, language))
            }
            DetailInfoRow(
              Icons.Outlined.WaterDrop,
              strings.riderRequestedQtyLabel,
              strings.bottles19LCount(item.requestedQuantity),
            )
            if (item.customerNote.isNotBlank()) {
              DetailInfoRow(Icons.Outlined.Notes, strings.riderCustomerNoteLabel, item.customerNote)
            }
            if (!item.previousIssueNote.isNullOrBlank()) {
              DetailInfoRow(Icons.Outlined.ErrorOutline, strings.riderPreviousNoteLabel, item.previousIssueNote)
            }
            if (item.deliveryNote.isNotBlank()) {
              DetailInfoRow(Icons.Outlined.Notes, strings.riderDeliveryNoteLabel, item.deliveryNote)
            }
            if (!item.failedReason.isNullOrBlank()) {
              val failureText = if (!item.failedOtherNote.isNullOrBlank()) {
                "${item.failedReason} — ${item.failedOtherNote}"
              } else {
                item.failedReason
              }
              DetailInfoRow(Icons.Outlined.ErrorOutline, strings.riderFailedReasonLabel, failureText)
            }
            if (!item.deliveryPhotoUrl.isNullOrBlank()) {
              DetailInfoRow(
                Icons.Outlined.Image,
                strings.riderDeliveryPhotoLabel,
                strings.riderPhotoAttached,
              )
            }
            if (item.deliveredAtMillis != null) {
              DetailInfoRow(
                Icons.Outlined.CheckCircle,
                strings.riderDeliveredAtLabel,
                bidiLtr(formatTimeMillis(item.deliveredAtMillis), language),
              )
            }
            HorizontalDivider(color = extended.subtleBorder)
            Text(
              text = strings.riderLastUpdatedLine(formatTimeMillis(item.updatedAtMillis)),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Bottle exchange summary card for this delivery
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
              text = strings.riderThisDeliveryExchangeTitle,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              ExchangeStatPill(
                label = strings.riderStatDelivered,
                value = bidiLtr(item.bottlesDelivered.toString(), language),
                modifier = Modifier.weight(1f),
              )
              ExchangeStatPill(
                label = strings.riderStatEmpties,
                value = bidiLtr(item.emptiesCollected.toString(), language),
                modifier = Modifier.weight(1f),
              )
              ExchangeStatPill(
                label = if (exchange.previousEmptiesRecovered > 0L) strings.riderStatRecovered else strings.riderStatExtraFull,
                value = bidiLtr(
                  if (exchange.previousEmptiesRecovered > 0L) {
                    exchange.previousEmptiesRecovered.toString()
                  } else {
                    item.extraFullBottles.toString()
                  },
                  language,
                ),
                modifier = Modifier.weight(1f),
              )
            }
            Text(
              text = strings.riderExchangeRuleNote,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Customer-wise Bottle Balance card (zero financial data!)
        if (customerBottleBalance != null) {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .testTag("customer_bottle_balance_card"),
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
                text = strings.riderCustomerBottleBalanceTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                ExchangeStatPill(
                  label = strings.riderStatTotalFull,
                  value = bidiLtr(customerBottleBalance.totalFullDelivered.toString(), language),
                  modifier = Modifier.weight(1f),
                )
                ExchangeStatPill(
                  label = strings.riderStatEmpties,
                  value = bidiLtr(customerBottleBalance.totalEmptiesAtDelivery.toString(), language),
                  modifier = Modifier.weight(1f),
                )
                ExchangeStatPill(
                  label = strings.riderStatPending,
                  value = bidiLtr(customerBottleBalance.netPendingEmptyBottles.toString(), language),
                  modifier = Modifier.weight(1f),
                )
              }
              Text(
                text = strings.riderBalanceSummaryFooter(
                  extraFull = customerBottleBalance.extraFullBottlesIssued,
                  laterReturns = customerBottleBalance.laterEmptyReturns,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        // Read-only Payment Collection Summary card (populated by Admin on assignment; Riders cannot edit rate)
        if (item.hasPaymentSnapshot) {
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .testTag("rider_payment_summary_card"),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
            shadowElevation = 1.dp,
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = strings.riderPaymentSummaryTitle,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                item.paymentStatus?.takeIf { it.isNotBlank() }?.let { status ->
                  Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (status.equals("paid", true) || status.equals("verified", true)) {
                      extended.successContainer
                    } else {
                      extended.warningContainer
                    },
                  ) {
                    Text(
                      text = status.replace("_", " ").replaceFirstChar { it.uppercase() },
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = if (status.equals("paid", true) || status.equals("verified", true)) {
                        extended.onSuccessContainer
                      } else {
                        extended.onWarningContainer
                      },
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                  }
                }
              }
              PaymentSummaryRow(strings.riderCustomerLabel, item.customerLabel)
              PaymentSummaryRow(strings.riderRequestedQtyLabel, strings.bottles19LCount(item.requestedQuantity))
              PaymentSummaryRow(strings.riderStatDelivered, strings.bottles19LCount(item.bottlesDelivered))
              if (item.appliedBottleRate > 0.0) {
                PaymentSummaryRow(strings.billRatePerBottle, bidiLtr(formatPkr(item.appliedBottleRate), language))
                PaymentSummaryRow(strings.currentDeliveryAmountLabel, bidiLtr(formatPkr(item.currentDeliveryAmount), language))
              }
              PaymentSummaryRow(strings.billPreviousBalance, bidiLtr(formatPkr(item.previousOutstandingBalance), language))
              PaymentSummaryRow(strings.totalPayableLabel, bidiLtr(formatPkr(item.totalPayableAmount), language))
              PaymentSummaryRow(strings.alreadyPaidLabel, bidiLtr(formatPkr(item.alreadyPaidAmount), language))
              item.paymentMethod?.takeIf { it.isNotBlank() }?.let { method ->
                val methodLabel = when (method.lowercase()) {
                  "monthly_bill" -> strings.paymentTypeMonthlyBill
                  "easypaisa" -> "Easypaisa"
                  "jazzcash" -> "JazzCash"
                  else -> strings.paymentMethodCash
                }
                PaymentSummaryRow(strings.paymentMethodLabel, methodLabel)
              }
              HorizontalDivider(color = extended.subtleBorder)
              PaymentSummaryRow(
                label = strings.billRemainingDue,
                value = bidiLtr(formatPkr(item.remainingPayableAmount), language),
                emphasize = true,
              )
            }
          }
        }

        // Actions section
        if (!item.status.isTerminal) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = strings.riderDeliveryActionsTitle,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onBackground,
            )

            if (item.status == RiderDeliveryStatus.SCHEDULED) {
              AquaPrimaryButton(
                text = strings.riderMarkOutForDeliveryCta,
                onClick = { showOutForDeliveryConfirm = true },
                isLoading = isUpdating,
                leadingIcon = Icons.Outlined.LocalShipping,
                testTag = "rider_mark_out_for_delivery_button",
              )
            }

            AquaPrimaryButton(
              text = strings.riderMarkDeliveredCta,
              onClick = {
                completeDialogPartialMode = false
                showCompleteDialog = true
              },
              isLoading = isUpdating,
              containerColor = extended.success,
              leadingIcon = Icons.Outlined.CheckCircle,
              testTag = "rider_mark_delivered_button",
            )

            if (item.requestedQuantity > 1L) {
              AquaSecondaryButton(
                text = strings.riderMarkPartialCta,
                onClick = {
                  completeDialogPartialMode = true
                  showCompleteDialog = true
                },
                enabled = !isUpdating,
                leadingIcon = Icons.Outlined.WaterDrop,
                testTag = "rider_mark_partial_button",
              )
            }

            AquaSecondaryButton(
              text = strings.riderMarkFailedCta,
              onClick = { showFailedDialog = true },
              enabled = !isUpdating,
              leadingIcon = Icons.Outlined.ErrorOutline,
              testTag = "rider_mark_failed_button",
            )
          }
        } else {
          AquaNoticeBanner(
            kind = AuthNoticeKind.INFO,
            title = strings.riderDeliveryCompletedBannerTitle(strings.riderDeliveryStatusLabel(item.status)),
            message = strings.riderDeliveryCompletedBannerBody,
            testTag = "rider_terminal_notice",
          )
        }

        // Idempotent Bottle Exchange Actions
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          AquaSecondaryButton(
            text = strings.riderIssueExtraFullCta,
            onClick = { exchangeDialogMode = BottleExchangeActionMode.EXTRA_FULL },
            enabled = !isUpdating && !isRecordingExchange,
            leadingIcon = Icons.Outlined.AddCircleOutline,
            testTag = "rider_issue_extra_full_button",
          )
          AquaSecondaryButton(
            text = strings.riderRecordEmptyReturnCta,
            onClick = { exchangeDialogMode = BottleExchangeActionMode.EMPTY_RETURN },
            enabled = !isUpdating && !isRecordingExchange,
            leadingIcon = Icons.Outlined.Replay,
            testTag = "rider_record_empty_return_button",
          )
          if (onRecordCashCollection != null) {
            AquaSecondaryButton(
              text = strings.riderRecordCashCta,
              onClick = { showCashDialog = true },
              enabled = !isUpdating && !isRecordingExchange && !isRecordingCash,
              leadingIcon = Icons.Outlined.Payments,
              testTag = "rider_record_cash_button",
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
      }
      }
    }
  }

  if (showOutForDeliveryConfirm) {
    AlertDialog(
      onDismissRequest = { showOutForDeliveryConfirm = false },
      properties = DialogProperties(usePlatformDefaultWidth = false),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 480.dp),
      containerColor = MaterialTheme.colorScheme.surface,
      title = {
        Text(
          text = strings.riderStartDeliveryDialogTitle,
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
      },
      text = {
        Text(
          text = strings.riderStartDeliveryDialogBody(shortCodeDisplay),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            showOutForDeliveryConfirm = false
            onMarkOutForDelivery()
          },
          modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("rider_confirm_out_for_delivery_dialog_button"),
        ) {
          Text(strings.confirmCta, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showOutForDeliveryConfirm = false },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(strings.cancelCta)
        }
      },
    )
  }

  if (showCompleteDialog) {
    CompleteDeliveryDialog(
      requestedQuantity = item.requestedQuantity,
      isPartialMode = completeDialogPartialMode,
      collectCashAtCompletion = !item.paymentMethod.equals("monthly_bill", ignoreCase = true) &&
        item.appliedBottleRate > 0.0 &&
        !item.paymentStatus.equals("paid", ignoreCase = true),
      bottleRateForCollection = item.appliedBottleRate,
      onConfirm = { del, emp, note, photoUri ->
        showCompleteDialog = false
        onCompleteDelivery(del, emp, note, photoUri, completeDialogPartialMode, false, 0.0)
      },
      onConfirmWithCash = { del, emp, note, photoUri, cashReceived, amountReceived ->
        showCompleteDialog = false
        onCompleteDelivery(del, emp, note, photoUri, completeDialogPartialMode, cashReceived, amountReceived)
      },
      onDismiss = { showCompleteDialog = false },
    )
  }

  if (showFailedDialog) {
    FailedDeliveryReasonDialog(
      onConfirm = { reason, otherNote ->
        showFailedDialog = false
        onMarkFailed(reason, otherNote)
      },
      onDismiss = { showFailedDialog = false },
    )
  }

  exchangeDialogMode?.let { mode ->
    BottleExchangeActionDialog(
      mode = mode,
      customerId = item.customerId,
      customerLabel = item.customerLabel,
      deliveryId = item.deliveryId,
      pendingEmpties = pendingEmpties,
      onConfirm = { qty, note, refId ->
        exchangeDialogMode = null
        when (mode) {
          BottleExchangeActionMode.EXTRA_FULL -> onRecordExtraFullBottles(qty, note, refId)
          BottleExchangeActionMode.EMPTY_RETURN -> onRecordEmptyReturn(qty, note, refId)
        }
      },
      onDismiss = { exchangeDialogMode = null },
    )
  }

  if (showCashDialog && (onRecordCashCollection != null || onRecordPaymentWithMethod != null)) {
    RiderCashCollectionDialog(
      deliveryId = item.deliveryId,
      customerLabel = item.customerLabel,
      suggestedAmount = item.remainingPayableAmount,
      onConfirm = { type, received, amount, date, note, refId ->
        showCashDialog = false
        onRecordCashCollection?.invoke(type, received, amount, date, note, refId)
      },
      onConfirmWithMethod = if (onRecordPaymentWithMethod != null) {
        { type, method, txRef, received, amount, date, note, refId ->
          showCashDialog = false
          onRecordPaymentWithMethod(type, method, txRef, received, amount, date, note, refId)
        }
      } else null,
      onDismiss = { showCashDialog = false },
    )
  }

  completedDeliverySummary?.let { summary ->
    DeliveryCompletedSuccessModal(
      summary = summary,
      onDismiss = onDismissCompletionModal,
    )
  }
}

@Composable
private fun PaymentSummaryRow(
  label: String,
  value: String,
  emphasize: Boolean = false,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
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

@Composable
private fun DetailInfoRow(
  icon: ImageVector,
  label: String,
  value: String,
) {
  Row(verticalAlignment = Alignment.Top) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier
        .padding(top = 2.dp)
        .size(18.dp),
    )
    Spacer(modifier = Modifier.width(10.dp))
    Column {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun ExchangeStatPill(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceVariant,
  ) {
    Column(
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

