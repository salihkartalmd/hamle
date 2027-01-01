package com.salihkartal.hamle.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salihkartal.hamle.data.ClockSide
import com.salihkartal.hamle.data.HamleAnalytics
import com.salihkartal.hamle.data.HamleState
import com.salihkartal.hamle.data.LiveClockSnapshot
import com.salihkartal.hamle.data.StudyTag
import com.salihkartal.hamle.data.TimerMode
import com.salihkartal.hamle.ui.theme.JetBrainsMono
import com.salihkartal.hamle.ui.theme.LocalHamleColors
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ClockScreen(
  state: HamleState,
  isLoaded: Boolean,
  nowMs: Long,
  isLandscape: Boolean,
  onTapSide: (ClockSide) -> Unit,
  onTogglePause: () -> Unit,
  onFinishSession: () -> Unit,
  onSelectTag: (String) -> Unit,
  onSelectMode: (TimerMode) -> Unit,
  onEnterAod: () -> Unit,
  onDismissAodHint: () -> Unit,
  onOpenDay: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val colors = LocalHamleColors.current
  val haptic = LocalHapticFeedback.current
  val zoneId = ZoneId.systemDefault()
  val today = remember(nowMs / 60_000L) {
    Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
  }
  val baseline = remember(state.segments, state.activeSession?.sessionId, today) {
    HamleAnalytics.computeClockBaseline(state, today, zoneId)
  }
  val snapshot = remember(baseline, state.activeSession, state.settings, nowMs) {
    HamleAnalytics.computeLiveClockFromBaseline(baseline, state, nowMs)
  }

  val active = state.activeSession
  val activeMode = active?.mode ?: state.settings.defaultMode
  val currentTagId = active?.activeTagId ?: state.selectedTagId
  val currentTag = state.tags.firstOrNull { it.id == currentTagId } ?: state.tags.first()

  var showTagSheet by remember { mutableStateOf(false) }
  var showModeSheet by remember { mutableStateOf(false) }
  var showFinishConfirm by remember { mutableStateOf(false) }

  val showAodHint = isLoaded && !state.settings.hasSeenAodHint
  val hasModalOverlay = showAodHint || showTagSheet || showModeSheet || showFinishConfirm
  val overlayBlur by animateDpAsState(
    targetValue = if (hasModalOverlay) 12.dp else 0.dp,
    animationSpec = tween(220),
    label = "clockModalBlur",
  )

  val triggerTap: (ClockSide) -> Unit = { side ->
    if (state.settings.hapticEnabled) {
      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    onTapSide(side)
  }

  val goalMs = state.settings.dailyGoalMinutes.coerceAtLeast(30) * 60_000L
  val goalFraction = (snapshot.todayFocusMs.toFloat() / goalMs.toFloat()).coerceIn(0f, 1f)

  // Only attach RenderEffect blur when a modal is actually open (0 GPU overhead while clock ticks)
  val contentBlurModifier = if (overlayBlur > 0.5.dp) Modifier.blur(overlayBlur) else Modifier

  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .then(contentBlurModifier)
        .statusBarsPadding()
        .navigationBarsPadding(),
    ) {
      if (isLandscape) {
        LandscapeClockLayout(
          state = state,
          snapshot = snapshot,
          activeMode = activeMode,
          currentTag = currentTag,
          goalFraction = goalFraction,
          onTapSide = triggerTap,
          onTogglePause = {
            if (state.settings.hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onTogglePause()
          },
          onRequestFinish = {
            val totalSession = snapshot.sessionFocusMs + snapshot.sessionBreakMs
            if (totalSession >= 60_000L) showFinishConfirm = true else onFinishSession()
          },
          onOpenTagPicker = { showTagSheet = true },
          onOpenModePicker = { showModeSheet = true },
          onEnterAod = onEnterAod,
          onOpenDay = onOpenDay,
          onOpenSettings = onOpenSettings,
        )
      } else {
        PortraitClockLayout(
          state = state,
          snapshot = snapshot,
          activeMode = activeMode,
          currentTag = currentTag,
          goalFraction = goalFraction,
          onTapSide = triggerTap,
          onTogglePause = {
            if (state.settings.hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onTogglePause()
          },
          onRequestFinish = {
            val totalSession = snapshot.sessionFocusMs + snapshot.sessionBreakMs
            if (totalSession >= 60_000L) showFinishConfirm = true else onFinishSession()
          },
          onOpenTagPicker = { showTagSheet = true },
          onOpenModePicker = { showModeSheet = true },
          onEnterAod = onEnterAod,
          onOpenDay = onOpenDay,
          onOpenSettings = onOpenSettings,
        )
      }
    }

    // One-time subtle onboarding hint for the hidden Always-On trigger
    if (showAodHint) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.36f))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
          ),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = colors.surfaceElevated,
          border = BorderStroke(1.dp, colors.border),
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        ) {
          Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "Always-On Modu",
              style = MaterialTheme.typography.headlineMedium.copy(fontSize = 19.sp),
              color = colors.inkPrimary,
            )
            Text(
              text = "En az şarjla masa saati gibi kullanmak için üst soldaki HAMLE yazısına dokun — ekran otomatik parlaklıklı saf siyah Always-On moduna geçer.",
              style = MaterialTheme.typography.bodyLarge,
              color = colors.inkSecondary,
            )
            Text(
              text = "Always-On modunda Odak/Mola geçişi tek dokunuşla sürer. Çıkmak için çift dokun veya geri kaydır.",
              style = MaterialTheme.typography.bodyMedium,
              color = colors.inkMuted,
            )
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
              horizontalArrangement = Arrangement.End,
            ) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.pair.focusActive,
                modifier = Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .clickable(onClick = onDismissAodHint),
              ) {
                Text(
                  text = "Anladım",
                  style = MaterialTheme.typography.labelLarge,
                  color = colors.pair.focusOnActive,
                  modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
              }
            }
          }
        }
      }
    }
  }

  if (showTagSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showTagSheet = false },
      sheetState = sheetState,
      containerColor = colors.surfaceElevated,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = "Ders / Etiket Seç",
          style = MaterialTheme.typography.titleMedium,
          color = colors.inkPrimary,
        )
        Text(
          text = "Odak sırasında etiket değiştirirsen önceki blok otomatik kaydedilir.",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.inkSecondary,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          state.tags.forEach { tag ->
            val selected = tag.id == currentTag.id
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (selected) colors.pair.focusActive else colors.surface,
              border = BorderStroke(
                width = 1.dp,
                color = if (selected) colors.pair.focusActive else colors.border,
              ),
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  onSelectTag(tag.id)
                  showTagSheet = false
                },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (selected) colors.pair.focusOnActive else Color(tag.colorHex)),
                )
                Text(
                  text = tag.name,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) colors.pair.focusOnActive else colors.inkPrimary,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showModeSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showModeSheet = false },
      sheetState = sheetState,
      containerColor = colors.surfaceElevated,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Saat Modu",
          style = MaterialTheme.typography.titleMedium,
          color = colors.inkPrimary,
        )
        TimerMode.entries.forEach { mode ->
          val selected = mode == activeMode
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (selected) colors.pair.focusMutedBg else colors.surface,
            border = BorderStroke(
              width = if (selected) 1.5.dp else 1.dp,
              color = if (selected) colors.pair.focusActive else colors.border,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .clickable {
                onSelectMode(mode)
                showModeSheet = false
              },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = mode.label,
                  style = MaterialTheme.typography.titleMedium,
                  color = colors.inkPrimary,
                )
                Text(
                  text = mode.shortHint,
                  style = MaterialTheme.typography.bodyMedium,
                  color = colors.inkSecondary,
                )
              }
              if (selected) {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = null,
                  tint = colors.pair.focusActive,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showFinishConfirm) {
    AlertDialog(
      onDismissRequest = { showFinishConfirm = false },
      containerColor = colors.surfaceElevated,
      title = {
        Text("Oturumu bitir?", color = colors.inkPrimary)
      },
      text = {
        Text(
          text = "Odak ${HamleAnalytics.formatHumanDuration(snapshot.sessionFocusMs)} ve " +
            "Mola ${HamleAnalytics.formatHumanDuration(snapshot.sessionBreakMs)} günlüğüne kaydedilecek.",
          color = colors.inkSecondary,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            showFinishConfirm = false
            onFinishSession()
          },
        ) {
          Text("Bitir ve Kaydet", color = colors.pair.focusActive, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showFinishConfirm = false }) {
          Text("Vazgeç", color = colors.inkSecondary)
        }
      },
    )
  }
}

@Composable
private fun PortraitClockLayout(
  state: HamleState,
  snapshot: LiveClockSnapshot,
  activeMode: TimerMode,
  currentTag: StudyTag,
  goalFraction: Float,
  onTapSide: (ClockSide) -> Unit,
  onTogglePause: () -> Unit,
  onRequestFinish: () -> Unit,
  onOpenTagPicker: () -> Unit,
  onOpenModePicker: () -> Unit,
  onEnterAod: () -> Unit,
  onOpenDay: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val active = state.activeSession

  val focusWeight by animateFloatAsState(
    targetValue = when {
      active == null || active.isPaused -> 1f
      active.activeSide == ClockSide.FOCUS -> 1.32f
      else -> 0.84f
    },
    animationSpec = spring(stiffness = Spring.StiffnessLow),
    label = "focusWeight",
  )
  val breakWeight by animateFloatAsState(
    targetValue = when {
      active == null || active.isPaused -> 1f
      active.activeSide == ClockSide.BREAK -> 1.32f
      else -> 0.84f
    },
    animationSpec = spring(stiffness = Spring.StiffnessLow),
    label = "breakWeight",
  )

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    ClockTopStrip(
      currentTag = currentTag,
      activeMode = activeMode,
      todayFocusMs = snapshot.todayFocusMs,
      dailyGoalMinutes = state.settings.dailyGoalMinutes,
      goalFraction = goalFraction,
      hasSession = active != null,
      isPaused = active?.isPaused ?: false,
      isLandscape = false,
      onOpenTagPicker = onOpenTagPicker,
      onOpenModePicker = onOpenModePicker,
      onTogglePause = onTogglePause,
      onRequestFinish = onRequestFinish,
      onEnterAod = onEnterAod,
      onOpenDay = onOpenDay,
      onOpenSettings = onOpenSettings,
    )

    ClockPad(
      side = ClockSide.FOCUS,
      isActive = active != null && !active.isPaused && active.activeSide == ClockSide.FOCUS,
      isPausedOnThisSide = active != null && active.isPaused && active.activeSide == ClockSide.FOCUS,
      hasSession = active != null,
      primaryDurationMs = if (active != null) snapshot.sessionFocusMs else snapshot.todayFocusMs,
      blockDurationMs = if (active?.activeSide == ClockSide.FOCUS) snapshot.currentBlockMs else 0L,
      secondaryLine = if (active != null) {
        "Bugün ${HamleAnalytics.formatHumanDuration(snapshot.todayFocusMs)} · ${currentTag.name}"
      } else {
        "Bugünkü odak · ${currentTag.name}"
      },
      targetMs = if (active?.activeSide == ClockSide.FOCUS) snapshot.targetDurationMs else null,
      isOverTarget = active?.activeSide == ClockSide.FOCUS && snapshot.isOverTarget,
      tapActiveToSwitch = state.settings.tapActiveToSwitch,
      compactDigits = false,
      modifier = Modifier
        .fillMaxWidth()
        .weight(focusWeight),
      onClick = { onTapSide(ClockSide.FOCUS) },
    )

    ClockPad(
      side = ClockSide.BREAK,
      isActive = active != null && !active.isPaused && active.activeSide == ClockSide.BREAK,
      isPausedOnThisSide = active != null && active.isPaused && active.activeSide == ClockSide.BREAK,
      hasSession = active != null,
      primaryDurationMs = if (active != null) snapshot.sessionBreakMs else snapshot.todayBreakMs,
      blockDurationMs = if (active?.activeSide == ClockSide.BREAK) snapshot.currentBlockMs else 0L,
      secondaryLine = if (active != null) {
        "Bugün mola ${HamleAnalytics.formatHumanDuration(snapshot.todayBreakMs)}"
      } else {
        "Bugünkü mola"
      },
      targetMs = if (active?.activeSide == ClockSide.BREAK) snapshot.targetDurationMs else null,
      isOverTarget = active?.activeSide == ClockSide.BREAK && snapshot.isOverTarget,
      tapActiveToSwitch = state.settings.tapActiveToSwitch,
      compactDigits = false,
      modifier = Modifier
        .fillMaxWidth()
        .weight(breakWeight),
      onClick = { onTapSide(ClockSide.BREAK) },
    )
  }
}

@Composable
private fun LandscapeClockLayout(
  state: HamleState,
  snapshot: LiveClockSnapshot,
  activeMode: TimerMode,
  currentTag: StudyTag,
  goalFraction: Float,
  onTapSide: (ClockSide) -> Unit,
  onTogglePause: () -> Unit,
  onRequestFinish: () -> Unit,
  onOpenTagPicker: () -> Unit,
  onOpenModePicker: () -> Unit,
  onEnterAod: () -> Unit,
  onOpenDay: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val active = state.activeSession

  Column(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    ClockTopStrip(
      currentTag = currentTag,
      activeMode = activeMode,
      todayFocusMs = snapshot.todayFocusMs,
      dailyGoalMinutes = state.settings.dailyGoalMinutes,
      goalFraction = goalFraction,
      hasSession = active != null,
      isPaused = active?.isPaused ?: false,
      isLandscape = true,
      onOpenTagPicker = onOpenTagPicker,
      onOpenModePicker = onOpenModePicker,
      onTogglePause = onTogglePause,
      onRequestFinish = onRequestFinish,
      onEnterAod = onEnterAod,
      onOpenDay = onOpenDay,
      onOpenSettings = onOpenSettings,
    )

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      ClockPad(
        side = ClockSide.FOCUS,
        isActive = active != null && !active.isPaused && active.activeSide == ClockSide.FOCUS,
        isPausedOnThisSide = active != null && active.isPaused && active.activeSide == ClockSide.FOCUS,
        hasSession = active != null,
        primaryDurationMs = if (active != null) snapshot.sessionFocusMs else snapshot.todayFocusMs,
        blockDurationMs = if (active?.activeSide == ClockSide.FOCUS) snapshot.currentBlockMs else 0L,
        secondaryLine = if (active != null) currentTag.name else "Bugünkü odak",
        targetMs = if (active?.activeSide == ClockSide.FOCUS) snapshot.targetDurationMs else null,
        isOverTarget = active?.activeSide == ClockSide.FOCUS && snapshot.isOverTarget,
        tapActiveToSwitch = state.settings.tapActiveToSwitch,
        compactDigits = true,
        modifier = Modifier
          .fillMaxHeight()
          .weight(1f),
        onClick = { onTapSide(ClockSide.FOCUS) },
      )

      ClockPad(
        side = ClockSide.BREAK,
        isActive = active != null && !active.isPaused && active.activeSide == ClockSide.BREAK,
        isPausedOnThisSide = active != null && active.isPaused && active.activeSide == ClockSide.BREAK,
        hasSession = active != null,
        primaryDurationMs = if (active != null) snapshot.sessionBreakMs else snapshot.todayBreakMs,
        blockDurationMs = if (active?.activeSide == ClockSide.BREAK) snapshot.currentBlockMs else 0L,
        secondaryLine = "Bugün ${HamleAnalytics.formatHumanDuration(snapshot.todayBreakMs)}",
        targetMs = if (active?.activeSide == ClockSide.BREAK) snapshot.targetDurationMs else null,
        isOverTarget = active?.activeSide == ClockSide.BREAK && snapshot.isOverTarget,
        tapActiveToSwitch = state.settings.tapActiveToSwitch,
        compactDigits = true,
        modifier = Modifier
          .fillMaxHeight()
          .weight(1f),
        onClick = { onTapSide(ClockSide.BREAK) },
      )
    }
  }
}

@Composable
private fun ClockTopStrip(
  currentTag: StudyTag,
  activeMode: TimerMode,
  todayFocusMs: Long,
  dailyGoalMinutes: Int,
  goalFraction: Float,
  hasSession: Boolean,
  isPaused: Boolean,
  isLandscape: Boolean,
  onOpenTagPicker: () -> Unit,
  onOpenModePicker: () -> Unit,
  onTogglePause: () -> Unit,
  onRequestFinish: () -> Unit,
  onEnterAod: () -> Unit,
  onOpenDay: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalHamleColors.current

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (isLandscape) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          HamleWordmarkTrigger(onEnterAod = onEnterAod)
          CompactTagPill(tag = currentTag, onClick = onOpenTagPicker)
          CompactModePill(mode = activeMode, onClick = onOpenModePicker)
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (hasSession) {
            InlineSessionControls(
              isPaused = isPaused,
              onTogglePause = onTogglePause,
              onRequestFinish = onRequestFinish,
            )
          }
          Text(
            text = "${HamleAnalytics.formatHumanDuration(todayFocusMs)} / ${HamleAnalytics.formatHumanDuration(dailyGoalMinutes * 60_000L)}",
            style = MaterialTheme.typography.labelLarge.copy(
              fontFamily = JetBrainsMono,
              fontSize = 11.sp,
            ),
            color = colors.inkSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
          )
          IconButton(onClick = onOpenDay, modifier = Modifier.size(34.dp)) {
            Icon(
              imageVector = Icons.Rounded.CalendarToday,
              contentDescription = "Günüm",
              tint = colors.inkSecondary,
              modifier = Modifier.size(19.dp),
            )
          }
          IconButton(onClick = onOpenSettings, modifier = Modifier.size(34.dp)) {
            Icon(
              imageVector = Icons.Rounded.Tune,
              contentDescription = "Ayarlar",
              tint = colors.inkSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    } else {
      // Portrait Row 1: Wordmark + Goal readout + Day/Settings icons
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        HamleWordmarkTrigger(onEnterAod = onEnterAod)

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "${HamleAnalytics.formatHumanDuration(todayFocusMs)} / ${HamleAnalytics.formatHumanDuration(dailyGoalMinutes * 60_000L)}",
            style = MaterialTheme.typography.labelLarge.copy(
              fontFamily = JetBrainsMono,
              fontSize = 11.sp,
            ),
            color = colors.inkSecondary,
            modifier = Modifier.padding(end = 4.dp),
          )
          IconButton(onClick = onOpenDay, modifier = Modifier.size(34.dp)) {
            Icon(
              imageVector = Icons.Rounded.CalendarToday,
              contentDescription = "Günüm",
              tint = colors.inkSecondary,
              modifier = Modifier.size(19.dp),
            )
          }
          IconButton(onClick = onOpenSettings, modifier = Modifier.size(34.dp)) {
            Icon(
              imageVector = Icons.Rounded.Tune,
              contentDescription = "Ayarlar",
              tint = colors.inkSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }

      // Portrait Row 2: Compact top category & mode selector + active session controls (when running)
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          CompactTagPill(tag = currentTag, onClick = onOpenTagPicker)
          CompactModePill(mode = activeMode, onClick = onOpenModePicker)
        }

        if (hasSession) {
          InlineSessionControls(
            isPaused = isPaused,
            onTogglePause = onTogglePause,
            onRequestFinish = onRequestFinish,
          )
        }
      }
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(3.dp)
        .clip(RoundedCornerShape(2.dp))
        .background(colors.surface),
    ) {
      val animatedGoal by animateFloatAsState(
        targetValue = goalFraction,
        animationSpec = tween(350),
        label = "goalBar",
      )
      Box(
        modifier = Modifier
          .fillMaxHeight()
          .fillMaxWidth(animatedGoal.coerceAtLeast(0.005f))
          .background(colors.pair.focusActive),
      )
    }
  }
}

@Composable
private fun HamleWordmarkTrigger(onEnterAod: () -> Unit) {
  val colors = LocalHamleColors.current
  // Subtle hidden trigger for Always-On Display (no explicit label)
  Text(
    text = "HAMLE",
    style = MaterialTheme.typography.titleMedium.copy(
      letterSpacing = 2.4.sp,
      fontWeight = FontWeight.Bold,
    ),
    color = colors.inkPrimary,
    modifier = Modifier
      .clip(RoundedCornerShape(8.dp))
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onEnterAod,
      )
      .padding(vertical = 4.dp, horizontal = 2.dp),
  )
}

@Composable
private fun CompactTagPill(
  tag: StudyTag,
  onClick: () -> Unit,
) {
  val colors = LocalHamleColors.current
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = colors.surfaceElevated,
    border = BorderStroke(1.dp, colors.border),
    modifier = Modifier
      .widthIn(max = 160.dp)
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier
          .size(8.dp)
          .clip(CircleShape)
          .background(Color(tag.colorHex)),
      )
      Text(
        text = tag.name,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
        color = colors.inkPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Icon(
        imageVector = Icons.Rounded.KeyboardArrowDown,
        contentDescription = "Kategori seç",
        tint = colors.inkSecondary,
        modifier = Modifier.size(14.dp),
      )
    }
  }
}

@Composable
private fun CompactModePill(
  mode: TimerMode,
  onClick: () -> Unit,
) {
  val colors = LocalHamleColors.current
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = colors.surface,
    border = BorderStroke(1.dp, colors.border.copy(alpha = 0.7f)),
    modifier = Modifier
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = mode.label,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
        color = colors.inkSecondary,
      )
      Icon(
        imageVector = Icons.Rounded.KeyboardArrowDown,
        contentDescription = "Mod değiştir",
        tint = colors.inkMuted,
        modifier = Modifier.size(14.dp),
      )
    }
  }
}

@Composable
private fun InlineSessionControls(
  isPaused: Boolean,
  onTogglePause: () -> Unit,
  onRequestFinish: () -> Unit,
) {
  val colors = LocalHamleColors.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(10.dp),
      color = colors.surfaceElevated,
      border = BorderStroke(1.dp, colors.border),
      modifier = Modifier
        .clip(RoundedCornerShape(10.dp))
        .clickable(onClick = onTogglePause),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Icon(
          imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
          contentDescription = if (isPaused) "Devam" else "Duraklat",
          tint = colors.inkPrimary,
          modifier = Modifier.size(16.dp),
        )
      }
    }

    Surface(
      shape = RoundedCornerShape(10.dp),
      color = colors.surfaceElevated,
      border = BorderStroke(1.dp, colors.border),
      modifier = Modifier
        .clip(RoundedCornerShape(10.dp))
        .clickable(onClick = onRequestFinish),
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Rounded.Stop,
          contentDescription = "Bitir",
          tint = colors.overtime,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
private fun ClockPad(
  side: ClockSide,
  isActive: Boolean,
  isPausedOnThisSide: Boolean,
  hasSession: Boolean,
  primaryDurationMs: Long,
  blockDurationMs: Long,
  secondaryLine: String,
  targetMs: Long?,
  isOverTarget: Boolean,
  tapActiveToSwitch: Boolean,
  compactDigits: Boolean,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val colors = LocalHamleColors.current
  val isFocus = side == ClockSide.FOCUS

  val targetBg = when {
    isActive && isFocus -> colors.pair.focusActive
    isActive && !isFocus -> colors.pair.breakActive
    isFocus -> colors.pair.focusMutedBg
    else -> colors.pair.breakMutedBg
  }
  val targetInk = when {
    isActive && isFocus -> colors.pair.focusOnActive
    isActive && !isFocus -> colors.pair.breakOnActive
    isFocus -> colors.pair.focusMutedInk
    else -> colors.pair.breakMutedInk
  }

  val bgColor by animateColorAsState(
    targetValue = targetBg,
    animationSpec = tween(220, easing = FastOutSlowInEasing),
    label = "padBg",
  )
  val inkColor by animateColorAsState(
    targetValue = targetInk,
    animationSpec = tween(220, easing = FastOutSlowInEasing),
    label = "padInk",
  )
  val plungerHeight by animateDpAsState(
    targetValue = if (isActive) 3.dp else 8.dp,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "plunger",
  )

  val digitsText = HamleAnalytics.formatClockDigits(primaryDurationMs)
  val digitSize = when {
    compactDigits && digitsText.length > 5 -> 44.sp
    compactDigits -> 58.sp
    digitsText.length > 5 -> 50.sp
    else -> 66.sp
  }

  val interactionSource = remember { MutableInteractionSource() }

  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth(0.32f)
        .height(plungerHeight)
        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
        .background(
          if (isActive) targetBg.copy(alpha = 0.85f)
          else colors.border,
        ),
    )

    Box(
      modifier = Modifier
        .fillMaxSize()
        .clip(RoundedCornerShape(24.dp))
        .background(bgColor)
        .border(
          width = if (isActive) 2.dp else 1.dp,
          color = if (isActive) inkColor.copy(alpha = 0.22f) else colors.border,
          shape = RoundedCornerShape(24.dp),
        )
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = onClick,
        )
        .padding(horizontal = 22.dp, vertical = 18.dp),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .align(Alignment.TopStart),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          // Static dot (zero continuous GPU animation for minimal battery draw)
          Box(
            modifier = Modifier
              .size(9.dp)
              .clip(CircleShape)
              .background(
                when {
                  isActive -> inkColor
                  isPausedOnThisSide -> inkColor.copy(alpha = 0.45f)
                  else -> inkColor.copy(alpha = 0.22f)
                },
              ),
          )
          Text(
            text = if (isFocus) "ODAK" else "MOLA",
            style = MaterialTheme.typography.labelLarge.copy(
              letterSpacing = 2.sp,
              fontWeight = FontWeight.Bold,
            ),
            color = inkColor,
          )
          if (isActive || isPausedOnThisSide) {
            Text(
              text = if (isActive) "· ÇALIŞIYOR" else "· DURAKLATILDI",
              style = MaterialTheme.typography.labelSmall,
              color = inkColor.copy(alpha = 0.78f),
            )
          }
        }

        if (targetMs != null) {
          val badgeBg = if (isOverTarget) colors.overtime else inkColor.copy(alpha = 0.16f)
          val badgeText = if (isOverTarget) {
            "+${HamleAnalytics.formatClockDigits(blockDurationMs - targetMs)} AŞIM"
          } else {
            "Hedef ${HamleAnalytics.formatHumanDuration(targetMs)}"
          }
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = badgeBg,
          ) {
            Text(
              text = badgeText,
              style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
              color = if (isOverTarget) Color.White else inkColor,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      Column(
        modifier = Modifier.align(Alignment.Center),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = digitsText,
          style = MaterialTheme.typography.displayLarge.copy(
            fontSize = digitSize,
            lineHeight = (digitSize.value + 4f).sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
          ),
          color = inkColor,
          maxLines = 1,
        )
        if (isActive && blockDurationMs > 0L && blockDurationMs != primaryDurationMs) {
          Text(
            text = "Bu blok ${HamleAnalytics.formatClockDigits(blockDurationMs)}",
            style = MaterialTheme.typography.labelLarge.copy(
              fontFamily = JetBrainsMono,
              fontSize = 12.sp,
            ),
            color = inkColor.copy(alpha = 0.75f),
          )
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .align(Alignment.BottomStart),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = secondaryLine,
            style = MaterialTheme.typography.bodyMedium,
            color = inkColor.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          val actionHint = when {
            !hasSession -> "Başlat"
            isPausedOnThisSide -> "Devam et"
            isActive && tapActiveToSwitch -> if (isFocus) "Bas → Mola" else "Bas → Odak"
            isActive -> ""
            else -> if (isFocus) "Dokun → Odak" else "Dokun → Mola"
          }
          if (actionHint.isNotEmpty()) {
            Text(
              text = actionHint,
              style = MaterialTheme.typography.labelSmall,
              color = inkColor.copy(alpha = 0.7f),
            )
          }
        }

        if (isActive) {
          val barProgress = if (targetMs != null && targetMs > 0L) {
            (blockDurationMs.toFloat() / targetMs.toFloat()).coerceIn(0f, 1f)
          } else {
            ((blockDurationMs % 60_000L).toFloat() / 60_000f).coerceIn(0f, 1f)
          }
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(3.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(inkColor.copy(alpha = 0.2f)),
          ) {
            Box(
              modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(barProgress.coerceAtLeast(0.01f))
                .background(if (isOverTarget) colors.overtime else inkColor.copy(alpha = 0.85f)),
            )
          }
        }
      }
    }
  }
}
