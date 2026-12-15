package com.example.audio

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.SomniaApplication
import com.example.data.AppLocaleManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

object BedtimeScheduler {
    private const val REQUEST_CODE = 4205

    fun syncSchedule(
        context: Context,
        enabled: Boolean,
        hour: Int,
        minute: Int
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildReceiverPendingIntent(context)
        alarmManager.cancel(pendingIntent)
        if (!enabled) return

        val triggerAtMs = nextTriggerEpochMs(
            hour = hour,
            minute = minute,
            nowEpochMs = System.currentTimeMillis()
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
        }
    }

    fun nextTriggerEpochMs(hour: Int, minute: Int, nowEpochMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowEpochMs + 1000L) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    private fun buildReceiverPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, BedtimeReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class BedtimeReminderReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_ID = "somnia_bedtime_channel"
        const val NOTIFICATION_ID = 4206
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val app = context.applicationContext as? SomniaApplication ?: return@launch
                val settings = app.settingsRepository.settingsFlow.first()
                if (!settings.bedtimeReminderEnabled) return@launch

                // Schedule the following night's reminder immediately.
                BedtimeScheduler.syncSchedule(
                    context = context,
                    enabled = true,
                    hour = settings.bedtimeHour,
                    minute = settings.bedtimeMinute
                )

                val localized = AppLocaleManager.localizedContext(context, settings.appLanguage)
                val notificationManager =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        localized.getString(R.string.bedtime_channel_name),
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = localized.getString(R.string.bedtime_channel_desc)
                    }
                    notificationManager.createNotificationChannel(channel)
                }

                val openAppIntent = PendingIntent.getActivity(
                    context,
                    4207,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val fadeInServiceIntent = Intent(context, SomniaPlaybackService::class.java).apply {
                    action = SomniaPlaybackService.ACTION_GENTLE_FADE_IN
                    putExtra(
                        SomniaPlaybackService.EXTRA_FADE_IN_SECONDS,
                        settings.bedtimeFadeInSeconds
                    )
                    settings.bedtimePresetId?.let {
                        putExtra(SomniaPlaybackService.EXTRA_PRESET_ID, it)
                    }
                }
                val fadeInPendingIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    PendingIntent.getForegroundService(
                        context,
                        4208,
                        fadeInServiceIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                } else {
                    PendingIntent.getService(
                        context,
                        4208,
                        fadeInServiceIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                }

                val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    android.app.Notification.Builder(context, CHANNEL_ID)
                } else {
                    @Suppress("DEPRECATION")
                    android.app.Notification.Builder(context)
                }

                val notification = builder
                    .setSmallIcon(R.drawable.ic_stat_somnia)
                    .setContentTitle(localized.getString(R.string.bedtime_notification_title))
                    .setContentText(
                        localized.getString(
                            R.string.bedtime_notification_body,
                            settings.bedtimeFadeInSeconds
                        )
                    )
                    .setContentIntent(openAppIntent)
                    .setAutoCancel(true)
                    .addAction(
                        android.app.Notification.Action.Builder(
                            android.graphics.drawable.Icon.createWithResource(
                                context,
                                android.R.drawable.ic_media_play
                            ),
                            localized.getString(R.string.bedtime_notification_action_fade_in),
                            fadeInPendingIntent
                        ).build()
                    )
                    .build()

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val hasPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasPermission) return@launch
                }

                runCatching {
                    notificationManager.notify(NOTIFICATION_ID, notification)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BedtimeBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in ALLOWED_ACTIONS) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val app = context.applicationContext as? SomniaApplication ?: return@launch
                val settings = app.settingsRepository.settingsFlow.first()
                BedtimeScheduler.syncSchedule(
                    context = context,
                    enabled = settings.bedtimeReminderEnabled,
                    hour = settings.bedtimeHour,
                    minute = settings.bedtimeMinute
                )
                SunriseScheduler.syncSchedule(
                    context = context,
                    enabled = settings.sunriseAlarmEnabled,
                    hour = settings.sunriseHour,
                    minute = settings.sunriseMinute
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val ALLOWED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )
    }
}
