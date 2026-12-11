package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.NotiRelayAppShell
import com.example.ui.theme.NotiRelayTheme
import com.example.ui.viewmodel.NotiRelayViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val viewModel: NotiRelayViewModel = viewModel(
        factory = NotiRelayViewModel.factory(application)
      )
      val settings by viewModel.settings.collectAsStateWithLifecycle()

      NotiRelayTheme(themeMode = settings.themeMode) {
        NotiRelayAppShell(viewModel = viewModel)
      }
    }
  }
}
