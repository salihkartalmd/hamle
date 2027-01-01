package com.salihkartal.hamle.data

import java.util.UUID

object HamleReducer {

  private const val MIN_SEGMENT_MS = 1_000L

  fun reduce(
    state: HamleState,
    action: HamleAction,
    idGenerator: () -> String = { UUID.randomUUID().toString() },
  ): HamleState = when (action) {
    is HamleAction.TapSide -> handleTapSide(state, action.side, action.nowMs, idGenerator)
    is HamleAction.TogglePause -> handleTogglePause(state, action.nowMs, idGenerator)
    is HamleAction.FinishSession -> handleFinishSession(state, action.nowMs, idGenerator)
    is HamleAction.SelectTag -> handleSelectTag(state, action.tagId, action.nowMs, idGenerator)
    is HamleAction.SetMode -> handleSetMode(state, action.mode)
    is HamleAction.AutoCloseStalePause -> handleAutoCloseStalePause(state, action.nowMs)
    is HamleAction.UpdateSettings -> state.copy(settings = action.transform(state.settings))
    is HamleAction.AddTag -> handleAddTag(state, action.name, action.colorHex, idGenerator)
    is HamleAction.DeleteTag -> handleDeleteTag(state, action.tagId)
    is HamleAction.UpdateSegment -> handleUpdateSegment(state, action)
    is HamleAction.DeleteSegment -> state.copy(segments = state.segments.filterNot { it.id == action.segmentId })
    is HamleAction.DeleteSession -> handleDeleteSession(state, action.sessionId)
    is HamleAction.AddManualSegment -> handleAddManualSegment(state, action, idGenerator)
    is HamleAction.ImportState -> sanitizeImportedState(action.imported)
  }

  private fun handleTapSide(
    state: HamleState,
    tappedSide: ClockSide,
    nowMs: Long,
    idGenerator: () -> String,
  ): HamleState {
    val active = state.activeSession
    if (active == null) {
      val validTag = resolveTagId(state, state.selectedTagId)
      return state.copy(
        activeSession = ActiveSession(
          sessionId = idGenerator(),
          mode = state.settings.defaultMode,
          activeSide = tappedSide,
          activeTagId = validTag,
          segmentStartedAtMs = nowMs,
          isPaused = false,
          pausedAtMs = null,
          lastFocusBlockMs = 0L,
          switchCount = 0,
        ),
      )
    }

    if (active.isPaused) {
      return state.copy(
        activeSession = active.copy(
          activeSide = tappedSide,
          segmentStartedAtMs = nowMs,
          isPaused = false,
          pausedAtMs = null,
        ),
      )
    }

    val targetSide = when {
      tappedSide != active.activeSide -> tappedSide
      state.settings.tapActiveToSwitch -> oppositeOf(active.activeSide)
      else -> return state
    }

    val closedDuration = (nowMs - active.segmentStartedAtMs).coerceAtLeast(0L)
    val updatedSegments = appendSegmentIfLongEnough(
      segments = state.segments,
      sessionId = active.sessionId,
      side = active.activeSide,
      tagId = if (active.activeSide == ClockSide.FOCUS) active.activeTagId else null,
      startMs = active.segmentStartedAtMs,
      endMs = nowMs,
      idGenerator = idGenerator,
    )

    val nextLastFocusMs = if (active.activeSide == ClockSide.FOCUS && closedDuration >= MIN_SEGMENT_MS) {
      closedDuration
    } else {
      active.lastFocusBlockMs
    }

    return state.copy(
      segments = updatedSegments,
      activeSession = active.copy(
        activeSide = targetSide,
        segmentStartedAtMs = nowMs,
        lastFocusBlockMs = nextLastFocusMs,
        switchCount = active.switchCount + 1,
      ),
    )
  }

  private fun handleTogglePause(
    state: HamleState,
    nowMs: Long,
    idGenerator: () -> String,
  ): HamleState {
    val active = state.activeSession ?: return state
    return if (active.isPaused) {
      state.copy(
        activeSession = active.copy(
          isPaused = false,
          pausedAtMs = null,
          segmentStartedAtMs = nowMs,
        ),
      )
    } else {
      val closedDuration = (nowMs - active.segmentStartedAtMs).coerceAtLeast(0L)
      val updatedSegments = appendSegmentIfLongEnough(
        segments = state.segments,
        sessionId = active.sessionId,
        side = active.activeSide,
        tagId = if (active.activeSide == ClockSide.FOCUS) active.activeTagId else null,
        startMs = active.segmentStartedAtMs,
        endMs = nowMs,
        idGenerator = idGenerator,
      )
      val nextLastFocusMs = if (active.activeSide == ClockSide.FOCUS && closedDuration >= MIN_SEGMENT_MS) {
        closedDuration
      } else {
        active.lastFocusBlockMs
      }
      state.copy(
        segments = updatedSegments,
        activeSession = active.copy(
          isPaused = true,
          pausedAtMs = nowMs,
          segmentStartedAtMs = nowMs,
          lastFocusBlockMs = nextLastFocusMs,
        ),
      )
    }
  }

  private fun handleFinishSession(
    state: HamleState,
    nowMs: Long,
    idGenerator: () -> String,
  ): HamleState {
    val active = state.activeSession ?: return state
    val updatedSegments = if (active.isPaused) {
      state.segments
    } else {
      appendSegmentIfLongEnough(
        segments = state.segments,
        sessionId = active.sessionId,
        side = active.activeSide,
        tagId = if (active.activeSide == ClockSide.FOCUS) active.activeTagId else null,
        startMs = active.segmentStartedAtMs,
        endMs = nowMs,
        idGenerator = idGenerator,
      )
    }
    return state.copy(
      segments = updatedSegments,
      activeSession = null,
    )
  }

  private fun handleSelectTag(
    state: HamleState,
    tagId: String,
    nowMs: Long,
    idGenerator: () -> String,
  ): HamleState {
    val validTagId = resolveTagId(state, tagId)
    val active = state.activeSession
    if (active == null) {
      return state.copy(selectedTagId = validTagId)
    }
    if (active.activeTagId == validTagId) {
      return state.copy(selectedTagId = validTagId)
    }
    // If actively focusing, seal the previous focus block under the old tag and start a new one under the new tag.
    return if (!active.isPaused && active.activeSide == ClockSide.FOCUS) {
      val updatedSegments = appendSegmentIfLongEnough(
        segments = state.segments,
        sessionId = active.sessionId,
        side = ClockSide.FOCUS,
        tagId = active.activeTagId,
        startMs = active.segmentStartedAtMs,
        endMs = nowMs,
        idGenerator = idGenerator,
      )
      state.copy(
        selectedTagId = validTagId,
        segments = updatedSegments,
        activeSession = active.copy(
          activeTagId = validTagId,
          segmentStartedAtMs = nowMs,
        ),
      )
    } else {
      state.copy(
        selectedTagId = validTagId,
        activeSession = active.copy(activeTagId = validTagId),
      )
    }
  }

  private fun handleSetMode(state: HamleState, mode: TimerMode): HamleState {
    val nextSettings = state.settings.copy(defaultMode = mode)
    val nextActive = state.activeSession?.copy(mode = mode)
    return state.copy(settings = nextSettings, activeSession = nextActive)
  }

  private fun handleAutoCloseStalePause(state: HamleState, nowMs: Long): HamleState {
    val active = state.activeSession ?: return state
    if (!active.isPaused) return state
    val pausedAt = active.pausedAtMs ?: return state
    val thresholdMs = state.settings.autoClosePausedHours.coerceAtLeast(1) * 3_600_000L
    return if (nowMs - pausedAt >= thresholdMs) {
      state.copy(activeSession = null)
    } else {
      state
    }
  }

  private fun handleAddTag(
    state: HamleState,
    name: String,
    colorHex: Long,
    idGenerator: () -> String,
  ): HamleState {
    val cleaned = name.trim()
    if (cleaned.isEmpty()) return state
    if (state.tags.any { it.name.equals(cleaned, ignoreCase = true) }) return state
    val tag = StudyTag(id = idGenerator(), name = cleaned, colorHex = colorHex)
    return state.copy(tags = state.tags + tag)
  }

  private fun handleDeleteTag(state: HamleState, tagId: String): HamleState {
    if (tagId == HamleState.DEFAULT_TAG_ID) return state
    val nextTags = state.tags.filterNot { it.id == tagId }
    val nextSelected = if (state.selectedTagId == tagId) HamleState.DEFAULT_TAG_ID else state.selectedTagId
    val nextActive = state.activeSession?.let { active ->
      if (active.activeTagId == tagId) active.copy(activeTagId = HamleState.DEFAULT_TAG_ID) else active
    }
    return state.copy(
      tags = nextTags,
      selectedTagId = nextSelected,
      activeSession = nextActive,
    )
  }

  private fun handleUpdateSegment(state: HamleState, action: HamleAction.UpdateSegment): HamleState {
    if (action.endMs <= action.startMs) return state
    val updated = state.segments.map { seg ->
      if (seg.id == action.segmentId) {
        seg.copy(
          side = action.side,
          tagId = if (action.side == ClockSide.FOCUS) resolveTagId(state, action.tagId) else null,
          startMs = action.startMs,
          endMs = action.endMs,
        )
      } else {
        seg
      }
    }.sortedBy { it.startMs }
    return state.copy(segments = updated)
  }

  private fun handleDeleteSession(state: HamleState, sessionId: String): HamleState {
    if (state.activeSession?.sessionId == sessionId) return state
    val nextSegments = state.segments.filterNot { it.sessionId == sessionId }
    return if (nextSegments.size == state.segments.size) state else state.copy(segments = nextSegments)
  }

  private fun handleAddManualSegment(
    state: HamleState,
    action: HamleAction.AddManualSegment,
    idGenerator: () -> String,
  ): HamleState {
    if (action.endMs - action.startMs < MIN_SEGMENT_MS) return state
    val newSeg = TimeSegment(
      id = idGenerator(),
      sessionId = "manual-${idGenerator()}",
      side = action.side,
      tagId = if (action.side == ClockSide.FOCUS) resolveTagId(state, action.tagId) else null,
      startMs = action.startMs,
      endMs = action.endMs,
    )
    return state.copy(segments = (state.segments + newSeg).sortedBy { it.startMs })
  }

  private fun sanitizeImportedState(imported: HamleState): HamleState {
    val tags = if (imported.tags.any { it.id == HamleState.DEFAULT_TAG_ID }) {
      imported.tags
    } else {
      listOf(HamleState.defaultStudyTags().first()) + imported.tags
    }
    val validSelected = if (tags.any { it.id == imported.selectedTagId }) {
      imported.selectedTagId
    } else {
      HamleState.DEFAULT_TAG_ID
    }
    val cleanSegments = imported.segments
      .filter { it.endMs > it.startMs }
      .sortedBy { it.startMs }
    return imported.copy(
      schemaVersion = HamleState.CURRENT_SCHEMA_VERSION,
      tags = tags,
      selectedTagId = validSelected,
      activeSession = null,
      segments = cleanSegments,
    )
  }

  private fun appendSegmentIfLongEnough(
    segments: List<TimeSegment>,
    sessionId: String,
    side: ClockSide,
    tagId: String?,
    startMs: Long,
    endMs: Long,
    idGenerator: () -> String,
  ): List<TimeSegment> {
    if (endMs - startMs < MIN_SEGMENT_MS) return segments
    val seg = TimeSegment(
      id = idGenerator(),
      sessionId = sessionId,
      side = side,
      tagId = tagId,
      startMs = startMs,
      endMs = endMs,
    )
    return (segments + seg).sortedBy { it.startMs }
  }

  private fun resolveTagId(state: HamleState, candidate: String?): String {
    if (candidate != null && state.tags.any { it.id == candidate }) return candidate
    return state.tags.firstOrNull()?.id ?: HamleState.DEFAULT_TAG_ID
  }

  fun oppositeOf(side: ClockSide): ClockSide =
    if (side == ClockSide.FOCUS) ClockSide.BREAK else ClockSide.FOCUS
}
