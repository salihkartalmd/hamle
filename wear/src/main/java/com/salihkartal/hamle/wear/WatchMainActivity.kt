package com.salihkartal.hamle.wear

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale

private val WatchMono = FontFamily(
  Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
  Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
)

private val WatchSans = FontFamily(
  Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
)

class WatchMainActivity : ComponentActivity() {

  private val isVisibleState = mutableStateOf(true)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    WatchStateStore.read(this)

    setContent {
      val visible by isVisibleState
      WatchClockScreen(isVisible = visible)
    }
  }

  override fun onStart() {
    super.onStart()
    isVisibleState.value = true
    WatchPhoneMessenger.hydrateFromCachedDataItem(this)
    WatchPhoneMessenger.sendAction(this, WatchPhoneMessenger.CMD_SYNC_REQUEST)
  }

  override fun onStop() {
    isVisibleState.value = false
    super.onStop()
  }
}

@Composable
private fun WatchClockScreen(isVisible: Boolean) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val state by WatchStateStore.state.collectAsState()
  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

  val permLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      WatchClockService.sync(context, state)
    }
  }

  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      !WatchClockService.hasNotificationPermission(context)
    ) {
      permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    } else if (state.hasActive) {
      WatchClockService.sync(context, state)
    }
  }

  // Tick ONLY while watch UI is visible AND session is actively running (0% wakeups otherwise)
  LaunchedEffect(isVisible, state.hasActive, state.isPaused) {
    nowMs = System.currentTimeMillis()
    if (!isVisible || !state.hasActive || state.isPaused) return@LaunchedEffect
    while (isActive) {
      nowMs = System.currentTimeMillis()
      val remaining = 1_000L - (nowMs % 1_000L)
      delay(remaining.coerceIn(50L, 1_000L))
    }
  }

  val focusColor = Color(state.focusColorArgb)
  val breakColor = Color(state.breakColorArgb)
  val activeColor = if (state.isFocus) focusColor else breakColor
  val surfaceDark = Color(0xFF1A1D1B)

  val runningBlockMs = if (state.hasActive && !state.isPaused && state.segmentStartedAtMs > 0L) {
    (nowMs - state.segmentStartedAtMs).coerceAtLeast(0L)
  } else {
    0L
  }
  val totalFocusMs = state.sessionFocusBaseMs + if (state.hasActive && state.isFocus) runningBlockMs else 0L
  val totalBreakMs = state.sessionBreakBaseMs + if (state.hasActive && !state.isFocus) runningBlockMs else 0L
  val primaryMs = if (state.isFocus) totalFocusMs else totalBreakMs

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black)
      .padding(horizontal = 16.dp, vertical = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    if (!state.hasActive) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "HAMLE",
          fontFamily = WatchSans,
          fontSize = 12.sp,
          letterSpacing = 2.4.sp,
          color = Color(0xFF8C8980),
        )
        Text(
          text = "Oturum yok",
          fontFamily = WatchSans,
          fontSize = 14.sp,
          color = Color(0xFFE5E2DA),
        )
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(focusColor)
            .clickable {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              WatchPhoneMessenger.sendAction(context, WatchPhoneMessenger.CMD_START_FOCUS)
            }
            .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
          Text(
            text = "Odak Başlat",
            fontFamily = WatchSans,
            fontSize = 13.sp,
            color = Color(0xFFF5F4EE),
          )
        }
      }
    } else {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        // Active side + tag pill
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Box(
            modifier = Modifier
              .size(7.dp)
              .clip(CircleShape)
              .background(if (state.isPaused) Color(0xFF6B6A64) else activeColor),
          )
          Text(
            text = when {
              state.isPaused -> "DURAK · ${state.tagName}"
              state.isFocus -> "ODAK · ${state.tagName}"
              else -> "MOLA"
            },
            fontFamily = WatchSans,
            fontSize = 11.sp,
            letterSpacing = 1.sp,
            color = Color(0xFFB8B5AC),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Large live tabular chronometer
        val digits = formatWatchDigits(primaryMs)
        Text(
          text = digits,
          fontFamily = WatchMono,
          fontWeight = FontWeight.Bold,
          fontSize = if (digits.length > 5) 28.sp else 36.sp,
          color = Color(0xFFF4F1E8),
          maxLines = 1,
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
          text = if (state.isFocus) {
            "Mola ${formatWatchCompact(totalBreakMs)}"
          } else {
            "Odak ${formatWatchCompact(totalFocusMs)}"
          },
          fontFamily = WatchMono,
          fontSize = 11.sp,
          color = Color(0xFF828078),
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Primary one-tap side switch button
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (state.isFocus) breakColor else focusColor)
            .clickable {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              WatchPhoneMessenger.sendAction(context, WatchPhoneMessenger.CMD_SWITCH)
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
          Text(
            text = if (state.isFocus) "Molaya Geç" else "Odağa Geç",
            fontFamily = WatchSans,
            fontSize = 12.sp,
            color = Color(0xFFF9F7F2),
          )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Compact secondary Pause + Finish round buttons
        Row(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(surfaceDark)
              .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                WatchPhoneMessenger.sendAction(context, WatchPhoneMessenger.CMD_PAUSE)
              },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (state.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
              contentDescription = if (state.isPaused) "Devam" else "Duraklat",
              tint = Color(0xFFEBE8DF),
              modifier = Modifier.size(18.dp),
            )
          }

          Box(
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(surfaceDark)
              .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                WatchPhoneMessenger.sendAction(context, WatchPhoneMessenger.CMD_FINISH)
              },
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Stop,
              contentDescription = "Bitir",
              tint = Color(0xFFF05A47),
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}

private fun formatWatchDigits(durationMs: Long): String {
  val totalSec = (durationMs.coerceAtLeast(0L)) / 1_000L
  val h = totalSec / 3600L
  val m = (totalSec % 3600L) / 60L
  val s = totalSec % 60L
  return if (h > 0L) {
    String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
  } else {
    String.format(Locale.US, "%02d:%02d", m, s)
  }
}

private fun formatWatchCompact(durationMs: Long): String {
  val totalMin = (durationMs.coerceAtLeast(0L)) / 60_000L
  val h = totalMin / 60L
  val m = totalMin % 60L
  return when {
    h > 0L && m > 0L -> "${h}s ${m}d"
    h > 0L -> "${h}s"
    else -> "${m}d"
  }
}
