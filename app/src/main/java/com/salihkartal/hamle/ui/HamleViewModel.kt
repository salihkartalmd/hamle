package com.salihkartal.hamle.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.salihkartal.hamle.data.ClockSide
import com.salihkartal.hamle.data.HamleAction
import com.salihkartal.hamle.data.HamleAnalytics
import com.salihkartal.hamle.data.HamleReducer
import com.salihkartal.hamle.data.HamleRepository
import com.salihkartal.hamle.data.HamleSettings
import com.salihkartal.hamle.data.HamleState
import com.salihkartal.hamle.data.TimerMode
import com.salihkartal.hamle.service.ClickSoundPlayer
import com.salihkartal.hamle.service.HamleClockService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class HamleViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = HamleRepository(application.applicationContext)

  private val _isLoaded = MutableStateFlow(false)
  val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

  val state: StateFlow<HamleState> = repository.stateFlow
    .stateIn(viewModelScope, SharingStarted.Eagerly, HamleState())

  private val _nowMs = MutableStateFlow(System.currentTimeMillis())
  val nowMs: StateFlow<Long> = _nowMs.asStateFlow()

  private val _selectedDate = MutableStateFlow(LocalDate.now())
  val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

  private val _isUiVisible = MutableStateFlow(true)
  private val _isAodMode = MutableStateFlow(false)
  val isAodMode: StateFlow<Boolean> = _isAodMode.asStateFlow()

  init {
    viewModelScope.launch {
      val currentNow = System.currentTimeMillis()
      val updated = repository.updateState { current ->
        HamleReducer.reduce(current, HamleAction.AutoCloseStalePause(currentNow))
      }
      _isLoaded.value = true
      HamleClockService.sync(getApplication(), updated)
    }

    // Battery-first adaptive ticker:
    // - 0 wake-ups when backgrounded, idle, or paused
    // - 1/60 Hz (aligned to minute boundary) in AOD mode when seconds are hidden
    // - 1 Hz (aligned to second boundary) when active on screen
    viewModelScope.launch {
      combine(
        state,
        _isUiVisible,
        _isAodMode,
      ) { st, visible, aod ->
        val running = st.activeSession != null && !st.activeSession.isPaused
        when {
          !visible || !running -> 0L
          aod && !st.settings.aodShowSeconds -> 60_000L
          else -> 1_000L
        }
      }.distinctUntilChanged().collectLatest { intervalMs ->
        _nowMs.value = System.currentTimeMillis()
        if (intervalMs <= 0L) return@collectLatest
        while (isActive) {
          val now = System.currentTimeMillis()
          _nowMs.value = now
          val remaining = intervalMs - (now % intervalMs)
          delay(remaining.coerceIn(50L, intervalMs))
        }
      }
    }
  }

  fun setUiVisible(visible: Boolean) {
    _isUiVisible.value = visible
    if (visible) {
      val now = System.currentTimeMillis()
      _nowMs.value = now
      val active = state.value.activeSession
      if (active != null && active.isPaused) {
        viewModelScope.launch {
          val updated = repository.updateState { current ->
            HamleReducer.reduce(current, HamleAction.AutoCloseStalePause(now))
          }
          HamleClockService.sync(getApplication(), updated)
        }
      }
    }
  }

  fun setAodMode(enabled: Boolean) {
    _isAodMode.value = enabled
    _nowMs.value = System.currentTimeMillis()
  }

  fun dismissAodHint() {
    updateSettings { it.copy(hasSeenAodHint = true) }
  }

  fun syncLiveNotification() {
    HamleClockService.sync(getApplication(), state.value)
  }

  fun tapSide(side: ClockSide) {
    val now = System.currentTimeMillis()
    _nowMs.value = now
    viewModelScope.launch {
      val previousSide = state.value.activeSession?.activeSide
      val wasPaused = state.value.activeSession?.isPaused ?: true
      val updated = repository.updateState { current ->
        HamleReducer.reduce(current, HamleAction.TapSide(side, now))
      }
      val newActive = updated.activeSession
      if (updated.settings.clickSoundEnabled && newActive != null &&
        (wasPaused || previousSide != newActive.activeSide)
      ) {
        ClickSoundPlayer.playSwitch(newActive.activeSide)
      }
      HamleClockService.sync(getApplication(), updated)
    }
  }

  fun togglePause() {
    val now = System.currentTimeMillis()
    _nowMs.value = now
    viewModelScope.launch {
      val updated = repository.updateState { current ->
        HamleReducer.reduce(current, HamleAction.TogglePause(now))
      }
      HamleClockService.sync(getApplication(), updated)
    }
  }

  fun finishSession() {
    val now = System.currentTimeMillis()
    _nowMs.value = now
    viewModelScope.launch {
      val updated = repository.updateState { current ->
        HamleReducer.reduce(current, HamleAction.FinishSession(now))
      }
      HamleClockService.sync(getApplication(), updated)
    }
  }

  fun selectTag(tagId: String) {
    val now = System.currentTimeMillis()
    _nowMs.value = now
    viewModelScope.launch {
      val updated = repository.updateState { current ->
        HamleReducer.reduce(current, HamleAction.SelectTag(tagId, now))
      }
      HamleClockService.sync(getApplication(), updated)
    }
  }

  fun setMode(mode: TimerMode) {
    viewModelScope.launch {
      repository.updateState { current ->
        HamleReducer.reduce(current, HamleAction.SetMode(mode))
      }
    }
  }

  fun updateSettings(transform: (HamleSettings) -> HamleSettings) {
    viewModelScope.launch {
      val updated = repository.updateState { current ->
        HamleReducer.reduce(current, HamleAction.UpdateSettings(transform))
      }
      HamleClockService.sync(getApplication(), updated)
    }
  }

  fun addTag(name: String, colorHex: Long) {
    viewModelScope.launch {
      repository.updateState { current ->
        HamleReducer.reduce(current, HamleAction.AddTag(name, colorHex))
      }
    }
  }

  fun deleteTag(tagId: String) {
    viewModelScope.launch {
      repository.updateState { current ->
        HamleReducer.reduce(current, HamleAction.DeleteTag(tagId))
      }
    }
  }

  fun updateSegment(segmentId: String, side: ClockSide, tagId: String?, startMs: Long, endMs: Long) {
    viewModelScope.launch {
      repository.updateState { current ->
        HamleReducer.reduce(current, HamleAction.UpdateSegment(segmentId, side, tagId, startMs, endMs))
      }
    }
  }

  fun deleteSegment(segmentId: String) {
    viewModelScope.launch {
      repository.updateState { current ->
        HamleReducer.reduce(current, HamleAction.DeleteSegment(segmentId))
      }
    }
  }

  fun deleteSession(sessionId: String) {
    viewModelScope.launch {
      repository.updateState { current ->
        HamleReducer.reduce(current, HamleAction.DeleteSession(sessionId))
      }
    }
  }

  fun addManualSegment(side: ClockSide, tagId: String?, startMs: Long, endMs: Long) {
    viewModelScope.launch {
      repository.updateState { current ->
        HamleReducer.reduce(current, HamleAction.AddManualSegment(side, tagId, startMs, endMs))
      }
    }
  }

  fun selectDate(date: LocalDate) {
    _selectedDate.value = date
  }

  fun exportJson(): String = repository.serializeForBackup(state.value)

  fun exportCsv(): String = HamleAnalytics.exportCsv(state.value)

  fun importJson(raw: String, onResult: (Boolean) -> Unit) {
    viewModelScope.launch {
      val parsed = repository.parseBackup(raw)
      if (parsed.isSuccess) {
        val updated = repository.updateState { current ->
          HamleReducer.reduce(current, HamleAction.ImportState(parsed.getOrThrow()))
        }
        HamleClockService.sync(getApplication(), updated)
        onResult(true)
      } else {
        onResult(false)
      }
    }
  }
}
