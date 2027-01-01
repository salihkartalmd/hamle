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
    const val CHANNEL_ID = "hamle_live_updates_v2"
    const val NOTIFICATION_ID = 4101

    const val ACTION_SWITCH = "com.salihkartal.hamle.action.SWITCH"
    const val ACTION_PAUSE = "com.salihkartal.hamle.action.PAUSE"
    const val ACTION_FINISH = "com.salihkartal.hamle.action.FINISH"
    const val ACTION_DISMISSED = "com.salihkartal.hamle.action.DISMISSED"

    fun canPostPromoted(context: Context): Boolean {
      if (Build.VERSION.SDK_INT < 36) return true
      val nm = context.getSystemService(NotificationManager::class.java) ?: return false
      return runCatching { nm.canPostPromotedNotifications() }.getOrDefault(false)
    }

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
        // IMPORTANCE_DEFAULT (silent) is required by Android 16+ Live Updates & One UI Now Bar
        val channel = NotificationChannel(
          CHANNEL_ID,
          "Canlı Çalışma Saati (Live Updates)",
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          description = "Durum çubuğu ve kilit ekranında canlı odak/mola satranç saatini gösterir."
          setSound(null, null)
          enableVibration(false)
          setShowBadge(false)
          lockscreenVisibility = Notification.VISIBILITY_PUBLIC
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

      val deleteIntent = PendingIntent.getBroadcast(
        context,
        14,
        Intent(context, HamleNotificationReceiver::class.java).setAction(ACTION_DISMISSED),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      val smallIcon = when {
        active == null -> R.drawable.ic_stat_hamle
        active.activeSide == ClockSide.FOCUS -> R.drawable.ic_stat_focus
        else -> R.drawable.ic_stat_break
      }

      val title = when {
        active == null -> "Hamle"
        active.isPaused -> "Duraklatıldı · $tagName"
        active.activeSide == ClockSide.FOCUS -> "Odak · $tagName"
        else -> "Mola"
      }

      val subText = if (active != null && active.switchCount > 0) {
        "${active.switchCount} hamle"
      } else {
        "Satranç saati"
      }

      val body = "Odak ${HamleAnalytics.formatHumanDuration(snapshot.sessionFocusMs)} · " +
        "Mola ${HamleAnalytics.formatHumanDuration(snapshot.sessionBreakMs)}"

      val builder = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(smallIcon)
        .setContentTitle(title)
        .setContentText(body)
        .setSubText(subText)
        .setContentIntent(openIntent)
        .setDeleteIntent(deleteIntent)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setColorized(false)
        .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setRequestPromotedOngoing(true)
        .addAction(0, switchLabel, switchIntent)
        .addAction(0, pauseLabel, pauseIntent)
        .addAction(0, "Bitir", finishIntent)

      if (active != null && !active.isPaused) {
        // Chronometer in Android 16+ Live Updates automatically renders a live timer in the status chip
        builder
          .setWhen(active.segmentStartedAtMs)
          .setUsesChronometer(true)
          .setShowWhen(true)
      } else {
        builder
          .setUsesChronometer(false)
          .setShowWhen(false)
          .setShortCriticalText("Durak")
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
        if (actionName == HamleClockService.ACTION_DISMISSED) {
          runCatching {
            context.stopService(Intent(context, HamleClockService::class.java))
          }
          return@launch
        }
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
