package com.salihkartal.hamle.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class LiveClockSnapshot(
  val sessionFocusMs: Long,
  val sessionBreakMs: Long,
  val currentBlockMs: Long,
  val todayFocusMs: Long,
  val todayBreakMs: Long,
  val activeSide: ClockSide?,
  val isPaused: Boolean,
  val targetDurationMs: Long?,
  val isOverTarget: Boolean,
)

data class DayTimelineSlice(
  val segmentId: String,
  val side: ClockSide,
  val tagId: String?,
  val startMs: Long,
  val endMs: Long,
  val startMinuteOfDay: Float,
  val endMinuteOfDay: Float,
  val isLive: Boolean = false,
) {
  val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

data class TagBreakdown(
  val tag: StudyTag,
  val durationMs: Long,
  val fraction: Float,
)

data class DaySummary(
  val date: LocalDate,
  val focusMs: Long,
  val breakMs: Long,
  val slices: List<DayTimelineSlice>,
  val tagBreakdowns: List<TagBreakdown>,
) {
  val totalMs: Long get() = focusMs + breakMs
  val focusRatio: Float get() = if (totalMs > 0L) focusMs.toFloat() / totalMs.toFloat() else 0f
}

object HamleAnalytics {

  fun computeLiveClock(
    state: HamleState,
    nowMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): LiveClockSnapshot {
    val active = state.activeSession
    val currentBlockMs = if (active != null && !active.isPaused) {
      (nowMs - active.segmentStartedAtMs).coerceAtLeast(0L)
    } else {
      0L
    }

    var sessionFocusMs = 0L
    var sessionBreakMs = 0L
    if (active != null) {
      state.segments.forEach { seg ->
        if (seg.sessionId == active.sessionId) {
          if (seg.side == ClockSide.FOCUS) sessionFocusMs += seg.durationMs
          else sessionBreakMs += seg.durationMs
        }
      }
      if (!active.isPaused) {
        if (active.activeSide == ClockSide.FOCUS) sessionFocusMs += currentBlockMs
        else sessionBreakMs += currentBlockMs
      }
    }

    val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
    val todaySummary = summarizeDay(state, today, nowMs, zoneId)

    val targetMs: Long? = when {
      active == null -> null
      active.mode == TimerMode.POMODORO -> {
        val mins = if (active.activeSide == ClockSide.FOCUS) {
          state.settings.pomodoroFocusMinutes
        } else {
          state.settings.pomodoroBreakMinutes
        }
        mins.coerceAtLeast(1) * 60_000L
      }
      active.mode == TimerMode.FLOWTIME && active.activeSide == ClockSide.BREAK -> {
        val divisor = state.settings.flowtimeBreakDivisor.coerceIn(2, 10)
        val recommended = (active.lastFocusBlockMs / divisor).coerceAtLeast(60_000L)
        if (active.lastFocusBlockMs > 0L) recommended else 5 * 60_000L
      }
      else -> null
    }

    val isOverTarget = targetMs != null && currentBlockMs > targetMs

    return LiveClockSnapshot(
      sessionFocusMs = sessionFocusMs,
      sessionBreakMs = sessionBreakMs,
      currentBlockMs = currentBlockMs,
      todayFocusMs = todaySummary.focusMs,
      todayBreakMs = todaySummary.breakMs,
      activeSide = active?.activeSide,
      isPaused = active?.isPaused ?: false,
      targetDurationMs = targetMs,
      isOverTarget = isOverTarget,
    )
  }

  fun summarizeDay(
    state: HamleState,
    date: LocalDate,
    nowMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): DaySummary {
    val dayStartMs = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
    val dayEndMs = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

    val slices = mutableListOf<DayTimelineSlice>()
    var focusMs = 0L
    var breakMs = 0L
    val tagTotals = mutableMapOf<String, Long>()

    fun processSegment(
      id: String,
      side: ClockSide,
      tagId: String?,
      startMs: Long,
      endMs: Long,
      isLive: Boolean,
    ) {
      val clampedStart = maxOf(startMs, dayStartMs)
      val clampedEnd = minOf(endMs, dayEndMs)
      if (clampedEnd <= clampedStart) return

      val dur = clampedEnd - clampedStart
      if (side == ClockSide.FOCUS) {
        focusMs += dur
        val key = tagId ?: HamleState.DEFAULT_TAG_ID
        tagTotals[key] = (tagTotals[key] ?: 0L) + dur
      } else {
        breakMs += dur
      }

      val startMin = (clampedStart - dayStartMs).toFloat() / 60_000f
      val endMin = (clampedEnd - dayStartMs).toFloat() / 60_000f
      slices += DayTimelineSlice(
        segmentId = id,
        side = side,
        tagId = tagId,
        startMs = clampedStart,
        endMs = clampedEnd,
        startMinuteOfDay = startMin,
        endMinuteOfDay = endMin,
        isLive = isLive,
      )
    }

    state.segments.forEach { seg ->
      processSegment(seg.id, seg.side, seg.tagId, seg.startMs, seg.endMs, isLive = false)
    }

    val active = state.activeSession
    if (active != null && !active.isPaused && nowMs > active.segmentStartedAtMs) {
      processSegment(
        id = "live-${active.sessionId}",
        side = active.activeSide,
        tagId = if (active.activeSide == ClockSide.FOCUS) active.activeTagId else null,
        startMs = active.segmentStartedAtMs,
        endMs = nowMs,
        isLive = true,
      )
    }

    val tagMap = state.tags.associateBy { it.id }
    val breakdowns = tagTotals.entries
      .sortedByDescending { it.value }
      .map { (tagId, dur) ->
        val tag = tagMap[tagId] ?: StudyTag(tagId, "Diğer", 0xFF6B7280)
        TagBreakdown(
          tag = tag,
          durationMs = dur,
          fraction = if (focusMs > 0L) dur.toFloat() / focusMs.toFloat() else 0f,
        )
      }

    return DaySummary(
      date = date,
      focusMs = focusMs,
      breakMs = breakMs,
      slices = slices.sortedBy { it.startMs },
      tagBreakdowns = breakdowns,
    )
  }

  fun summarizeLast7Days(
    state: HamleState,
    endDate: LocalDate,
    nowMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): List<DaySummary> = (6 downTo 0).map { offset ->
    summarizeDay(state, endDate.minusDays(offset.toLong()), nowMs, zoneId)
  }

  fun formatClockDigits(durationMs: Long): String {
    val totalSec = (durationMs.coerceAtLeast(0L)) / 1_000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
      String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
  }

  fun formatFullHms(durationMs: Long): String {
    val totalSec = (durationMs.coerceAtLeast(0L)) / 1_000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
  }

  fun formatHumanDuration(durationMs: Long): String {
    val totalMin = (durationMs.coerceAtLeast(0L)) / 60_000L
    val hours = totalMin / 60L
    val minutes = totalMin % 60L
    return when {
      hours > 0L && minutes > 0L -> "${hours}s ${minutes}d"
      hours > 0L -> "${hours}s"
      totalMin > 0L -> "${minutes}d"
      durationMs >= 1_000L -> "${durationMs / 1_000L} sn"
      else -> "0d"
    }
  }

  fun formatClockTime(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
    val formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("tr-TR"))
    return Instant.ofEpochMilli(epochMs).atZone(zoneId).format(formatter)
  }

  fun exportCsv(state: HamleState, zoneId: ZoneId = ZoneId.systemDefault()): String {
    val tagMap = state.tags.associateBy { it.id }
    val dtFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)
    val sb = StringBuilder()
    sb.appendLine("id,session_id,side,tag,start_time,end_time,duration_seconds")
    state.segments.forEach { seg ->
      val startStr = Instant.ofEpochMilli(seg.startMs).atZone(zoneId).format(dtFmt)
      val endStr = Instant.ofEpochMilli(seg.endMs).atZone(zoneId).format(dtFmt)
      val tagName = seg.tagId?.let { tagMap[it]?.name ?: it } ?: ""
      val escapedTag = "\"${tagName.replace("\"", "\"\"")}\""
      sb.appendLine("${seg.id},${seg.sessionId},${seg.side.name},$escapedTag,$startStr,$endStr,${seg.durationMs / 1000L}")
    }
    return sb.toString()
  }
}
