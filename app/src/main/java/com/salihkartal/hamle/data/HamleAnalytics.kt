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
  val sessionId: String,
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

data class DaySessionGroup(
  val sessionId: String,
  val startMs: Long,
  val endMs: Long,
  val focusMs: Long,
  val breakMs: Long,
  val primaryTagId: String?,
  val tagIds: List<String>,
  val slices: List<DayTimelineSlice>,
  val isLive: Boolean = false,
  val isManual: Boolean = false,
) {
  val totalMs: Long get() = focusMs + breakMs
  val focusRatio: Float get() = if (totalMs > 0L) focusMs.toFloat() / totalMs.toFloat() else 0f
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
  val sessions: List<DaySessionGroup>,
  val tagBreakdowns: List<TagBreakdown>,
) {
  val totalMs: Long get() = focusMs + breakMs
  val focusRatio: Float get() = if (totalMs > 0L) focusMs.toFloat() / totalMs.toFloat() else 0f
}

data class ClockStaticBaseline(
  val dayStartMs: Long,
  val dayEndMs: Long,
  val closedSessionFocusMs: Long,
  val closedSessionBreakMs: Long,
  val closedTodayFocusMs: Long,
  val closedTodayBreakMs: Long,
)

object HamleAnalytics {

  private val CLOCK_TIME_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("tr-TR"))
  private val CSV_DT_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US)

  /**
   * Precomputes closed-segment totals once per state/day change so 1 Hz clock ticks run in O(1)
   * with zero collection allocations.
   */
  fun computeClockBaseline(
    state: HamleState,
    date: LocalDate,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): ClockStaticBaseline {
    val dayStartMs = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
    val dayEndMs = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
    val activeSessionId = state.activeSession?.sessionId

    var sessionFocusMs = 0L
    var sessionBreakMs = 0L
    var todayFocusMs = 0L
    var todayBreakMs = 0L

    for (seg in state.segments) {
      if (activeSessionId != null && seg.sessionId == activeSessionId) {
        if (seg.side == ClockSide.FOCUS) sessionFocusMs += seg.durationMs
        else sessionBreakMs += seg.durationMs
      }
      if (seg.endMs > dayStartMs && seg.startMs < dayEndMs) {
        val clampedStart = maxOf(seg.startMs, dayStartMs)
        val clampedEnd = minOf(seg.endMs, dayEndMs)
        val overlap = (clampedEnd - clampedStart).coerceAtLeast(0L)
        if (seg.side == ClockSide.FOCUS) todayFocusMs += overlap
        else todayBreakMs += overlap
      }
    }

    return ClockStaticBaseline(
      dayStartMs = dayStartMs,
      dayEndMs = dayEndMs,
      closedSessionFocusMs = sessionFocusMs,
      closedSessionBreakMs = sessionBreakMs,
      closedTodayFocusMs = todayFocusMs,
      closedTodayBreakMs = todayBreakMs,
    )
  }

  /**
   * O(1) tick computation using a cached [ClockStaticBaseline].
   */
  fun computeLiveClockFromBaseline(
    baseline: ClockStaticBaseline,
    state: HamleState,
    nowMs: Long,
  ): LiveClockSnapshot {
    val active = state.activeSession
    val currentBlockMs = if (active != null && !active.isPaused) {
      (nowMs - active.segmentStartedAtMs).coerceAtLeast(0L)
    } else {
      0L
    }

    var sessionFocusMs = baseline.closedSessionFocusMs
    var sessionBreakMs = baseline.closedSessionBreakMs
    var todayFocusMs = baseline.closedTodayFocusMs
    var todayBreakMs = baseline.closedTodayBreakMs

    if (active != null && !active.isPaused && nowMs > active.segmentStartedAtMs) {
      if (active.activeSide == ClockSide.FOCUS) sessionFocusMs += currentBlockMs
      else sessionBreakMs += currentBlockMs

      val clampedStart = maxOf(active.segmentStartedAtMs, baseline.dayStartMs)
      val clampedEnd = minOf(nowMs, baseline.dayEndMs)
      if (clampedEnd > clampedStart) {
        val liveTodayMs = clampedEnd - clampedStart
        if (active.activeSide == ClockSide.FOCUS) todayFocusMs += liveTodayMs
        else todayBreakMs += liveTodayMs
      }
    }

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
      todayFocusMs = todayFocusMs,
      todayBreakMs = todayBreakMs,
      activeSide = active?.activeSide,
      isPaused = active?.isPaused ?: false,
      targetDurationMs = targetMs,
      isOverTarget = isOverTarget,
    )
  }

  fun computeLiveClock(
    state: HamleState,
    nowMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): LiveClockSnapshot {
    val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
    val baseline = computeClockBaseline(state, today, zoneId)
    return computeLiveClockFromBaseline(baseline, state, nowMs)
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
      sessionId: String,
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
        sessionId = sessionId,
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
      processSegment(seg.id, seg.sessionId, seg.side, seg.tagId, seg.startMs, seg.endMs, isLive = false)
    }

    val active = state.activeSession
    if (active != null && !active.isPaused && nowMs > active.segmentStartedAtMs) {
      processSegment(
        id = "live-${active.sessionId}",
        sessionId = active.sessionId,
        side = active.activeSide,
        tagId = if (active.activeSide == ClockSide.FOCUS) active.activeTagId else null,
        startMs = active.segmentStartedAtMs,
        endMs = nowMs,
        isLive = true,
      )
    }

    val sortedSlices = slices.sortedBy { it.startMs }
    val activeSessionId = active?.sessionId
    val sessions = sortedSlices
      .groupBy { it.sessionId }
      .map { (sessionId, groupSlices) ->
        val ordered = groupSlices.sortedBy { it.startMs }
        var sessionFocusMs = 0L
        var sessionBreakMs = 0L
        val sessionTagTotals = linkedMapOf<String, Long>()
        ordered.forEach { sl ->
          if (sl.side == ClockSide.FOCUS) {
            sessionFocusMs += sl.durationMs
            val key = sl.tagId ?: HamleState.DEFAULT_TAG_ID
            sessionTagTotals[key] = (sessionTagTotals[key] ?: 0L) + sl.durationMs
          } else {
            sessionBreakMs += sl.durationMs
          }
        }
        val rankedTags = sessionTagTotals.entries
          .sortedByDescending { it.value }
          .map { it.key }
        DaySessionGroup(
          sessionId = sessionId,
          startMs = ordered.first().startMs,
          endMs = ordered.last().endMs,
          focusMs = sessionFocusMs,
          breakMs = sessionBreakMs,
          primaryTagId = rankedTags.firstOrNull(),
          tagIds = rankedTags,
          slices = ordered,
          isLive = sessionId == activeSessionId,
          isManual = sessionId.startsWith("manual-"),
        )
      }
      .sortedBy { it.startMs }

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
      slices = sortedSlices,
      sessions = sessions,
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
    return Instant.ofEpochMilli(epochMs).atZone(zoneId).format(CLOCK_TIME_FMT)
  }

  fun exportCsv(state: HamleState, zoneId: ZoneId = ZoneId.systemDefault()): String {
    val tagMap = state.tags.associateBy { it.id }
    val sb = StringBuilder()
    sb.appendLine("id,session_id,side,tag,start_time,end_time,duration_seconds")
    state.segments.forEach { seg ->
      val startStr = Instant.ofEpochMilli(seg.startMs).atZone(zoneId).format(CSV_DT_FMT)
      val endStr = Instant.ofEpochMilli(seg.endMs).atZone(zoneId).format(CSV_DT_FMT)
      val tagName = seg.tagId?.let { tagMap[it]?.name ?: it } ?: ""
      val escapedTag = "\"${tagName.replace("\"", "\"\"")}\""
      sb.appendLine("${seg.id},${seg.sessionId},${seg.side.name},$escapedTag,$startStr,$endStr,${seg.durationMs / 1000L}")
    }
    return sb.toString()
  }
}
