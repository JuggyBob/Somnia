package com.example.system

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.example.R
import com.example.audio.ExternalControlsUpdater
import kotlinx.coroutines.launch

/**
 * Resizable home-screen preset launcher board ("Somnia Presets") for instant
 * one-tap soundscape switching across any number of built-in and custom presets.
 */
class SomniaPresetsWidgetProvider : AppWidgetProvider() {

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
            ) { widgetId ->
                updateAllWidgets(context, specificIds = intArrayOf(widgetId))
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
                manager.getAppWidgetIds(ComponentName(context, SomniaPresetsWidgetProvider::class.java))
            }.getOrNull() ?: return
            if (ids.isEmpty()) return

            SomniaWidgetRenderer.scope.launch {
                val snap = SomniaWidgetRenderer.loadSnapshot(context) ?: return@launch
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
            }
        }

        internal fun buildCompact(context: Context, appWidgetId: Int, snap: WidgetRenderSnapshot): RemoteViews =
            SomniaWidgetRenderer.bindLayout(
                context = context,
                providerClass = SomniaPresetsWidgetProvider::class.java,
                appWidgetId = appWidgetId,
                layoutRes = R.layout.somnia_presets_widget_compact,
                snap = snap,
                presetCount = 4,
                rowIds = intArrayOf(R.id.widget_presets_row_1, R.id.widget_presets_row_2),
                chipsPerRow = 2,
                hasSubtitle = false,
                hasPagerContainer = true,
                fillLastSlotWithSurprise = true,
                requestCodeBase = 410_000
            )

        internal fun buildWide(context: Context, appWidgetId: Int, snap: WidgetRenderSnapshot): RemoteViews =
            SomniaWidgetRenderer.bindLayout(
                context = context,
                providerClass = SomniaPresetsWidgetProvider::class.java,
                appWidgetId = appWidgetId,
                layoutRes = R.layout.somnia_presets_widget,
                snap = snap,
                presetCount = 6,
                rowIds = intArrayOf(R.id.widget_presets_row_1, R.id.widget_presets_row_2),
                chipsPerRow = 3,
                hasSubtitle = true,
                hasSurpriseButton = true,
                hasPagerContainer = true,
                fillLastSlotWithSurprise = true,
                requestCodeBase = 510_000
            )

        internal fun buildLarge(context: Context, appWidgetId: Int, snap: WidgetRenderSnapshot): RemoteViews =
            SomniaWidgetRenderer.bindLayout(
                context = context,
                providerClass = SomniaPresetsWidgetProvider::class.java,
                appWidgetId = appWidgetId,
                layoutRes = R.layout.somnia_presets_widget_large,
                snap = snap,
                presetCount = 8,
                rowIds = intArrayOf(
                    R.id.widget_presets_row_1,
                    R.id.widget_presets_row_2,
                    R.id.widget_presets_row_3,
                    R.id.widget_presets_row_4
                ),
                chipsPerRow = 2,
                hasSubtitle = true,
                hasSurpriseButton = true,
                hasStopButton = true,
                hasPresetsHeader = true,
                hasFooterContainer = true,
                fillLastSlotWithSurprise = true,
                requestCodeBase = 610_000
            )
    }
}
