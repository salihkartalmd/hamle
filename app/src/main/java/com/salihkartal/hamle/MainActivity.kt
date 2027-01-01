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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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
      val isAod by viewModel.isAodMode.collectAsState()
      val isDark = when (state.settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
      }

      LaunchedEffect(isDark, isAod) {
        val style = if (isDark || isAod) {
          SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
          SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
      }

      LaunchedEffect(isAod, state.settings.aodBrightnessPercent) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        val attrs = window.attributes
        if (isAod) {
          controller.hide(WindowInsetsCompat.Type.systemBars())
          attrs.screenBrightness = (state.settings.aodBrightnessPercent.coerceIn(3, 30) / 100f)
        } else {
          controller.show(WindowInsetsCompat.Type.systemBars())
          attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = attrs
      }

      val keepOn = isAod || (
        state.settings.keepScreenOn &&
          state.activeSession != null &&
          !state.activeSession!!.isPaused
        )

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

  override fun onStart() {
    super.onStart()
    viewModel.setUiVisible(true)
  }

  override fun onStop() {
    viewModel.setUiVisible(false)
    super.onStop()
  }
}
