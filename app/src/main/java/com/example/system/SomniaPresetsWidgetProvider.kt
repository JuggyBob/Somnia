package com.example.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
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
import androidx.core.content.ContextCompat
import com.example.R
import com.example.audio.ExternalControlsUpdater
import com.example.audio.SomniaPlaybackService
import kotlinx.coroutines.launch

/**
 * Resizable home-screen preset launcher board ("Somnia Presets") with a natively
 * scrollable GridView of fixed-height pills so unlimited presets never clip or squish.
 */
class SomniaPresetsWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_GRID_ITEM_CLICK) {
            val isSurprise = intent.getBooleanExtra(EXTRA_IS_SURPRISE, false)
            val presetId = intent.getStringExtra(EXTRA_PRESET_ID)
            val serviceIntent = Intent(context, SomniaPlaybackService::class.java).apply {
                if (isSurprise) {
                    action = SomniaPlaybackService.ACTION_SURPRISE_MIX
                } else if (!presetId.isNullOrBlank()) {
                    action = SomniaPlaybackService.ACTION_LOAD_PRESET
                    putExtra(SomniaPlaybackService.EXTRA_PRESET_ID, presetId)
                } else {
                    return
                }
            }
            runCatching { ContextCompat.startForegroundService(context, serviceIntent) }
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
        const val ACTION_GRID_ITEM_CLICK = "com.example.somnia.ACTION_PRESETS_GRID_ITEM_CLICK"
        const val EXTRA_PRESET_ID = "extra_grid_preset_id"
        const val EXTRA_IS_SURPRISE = "extra_grid_is_surprise"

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
                manager.getAppWidgetIds(ComponentName(context, SomniaPresetsWidgetProvider::class.java))
            }.getOrNull() ?: return
            if (ids.isEmpty()) return

            SomniaWidgetRenderer.scope.launch {
                val snap = SomniaWidgetRenderer.loadSnapshot(context) ?: return@launch
                updateWidgetsSync(context, manager, ids, snap)
            }
        }

        @Suppress("DEPRECATION")
        internal fun updateWidgetsSync(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray,
            snap: WidgetRenderSnapshot
        ) {
            SomniaWidgetSnapshotCache.put(snap)
            for (id in ids) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val responsive = RemoteViews(
                        mapOf(
                            SizeF(110f, 108f) to buildCompact(context, id, snap),
                            SizeF(220f, 108f) to buildWide(context, id, snap),
                            SizeF(220f, 180f) to buildLarge(context, id, snap)
                        )
                    )
                    runCatching { manager.updateAppWidget(id, responsive) }
                } else {
                    val opts = manager.getAppWidgetOptions(id)
                    val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
                    val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                    val view = when {
                        minW < 210 -> buildCompact(context, id, snap)
                        minH >= 175 -> buildLarge(context, id, snap)
                        else -> buildWide(context, id, snap)
                    }
                    runCatching { manager.updateAppWidget(id, view) }
                }
            }
            runCatching { manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_presets_grid) }
        }

        @Suppress("DEPRECATION")
        private fun bindGridLayout(
            context: Context,
            appWidgetId: Int,
            @LayoutRes layoutRes: Int,
            snap: WidgetRenderSnapshot,
            hasSubtitle: Boolean,
            hasSurpriseButton: Boolean,
            hasStopButton: Boolean,
            hasPresetsHeader: Boolean,
            hasFooterContainer: Boolean,
            requestCodeBase: Int
        ): RemoteViews {
            val views = SomniaWidgetRenderer.bindLayout(
                context = context,
                providerClass = SomniaPresetsWidgetProvider::class.java,
                appWidgetId = appWidgetId,
                layoutRes = layoutRes,
                snap = snap,
                presetCount = 0,
                hasSubtitle = hasSubtitle,
                hasSurpriseButton = hasSurpriseButton,
                hasStopButton = hasStopButton,
                hasPresetsHeader = hasPresetsHeader,
                hasFooterContainer = false,
                requestCodeBase = requestCodeBase
            )

            val adapterIntent = Intent(context, SomniaPresetsRemoteViewsService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                // Unique URI per widget & layout variant prevents Android from sharing a stale adapter.
                data = Uri.parse("somnia://presets-grid/$appWidgetId/$requestCodeBase")
            }
            views.setRemoteAdapter(R.id.widget_presets_grid, adapterIntent)

            val templateIntent = Intent(context, SomniaPresetsWidgetProvider::class.java).apply {
                action = ACTION_GRID_ITEM_CLICK
                `package` = context.packageName
                data = Uri.parse("somnia://presets-click/$appWidgetId/$requestCodeBase")
                addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val mutabilityFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_MUTABLE
            } else {
                0
            }
            val templatePendingIntent = PendingIntent.getBroadcast(
                context,
                requestCodeBase + ((appWidgetId and 0x3FF) * 32) + 31,
                templateIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or mutabilityFlag
            )
            views.setPendingIntentTemplate(R.id.widget_presets_grid, templatePendingIntent)

            if (hasFooterContainer) {
                val showStop = hasStopButton && snap.hasLayers
                views.setViewVisibility(R.id.widget_page_indicator, View.GONE)
                views.setViewVisibility(R.id.widget_footer_row, if (showStop) View.VISIBLE else View.GONE)
            }

            return views
        }

        internal fun buildCompact(context: Context, appWidgetId: Int, snap: WidgetRenderSnapshot): RemoteViews =
            bindGridLayout(
                context = context,
                appWidgetId = appWidgetId,
                layoutRes = R.layout.somnia_presets_widget_compact,
                snap = snap,
                hasSubtitle = false,
                hasSurpriseButton = false,
                hasStopButton = false,
                hasPresetsHeader = false,
                hasFooterContainer = false,
                requestCodeBase = 410_000
            )

        internal fun buildWide(context: Context, appWidgetId: Int, snap: WidgetRenderSnapshot): RemoteViews =
            bindGridLayout(
                context = context,
                appWidgetId = appWidgetId,
                layoutRes = R.layout.somnia_presets_widget,
                snap = snap,
                hasSubtitle = true,
                hasSurpriseButton = true,
                hasStopButton = false,
                hasPresetsHeader = false,
                hasFooterContainer = false,
                requestCodeBase = 510_000
            )

        internal fun buildLarge(context: Context, appWidgetId: Int, snap: WidgetRenderSnapshot): RemoteViews =
            bindGridLayout(
                context = context,
                appWidgetId = appWidgetId,
                layoutRes = R.layout.somnia_presets_widget_large,
                snap = snap,
                hasSubtitle = true,
                hasSurpriseButton = true,
                hasStopButton = true,
                hasPresetsHeader = true,
                hasFooterContainer = true,
                requestCodeBase = 610_000
            )
    }
}
