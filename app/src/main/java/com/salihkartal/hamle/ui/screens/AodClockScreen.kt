package com.salihkartal.hamle.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.salihkartal.hamle.data.ClockSide
import com.salihkartal.hamle.data.HamleAnalytics
import com.salihkartal.hamle.data.HamleState
import com.salihkartal.hamle.ui.theme.JetBrainsMono
import com.salihkartal.hamle.ui.theme.LocalHamleColors
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * True-black AMOLED Always-On Display mode:
 * - #000000 background (pixels physically off)
 * - Zero continuous animations; minute-aligned burn-in pixel shift
 * - Single tap on Focus / Break half switches sides without leaving AOD
 * - Double tap anywhere or system Back exits cleanly
 */
@Composable
fun AodClockScreen(
  state: HamleState,
  nowMs: Long,
  isLandscape: Boolean,
  onTapSide: (ClockSide) -> Unit,
  onExit: () -> Unit,
) {
  BackHandler(onBack = onExit)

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
  val currentTagId = active?.activeTagId ?: state.selectedTagId
  val tagName = state.tags.firstOrNull { it.id == currentTagId }?.name ?: "Genel"

  // Burn-in protection: slow pixel drift every minute within ±10 px radius
  val minuteStep = (nowMs / 60_000L) % 16L
  val angle = (minuteStep.toDouble() / 16.0) * 2.0 * PI
  val shiftX = (cos(angle) * 14.0).roundToInt()
  val shiftY = (sin(angle) * 14.0).roundToInt()

  val focusDuration = if (active != null) snapshot.sessionFocusMs else snapshot.todayFocusMs
  val breakDuration = if (active != null) snapshot.sessionBreakMs else snapshot.todayBreakMs
  val showSeconds = state.settings.aodShowSeconds

  val focusActive = active != null && !active.isPaused && active.activeSide == ClockSide.FOCUS
  val breakActive = active != null && !active.isPaused && active.activeSide == ClockSide.BREAK

  val triggerTap: (ClockSide) -> Unit = { side ->
    if (state.settings.hapticEnabled) {
      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    onTapSide(side)
  }

  val activeInk = Color(0xFFD0CEC7)
  val dimInk = Color(0xFF42423E)
  val hairline = Color(0xFF1A1A18)
  val focusDot = colors.pair.focusActive.copy(alpha = 0.85f)
  val breakDot = colors.pair.breakActive.copy(alpha = 0.85f)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black),
  ) {
    if (isLandscape) {
      Row(
        modifier = Modifier
          .fillMaxSize()
          .offset { IntOffset(shiftX, shiftY) },
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AodHalf(
          label = if (focusActive) "ODAK · $tagName" else "ODAK",
          digits = formatAodDigits(focusDuration, showSeconds),
          isActive = focusActive,
          isPaused = active?.isPaused == true && active.activeSide == ClockSide.FOCUS,
          dotColor = focusDot,
          activeInk = activeInk,
          dimInk = dimInk,
          large = true,
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
          onTap = { triggerTap(ClockSide.FOCUS) },
          onDoubleTap = onExit,
        )
        Box(
          modifier = Modifier
            .width(1.dp)
            .fillMaxHeight(0.45f)
            .background(hairline),
        )
        AodHalf(
          label = "MOLA",
          digits = formatAodDigits(breakDuration, showSeconds),
          isActive = breakActive,
          isPaused = active?.isPaused == true && active.activeSide == ClockSide.BREAK,
          dotColor = breakDot,
          activeInk = activeInk,
          dimInk = dimInk,
          large = true,
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
          onTap = { triggerTap(ClockSide.BREAK) },
          onDoubleTap = onExit,
        )
      }
    } else {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .offset { IntOffset(shiftX, shiftY) },
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        AodHalf(
          label = if (focusActive) "ODAK · $tagName" else "ODAK",
          digits = formatAodDigits(focusDuration, showSeconds),
          isActive = focusActive,
          isPaused = active?.isPaused == true && active.activeSide == ClockSide.FOCUS,
          dotColor = focusDot,
          activeInk = activeInk,
          dimInk = dimInk,
          large = false,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          onTap = { triggerTap(ClockSide.FOCUS) },
          onDoubleTap = onExit,
        )
        Box(
          modifier = Modifier
            .fillMaxWidth(0.36f)
            .height(1.dp)
            .background(hairline),
        )
        AodHalf(
          label = "MOLA",
          digits = formatAodDigits(breakDuration, showSeconds),
          isActive = breakActive,
          isPaused = active?.isPaused == true && active.activeSide == ClockSide.BREAK,
          dotColor = breakDot,
          activeInk = activeInk,
          dimInk = dimInk,
          large = false,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          onTap = { triggerTap(ClockSide.BREAK) },
          onDoubleTap = onExit,
        )
      }
    }

    // Ultra-subtle wall clock & daily goal whisper at bottom
    Text(
      text = "${HamleAnalytics.formatClockTime(nowMs)}  ·  ${HamleAnalytics.formatHumanDuration(snapshot.todayFocusMs)} / ${HamleAnalytics.formatHumanDuration(state.settings.dailyGoalMinutes * 60_000L)}",
      style = MaterialTheme.typography.labelSmall.copy(
        fontFamily = JetBrainsMono,
        fontSize = 11.sp,
      ),
      color = Color(0xFF474743),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 18.dp)
        .offset { IntOffset(shiftX / 2, shiftY / 2) },
    )
  }
}

@Composable
private fun AodHalf(
  label: String,
  digits: String,
  isActive: Boolean,
  isPaused: Boolean,
  dotColor: Color,
  activeInk: Color,
  dimInk: Color,
  large: Boolean,
  modifier: Modifier = Modifier,
  onTap: () -> Unit,
  onDoubleTap: () -> Unit,
) {
  val ink = if (isActive) activeInk else dimInk
  val digitSize = when {
    digits.length > 5 && large -> 46.sp
    digits.length > 5 -> 50.sp
    large -> 64.sp
    else -> 68.sp
  }

  Box(
    modifier = modifier.pointerInput(Unit) {
      detectTapGestures(
        onTap = { onTap() },
        onDoubleTap = { onDoubleTap() },
      )
    },
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
      ) {
        if (isActive || isPaused) {
          Box(
            modifier = Modifier
              .size(7.dp)
              .clip(CircleShape)
              .background(if (isActive) dotColor else dimInk),
          )
        }
        Text(
          text = if (isPaused) "$label · DURAK" else label,
          style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
          color = if (isActive) ink.copy(alpha = 0.78f) else dimInk,
        )
      }

      Text(
        text = digits,
        style = MaterialTheme.typography.displayLarge.copy(
          fontSize = digitSize,
          lineHeight = (digitSize.value + 4f).sp,
          fontFamily = JetBrainsMono,
          fontWeight = FontWeight.Medium,
          fontFeatureSettings = "tnum",
        ),
        color = ink,
        maxLines = 1,
      )
    }
  }
}

private fun formatAodDigits(durationMs: Long, showSeconds: Boolean): String {
  if (showSeconds) {
    return HamleAnalytics.formatClockDigits(durationMs)
  }
  val totalMinutes = (durationMs.coerceAtLeast(0L)) / 60_000L
  val hours = totalMinutes / 60L
  val minutes = totalMinutes % 60L
  return String.format(Locale.US, "%02d:%02d", hours, minutes)
}
