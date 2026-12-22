package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.example.localization.AppLanguageState
import com.example.navigation.AquaFlowNavHost
import com.example.ui.theme.AquaFlowTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      LaunchedEffect(Unit) {
        AppLanguageState.initialize(applicationContext)
      }
      AquaFlowTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
          AquaFlowNavHost()
        }
      }
    }
  }
}
