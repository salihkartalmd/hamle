package com.salihkartal.hamle.wear

import android.content.Context
import android.net.Uri
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

object WatchPhoneMessenger {
  const val PATH_STATE = "/hamle/state"
  const val PATH_ACTION = "/hamle/action"
  const val PHONE_CAPABILITY = "hamle_phone"

  const val CMD_START_FOCUS = "START_FOCUS"
  const val CMD_SWITCH = "SWITCH"
  const val CMD_PAUSE = "PAUSE"
  const val CMD_FINISH = "FINISH"
  const val CMD_SYNC_REQUEST = "SYNC_REQUEST"

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  fun sendAction(context: Context, cmd: String) {
    val appCtx = context.applicationContext
    scope.launch {
      runCatching {
        val capInfo = Wearable.getCapabilityClient(appCtx)
          .getCapability(PHONE_CAPABILITY, CapabilityClient.FILTER_REACHABLE)
          .await()
        val nodes = capInfo.nodes.ifEmpty {
          Wearable.getNodeClient(appCtx).connectedNodes.await().toSet()
        }
        val msgClient = Wearable.getMessageClient(appCtx)
        val payload = cmd.toByteArray(Charsets.UTF_8)
        for (node in nodes) {
          msgClient.sendMessage(node.id, PATH_ACTION, payload).await()
        }
      }
    }
  }

  fun hydrateFromCachedDataItem(context: Context) {
    val appCtx = context.applicationContext
    scope.launch {
      runCatching {
        val uri = Uri.Builder().scheme("wear").path(PATH_STATE).build()
        val items = Wearable.getDataClient(appCtx).getDataItems(uri).await()
        try {
          val latest = items.maxByOrNull { item ->
            DataMapItem.fromDataItem(item).dataMap.getLong("updatedAtMs", 0L)
          }
          if (latest != null) {
            val map = DataMapItem.fromDataItem(latest).dataMap
            applyDataMap(appCtx, map)
          }
        } finally {
          items.release()
        }
      }
    }
  }

  fun applyDataMap(context: Context, dataMap: DataMap) {
    val next = WatchClockState(
      hasActive = dataMap.getBoolean("hasActive", false),
      isFocus = dataMap.getString("side", "FOCUS") != "BREAK",
      isPaused = dataMap.getBoolean("isPaused", false),
      segmentStartedAtMs = dataMap.getLong("segmentStartedAtMs", 0L),
      tagName = dataMap.getString("tagName", "Genel") ?: "Genel",
      sessionFocusBaseMs = dataMap.getLong("sessionFocusBaseMs", 0L),
      sessionBreakBaseMs = dataMap.getLong("sessionBreakBaseMs", 0L),
      switchCount = dataMap.getInt("switchCount", 0),
      focusColorArgb = dataMap.getInt("focusColorArgb", WatchClockState.DEFAULT_FOCUS_ARGB),
      breakColorArgb = dataMap.getInt("breakColorArgb", WatchClockState.DEFAULT_BREAK_ARGB),
      updatedAtMs = dataMap.getLong("updatedAtMs", System.currentTimeMillis()),
    )
    WatchStateStore.save(context, next)
    WatchClockService.sync(context, next)
  }
}

class HamleWatchListenerService : WearableListenerService() {
  override fun onDataChanged(dataEvents: DataEventBuffer) {
    try {
      for (event in dataEvents) {
        if (event.type == DataEvent.TYPE_CHANGED && event.dataItem.uri.path == WatchPhoneMessenger.PATH_STATE) {
          val map = DataMapItem.fromDataItem(event.dataItem).dataMap
          WatchPhoneMessenger.applyDataMap(applicationContext, map)
        }
      }
    } finally {
      dataEvents.release()
    }
  }
}
