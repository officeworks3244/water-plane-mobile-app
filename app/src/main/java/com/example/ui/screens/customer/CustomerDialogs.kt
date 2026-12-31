package com.example.ui.screens.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.R
import com.example.components.PrimaryButton
import com.example.components.formatNotificationCategoryLabel
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.localization.localizedString
import com.example.models.CustomerNotification
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun NotificationsDialog(
  notifications: List<CustomerNotification>,
  onDismiss: () -> Unit,
  onMarkRead: (String) -> Unit = {},
  isLoading: Boolean = false,
  errorMessage: String? = null,
  onMarkAllRead: () -> Unit = {},
  onNotificationClick: (CustomerNotification) -> Unit = { item ->
    if (item.isUnread) onMarkRead(item.id)
  },
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current

  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .widthIn(max = 480.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    titleContentColor = MaterialTheme.colorScheme.onSurface,
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = localizedString(R.string.notifications_title),
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          modifier = Modifier.weight(1f),
        )
        if (notifications.any { it.isUnread }) {
          TextButton(
            onClick = onMarkAllRead,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("customer_notifications_mark_all"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DoneAll,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = "Mark all read",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            )
          }
        }
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        when {
          isLoading && notifications.isEmpty() -> {
            Text(
              text = strings.stateLoadingDefault,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.fillMaxWidth(),
              textAlign = TextAlign.Center,
            )
          }
          errorMessage != null && notifications.isEmpty() -> {
            Text(
              text = errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier.fillMaxWidth(),
              textAlign = TextAlign.Center,
            )
          }
          notifications.isEmpty() -> {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("notifications_empty_state"),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = strings.noNotificationsTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = strings.noNotificationsBody,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
          else -> {
            notifications.forEach { item ->
              Surface(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(MaterialTheme.shapes.medium)
                  .clickable { onNotificationClick(item) },
                shape = MaterialTheme.shapes.medium,
                color = if (item.isUnread) {
                  MaterialTheme.colorScheme.primaryContainer
                } else {
                  MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                  width = if (item.isUnread) 1.5.dp else 1.dp,
                  color = if (item.isUnread) MaterialTheme.colorScheme.primary else extended.subtleBorder,
                ),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(12.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  if (item.isUnread) {
                    Box(
                      modifier = Modifier
                        .padding(top = 6.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    if (item.category.isNotBlank()) {
                      Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extended.subtleBorder),
                        modifier = Modifier.padding(bottom = 4.dp),
                      ) {
                        Text(
                          text = formatNotificationCategoryLabel(item.category),
                          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                          color = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                      }
                    }
                    Text(
                      text = item.title,
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                      text = item.body,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (item.timeAgo.isNotBlank()) {
                      Spacer(modifier = Modifier.height(4.dp))
                      Text(
                        text = bidiLtr(item.timeAgo, language),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(
          text = localizedString(R.string.notifications_close),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComplaintDialog(
  selectedCategory: String,
  message: String,
  onCategoryChange: (String) -> Unit,
  onMessageChange: (String) -> Unit,
  onDismiss: () -> Unit,
  onSubmit: () -> Unit,
  isSubmitting: Boolean = false,
  errorMessage: String? = null,
  selectedWaterQuality: String = "",
  selectedBottleCondition: String = "",
  photoUri: String? = null,
  onWaterQualityChange: (String) -> Unit = {},
  onBottleConditionChange: (String) -> Unit = {},
  onPhotoChange: (String?) -> Unit = {},
) {
  val strings = LocalAppStrings.current
  val categories = strings.complaintCategories
  val waterQualityOptions = listOf("Saaf", "Smell", "Kharab")
  val bottleConditionOptions = listOf("Saaf", "Leak", "Tooti", "Gandi")
  val photoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    onPhotoChange(uri?.toString())
  }

  AlertDialog(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .widthIn(max = 480.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    titleContentColor = MaterialTheme.colorScheme.onSurface,
    title = {
      Text(
        text = localizedString(R.string.complaint_sheet_title),
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
      ) {
        Text(
          text = localizedString(R.string.complaint_sheet_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = localizedString(R.string.complaint_category_label),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          categories.forEach { category ->
            val selected = category == selectedCategory
            FilterChip(
              selected = selected,
              enabled = !isSubmitting,
              onClick = { onCategoryChange(category) },
              modifier = Modifier.heightIn(min = 48.dp),
              label = { Text(category, style = MaterialTheme.typography.labelSmall) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
            )
          }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = localizedString(R.string.complaint_message_label),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedTextField(
          value = message,
          enabled = !isSubmitting,
          onValueChange = onMessageChange,
          placeholder = {
            Text(
              text = localizedString(R.string.complaint_message_placeholder),
              style = MaterialTheme.typography.bodySmall,
            )
          },
          minLines = 3,
          maxLines = 5,
          isError = errorMessage != null,
          supportingText = if (errorMessage != null) {
            {
              Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall,
              )
            }
          } else null,
          shape = MaterialTheme.shapes.medium,
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("complaint_message_input"),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = "Water Quality (Optional)",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          waterQualityOptions.forEach { option ->
            val selected = selectedWaterQuality == option
            FilterChip(
              selected = selected,
              enabled = !isSubmitting,
              onClick = { onWaterQualityChange(if (selected) "" else option) },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("complaint_water_quality_${option.lowercase()}"),
              label = { Text(option, style = MaterialTheme.typography.labelSmall) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
            )
          }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = "Bottle Condition (Optional)",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          bottleConditionOptions.forEach { option ->
            val selected = selectedBottleCondition == option
            FilterChip(
              selected = selected,
              enabled = !isSubmitting,
              onClick = { onBottleConditionChange(if (selected) "" else option) },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("complaint_bottle_condition_${option.lowercase()}"),
              label = { Text(option, style = MaterialTheme.typography.labelSmall) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
            )
          }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = "Photo Attachment (Optional)",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (!photoUri.isNullOrBlank()) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(140.dp)
              .clip(RoundedCornerShape(12.dp)),
          ) {
            AsyncImage(
              model = photoUri,
              contentDescription = "Selected complaint photo",
              contentScale = ContentScale.Crop,
              modifier = Modifier.matchParentSize(),
            )
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
            ) {
              IconButton(
                onClick = { onPhotoChange(null) },
                enabled = !isSubmitting,
                modifier = Modifier.testTag("complaint_photo_remove_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Close,
                  contentDescription = "Remove complaint photo",
                )
              }
            }
          }
        } else {
          OutlinedButton(
            onClick = {
              photoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
              )
            },
            enabled = !isSubmitting,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("complaint_add_photo_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.AddPhotoAlternate,
              contentDescription = "Attach photo",
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Add Photo (Max 5 MB)")
          }
        }
      }
    },
    confirmButton = {
      PrimaryButton(
        text = localizedString(R.string.complaint_submit),
        onClick = onSubmit,
        enabled = !isSubmitting && message.trim().isNotEmpty(),
        isLoading = isSubmitting,
        modifier = Modifier.fillMaxWidth(),
        testTag = "complaint_submit_button",
      )
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        enabled = !isSubmitting,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(
          text = localizedString(R.string.complaint_cancel),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
  )
}
