package com.salihkartal.hamle.data

import com.salihkartal.hamle.ui.AodBrightnessCurve
import com.salihkartal.hamle.ui.theme.colorPairPalette
import com.salihkartal.hamle.ui.theme.notificationAccentArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class HamleReducerAndAnalyticsTest {

  private var seq = 0
  private fun nextId(): String = "id-${++seq}"

  @Test
  fun tapFocusThenSwitchToBreakRecordsFocusSegment() {
    val t0 = 1_700_000_000_000L
    val t1 = t0 + 25 * 60_000L
    val t2 = t1 + 8 * 60_000L

    var state = HamleState()
    state = HamleReducer.reduce(state, HamleAction.SelectTag("anatomi", t0), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.FOCUS, t0), ::nextId)

    assertNotNull(state.activeSession)
    assertEquals(ClockSide.FOCUS, state.activeSession?.activeSide)
    assertEquals("anatomi", state.activeSession?.activeTagId)

    // Tapping active side by default is a safe no-op
    val same = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.FOCUS, t0 + 5_000L), ::nextId)
    assertEquals(state, same)

    // Switch to break
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.BREAK, t1), ::nextId)
    assertEquals(ClockSide.BREAK, state.activeSession?.activeSide)
    assertEquals(1, state.activeSession?.switchCount)
    assertEquals(1, state.segments.size)
    assertEquals(ClockSide.FOCUS, state.segments[0].side)
    assertEquals("anatomi", state.segments[0].tagId)
    assertEquals(25 * 60_000L, state.segments[0].durationMs)

    // Finish session
    state = HamleReducer.reduce(state, HamleAction.FinishSession(t2), ::nextId)
    assertNull(state.activeSession)
    assertEquals(2, state.segments.size)
    assertEquals(ClockSide.BREAK, state.segments[1].side)
    assertNull(state.segments[1].tagId)
    assertEquals(8 * 60_000L, state.segments[1].durationMs)
  }

  @Test
  fun tapActiveToSwitchOptionHandsTurnOverLikePhysicalChessClock() {
    val t0 = 1_700_000_000_000L
    val t1 = t0 + 60_000L
    var state = HamleState(settings = HamleSettings(tapActiveToSwitch = true))
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.FOCUS, t0), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.FOCUS, t1), ::nextId)

    assertEquals(ClockSide.BREAK, state.activeSession?.activeSide)
    assertEquals(1, state.segments.size)
    assertEquals(ClockSide.FOCUS, state.segments[0].side)
  }

  @Test
  fun changingTagDuringActiveFocusSplitsSegmentCleanly() {
    val t0 = 1_700_000_000_000L
    val t1 = t0 + 30 * 60_000L
    val t2 = t1 + 20 * 60_000L

    var state = HamleState()
    state = HamleReducer.reduce(state, HamleAction.SelectTag("anatomi", t0), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.FOCUS, t0), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.SelectTag("fizyoloji", t1), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.FinishSession(t2), ::nextId)

    assertEquals(2, state.segments.size)
    assertEquals("anatomi", state.segments[0].tagId)
    assertEquals(30 * 60_000L, state.segments[0].durationMs)
    assertEquals("fizyoloji", state.segments[1].tagId)
    assertEquals(20 * 60_000L, state.segments[1].durationMs)
  }

  @Test
  fun pauseResumeAndAutoCloseAfterThresholdWorkAccurately() {
    val t0 = 1_700_000_000_000L
    val tPause = t0 + 10 * 60_000L
    val tStillFresh = tPause + 2 * 3_600_000L
    val tStale = tPause + 4 * 3_600_000L + 1_000L

    var state = HamleState()
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.FOCUS, t0), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.TogglePause(tPause), ::nextId)

    assertTrue(state.activeSession?.isPaused == true)
    assertEquals(1, state.segments.size)
    assertEquals(10 * 60_000L, state.segments[0].durationMs)

    // Under 4h threshold -> stays paused
    state = HamleReducer.reduce(state, HamleAction.AutoCloseStalePause(tStillFresh), ::nextId)
    assertNotNull(state.activeSession)

    // Past 4h threshold -> closes cleanly without adding phantom time
    state = HamleReducer.reduce(state, HamleAction.AutoCloseStalePause(tStale), ::nextId)
    assertNull(state.activeSession)
    assertEquals(1, state.segments.size)
  }

  @Test
  fun midnightCrossingSegmentSplitsAcrossTwoDays() {
    val zone = ZoneId.of("Europe/Istanbul")
    val day1 = LocalDate.of(2027, 1, 1)
    val day2 = LocalDate.of(2027, 1, 2)
    val startMs = day1.atTime(23, 40).atZone(zone).toInstant().toEpochMilli()
    val endMs = day2.atTime(0, 20).atZone(zone).toInstant().toEpochMilli()

    val state = HamleState(
      segments = listOf(
        TimeSegment("s1", "sess1", ClockSide.FOCUS, "anatomi", startMs, endMs),
      ),
    )

    val sum1 = HamleAnalytics.summarizeDay(state, day1, endMs + 1000L, zone)
    val sum2 = HamleAnalytics.summarizeDay(state, day2, endMs + 1000L, zone)

    assertEquals(20 * 60_000L, sum1.focusMs)
    assertEquals(20 * 60_000L, sum2.focusMs)
    assertEquals(1, sum1.tagBreakdowns.size)
    assertEquals("anatomi", sum1.tagBreakdowns[0].tag.id)
  }

  @Test
  fun flowtimeAndPomodoroTargetsDetectOvertimeWithoutStoppingClock() {
    val zone = ZoneId.of("Europe/Istanbul")
    val t0 = LocalDate.of(2027, 1, 1).atTime(14, 0).atZone(zone).toInstant().toEpochMilli()
    val t1 = t0 + 50 * 60_000L // 50m focus -> 10m recommended flowtime break (divisor=5)

    var state = HamleState(settings = HamleSettings(defaultMode = TimerMode.FLOWTIME, flowtimeBreakDivisor = 5))
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.FOCUS, t0), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.BREAK, t1), ::nextId)

    val snapWithin = HamleAnalytics.computeLiveClock(state, t1 + 5 * 60_000L, zone)
    assertEquals(10 * 60_000L, snapWithin.targetDurationMs)
    assertFalse(snapWithin.isOverTarget)

    val snapOver = HamleAnalytics.computeLiveClock(state, t1 + 14 * 60_000L, zone)
    assertTrue(snapOver.isOverTarget)
    assertEquals(14 * 60_000L, snapOver.sessionBreakMs)
  }

  @Test
  fun tagDeletionProtectsDefaultAndReassignsSelected() {
    var state = HamleState()
    state = HamleReducer.reduce(state, HamleAction.AddTag("Farmakoloji", 0xFF112233), ::nextId)
    val added = state.tags.first { it.name == "Farmakoloji" }
    state = HamleReducer.reduce(state, HamleAction.SelectTag(added.id, 1000L), ::nextId)
    assertEquals(added.id, state.selectedTagId)

    // Deleting default tag is ignored
    val afterDefaultDel = HamleReducer.reduce(state, HamleAction.DeleteTag(HamleState.DEFAULT_TAG_ID), ::nextId)
    assertTrue(afterDefaultDel.tags.any { it.id == HamleState.DEFAULT_TAG_ID })

    // Deleting selected tag falls back to default
    state = HamleReducer.reduce(state, HamleAction.DeleteTag(added.id), ::nextId)
    assertEquals(HamleState.DEFAULT_TAG_ID, state.selectedTagId)
    assertFalse(state.tags.any { it.id == added.id })
  }

  @Test
  fun editDeleteAndManualSegmentAndCsvExport() {
    val zone = ZoneId.of("Europe/Istanbul")
    val t0 = LocalDate.of(2027, 1, 1).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
    val t1 = t0 + 45 * 60_000L
    val t2 = t0 + 60 * 60_000L

    var state = HamleState()
    state = HamleReducer.reduce(state, HamleAction.AddManualSegment(ClockSide.FOCUS, "histoloji", t0, t1), ::nextId)
    assertEquals(1, state.segments.size)

    val segId = state.segments[0].id
    state = HamleReducer.reduce(
      state,
      HamleAction.UpdateSegment(segId, ClockSide.FOCUS, "fizyoloji", t0, t2),
      ::nextId,
    )
    assertEquals("fizyoloji", state.segments[0].tagId)
    assertEquals(60 * 60_000L, state.segments[0].durationMs)

    val csv = HamleAnalytics.exportCsv(state, zone)
    assertTrue(csv.contains("Fizyoloji"))
    assertTrue(csv.contains("3600"))

    state = HamleReducer.reduce(state, HamleAction.DeleteSegment(segId), ::nextId)
    assertTrue(state.segments.isEmpty())
  }

  @Test
  fun aodAutoBrightnessCurveIsMonotonicAndWithinSafeRange() {
    val dark = AodBrightnessCurve.luxToScreenBrightness(0f)
    val dim = AodBrightnessCurve.luxToScreenBrightness(10f)
    val desk = AodBrightnessCurve.luxToScreenBrightness(150f)
    val bright = AodBrightnessCurve.luxToScreenBrightness(1_500f)
    val sun = AodBrightnessCurve.luxToScreenBrightness(25_000f)

    assertEquals(AodBrightnessCurve.MIN_BRIGHTNESS, dark, 0.001f)
    assertTrue(dark < dim && dim < desk && desk < bright && bright <= sun)
    assertTrue(sun <= AodBrightnessCurve.MAX_BRIGHTNESS + 0.001f)
  }

  @Test
  fun fastBaselineClockMatchesFullDaySummaryAcrossMidnight() {
    val zone = ZoneId.of("Europe/Istanbul")
    val day1 = LocalDate.of(2027, 1, 1)
    val day2 = LocalDate.of(2027, 1, 2)
    val segStart = day1.atTime(23, 30).atZone(zone).toInstant().toEpochMilli()
    val switchAt = day1.atTime(23, 50).atZone(zone).toInstant().toEpochMilli()
    val nowMs = day2.atTime(0, 15).atZone(zone).toInstant().toEpochMilli()

    var state = HamleState()
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.FOCUS, segStart), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.BREAK, switchAt), ::nextId)

    val baseline = HamleAnalytics.computeClockBaseline(state, day2, zone)
    val fast = HamleAnalytics.computeLiveClockFromBaseline(baseline, state, nowMs)
    val full = HamleAnalytics.summarizeDay(state, day2, nowMs, zone)

    assertEquals(full.focusMs, fast.todayFocusMs)
    assertEquals(full.breakMs, fast.todayBreakMs)
    assertEquals(15 * 60_000L, fast.todayBreakMs)
    assertEquals(25 * 60_000L, fast.sessionBreakMs)
  }

  @Test
  fun liveNotificationColorTracksSelectedFocusAndBreakPair() {
    for (pair in ColorPairId.entries) {
      val palette = colorPairPalette(pair, isDark = false)
      val focusColor = notificationAccentArgb(pair, ClockSide.FOCUS, isPaused = false)
      val breakColor = notificationAccentArgb(pair, ClockSide.BREAK, isPaused = false)
      val pausedColor = notificationAccentArgb(pair, ClockSide.FOCUS, isPaused = true)

      assertEquals(palette.focusNotificationArgb, focusColor)
      assertEquals(palette.breakNotificationArgb, breakColor)
      assertNotEquals(focusColor, breakColor)
      assertNotEquals(focusColor, pausedColor)
      assertNotEquals(breakColor, pausedColor)
    }
  }

  @Test
  fun finishSessionResetsSessionCountersWhilePreservingDailyTotals() {
    val zone = ZoneId.of("Europe/Istanbul")
    val t0 = LocalDate.of(2027, 1, 1).atTime(15, 0).atZone(zone).toInstant().toEpochMilli()
    val t1 = t0 + 20 * 60_000L
    val t2 = t1 + 5 * 60_000L

    var state = HamleState()
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.FOCUS, t0), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.BREAK, t1), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.FinishSession(t2), ::nextId)

    val snap = HamleAnalytics.computeLiveClock(state, t2 + 1_000L, zone)
    assertNull(state.activeSession)
    assertEquals(0L, snap.sessionFocusMs)
    assertEquals(0L, snap.sessionBreakMs)
    assertEquals(20 * 60_000L, snap.todayFocusMs)
    assertEquals(5 * 60_000L, snap.todayBreakMs)
  }

  @Test
  fun summarizeDayGroupsMultiSwitchSessionIntoSingleSessionGroupAndDeletesCleanly() {
    val zone = ZoneId.of("Europe/Istanbul")
    val day = LocalDate.of(2027, 1, 1)
    val t0 = day.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
    val t1 = t0 + 20 * 60_000L
    val t2 = t1 + 5 * 60_000L
    val t3 = t2 + 35 * 60_000L
    val t4 = t3 + 10 * 60_000L
    val s2Start = day.atTime(14, 0).atZone(zone).toInstant().toEpochMilli()
    val s2End = s2Start + 40 * 60_000L

    var state = HamleState()
    // Session 1: Anatomi 20m -> Break 5m -> Fizyoloji 35m -> Break 10m -> Finish
    state = HamleReducer.reduce(state, HamleAction.SelectTag("anatomi", t0), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.FOCUS, t0), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.BREAK, t1), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.SelectTag("fizyoloji", t2), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.FOCUS, t2), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.BREAK, t3), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.FinishSession(t4), ::nextId)

    // Session 2: Histoloji 40m -> still live
    state = HamleReducer.reduce(state, HamleAction.SelectTag("histoloji", s2Start), ::nextId)
    state = HamleReducer.reduce(state, HamleAction.TapSide(ClockSide.FOCUS, s2Start), ::nextId)

    val summary = HamleAnalytics.summarizeDay(state, day, s2End, zone)
    assertEquals(5, summary.slices.size)
    assertEquals(2, summary.sessions.size)

    val first = summary.sessions[0]
    assertFalse(first.isLive)
    assertEquals(4, first.slices.size)
    assertEquals(55 * 60_000L, first.focusMs)
    assertEquals(15 * 60_000L, first.breakMs)
    assertEquals(70 * 60_000L, first.totalMs)
    assertEquals("fizyoloji", first.primaryTagId) // 35m > 20m
    assertEquals(listOf("fizyoloji", "anatomi"), first.tagIds)
    assertEquals(t0, first.startMs)
    assertEquals(t4, first.endMs)

    val second = summary.sessions[1]
    assertTrue(second.isLive)
    assertEquals(1, second.slices.size)
    assertEquals(40 * 60_000L, second.focusMs)
    assertEquals("histoloji", second.primaryTagId)

    // Active live session cannot be deleted by DeleteSession
    val afterLiveDelete = HamleReducer.reduce(state, HamleAction.DeleteSession(second.sessionId), ::nextId)
    assertEquals(state, afterLiveDelete)

    // Finished session deletes all 4 of its segments at once
    val afterFirstDelete = HamleReducer.reduce(state, HamleAction.DeleteSession(first.sessionId), ::nextId)
    assertTrue(afterFirstDelete.segments.isEmpty())
    assertNotNull(afterFirstDelete.activeSession)
  }
}
