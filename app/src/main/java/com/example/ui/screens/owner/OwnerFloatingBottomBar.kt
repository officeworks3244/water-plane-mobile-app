package com.example.ui.screens.owner

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.components.AquaFloatingBottomBar
import com.example.components.AquaFloatingNavItem
import com.example.localization.LocalAppStrings
import com.example.localization.ownerTabLabel
import com.example.viewmodels.OwnerConsoleTab

/**
 * Floating white-and-blue pill-shaped bottom navigation bar for the Owner & Admin Console.
 * Stays synchronized with the top scrollable chip bar for Customers, Riders, Dashboard (center),
 * Deliveries, and Stock, and clears all active dots when another top-bar tab is selected.
 */
@Composable
fun OwnerFloatingBottomBar(
  selectedTab: OwnerConsoleTab,
  onSelectTab: (OwnerConsoleTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current

  fun navItem(
    tab: OwnerConsoleTab,
    selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
  ): AquaFloatingNavItem {
    val key = tab.name.lowercase()
    return AquaFloatingNavItem(
      label = strings.ownerTabLabel(tab),
      selectedIcon = selectedIcon,
      unselectedIcon = unselectedIcon,
      isSelected = selectedTab == tab,
      onClick = { onSelectTab(tab) },
      testTag = "owner_bottom_nav_$key",
      dotTestTag = "owner_bottom_dot_$key",
    )
  }

  AquaFloatingBottomBar(
    leftItems = listOf(
      navItem(OwnerConsoleTab.CUSTOMERS, Icons.Rounded.Group, Icons.Outlined.Group),
      navItem(OwnerConsoleTab.RIDERS, Icons.Rounded.LocalShipping, Icons.Outlined.LocalShipping),
    ),
    centerItem = navItem(OwnerConsoleTab.DASHBOARD, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    rightItems = listOf(
      navItem(OwnerConsoleTab.ORDERS, Icons.Rounded.ShoppingBag, Icons.Outlined.ShoppingBag),
      navItem(OwnerConsoleTab.MORE, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    ),
    barTestTag = "owner_floating_bottom_bar",
    modifier = modifier,
  )
}
