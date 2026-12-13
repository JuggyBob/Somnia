package com.example.system

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity
import com.example.R
import com.example.SomniaApplication
import com.example.audio.PlaybackLabelFormatter
import com.example.audio.SomniaPlaybackService
import com.example.data.AppLocaleManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class SomniaQuickSettingsTileService : TileService() {

    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onTileAdded() {
        super.onTileAdded()
        refreshTile()
    }

    override fun onStartListening() {
        super.onStartListening()
        val app = application as? SomniaApplication
        if (app != null) {
            tileScope.launch {
                app.audioEngine.awaitInitialRestore()
                refreshTile()
            }
        } else {
            refreshTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val app = application as? SomniaApplication ?: return
        val audioEngine = app.audioEngine

        tileScope.launch {
            audioEngine.awaitInitialRestore()
            val layers = audioEngine.layers.value
            if (layers.isEmpty()) {
                openMainActivity()
                return@launch
            }

            val wasPlaying = audioEngine.isPlaying.value
            val serviceIntent = Intent(
                this@SomniaQuickSettingsTileService,
                SomniaPlaybackService::class.java
            ).apply {
                action = if (wasPlaying) SomniaPlaybackService.ACTION_PAUSE else SomniaPlaybackService.ACTION_PLAY
            }

            val started = runCatching {
                if (!wasPlaying && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
            }.isSuccess

            if (!started) {
                audioEngine.togglePlayPause()
            }
            refreshTile()
        }
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }

    private fun openMainActivity() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                4301,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val app = application as? SomniaApplication ?: return
        val engine = app.audioEngine
        val layers = engine.layers.value
        val isPlaying = engine.isPlaying.value
        val localized = AppLocaleManager.localizedContext(
            this,
            AppLocaleManager.getPersistedLanguage(this)
        )

        tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_somnia)

        if (layers.isEmpty()) {
            tile.state = Tile.STATE_INACTIVE
            tile.label = localized.getString(R.string.qs_tile_label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = localized.getString(R.string.qs_tile_empty)
            }
        } else {
            val mixTitle = PlaybackLabelFormatter.buildLocalizedPlaybackTitle(
                context = localized,
                presetId = engine.activePresetId.value,
                presetName = engine.activePresetName.value,
                isPresetModified = engine.isPresetModified.value,
                layers = layers,
                fallbackAppName = localized.getString(R.string.qs_tile_label)
            )
            tile.state = if (isPlaying) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.label = mixTitle
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = localized.getString(
                    if (isPlaying) R.string.qs_tile_playing else R.string.qs_tile_paused
                )
            }
        }
        tile.updateTile()
    }
}
