package com.example.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.bidiLtr
import com.example.localization.timeSlotLabel
import com.example.models.DeliveryTimeSlot
import com.example.models.PaymentPlan
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun CustomerPageHeader(
  eyebrow: String?,
  title: String,
  subtitle: String,
  onBack: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
  showLanguageSelector: Boolean = true,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (onBack != null) {
        AquaBackButton(
          onClick = onBack,
          containerColor = MaterialTheme.colorScheme.surface,
          contentColor = MaterialTheme.colorScheme.onSurface,
        )
      }
      if (!eyebrow.isNullOrBlank()) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.weight(1f, fill = false),
        ) {
          Text(
            text = eyebrow,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
          )
        }
      }
      Spacer(modifier = Modifier.weight(1f))
      if (showLanguageSelector) {
        AquaLanguageSelector(compact = true)
      }
    }
    Spacer(modifier = Modifier.height(12.dp))
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(16.dp),
      color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
      border = BorderStroke(1.dp, AquaFlowThemeTokens.extended.subtleBorder),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 12.dp),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun SectionCard(
  title: String,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  content: @Composable () -> Unit,
) {
  val extended = AquaFlowThemeTokens.extended
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
    shadowElevation = 1.dp,
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (icon != null) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
        }
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      Spacer(modifier = Modifier.height(14.dp))
      content()
    }
  }
}

@Composable
fun ReadOnlyAccountRow(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(MaterialTheme.colorScheme.surfaceContainerLow)
      .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Icon(
      imageVector = Icons.Outlined.Lock,
      contentDescription = strings.cdLockedField,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(16.dp),
    )
  }
}

@Composable
fun DeliveryPlanSelector(
  selectedPlan: PaymentPlan,
  onSelectPlan: (PaymentPlan) -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    listOf(
      Triple(
        PaymentPlan.DAILY,
        strings.prefsPlanDailyTitle,
        strings.prefsPlanDailyDesc,
      ),
      Triple(
        PaymentPlan.MONTHLY,
        strings.prefsPlanMonthlyTitle,
        strings.prefsPlanMonthlyDesc,
      ),
    ).forEach { (plan, title, description) ->
      val selected = selectedPlan == plan
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clip(MaterialTheme.shapes.medium)
          .clickable { onSelectPlan(plan) }
          .testTag("plan_option_${plan.name.lowercase()}"),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
          width = if (selected) 1.5.dp else 1.dp,
          color = if (selected) MaterialTheme.colorScheme.primary else extended.subtleBorder,
        ),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = title,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = description,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
fun DeliveryTimeSlotSelector(
  selectedSlot: DeliveryTimeSlot,
  onSelectSlot: (DeliveryTimeSlot) -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  val language = LocalAppLanguage.current
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    DeliveryTimeSlot.entries.forEach { slot ->
      val selected = selectedSlot == slot
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clip(MaterialTheme.shapes.medium)
          .clickable { onSelectSlot(slot) }
          .testTag("slot_option_${slot.name.lowercase()}"),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
          width = if (selected) 1.5.dp else 1.dp,
          color = if (selected) MaterialTheme.colorScheme.primary else extended.subtleBorder,
        ),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = strings.timeSlotLabel(slot),
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = bidiLtr(slot.windowHint, language),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (selected) {
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
fun DailyBottleQuantityPicker(
  quantityText: String,
  onQuantityTextChange: (String) -> Unit,
  errorText: String?,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val current = quantityText.toIntOrNull()?.coerceIn(1, 200) ?: 1
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      IconButton(
        onClick = {
          val next = (current - 1).coerceAtLeast(1)
          onQuantityTextChange(next.toString())
        },
        colors = IconButtonDefaults.iconButtonColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.primary,
        ),
        modifier = Modifier.testTag("qty_decrease_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Remove,
          contentDescription = strings.cdDecreaseQty,
        )
      }

      Box(modifier = Modifier.weight(1f)) {
        AquaTextField(
          label = strings.prefsQtyLabel,
          value = quantityText,
          onValueChange = { raw ->
            if (raw.length <= 3 && raw.all { it.isDigit() }) {
              onQuantityTextChange(raw)
            }
          },
          placeholder = strings.prefsQtyPlaceholder,
          errorText = errorText,
          keyboardType = KeyboardType.Number,
          testTag = "prefs_qty_input",
        )
      }

      IconButton(
        onClick = {
          val next = (current + 1).coerceAtMost(200)
          onQuantityTextChange(next.toString())
        },
        colors = IconButtonDefaults.iconButtonColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.primary,
        ),
        modifier = Modifier.testTag("qty_increase_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Add,
          contentDescription = strings.cdIncreaseQty,
        )
      }
    }
  }
}

@Composable
fun ProfileStatusBanner(
  message: String,
  isError: Boolean,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = AquaFlowThemeTokens.extended
  val strings = LocalAppStrings.current
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("profile_status_banner"),
    shape = MaterialTheme.shapes.medium,
    color = if (isError) MaterialTheme.colorScheme.errorContainer else extended.successContainer,
    border = BorderStroke(
      1.dp,
      if (isError) MaterialTheme.colorScheme.error.copy(alpha = 0.25f) else extended.success.copy(alpha = 0.28f),
    ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.CheckCircle,
        contentDescription = null,
        tint = if (isError) MaterialTheme.colorScheme.error else extended.success,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
        color = if (isError) MaterialTheme.colorScheme.onErrorContainer else extended.onSuccessContainer,
        modifier = Modifier.weight(1f),
      )
      Text(
        text = strings.notificationsClose,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = if (isError) MaterialTheme.colorScheme.error else extended.success,
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .clickable(onClick = onDismiss)
          .padding(horizontal = 8.dp, vertical = 6.dp),
      )
    }
  }
}
