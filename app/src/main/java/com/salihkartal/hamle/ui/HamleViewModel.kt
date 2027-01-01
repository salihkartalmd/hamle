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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate

class HamleViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = HamleRepository(application.applicationContext)

  val state: StateFlow<HamleState> = repository.stateFlow
    .stateIn(viewModelScope, SharingStarted.Eagerly, HamleState())

  private val _nowMs = MutableStateFlow(System.currentTimeMillis())
  val nowMs: StateFlow<Long> = _nowMs.asStateFlow()

  private val _selectedDate = MutableStateFlow(LocalDate.now())
  val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

  init {
    viewModelScope.launch {
      // Auto-close sessions left paused beyond threshold on launch
      val currentNow = System.currentTimeMillis()
      val updated = repository.updateState { current ->
        HamleReducer.reduce(current, HamleAction.AutoCloseStalePause(currentNow))
      }
      HamleClockService.sync(getApplication(), updated)
    }

    viewModelScope.launch {
      while (isActive) {
        _nowMs.value = System.currentTimeMillis()
        delay(250L)
      }
    }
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
