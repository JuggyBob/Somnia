package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SoundLayer
import com.example.model.SoundType
import com.example.model.localizedDescription
import java.util.Locale
import kotlin.math.roundToInt

fun soundTypeIcon(type: SoundType): ImageVector = when (type) {
    SoundType.WHITE_NOISE -> Icons.Rounded.GraphicEq
    SoundType.PINK_NOISE -> Icons.Rounded.Equalizer
    SoundType.BROWN_NOISE -> Icons.Rounded.Waves
    SoundType.BLUE_NOISE -> Icons.Rounded.Grain
    SoundType.VIOLET_NOISE -> Icons.Rounded.Grain
    SoundType.GRAY_NOISE -> Icons.Rounded.Equalizer
    SoundType.GREEN_NOISE -> Icons.Rounded.GraphicEq
    SoundType.RAIN -> Icons.Rounded.WaterDrop
    SoundType.LIGHT_RAIN -> Icons.Rounded.WaterDrop
    SoundType.DISTANT_THUNDER -> Icons.Rounded.Thunderstorm
    SoundType.OCEAN_WAVES -> Icons.Rounded.Water
    SoundType.FLOWING_STREAM -> Icons.Rounded.Waves
    SoundType.WIND -> Icons.Rounded.Air
    SoundType.NIGHT_AMBIENCE -> Icons.Rounded.Bedtime
    SoundType.FIRE -> Icons.Rounded.LocalFireDepartment
    SoundType.FAN_HUM -> Icons.Rounded.AcUnit
    SoundType.TRAIN_CABIN -> Icons.Rounded.Train
    SoundType.BINAURAL_BEATS -> Icons.Rounded.Headphones
    SoundType.LOCAL_AUDIO -> Icons.Rounded.AudioFile
}

@Composable
fun layerSubtitle(layer: SoundLayer): String {
    return when (layer.type) {
        SoundType.BINAURAL_BEATS -> {
            val l = formatHz(layer.binaural.leftHz)
            val r = formatHz(layer.binaural.rightHz)
            val beat = formatHz(layer.binaural.beatHz)
            stringResource(R.string.layer_subtitle_binaural, l, r, beat)
        }
        SoundType.LOCAL_AUDIO -> {
            val track = layer.localTrack
            when {
                track == null -> stringResource(R.string.layer_subtitle_no_file)
                !track.isAccessible -> stringResource(R.string.layer_subtitle_unavailable)
                track.durationMs != null -> formatDurationMmSs(track.durationMs)
                else -> stringResource(R.string.layer_subtitle_local_audio)
            }
        }
        SoundType.DISTANT_THUNDER -> {
            if (layer.ambient.secondary <= 0.01f) {
                stringResource(R.string.layer_subtitle_rain_thunder_off)
            } else {
                layer.type.localizedDescription()
            }
        }
        else -> layer.type.localizedDescription()
    }
}

fun formatHz(hz: Float): String {
    val roundedTen = (hz * 10f).roundToInt()
    return if (roundedTen % 10 == 0) {
        (roundedTen / 10).toString()
    } else {
        String.format(Locale.US, "%.1f", roundedTen / 10f)
    }
}

fun formatDurationMmSs(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L).toInt()
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

@Composable
fun SavePresetDialog(
    initialName: String,
    title: String = stringResource(R.string.presets_save_dialog_title),
    fieldLabel: String = stringResource(R.string.presets_name_label),
    confirmLabel: String = stringResource(R.string.presets_save),
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    val isValid = name.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 48) name = it },
                    label = { Text(fieldLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_name_input")
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim()) },
                enabled = isValid,
                modifier = Modifier.testTag("confirm_save_preset_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.presets_cancel))
            }
        }
    )
}
