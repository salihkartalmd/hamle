package com.salihkartal.hamle.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.salihkartal.hamle.MainActivity
import com.salihkartal.hamle.R
import com.salihkartal.hamle.data.ClockSide
import com.salihkartal.hamle.data.HamleAction
import com.salihkartal.hamle.data.HamleAnalytics
import com.salihkartal.hamle.data.HamleReducer
import com.salihkartal.hamle.data.HamleRepository
import com.salihkartal.hamle.data.HamleState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class HamleClockService : Service() {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    ensureChannel(this)
    val repo = HamleRepository(applicationContext)
    scope.launch {
      val state = repo.getCurrentState()
      val active = state.activeSession
      if (active == null || !state.settings.liveNotificationEnabled) {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return@launch
      }
      val notification = buildNotification(applicationContext, state)
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
          startForeground(
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
          )
        } else {
          startForeground(NOTIFICATION_ID, notification)
        }
      }.onFailure {
        stopSelf()
      }
    }
    return START_STICKY
  }

  override fun onDestroy() {
    scope.cancel()
    super.onDestroy()
  }

  companion object {
    const val CHANNEL_ID = "hamle_live_clock"
    const val NOTIFICATION_ID = 4101

    const val ACTION_SWITCH = "com.salihkartal.hamle.action.SWITCH"
    const val ACTION_PAUSE = "com.salihkartal.hamle.action.PAUSE"
    const val ACTION_FINISH = "com.salihkartal.hamle.action.FINISH"

    fun sync(context: Context, state: HamleState) {
      val active = state.activeSession
      val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

      if (active != null && state.settings.liveNotificationEnabled && canNotify) {
        val intent = Intent(context, HamleClockService::class.java)
        runCatching {
          ContextCompat.startForegroundService(context, intent)
        }
      } else {
        runCatching {
          context.stopService(Intent(context, HamleClockService::class.java))
        }
        val nm = context.getSystemService(NotificationManager::class.java)
        nm?.cancel(NOTIFICATION_ID)
      }
    }

    fun ensureChannel(context: Context) {
      val nm = context.getSystemService(NotificationManager::class.java) ?: return
      if (nm.getNotificationChannel(CHANNEL_ID) == null) {
        val channel = NotificationChannel(
          CHANNEL_ID,
          "Canlı Çalışma Saati",
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = "Aktif odak ve mola sayacını bildirim çubuğunda gösterir."
          setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
      }
    }

    fun buildNotification(context: Context, state: HamleState): Notification {
      val active = state.activeSession
      val nowMs = System.currentTimeMillis()
      val snapshot = HamleAnalytics.computeLiveClock(state, nowMs)
      val tagName = state.tags.firstOrNull { it.id == active?.activeTagId }?.name ?: "Genel"

      val openIntent = PendingIntent.getActivity(
        context,
        10,
        Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      val switchLabel = if (active?.activeSide == ClockSide.FOCUS) "Molaya Geç" else "Odağa Geç"
      val switchIntent = PendingIntent.getBroadcast(
        context,
        11,
        Intent(context, HamleNotificationReceiver::class.java).setAction(ACTION_SWITCH),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      val pauseLabel = if (active?.isPaused == true) "Devam" else "Duraklat"
      val pauseIntent = PendingIntent.getBroadcast(
        context,
        12,
        Intent(context, HamleNotificationReceiver::class.java).setAction(ACTION_PAUSE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      val finishIntent = PendingIntent.getBroadcast(
        context,
        13,
        Intent(context, HamleNotificationReceiver::class.java).setAction(ACTION_FINISH),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      val title = when {
        active == null -> "Hamle"
        active.isPaused -> "Duraklatıldı · $tagName"
        active.activeSide == ClockSide.FOCUS -> "Odak · $tagName"
        else -> "Mola"
      }

      val body = "Odak ${HamleAnalytics.formatHumanDuration(snapshot.sessionFocusMs)} · " +
        "Mola ${HamleAnalytics.formatHumanDuration(snapshot.sessionBreakMs)}"

      val builder = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_hamle)
        .setContentTitle(title)
        .setContentText(body)
        .setContentIntent(openIntent)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .addAction(0, switchLabel, switchIntent)
        .addAction(0, pauseLabel, pauseIntent)
        .addAction(0, "Bitir", finishIntent)

      if (active != null && !active.isPaused) {
        builder
          .setWhen(active.segmentStartedAtMs)
          .setUsesChronometer(true)
          .setShowWhen(true)
      } else {
        builder
          .setUsesChronometer(false)
          .setShowWhen(false)
      }

      return builder.build()
    }
  }
}

class HamleNotificationReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val actionName = intent?.action ?: return
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val repo = HamleRepository(context.applicationContext)
        val nowMs = System.currentTimeMillis()
        val updated = repo.updateState { current ->
          val active = current.activeSession ?: return@updateState current
          when (actionName) {
            HamleClockService.ACTION_SWITCH -> {
              val nextSide = HamleReducer.oppositeOf(active.activeSide)
              HamleReducer.reduce(current, HamleAction.TapSide(nextSide, nowMs))
            }
            HamleClockService.ACTION_PAUSE -> {
              HamleReducer.reduce(current, HamleAction.TogglePause(nowMs))
            }
            HamleClockService.ACTION_FINISH -> {
              HamleReducer.reduce(current, HamleAction.FinishSession(nowMs))
            }
            else -> current
          }
        }
        HamleClockService.sync(context.applicationContext, updated)
      } finally {
        pending.finish()
      }
    }
  }
}
