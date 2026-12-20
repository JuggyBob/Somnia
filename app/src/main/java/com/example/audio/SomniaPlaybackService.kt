package com.example.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.example.MainActivity
import com.example.R
import com.example.SomniaApplication
import com.example.data.AppLocaleManager
import com.example.model.AppLanguage
import com.example.model.SoundLayer
import com.example.model.SoundType
import com.example.model.localizedName
import com.example.model.localizedPresetName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

object PlaybackLabelFormatter {
    fun buildPlaybackTitle(
        presetName: String?,
        isPresetModified: Boolean,
        layers: List<SoundLayer>,
        fallbackAppName: String
    ): String {
        if (!presetName.isNullOrBlank()) {
            return if (isPresetModified) "$presetName · Modified" else presetName
        }
        if (layers.isEmpty()) return fallbackAppName
        if (layers.size == 1) return layers.first().name

        val featured = layers.firstOrNull { !it.isMuted && it.type == SoundType.LOCAL_AUDIO }
            ?: layers.firstOrNull { !it.isMuted }
            ?: layers.first()
        return "${featured.name} + ${layers.size - 1} more"
    }

    fun buildLocalizedPlaybackTitle(
        context: Context,
        presetId: String?,
        presetName: String?,
        isPresetModified: Boolean,
        layers: List<SoundLayer>,
        fallbackAppName: String
    ): String {
        if (!presetName.isNullOrBlank()) {
            val resolvedPreset = localizedPresetName(context, presetId, presetName)
            return if (isPresetModified) {
                context.getString(R.string.mix_preset_modified_format, resolvedPreset)
            } else {
                resolvedPreset
            }
        }
        if (layers.isEmpty()) return fallbackAppName
        if (layers.size == 1) return layers.first().localizedName(context)

        val featured = layers.firstOrNull { !it.isMuted && it.type == SoundType.LOCAL_AUDIO }
            ?: layers.firstOrNull { !it.isMuted }
            ?: layers.first()
        val extraCount = layers.size - 1
        return context.resources.getQuantityString(
            R.plurals.playback_more_layers,
            extraCount,
            featured.localizedName(context),
            extraCount
        )
    }
}

class SomniaPlaybackService : Service() {

    companion object {
        const val CHANNEL_ID = "somnia_playback_channel"
        const val NOTIFICATION_ID = 4101
        const val ACTION_SYNC = "com.example.action.SYNC"
        const val ACTION_PLAY = "com.example.action.PLAY"
        const val ACTION_PAUSE = "com.example.action.PAUSE"
        const val ACTION_PLAY_PAUSE = "com.example.action.PLAY_PAUSE"
        const val ACTION_STOP = "com.example.action.STOP"
        const val ACTION_GENTLE_FADE_IN = "com.example.action.GENTLE_FADE_IN"
        const val ACTION_SUNRISE_FADE_IN = "com.example.action.SUNRISE_FADE_IN"
        const val ACTION_LOAD_PRESET = "com.example.action.LOAD_PRESET"
        const val ACTION_SURPRISE_MIX = "com.example.action.SURPRISE_MIX"
        const val EXTRA_FADE_IN_SECONDS = "extra_fade_in_seconds"
        const val EXTRA_PRESET_ID = "extra_preset_id"

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var mediaSession: MediaSession
    private lateinit var notificationManager: NotificationManager
    private var observerJob: Job? = null
    private var isInForeground = false
    private var isStopping = false

    private val powerManager: PowerManager by lazy {
        getSystemService(Context.POWER_SERVICE) as PowerManager
    }

    private val wakeLock: PowerManager.WakeLock by lazy {
        powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "Somnia:PlaybackWakeLock"
        ).apply {
            setReferenceCounted(false)
        }
    }

    private val screenInteractive = MutableStateFlow(true)
    private var screenReceiverRegistered = false
    private var lastChannelLanguage: AppLanguage? = null
    private var lastMediaStateCode: Int? = null
    private var lastMediaActive: Boolean? = null
    private var lastMediaTitle: String? = null
    private var lastMediaSubtitle: String? = null

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> screenInteractive.value = false
                Intent.ACTION_SCREEN_ON -> screenInteractive.value = true
            }
        }
    }

    @Volatile
    private var currentLanguage: AppLanguage = AppLanguage.SYSTEM

    private val audioEngine: SomniaAudioEngine
        get() = (application as SomniaApplication).audioEngine

    private val settingsRepository
        get() = (application as SomniaApplication).settingsRepository

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        currentLanguage = AppLocaleManager.getPersistedLanguage(this)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        screenInteractive.value = runCatching { powerManager.isInteractive }.getOrDefault(true)
        registerScreenStateReceiver()
        ensureNotificationChannel(localizedServiceContext(currentLanguage), currentLanguage)

        mediaSession = MediaSession(this, "SomniaSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    isStopping = false
                    audioEngine.play()
                }

                override fun onPause() {
                    audioEngine.pause()
                }

                override fun onStop() {
                    isStopping = true
                    audioEngine.stopFromNotification()
                    removeForegroundAndStop()
                }
            })
            isActive = true
        }

        val engineStateFlow = combine(
            audioEngine.isPlaying,
            audioEngine.layers,
            audioEngine.activePresetId,
            audioEngine.activePresetName,
            audioEngine.isPresetModified
        ) { isPlaying, layers, presetId, presetName, isPresetModified ->
            EnginePlaybackSnapshot(
                isPlaying = isPlaying,
                layers = layers,
                presetId = presetId,
                presetName = presetName,
                isPresetModified = isPresetModified
            )
        }

        observerJob = serviceScope.launch {
            combine(
                engineStateFlow,
                audioEngine.timerState,
                audioEngine.focusState,
                settingsRepository.settingsFlow.map { it.appLanguage }.distinctUntilChanged(),
                screenInteractive
            ) { engineState, timer, focus, appLanguage, interactive ->
                currentLanguage = appLanguage
                val localized = localizedServiceContext(appLanguage)
                val title = PlaybackLabelFormatter.buildLocalizedPlaybackTitle(
                    context = localized,
                    presetId = engineState.presetId,
                    presetName = engineState.presetName,
                    isPresetModified = engineState.isPresetModified,
                    layers = engineState.layers,
                    fallbackAppName = localized.getString(R.string.app_name)
                )
                // Suppress 1Hz countdown IPCs while screen is off; ACTION_SCREEN_ON restores live mm:ss immediately
                val remainingSec = if (!interactive) {
                    0
                } else {
                    when {
                        focus.isActive && focus.remainingMs > 0L ->
                            ((focus.remainingMs + 999L) / 1000L).toInt()
                        timer.isActive && timer.remainingMs > 0L ->
                            ((timer.remainingMs + 999L) / 1000L).toInt()
                        else -> 0
                    }
                }
                ServiceSnapshot(
                    isPlaying = engineState.isPlaying,
                    layerCount = engineState.layers.size,
                    playbackTitle = title,
                    timerActive = timer.isActive || focus.isActive,
                    focusActive = focus.isActive,
                    timerRemainingSec = remainingSec,
                    appLanguage = appLanguage
                )
            }
                .distinctUntilChanged()
                .collect { snap ->
                    if (isStopping) return@collect
                    val localized = localizedServiceContext(snap.appLanguage)
                    ensureNotificationChannel(localized, snap.appLanguage)
                    updateMediaSession(snap, localized)
                    if (snap.layerCount == 0 && !snap.isPlaying && !snap.focusActive) {
                        removeForegroundAndStop()
                    } else {
                        val notification = buildNotification(snap, localized)
                        if (snap.isPlaying || snap.focusActive) {
                            promoteOrUpdateForeground(notification)
                        } else if (isInForeground) {
                            releasePlaybackWakeLock()
                            detachFromForeground()
                            notificationManager.notify(NOTIFICATION_ID, notification)
                        } else {
                            releasePlaybackWakeLock()
                            notificationManager.notify(NOTIFICATION_ID, notification)
                        }
                    }
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val localized = localizedServiceContext(currentLanguage)
        when (intent?.action) {
            ACTION_PLAY -> {
                isStopping = false
                val initialSnap = currentSnapshot(localized)
                promoteToForeground(buildNotification(initialSnap.copy(isPlaying = true), localized))
                serviceScope.launch {
                    audioEngine.awaitInitialRestore()
                    if (!isStopping) {
                        audioEngine.play()
                    }
                    syncForegroundWithCurrentState(localizedServiceContext(currentLanguage))
                }
            }
            ACTION_GENTLE_FADE_IN -> {
                notificationManager.cancel(BedtimeReminderReceiver.NOTIFICATION_ID)
                isStopping = false
                val fadeSec = intent.getIntExtra(EXTRA_FADE_IN_SECONDS, 30)
                val presetId = intent.getStringExtra(EXTRA_PRESET_ID)
                val initialSnap = currentSnapshot(localized)
                promoteToForeground(buildNotification(initialSnap.copy(isPlaying = true), localized))
                serviceScope.launch {
                    audioEngine.startGentleFadeInSuspended(fadeInSeconds = fadeSec, presetId = presetId)
                    syncForegroundWithCurrentState(localizedServiceContext(currentLanguage))
                }
            }
            ACTION_SUNRISE_FADE_IN -> {
                notificationManager.cancel(SunriseAlarmReceiver.NOTIFICATION_ID)
                isStopping = false
                val fadeSec = intent.getIntExtra(EXTRA_FADE_IN_SECONDS, 120)
                val presetId = intent.getStringExtra(EXTRA_PRESET_ID)
                val initialSnap = currentSnapshot(localized)
                promoteToForeground(buildNotification(initialSnap.copy(isPlaying = true), localized))
                serviceScope.launch {
                    audioEngine.startSunriseFadeInSuspended(fadeInSeconds = fadeSec, presetId = presetId)
                    syncForegroundWithCurrentState(localizedServiceContext(currentLanguage))
                }
            }
            ACTION_LOAD_PRESET -> {
                val presetId = intent.getStringExtra(EXTRA_PRESET_ID)
                if (!presetId.isNullOrBlank()) {
                    isStopping = false
                    val initialSnap = currentSnapshot(localized)
                    promoteToForeground(buildNotification(initialSnap.copy(isPlaying = true), localized))
                    serviceScope.launch {
                        audioEngine.awaitInitialRestore()
                        val preset = (application as SomniaApplication).presetRepository.findPresetById(presetId)
                        if (preset != null) {
                            audioEngine.loadPreset(preset, autoPlay = true)
                        } else {
                            audioEngine.play()
                        }
                        syncForegroundWithCurrentState(localizedServiceContext(currentLanguage))
                    }
                }
            }
            ACTION_SURPRISE_MIX -> {
                isStopping = false
                val initialSnap = currentSnapshot(localized)
                promoteToForeground(buildNotification(initialSnap.copy(isPlaying = true), localized))
                serviceScope.launch {
                    audioEngine.awaitInitialRestore()
                    audioEngine.generateSurpriseMix()
                    syncForegroundWithCurrentState(localizedServiceContext(currentLanguage))
                }
            }
            ACTION_PAUSE -> {
                audioEngine.pause()
            }
            ACTION_PLAY_PAUSE -> {
                val wasPlaying = audioEngine.isPlaying.value
                if (wasPlaying) {
                    audioEngine.pause()
                } else {
                    isStopping = false
                    val initialSnap = currentSnapshot(localized)
                    promoteToForeground(buildNotification(initialSnap.copy(isPlaying = true), localized))
                    serviceScope.launch {
                        audioEngine.awaitInitialRestore()
                        if (!isStopping) {
                            audioEngine.play()
                        }
                        syncForegroundWithCurrentState(localizedServiceContext(currentLanguage))
                    }
                }
            }
            ACTION_STOP -> {
                isStopping = true
                audioEngine.stopFromNotification()
                removeForegroundAndStop()
                return START_NOT_STICKY
            }
            ACTION_SYNC, null -> {
                isStopping = false
                syncForegroundWithCurrentState(localized)
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isRunning = false
        unregisterScreenStateReceiver()
        releasePlaybackWakeLock()
        observerJob?.cancel()
        serviceScope.cancel()
        runCatching { notificationManager.cancel(NOTIFICATION_ID) }
        mediaSession.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY)
                .setState(PlaybackState.STATE_STOPPED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f)
                .build()
        )
        mediaSession.isActive = false
        mediaSession.release()
        super.onDestroy()
    }

    private fun syncForegroundWithCurrentState(localized: Context) {
        if (isStopping) return
        val snap = currentSnapshot(localized)
        updateMediaSession(snap, localized)
        if (snap.layerCount == 0 && !snap.isPlaying && !snap.focusActive) {
            removeForegroundAndStop()
        } else if (snap.isPlaying || snap.focusActive) {
            promoteOrUpdateForeground(buildNotification(snap, localized))
        } else {
            releasePlaybackWakeLock()
            detachFromForeground()
            notificationManager.notify(NOTIFICATION_ID, buildNotification(snap, localized))
        }
    }

    private fun localizedServiceContext(language: AppLanguage): Context =
        AppLocaleManager.localizedContext(this, language)

    private fun currentSnapshot(localized: Context): ServiceSnapshot {
        val layers = audioEngine.layers.value
        val timer = audioEngine.timerState.value
        val focus = audioEngine.focusState.value
        val title = PlaybackLabelFormatter.buildLocalizedPlaybackTitle(
            context = localized,
            presetId = audioEngine.activePresetId.value,
            presetName = audioEngine.activePresetName.value,
            isPresetModified = audioEngine.isPresetModified.value,
            layers = layers,
            fallbackAppName = localized.getString(R.string.app_name)
        )
        val interactive = runCatching { powerManager.isInteractive }.getOrDefault(true)
        val remainingSec = if (!interactive) {
            0
        } else {
            when {
                focus.isActive && focus.remainingMs > 0L -> ((focus.remainingMs + 999L) / 1000L).toInt()
                timer.isActive && timer.remainingMs > 0L -> ((timer.remainingMs + 999L) / 1000L).toInt()
                else -> 0
            }
        }
        return ServiceSnapshot(
            isPlaying = audioEngine.isPlaying.value,
            layerCount = layers.size,
            playbackTitle = title,
            timerActive = timer.isActive || focus.isActive,
            focusActive = focus.isActive,
            timerRemainingSec = remainingSec,
            appLanguage = currentLanguage
        )
    }

    private fun promoteOrUpdateForeground(notification: Notification) {
        if (isInForeground) {
            acquirePlaybackWakeLock()
            notificationManager.notify(NOTIFICATION_ID, notification)
        } else {
            promoteToForeground(notification)
        }
    }

    private fun promoteToForeground(notification: Notification) {
        acquirePlaybackWakeLock()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isInForeground = true
    }

    private fun detachFromForeground() {
        releasePlaybackWakeLock()
        if (!isInForeground) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_DETACH)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(false)
        }
        isInForeground = false
    }

    private fun removeForegroundAndStop() {
        releasePlaybackWakeLock()
        if (isInForeground) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
            isInForeground = false
        }
        mediaSession.setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY)
                .setState(PlaybackState.STATE_STOPPED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f)
                .build()
        )
        mediaSession.isActive = false
        notificationManager.cancel(NOTIFICATION_ID)
        stopSelf()
    }

    private fun acquirePlaybackWakeLock() {
        runCatching {
            if (!wakeLock.isHeld) {
                wakeLock.acquire()
            }
        }
    }

    private fun releasePlaybackWakeLock() {
        runCatching {
            if (wakeLock.isHeld) {
                wakeLock.release()
            }
        }
    }

    private fun updateMediaSession(snap: ServiceSnapshot, localized: Context) {
        val stateCode = when {
            snap.layerCount == 0 && !snap.isPlaying -> PlaybackState.STATE_STOPPED
            snap.isPlaying -> PlaybackState.STATE_PLAYING
            else -> PlaybackState.STATE_PAUSED
        }
        val active = snap.layerCount > 0 || snap.isPlaying
        if (lastMediaActive != active) {
            mediaSession.isActive = active
            lastMediaActive = active
        }
        if (lastMediaStateCode != stateCode) {
            val actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_STOP
            mediaSession.setPlaybackState(
                PlaybackState.Builder()
                    .setActions(actions)
                    .setState(
                        stateCode,
                        PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                        if (snap.isPlaying) 1f else 0f
                    )
                    .build()
            )
            lastMediaStateCode = stateCode
        }

        val subtitle = buildSubtitle(snap, localized)
        if (lastMediaTitle != snap.playbackTitle || lastMediaSubtitle != subtitle) {
            mediaSession.setMetadata(
                MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, snap.playbackTitle)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, subtitle)
                    .putString(MediaMetadata.METADATA_KEY_ALBUM, localized.getString(R.string.app_name))
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, -1L)
                    .build()
            )
            lastMediaTitle = snap.playbackTitle
            lastMediaSubtitle = subtitle
        }
    }

    private fun buildNotification(snap: ServiceSnapshot, localized: Context): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseIntent = if (snap.isPlaying) {
            PendingIntent.getService(
                this,
                1,
                Intent(this, SomniaPlaybackService::class.java).apply { action = ACTION_PAUSE },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            val playIntent = Intent(this, SomniaPlaybackService::class.java).apply {
                action = ACTION_PLAY
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    this,
                    3,
                    playIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                PendingIntent.getService(
                    this,
                    3,
                    playIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
        }

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, SomniaPlaybackService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseLabel = if (snap.isPlaying) {
            localized.getString(R.string.notification_action_pause)
        } else {
            localized.getString(R.string.notification_action_play)
        }
        val playPauseIcon = if (snap.isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }

        val subtitle = buildSubtitle(snap, localized)

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_somnia)
            .setContentTitle(snap.playbackTitle)
            .setContentText(subtitle)
            .setSubText(localized.getString(R.string.app_name))
            .setContentIntent(openAppIntent)
            .setDeleteIntent(stopIntent)
            .setOngoing(snap.isPlaying || snap.focusActive)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, playPauseIcon),
                    playPauseLabel,
                    playPauseIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                    localized.getString(R.string.notification_action_stop),
                    stopIntent
                ).build()
            )
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1)
            )
            .build()
    }

    private fun buildSubtitle(snap: ServiceSnapshot, localized: Context): String {
        val status = if (snap.isPlaying) {
            localized.getString(R.string.notification_playing)
        } else {
            localized.getString(R.string.notification_paused)
        }
        val layersPart = localized.resources.getQuantityString(
            R.plurals.mix_active_layers,
            snap.layerCount,
            snap.layerCount
        )
        return if (snap.timerActive && snap.timerRemainingSec > 0) {
            val mins = snap.timerRemainingSec / 60
            val secs = snap.timerRemainingSec % 60
            val timerText = "%d:%02d".format(mins, secs)
            localized.getString(
                R.string.notification_subtitle_timer_format,
                status,
                layersPart,
                timerText
            )
        } else {
            localized.getString(R.string.notification_subtitle_format, status, layersPart)
        }
    }

    private fun ensureNotificationChannel(localized: Context, language: AppLanguage) {
        if (lastChannelLanguage == language) return
        lastChannelLanguage = language
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                localized.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = localized.getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun registerScreenStateReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenStateReceiver, filter)
        }
        screenReceiverRegistered = true
    }

    private fun unregisterScreenStateReceiver() {
        if (!screenReceiverRegistered) return
        runCatching { unregisterReceiver(screenStateReceiver) }
        screenReceiverRegistered = false
    }

    private data class EnginePlaybackSnapshot(
        val isPlaying: Boolean,
        val layers: List<SoundLayer>,
        val presetId: String?,
        val presetName: String?,
        val isPresetModified: Boolean
    )

    private data class ServiceSnapshot(
        val isPlaying: Boolean,
        val layerCount: Int,
        val playbackTitle: String,
        val timerActive: Boolean,
        val focusActive: Boolean,
        val timerRemainingSec: Int,
        val appLanguage: AppLanguage
    )
}
