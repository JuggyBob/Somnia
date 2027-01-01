package com.example.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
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

internal data class WidgetPageSlice<T>(
    val pageIndex: Int,
    val totalPages: Int,
    val items: List<T>
)

internal data class WidgetRenderSnapshot(
    val localized: Context,
    val title: String,
    val subtitle: String,
    val isPlaying: Boolean,
    val hasLayers: Boolean,
    val activePresetId: String?,
    val allPresets: List<MixPreset>
)

internal object SomniaWidgetPrefs {
    private const val PREFS_NAME = "somnia_widget_prefs"
    private const val KEY_PREFIX = "widget_page_"

    fun getPage(context: Context, appWidgetId: Int): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt("$KEY_PREFIX$appWidgetId", 0)
            .coerceAtLeast(0)
    }

    fun setPage(context: Context, appWidgetId: Int, page: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt("$KEY_PREFIX$appWidgetId", page.coerceAtLeast(0))
            .apply()
    }

    fun clearWidget(context: Context, appWidgetId: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("$KEY_PREFIX$appWidgetId")
            .apply()
    }
}

internal object SomniaWidgetRenderer {
    const val ACTION_PAGE_PREV = "com.example.somnia.ACTION_WIDGET_PAGE_PREV"
    const val ACTION_PAGE_NEXT = "com.example.somnia.ACTION_WIDGET_PAGE_NEXT"
    const val EXTRA_PAGE_SIZE = "extra_widget_page_size"

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val PRESET_CHIP_IDS = intArrayOf(
        R.id.widget_preset_1,
        R.id.widget_preset_2,
        R.id.widget_preset_3,
        R.id.widget_preset_4,
        R.id.widget_preset_5,
        R.id.widget_preset_6
    )

    fun <T> computePageSlice(items: List<T>, requestedPage: Int, pageSize: Int): WidgetPageSlice<T> {
        if (pageSize <= 0 || items.isEmpty()) {
            return WidgetPageSlice(pageIndex = 0, totalPages = 1, items = emptyList())
        }
        val totalPages = ((items.size - 1) / pageSize) + 1
        val safePage = requestedPage.coerceIn(0, totalPages - 1)
        val start = safePage * pageSize
        val end = (start + pageSize).coerceAtMost(items.size)
        return WidgetPageSlice(
            pageIndex = safePage,
            totalPages = totalPages,
            items = items.subList(start, end)
        )
    }

    fun stepPage(currentPage: Int, delta: Int, totalItems: Int, pageSize: Int): Int {
        if (pageSize <= 0 || totalItems <= 0) return 0
        val totalPages = ((totalItems - 1) / pageSize) + 1
        if (totalPages <= 1) return 0
        return ((currentPage + delta) % totalPages + totalPages) % totalPages
    }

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
        // Expose all unique presets (pinned first, then user & built-in) for paginated browsing.
        val allPresets = (builtIns.filter { it.isPinned } +
            sortedUsers.filter { it.isPinned } +
            sortedUsers +
            builtIns)
            .distinctBy { it.id }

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
            allPresets = allPresets
        )
    }

    fun bindLayout(
        context: Context,
        providerClass: Class<out AppWidgetProvider>,
        appWidgetId: Int,
        @LayoutRes layoutRes: Int,
        snap: WidgetRenderSnapshot,
        presetCount: Int,
        rowIds: IntArray = intArrayOf(),
        chipsPerRow: Int = 3,
        hasSubtitle: Boolean = true,
        hasSurpriseButton: Boolean = false,
        hasStopButton: Boolean = false,
        hasPresetsHeader: Boolean = false,
        hasPagerContainer: Boolean = false,
        hasFooterContainer: Boolean = false,
        fillLastSlotWithSurprise: Boolean = false,
        requestCodeBase: Int = 4320
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutRes)
        val localized = snap.localized
        // Unique per-widget request code bucket so multiple widget instances never overwrite PendingIntents.
        val idOffset = ((appWidgetId and 0x3FF) * 32)
        val base = requestCodeBase + idOffset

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
            base,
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
                base + 1,
                Intent(context, SomniaPlaybackService::class.java).apply {
                    action = SomniaPlaybackService.ACTION_PAUSE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            servicePendingIntent(
                context = context,
                requestCode = base + 2,
                intent = Intent(context, SomniaPlaybackService::class.java).apply {
                    action = SomniaPlaybackService.ACTION_PLAY
                }
            )
        }
        views.setOnClickPendingIntent(R.id.widget_play_pause_btn, transportIntent)

        if (hasSurpriseButton) {
            val surpriseIntent = servicePendingIntent(
                context = context,
                requestCode = base + 3,
                intent = Intent(context, SomniaPlaybackService::class.java).apply {
                    action = SomniaPlaybackService.ACTION_SURPRISE_MIX
                }
            )
            views.setContentDescription(R.id.widget_surprise_btn, localized.getString(R.string.widget_surprise))
            views.setOnClickPendingIntent(R.id.widget_surprise_btn, surpriseIntent)
        }

        val showStop = hasStopButton && snap.hasLayers
        if (hasStopButton) {
            val stopIntent = PendingIntent.getService(
                context,
                base + 4,
                Intent(context, SomniaPlaybackService::class.java).apply {
                    action = SomniaPlaybackService.ACTION_STOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setContentDescription(R.id.widget_stop_btn, localized.getString(R.string.widget_stop))
            views.setOnClickPendingIntent(R.id.widget_stop_btn, stopIntent)
            views.setViewVisibility(R.id.widget_stop_btn, if (showStop) View.VISIBLE else View.GONE)
        }

        // Clamp in memory only — never overwrite SharedPreferences here, because Android 12+
        // builds Compact/Wide (presetCount = 0) in the same pass as Medium/Large (3 / 6).
        val currentPage = SomniaWidgetPrefs.getPage(context, appWidgetId)
        val slice = computePageSlice(snap.allPresets, currentPage, presetCount)

        // Track which slots are populated so wholly empty rows collapse cleanly with View.GONE.
        val populatedFlags = BooleanArray(presetCount)
        for (i in 0 until presetCount) {
            val viewId = PRESET_CHIP_IDS[i]
            val preset = slice.items.getOrNull(i)
            val isSurpriseTile = preset == null &&
                fillLastSlotWithSurprise &&
                slice.pageIndex == slice.totalPages - 1 &&
                i == slice.items.size &&
                i < presetCount
            if (isSurpriseTile) {
                populatedFlags[i] = true
                views.setViewVisibility(viewId, View.VISIBLE)
                views.setTextViewText(viewId, localized.getString(R.string.widget_surprise))
                views.setInt(viewId, "setBackgroundResource", R.drawable.widget_chip_background)
                views.setTextColor(viewId, 0xFFC8D2FF.toInt())
                views.setOnClickPendingIntent(
                    viewId,
                    servicePendingIntent(
                        context = context,
                        requestCode = base + 20 + i,
                        intent = Intent(context, SomniaPlaybackService::class.java).apply {
                            action = SomniaPlaybackService.ACTION_SURPRISE_MIX
                        }
                    )
                )
            } else if (preset == null) {
                views.setViewVisibility(viewId, View.INVISIBLE)
                views.setOnClickPendingIntent(viewId, null)
            } else {
                populatedFlags[i] = true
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
                    servicePendingIntent(context, base + 10 + i, loadIntent)
                )
            }
        }

        if (rowIds.isNotEmpty() && chipsPerRow > 0) {
            for (rowIdx in rowIds.indices) {
                val start = rowIdx * chipsPerRow
                val end = (start + chipsPerRow).coerceAtMost(presetCount)
                val rowHasAny = (start until end).any { populatedFlags.getOrNull(it) == true }
                // Keep empty rows INVISIBLE on multi-page layouts so pills stay uniform height when flipping pages.
                val emptyVisibility = if (slice.totalPages > 1) View.INVISIBLE else View.GONE
                views.setViewVisibility(rowIds[rowIdx], if (rowHasAny) View.VISIBLE else emptyVisibility)
            }
        }

        val showPager = presetCount > 0 && slice.totalPages > 1
        if (hasPagerContainer) {
            views.setViewVisibility(R.id.widget_pager_row, if (showPager) View.VISIBLE else View.GONE)
        }
        if (hasFooterContainer) {
            views.setViewVisibility(R.id.widget_footer_row, if (showPager || showStop) View.VISIBLE else View.GONE)
        }
        if (hasPagerContainer || hasFooterContainer) {
            val pagerVis = if (showPager) View.VISIBLE else View.GONE
            views.setViewVisibility(R.id.widget_page_prev_btn, pagerVis)
            views.setViewVisibility(R.id.widget_page_next_btn, pagerVis)
            views.setViewVisibility(R.id.widget_page_indicator, pagerVis)
            if (showPager) {
                views.setTextViewText(
                    R.id.widget_page_indicator,
                    localized.getString(
                        R.string.widget_page_indicator,
                        slice.pageIndex + 1,
                        slice.totalPages
                    )
                )
                views.setContentDescription(
                    R.id.widget_page_prev_btn,
                    localized.getString(R.string.widget_prev_page)
                )
                views.setContentDescription(
                    R.id.widget_page_next_btn,
                    localized.getString(R.string.widget_next_page)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_page_prev_btn,
                    pagerPendingIntent(
                        context = context,
                        providerClass = providerClass,
                        action = ACTION_PAGE_PREV,
                        appWidgetId = appWidgetId,
                        pageSize = presetCount,
                        requestCode = base + 29
                    )
                )
                views.setOnClickPendingIntent(
                    R.id.widget_page_next_btn,
                    pagerPendingIntent(
                        context = context,
                        providerClass = providerClass,
                        action = ACTION_PAGE_NEXT,
                        appWidgetId = appWidgetId,
                        pageSize = presetCount,
                        requestCode = base + 30
                    )
                )
            }
        }

        return views
    }

    fun handlePageAction(
        context: Context,
        intent: Intent,
        pendingResult: BroadcastReceiver.PendingResult? = null,
        onRefreshWidget: (Int, WidgetRenderSnapshot) -> Unit
    ): Boolean {
        val action = intent.action ?: return false
        if (action != ACTION_PAGE_PREV && action != ACTION_PAGE_NEXT) return false
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            pendingResult?.finish()
            return true
        }
        val pageSize = intent.getIntExtra(EXTRA_PAGE_SIZE, 6).coerceAtLeast(1)
        val delta = if (action == ACTION_PAGE_NEXT) 1 else -1

        scope.launch {
            try {
                val snap = loadSnapshot(context) ?: return@launch
                val current = SomniaWidgetPrefs.getPage(context, appWidgetId)
                val next = stepPage(current, delta, snap.allPresets.size, pageSize)
                SomniaWidgetPrefs.setPage(context, appWidgetId, next)
                // Push the updated RemoteViews synchronously inside this coroutine before releasing goAsync().
                onRefreshWidget(appWidgetId, snap)
            } finally {
                pendingResult?.finish()
            }
        }
        return true
    }

    internal fun pagerPendingIntent(
        context: Context,
        providerClass: Class<out AppWidgetProvider>,
        action: String,
        appWidgetId: Int,
        pageSize: Int,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, providerClass).apply {
            this.action = action
            `package` = context.packageName
            data = Uri.parse("somnia://widget/$appWidgetId/$action/$pageSize")
            addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(EXTRA_PAGE_SIZE, pageSize)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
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

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == SomniaWidgetRenderer.ACTION_PAGE_PREV ||
            action == SomniaWidgetRenderer.ACTION_PAGE_NEXT
        ) {
            val pendingResult = goAsync()
            val handled = SomniaWidgetRenderer.handlePageAction(
                context = context,
                intent = intent,
                pendingResult = pendingResult
            ) { widgetId, snap ->
                updateWidgetsSync(
                    context = context,
                    manager = AppWidgetManager.getInstance(context),
                    ids = intArrayOf(widgetId),
                    snap = snap
                )
            }
            if (!handled) {
                pendingResult.finish()
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateAllWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { SomniaWidgetPrefs.clearWidget(context, it) }
        super.onDeleted(context, appWidgetIds)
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
                updateWidgetsSync(context, manager, ids, snap)
            }
        }

        internal fun updateWidgetsSync(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray,
            snap: WidgetRenderSnapshot
        ) {
            for (id in ids) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val responsive = RemoteViews(
                        mapOf(
                            SizeF(110f, 48f) to buildCompact(context, id, snap),
                            SizeF(220f, 48f) to buildWide(context, id, snap),
                            SizeF(220f, 108f) to buildMedium(context, id, snap),
                            SizeF(220f, 180f) to buildLarge(context, id, snap)
                        )
                    )
                    runCatching { manager.updateAppWidget(id, responsive) }
                } else {
                    val opts = manager.getAppWidgetOptions(id)
                    val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
                    val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                    val view = when {
                        minH < 95 && minW < 210 -> buildCompact(context, id, snap)
                        minH < 95 -> buildWide(context, id, snap)
                        minH >= 175 -> buildLarge(context, id, snap)
                        else -> buildMedium(context, id, snap)
                    }
                    runCatching { manager.updateAppWidget(id, view) }
                }
            }
        }

        internal fun buildCompact(context: Context, appWidgetId: Int, snap: WidgetRenderSnapshot): RemoteViews =
            SomniaWidgetRenderer.bindLayout(
                context = context,
                providerClass = SomniaMixWidgetProvider::class.java,
                appWidgetId = appWidgetId,
                layoutRes = R.layout.somnia_mix_widget_compact,
                snap = snap,
                presetCount = 0,
                requestCodeBase = 10_000
            )

        internal fun buildWide(context: Context, appWidgetId: Int, snap: WidgetRenderSnapshot): RemoteViews =
            SomniaWidgetRenderer.bindLayout(
                context = context,
                providerClass = SomniaMixWidgetProvider::class.java,
                appWidgetId = appWidgetId,
                layoutRes = R.layout.somnia_mix_widget_wide,
                snap = snap,
                presetCount = 0,
                hasSurpriseButton = true,
                requestCodeBase = 110_000
            )

        internal fun buildMedium(context: Context, appWidgetId: Int, snap: WidgetRenderSnapshot): RemoteViews =
            SomniaWidgetRenderer.bindLayout(
                context = context,
                providerClass = SomniaMixWidgetProvider::class.java,
                appWidgetId = appWidgetId,
                layoutRes = R.layout.somnia_mix_widget,
                snap = snap,
                presetCount = 3,
                rowIds = intArrayOf(R.id.widget_presets_row_1),
                chipsPerRow = 3,
                hasSurpriseButton = true,
                hasPagerContainer = true,
                requestCodeBase = 210_000
            )

        internal fun buildLarge(context: Context, appWidgetId: Int, snap: WidgetRenderSnapshot): RemoteViews =
            SomniaWidgetRenderer.bindLayout(
                context = context,
                providerClass = SomniaMixWidgetProvider::class.java,
                appWidgetId = appWidgetId,
                layoutRes = R.layout.somnia_mix_widget_large,
                snap = snap,
                presetCount = 6,
                rowIds = intArrayOf(R.id.widget_presets_row_1, R.id.widget_presets_row_2),
                chipsPerRow = 3,
                hasSurpriseButton = true,
                hasStopButton = true,
                hasPresetsHeader = true,
                hasFooterContainer = true,
                fillLastSlotWithSurprise = true,
                requestCodeBase = 310_000
            )
    }
}
