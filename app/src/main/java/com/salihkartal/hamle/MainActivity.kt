package com.salihkartal.hamle

import android.content.Context
import android.graphics.Color
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.salihkartal.hamle.data.ThemeMode
import com.salihkartal.hamle.ui.AodBrightnessCurve
import com.salihkartal.hamle.ui.HamleApp
import com.salihkartal.hamle.ui.HamleViewModel
import com.salihkartal.hamle.ui.theme.HamleTheme
import kotlin.math.abs

class MainActivity : ComponentActivity() {

  private val viewModel: HamleViewModel by viewModels()
  private val isActivityResumed = mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    setContent {
      val state by viewModel.state.collectAsState()
      val isAod by viewModel.isAodMode.collectAsState()
      val resumed by isActivityResumed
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

      // Immersive system bars & manual/default brightness handling
      LaunchedEffect(isAod, state.settings.aodAutoBrightness, state.settings.aodBrightnessPercent) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        val attrs = window.attributes
        if (isAod) {
          controller.hide(WindowInsetsCompat.Type.systemBars())
          if (!state.settings.aodAutoBrightness) {
            attrs.screenBrightness = (state.settings.aodBrightnessPercent.coerceIn(3, 30) / 100f)
          }
        } else {
          controller.show(WindowInsetsCompat.Type.systemBars())
          attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = attrs
      }

      // Battery-friendly ambient light sensor for AOD automatic brightness:
      // Hardware-batched (1.5s latency), hysteresis-smoothed, and strictly active only while AOD is resumed.
      DisposableEffect(isAod, state.settings.aodAutoBrightness, resumed) {
        if (!isAod || !state.settings.aodAutoBrightness || !resumed) {
          return@DisposableEffect onDispose {}
        }

        val sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

        if (sensorManager == null || lightSensor == null) {
          // Device without light sensor: delegate to Android system auto-brightness
          val attrs = window.attributes
          attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
          window.attributes = attrs
          return@DisposableEffect onDispose {}
        }

        var lastApplied = -1f
        var lastUpdatedAtMs = 0L

        val listener = object : SensorEventListener {
          override fun onSensorChanged(event: SensorEvent) {
            val lux = event.values.firstOrNull() ?: return
            val target = AodBrightnessCurve.luxToScreenBrightness(lux)
            val nowElapsed = SystemClock.elapsedRealtime()
            val isFirstReading = lastApplied < 0f
            if (isFirstReading ||
              (abs(target - lastApplied) >= AodBrightnessCurve.HYSTERESIS_DELTA &&
                nowElapsed - lastUpdatedAtMs >= AodBrightnessCurve.MIN_UPDATE_INTERVAL_MS)
            ) {
              lastApplied = target
              lastUpdatedAtMs = nowElapsed
              val attrs = window.attributes
              attrs.screenBrightness = target
              window.attributes = attrs
            }
          }

          override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(
          listener,
          lightSensor,
          500_000,   // 0.5s sampling
          1_500_000, // 1.5s hardware FIFO batching to avoid CPU wakeups
        )

        onDispose {
          sensorManager.unregisterListener(listener)
        }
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

  override fun onResume() {
    super.onResume()
    isActivityResumed.value = true
  }

  override fun onPause() {
    isActivityResumed.value = false
    super.onPause()
  }

  override fun onStop() {
    viewModel.setUiVisible(false)
    super.onStop()
  }
}
