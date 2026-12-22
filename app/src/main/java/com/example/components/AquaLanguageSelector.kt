package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.localization.AppLanguage
import com.example.localization.LocalAppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.LocalOnLanguageChange

/**
 * Compact Blue + White language selector supporting English, اردو, and Roman Urdu.
 * Enforces a >= 48.dp interactive touch target while keeping a sleek header pill visual.
 */
@Composable
fun AquaLanguageSelector(
  modifier: Modifier = Modifier,
  lightOnDark: Boolean = false,
  compact: Boolean = false,
) {
  val currentLanguage = LocalAppLanguage.current
  val strings = LocalAppStrings.current
  val onLanguageChange = LocalOnLanguageChange.current
  var expanded by remember { mutableStateOf(false) }

  val pillBg = if (lightOnDark) {
    MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
  } else {
    MaterialTheme.colorScheme.surface
  }
  val pillContent = MaterialTheme.colorScheme.primary
  val pillBorder = if (lightOnDark) {
    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.45f)
  } else {
    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
  }

  Box(
    modifier = modifier.wrapContentSizeAligned(),
    contentAlignment = Alignment.CenterEnd,
  ) {
    Box(
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .clickable(
          role = Role.Button,
          onClickLabel = strings.languageSelectorCd,
        ) { expanded = true }
        .semantics { contentDescription = strings.languageSelectorCd }
        .testTag("language_selector_button"),
      contentAlignment = Alignment.Center,
    ) {
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = pillBg,
        contentColor = pillContent,
        border = BorderStroke(1.dp, pillBorder),
        shadowElevation = if (lightOnDark) 4.dp else 1.dp,
      ) {
        Row(
          modifier = Modifier.padding(
            horizontal = if (compact) 8.dp else 10.dp,
            vertical = 6.dp,
          ),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Language,
            contentDescription = null,
            tint = pillContent,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = currentLanguage.shortBadge,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = pillContent,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
          )
          Icon(
            imageVector = Icons.Outlined.ExpandMore,
            contentDescription = null,
            tint = pillContent,
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }

    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
      modifier = Modifier.background(MaterialTheme.colorScheme.surface),
    ) {
      AppLanguage.entries.forEach { language ->
        val isSelected = language == currentLanguage
        val optionLabel = when (language) {
          AppLanguage.ENGLISH -> strings.languageOptionEnglish
          AppLanguage.URDU -> strings.languageOptionUrdu
          AppLanguage.ROMAN_URDU -> strings.languageOptionRomanUrdu
        }
        val optionTag = when (language) {
          AppLanguage.ENGLISH -> "language_option_en"
          AppLanguage.URDU -> "language_option_ur"
          AppLanguage.ROMAN_URDU -> "language_option_roman_ur"
        }

        DropdownMenuItem(
          modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .background(
              if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
              else Color.Transparent,
            )
            .testTag(optionTag),
          text = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = optionLabel,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                  } else {
                    MaterialTheme.colorScheme.onSurface
                  },
                  maxLines = 1,
                )
              }
              if (isSelected) {
                Spacer(modifier = Modifier.width(12.dp))
                Icon(
                  imageVector = Icons.Outlined.Check,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          },
          onClick = {
            expanded = false
            onLanguageChange(language)
          },
        )
      }
    }
  }
}

private fun Modifier.wrapContentSizeAligned(): Modifier = this
