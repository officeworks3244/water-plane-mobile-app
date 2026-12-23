package com.example.ui.screens.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.components.AquaEmptyView
import com.example.localization.LocalAppLanguage
import com.example.localization.formatBidiPkr
import com.example.models.CustomerProfileDoc
import com.example.models.LedgerEntryDoc
import com.example.models.PaymentDoc
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun OwnerLedgerTabContent(
  ledgerEntries: List<LedgerEntryDoc>,
  payments: List<PaymentDoc>,
  customers: List<CustomerProfileDoc>,
  horizontalPadding: Dp,
) {
  val extended = AquaFlowThemeTokens.extended
  val language = LocalAppLanguage.current
  val customerNames = remember(customers) { customers.associate { it.uid to it.fullName.ifBlank { it.email } } }
  var query by rememberSaveable { mutableStateOf("") }
  var typeFilter by rememberSaveable { mutableStateOf("all") }

  val totalDailySales = remember(payments) {
    payments.filter { it.collectionType == "daily_sale" && it.status.equals("verified", true) }.sumOf { it.amount }
  }
  val totalMonthlyBills = remember(payments) {
    payments.filter { it.collectionType == "monthly_bill" && it.status.equals("verified", true) }.sumOf { it.amount }
  }

  val filtered = remember(ledgerEntries, query, typeFilter, customerNames) {
    ledgerEntries.filter { entry ->
      val q = query.trim().lowercase()
      val cname = customerNames[entry.customerId].orEmpty().lowercase()
      val matchesQuery = q.isBlank() ||
        cname.contains(q) ||
        entry.description.lowercase().contains(q) ||
        entry.referenceId.orEmpty().lowercase().contains(q)
      val matchesType = typeFilter == "all" || entry.entryType.equals(typeFilter, true)
      matchesQuery && matchesType
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = horizontalPadding, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, extended.subtleBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        "Financial Ledger (${ledgerEntries.size})",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, extended.subtleBorder), modifier = Modifier.weight(1f)) {
        Column(modifier = Modifier.padding(10.dp)) {
          Text("Daily Bottle Sales", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(formatBidiPkr(totalDailySales, language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = extended.success)
        }
      }
      Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, extended.subtleBorder), modifier = Modifier.weight(1f)) {
        Column(modifier = Modifier.padding(10.dp)) {
          Text("Monthly Bill Payments", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(formatBidiPkr(totalMonthlyBills, language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
      }
    }

    OutlinedTextField(
      value = query,
      onValueChange = { query = it },
      placeholder = { Text("Search customer, description, reference...", color = MaterialTheme.colorScheme.onSurfaceVariant) },
      leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
      singleLine = true,
      colors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
      ),
      modifier = Modifier.fillMaxWidth().testTag("owner_ledger_search_input"),
    )

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      listOf("all" to "All", "verified_payment" to "Verified", "monthly_bill" to "Bills", "daily_sale" to "Daily", "advance_adjustment" to "Advance").forEach { (k, label) ->
        val isSel = typeFilter == k
        FilterChip(
          selected = isSel,
          onClick = { typeFilter = k },
          label = { Text(label, fontWeight = FontWeight.SemiBold) },
          colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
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

    if (filtered.isEmpty()) {
      AquaEmptyView(title = "No Ledger Entries", subtitle = "Ledger transactions appear automatically as bills and verified payments are posted.")
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("owner_ledger_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(filtered, key = { it.id.ifBlank { "${it.customerId}_${it.referenceId}" } }) { entry ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.subtleBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(customerNames[entry.customerId] ?: entry.customerId, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(formatBidiPkr(entry.amount, language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
              }
              Text(entry.description, style = MaterialTheme.typography.bodySmall)
              Text("${entry.entryType} • ${entry.status}${entry.paymentMethod?.let { " • $it" }.orEmpty()}${entry.referenceId?.let { " • Ref: $it" }.orEmpty()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      }
    }
  }
}
