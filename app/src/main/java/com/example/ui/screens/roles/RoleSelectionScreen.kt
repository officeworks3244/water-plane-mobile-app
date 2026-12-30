package com.example.ui.screens.roles

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.DeliveryDining
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
  var logoTapCount by remember { mutableIntStateOf(0) }
  var lastLogoTapMillis by remember { mutableLongStateOf(0L) }
  LaunchedEffect(Unit) { revealed = true }

  val handleBrandLogoTap: () -> Unit = {
    val now = System.currentTimeMillis()
    val nextCount = if (now - lastLogoTapMillis > 3000L) 1 else logoTapCount + 1
    lastLogoTapMillis = now
    if (nextCount >= 7) {
      logoTapCount = 0
      lastLogoTapMillis = 0L
      onRoleSelected(UserRole.OWNER)
    } else {
      logoTapCount = nextCount
    }
  }

  val logoClickModifier = Modifier
    .clickable(
      interactionSource = remember { MutableInteractionSource() },
      indication = null,
      onClick = handleBrandLogoTap,
    )
    .testTag("brand_logo_secret_admin_trigger")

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
            AquaBrandHeaderPill(modifier = logoClickModifier)
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (onBack != null && !isCompact) {
              AquaBrandHeaderPill(modifier = logoClickModifier)
            }
            AquaLanguageSelector(compact = isCompact)
          }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
          border = BorderStroke(1.dp, extended.subtleBorder),
          shadowElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
          ) {
            Text(
              text = strings.roleHeaderEyebrow,
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
              ),
              color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = strings.roleHeaderTitle,
              style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.ExtraBold,
              ),
              color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = strings.roleHeaderSubtitle,
              style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
              ),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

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
            val publicRoles = state.data.filter { it.role != UserRole.OWNER }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
              publicRoles.forEachIndexed { index, item ->
                val (icon, accent, container, tag, displayTitle, displayDescription) = when (item.role) {
                  UserRole.CUSTOMER -> RoleVisual(
                    icon = Icons.Outlined.HomeWork,
                    accent = extended.customerAccent,
                    container = extended.customerContainer,
                    testTag = "role_card_customer",
                    title = "Customer",
                    description = "Place water bottle orders easily and track 1-hour delivery.",
                  )
                  UserRole.RIDER -> RoleVisual(
                    icon = Icons.Outlined.DeliveryDining,
                    accent = extended.riderAccent,
                    container = extended.riderContainer,
                    testTag = "role_card_rider",
                    title = "Rider",
                    description = "View today's deliveries, start duty, and record bottle returns.",
                  )
                  UserRole.OWNER -> return@forEachIndexed
                }

                AnimatedVisibility(
                  visible = revealed,
                  enter = fadeIn(tween(240, delayMillis = index * 55)) +
                    slideInVertically(tween(240, delayMillis = index * 55)) { it / 8 },
                ) {
                  AquaRoleCard(
                    title = displayTitle,
                    badge = localizedString(item.role.badgeRes),
                    description = displayDescription,
                    capabilities = strings.roleCapabilities(item.role),
                    icon = icon,
                    accentColor = accent,
                    accentContainer = container,
                    onClick = {
                      logoTapCount = 0
                      lastLogoTapMillis = 0L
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

        Spacer(modifier = Modifier.height(20.dp))
      }
    }
  }
}

private data class RoleVisual(
  val icon: androidx.compose.ui.graphics.vector.ImageVector,
  val accent: androidx.compose.ui.graphics.Color,
  val container: androidx.compose.ui.graphics.Color,
  val testTag: String,
  val title: String,
  val description: String,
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
