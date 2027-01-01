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
import com.salihkartal.hamle.ui.theme.notificationAccentArgb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Ultra-low-power foreground service designed for 24-hour continuous study/break sessions:
 * - Zero timers, zero polling loops, zero wakelocks, zero sensors.
 * - SystemUI (and Wear OS 7 bridged Live Updates) drives the live ticking chronometer natively
 *   via `setWhen(segmentStartedAtMs)` + `setUsesChronometer(true)` — 0% CPU wakeups in Hamle.
 * - While already running, updates go straight to `NotificationManager.notify()` without
 *   restarting the service or re-reading DataStore from disk.
 */
class HamleClockService : Service() {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    isServiceRunning = true
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    ensureChannel(this)
    val cached = latestInMemoryState
    if (cached != null) {
      val active = cached.activeSession
      if (active == null || !cached.settings.liveNotificationEnabled) {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return START_NOT_STICKY
      }
      val notification = buildNotification(applicationContext, cached)
      if (!promoteToForeground(notification)) {
        stopSelf()
        return START_NOT_STICKY
      }
      return START_STICKY
    }

    // Cold process restart via START_STICKY: immediately satisfy Android's synchronous
    // startForeground() contract, then hydrate exact state from DataStore asynchronously.
    val placeholder = buildPlaceholderNotification(applicationContext)
    if (!promoteToForeground(placeholder)) {
      stopSelf()
      return START_NOT_STICKY
    }

    val repo = HamleRepository(applicationContext)
    scope.launch {
      val nowMs = System.currentTimeMillis()
      val state = repo.updateState { current ->
        HamleReducer.reduce(current, HamleAction.AutoCloseStalePause(nowMs))
      }
      latestInMemoryState = state
      val active = state.activeSession
      if (active == null || !state.settings.liveNotificationEnabled) {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return@launch
      }
      val nm = getSystemService(NotificationManager::class.java)
      nm?.notify(NOTIFICATION_ID, buildNotification(applicationContext, state))
    }
    return START_STICKY
  }

  private fun promoteToForeground(notification: Notification): Boolean = runCatching {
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

  override fun onDestroy() {
    isServiceRunning = false
    scope.cancel()
    super.onDestroy()
  }

  companion object {
    const val CHANNEL_ID = "hamle_live_updates_v2"
    const val NOTIFICATION_ID = 4101
    private const val WEAR_BRIDGE_TAG = "hamle_live_clock"

    const val ACTION_SWITCH = "com.salihkartal.hamle.action.SWITCH"
    const val ACTION_PAUSE = "com.salihkartal.hamle.action.PAUSE"
    const val ACTION_FINISH = "com.salihkartal.hamle.action.FINISH"
    const val ACTION_DISMISSED = "com.salihkartal.hamle.action.DISMISSED"

    @Volatile
    private var isServiceRunning: Boolean = false

    @Volatile
    private var latestInMemoryState: HamleState? = null

    fun canPostPromoted(context: Context): Boolean {
      if (Build.VERSION.SDK_INT < 36) return true
      val nm = context.getSystemService(NotificationManager::class.java) ?: return false
      return runCatching { nm.canPostPromotedNotifications() }.getOrDefault(false)
    }

    fun hasNotificationPermission(context: Context): Boolean {
      return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    fun sync(context: Context, state: HamleState) {
      val appCtx = context.applicationContext
      latestInMemoryState = state
      WearSyncBridge.pushState(appCtx, state)
      val active = state.activeSession
      val canNotify = hasNotificationPermission(appCtx)

      if (active != null && state.settings.liveNotificationEnabled && canNotify) {
        ensureChannel(appCtx)
        if (isServiceRunning) {
          // Fast path: service is already foregrounded — update directly with zero IPC overhead
          val nm = appCtx.getSystemService(NotificationManager::class.java)
          runCatching {
            nm?.notify(NOTIFICATION_ID, buildNotification(appCtx, state))
          }
        } else {
          val intent = Intent(appCtx, HamleClockService::class.java)
          runCatching {
            ContextCompat.startForegroundService(appCtx, intent)
          }
        }
      } else {
        if (isServiceRunning) {
          runCatching {
            appCtx.stopService(Intent(appCtx, HamleClockService::class.java))
          }
        }
        val nm = appCtx.getSystemService(NotificationManager::class.java)
        nm?.cancel(NOTIFICATION_ID)
      }
    }

    fun ensureChannel(context: Context) {
      val nm = context.getSystemService(NotificationManager::class.java) ?: return
      if (nm.getNotificationChannel(CHANNEL_ID) == null) {
        // IMPORTANCE_DEFAULT (silent) is required by Android 16+ Live Updates,
        // One UI Now Bar, and Wear OS 7 bridged Live Updates.
        val channel = NotificationChannel(
          CHANNEL_ID,
          "Canlı Çalışma Saati (Live Updates)",
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          description = "Durum çubuğu, kilit ekranı ve Wear OS saatinde canlı odak/mola saatini gösterir."
          setSound(null, null)
          enableVibration(false)
          setShowBadge(false)
          lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
      }
    }

    private fun buildPlaceholderNotification(context: Context): Notification {
      return NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_hamle)
        .setContentTitle("Hamle")
        .setContentText("Çalışma saati yükleniyor…")
        .setColor(0xFF0E855B.toInt())
        .setColorized(false)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setLocalOnly(false)
        .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setRequestPromotedOngoing(true)
        .build()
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
      val switchIcon = if (active?.activeSide == ClockSide.FOCUS) {
        R.drawable.ic_stat_break
      } else {
        R.drawable.ic_stat_focus
      }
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

      // Keep title concise and append non-collapsing spacing when the live chronometer is active
      // to work around Samsung One UI 8/8.5 Now Bar gluing the chronometer flush to contentTitle.
      val title = when {
        active == null -> "Hamle"
        active.isPaused -> "Duraklatıldı"
        active.activeSide == ClockSide.FOCUS -> "Odak\u00A0\u2003"
        else -> "Mola\u00A0\u2003"
      }

      // Single-line, non-stale secondary context (only shows the non-running side's fixed total)
      val body = when {
        active == null -> "Oturum hazır"
        active.isPaused -> "$tagName · Odak ${HamleAnalytics.formatHumanDuration(snapshot.sessionFocusMs)} · Mola ${HamleAnalytics.formatHumanDuration(snapshot.sessionBreakMs)}"
        active.activeSide == ClockSide.FOCUS -> {
          if (snapshot.sessionBreakMs >= 60_000L) {
            "$tagName · Mola ${HamleAnalytics.formatHumanDuration(snapshot.sessionBreakMs)}"
          } else {
            tagName
          }
        }
        else -> {
          if (snapshot.sessionFocusMs >= 60_000L) {
            "$tagName · Odak ${HamleAnalytics.formatHumanDuration(snapshot.sessionFocusMs)}"
          } else {
            tagName
          }
        }
      }

      val switchAction = NotificationCompat.Action.Builder(switchIcon, switchLabel, switchIntent).build()
      val pauseAction = NotificationCompat.Action.Builder(R.drawable.ic_stat_hamle, pauseLabel, pauseIntent).build()
      val finishAction = NotificationCompat.Action.Builder(R.drawable.ic_stat_hamle, "Bitir", finishIntent).build()

      // Wear OS 7 (and Wear OS bridged notifications): explicit bridge tag + wrist-friendly actions
      val wearableExtender = NotificationCompat.WearableExtender()
        .setBridgeTag(WEAR_BRIDGE_TAG)
        .addAction(switchAction)
        .addAction(pauseAction)
        .addAction(finishAction)

      // Dynamic Live Notification accent matched to the user's chosen Focus / Break color pair
      // while keeping setColorized(false) as required by Android 16/17 Live Updates promotion.
      val accentColor = notificationAccentArgb(
        pairId = state.settings.colorPair,
        side = active?.activeSide,
        isPaused = active?.isPaused == true,
      )

      val builder = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(smallIcon)
        .setContentTitle(title)
        .setContentText(body)
        .setContentIntent(openIntent)
        .setDeleteIntent(deleteIntent)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setLocalOnly(WearSyncBridge.hasWatchCompanion)
        .setColor(accentColor)
        .setColorized(false)
        .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setRequestPromotedOngoing(true)
        .addAction(switchAction)
        .addAction(pauseAction)
        .addAction(finishAction)
        .extend(wearableExtender)

      if (active != null && !active.isPaused) {
        // Native chronometer ticks locally in SystemUI & Wear OS 7 Status Chip with 0 app wakeups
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
