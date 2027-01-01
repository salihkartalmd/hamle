package com.salihkartal.hamle.ui.screens

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salihkartal.hamle.BuildConfig
import com.salihkartal.hamle.data.ColorPairId
import com.salihkartal.hamle.data.HamleAnalytics
import com.salihkartal.hamle.data.HamleSettings
import com.salihkartal.hamle.data.HamleState
import com.salihkartal.hamle.data.ThemeMode
import com.salihkartal.hamle.ui.components.ProgressiveBlurEdge
import com.salihkartal.hamle.ui.components.ProgressiveBlurEdgeVeil
import com.salihkartal.hamle.ui.components.progressiveBlurSource
import com.salihkartal.hamle.ui.components.rememberProgressiveBlurSource
import com.salihkartal.hamle.ui.theme.JetBrainsMono
import com.salihkartal.hamle.ui.theme.LocalHamleColors
import com.salihkartal.hamle.ui.theme.colorPairPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  state: HamleState,
  canPostPromotedNotifications: Boolean,
  isIgnoringBatteryOptimizations: Boolean,
  onBack: () -> Unit,
  onUpdateSettings: ((HamleSettings) -> HamleSettings) -> Unit,
  onToggleNotification: (Boolean) -> Unit,
  onOpenPromotedNotificationSettings: () -> Unit,
  onOpenBatteryOptimizationSettings: () -> Unit,
  onAddTag: (String, Long) -> Unit,
  onDeleteTag: (String) -> Unit,
  onExportJson: () -> Unit,
  onImportJson: () -> Unit,
  onExportCsv: () -> Unit,
) {
  val colors = LocalHamleColors.current
  val settings = state.settings
  var showAddTagDialog by remember { mutableStateOf(false) }

  val listState = rememberLazyListState()
  val blurSource = rememberProgressiveBlurSource()
  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val headerHeight = 56.dp

  val topBlurTarget by remember {
    derivedStateOf {
      if (listState.firstVisibleItemIndex > 0) 1f
      else (listState.firstVisibleItemScrollOffset / 48f).coerceIn(0f, 1f)
    }
  }
  val bottomBlurTarget by remember {
    derivedStateOf { if (listState.canScrollForward) 1f else 0f }
  }
  val topBlurStrength by animateFloatAsState(topBlurTarget, tween(180), label = "settingsTopBlur")
  val bottomBlurStrength by animateFloatAsState(bottomBlurTarget, tween(220), label = "settingsBottomBlur")

  Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      state = listState,
      modifier = Modifier
        .fillMaxSize()
        .progressiveBlurSource(blurSource),
      contentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = statusBarTop + headerHeight + 10.dp,
        bottom = navBarBottom + 24.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {

    // Appearance section
    item {
      SettingsCard(title = "GÖRÜNÜM") {
        // Theme segmented control
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .padding(4.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          ThemeMode.entries.forEach { mode ->
            val selected = settings.themeMode == mode
            Box(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(9.dp))
                .background(if (selected) colors.surfaceElevated else Color.Transparent)
                .clickable { onUpdateSettings { it.copy(themeMode = mode) } }
                .padding(vertical = 9.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = mode.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colors.inkPrimary else colors.inkSecondary,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text("Renk Çifti (Odak / Mola)", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)

        // 2x2 Color pair visual preview cards
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          ColorPairId.entries.chunked(2).forEach { rowPairs ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              rowPairs.forEach { pairId ->
                val selected = settings.colorPair == pairId
                val preview = colorPairPalette(pairId, colors.isDark)
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = colors.surface,
                  border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) preview.focusActive else colors.border,
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onUpdateSettings { it.copy(colorPair = pairId) } },
                ) {
                  Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(7.dp)),
                    ) {
                      Box(
                        modifier = Modifier
                          .weight(1f)
                          .height(26.dp)
                          .background(preview.focusActive),
                      )
                      Box(
                        modifier = Modifier
                          .weight(1f)
                          .height(26.dp)
                          .background(preview.breakActive),
                      )
                    }
                    Text(
                      text = pairId.label,
                      style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                      color = colors.inkPrimary,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // Goals & Timer Modes section
    item {
      SettingsCard(title = "HEDEF VE MODLAR") {
        StepperRow(
          title = "Günlük odak hedefi",
          valueText = HamleAnalytics.formatHumanDuration(settings.dailyGoalMinutes * 60_000L),
          onDecrease = {
            onUpdateSettings { it.copy(dailyGoalMinutes = (it.dailyGoalMinutes - 30).coerceAtLeast(30)) }
          },
          onIncrease = {
            onUpdateSettings { it.copy(dailyGoalMinutes = (it.dailyGoalMinutes + 30).coerceAtMost(840)) }
          },
        )
        HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
        StepperRow(
          title = "Pomodoro odak süresi",
          valueText = "${settings.pomodoroFocusMinutes} dk",
          onDecrease = {
            onUpdateSettings { it.copy(pomodoroFocusMinutes = (it.pomodoroFocusMinutes - 5).coerceAtLeast(10)) }
          },
          onIncrease = {
            onUpdateSettings { it.copy(pomodoroFocusMinutes = (it.pomodoroFocusMinutes + 5).coerceAtMost(120)) }
          },
        )
        HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
        StepperRow(
          title = "Pomodoro mola süresi",
          valueText = "${settings.pomodoroBreakMinutes} dk",
          onDecrease = {
            onUpdateSettings { it.copy(pomodoroBreakMinutes = (it.pomodoroBreakMinutes - 1).coerceAtLeast(2)) }
          },
          onIncrease = {
            onUpdateSettings { it.copy(pomodoroBreakMinutes = (it.pomodoroBreakMinutes + 1).coerceAtMost(45)) }
          },
        )
        HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
        StepperRow(
          title = "Akış mola oranı",
          valueText = "1 / ${settings.flowtimeBreakDivisor}",
          onDecrease = {
            onUpdateSettings { it.copy(flowtimeBreakDivisor = (it.flowtimeBreakDivisor - 1).coerceAtLeast(2)) }
          },
          onIncrease = {
            onUpdateSettings { it.copy(flowtimeBreakDivisor = (it.flowtimeBreakDivisor + 1).coerceAtMost(8)) }
          },
        )
      }
    }

    // Clock behavior
    item {
      SettingsCard(title = "SATRANÇ SAATİ DAVRANIŞI") {
        SwitchRow(
          title = "Saat çalışırken ekranı açık tut",
          subtitle = "Masa saati modunda ekran kapanmaz",
          checked = settings.keepScreenOn,
          onCheckedChange = { checked -> onUpdateSettings { it.copy(keepScreenOn = checked) } },
        )
        HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
        SwitchRow(
          title = "Haptik titreşim",
          subtitle = "Odak ve mola geçişinde dokunsal tepki",
          checked = settings.hapticEnabled,
          onCheckedChange = { checked -> onUpdateSettings { it.copy(hapticEnabled = checked) } },
        )
        HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
        SwitchRow(
          title = "Mekanik tık sesi",
          subtitle = "Satranç saati düğmesi sesi",
          checked = settings.clickSoundEnabled,
          onCheckedChange = { checked -> onUpdateSettings { it.copy(clickSoundEnabled = checked) } },
        )
        HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
        SwitchRow(
          title = "Canlı bildirim (Live Updates)",
          subtitle = "Durum çubuğu, kilit ekranı ve Wear OS saatinde canlı kronometre",
          checked = settings.liveNotificationEnabled,
          onCheckedChange = onToggleNotification,
        )
        if (Build.VERSION.SDK_INT >= 36 && settings.liveNotificationEnabled && !canPostPromotedNotifications) {
          HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
          ActionRow(
            icon = Icons.Rounded.NotificationsActive,
            title = "Live Updates promosyon iznini aç",
            subtitle = "Durum çubuğu ve saat canlı hapı için sistem ayarından izin ver",
            onClick = onOpenPromotedNotificationSettings,
          )
        }
        if (!isIgnoringBatteryOptimizations) {
          HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
          ActionRow(
            icon = Icons.Rounded.BatterySaver,
            title = "24 saat arka plan pil kısıtlamasını kaldır",
            subtitle = "Kesintisiz sayaç için Hamle’yi ‘Sınırsız’ yap (arka planda 0 uyandırma kullanır)",
            onClick = onOpenBatteryOptimizationSettings,
          )
        }
        HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
        SwitchRow(
          title = "Gerçek satranç tuşu modu",
          subtitle = "Aktif tarafa basınca sırayı karşı tarafa devreder",
          checked = settings.tapActiveToSwitch,
          onCheckedChange = { checked -> onUpdateSettings { it.copy(tapActiveToSwitch = checked) } },
        )
      }
    }

    // Always-On Display settings
    item {
      SettingsCard(title = "ALWAYS-ON MODU (PİL DOSTU)") {
        SwitchRow(
          title = "Otomatik parlaklık",
          subtitle = "Ortam ışığına göre %3 – %55 aralığında pil dostu otomatik parlaklık",
          checked = settings.aodAutoBrightness,
          onCheckedChange = { checked -> onUpdateSettings { it.copy(aodAutoBrightness = checked) } },
        )
        if (!settings.aodAutoBrightness) {
          HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
          StepperRow(
            title = "Sabit AOD parlaklığı",
            valueText = "%${settings.aodBrightnessPercent}",
            onDecrease = {
              onUpdateSettings { it.copy(aodBrightnessPercent = (it.aodBrightnessPercent - 2).coerceAtLeast(4)) }
            },
            onIncrease = {
              onUpdateSettings { it.copy(aodBrightnessPercent = (it.aodBrightnessPercent + 2).coerceAtMost(26)) }
            },
          )
        }
        HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
        SwitchRow(
          title = "AOD modunda saniyeyi göster",
          subtitle = "Kapalıyken dakikada bir güncellenir, en az şarjı tüketir",
          checked = settings.aodShowSeconds,
          onCheckedChange = { checked -> onUpdateSettings { it.copy(aodShowSeconds = checked) } },
        )
        Text(
          text = "Saat ekranında üst soldaki HAMLE yazısına dokunarak Always-On moduna geçebilir, çift dokunarak çıkabilirsin.",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.inkMuted,
        )
      }
    }

    // Tags management
    item {
      SettingsCard(title = "DERS ETİKETLERİ") {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          state.tags.forEach { tag ->
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = colors.surface,
              border = BorderStroke(1.dp, colors.border),
            ) {
              Row(
                modifier = Modifier.padding(start = 10.dp, end = if (tag.id == HamleState.DEFAULT_TAG_ID) 10.dp else 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(Color(tag.colorHex)),
                )
                Text(tag.name, style = MaterialTheme.typography.labelLarge, color = colors.inkPrimary)
                if (tag.id != HamleState.DEFAULT_TAG_ID) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Etiketi sil",
                    tint = colors.inkMuted,
                    modifier = Modifier
                      .size(18.dp)
                      .clip(CircleShape)
                      .clickable { onDeleteTag(tag.id) }
                      .padding(2.dp),
                  )
                }
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = colors.pair.focusMutedBg,
            border = BorderStroke(1.dp, colors.pair.focusActive.copy(alpha = 0.4f)),
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .clickable { showAddTagDialog = true },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.pair.focusActive, modifier = Modifier.size(16.dp))
              Text("Yeni Etiket", style = MaterialTheme.typography.labelLarge, color = colors.pair.focusActive)
            }
          }
        }
      }
    }

    // Backup & Export
    item {
      SettingsCard(title = "YEDEKLEME VE DIŞA AKTARIM") {
        ActionRow(
          icon = Icons.Rounded.Download,
          title = "JSON Yedek Al",
          subtitle = "Telefon ve tablet arasında tüm kayıtları taşımak için",
          onClick = onExportJson,
        )
        HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
        ActionRow(
          icon = Icons.Rounded.Upload,
          title = "JSON Yedekten Yükle",
          subtitle = "Mevcut kayıtların üzerine yedek dosyasını geri yükler",
          onClick = onImportJson,
        )
        HorizontalDivider(color = colors.border.copy(alpha = 0.6f))
        ActionRow(
          icon = Icons.Rounded.TableChart,
          title = "CSV Dışa Aktar",
          subtitle = "Tüm odak ve mola segmentlerini tablo olarak kaydeder",
          onClick = onExportCsv,
        )
      }
    }

    // About footer
    item {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = "Hamle v${BuildConfig.VERSION_NAME}",
          style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
          color = colors.inkSecondary,
        )
        Text(
          text = "Yerel · Hesapsız · Reklamsız çalışma satranç saati",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.inkMuted,
        )
      }
    }
  }

    // Top progressive blur veil behind floating header
    ProgressiveBlurEdgeVeil(
      sourceLayer = blurSource,
      edge = ProgressiveBlurEdge.TOP,
      surfaceColor = colors.canvas,
      height = statusBarTop + headerHeight + 24.dp,
      strength = topBlurStrength,
      modifier = Modifier.align(Alignment.TopCenter),
    )

    // Floating Settings header
    Row(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .fillMaxWidth()
        .statusBarsPadding()
        .height(headerHeight)
        .padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri", tint = colors.inkPrimary)
      }
      Text(
        text = "Ayarlar",
        style = MaterialTheme.typography.headlineMedium,
        color = colors.inkPrimary,
      )
    }

    // Bottom progressive blur edge softener above gesture bar
    ProgressiveBlurEdgeVeil(
      sourceLayer = blurSource,
      edge = ProgressiveBlurEdge.BOTTOM,
      surfaceColor = colors.canvas,
      height = navBarBottom + 36.dp,
      strength = bottomBlurStrength,
      modifier = Modifier.align(Alignment.BottomCenter),
    )
  }

  if (showAddTagDialog) {
    var name by remember { mutableStateOf("") }
    var chosenColor by remember { mutableLongStateOf(HamleState.TAG_PALETTE.first()) }
    AlertDialog(
      onDismissRequest = { showAddTagDialog = false },
      containerColor = colors.surfaceElevated,
      title = { Text("Yeni Ders Etiketi", color = colors.inkPrimary) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Etiket adı (örn. Farmakoloji)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HamleState.TAG_PALETTE.forEach { hex ->
              val selected = chosenColor == hex
              Box(
                modifier = Modifier
                  .size(28.dp)
                  .clip(CircleShape)
                  .background(Color(hex))
                  .border(
                    width = if (selected) 3.dp else 0.dp,
                    color = if (selected) colors.inkPrimary else Color.Transparent,
                    shape = CircleShape,
                  )
                  .clickable { chosenColor = hex },
              )
            }
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            if (name.isNotBlank()) {
              onAddTag(name, chosenColor)
              showAddTagDialog = false
            }
          },
        ) {
          Text("Ekle", color = colors.pair.focusActive, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showAddTagDialog = false }) {
          Text("İptal", color = colors.inkSecondary)
        }
      },
    )
  }
}

@Composable
private fun SettingsCard(
  title: String,
  content: @Composable () -> Unit,
) {
  val colors = LocalHamleColors.current
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = colors.surfaceElevated,
    border = BorderStroke(1.dp, colors.border),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(title, style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
      content()
    }
  }
}

@Composable
private fun SwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  val colors = LocalHamleColors.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp), color = colors.inkPrimary)
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedTrackColor = colors.pair.focusActive,
        checkedThumbColor = colors.pair.focusOnActive,
      ),
    )
  }
}

@Composable
private fun StepperRow(
  title: String,
  valueText: String,
  onDecrease: () -> Unit,
  onIncrease: () -> Unit,
) {
  val colors = LocalHamleColors.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
      color = colors.inkPrimary,
      modifier = Modifier.weight(1f).padding(end = 10.dp),
    )
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      IconButton(
        onClick = onDecrease,
        modifier = Modifier
          .size(34.dp)
          .clip(RoundedCornerShape(9.dp))
          .background(colors.surface),
      ) {
        Icon(Icons.Rounded.Remove, contentDescription = "Azalt", tint = colors.inkPrimary, modifier = Modifier.size(16.dp))
      }
      Text(
        text = valueText,
        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
        color = colors.inkPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(min = 58.dp),
      )
      IconButton(
        onClick = onIncrease,
        modifier = Modifier
          .size(34.dp)
          .clip(RoundedCornerShape(9.dp))
          .background(colors.surface),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "Artır", tint = colors.inkPrimary, modifier = Modifier.size(16.dp))
      }
    }
  }
}

@Composable
private fun ActionRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
) {
  val colors = LocalHamleColors.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Icon(icon, contentDescription = null, tint = colors.pair.focusActive, modifier = Modifier.size(22.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp), color = colors.inkPrimary)
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
    }
  }
}
