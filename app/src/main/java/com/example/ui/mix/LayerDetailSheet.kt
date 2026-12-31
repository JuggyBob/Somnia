package com.example.ui.mix

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AmbientParameters
import com.example.model.BinauralPreset
import com.example.model.BinauralSettings
import com.example.model.BuiltInBinauralPresets
import com.example.model.SoundLayer
import com.example.model.SoundType
import com.example.model.localizedDescription
import com.example.model.localizedName
import com.example.ui.components.BinauralControlsContent
import com.example.ui.components.LabeledSliderControl
import com.example.ui.components.formatDurationMmSs
import com.example.ui.components.soundTypeIcon
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExpressiveAnimations
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayerDetailSheet(
    layer: SoundLayer,
    binauralPresets: List<BinauralPreset> = BuiltInBinauralPresets,
    lastSavedBinauralPresetId: String? = null,
    binauralFeedbackMessage: String? = null,
    onVolumeChange: (Float) -> Unit,
    onPanChange: (Float) -> Unit = {},
    onToggleBreathSync: (Boolean) -> Unit = {},
    onToggleMute: () -> Unit,
    onUpdateBinaural: (BinauralSettings) -> Unit,
    onUpdateAmbient: (AmbientParameters) -> Unit,
    onChangeLocalFile: () -> Unit,
    onSaveBinauralPreset: () -> Unit,
    onDeleteBinauralPreset: (BinauralPreset) -> Unit = {},
    onPreviewEvent: () -> Unit = {},
    onRemoveLayer: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val expressive = LocalExpressiveAnimations.current
    var previewPulseToken by remember { mutableIntStateOf(0) }
    val pulseActive = previewPulseToken > 0
    LaunchedEffect(previewPulseToken) {
        if (previewPulseToken > 0) {
            delay(420)
            previewPulseToken = 0
        }
    }
    val iconScale by animateFloatAsState(
        targetValue = if (expressive && pulseActive) 1.18f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "detailHeaderIconScale"
    )
    val haloAlpha by animateFloatAsState(
        targetValue = if (pulseActive) 0.28f else 0.12f,
        animationSpec = tween(durationMillis = 220),
        label = "detailHeaderHaloAlpha"
    )
    val triggerPreview = {
        previewPulseToken++
        onPreviewEvent()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(46.dp)
                        .scale(iconScale)
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = haloAlpha),
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = soundTypeIcon(layer.type),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = layer.localizedName(),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = layer.type.localizedDescription(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (layer.type) {
                SoundType.BINAURAL_BEATS -> {
                    AnimatedVisibility(
                        visible = !binauralFeedbackMessage.isNullOrBlank(),
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("binaural_sheet_feedback")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = binauralFeedbackMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    BinauralControlsContent(
                        settings = layer.binaural,
                        onUpdate = onUpdateBinaural,
                        presets = binauralPresets,
                        lastSavedPresetId = lastSavedBinauralPresetId,
                        onDeletePreset = onDeleteBinauralPreset,
                        onSavePresetAction = onSaveBinauralPreset
                    )
                }
                SoundType.LOCAL_AUDIO -> {
                    LocalAudioDetailContent(
                        layer = layer,
                        onToggleMute = onToggleMute,
                        onVolumeChange = onVolumeChange,
                        onChangeLocalFile = onChangeLocalFile
                    )
                }
                else -> {
                    AmbientDetailContent(
                        layer = layer,
                        onUpdateAmbient = onUpdateAmbient,
                        onPreviewEvent = triggerPreview
                    )
                }
            }

            if (layer.type != SoundType.LOCAL_AUDIO) {
                val volumePercent = (layer.volume * 100).roundToInt()
                LabeledSliderControl(
                    label = stringResource(R.string.mix_layer_volume),
                    valueText = if (layer.isMuted) {
                        stringResource(R.string.mix_muted)
                    } else {
                        stringResource(R.string.mix_volume_label, volumePercent)
                    },
                    value = layer.volume,
                    valueRange = 0f..1f,
                    onValueChange = onVolumeChange,
                    testTag = "detail_volume_slider"
                )
            }

            if (layer.type == SoundType.BINAURAL_BEATS) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.layer_pan_binaural_locked),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val panValue = layer.pan.coerceIn(-1f, 1f)
                val panPercent = (abs(panValue) * 100f).roundToInt()
                val panText = when {
                    abs(panValue) < 0.04f -> stringResource(R.string.layer_pan_center)
                    panValue < 0f -> stringResource(R.string.layer_pan_left_short, panPercent)
                    else -> stringResource(R.string.layer_pan_right_short, panPercent)
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    LabeledSliderControl(
                        label = stringResource(R.string.layer_pan_title),
                        valueText = panText,
                        value = panValue,
                        valueRange = -1f..1f,
                        onValueChange = onPanChange,
                        testTag = "detail_pan_slider"
                    )
                    AnimatedVisibility(
                        visible = abs(panValue) >= 0.04f,
                        enter = if (expressive) expandVertically() + fadeIn() else fadeIn(),
                        exit = if (expressive) shrinkVertically() + fadeOut() else fadeOut()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.End,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TextButton(
                                onClick = { onPanChange(0f) },
                                modifier = Modifier.testTag("detail_pan_reset_button")
                            ) {
                                Text(stringResource(R.string.layer_pan_reset_center))
                            }
                        }
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleBreathSync(!layer.breathSync) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Spa,
                        contentDescription = null,
                        tint = if (layer.breathSync) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.layer_breath_sync_title),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(R.string.layer_breath_sync_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = layer.breathSync,
                        onCheckedChange = onToggleBreathSync,
                        modifier = Modifier.testTag("detail_breath_sync_switch")
                    )
                }
            }

            HorizontalDivider()

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("detail_mute_button")
                ) {
                    Icon(
                        imageVector = if (layer.isMuted) {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(if (layer.isMuted) R.string.mix_unmute_short else R.string.mix_mute_short))
                }

                TextButton(
                    onClick = {
                        onRemoveLayer()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("detail_remove_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.mix_remove_layer),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

private val PreviewableSoundTypes = setOf(
    SoundType.DISTANT_THUNDER,
    SoundType.THUNDERSTORM,
    SoundType.SINGING_BOWL,
    SoundType.WIND_CHIMES,
    SoundType.TEMPLE_BELLS,
    SoundType.CAVE_DRIPPING,
    SoundType.FOREST_MORNING,
    SoundType.POND_FROGS,
    SoundType.PELLET_STOVE,
    SoundType.CLOCK_TICK,
    SoundType.COFFEE_SHOP,
    SoundType.SAILING_BOAT,
    SoundType.STEAM_RADIATOR,
    SoundType.CAMPFIRE_NIGHT,
    SoundType.UNDERWATER,
    SoundType.VINYL_CRACKLE,
    SoundType.GLASS_HARP,
    SoundType.RAIN_ON_LEAVES,
    SoundType.RAIN_ON_WINDOW,
    SoundType.NIGHT_FOREST,
    SoundType.WOMB_AMBIENCE,
    SoundType.LIBRARY_QUIET,
    SoundType.DISTANT_HARBOR
)

@Composable
private fun AmbientDetailContent(
    layer: SoundLayer,
    onUpdateAmbient: (AmbientParameters) -> Unit,
    onPreviewEvent: () -> Unit
) {
    val expressive = LocalExpressiveAnimations.current
    val p = layer.ambient
    when (layer.type) {
        SoundType.RAIN -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_rain_intensity),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0.1f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_droplet_texture),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.LIGHT_RAIN -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_mist_density),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0.1f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_droplets),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.DISTANT_THUNDER,
        SoundType.THUNDERSTORM -> {
            val thunderEnabled = p.secondary > 0.01f
            LabeledSliderControl(
                label = stringResource(R.string.ambient_rain_bed_intensity),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0.1f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.thunder_events_toggle),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = stringResource(R.string.thunder_events_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = thunderEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateAmbient(
                                p.copy(
                                    secondary = if (enabled) {
                                        if (layer.type == SoundType.THUNDERSTORM) 0.72f else 0.55f
                                    } else {
                                        0f
                                    }
                                )
                            )
                        },
                        modifier = Modifier.testTag("thunder_events_switch")
                    )
                }
            }
            AnimatedVisibility(
                visible = thunderEnabled,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                LabeledSliderControl(
                    label = stringResource(R.string.ambient_thunder_frequency),
                    valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                    value = p.secondary.coerceAtLeast(0.1f),
                    valueRange = 0.1f..1f,
                    onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                    testTag = "ambient_secondary_slider"
                )
            }
        }
        SoundType.OCEAN_WAVES -> {
            val cycleSec = 14f - p.primary * 7.5f
            LabeledSliderControl(
                label = stringResource(R.string.ambient_wave_cadence),
                valueText = stringResource(R.string.ambient_cycle_seconds, cycleSec.roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_surf_shimmer),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.FLOWING_STREAM -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_water_flow),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0.1f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_ripple_detail),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.WIND -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_gustiness),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.NIGHT_AMBIENCE -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_cricket_activity),
                valueText = if (p.primary <= 0.02f) {
                    stringResource(R.string.ambient_off)
                } else {
                    stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt())
                },
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_night_air_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.FIRE -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_ember_crackles),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_hearth_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.FAN_HUM -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_airflow_speed),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_motor_hum),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.TRAIN_CABIN -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_rail_cadence),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_cabin_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.RAIN_ON_ROOF -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_roof_muffle),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_interior_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.HEAVY_DOWNPOUR -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_downpour_intensity),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0.1f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_rush_fullness),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.WATERFALL -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_flow_power),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0.1f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_mist_brightness),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.BLIZZARD_WIND -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_howl_intensity),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_sleet_crispness),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.RUSTLING_LEAVES -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_breeze_motion),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_leaf_crispness),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.POND_FROGS -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_frog_chorus),
                valueText = if (p.primary <= 0.02f) {
                    stringResource(R.string.ambient_off)
                } else {
                    stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt())
                },
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_water_ambience),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.SUMMER_CICADAS -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_chorus_pulse),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_warm_shimmer),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.PELLET_STOVE -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_auger_blower_hum),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_pellet_drop_rate),
                valueText = if (p.secondary <= 0.02f) {
                    stringResource(R.string.ambient_off)
                } else {
                    stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt())
                },
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.WASHING_MACHINE -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_tumbling_cadence),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_drum_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.CLOCK_TICK -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_tick_cadence),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_wood_tone),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.HEARTBEAT -> {
            val bpm = (45f + p.primary.coerceIn(0f, 1f) * 35f).roundToInt()
            LabeledSliderControl(
                label = stringResource(R.string.ambient_resting_pace),
                valueText = stringResource(R.string.ambient_bpm_value, bpm),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_pulse_depth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.AIRPLANE_CABIN -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_cabin_rumble),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_vent_airflow),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.CAR_IN_RAIN -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_road_hum),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_windshield_rain),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.SPACESHIP_HUM -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_engine_drone),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_harmonic_shimmer),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.SINGING_BOWL -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_strike_interval),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_harmonic_sustain),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.WIND_CHIMES -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_chime_rate),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_metallic_shimmer),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.WARM_DRONE_PAD -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_swell_depth),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_harmonic_richness),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.RAIN_ON_TENT -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_rain_intensity),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0.1f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_tent_resonance),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.FOREST_MORNING -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_birdsong_activity),
                valueText = if (p.primary <= 0.02f) {
                    stringResource(R.string.ambient_off)
                } else {
                    stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt())
                },
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_woodland_breeze),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.MOUNTAIN_BREEZE -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_ridge_gusts),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_pine_air),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.UNDERWATER -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_depth_muffle),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_bubble_rate),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.CAVE_DRIPPING -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_drip_rate),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_echo_depth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.CAMPFIRE_NIGHT -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_ember_crackles),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_cricket_activity),
                valueText = if (p.secondary <= 0.02f) {
                    stringResource(R.string.ambient_off)
                } else {
                    stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt())
                },
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.CAT_PURRING -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_breathing_pace),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_purr_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.VINYL_CRACKLE -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_crackle_pops),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_analog_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.COFFEE_SHOP -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_cafe_murmur),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_cup_clinks),
                valueText = if (p.secondary <= 0.02f) {
                    stringResource(R.string.ambient_off)
                } else {
                    stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt())
                },
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.SAILING_BOAT -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_wave_lapping),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_hull_creaks),
                valueText = if (p.secondary <= 0.02f) {
                    stringResource(R.string.ambient_off)
                } else {
                    stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt())
                },
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.STEAM_RADIATOR -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_steam_hiss),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_pipe_ticks),
                valueText = if (p.secondary <= 0.02f) {
                    stringResource(R.string.ambient_off)
                } else {
                    stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt())
                },
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.SUBWAY_HUM -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_track_speed),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_tunnel_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.GLASS_HARP -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_swell_pace),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_glass_shimmer),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.SOFT_FLUTE_DRONE -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_flute_air),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_drone_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.TEMPLE_BELLS -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_strike_interval),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_harmonic_sustain),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.WHITE_NOISE,
        SoundType.PINK_NOISE,
        SoundType.BROWN_NOISE,
        SoundType.BLUE_NOISE,
        SoundType.VIOLET_NOISE,
        SoundType.GRAY_NOISE,
        SoundType.GREEN_NOISE -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_tone_character),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_stereo_width),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.PULSED_PINK_NOISE -> {
            val pulseHz = 0.10f + p.primary * 0.90f
            LabeledSliderControl(
                label = stringResource(R.string.ambient_pulse_rate),
                valueText = stringResource(R.string.ambient_pulse_hz_value, String.format(java.util.Locale.US, "%.2f", pulseHz)),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.DEEP_BROWN_RUMBLE,
        SoundType.WARM_AMBER_NOISE,
        SoundType.SOFT_VELVET_NOISE,
        SoundType.SLEEP_FAN_NOISE -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_depth_tone),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.RAIN_ON_LEAVES,
        SoundType.RAIN_ON_WINDOW -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_rain_intensity),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0.1f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_droplet_texture),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.MISTY_WATERFALL,
        SoundType.GLACIER_STREAM -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_water_flow),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0.1f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_mist_brightness),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.GENTLE_SURF -> {
            val cycleSec = 18f - p.primary * 8f
            LabeledSliderControl(
                label = stringResource(R.string.ambient_wave_cadence),
                valueText = stringResource(R.string.ambient_cycle_seconds, cycleSec.roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_surf_shimmer),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.NIGHT_FOREST -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_owl_activity),
                valueText = if (p.primary <= 0.03f) stringResource(R.string.ambient_off)
                else stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_night_air_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.DESERT_WIND,
        SoundType.CEDAR_GROVE,
        SoundType.SNOWFALL_NIGHT -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_gustiness),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.EVENING_MEADOW -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_cricket_activity),
                valueText = if (p.primary <= 0.03f) stringResource(R.string.ambient_off)
                else stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_breeze_motion),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.WOMB_AMBIENCE -> {
            val bpm = (52f + p.primary * 24f).roundToInt()
            LabeledSliderControl(
                label = stringResource(R.string.ambient_resting_pace),
                valueText = stringResource(R.string.ambient_bpm_value, bpm),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_pulse_depth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.BOX_FAN,
        SoundType.AIR_PURIFIER,
        SoundType.SOFT_HUMIDIFIER -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_airflow_speed),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_motor_hum),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.LIBRARY_QUIET -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_page_turns),
                valueText = if (p.primary <= 0.03f) stringResource(R.string.ambient_off)
                else stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_interior_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.SLEEPER_TRAIN -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_rail_cadence),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_cabin_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.DISTANT_HARBOR -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_foghorn_activity),
                valueText = if (p.primary <= 0.03f) stringResource(R.string.ambient_off)
                else stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_water_ambience),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.DELTA_ISOCHRONIC -> {
            val hz = String.format(java.util.Locale.US, "%.1f", 1f + p.primary * 3f)
            LabeledSliderControl(
                label = stringResource(R.string.ambient_pulse_rate),
                valueText = stringResource(R.string.ambient_pulse_hz_value, hz),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_tone_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.THETA_ISOCHRONIC -> {
            val hz = String.format(java.util.Locale.US, "%.1f", 4f + p.primary * 4f)
            LabeledSliderControl(
                label = stringResource(R.string.ambient_pulse_rate),
                valueText = stringResource(R.string.ambient_pulse_hz_value, hz),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_tone_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.SCHUMANN_RESONANCE -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_pulse_depth),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_tone_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.BREATH_WAVE_PACER -> {
            val cycleSec = (14f - p.primary * 6f).roundToInt()
            LabeledSliderControl(
                label = stringResource(R.string.ambient_breath_cycle),
                valueText = stringResource(R.string.ambient_cycle_seconds, cycleSec),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_tone_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        SoundType.CELLO_DRONE,
        SoundType.TANPURA_DRONE,
        SoundType.LOW_OM_HUM,
        SoundType.SOLFEGGIO_DRIFT -> {
            LabeledSliderControl(
                label = stringResource(R.string.ambient_tone_warmth),
                valueText = stringResource(R.string.mix_volume_label, (p.primary * 100).roundToInt()),
                value = p.primary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(primary = it)) },
                testTag = "ambient_primary_slider"
            )
            LabeledSliderControl(
                label = stringResource(R.string.ambient_harmonic_richness),
                valueText = stringResource(R.string.mix_volume_label, (p.secondary * 100).roundToInt()),
                value = p.secondary,
                valueRange = 0f..1f,
                onValueChange = { onUpdateAmbient(p.copy(secondary = it)) },
                testTag = "ambient_secondary_slider"
            )
        }
        else -> Unit
    }

    if (layer.type in PreviewableSoundTypes) {
        var pressCount by remember { mutableIntStateOf(0) }
        LaunchedEffect(pressCount) {
            if (pressCount > 0) {
                delay(180)
                pressCount = 0
            }
        }
        val btnScale by animateFloatAsState(
            targetValue = if (expressive && pressCount > 0) 0.96f else 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "previewEventBtnScale"
        )
        FilledTonalButton(
            onClick = {
                pressCount++
                onPreviewEvent()
            },
            modifier = Modifier
                .fillMaxWidth()
                .scale(btnScale)
                .testTag("preview_event_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.ambient_preview_event))
        }
    }
}

@Composable
private fun LocalAudioDetailContent(
    layer: SoundLayer,
    onToggleMute: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onChangeLocalFile: () -> Unit
) {
    val track = layer.localTrack
    if (track?.isAccessible == false) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = track.errorMessage ?: stringResource(R.string.local_audio_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    } else if (track != null) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = track.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                if (track.durationMs != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatDurationMmSs(track.durationMs),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    val trackPercent = (layer.volume * 100).roundToInt()
    LabeledSliderControl(
        label = stringResource(R.string.mix_track_volume),
        valueText = if (layer.isMuted) {
            stringResource(R.string.mix_muted)
        } else {
            stringResource(R.string.mix_volume_label, trackPercent)
        },
        value = layer.volume,
        valueRange = 0f..1f,
        onValueChange = onVolumeChange,
        testTag = "local_detail_volume_slider"
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        FilledTonalButton(
            onClick = onToggleMute,
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = stringResource(if (layer.isMuted) R.string.mix_resume_track else R.string.mix_mute_track),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Button(
            onClick = onChangeLocalFile,
            modifier = Modifier
                .weight(1f)
                .testTag("change_local_audio_button")
        ) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.mix_choose_file),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
