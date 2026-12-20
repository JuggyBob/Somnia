package com.example.ui.mix

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SoundLayer
import com.example.model.localizedName
import com.example.ui.components.layerSubtitle
import com.example.ui.components.soundTypeIcon
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExpressiveAnimations
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun SoundLayerCard(
    layer: SoundLayer,
    isMixPlaying: Boolean,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onOpenDetails: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val expressive = LocalExpressiveAnimations.current
    val isActiveAudio = isMixPlaying && !layer.isMuted
    val isUnavailable = layer.localTrack?.isAccessible == false
    var menuExpanded by remember { mutableStateOf(false) }

    val targetContainerColor = when {
        isUnavailable -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)
        isActiveAudio -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val containerColor by animateColorAsState(
        targetValue = targetContainerColor,
        animationSpec = tween(durationMillis = if (expressive) 220 else 80),
        label = "layerCardBg"
    )

    val targetBorderColor = when {
        isUnavailable -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
        isActiveAudio -> MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    }
    val borderColor by animateColorAsState(
        targetValue = targetBorderColor,
        animationSpec = tween(durationMillis = if (expressive) 220 else 80),
        label = "layerCardBorder"
    )

    val percent = (layer.volume * 100f).roundToInt()
    val displayName = layer.localizedName()
    val sliderCd = stringResource(R.string.mix_volume_slider_cd, displayName)
    val sliderStateCd = if (layer.isMuted) {
        stringResource(R.string.mix_volume_muted_state, percent)
    } else {
        stringResource(R.string.mix_volume_percent_state, percent)
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("layer_card_${layer.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenDetails)
                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                val iconBg by animateColorAsState(
                    targetValue = when {
                        isUnavailable -> MaterialTheme.colorScheme.errorContainer
                        layer.isMuted -> MaterialTheme.colorScheme.surfaceContainerHighest
                        else -> MaterialTheme.colorScheme.primaryContainer
                    },
                    animationSpec = tween(durationMillis = if (expressive) 200 else 60),
                    label = "layerIconBg"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconBg)
                ) {
                    Icon(
                        imageVector = if (isUnavailable) Icons.Rounded.ErrorOutline else soundTypeIcon(layer.type),
                        contentDescription = null,
                        tint = when {
                            isUnavailable -> MaterialTheme.colorScheme.onErrorContainer
                            layer.isMuted -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (layer.isMuted) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isActiveAudio && !isUnavailable && expressive) {
                            MiniActiveWaveIndicator()
                        }
                    }
                    Text(
                        text = layerSubtitle(layer),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isUnavailable) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val hasPanBadge = layer.type != com.example.model.SoundType.BINAURAL_BEATS && abs(layer.pan) > 0.04f
                    if (hasPanBadge || layer.breathSync) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (hasPanBadge) {
                                val panPct = (abs(layer.pan) * 100f).roundToInt()
                                val panLabel = if (layer.pan < 0f) {
                                    stringResource(R.string.layer_pan_left_short, panPct)
                                } else {
                                    stringResource(R.string.layer_pan_right_short, panPct)
                                }
                                Surface(
                                    shape = RoundedCornerShape(100.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                                ) {
                                    Text(
                                        text = panLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFamily
                                        ),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (layer.breathSync) {
                                Surface(
                                    shape = RoundedCornerShape(100.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Spa,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.layer_breath_sync_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("mute_button_${layer.id}")
                ) {
                    Icon(
                        imageVector = if (layer.isMuted) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = if (layer.isMuted) {
                            stringResource(R.string.mix_unmute, displayName)
                        } else {
                            stringResource(R.string.mix_mute, displayName)
                        },
                        tint = if (layer.isMuted) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("layer_menu_button_${layer.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.mix_layer_options, displayName),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.mix_layer_details)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Tune, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onOpenDetails()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.mix_remove_layer)) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onRemove()
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp)
            ) {
                Slider(
                    value = layer.volume,
                    onValueChange = onVolumeChange,
                    valueRange = 0f..1f,
                    enabled = !isUnavailable,
                    colors = SliderDefaults.colors(
                        thumbColor = if (layer.isMuted) {
                            MaterialTheme.colorScheme.outline
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        activeTrackColor = if (layer.isMuted) {
                            MaterialTheme.colorScheme.outlineVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("volume_slider_${layer.id}")
                        .semantics {
                            contentDescription = sliderCd
                            stateDescription = sliderStateCd
                        }
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                    modifier = Modifier
                        .widthIn(min = 60.dp, max = 96.dp)
                        .defaultMinSize(minHeight = 26.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (layer.isMuted) {
                                stringResource(R.string.mix_muted)
                            } else {
                                stringResource(R.string.mix_volume_label, percent)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = if (layer.isMuted) MaterialTheme.typography.labelSmall.fontFamily else JetBrainsMonoFamily,
                                fontWeight = FontWeight.Medium,
                                lineHeight = MaterialTheme.typography.labelSmall.lineHeight
                            ),
                            color = if (layer.isMuted) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniActiveWaveIndicator() {
    val transition = rememberInfiniteTransition(label = "miniWave")
    val h1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(680, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar1"
    )
    val h2 by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(
            animation = tween(560, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar2"
    )
    val h3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(760, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar3"
    )
    val barColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier
            .height(11.dp)
            .padding(bottom = 1.dp)
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height((10f * h1).dp)
                .clip(RoundedCornerShape(2.dp))
                .background(barColor)
        )
        Box(
            modifier = Modifier
                .width(2.dp)
                .height((10f * h2).dp)
                .clip(RoundedCornerShape(2.dp))
                .background(barColor)
        )
        Box(
            modifier = Modifier
                .width(2.dp)
                .height((10f * h3).dp)
                .clip(RoundedCornerShape(2.dp))
                .background(barColor)
        )
    }
}

