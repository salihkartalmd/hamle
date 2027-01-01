package com.salihkartal.hamle.service

import android.content.Context
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import com.salihkartal.hamle.data.ClockSide
import com.salihkartal.hamle.data.HamleAction
import com.salihkartal.hamle.data.HamleReducer
import com.salihkartal.hamle.data.HamleRepository
import com.salihkartal.hamle.data.HamleState
import com.salihkartal.hamle.ui.theme.colorPairPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Zero-polling phone ↔ Wear OS Data Layer bridge.
 * Pushes a tiny DataItem ONLY on session state transitions (start / switch / pause / tag / finish),
 * never on 1 Hz ticks — keeping both phone and watch at 0% idle background CPU.
 */
object WearSyncBridge {
  const val PATH_STATE = "/hamle/state"
  const val PATH_ACTION = "/hamle/action"
  const val WATCH_CAPABILITY = "hamle_watch"

  const val CMD_START_FOCUS = "START_FOCUS"
  const val CMD_SWITCH = "SWITCH"
  const val CMD_PAUSE = "PAUSE"
  const val CMD_FINISH = "FINISH"
  const val CMD_SYNC_REQUEST = "SYNC_REQUEST"

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  @Volatile
  var hasWatchCompanion: Boolean = false
    private set

  fun pushState(context: Context, state: HamleState) {
    val appCtx = context.applicationContext
    scope.launch {
      runCatching {
        val capInfo = Wearable.getCapabilityClient(appCtx)
          .getCapability(WATCH_CAPABILITY, CapabilityClient.FILTER_ALL)
          .await()
        hasWatchCompanion = capInfo.nodes.isNotEmpty()
      }
      runCatching {
        val active = state.activeSession
        var sessionFocusBaseMs = 0L
        var sessionBreakBaseMs = 0L
        if (active != null) {
          for (seg in state.segments) {
            if (seg.sessionId == active.sessionId) {
              if (seg.side == ClockSide.FOCUS) sessionFocusBaseMs += seg.durationMs
              else sessionBreakBaseMs += seg.durationMs
            }
          }
        }
        val tagName = state.tags.firstOrNull { it.id == (active?.activeTagId ?: state.selectedTagId) }?.name ?: "Genel"
        val palette = colorPairPalette(state.settings.colorPair, isDark = false)

        val request = PutDataMapRequest.create(PATH_STATE).apply {
          dataMap.putBoolean("hasActive", active != null)
          dataMap.putString("side", active?.activeSide?.name ?: ClockSide.FOCUS.name)
          dataMap.putBoolean("isPaused", active?.isPaused ?: false)
          dataMap.putLong("segmentStartedAtMs", active?.segmentStartedAtMs ?: 0L)
          dataMap.putString("tagName", tagName)
          dataMap.putLong("sessionFocusBaseMs", sessionFocusBaseMs)
          dataMap.putLong("sessionBreakBaseMs", sessionBreakBaseMs)
          dataMap.putInt("switchCount", active?.switchCount ?: 0)
          dataMap.putInt("focusColorArgb", palette.focusNotificationArgb)
          dataMap.putInt("breakColorArgb", palette.breakNotificationArgb)
          dataMap.putLong("updatedAtMs", System.currentTimeMillis())
        }.asPutDataRequest().setUrgent()

        Wearable.getDataClient(appCtx).putDataItem(request).await()
      }
    }
  }
}

class HamlePhoneWearListenerService : WearableListenerService() {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onMessageReceived(messageEvent: MessageEvent) {
    if (messageEvent.path != WearSyncBridge.PATH_ACTION) return
    val cmd = String(messageEvent.data, Charsets.UTF_8)
    val appCtx = applicationContext

    scope.launch {
      val repo = HamleRepository(appCtx)
      if (cmd == WearSyncBridge.CMD_SYNC_REQUEST) {
        val current = repo.getCurrentState()
        WearSyncBridge.pushState(appCtx, current)
        return@launch
      }

      val nowMs = System.currentTimeMillis()
      val updated = repo.updateState { current ->
        val active = current.activeSession
        when (cmd) {
          WearSyncBridge.CMD_START_FOCUS -> {
            HamleReducer.reduce(current, HamleAction.TapSide(ClockSide.FOCUS, nowMs))
          }
          WearSyncBridge.CMD_SWITCH -> {
            if (active == null) {
              HamleReducer.reduce(current, HamleAction.TapSide(ClockSide.FOCUS, nowMs))
            } else {
              val nextSide = HamleReducer.oppositeOf(active.activeSide)
              HamleReducer.reduce(current, HamleAction.TapSide(nextSide, nowMs))
            }
          }
          WearSyncBridge.CMD_PAUSE -> {
            if (active != null) HamleReducer.reduce(current, HamleAction.TogglePause(nowMs)) else current
          }
          WearSyncBridge.CMD_FINISH -> {
            if (active != null) HamleReducer.reduce(current, HamleAction.FinishSession(nowMs)) else current
          }
          else -> current
        }
      }
      HamleClockService.sync(appCtx, updated)
    }
  }

  override fun onDestroy() {
    scope.cancel()
    super.onDestroy()
  }
}
