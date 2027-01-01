package com.salihkartal.hamle.ui

import android.Manifest
import android.content.res.Configuration
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.salihkartal.hamle.ui.screens.ClockScreen
import com.salihkartal.hamle.ui.screens.DayScreen
import com.salihkartal.hamle.ui.screens.SettingsScreen
import com.salihkartal.hamle.ui.theme.LocalHamleColors
import java.time.LocalDate

enum class HamleTab(val label: String, val icon: ImageVector) {
  CLOCK("Saat", Icons.Rounded.Timer),
  DAY("Günüm", Icons.Rounded.CalendarToday),
  SETTINGS("Ayarlar", Icons.Rounded.Tune),
}

@Composable
fun HamleApp(viewModel: HamleViewModel) {
  val colors = LocalHamleColors.current
  val context = LocalContext.current
  val config = LocalConfiguration.current
  val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE

  val state by viewModel.state.collectAsState()
  val nowMs by viewModel.nowMs.collectAsState()
  val selectedDate by viewModel.selectedDate.collectAsState()

  var currentTab by rememberSaveable { mutableStateOf(HamleTab.CLOCK) }

  val notificationPermLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { granted ->
    viewModel.updateSettings { it.copy(liveNotificationEnabled = granted) }
    if (!granted) {
      Toast.makeText(context, "Bildirim izni verilmedi", Toast.LENGTH_SHORT).show()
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

  val contentSlot: @Composable (Modifier) -> Unit = { mod ->
    Box(modifier = mod) {
      when (currentTab) {
        HamleTab.CLOCK -> ClockScreen(
          state = state,
          nowMs = nowMs,
          isLandscape = isLandscape,
          onTapSide = viewModel::tapSide,
          onTogglePause = viewModel::togglePause,
          onFinishSession = viewModel::finishSession,
          onSelectTag = viewModel::selectTag,
          onSelectMode = viewModel::setMode,
        )

        HamleTab.DAY -> DayScreen(
          state = state,
          selectedDate = selectedDate,
          nowMs = nowMs,
          onSelectDate = viewModel::selectDate,
          onUpdateSegment = viewModel::updateSegment,
          onDeleteSegment = viewModel::deleteSegment,
          onAddManualSegment = viewModel::addManualSegment,
        )

        HamleTab.SETTINGS -> SettingsScreen(
          state = state,
          onUpdateSettings = viewModel::updateSettings,
          onToggleNotification = { enabled ->
            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
              notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
              viewModel.updateSettings { it.copy(liveNotificationEnabled = enabled) }
            }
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

  if (isLandscape) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .background(colors.canvas)
        .statusBarsPadding()
        .navigationBarsPadding(),
    ) {
      LandscapeNavRail(
        currentTab = currentTab,
        onSelectTab = { currentTab = it },
      )
      contentSlot(
        Modifier
          .weight(1f)
          .fillMaxHeight(),
      )
    }
  } else {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(colors.canvas)
        .statusBarsPadding()
        .navigationBarsPadding(),
    ) {
      contentSlot(
        Modifier
          .weight(1f)
          .fillMaxWidth(),
      )
      PortraitBottomNav(
        currentTab = currentTab,
        onSelectTab = { currentTab = it },
      )
    }
  }
}

@Composable
private fun PortraitBottomNav(
  currentTab: HamleTab,
  onSelectTab: (HamleTab) -> Unit,
) {
  val colors = LocalHamleColors.current
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 10.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = colors.surfaceElevated,
      border = BorderStroke(1.dp, colors.border),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        HamleTab.entries.forEach { tab ->
          val selected = tab == currentTab
          Row(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(13.dp))
              .background(if (selected) colors.pair.focusActive else Color.Transparent)
              .clickable { onSelectTab(tab) }
              .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
          ) {
            Icon(
              imageVector = tab.icon,
              contentDescription = tab.label,
              tint = if (selected) colors.pair.focusOnActive else colors.inkSecondary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = tab.label,
              style = MaterialTheme.typography.labelLarge,
              color = if (selected) colors.pair.focusOnActive else colors.inkSecondary,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LandscapeNavRail(
  currentTab: HamleTab,
  onSelectTab: (HamleTab) -> Unit,
) {
  val colors = LocalHamleColors.current
  Box(
    modifier = Modifier
      .fillMaxHeight()
      .padding(start = 10.dp, top = 10.dp, bottom = 10.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = colors.surfaceElevated,
      border = BorderStroke(1.dp, colors.border),
      modifier = Modifier
        .fillMaxHeight()
        .width(68.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        HamleTab.entries.forEach { tab ->
          val selected = tab == currentTab
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(if (selected) colors.pair.focusActive else Color.Transparent)
              .clickable { onSelectTab(tab) }
              .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Icon(
              imageVector = tab.icon,
              contentDescription = tab.label,
              tint = if (selected) colors.pair.focusOnActive else colors.inkSecondary,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = tab.label,
              style = MaterialTheme.typography.labelSmall,
              color = if (selected) colors.pair.focusOnActive else colors.inkSecondary,
            )
          }
        }
      }
    }
  }
}
