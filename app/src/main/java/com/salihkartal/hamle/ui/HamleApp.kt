package com.salihkartal.hamle.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.salihkartal.hamle.service.HamleClockService
import com.salihkartal.hamle.ui.screens.AodClockScreen
import com.salihkartal.hamle.ui.screens.ClockScreen
import com.salihkartal.hamle.ui.screens.DayScreen
import com.salihkartal.hamle.ui.screens.SettingsScreen
import com.salihkartal.hamle.ui.theme.LocalHamleColors
import java.time.LocalDate

enum class HamleDestination {
  CLOCK,
  DAY,
  SETTINGS,
}

@Composable
fun HamleApp(viewModel: HamleViewModel) {
  val colors = LocalHamleColors.current
  val context = LocalContext.current
  val activity = context as? Activity
  val config = LocalConfiguration.current
  val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE

  val isLoaded by viewModel.isLoaded.collectAsState()
  val state by viewModel.state.collectAsState()
  val nowMs by viewModel.nowMs.collectAsState()
  val selectedDate by viewModel.selectedDate.collectAsState()
  val isAod by viewModel.isAodMode.collectAsState()

  var destination by rememberSaveable { mutableStateOf(HamleDestination.CLOCK) }
  // Bumped on ON_RESUME so Settings status indicators refresh immediately after returning from system settings
  var resumeTick by remember { mutableIntStateOf(0) }

  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
    resumeTick++
    viewModel.syncLiveNotification()
  }

  BackHandler(enabled = !isAod && destination != HamleDestination.CLOCK) {
    destination = HamleDestination.CLOCK
  }

  val notificationPermLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { granted ->
    viewModel.updateSettings {
      it.copy(
        liveNotificationEnabled = granted,
        hasPromptedNotificationPermission = true,
      )
    }
    if (!granted) {
      Toast.makeText(context, "Bildirim izni verilmedi — Ayarlar’dan açabilirsin", Toast.LENGTH_SHORT).show()
    }
  }

  // Request notification permission automatically on first launch (Android 13+)
  LaunchedEffect(isLoaded, state.settings.hasPromptedNotificationPermission) {
    if (!isLoaded || state.settings.hasPromptedNotificationPermission) return@LaunchedEffect
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      if (HamleClockService.hasNotificationPermission(context)) {
        viewModel.updateSettings { it.copy(hasPromptedNotificationPermission = true) }
      } else {
        viewModel.updateSettings { it.copy(hasPromptedNotificationPermission = true) }
        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    } else {
      viewModel.updateSettings { it.copy(hasPromptedNotificationPermission = true) }
    }
  }

  val exportJsonLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(viewModel.exportJson().toByteArray(Charsets.UTF_8))
        }
      }.onSuccess {
        Toast.makeText(context, "JSON yedek kaydedildi", Toast.LENGTH_SHORT).show()
      }.onFailure {
        Toast.makeText(context, "Yedek kaydedilemedi", Toast.LENGTH_SHORT).show()
      }
    }
  }

  val importJsonLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      val raw = runCatching {
        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
      }.getOrNull()
      if (raw != null) {
        viewModel.importJson(raw) { ok ->
          Toast.makeText(
            context,
            if (ok) "Yedek başarıyla yüklendi" else "Geçersiz yedek dosyası",
            Toast.LENGTH_SHORT,
          ).show()
        }
      }
    }
  }

  val exportCsvLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("text/csv"),
  ) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(viewModel.exportCsv().toByteArray(Charsets.UTF_8))
        }
      }.onSuccess {
        Toast.makeText(context, "CSV dosyası kaydedildi", Toast.LENGTH_SHORT).show()
      }.onFailure {
        Toast.makeText(context, "CSV kaydedilemedi", Toast.LENGTH_SHORT).show()
      }
    }
  }

  if (isAod) {
    AodClockScreen(
      state = state,
      nowMs = nowMs,
      isLandscape = isLandscape,
      onTapSide = viewModel::tapSide,
      onExit = { viewModel.setAodMode(false) },
    )
    return
  }

  val canPostPromoted = remember(resumeTick) { HamleClockService.canPostPromoted(context) }
  val isIgnoringBatteryOpt = remember(resumeTick) {
    val pm = context.getSystemService(PowerManager::class.java)
    pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(colors.canvas),
  ) {
    when (destination) {
      HamleDestination.CLOCK -> ClockScreen(
        state = state,
        isLoaded = isLoaded,
        nowMs = nowMs,
        isLandscape = isLandscape,
        onTapSide = viewModel::tapSide,
        onTogglePause = viewModel::togglePause,
        onFinishSession = viewModel::finishSession,
        onSelectTag = viewModel::selectTag,
        onSelectMode = viewModel::setMode,
        onEnterAod = { viewModel.setAodMode(true) },
        onDismissAodHint = viewModel::dismissAodHint,
        onOpenDay = { destination = HamleDestination.DAY },
        onOpenSettings = { destination = HamleDestination.SETTINGS },
      )

      HamleDestination.DAY -> DayScreen(
        state = state,
        selectedDate = selectedDate,
        nowMs = nowMs,
        onBack = { destination = HamleDestination.CLOCK },
        onSelectDate = viewModel::selectDate,
        onUpdateSegment = viewModel::updateSegment,
        onDeleteSegment = viewModel::deleteSegment,
        onDeleteSession = viewModel::deleteSession,
        onAddManualSegment = viewModel::addManualSegment,
      )

      HamleDestination.SETTINGS -> SettingsScreen(
        state = state,
        canPostPromotedNotifications = canPostPromoted,
        isIgnoringBatteryOptimizations = isIgnoringBatteryOpt,
        onBack = { destination = HamleDestination.CLOCK },
        onUpdateSettings = viewModel::updateSettings,
        onToggleNotification = { enabled ->
          if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (HamleClockService.hasNotificationPermission(context)) {
              viewModel.updateSettings { it.copy(liveNotificationEnabled = true) }
            } else {
              val canAskAgain = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
              if (!state.settings.hasPromptedNotificationPermission || canAskAgain) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              } else {
                // Permanently denied earlier — route directly to system notification settings
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                  putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                runCatching { context.startActivity(intent) }
              }
            }
          } else {
            viewModel.updateSettings { it.copy(liveNotificationEnabled = enabled) }
          }
        },
        onOpenPromotedNotificationSettings = {
          if (Build.VERSION.SDK_INT >= 36) {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
              putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            runCatching { context.startActivity(intent) }
          }
        },
        onOpenBatteryOptimizationSettings = {
          val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
          runCatching { context.startActivity(intent) }
        },
        onAddTag = viewModel::addTag,
        onDeleteTag = viewModel::deleteTag,
        onExportJson = { exportJsonLauncher.launch("hamle-yedek-${LocalDate.now()}.json") },
        onImportJson = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
        onExportCsv = { exportCsvLauncher.launch("hamle-kayitlar-${LocalDate.now()}.csv") },
      )
    }
  }
}
