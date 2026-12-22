package com.example.ui.screens.roles

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.components.AquaAppBackground
import com.example.components.AquaBackButton
import com.example.components.AquaBackdropVariant
import com.example.components.AquaBrandHeaderPill
import com.example.components.AquaEmptyView
import com.example.components.AquaErrorView
import com.example.components.AquaLanguageSelector
import com.example.components.AquaLoadingView
import com.example.components.AquaRoleCard
import com.example.components.adaptiveHorizontalPadding
import com.example.localization.LocalAppStrings
import com.example.localization.localizedString
import com.example.localization.roleCapabilities
import com.example.models.UiState
import com.example.models.UserRole
import com.example.ui.theme.AquaFlowTheme
import com.example.ui.theme.AquaFlowThemeTokens
import com.example.viewmodels.RoleSelectionViewModel

@Composable
fun RoleSelectionScreen(
  onBack: (() -> Unit)? = null,
  onRoleSelected: (UserRole) -> Unit,
  modifier: Modifier = Modifier,
  viewModel: RoleSelectionViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current

  var revealed by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { revealed = true }

  AquaAppBackground(
    variant = AquaBackdropVariant.LIGHT,
    modifier = modifier,
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
      val isCompact = maxWidth < 360.dp
      val horizontalPadding = adaptiveHorizontalPadding(maxWidth, compact = 16.dp, standard = 24.dp, expanded = 32.dp)

      Column(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 640.dp)
          .align(Alignment.TopCenter)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = horizontalPadding, vertical = 14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (onBack != null) {
            AquaBackButton(
              onClick = onBack,
              containerColor = MaterialTheme.colorScheme.surface,
              testTag = "role_back_button",
            )
          } else {
            AquaBrandHeaderPill()
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (onBack != null && !isCompact) {
              AquaBrandHeaderPill()
            }
            AquaLanguageSelector(compact = isCompact)
          }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
          text = strings.roleHeaderEyebrow,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.secondary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = strings.roleHeaderTitle,
          style = MaterialTheme.typography.headlineLarge,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = strings.roleHeaderSubtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(24.dp))

        when (val state = uiState.rolesState) {
          UiState.Idle, UiState.Loading -> AquaLoadingView()
          UiState.Empty -> AquaEmptyView(
            actionLabel = strings.stateRetry,
            onAction = viewModel::loadRoles,
          )
          is UiState.Error -> AquaErrorView(
            onRetry = viewModel::loadRoles,
          )
          is UiState.Success -> {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
              state.data.forEachIndexed { index, item ->
                val (icon, accent, container, tag) = when (item.role) {
                  UserRole.CUSTOMER -> RoleVisual(
                    icon = Icons.Outlined.HomeWork,
                    accent = extended.customerAccent,
                    container = extended.customerContainer,
                    testTag = "role_card_customer",
                  )
                  UserRole.RIDER -> RoleVisual(
                    icon = Icons.Outlined.DeliveryDining,
                    accent = extended.riderAccent,
                    container = extended.riderContainer,
                    testTag = "role_card_rider",
                  )
                  UserRole.OWNER -> RoleVisual(
                    icon = Icons.Outlined.AdminPanelSettings,
                    accent = extended.ownerAccent,
                    container = extended.ownerContainer,
                    testTag = "role_card_owner",
                  )
                }

                AnimatedVisibility(
                  visible = revealed,
                  enter = fadeIn(tween(240, delayMillis = index * 55)) +
                    slideInVertically(tween(240, delayMillis = index * 55)) { it / 8 },
                ) {
                  AquaRoleCard(
                    title = localizedString(item.role.titleRes),
                    badge = localizedString(item.role.badgeRes),
                    description = localizedString(item.role.descriptionRes),
                    capabilities = strings.roleCapabilities(item.role),
                    icon = icon,
                    accentColor = accent,
                    accentContainer = container,
                    onClick = {
                      viewModel.onRoleHighlighted(item.role)
                      onRoleSelected(item.role)
                    },
                    testTag = tag,
                  )
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = strings.roleFooterNote,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Spacer(modifier = Modifier.height(12.dp))
      }
    }
  }
}

private data class RoleVisual(
  val icon: androidx.compose.ui.graphics.vector.ImageVector,
  val accent: androidx.compose.ui.graphics.Color,
  val container: androidx.compose.ui.graphics.Color,
  val testTag: String,
)

@Preview(showBackground = true)
@Composable
private fun RoleSelectionPreview() {
  AquaFlowTheme {
    RoleSelectionScreen(
      onBack = {},
      onRoleSelected = {},
    )
  }
}
