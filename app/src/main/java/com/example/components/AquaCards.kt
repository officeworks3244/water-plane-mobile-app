package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.localization.localizedString
import com.example.models.AuthNoticeKind
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
fun AquaBrandMark(
  modifier: Modifier = Modifier,
  containerSize: Dp = 56.dp,
  iconSize: Dp = 30.dp,
  containerColor: Color = Color.White,
  iconColor: Color = Color.Unspecified,
) {
  val extended = AquaFlowThemeTokens.extended
  Surface(
    modifier = modifier.size(containerSize),
    shape = RoundedCornerShape(containerSize * 0.28f),
    color = Color.White,
    border = BorderStroke(1.dp, extended.subtleBorder),
    shadowElevation = 1.dp,
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.padding((containerSize - iconSize).coerceAtLeast(6.dp) * 0.22f),
    ) {
      Image(
        painter = painterResource(id = R.drawable.ic_brand_mark),
        contentDescription = localizedString(R.string.cd_brand_logo),
        contentScale = ContentScale.Fit,
        modifier = Modifier.size((containerSize * 0.8f).coerceAtLeast(iconSize)),
      )
    }
  }
}

@Composable
fun AquaBrandHeaderPill(
  modifier: Modifier = Modifier,
  lightOnDark: Boolean = false,
) {
  val bg = if (lightOnDark) {
    Color.White.copy(alpha = 0.16f)
  } else {
    MaterialTheme.colorScheme.primaryContainer
  }
  val fg = if (lightOnDark) Color.White else MaterialTheme.colorScheme.onPrimaryContainer

  Surface(
    modifier = modifier,
    shape = CircleShape,
    color = bg,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = Color.White,
        modifier = Modifier.size(20.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.ic_brand_mark),
          contentDescription = null,
          contentScale = ContentScale.Fit,
          modifier = Modifier.padding(2.dp),
        )
      }
      Text(
        text = localizedString(R.string.phase_badge),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = fg,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun AquaFeatureChip(
  icon: ImageVector,
  label: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.size(15.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AquaRoleCard(
  title: String,
  badge: String,
  description: String,
  capabilities: List<String>,
  icon: ImageVector,
  accentColor: Color,
  accentContainer: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String? = null,
) {
  val extended = AquaFlowThemeTokens.extended

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .clip(MaterialTheme.shapes.large)
      .clickable(onClick = onClick)
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, extended.subtleBorder),
    shadowElevation = 1.dp,
  ) {
    Column(modifier = Modifier.padding(20.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
      ) {
        Box(
          modifier = Modifier
            .size(52.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(accentContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(26.dp),
          )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
          Surface(
            shape = CircleShape,
            color = accentContainer,
          ) {
            Text(
              text = badge,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = accentColor,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(14.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      Text(
        text = description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(14.dp))
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        capabilities.forEach { capability ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.5.dp, extended.subtleBorder),
          ) {
            Text(
              text = capability,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

@Composable
fun AquaNoticeBanner(
  kind: AuthNoticeKind,
  title: String,
  message: String,
  modifier: Modifier = Modifier,
  onDismiss: (() -> Unit)? = null,
  testTag: String? = null,
) {
  val extended = AquaFlowThemeTokens.extended
  val (bg, contentColor, borderColor, icon) = when (kind) {
    AuthNoticeKind.INFO -> Quad(
      MaterialTheme.colorScheme.secondaryContainer,
      MaterialTheme.colorScheme.onSecondaryContainer,
      MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f),
      Icons.Rounded.Info,
    )
    AuthNoticeKind.PENDING_INTEGRATION -> Quad(
      extended.warningContainer,
      extended.onWarningContainer,
      extended.warning.copy(alpha = 0.28f),
      Icons.Rounded.Schedule,
    )
    AuthNoticeKind.WARNING, AuthNoticeKind.ERROR -> Quad(
      MaterialTheme.colorScheme.errorContainer,
      MaterialTheme.colorScheme.onErrorContainer,
      MaterialTheme.colorScheme.error.copy(alpha = 0.25f),
      Icons.Rounded.WarningAmber,
    )
    AuthNoticeKind.SUCCESS -> Quad(
      extended.successContainer,
      extended.onSuccessContainer,
      extended.success.copy(alpha = 0.28f),
      Icons.Rounded.Info,
    )
  }

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    shape = MaterialTheme.shapes.medium,
    color = bg,
    border = BorderStroke(1.dp, borderColor),
  ) {
    Row(
      modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = if (onDismiss != null) 4.dp else 14.dp),
      verticalAlignment = Alignment.Top,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier
          .padding(top = 2.dp)
          .size(20.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = contentColor,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = message,
          style = MaterialTheme.typography.bodySmall,
          color = contentColor.copy(alpha = 0.9f),
        )
      }
      if (onDismiss != null) {
        IconButton(onClick = onDismiss) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = localizedString(R.string.cd_back),
            tint = contentColor,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
