package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.TileService
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Coordinates updates to Android system surfaces (Quick Settings tile and home-screen widgets)
 * whenever playback, active mix, preset pins, or timers change.
 */
object ExternalControlsUpdater {
    private val widgetUpdaters = CopyOnWriteArrayList<(Context) -> Unit>()

    fun registerWidgetUpdater(updater: (Context) -> Unit) {
        if (!widgetUpdaters.contains(updater)) {
            widgetUpdaters.add(updater)
        }
    }

    fun notifyAll(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                TileService.requestListeningState(
                    context,
                    ComponentName(context, "com.example.system.SomniaQuickSettingsTileService")
                )
            }
        }
        widgetUpdaters.forEach { updater ->
            runCatching { updater.invoke(context) }
        }
    }
}
