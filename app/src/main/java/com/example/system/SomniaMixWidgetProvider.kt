package com.example.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import com.example.MainActivity
import com.example.R
import com.example.SomniaApplication
import com.example.audio.ExternalControlsUpdater
import com.example.audio.PlaybackLabelFormatter
import com.example.audio.SomniaPlaybackService
import com.example.data.AppLocaleManager
import com.example.model.AppLanguage
import com.example.model.MixPreset
import com.example.model.localizedPresetName
import com.example.ui.components.formatDurationMmSs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal data class WidgetRenderSnapshot(
    val localized: Context,
    val title: String,
    val subtitle: String,
    val isPlaying: Boolean,
    val hasLayers: Boolean,
    val activePresetId: String?,
    val quickPresets: List<MixPreset>
)

internal object SomniaWidgetRenderer {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val PRESET_CHIP_IDS = intArrayOf(
        R.id.widget_preset_1,
        R.id.widget_preset_2,
        R.id.widget_preset_3,
        R.id.widget_preset_4,
        R.id.widget_preset_5,
        R.id.widget_preset_6
    )

    suspend fun loadSnapshot(context: Context): WidgetRenderSnapshot? {
        val app = context.applicationContext as? SomniaApplication ?: return null
        app.audioEngine.awaitInitialRestore()
        val settings = runCatching { app.settingsRepository.settingsFlow.first() }.getOrNull()
        val userPresets = runCatching { app.presetRepository.userPresetsFlow.first() }
            .getOrDefault(emptyList())

        val appLanguage: AppLanguage = settings?.appLanguage ?: AppLocaleManager.getPersistedLanguage(context)
        val localized = AppLocaleManager.localizedContext(context, appLanguage)
        val engine = app.audioEngine
        val layers = engine.layers.value
        val isPlaying = engine.isPlaying.value
        val timer = engine.timerState.value
        val focus = engine.focusState.value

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
            .take(6)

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

        return WidgetRenderSnapshot(
            localized = localized,
            title = title,
            subtitle = subtitle,
            isPlaying = isPlaying,
            hasLayers = layers.isNotEmpty(),
            activePresetId = engine.activePresetId.value,
            quickPresets = topPresets
        )
    }

    fun bindLayout(
        context: Context,
        @LayoutRes layoutRes: Int,
        snap: WidgetRenderSnapshot,
        presetCount: Int,
        hasSubtitle: Boolean = true,
        hasSurpriseButton: Boolean = false,
        hasStopButton: Boolean = false,
        hasPresetsHeader: Boolean = false,
        fillLastSlotWithSurprise: Boolean = false,
        requestCodeBase: Int = 4320
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutRes)
        val localized = snap.localized

        views.setTextViewText(R.id.widget_title, snap.title)
        if (hasSubtitle) {
            views.setTextViewText(R.id.widget_subtitle, snap.subtitle)
        }
        if (hasPresetsHeader) {
            views.setTextViewText(
                R.id.widget_presets_header,
                localized.getString(R.string.widget_quick_presets_header)
            )
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            requestCodeBase,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)

        views.setImageViewResource(
            R.id.widget_play_pause_btn,
            if (snap.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
        )
        views.setContentDescription(
            R.id.widget_play_pause_btn,
            localized.getString(if (snap.isPlaying) R.string.mix_pause else R.string.mix_play)
        )
        val transportIntent = if (!snap.hasLayers) {
            openAppIntent
        } else if (snap.isPlaying) {
            PendingIntent.getService(
                context,
                requestCodeBase + 1,
                Intent(context, SomniaPlaybackService::class.java).apply {
                    action = SomniaPlaybackService.ACTION_PAUSE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            servicePendingIntent(
                context = context,
                requestCode = requestCodeBase + 2,
                intent = Intent(context, SomniaPlaybackService::class.java).apply {
                    action = SomniaPlaybackService.ACTION_PLAY
                }
            )
        }
        views.setOnClickPendingIntent(R.id.widget_play_pause_btn, transportIntent)

        if (hasSurpriseButton) {
            val surpriseIntent = servicePendingIntent(
                context = context,
                requestCode = requestCodeBase + 3,
                intent = Intent(context, SomniaPlaybackService::class.java).apply {
                    action = SomniaPlaybackService.ACTION_SURPRISE_MIX
                }
            )
            views.setContentDescription(R.id.widget_surprise_btn, localized.getString(R.string.widget_surprise))
            views.setOnClickPendingIntent(R.id.widget_surprise_btn, surpriseIntent)
        }

        if (hasStopButton) {
            val stopIntent = PendingIntent.getService(
                context,
                requestCodeBase + 4,
                Intent(context, SomniaPlaybackService::class.java).apply {
                    action = SomniaPlaybackService.ACTION_STOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setContentDescription(R.id.widget_stop_btn, localized.getString(R.string.widget_stop))
            views.setOnClickPendingIntent(R.id.widget_stop_btn, stopIntent)
            views.setViewVisibility(R.id.widget_stop_btn, if (snap.hasLayers) View.VISIBLE else View.GONE)
        }

        for (i in 0 until presetCount) {
            val viewId = PRESET_CHIP_IDS[i]
            val preset = snap.quickPresets.getOrNull(i)
            val isSurpriseTile = preset == null && fillLastSlotWithSurprise && i == presetCount - 1
            if (isSurpriseTile) {
                views.setViewVisibility(viewId, View.VISIBLE)
                views.setTextViewText(viewId, localized.getString(R.string.widget_surprise))
                views.setInt(viewId, "setBackgroundResource", R.drawable.widget_chip_background)
                views.setTextColor(viewId, 0xFFC8D2FF.toInt())
                views.setOnClickPendingIntent(
                    viewId,
                    servicePendingIntent(
                        context = context,
                        requestCode = requestCodeBase + 20 + i,
                        intent = Intent(context, SomniaPlaybackService::class.java).apply {
                            action = SomniaPlaybackService.ACTION_SURPRISE_MIX
                        }
                    )
                )
            } else if (preset == null) {
                views.setViewVisibility(viewId, View.INVISIBLE)
            } else {
                val isActive = snap.activePresetId != null && snap.activePresetId == preset.id
                views.setViewVisibility(viewId, View.VISIBLE)
                views.setTextViewText(
                    viewId,
                    localizedPresetName(localized, preset.id, preset.name)
                )
                views.setInt(
                    viewId,
                    "setBackgroundResource",
                    if (isActive) R.drawable.widget_chip_active_background else R.drawable.widget_chip_background
                )
                views.setTextColor(
                    viewId,
                    if (isActive) 0xFFFFFFFF.toInt() else 0xFFE6EAF7.toInt()
                )
                val loadIntent = Intent(context, SomniaPlaybackService::class.java).apply {
                    action = SomniaPlaybackService.ACTION_LOAD_PRESET
                    putExtra(SomniaPlaybackService.EXTRA_PRESET_ID, preset.id)
                }
                views.setOnClickPendingIntent(
                    viewId,
                    servicePendingIntent(context, requestCodeBase + 10 + i, loadIntent)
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

class SomniaMixWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateAllWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        updateAllWidgets(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    companion object {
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

            SomniaWidgetRenderer.scope.launch {
                val snap = SomniaWidgetRenderer.loadSnapshot(context) ?: return@launch
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val responsive = RemoteViews(
                        mapOf(
                            SizeF(110f, 48f) to buildCompact(context, snap),
                            SizeF(220f, 48f) to buildWide(context, snap),
                            SizeF(220f, 108f) to buildMedium(context, snap),
                            SizeF(220f, 180f) to buildLarge(context, snap)
                        )
                    )
                    manager.updateAppWidget(ids, responsive)
                } else {
                    for (id in ids) {
                        val opts = manager.getAppWidgetOptions(id)
                        val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
                        val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                        val view = when {
                            minH < 95 && minW < 210 -> buildCompact(context, snap)
                            minH < 95 -> buildWide(context, snap)
                            minH >= 175 -> buildLarge(context, snap)
                            else -> buildMedium(context, snap)
                        }
                        manager.updateAppWidget(id, view)
                    }
                }
            }
        }

        private fun buildCompact(context: Context, snap: WidgetRenderSnapshot): RemoteViews =
            SomniaWidgetRenderer.bindLayout(
                context = context,
                layoutRes = R.layout.somnia_mix_widget_compact,
                snap = snap,
                presetCount = 0,
                requestCodeBase = 4320
            )

        private fun buildWide(context: Context, snap: WidgetRenderSnapshot): RemoteViews =
            SomniaWidgetRenderer.bindLayout(
                context = context,
                layoutRes = R.layout.somnia_mix_widget_wide,
                snap = snap,
                presetCount = 0,
                hasSurpriseButton = true,
                requestCodeBase = 4320
            )

        private fun buildMedium(context: Context, snap: WidgetRenderSnapshot): RemoteViews =
            SomniaWidgetRenderer.bindLayout(
                context = context,
                layoutRes = R.layout.somnia_mix_widget,
                snap = snap,
                presetCount = 3,
                hasSurpriseButton = true,
                requestCodeBase = 4320
            )

        private fun buildLarge(context: Context, snap: WidgetRenderSnapshot): RemoteViews =
            SomniaWidgetRenderer.bindLayout(
                context = context,
                layoutRes = R.layout.somnia_mix_widget_large,
                snap = snap,
                presetCount = 6,
                hasSurpriseButton = true,
                hasStopButton = true,
                hasPresetsHeader = true,
                fillLastSlotWithSurprise = true,
                requestCodeBase = 4320
            )
    }
}
