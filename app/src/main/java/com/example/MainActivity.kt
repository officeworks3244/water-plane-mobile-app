package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.audio.AppOpenSoundPlayer
import com.example.firebase.NotificationChannels
import com.example.firebase.NotificationRouter
import com.example.firebase.PendingNotificationNav
import com.example.localization.AppLanguageState
import com.example.navigation.AquaFlowNavHost
import com.example.ui.theme.AquaFlowTheme

class MainActivity : ComponentActivity() {
  private var pendingNotificationNav by mutableStateOf<PendingNotificationNav?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (savedInstanceState == null) {
      AppOpenSoundPlayer.playOnColdLaunch(applicationContext)
    }
    NotificationChannels.ensureCreated(applicationContext)
    pendingNotificationNav = NotificationRouter.fromIntent(intent)
    enableEdgeToEdge()
    setContent {
      LaunchedEffect(Unit) {
        AppLanguageState.initialize(applicationContext)
      }
      AquaFlowTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
          AquaFlowNavHost(
            pendingNotificationNav = pendingNotificationNav,
            onConsumeNotificationNav = { pendingNotificationNav = null },
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    val parsed = NotificationRouter.fromIntent(intent)
    if (parsed != null) {
      pendingNotificationNav = parsed
    }
  }
}
