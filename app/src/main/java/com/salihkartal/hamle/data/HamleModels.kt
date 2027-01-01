package com.salihkartal.hamle.data

import kotlinx.serialization.Serializable

@Serializable
enum class ClockSide {
  FOCUS,
  BREAK,
}

@Serializable
enum class TimerMode(val label: String, val shortHint: String) {
  FREE("Serbest", "İki saat de yukarı sayar"),
  FLOWTIME("Akış", "Odak serbest, mola odak oranına göre önerilir"),
  POMODORO("Pomodoro", "Hedef süreler gösterilir, aşım da ölçülür"),
}

@Serializable
enum class ThemeMode(val label: String) {
  SYSTEM("Sistem"),
  LIGHT("Açık"),
  DARK("Koyu"),
}

@Serializable
enum class ColorPairId(val label: String) {
  FOREST_CLAY("Zümrüt & Mercan"),
  COBALT_AMBER("Kobalt & Kehribar"),
  INK_VERMILION("Çivit & Kızıl"),
  SAGE_ROSE("Turkuaz & Mürdüm"),
}

@Serializable
data class StudyTag(
  val id: String,
  val name: String,
  val colorHex: Long,
)

@Serializable
data class TimeSegment(
  val id: String,
  val sessionId: String,
  val side: ClockSide,
  val tagId: String? = null,
  val startMs: Long,
  val endMs: Long,
) {
  val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

@Serializable
data class ActiveSession(
  val sessionId: String,
  val mode: TimerMode,
  val activeSide: ClockSide,
  val activeTagId: String,
  val segmentStartedAtMs: Long,
  val isPaused: Boolean = false,
  val pausedAtMs: Long? = null,
  val lastFocusBlockMs: Long = 0L,
  val switchCount: Int = 0,
)

@Serializable
data class HamleSettings(
  val themeMode: ThemeMode = ThemeMode.SYSTEM,
  val colorPair: ColorPairId = ColorPairId.FOREST_CLAY,
  val dailyGoalMinutes: Int = 480,
  val defaultMode: TimerMode = TimerMode.FREE,
  val pomodoroFocusMinutes: Int = 50,
  val pomodoroBreakMinutes: Int = 10,
  val flowtimeBreakDivisor: Int = 5,
  val keepScreenOn: Boolean = true,
  val hapticEnabled: Boolean = true,
  val clickSoundEnabled: Boolean = true,
  val liveNotificationEnabled: Boolean = true,
  val tapActiveToSwitch: Boolean = false,
  val autoClosePausedHours: Int = 4,
  val aodShowSeconds: Boolean = false,
  val aodAutoBrightness: Boolean = true,
  val aodBrightnessPercent: Int = 8,
  val hasSeenAodHint: Boolean = false,
  val hasPromptedNotificationPermission: Boolean = false,
)

@Serializable
data class HamleState(
  val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
  val settings: HamleSettings = HamleSettings(),
  val tags: List<StudyTag> = defaultStudyTags(),
  val selectedTagId: String = DEFAULT_TAG_ID,
  val activeSession: ActiveSession? = null,
  val segments: List<TimeSegment> = emptyList(),
) {
  companion object {
    const val CURRENT_SCHEMA_VERSION = 1
    const val DEFAULT_TAG_ID = "general"

    fun defaultStudyTags(): List<StudyTag> = listOf(
      StudyTag(id = DEFAULT_TAG_ID, name = "Genel", colorHex = 0xFF2B6E57),
      StudyTag(id = "anatomi", name = "Anatomi", colorHex = 0xFFC05640),
      StudyTag(id = "histoloji", name = "Histoloji", colorHex = 0xFF7B4B94),
      StudyTag(id = "fizyoloji", name = "Fizyoloji", colorHex = 0xFF2563A6),
      StudyTag(id = "biyokimya", name = "Biyokimya", colorHex = 0xFFB87A1E),
    )

    val TAG_PALETTE: List<Long> = listOf(
      0xFF2B6E57,
      0xFFC05640,
      0xFF2563A6,
      0xFF7B4B94,
      0xFFB87A1E,
      0xFF2E7D87,
      0xFF9E4B63,
      0xFF556B2F,
    )
  }
}

sealed interface HamleAction {
  data class TapSide(val side: ClockSide, val nowMs: Long) : HamleAction
  data class TogglePause(val nowMs: Long) : HamleAction
  data class FinishSession(val nowMs: Long) : HamleAction
  data class SelectTag(val tagId: String, val nowMs: Long) : HamleAction
  data class SetMode(val mode: TimerMode) : HamleAction
  data class AutoCloseStalePause(val nowMs: Long) : HamleAction
  data class UpdateSettings(val transform: (HamleSettings) -> HamleSettings) : HamleAction
  data class AddTag(val name: String, val colorHex: Long) : HamleAction
  data class DeleteTag(val tagId: String) : HamleAction
  data class UpdateSegment(
    val segmentId: String,
    val side: ClockSide,
    val tagId: String?,
    val startMs: Long,
    val endMs: Long,
  ) : HamleAction
  data class DeleteSegment(val segmentId: String) : HamleAction
  data class DeleteSession(val sessionId: String) : HamleAction
  data class AddManualSegment(
    val side: ClockSide,
    val tagId: String?,
    val startMs: Long,
    val endMs: Long,
  ) : HamleAction
  data class ImportState(val imported: HamleState) : HamleAction
}
