package com.example.ui.screens.rider

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.components.RiderKpiTile
import com.example.components.adaptiveHorizontalPadding
import com.example.models.AuthNoticeKind
import com.example.models.RiderDeliveryItem
import com.example.models.RiderStockSummary
import com.example.models.UiState
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun RiderStockTab(
  deliveriesState: UiState<List<RiderDeliveryItem>>,
  stockSummary: RiderStockSummary,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended

  BoxWithConstraints(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 12.dp, standard = 16.dp, expanded = 24.dp)
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 640.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = horizontalPadding, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "Bottle Stock",
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = if (stockSummary.loadedFromDutyStart) {
            "Daily reconciliation anchored to your recorded duty-start loaded stock. Remaining stock never goes below zero."
          } else {
            "Calculated from assigned deliveries and bottle exchange transactions. Enter loaded stock when starting duty to anchor reconciliation."
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      when (deliveriesState) {
        is UiState.Idle, is UiState.Loading -> AquaLoadingView(message = "Calculating route stock...")
        is UiState.Error -> AquaErrorView(
          title = "Stock Unavailable",
          subtitle = deliveriesState.message ?: "Unable to read assigned deliveries.",
        )
        is UiState.Empty -> AquaEmptyView(
          title = "No Stock Loaded",
          subtitle = "Assigned orders will automatically appear here as your daily vehicle load.",
        )
        is UiState.Success -> {
          val deliveredRatio = if (stockSummary.fullBottlesLoaded > 0L) {
            (stockSummary.fullBottlesDelivered.toFloat() / stockSummary.fullBottlesLoaded.toFloat()).coerceIn(0f, 1f)
          } else {
            0f
          }

          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .testTag("rider_stock_summary_card"),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.subtleBorder),
            shadowElevation = 2.dp,
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Remaining Full Bottles",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "${stockSummary.remainingFullBottles}",
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("stock_remaining_value"),
                  )
                }
                Surface(
                  shape = CircleShape,
                  color = if (stockSummary.isReconciled) extended.successContainer else extended.warningContainer,
                  modifier = Modifier.testTag("stock_reconciliation_badge"),
                ) {
                  Text(
                    text = if (stockSummary.isReconciled) "Reconciled" else "Check Stock",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (stockSummary.isReconciled) extended.onSuccessContainer else extended.onWarningContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  )
                }
              }
              Text(
                text = "${stockSummary.fullBottlesDelivered} / ${stockSummary.fullBottlesLoaded} delivered" +
                  if (stockSummary.loadedFromDutyStart) " (duty-start load)" else "",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              LinearProgressIndicator(
                progress = { deliveredRatio },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(10.dp)
                  .clip(MaterialTheme.shapes.small),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.primaryContainer,
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            RiderKpiTile(
              label = "Full Loaded",
              value = stockSummary.fullBottlesLoaded.toString(),
              accentColor = MaterialTheme.colorScheme.primary,
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier
                .weight(1f)
                .testTag("stock_loaded_tile"),
            )
            RiderKpiTile(
              label = "Full Delivered",
              value = stockSummary.fullBottlesDelivered.toString(),
              accentColor = extended.success,
              containerColor = extended.successContainer,
              modifier = Modifier
                .weight(1f)
                .testTag("stock_delivered_tile"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            RiderKpiTile(
              label = "Returned / Failed",
              value = stockSummary.fullBottlesReturned.toString(),
              accentColor = MaterialTheme.colorScheme.error,
              containerColor = MaterialTheme.colorScheme.errorContainer,
              modifier = Modifier
                .weight(1f)
                .testTag("stock_returned_tile"),
            )
            RiderKpiTile(
              label = "Empties Collected",
              value = stockSummary.emptyBottlesCollected.toString(),
              accentColor = MaterialTheme.colorScheme.secondary,
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              modifier = Modifier
                .weight(1f)
                .testTag("stock_empties_tile"),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            RiderKpiTile(
              label = "Extra Full Issued",
              value = stockSummary.extraFullBottlesIssued.toString(),
              accentColor = extended.warning,
              containerColor = extended.warningContainer,
              modifier = Modifier
                .weight(1f)
                .testTag("stock_extra_full_tile"),
            )
            RiderKpiTile(
              label = "Extra Empties Returned",
              value = stockSummary.extraEmptyBottlesReturned.toString(),
              accentColor = extended.success,
              containerColor = extended.successContainer,
              modifier = Modifier
                .weight(1f)
                .testTag("stock_extra_empties_tile"),
            )
          }

          AquaNoticeBanner(
            kind = AuthNoticeKind.INFO,
            title = "Reconciliation Check",
            message = "Loaded (${stockSummary.fullBottlesLoaded}) = Delivered (${stockSummary.fullBottlesDelivered}) + Returned/Failed (${stockSummary.fullBottlesReturned}) + Remaining (${stockSummary.remainingFullBottles}) plus extra full bottles issued.",
            testTag = "stock_reconciliation_notice",
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}
