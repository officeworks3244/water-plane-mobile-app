package com.example.ui.screens.customer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.components.AquaAppBackground
import com.example.components.AquaBackdropVariant
import com.example.components.AquaEmptyView
import com.example.components.AquaErrorView
import com.example.components.AquaLoadingView
import com.example.components.CustomerPageHeader
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.localization.localizedString
import com.example.models.CustomerNotification
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun CustomerNotificationsScreen(
  notifications: List<CustomerNotification>,
  isLoading: Boolean,
  errorMessage: String?,
  onBack: () -> Unit,
  onMarkRead: (String) -> Unit,
  onMarkAllRead: () -> Unit,
  onNotificationClick: (CustomerNotification) -> Unit,
  onRetry: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val extended = AquaFlowThemeTokens.extended
  val unreadCount = notifications.count { it.isUnread }

  BackHandler { onBack() }

  AquaAppBackground(
    variant = AquaBackdropVariant.LIGHT,
    modifier = modifier.testTag("customer_notifications_screen"),
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .imePadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 14.dp, standard = 20.dp, expanded = 28.dp)

      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 680.dp)
          .padding(horizontal = horizontalPadding, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        CustomerPageHeader(
          eyebrow = strings.appName,
          title = localizedString(R.string.notifications_title),
          subtitle = strings.notificationsSubtitle,
          onBack = onBack,
        )

        val notifContext = androidx.compose.ui.platform.LocalContext.current
        val notificationsDisabled = !com.example.firebase.NotificationPermissionState.isPermissionGranted(notifContext)
        val hasListState = !(isLoading && notifications.isEmpty()) &&
          !(errorMessage != null && notifications.isEmpty()) &&
          notifications.isNotEmpty()
        if (notificationsDisabled && !hasListState) {
          com.example.components.NotificationDisabledBanner(
            onOpenSettings = {
              com.example.firebase.NotificationPermissionState.openAppNotificationSettings(notifContext)
            },
          )
        }

        if (!isLoading && errorMessage == null && notifications.isNotEmpty()) {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extended.subtleBorder),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Surface(
                shape = CircleShape,
                color = if (unreadCount > 0) {
                  MaterialTheme.colorScheme.primaryContainer
                } else {
                  MaterialTheme.colorScheme.surfaceContainerHigh
                },
              ) {
                Text(
                  text = strings.notificationsUnreadCount(unreadCount),
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = if (unreadCount > 0) {
                    MaterialTheme.colorScheme.primary
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
                  modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("notifications_unread_count"),
                )
              }

              if (unreadCount > 0) {
                TextButton(
                  onClick = onMarkAllRead,
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("notifications_mark_all_read_button"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.DoneAll,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text = strings.notificationsMarkAllRead,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
        }

        when {
          isLoading && notifications.isEmpty() -> {
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
              AquaLoadingView(showLanguageSelector = false)
            }
          }
          errorMessage != null && notifications.isEmpty() -> {
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
              AquaErrorView(
                title = strings.notificationsErrorTitle,
                subtitle = errorMessage.ifBlank { strings.notificationsLoadError },
                onRetry = onRetry,
                showLanguageSelector = false,
              )
            }
          }
          notifications.isEmpty() -> {
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
              AquaEmptyView(
                title = strings.noNotificationsTitle,
                subtitle = strings.noNotificationsBody,
                actionLabel = strings.cdBack,
                onAction = onBack,
              )
            }
          }
          else -> {
            LazyColumn(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("customer_notifications_list"),
              contentPadding = PaddingValues(bottom = 24.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              if (notificationsDisabled) {
                item(key = "notif_disabled_banner") {
                  com.example.components.NotificationDisabledBanner(
                    onOpenSettings = {
                      com.example.firebase.NotificationPermissionState.openAppNotificationSettings(notifContext)
                    },
                  )
                }
              }
              items(notifications, key = { it.id }) { item ->
                CustomerNotificationRowCard(
                  item = item,
                  onClick = { onNotificationClick(item) },
                  onMarkRead = { onMarkRead(item.id) },
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CustomerNotificationRowCard(
  item: CustomerNotification,
  onClick: () -> Unit,
  onMarkRead: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  val extended = AquaFlowThemeTokens.extended
  val primary = MaterialTheme.colorScheme.primary

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .clickable(onClick = onClick)
      .testTag("customer_notification_item_${item.id}"),
    shape = RoundedCornerShape(16.dp),
    color = if (item.isUnread) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
      MaterialTheme.colorScheme.surface
    },
    border = BorderStroke(
      width = if (item.isUnread) 1.5.dp else 1.dp,
      color = if (item.isUnread) primary.copy(alpha = 0.45f) else extended.subtleBorder,
    ),
    shadowElevation = if (item.isUnread) 1.dp else 0.dp,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(CircleShape)
          .background(
            if (item.isUnread) primary else MaterialTheme.colorScheme.surfaceContainerHigh,
          ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (item.isUnread) Icons.Outlined.Notifications else Icons.Outlined.NotificationsNone,
          contentDescription = null,
          tint = if (item.isUnread) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall.copy(
              fontWeight = if (item.isUnread) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
          if (item.isUnread) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
              modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(primary),
            )
          }
        }

        Text(
          text = item.body,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(2.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = if (item.timeAgo.isNotBlank()) bidiLtr(item.timeAgo, language) else "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (item.isUnread) {
            TextButton(
              onClick = onMarkRead,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("customer_notification_mark_read_${item.id}"),
            ) {
              Text(
                text = strings.notificationsMarkRead,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = primary,
              )
            }
          }
        }
      }
    }
  }
}
