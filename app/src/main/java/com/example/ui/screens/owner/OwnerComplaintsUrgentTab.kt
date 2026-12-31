package com.example.ui.screens.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.components.AquaEmptyView
import com.example.models.ComplaintDoc
import com.example.models.CustomerProfileDoc
import com.example.models.RiderProfileDoc
import com.example.models.UrgentRequestDoc
import com.example.ui.theme.AquaFlowThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OwnerComplaintsUrgentTabContent(
  complaints: List<ComplaintDoc>,
  urgentRequests: List<UrgentRequestDoc>,
  customers: List<CustomerProfileDoc>,
  riders: List<RiderProfileDoc>,
  isProcessing: Boolean,
  horizontalPadding: Dp,
  onResolveComplaint: (id: String, status: String, note: String) -> Unit,
  onAssignUrgent: (UrgentRequestDoc, RiderProfileDoc) -> Unit,
  onUpdateUrgentStatus: (id: String, status: String) -> Unit,
  highlightedItemId: String? = null,
) {
  val extended = AquaFlowThemeTokens.extended
  val customerMap = remember(customers) { customers.associateBy { it.uid } }
  val customerNames = remember(customers) { customers.associate { it.uid to it.fullName.ifBlank { it.email } } }
  val riderNames = remember(riders) { riders.associate { it.uid to it.fullName.ifBlank { it.email } } }
  var resolveTarget by remember { mutableStateOf<ComplaintDoc?>(null) }
  var assignUrgentTarget by remember { mutableStateOf<UrgentRequestDoc?>(null) }
  var previewPhotoUrl by remember { mutableStateOf<String?>(null) }
  val listState = rememberLazyListState()

  LaunchedEffect(highlightedItemId, urgentRequests, complaints) {
    val target = highlightedItemId?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
    val urgIdx = urgentRequests.indexOfFirst { it.id == target }
    if (urgIdx >= 0) {
      listState.animateScrollToItem(1 + urgIdx)
      return@LaunchedEffect
    }
    val cmpIdx = complaints.indexOfFirst { it.id == target }
    if (cmpIdx >= 0) {
      val urgentSectionItems = 1 + if (urgentRequests.isEmpty()) 1 else urgentRequests.size
      listState.animateScrollToItem(urgentSectionItems + 1 + cmpIdx)
    }
  }

  LazyColumn(
    state = listState,
    modifier = Modifier
      .fillMaxSize()
      .testTag("owner_complaints_urgent_list"),
    contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item(key = "urgent_header") {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        shadowElevation = 1.dp,
      ) {
        Text(
          text = "Urgent Water Requests (${urgentRequests.size})",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }
    }

    if (urgentRequests.isEmpty()) {
      item(key = "urgent_empty") {
        AquaEmptyView(title = "No Urgent Requests", subtitle = "Customer urgent bottle requests will appear here.")
      }
    } else {
      items(urgentRequests, key = { "urg_${it.id}" }) { req ->
        val assigned = req.riderId?.let { riderNames[it] } ?: "Unassigned"
        val custDoc = customerMap[req.customerId]
        val isHighlighted = !highlightedItemId.isNullOrBlank() && req.id == highlightedItemId
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (isHighlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
          border = BorderStroke(
            width = if (isHighlighted) 2.dp else 1.dp,
            color = if (isHighlighted) MaterialTheme.colorScheme.primary else extended.subtleBorder,
          ),
          shadowElevation = 1.dp,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("owner_urgent_card_${req.id}"),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
              Text("${customerNames[req.customerId] ?: req.customerId} • ${req.bottleQuantity} bottle(s)", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
              Text(req.status.replace('_', ' ').replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            val addrLine = listOfNotNull(custDoc?.area?.takeIf { it.isNotBlank() }, custDoc?.address?.takeIf { it.isNotBlank() }).joinToString(" • ")
            if (addrLine.isNotEmpty()) Text("Location: $addrLine", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!req.reason.isNullOrBlank()) Text("Reason: ${req.reason}", style = MaterialTheme.typography.bodySmall)
            Text("Assigned Rider: $assigned", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (req.status == "pending" || req.status == "accepted") {
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                TextButton(onClick = { assignUrgentTarget = req }, enabled = !isProcessing, modifier = Modifier.heightIn(min = 48.dp)) { Text("Assign Rider") }
                TextButton(onClick = { onUpdateUrgentStatus(req.id, "fulfilled") }, enabled = !isProcessing, modifier = Modifier.heightIn(min = 48.dp)) { Text("Fulfilled") }
                TextButton(onClick = { onUpdateUrgentStatus(req.id, "rejected") }, enabled = !isProcessing, modifier = Modifier.heightIn(min = 48.dp)) { Text("Reject") }
              }
            }
          }
        }
      }
    }

    item(key = "complaints_header") {
      Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extended.subtleBorder),
        shadowElevation = 1.dp,
      ) {
        Text(
          text = "Customer Complaints (${complaints.size})",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
      }
    }

    if (complaints.isEmpty()) {
      item(key = "complaints_empty") {
        AquaEmptyView(title = "No Complaints", subtitle = "Customer complaints including water quality and bottle condition appear here.")
      }
    } else {
      items(complaints, key = { "cmp_${it.id}" }) { cmp ->
        val isOpen = cmp.status == "open" || cmp.status == "in_review"
        val isHighlighted = !highlightedItemId.isNullOrBlank() && cmp.id == highlightedItemId
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (isHighlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
          border = BorderStroke(
            width = if (isHighlighted) 2.dp else 1.dp,
            color = if (isHighlighted) MaterialTheme.colorScheme.primary else extended.subtleBorder,
          ),
          shadowElevation = 1.dp,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("owner_complaint_card_${cmp.id}"),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
              Text("${customerNames[cmp.customerId] ?: cmp.customerId} • ${cmp.category}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
              Text(cmp.status.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall, color = if (isOpen) MaterialTheme.colorScheme.error else extended.success)
            }
            if (!cmp.waterQuality.isNullOrBlank() || !cmp.bottleCondition.isNullOrBlank()) {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                cmp.waterQuality?.takeIf { it.isNotBlank() }?.let { quality ->
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                  ) {
                    Text(
                      text = "Water: $quality",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                  }
                }
                cmp.bottleCondition?.takeIf { it.isNotBlank() }?.let { condition ->
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                  ) {
                    Text(
                      text = "Bottle: $condition",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onTertiaryContainer,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                  }
                }
              }
            }
            Text(cmp.message, style = MaterialTheme.typography.bodySmall)
            cmp.photoUrl?.takeIf { it.startsWith("https://") }?.let { url ->
              AsyncImage(
                model = url,
                contentDescription = "Complaint attachment photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(140.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable { previewPhotoUrl = url }
                  .testTag("owner_complaint_photo_${cmp.id}"),
              )
            }
            if (!cmp.resolutionNote.isNullOrBlank()) {
              Text("Resolution: ${cmp.resolutionNote}", style = MaterialTheme.typography.labelSmall, color = extended.success)
            }
            if (isOpen) {
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
              ) {
                TextButton(onClick = { resolveTarget = cmp }, enabled = !isProcessing, modifier = Modifier.heightIn(min = 48.dp)) { Text("Resolve") }
              }
            }
          }
        }
      }
    }
  }

  resolveTarget?.let { cmp ->
    var note by rememberSaveable { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { resolveTarget = null },
      properties = DialogProperties(usePlatformDefaultWidth = false),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 480.dp),
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Resolve Complaint", fontWeight = FontWeight.Bold) },
      text = {
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Resolution Note") },
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            resolveTarget = null
            onResolveComplaint(cmp.id, "resolved", note.ifBlank { "Resolved by plant owner." })
          },
          modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Mark Resolved", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { resolveTarget = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } },
    )
  }

  previewPhotoUrl?.let { url ->
    AlertDialog(
      onDismissRequest = { previewPhotoUrl = null },
      properties = DialogProperties(usePlatformDefaultWidth = false),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .widthIn(max = 520.dp),
      containerColor = MaterialTheme.colorScheme.surface,
      title = { Text("Complaint Photo", fontWeight = FontWeight.Bold) },
      text = {
        AsyncImage(
          model = url,
          contentDescription = "Full complaint photo",
          contentScale = ContentScale.Fit,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 180.dp, max = 420.dp)
            .clip(RoundedCornerShape(12.dp)),
        )
      },
      confirmButton = {
        TextButton(onClick = { previewPhotoUrl = null }, modifier = Modifier.heightIn(min = 48.dp)) {
          Text("Close", fontWeight = FontWeight.Bold)
        }
      },
    )
  }

  assignUrgentTarget?.let { req ->
    AssignRiderDialog(
      title = "Assign Urgent Request (${req.bottleQuantity} bottles)",
      riders = riders.filter { it.accountStatus.equals("active", true) },
      onDismiss = { assignUrgentTarget = null },
      onSelect = { rider ->
        assignUrgentTarget = null
        onAssignUrgent(req, rider)
      },
    )
  }
}
