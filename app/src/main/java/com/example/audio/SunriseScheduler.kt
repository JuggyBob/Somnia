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

object SunriseScheduler {
    private const val REQUEST_CODE = 4305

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

        val triggerAtMs = BedtimeScheduler.nextTriggerEpochMs(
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

    private fun buildReceiverPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, SunriseAlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class SunriseAlarmReceiver : BroadcastReceiver() {

    companion object {
        const val CHANNEL_ID = "somnia_sunrise_channel"
        const val NOTIFICATION_ID = 4306
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val app = context.applicationContext as? SomniaApplication ?: return@launch
                val settings = app.settingsRepository.settingsFlow.first()
                if (!settings.sunriseAlarmEnabled) return@launch

                // Schedule the following morning's alarm immediately.
                SunriseScheduler.syncSchedule(
                    context = context,
                    enabled = true,
                    hour = settings.sunriseHour,
                    minute = settings.sunriseMinute
                )

                // If Somnia is already running an active foreground playback session overnight,
                // start the gentle sunrise fade-in directly in-process.
                if (app.audioEngine.isPlaying.value) {
                    app.audioEngine.startSunriseFadeInSuspended(
                        fadeInSeconds = settings.sunriseFadeInSeconds,
                        presetId = settings.sunrisePresetId
                    )
                }

                val localized = AppLocaleManager.localizedContext(context, settings.appLanguage)
                val notificationManager =
                    context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        localized.getString(R.string.sunrise_channel_name),
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = localized.getString(R.string.sunrise_channel_desc)
                    }
                    notificationManager.createNotificationChannel(channel)
                }

                val openAppIntent = PendingIntent.getActivity(
                    context,
                    4307,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(MainActivity.EXTRA_TRIGGER_SUNRISE, true)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val fadeInServiceIntent = Intent(context, SomniaPlaybackService::class.java).apply {
                    action = SomniaPlaybackService.ACTION_SUNRISE_FADE_IN
                    putExtra(
                        SomniaPlaybackService.EXTRA_FADE_IN_SECONDS,
                        settings.sunriseFadeInSeconds
                    )
                    settings.sunrisePresetId?.let {
                        putExtra(SomniaPlaybackService.EXTRA_PRESET_ID, it)
                    }
                }
                val fadeInPendingIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    PendingIntent.getForegroundService(
                        context,
                        4308,
                        fadeInServiceIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                } else {
                    PendingIntent.getService(
                        context,
                        4308,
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
                    .setContentTitle(localized.getString(R.string.sunrise_notification_title))
                    .setContentText(
                        localized.getString(
                            R.string.sunrise_notification_body,
                            settings.sunriseFadeInSeconds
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
                            localized.getString(R.string.sunrise_notification_action_start),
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
