package com.salihkartal.hamle.wear

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WatchClockState(
  val hasActive: Boolean = false,
  val isFocus: Boolean = true,
  val isPaused: Boolean = false,
  val segmentStartedAtMs: Long = 0L,
  val tagName: String = "Genel",
  val sessionFocusBaseMs: Long = 0L,
  val sessionBreakBaseMs: Long = 0L,
  val switchCount: Int = 0,
  val focusColorArgb: Int = DEFAULT_FOCUS_ARGB,
  val breakColorArgb: Int = DEFAULT_BREAK_ARGB,
  val updatedAtMs: Long = 0L,
) {
  companion object {
    const val DEFAULT_FOCUS_ARGB = 0xFF0E855B.toInt()
    const val DEFAULT_BREAK_ARGB = 0xFFD9481E.toInt()
  }
}

object WatchStateStore {
  private const val PREFS_NAME = "hamle_watch_state"

  private val _state = MutableStateFlow(WatchClockState())
  val state: StateFlow<WatchClockState> = _state.asStateFlow()

  @Volatile
  private var loaded = false

  fun read(context: Context): WatchClockState {
    if (!loaded) {
      val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val restored = WatchClockState(
        hasActive = prefs.getBoolean("hasActive", false),
        isFocus = prefs.getBoolean("isFocus", true),
        isPaused = prefs.getBoolean("isPaused", false),
        segmentStartedAtMs = prefs.getLong("segmentStartedAtMs", 0L),
        tagName = prefs.getString("tagName", "Genel") ?: "Genel",
        sessionFocusBaseMs = prefs.getLong("sessionFocusBaseMs", 0L),
        sessionBreakBaseMs = prefs.getLong("sessionBreakBaseMs", 0L),
        switchCount = prefs.getInt("switchCount", 0),
        focusColorArgb = prefs.getInt("focusColorArgb", WatchClockState.DEFAULT_FOCUS_ARGB),
        breakColorArgb = prefs.getInt("breakColorArgb", WatchClockState.DEFAULT_BREAK_ARGB),
        updatedAtMs = prefs.getLong("updatedAtMs", 0L),
      )
      _state.value = restored
      loaded = true
    }
    return _state.value
  }

  fun save(context: Context, next: WatchClockState) {
    loaded = true
    _state.value = next
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putBoolean("hasActive", next.hasActive)
      .putBoolean("isFocus", next.isFocus)
      .putBoolean("isPaused", next.isPaused)
      .putLong("segmentStartedAtMs", next.segmentStartedAtMs)
      .putString("tagName", next.tagName)
      .putLong("sessionFocusBaseMs", next.sessionFocusBaseMs)
      .putLong("sessionBreakBaseMs", next.sessionBreakBaseMs)
      .putInt("switchCount", next.switchCount)
      .putInt("focusColorArgb", next.focusColorArgb)
      .putInt("breakColorArgb", next.breakColorArgb)
      .putLong("updatedAtMs", next.updatedAtMs)
      .apply()
  }
}
