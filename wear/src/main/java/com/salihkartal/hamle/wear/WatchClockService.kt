package com.salihkartal.hamle.wear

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
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status

/**
 * Native Wear OS 7 Live Update + OngoingActivity service:
 * - Zero timers, zero wakelocks, zero polling.
 * - Wear OS SystemUI renders the live ticking chronometer directly inside the
 *   Watch Face Status Chip / Now Bar and Notification tray.
 */
class WatchClockService : Service() {

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    isServiceRunning = true
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    ensureChannel(this)
    val state = WatchStateStore.read(this)
    if (!state.hasActive || !hasNotificationPermission(this)) {
      stopForeground(STOP_FOREGROUND_REMOVE)
      stopSelf()
      return START_NOT_STICKY
    }
    val notification = buildWatchNotification(applicationContext, state)
    val ok = runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        startForeground(
          NOTIFICATION_ID,
          notification,
          ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
      } else {
        startForeground(NOTIFICATION_ID, notification)
      }
    }.isSuccess
    if (!ok) {
      stopSelf()
      return START_NOT_STICKY
    }
    return START_STICKY
  }

  override fun onDestroy() {
    isServiceRunning = false
    super.onDestroy()
  }

  companion object {
    const val CHANNEL_ID = "hamle_watch_live_v1"
    const val NOTIFICATION_ID = 5201

    const val ACTION_SWITCH = "com.salihkartal.hamle.wear.action.SWITCH"
    const val ACTION_PAUSE = "com.salihkartal.hamle.wear.action.PAUSE"
    const val ACTION_FINISH = "com.salihkartal.hamle.wear.action.FINISH"

    @Volatile
    private var isServiceRunning: Boolean = false

    fun hasNotificationPermission(context: Context): Boolean {
      return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    fun sync(context: Context, state: WatchClockState) {
      val appCtx = context.applicationContext
      if (state.hasActive && hasNotificationPermission(appCtx)) {
        ensureChannel(appCtx)
        if (isServiceRunning) {
          val nm = appCtx.getSystemService(NotificationManager::class.java)
          runCatching {
            nm?.notify(NOTIFICATION_ID, buildWatchNotification(appCtx, state))
          }
        } else {
          runCatching {
            ContextCompat.startForegroundService(appCtx, Intent(appCtx, WatchClockService::class.java))
          }
        }
      } else {
        if (isServiceRunning) {
          runCatching { appCtx.stopService(Intent(appCtx, WatchClockService::class.java)) }
        }
        val nm = appCtx.getSystemService(NotificationManager::class.java)
        nm?.cancel(NOTIFICATION_ID)
      }
    }

    fun ensureChannel(context: Context) {
      val nm = context.getSystemService(NotificationManager::class.java) ?: return
      if (nm.getNotificationChannel(CHANNEL_ID) == null) {
        val channel = NotificationChannel(
          CHANNEL_ID,
          "Hamle Canlı Saat",
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          description = "Saat kadranı ve bildirimlerde canlı odak/mola satranç saati."
          setSound(null, null)
          enableVibration(false)
          setShowBadge(false)
          lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
      }
    }

    fun buildWatchNotification(context: Context, state: WatchClockState): Notification {
      val openIntent = PendingIntent.getActivity(
        context,
        100,
        Intent(context, WatchMainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      val switchLabel = if (state.isFocus) "Molaya Geç" else "Odağa Geç"
      val switchIcon = if (state.isFocus) R.drawable.ic_stat_break else R.drawable.ic_stat_focus
      val switchIntent = PendingIntent.getBroadcast(
        context,
        101,
        Intent(context, WatchActionReceiver::class.java).setAction(ACTION_SWITCH),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      val pauseLabel = if (state.isPaused) "Devam" else "Duraklat"
      val pauseIntent = PendingIntent.getBroadcast(
        context,
        102,
        Intent(context, WatchActionReceiver::class.java).setAction(ACTION_PAUSE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      val finishIntent = PendingIntent.getBroadcast(
        context,
        103,
        Intent(context, WatchActionReceiver::class.java).setAction(ACTION_FINISH),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

      val smallIcon = if (state.isFocus) R.drawable.ic_stat_focus else R.drawable.ic_stat_break
      val title = when {
        state.isPaused -> "Duraklatıldı"
        state.isFocus -> "Odak"
        else -> "Mola"
      }
      val body = when {
        state.isPaused -> "${state.tagName} · Odak ${formatShortDuration(state.sessionFocusBaseMs)} · Mola ${formatShortDuration(state.sessionBreakBaseMs)}"
        state.isFocus -> if (state.sessionBreakBaseMs >= 60_000L) {
          "${state.tagName} · Mola ${formatShortDuration(state.sessionBreakBaseMs)}"
        } else {
          state.tagName
        }
        else -> if (state.sessionFocusBaseMs >= 60_000L) {
          "${state.tagName} · Odak ${formatShortDuration(state.sessionFocusBaseMs)}"
        } else {
          state.tagName
        }
      }
      val accentColor = when {
        state.isPaused -> 0xFF3E444C.toInt()
        state.isFocus -> state.focusColorArgb
        else -> state.breakColorArgb
      }

      val builder = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(smallIcon)
        .setContentTitle(title)
        .setContentText(body)
        .setContentIntent(openIntent)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setLocalOnly(true)
        .setColor(accentColor)
        .setColorized(false)
        .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setRequestPromotedOngoing(true)
        .addAction(switchIcon, switchLabel, switchIntent)
        .addAction(R.drawable.ic_stat_hamle, pauseLabel, pauseIntent)
        .addAction(R.drawable.ic_stat_hamle, "Bitir", finishIntent)

      if (!state.isPaused && state.segmentStartedAtMs > 0L) {
        builder
          .setWhen(state.segmentStartedAtMs)
          .setUsesChronometer(true)
          .setShowWhen(true)
      } else {
        builder
          .setUsesChronometer(false)
          .setShowWhen(false)
          .setShortCriticalText("Durak")
      }

      // Attach Wear OS OngoingActivity so Galaxy Watch 6 renders a live chronometer
      // right on the Watch Face Status Chip / Watch Now Bar.
      val ongoingStatus = if (!state.isPaused && state.segmentStartedAtMs > 0L) {
        val elapsedOffsetMs = (System.currentTimeMillis() - state.segmentStartedAtMs).coerceAtLeast(0L)
        val elapsedStart = SystemClock.elapsedRealtime() - elapsedOffsetMs
        Status.Builder()
          .addTemplate("#side# #time#")
          .addPart("side", Status.TextPart(if (state.isFocus) "Odak" else "Mola"))
          .addPart("time", Status.StopwatchPart(elapsedStart))
          .build()
      } else {
        Status.Builder()
          .addTemplate("Durak")
          .build()
      }

      runCatching {
        OngoingActivity.Builder(context, NOTIFICATION_ID, builder)
          .setAnimatedIcon(smallIcon)
          .setStaticIcon(smallIcon)
          .setTouchIntent(openIntent)
          .setStatus(ongoingStatus)
          .build()
          .apply(context)
      }

      return builder.build()
    }

    private fun formatShortDuration(ms: Long): String {
      val totalMin = (ms.coerceAtLeast(0L)) / 60_000L
      val h = totalMin / 60L
      val m = totalMin % 60L
      return when {
        h > 0L && m > 0L -> "${h}s ${m}d"
        h > 0L -> "${h}s"
        else -> "${m}d"
      }
    }
  }
}

class WatchActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    val cmd = when (intent?.action) {
      WatchClockService.ACTION_SWITCH -> WatchPhoneMessenger.CMD_SWITCH
      WatchClockService.ACTION_PAUSE -> WatchPhoneMessenger.CMD_PAUSE
      WatchClockService.ACTION_FINISH -> WatchPhoneMessenger.CMD_FINISH
      else -> return
    }
    WatchPhoneMessenger.sendAction(context.applicationContext, cmd)
  }
}
