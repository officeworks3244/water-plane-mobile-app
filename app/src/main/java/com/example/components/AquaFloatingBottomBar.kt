package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AquaFlowThemeTokens

@Immutable
data class AquaFloatingNavItem(
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val isSelected: Boolean,
  val onClick: () -> Unit,
  val testTag: String,
  val dotTestTag: String,
)

/**
 * Shared AquaFlow white-and-blue floating pill-shaped bottom navigation bar.
 * Supports an optional raised circular blue center button (when [centerItem] is provided,
 * paired symmetrically with [leftItems] and [rightItems]), or an even multi-item pill row
 * (when [centerItem] is null, combining [leftItems] + [rightItems]).
 */
@Composable
fun AquaFloatingBottomBar(
  leftItems: List<AquaFloatingNavItem>,
  rightItems: List<AquaFloatingNavItem>,
  centerItem: AquaFloatingNavItem? = null,
  barTestTag: String,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val pillBackground = MaterialTheme.colorScheme.surface
  val pillBorder = extended.subtleBorder
  val activeIconTint = MaterialTheme.colorScheme.primary
  val inactiveIconTint = MaterialTheme.colorScheme.onSurfaceVariant
  val activeDotColor = MaterialTheme.colorScheme.primary
  val centerButtonBg = MaterialTheme.colorScheme.primary
  val centerButtonIconTint = Color.White

  val hasCenterButton = centerItem != null
  val containerHeight = if (hasCenterButton) 76.dp else 62.dp

  Box(
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
      .padding(horizontal = 16.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 560.dp)
        .height(containerHeight)
        .testTag(barTestTag),
    ) {
      if (centerItem != null) {
        // Subtle white center dome so the pill silhouette gently swells around the raised button
        Surface(
          modifier = Modifier
            .size(64.dp)
            .align(Alignment.TopCenter)
            .offset(y = 2.dp),
          shape = CircleShape,
          color = pillBackground,
          border = BorderStroke(1.dp, pillBorder),
          shadowElevation = 6.dp,
        ) {}
      }

      // Main white floating pill container
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .height(58.dp)
          .align(Alignment.BottomCenter),
        shape = CircleShape,
        color = pillBackground,
        border = BorderStroke(1.dp, pillBorder),
        shadowElevation = 10.dp,
      ) {
        Row(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          leftItems.forEach { item ->
            AquaFloatingBottomNavSlot(
              item = item,
              activeTint = activeIconTint,
              inactiveTint = inactiveIconTint,
              dotColor = activeDotColor,
              modifier = Modifier.weight(1f),
            )
          }
          if (centerItem != null) {
            Spacer(modifier = Modifier.width(68.dp))
          }
          rightItems.forEach { item ->
            AquaFloatingBottomNavSlot(
              item = item,
              activeTint = activeIconTint,
              inactiveTint = inactiveIconTint,
              dotColor = activeDotColor,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      if (centerItem != null) {
        // Seamless white halo masking the pill top hairline under the raised center button
        Box(
          modifier = Modifier
            .size(62.dp)
            .align(Alignment.TopCenter)
            .offset(y = 3.dp)
            .clip(CircleShape)
            .background(pillBackground),
        )

        val centerBorder = if (centerItem.isSelected) {
          MaterialTheme.colorScheme.primaryContainer
        } else {
          Color.White
        }

        // Raised blue circular center button + blue active dot underneath
        Column(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .offset(y = 6.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Surface(
            onClick = centerItem.onClick,
            modifier = Modifier
              .size(50.dp)
              .semantics { selected = centerItem.isSelected }
              .testTag(centerItem.testTag),
            shape = CircleShape,
            color = centerButtonBg,
            border = BorderStroke(if (centerItem.isSelected) 2.5.dp else 1.5.dp, centerBorder),
            shadowElevation = if (centerItem.isSelected) 8.dp else 5.dp,
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = if (centerItem.isSelected) centerItem.selectedIcon else centerItem.unselectedIcon,
                contentDescription = centerItem.label,
                tint = centerButtonIconTint,
                modifier = Modifier.size(24.dp),
              )
            }
          }
          Spacer(modifier = Modifier.height(5.dp))
          if (centerItem.isSelected) {
            Box(
              modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(activeDotColor)
                .testTag(centerItem.dotTestTag),
            )
          } else {
            Spacer(modifier = Modifier.size(5.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun AquaFloatingBottomNavSlot(
  item: AquaFloatingNavItem,
  activeTint: Color,
  inactiveTint: Color,
  dotColor: Color,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .heightIn(min = 48.dp)
      .fillMaxHeight()
      .clip(RoundedCornerShape(20.dp))
      .clickable(role = Role.Tab, onClick = item.onClick)
      .semantics { selected = item.isSelected }
      .testTag(item.testTag),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = if (item.isSelected) item.selectedIcon else item.unselectedIcon,
        contentDescription = item.label,
        tint = if (item.isSelected) activeTint else inactiveTint,
        modifier = Modifier.size(23.dp),
      )
      Spacer(modifier = Modifier.height(4.dp))
      if (item.isSelected) {
        Box(
          modifier = Modifier
            .size(5.dp)
            .clip(CircleShape)
            .background(dotColor)
            .testTag(item.dotTestTag),
        )
      } else {
        Spacer(modifier = Modifier.size(5.dp))
      }
    }
  }
}
