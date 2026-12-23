package com.example.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.localization.LocalAppStrings
import com.example.localization.customerTabLabel
import com.example.models.CustomerTab
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun CustomTopBar(
  greeting: String,
  customerName: String,
  hasUnreadNotifications: Boolean,
  onNotificationClick: () -> Unit,
  onProfileClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current

  Surface(
    modifier = modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.surface,
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val isCompact = maxWidth < 360.dp
      Column {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(
              horizontal = if (isCompact) 12.dp else 16.dp,
              vertical = if (isCompact) 8.dp else 12.dp,
            ),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 6.dp),
        ) {
          if (!isCompact) {
            AquaBrandMark(
              containerSize = 44.dp,
              iconSize = 24.dp,
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              iconColor = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(6.dp))
          }

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = greeting,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = customerName,
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Box(contentAlignment = Alignment.Center) {
            IconButton(
              onClick = onNotificationClick,
              colors = IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
              ),
              modifier = Modifier.testTag("dashboard_notifications_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Notifications,
                contentDescription = strings.cdNotifications,
                modifier = Modifier.size(22.dp),
              )
            }
            if (hasUnreadNotifications) {
              Box(
                modifier = Modifier
                  .align(Alignment.TopEnd)
                  .offset(x = (-9).dp, y = 9.dp)
                  .size(9.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.error),
              )
            }
          }

          IconButton(
            onClick = onProfileClick,
            colors = IconButtonDefaults.iconButtonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier.testTag("dashboard_profile_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Person,
              contentDescription = strings.cdProfile,
              modifier = Modifier.size(22.dp),
            )
          }

          AquaLanguageSelector(compact = true)
        }
        HorizontalDivider(color = extended.subtleBorder, thickness = 1.dp)
      }
    }
  }
}

@Composable
fun CustomBottomNavigation(
  selectedTab: CustomerTab,
  onTabSelected: (CustomerTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current

  fun navItem(tab: CustomerTab): AquaFloatingNavItem {
    val visuals = tabVisuals(tab)
    val key = tab.name.lowercase()
    return AquaFloatingNavItem(
      label = strings.customerTabLabel(tab),
      selectedIcon = visuals.selectedIcon,
      unselectedIcon = visuals.unselectedIcon,
      isSelected = tab == selectedTab,
      onClick = { onTabSelected(tab) },
      testTag = "bottom_nav_$key",
      dotTestTag = "bottom_dot_$key",
    )
  }

  AquaFloatingBottomBar(
    leftItems = listOf(
      navItem(CustomerTab.ORDERS),
      navItem(CustomerTab.PAYMENTS),
    ),
    centerItem = navItem(CustomerTab.HOME),
    rightItems = listOf(
      navItem(CustomerTab.HISTORY),
      navItem(CustomerTab.PROFILE),
    ),
    barTestTag = "customer_floating_bottom_bar",
    modifier = modifier,
  )
}

private data class TabVisuals(
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

private fun tabVisuals(tab: CustomerTab): TabVisuals = when (tab) {
  CustomerTab.HOME -> TabVisuals(Icons.Rounded.Home, Icons.Outlined.Home)
  CustomerTab.ORDERS -> TabVisuals(Icons.Rounded.LocalDrink, Icons.Outlined.LocalDrink)
  CustomerTab.PAYMENTS -> TabVisuals(Icons.Rounded.Payments, Icons.Outlined.Payments)
  CustomerTab.HISTORY -> TabVisuals(Icons.Rounded.History, Icons.Outlined.History)
  CustomerTab.PROFILE -> TabVisuals(Icons.Rounded.Person, Icons.Outlined.Person)
}

@Composable
fun SectionHeaderRow(
  title: String,
  modifier: Modifier = Modifier,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
      color = MaterialTheme.colorScheme.onBackground,
      modifier = Modifier.weight(1f),
    )
    if (actionLabel != null && onAction != null) {
      androidx.compose.material3.TextButton(
        onClick = onAction,
      ) {
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}
