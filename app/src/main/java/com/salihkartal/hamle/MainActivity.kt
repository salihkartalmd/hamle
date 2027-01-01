package com.salihkartal.hamle

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.salihkartal.hamle.data.ThemeMode
import com.salihkartal.hamle.ui.HamleApp
import com.salihkartal.hamle.ui.HamleViewModel
import com.salihkartal.hamle.ui.theme.HamleTheme

class MainActivity : ComponentActivity() {

  private val viewModel: HamleViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    setContent {
      val state by viewModel.state.collectAsState()
      val isDark = when (state.settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
      }

      LaunchedEffect(isDark) {
        val style = if (isDark) {
          SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
          SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
      }

      val keepOn = state.settings.keepScreenOn &&
        state.activeSession != null &&
        !state.activeSession!!.isPaused

      LaunchedEffect(keepOn) {
        if (keepOn) {
          window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
          window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
      }

      HamleTheme(
        themeMode = state.settings.themeMode,
        colorPair = state.settings.colorPair,
      ) {
        HamleApp(viewModel = viewModel)
      }
    }
  }
}
