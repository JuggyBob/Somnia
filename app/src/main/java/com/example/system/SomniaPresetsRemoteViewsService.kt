package com.example.system

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.R
import com.example.model.localizedPresetName
import kotlinx.coroutines.runBlocking

internal data class WidgetPresetGridItem(
    val id: String,
    val label: String,
    val isActive: Boolean,
    val isSurprise: Boolean
)

/**
 * Native RemoteViewsService powering the scrollable GridView in the "Somnia Presets" widget.
 * Supports unlimited presets with fixed-height pills so rows never clip or squish.
 */
class SomniaPresetsRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        return SomniaPresetsRemoteViewsFactory(applicationContext, widgetId)
    }
}

internal class SomniaPresetsRemoteViewsFactory(
    private val context: Context,
    private val appWidgetId: Int
) : RemoteViewsService.RemoteViewsFactory {

    @Volatile
    private var items: List<WidgetPresetGridItem> = emptyList()

    override fun onCreate() {
        loadFromSnapshot(SomniaWidgetSnapshotCache.get())
    }

    override fun onDataSetChanged() {
        val fresh = runCatching {
            runBlocking { SomniaWidgetRenderer.loadSnapshot(context) }
        }.getOrNull() ?: SomniaWidgetSnapshotCache.get()
        if (fresh != null) {
            SomniaWidgetSnapshotCache.put(fresh)
        }
        loadFromSnapshot(fresh)
    }

    internal fun loadFromSnapshot(snap: WidgetRenderSnapshot?) {
        if (snap == null) {
            items = emptyList()
            return
        }
        val mapped = snap.allPresets.map { preset ->
            WidgetPresetGridItem(
                id = preset.id,
                label = localizedPresetName(snap.localized, preset.id, preset.name),
                isActive = snap.activePresetId != null && snap.activePresetId == preset.id,
                isSurprise = false
            )
        }
        val surpriseItem = WidgetPresetGridItem(
            id = "__somnia_surprise__",
            label = snap.localized.getString(R.string.widget_surprise),
            isActive = false,
            isSurprise = true
        )
        items = mapped + surpriseItem
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.somnia_widget_preset_item)
        val item = items.getOrNull(position) ?: return views

        views.setTextViewText(R.id.widget_preset_item_text, item.label)
        views.setInt(
            R.id.widget_preset_item_text,
            "setBackgroundResource",
            if (item.isActive) R.drawable.widget_chip_active_background else R.drawable.widget_chip_background
        )
        val textColor = when {
            item.isActive -> 0xFFFFFFFF.toInt()
            item.isSurprise -> 0xFFC8D2FF.toInt()
            else -> 0xFFE6EAF7.toInt()
        }
        views.setTextColor(R.id.widget_preset_item_text, textColor)

        val fillInIntent = Intent().apply {
            if (item.isSurprise) {
                putExtra(SomniaPresetsWidgetProvider.EXTRA_IS_SURPRISE, true)
            } else {
                putExtra(SomniaPresetsWidgetProvider.EXTRA_PRESET_ID, item.id)
            }
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        views.setOnClickFillInIntent(R.id.widget_preset_item_text, fillInIntent)
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long {
        val item = items.getOrNull(position) ?: return position.toLong()
        return item.id.hashCode().toLong()
    }

    override fun hasStableIds(): Boolean = true
}

internal object SomniaWidgetSnapshotCache {
    @Volatile
    private var latest: WidgetRenderSnapshot? = null

    fun put(snapshot: WidgetRenderSnapshot) {
        latest = snapshot
    }

    fun get(): WidgetRenderSnapshot? = latest
}
