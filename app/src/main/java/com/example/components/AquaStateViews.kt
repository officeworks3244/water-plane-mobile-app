package com.example.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.localization.LocalAppStrings
import com.example.ui.theme.AquaFlowThemeTokens

@Composable
private fun StateCardWrapper(
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val extended = AquaFlowThemeTokens.extended
  Box(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 20.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      modifier = Modifier
        .widthIn(max = 440.dp)
        .fillMaxWidth(),
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, extended.subtleBorder),
      shadowElevation = 2.dp,
    ) {
      content()
    }
  }
}

@Composable
fun AquaLoadingView(
  modifier: Modifier = Modifier,
  message: String = LocalAppStrings.current.stateLoadingDefault,
  showLanguageSelector: Boolean = false,
) {
  val content: @Composable (Modifier) -> Unit = { colMod ->
    StateCardWrapper(modifier = colMod) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        CircularProgressIndicator(
          modifier = Modifier.size(36.dp),
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.primaryContainer,
          strokeWidth = 3.2.dp,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
          text = message,
          style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }
    }
  }

  if (showLanguageSelector) {
    Box(
      modifier = modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
      AquaLanguageSelector(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(16.dp),
      )
      content(Modifier.align(Alignment.Center))
    }
  } else {
    content(modifier)
  }
}

@Composable
fun AquaEmptyView(
  modifier: Modifier = Modifier,
  title: String = LocalAppStrings.current.stateEmptyTitle,
  subtitle: String = LocalAppStrings.current.stateEmptySubtitle,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  showLanguageSelector: Boolean = false,
) {
  val content: @Composable (Modifier) -> Unit = { colMod ->
    StateCardWrapper(modifier = colMod) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Box(
          modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.Inbox,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(30.dp),
          )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
          Spacer(modifier = Modifier.height(20.dp))
          AquaSecondaryButton(
            text = actionLabel,
            onClick = onAction,
            modifier = Modifier
              .widthIn(max = 280.dp)
              .fillMaxWidth(),
          )
        }
      }
    }
  }

  if (showLanguageSelector) {
    Box(
      modifier = modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
      AquaLanguageSelector(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(16.dp),
      )
      content(Modifier.align(Alignment.Center))
    }
  } else {
    content(modifier)
  }
}

@Composable
fun AquaErrorView(
  modifier: Modifier = Modifier,
  title: String = LocalAppStrings.current.stateErrorTitle,
  subtitle: String = LocalAppStrings.current.stateErrorSubtitle,
  retryLabel: String = LocalAppStrings.current.stateRetry,
  onRetry: (() -> Unit)? = null,
  showLanguageSelector: Boolean = false,
) {
  val content: @Composable (Modifier) -> Unit = { colMod ->
    StateCardWrapper(modifier = colMod) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Box(
          modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.errorContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.WarningAmber,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(30.dp),
          )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
          Spacer(modifier = Modifier.height(20.dp))
          AquaPrimaryButton(
            text = retryLabel,
            onClick = onRetry,
            modifier = Modifier
              .widthIn(max = 280.dp)
              .fillMaxWidth(),
          )
        }
      }
    }
  }

  if (showLanguageSelector) {
    Box(
      modifier = modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
      AquaLanguageSelector(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(16.dp),
      )
      content(Modifier.align(Alignment.Center))
    }
  } else {
    content(modifier)
  }
}
