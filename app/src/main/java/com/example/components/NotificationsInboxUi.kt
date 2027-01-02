package com.example.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.firebase.NotificationPermissionState
import com.example.localization.LocalAppStrings
import com.example.models.NotificationDoc
import com.example.models.UiState
import com.example.ui.theme.AquaFlowThemeTokens
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun NotificationPermissionRequestEffect(
  enabled: Boolean = true,
  userId: String = "",
  onPermissionGranted: () -> Unit = {},
) {
  if (!enabled) return
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var showExplanationDialog by remember(userId) { mutableStateOf(false) }
  var openSettingsMode by remember(userId) { mutableStateOf(false) }
  var grantedCallbackDispatched by remember(userId) { mutableStateOf(false) }

  val dispatchGrantedOnce: () -> Unit = {
    if (!grantedCallbackDispatched) {
      grantedCallbackDispatched = true
      onPermissionGranted()
    }
  }

  val launcher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { isGranted ->
    if (isGranted) {
      dispatchGrantedOnce()
    }
  }

  LaunchedEffect(enabled, userId) {
    if (NotificationPermissionState.isPermissionGranted(context)) {
      NotificationPermissionState.markOnboardingCompleted(context, userId)
      dispatchGrantedOnce()
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      if (NotificationPermissionState.shouldShowOnboardingDialog(context, userId)) {
        openSettingsMode = NotificationPermissionState.shouldOpenSettingsDirectly(context)
        showExplanationDialog = true
      }
    }
  }

  // Re-check when returning from App Notification Settings so the token syncs immediately after enabling.
  DisposableEffect(lifecycleOwner, userId) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME && NotificationPermissionState.isPermissionGranted(context)) {
        showExplanationDialog = false
        NotificationPermissionState.markOnboardingCompleted(context, userId)
        dispatchGrantedOnce()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  if (showExplanationDialog) {
    NotificationPermissionExplanationDialog(
      openSettingsDirectly = openSettingsMode,
      onEnableClick = {
        showExplanationDialog = false
        NotificationPermissionState.markOnboardingCompleted(context, userId)
        if (NotificationPermissionState.isPermissionGranted(context)) {
          dispatchGrantedOnce()
        } else if (openSettingsMode) {
          NotificationPermissionState.openAppNotificationSettings(context)
        } else {
          NotificationPermissionState.markSystemPermissionRequested(context)
          launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
      },
      onDismiss = {
        showExplanationDialog = false
        NotificationPermissionState.markOnboardingCompleted(context, userId)
      },
    )
  }
}

@Composable
fun NotificationPermissionExplanationDialog(
  openSettingsDirectly: Boolean = false,
  onEnableClick: () -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val extended = AquaFlowThemeTokens.extended

  AlertDialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp)
      .widthIn(max = 460.dp)
      .testTag("notif_perm_dialog"),
    shape = RoundedCornerShape(24.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    titleContentColor = MaterialTheme.colorScheme.onSurface,
    icon = {
      Surface(
        modifier = Modifier.size(56.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Outlined.NotificationsActive,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp),
          )
        }
      }
    },
    title = {
      Text(
        text = strings.notifPermTitle,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = strings.notifPermSubtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          modifier = Modifier.fillMaxWidth(),
        )
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          border = BorderStroke(1.dp, extended.subtleBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            NotificationBenefitRow(Icons.Outlined.ReceiptLong, strings.notifPermOrdersItem)
            NotificationBenefitRow(Icons.Outlined.LocalShipping, strings.notifPermDeliveryItem)
            NotificationBenefitRow(Icons.Outlined.AccountBalanceWallet, strings.notifPermPaymentItem)
            NotificationBenefitRow(Icons.Outlined.Campaign, strings.notifPermAlertsItem)
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onEnableClick,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("notif_perm_enable_button"),
      ) {
        Text(
          text = if (openSettingsDirectly) strings.notifPermOpenSettingsCta else strings.notifPermEnableCta,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        )
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("notif_perm_not_now_button"),
      ) {
        Text(
          text = strings.notifPermNotNowCta,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
  )
}

@Composable
private fun NotificationBenefitRow(
  icon: ImageVector,
  label: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      modifier = Modifier.size(32.dp),
      shape = CircleShape,
      color = MaterialTheme.colorScheme.primaryContainer,
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
      }
    }
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
fun NotificationDisabledBanner(
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val extended = AquaFlowThemeTokens.extended

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("notif_disabled_banner"),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.primaryContainer,
    border = BorderStroke(1.dp, extended.subtleBorder),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.NotificationsOff,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(22.dp),
      )
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = strings.notifPermDisabledBannerTitle,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = strings.notifPermDisabledBannerSubtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      TextButton(
        onClick = onOpenSettings,
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("notif_disabled_open_settings_button"),
      ) {
        Text(
          text = strings.notifPermOpenSettingsCta,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@Composable
fun NotificationBellButton(
  unreadCount: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  contentDescription: String = "Notifications",
  testTag: String = "notifications_bell_button",
) {
  Box(
    modifier = modifier,
    contentAlignment = Alignment.Center,
  ) {
    IconButton(
      onClick = onClick,
      colors = IconButtonDefaults.iconButtonColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.primary,
      ),
      modifier = Modifier.testTag(testTag),
    ) {
      Icon(
        imageVector = Icons.Outlined.Notifications,
        contentDescription = contentDescription,
        modifier = Modifier.size(22.dp),
      )
    }
    if (unreadCount > 0) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .offset(x = (-3).dp, y = 4.dp)
          .testTag("${testTag}_badge"),
      ) {
        Text(
          text = if (unreadCount > 9) "9+" else unreadCount.toString(),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onError,
          modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
        )
      }
    }
  }
}

@Composable
fun LiveNotificationsDialog(
  notificationsState: UiState<List<NotificationDoc>>,
  onDismiss: () -> Unit,
  onNotificationClick: (NotificationDoc) -> Unit,
  onMarkAllRead: () -> Unit,
  title: String = "Notifications",
  emptySubtitle: String = "Order updates, urgent requests, complaints, and payment alerts appear here.",
  testTagPrefix: String = "live_notifications",
) {
  val extended = AquaFlowThemeTokens.extended
  val itemsList = (notificationsState as? UiState.Success)?.data.orEmpty()
  val unreadCount = itemsList.count { !it.readFlag }
  val dateFormatter = SimpleDateFormat("MMM dd, hh:mm a", Locale.US)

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
          text = title,
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          modifier = Modifier.weight(1f),
        )
        if (unreadCount > 0) {
          TextButton(
            onClick = onMarkAllRead,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("${testTagPrefix}_mark_all_button"),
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
      val dialogContext = LocalContext.current
      val isPermissionMissing = !NotificationPermissionState.isPermissionGranted(dialogContext)
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (isPermissionMissing) {
          NotificationDisabledBanner(
            onOpenSettings = {
              NotificationPermissionState.openAppNotificationSettings(dialogContext)
            },
          )
        }
        when {
          notificationsState is UiState.Loading && itemsList.isEmpty() -> {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(modifier = Modifier.size(28.dp))
            }
          }
          notificationsState is UiState.Error && itemsList.isEmpty() -> {
            Text(
              text = notificationsState.message ?: "Unable to load notifications.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
              textAlign = TextAlign.Center,
            )
          }
          itemsList.isEmpty() -> {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp)
                .testTag("${testTagPrefix}_empty"),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.NotificationsNone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp),
              )
              Text(
                text = "No Notifications Yet",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
              )
              Text(
                text = emptySubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
          else -> {
            LazyColumn(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp)
                .testTag("${testTagPrefix}_list"),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
            items(itemsList, key = { it.id.ifBlank { "${it.title}_${it.createdAt}" } }) { item ->
              val isUnread = !item.readFlag
              val categoryLabel = formatNotificationCategoryLabel(item.category)
              val formattedDate = item.createdAt?.toDate()?.let { dateFormatter.format(it) }.orEmpty()

              Surface(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(MaterialTheme.shapes.medium)
                  .clickable { onNotificationClick(item) }
                  .testTag("${testTagPrefix}_item_${item.id}"),
                shape = MaterialTheme.shapes.medium,
                color = if (isUnread) {
                  MaterialTheme.colorScheme.primaryContainer
                } else {
                  MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(
                  width = if (isUnread) 1.5.dp else 1.dp,
                  color = if (isUnread) MaterialTheme.colorScheme.primary else extended.subtleBorder,
                ),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(12.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  if (isUnread) {
                    Box(
                      modifier = Modifier
                        .padding(top = 6.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                  }
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extended.subtleBorder),
                      ) {
                        Text(
                          text = categoryLabel,
                          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                          color = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                      }
                      if (formattedDate.isNotEmpty()) {
                        Text(
                          text = formattedDate,
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.weight(1f),
                          textAlign = TextAlign.End,
                        )
                      }
                    }
                    Text(
                      text = item.title,
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = item.body,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("${testTagPrefix}_close_button"),
      ) {
        Text(
          text = "Close",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    },
  )
}

fun formatNotificationCategoryLabel(rawCategory: String?): String =
  when (rawCategory?.lowercase()?.trim()) {
    "complaints" -> "Complaint"
    "urgent_requests", "urgent" -> "Urgent Water"
    "orders" -> "Order"
    "deliveries" -> "Delivery"
    "payments", "billing" -> "Payment"
    "reminders" -> "Reminder"
    "cash_collections" -> "Collection"
    "handover" -> "Handover"
    "stock", "inventory" -> "Stock"
    "announcements", "announcement" -> "Announcement"
    "customers", "account" -> "Account"
    "riders" -> "Rider"
    else -> "Alert"
  }
