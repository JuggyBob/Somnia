package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DirectionsBoat
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Fireplace
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HolidayVillage
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalLaundryService
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Roofing
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Subway
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.PresetTag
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
    SoundType.RAIN_ON_ROOF -> Icons.Rounded.Roofing
    SoundType.HEAVY_DOWNPOUR -> Icons.Rounded.Umbrella
    SoundType.DISTANT_THUNDER -> Icons.Rounded.Thunderstorm
    SoundType.OCEAN_WAVES -> Icons.Rounded.Water
    SoundType.FLOWING_STREAM -> Icons.Rounded.Waves
    SoundType.WATERFALL -> Icons.Rounded.Water
    SoundType.WIND -> Icons.Rounded.Air
    SoundType.BLIZZARD_WIND -> Icons.Rounded.AcUnit
    SoundType.RUSTLING_LEAVES -> Icons.Rounded.Eco
    SoundType.NIGHT_AMBIENCE -> Icons.Rounded.Bedtime
    SoundType.POND_FROGS -> Icons.Rounded.NightsStay
    SoundType.SUMMER_CICADAS -> Icons.Rounded.WbTwilight
    SoundType.RAIN_ON_TENT -> Icons.Rounded.HolidayVillage
    SoundType.FOREST_MORNING -> Icons.Rounded.Forest
    SoundType.MOUNTAIN_BREEZE -> Icons.Rounded.Landscape
    SoundType.UNDERWATER -> Icons.Rounded.BubbleChart
    SoundType.CAVE_DRIPPING -> Icons.Rounded.WaterDrop
    SoundType.CAMPFIRE_NIGHT -> Icons.Rounded.Whatshot
    SoundType.THUNDERSTORM -> Icons.Rounded.Thunderstorm
    SoundType.FIRE -> Icons.Rounded.LocalFireDepartment
    SoundType.PELLET_STOVE -> Icons.Rounded.Fireplace
    SoundType.FAN_HUM -> Icons.Rounded.AcUnit
    SoundType.WASHING_MACHINE -> Icons.Rounded.LocalLaundryService
    SoundType.CLOCK_TICK -> Icons.Rounded.Schedule
    SoundType.HEARTBEAT -> Icons.Rounded.Favorite
    SoundType.TRAIN_CABIN -> Icons.Rounded.Train
    SoundType.AIRPLANE_CABIN -> Icons.Rounded.Flight
    SoundType.CAR_IN_RAIN -> Icons.Rounded.DirectionsCar
    SoundType.SPACESHIP_HUM -> Icons.Rounded.RocketLaunch
    SoundType.CAT_PURRING -> Icons.Rounded.Pets
    SoundType.VINYL_CRACKLE -> Icons.Rounded.Album
    SoundType.COFFEE_SHOP -> Icons.Rounded.LocalCafe
    SoundType.SAILING_BOAT -> Icons.Rounded.DirectionsBoat
    SoundType.STEAM_RADIATOR -> Icons.Rounded.Fireplace
    SoundType.SUBWAY_HUM -> Icons.Rounded.Subway
    SoundType.SINGING_BOWL -> Icons.Rounded.SelfImprovement
    SoundType.WIND_CHIMES -> Icons.Rounded.MusicNote
    SoundType.WARM_DRONE_PAD -> Icons.Rounded.BlurOn
    SoundType.GLASS_HARP -> Icons.Rounded.Spa
    SoundType.SOFT_FLUTE_DRONE -> Icons.Rounded.MusicNote
    SoundType.TEMPLE_BELLS -> Icons.Rounded.NotificationsActive
    SoundType.PULSED_PINK_NOISE -> Icons.Rounded.Waves
    SoundType.DEEP_BROWN_RUMBLE -> Icons.Rounded.GraphicEq
    SoundType.SOFT_VELVET_NOISE -> Icons.Rounded.BlurOn
    SoundType.WARM_AMBER_NOISE -> Icons.Rounded.WbTwilight
    SoundType.SLEEP_FAN_NOISE -> Icons.Rounded.Air
    SoundType.RAIN_ON_LEAVES -> Icons.Rounded.Eco
    SoundType.RAIN_ON_WINDOW -> Icons.Rounded.WaterDrop
    SoundType.MISTY_WATERFALL -> Icons.Rounded.Water
    SoundType.GLACIER_STREAM -> Icons.Rounded.AcUnit
    SoundType.GENTLE_SURF -> Icons.Rounded.Waves
    SoundType.NIGHT_FOREST -> Icons.Rounded.Forest
    SoundType.DESERT_WIND -> Icons.Rounded.Landscape
    SoundType.CEDAR_GROVE -> Icons.Rounded.Forest
    SoundType.EVENING_MEADOW -> Icons.Rounded.NightsStay
    SoundType.SNOWFALL_NIGHT -> Icons.Rounded.AcUnit
    SoundType.WOMB_AMBIENCE -> Icons.Rounded.Favorite
    SoundType.BOX_FAN -> Icons.Rounded.Air
    SoundType.AIR_PURIFIER -> Icons.Rounded.Air
    SoundType.SOFT_HUMIDIFIER -> Icons.Rounded.WaterDrop
    SoundType.LIBRARY_QUIET -> Icons.Rounded.MenuBook
    SoundType.SLEEPER_TRAIN -> Icons.Rounded.Train
    SoundType.DISTANT_HARBOR -> Icons.Rounded.DirectionsBoat
    SoundType.DELTA_ISOCHRONIC -> Icons.Rounded.Equalizer
    SoundType.THETA_ISOCHRONIC -> Icons.Rounded.Equalizer
    SoundType.SCHUMANN_RESONANCE -> Icons.Rounded.Spa
    SoundType.BREATH_WAVE_PACER -> Icons.Rounded.SelfImprovement
    SoundType.CELLO_DRONE -> Icons.Rounded.MusicNote
    SoundType.TANPURA_DRONE -> Icons.Rounded.MusicNote
    SoundType.LOW_OM_HUM -> Icons.Rounded.SelfImprovement
    SoundType.SOLFEGGIO_DRIFT -> Icons.Rounded.BlurOn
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
        SoundType.DISTANT_THUNDER, SoundType.THUNDERSTORM -> {
            if (layer.ambient.secondary <= 0.01f) {
                stringResource(R.string.layer_subtitle_rain_thunder_off)
            } else {
                layer.type.localizedDescription()
            }
        }
        SoundType.HEARTBEAT -> {
            val bpm = (45f + layer.ambient.primary.coerceIn(0f, 1f) * 35f).roundToInt()
            stringResource(R.string.ambient_bpm_value, bpm)
        }
        SoundType.WOMB_AMBIENCE -> {
            val bpm = (52f + layer.ambient.primary.coerceIn(0f, 1f) * 24f).roundToInt()
            stringResource(R.string.ambient_bpm_value, bpm)
        }
        SoundType.DELTA_ISOCHRONIC -> {
            val hz = formatHz(1f + layer.ambient.primary.coerceIn(0f, 1f) * 3f)
            stringResource(R.string.ambient_pulse_hz_value, hz)
        }
        SoundType.THETA_ISOCHRONIC -> {
            val hz = formatHz(4f + layer.ambient.primary.coerceIn(0f, 1f) * 4f)
            stringResource(R.string.ambient_pulse_hz_value, hz)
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
    initialTag: PresetTag? = null,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    onConfirmWithTag: ((String, PresetTag) -> Unit)? = null
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var selectedTag by remember(initialTag) { mutableStateOf(initialTag ?: PresetTag.GENERAL) }
    var tagMenuExpanded by remember { mutableStateOf(false) }
    val isValid = name.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 48) name = it },
                    label = { Text(fieldLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_name_input")
                )
                if (onConfirmWithTag != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { tagMenuExpanded = true }
                            .testTag("save_preset_tag_row")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Label,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.presets_tag_label),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    )
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(
                                            start = 10.dp,
                                            end = 6.dp,
                                            top = 6.dp,
                                            bottom = 6.dp
                                        )
                                    ) {
                                        Icon(
                                            imageVector = presetTagIcon(selectedTag),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = presetTagLabel(selectedTag),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 120.dp)
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowDropDown,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = tagMenuExpanded,
                                    onDismissRequest = { tagMenuExpanded = false }
                                ) {
                                    PresetTag.entries.forEach { tag ->
                                        val isSelected = selectedTag == tag
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = presetTagIcon(tag),
                                                    contentDescription = null,
                                                    tint = if (isSelected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            text = {
                                                Text(
                                                    text = presetTagLabel(tag),
                                                    fontWeight = if (isSelected) {
                                                        FontWeight.SemiBold
                                                    } else {
                                                        FontWeight.Normal
                                                    }
                                                )
                                            },
                                            trailingIcon = if (isSelected) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            } else null,
                                            onClick = {
                                                selectedTag = tag
                                                tagMenuExpanded = false
                                            },
                                            modifier = Modifier.testTag("save_preset_tag_${tag.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (onConfirmWithTag != null) {
                        onConfirmWithTag(trimmed, selectedTag)
                    } else {
                        onConfirm(trimmed)
                    }
                },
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

fun presetTagIcon(tag: PresetTag): ImageVector = when (tag) {
    PresetTag.GENERAL -> Icons.Rounded.Tune
    PresetTag.SLEEP -> Icons.Rounded.Bedtime
    PresetTag.STUDY -> Icons.Rounded.MenuBook
    PresetTag.RELAX -> Icons.Rounded.Spa
}

@Composable
fun presetTagLabel(tag: PresetTag): String = when (tag) {
    PresetTag.GENERAL -> stringResource(R.string.presets_tag_general)
    PresetTag.SLEEP -> stringResource(R.string.presets_tag_sleep)
    PresetTag.STUDY -> stringResource(R.string.presets_tag_study)
    PresetTag.RELAX -> stringResource(R.string.presets_tag_relax)
}
