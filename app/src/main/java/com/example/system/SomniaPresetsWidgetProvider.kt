package com.example.system

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.example.R
import com.example.audio.ExternalControlsUpdater
import kotlinx.coroutines.launch

/**
 * Resizable home-screen preset launcher board ("Somnia Presets") for instant
 * one-tap soundscape switching alongside compact playback controls.
 */
class SomniaPresetsWidgetProvider : AppWidgetProvider() {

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
                manager.getAppWidgetIds(ComponentName(context, SomniaPresetsWidgetProvider::class.java))
            }.getOrNull() ?: return
            if (ids.isEmpty()) return

            SomniaWidgetRenderer.scope.launch {
                val snap = SomniaWidgetRenderer.loadSnapshot(context) ?: return@launch
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val responsive = RemoteViews(
                        mapOf(
                            SizeF(110f, 108f) to buildCompact(context, snap),
                            SizeF(220f, 108f) to buildWide(context, snap),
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
                            minW < 210 -> buildCompact(context, snap)
                            minH >= 175 -> buildLarge(context, snap)
                            else -> buildWide(context, snap)
                        }
                        manager.updateAppWidget(id, view)
                    }
                }
            }
        }

        private fun buildCompact(context: Context, snap: WidgetRenderSnapshot): RemoteViews =
            SomniaWidgetRenderer.bindLayout(
                context = context,
                layoutRes = R.layout.somnia_presets_widget_compact,
                snap = snap,
                presetCount = 4,
                hasSubtitle = false,
                fillLastSlotWithSurprise = true,
                requestCodeBase = 4420
            )

        private fun buildWide(context: Context, snap: WidgetRenderSnapshot): RemoteViews =
            SomniaWidgetRenderer.bindLayout(
                context = context,
                layoutRes = R.layout.somnia_presets_widget,
                snap = snap,
                presetCount = 6,
                hasSubtitle = true,
                hasSurpriseButton = true,
                fillLastSlotWithSurprise = true,
                requestCodeBase = 4420
            )

        private fun buildLarge(context: Context, snap: WidgetRenderSnapshot): RemoteViews =
            SomniaWidgetRenderer.bindLayout(
                context = context,
                layoutRes = R.layout.somnia_mix_widget_large,
                snap = snap,
                presetCount = 6,
                hasSubtitle = true,
                hasSurpriseButton = true,
                hasStopButton = true,
                hasPresetsHeader = true,
                fillLastSlotWithSurprise = true,
                requestCodeBase = 4420
            )
    }
}
