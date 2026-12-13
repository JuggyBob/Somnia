package com.example.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.SomniaApplication
import com.example.audio.ExternalControlsUpdater
import com.example.audio.PlaybackLabelFormatter
import com.example.audio.SomniaPlaybackService
import com.example.data.AppLocaleManager
import com.example.model.MixPreset
import com.example.model.localizedPresetName
import com.example.ui.components.formatDurationMmSs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SomniaMixWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateAllWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun register() {
            ExternalControlsUpdater.registerWidgetUpdater { ctx ->
                updateAllWidgets(ctx)
            }
        }

        fun updateAllWidgets(
            context: Context,
            manager: AppWidgetManager = AppWidgetManager.getInstance(context),
            specificIds: IntArray? = null
        ) {
            val ids = specificIds ?: runCatching {
                manager.getAppWidgetIds(ComponentName(context, SomniaMixWidgetProvider::class.java))
            }.getOrNull() ?: return
            if (ids.isEmpty()) return

            scope.launch {
                val app = context.applicationContext as? SomniaApplication ?: return@launch
                app.audioEngine.awaitInitialRestore()
                val settings = runCatching { app.settingsRepository.settingsFlow.first() }.getOrNull()
                val userPresets = runCatching { app.presetRepository.userPresetsFlow.first() }
                    .getOrDefault(emptyList())

                val pinnedBuiltIns = settings?.pinnedBuiltInPresetIds.orEmpty()
                val builtIns = app.presetRepository.builtInPresets
                    .map { it.copy(isPinned = it.id in pinnedBuiltIns) }
                    .sortedByDescending { it.isPinned }
                val sortedUsers = userPresets.sortedWith(
                    compareByDescending<MixPreset> { it.isPinned }.thenByDescending { it.createdAt }
                )
                val topPresets = (builtIns.filter { it.isPinned } +
                    sortedUsers.filter { it.isPinned } +
                    builtIns +
                    sortedUsers)
                    .distinctBy { it.id }
                    .take(2)

                val views = buildRemoteViews(
                    context = context,
                    app = app,
                    appLanguage = settings?.appLanguage ?: AppLocaleManager.getPersistedLanguage(context),
                    quickPresets = topPresets
                )
                manager.updateAppWidget(ids, views)
            }
        }

        private fun buildRemoteViews(
            context: Context,
            app: SomniaApplication,
            appLanguage: com.example.model.AppLanguage,
            quickPresets: List<MixPreset>
        ): RemoteViews {
            val localized = AppLocaleManager.localizedContext(context, appLanguage)
            val engine = app.audioEngine
            val layers = engine.layers.value
            val isPlaying = engine.isPlaying.value
            val timer = engine.timerState.value
            val focus = engine.focusState.value

            val views = RemoteViews(context.packageName, R.layout.somnia_mix_widget)

            val title = if (layers.isEmpty()) {
                localized.getString(R.string.widget_empty_title)
            } else {
                PlaybackLabelFormatter.buildLocalizedPlaybackTitle(
                    context = localized,
                    presetId = engine.activePresetId.value,
                    presetName = engine.activePresetName.value,
                    isPresetModified = engine.isPresetModified.value,
                    layers = layers,
                    fallbackAppName = localized.getString(R.string.app_name)
                )
            }

            val subtitle = if (layers.isEmpty()) {
                localized.getString(R.string.widget_empty_subtitle)
            } else {
                val status = localized.getString(
                    if (isPlaying) R.string.notification_playing else R.string.notification_paused
                )
                val layersPart = localized.resources.getQuantityString(
                    R.plurals.mix_active_layers,
                    layers.size,
                    layers.size
                )
                val remainingMs = when {
                    focus.isActive && focus.remainingMs > 0L -> focus.remainingMs
                    timer.isActive && timer.remainingMs > 0L -> timer.remainingMs
                    else -> 0L
                }
                if (remainingMs > 0L) {
                    localized.getString(
                        R.string.notification_subtitle_timer_format,
                        status,
                        layersPart,
                        formatDurationMmSs(remainingMs)
                    )
                } else {
                    localized.getString(R.string.notification_subtitle_format, status, layersPart)
                }
            }

            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_subtitle, subtitle)

            val openAppIntent = PendingIntent.getActivity(
                context,
                4320,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)

            views.setImageViewResource(
                R.id.widget_play_pause_btn,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )
            views.setContentDescription(
                R.id.widget_play_pause_btn,
                localized.getString(if (isPlaying) R.string.mix_pause else R.string.mix_play)
            )

            val transportPendingIntent = if (layers.isEmpty()) {
                openAppIntent
            } else if (isPlaying) {
                PendingIntent.getService(
                    context,
                    4321,
                    Intent(context, SomniaPlaybackService::class.java).apply {
                        action = SomniaPlaybackService.ACTION_PAUSE
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                servicePendingIntent(
                    context = context,
                    requestCode = 4322,
                    intent = Intent(context, SomniaPlaybackService::class.java).apply {
                        action = SomniaPlaybackService.ACTION_PLAY
                    }
                )
            }
            views.setOnClickPendingIntent(R.id.widget_play_pause_btn, transportPendingIntent)

            val chipIds = listOf(R.id.widget_preset_1, R.id.widget_preset_2)
            chipIds.forEachIndexed { index, viewId ->
                val preset = quickPresets.getOrNull(index)
                if (preset == null) {
                    views.setViewVisibility(viewId, View.GONE)
                } else {
                    views.setViewVisibility(viewId, View.VISIBLE)
                    views.setTextViewText(
                        viewId,
                        localizedPresetName(localized, preset.id, preset.name)
                    )
                    val loadIntent = Intent(context, SomniaPlaybackService::class.java).apply {
                        action = SomniaPlaybackService.ACTION_LOAD_PRESET
                        putExtra(SomniaPlaybackService.EXTRA_PRESET_ID, preset.id)
                    }
                    views.setOnClickPendingIntent(
                        viewId,
                        servicePendingIntent(context, 4330 + index, loadIntent)
                    )
                }
            }

            return views
        }

        private fun servicePendingIntent(
            context: Context,
            requestCode: Int,
            intent: Intent
        ): PendingIntent {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                PendingIntent.getService(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
        }
    }
}
