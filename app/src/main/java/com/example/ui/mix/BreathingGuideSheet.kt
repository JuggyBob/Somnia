package com.example.ui.mix

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExpressiveAnimations
import kotlinx.coroutines.delay

enum class BreathingPattern(
    val inhaleSec: Int,
    val holdInSec: Int,
    val exhaleSec: Int,
    val holdOutSec: Int
) {
    RELAX_478(4, 7, 8, 0),
    BOX_4444(4, 4, 4, 4),
    CALM_55(5, 0, 5, 0)
}

private enum class BreathPhase {
    INHALE,
    HOLD_IN,
    EXHALE,
    HOLD_OUT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BreathingGuideSheet(
    hasBreathSyncedLayers: Boolean = false,
    onBreathAmplitudeChanged: (Float) -> Unit = {},
    onBreathGuideStopped: () -> Unit = {},
    onPlayPhaseChime: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val expressive = LocalExpressiveAnimations.current

    var pattern by remember { mutableStateOf(BreathingPattern.RELAX_478) }
    var isRunning by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf(BreathPhase.INHALE) }
    var secondsLeft by remember(pattern) { mutableIntStateOf(pattern.inhaleSec) }
    var cyclesCompleted by remember { mutableIntStateOf(0) }
    var chimeEnabled by remember { mutableStateOf(false) }

    fun resetBreathing() {
        isRunning = false
        phase = BreathPhase.INHALE
        secondsLeft = pattern.inhaleSec
        cyclesCompleted = 0
    }

    LaunchedEffect(isRunning, pattern) {
        if (!isRunning) return@LaunchedEffect
        phase = BreathPhase.INHALE
        secondsLeft = pattern.inhaleSec
        if (chimeEnabled) onPlayPhaseChime(528.0)

        while (isRunning) {
            delay(1000L)
            if (!isRunning) break
            if (secondsLeft > 1) {
                secondsLeft--
            } else {
                phase = when (phase) {
                    BreathPhase.INHALE -> if (pattern.holdInSec > 0) BreathPhase.HOLD_IN else BreathPhase.EXHALE
                    BreathPhase.HOLD_IN -> BreathPhase.EXHALE
                    BreathPhase.EXHALE -> {
                        if (pattern.holdOutSec > 0) {
                            BreathPhase.HOLD_OUT
                        } else {
                            cyclesCompleted++
                            BreathPhase.INHALE
                        }
                    }
                    BreathPhase.HOLD_OUT -> {
                        cyclesCompleted++
                        BreathPhase.INHALE
                    }
                }
                secondsLeft = when (phase) {
                    BreathPhase.INHALE -> pattern.inhaleSec
                    BreathPhase.HOLD_IN -> pattern.holdInSec
                    BreathPhase.EXHALE -> pattern.exhaleSec
                    BreathPhase.HOLD_OUT -> pattern.holdOutSec
                }
                if (chimeEnabled) {
                    val pitch = when (phase) {
                        BreathPhase.INHALE -> 528.0
                        BreathPhase.HOLD_IN, BreathPhase.HOLD_OUT -> 440.0
                        BreathPhase.EXHALE -> 396.0
                    }
                    onPlayPhaseChime(pitch)
                }
            }
        }
    }

    val targetOrbScale = when {
        !isRunning -> 0.62f
        phase == BreathPhase.INHALE -> 1.0f
        phase == BreathPhase.HOLD_IN -> 1.0f
        phase == BreathPhase.EXHALE -> 0.56f
        else -> 0.56f
    }
    val phaseAnimMs = when {
        !isRunning || !expressive -> 260
        phase == BreathPhase.INHALE -> pattern.inhaleSec * 1000
        phase == BreathPhase.EXHALE -> pattern.exhaleSec * 1000
        else -> 320
    }
    val animatedScale by animateFloatAsState(
        targetValue = targetOrbScale,
        animationSpec = tween(durationMillis = phaseAnimMs, easing = FastOutSlowInEasing),
        label = "breathOrbScale"
    )

    val normalizedBreath = ((animatedScale - 0.56f) / (1.0f - 0.56f)).coerceIn(0f, 1f)
    val breathAudioGain = 0.38f + 0.62f * normalizedBreath

    LaunchedEffect(isRunning, breathAudioGain) {
        onBreathAmplitudeChanged(if (isRunning) breathAudioGain else 1.0f)
    }

    DisposableEffect(Unit) {
        onDispose {
            onBreathGuideStopped()
        }
    }

    val phaseLabel = when {
        !isRunning -> stringResource(R.string.breathing_ready)
        phase == BreathPhase.INHALE -> stringResource(R.string.breathing_inhale)
        phase == BreathPhase.HOLD_IN || phase == BreathPhase.HOLD_OUT -> stringResource(R.string.breathing_hold)
        else -> stringResource(R.string.breathing_exhale)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Spa,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.breathing_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                BreathingPattern.entries.forEach { option ->
                    val label = when (option) {
                        BreathingPattern.RELAX_478 -> stringResource(R.string.breathing_pattern_478)
                        BreathingPattern.BOX_4444 -> stringResource(R.string.breathing_pattern_box)
                        BreathingPattern.CALM_55 -> stringResource(R.string.breathing_pattern_calm)
                    }
                    FilterChip(
                        selected = pattern == option,
                        onClick = {
                            pattern = option
                            resetBreathing()
                        },
                        label = { Text(label) },
                        modifier = Modifier.testTag("breathing_pattern_${option.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val primaryColor = MaterialTheme.colorScheme.primary
            val secondaryColor = MaterialTheme.colorScheme.secondary

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(184.dp)
            ) {
                Canvas(modifier = Modifier.size(184.dp)) {
                    val maxRadius = size.minDimension / 2f
                    val orbRadius = maxRadius * animatedScale
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = 0.24f),
                                secondaryColor.copy(alpha = 0.08f),
                                primaryColor.copy(alpha = 0.0f)
                            ),
                            radius = maxRadius
                        ),
                        radius = maxRadius
                    )
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.28f),
                        radius = orbRadius
                    )
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.52f),
                        radius = orbRadius * 0.72f
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = phaseLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    if (isRunning) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = secondsLeft.toString(),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.breathing_cycles_count, cyclesCompleted),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(
                    if (hasBreathSyncedLayers) {
                        R.string.breathing_sync_active_badge
                    } else {
                        R.string.breathing_sync_hint_badge
                    }
                ),
                style = MaterialTheme.typography.labelSmall,
                color = if (hasBreathSyncedLayers) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                },
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { chimeEnabled = !chimeEnabled }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.breathing_soft_chime),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = chimeEnabled,
                        onCheckedChange = { chimeEnabled = it },
                        modifier = Modifier.testTag("breathing_chime_switch")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { resetBreathing() },
                    enabled = isRunning || cyclesCompleted > 0,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("breathing_reset_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.tone_reset))
                }
                Button(
                    onClick = { isRunning = !isRunning },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("breathing_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(
                            if (isRunning) R.string.breathing_pause else R.string.breathing_start
                        )
                    )
                }
            }
        }
    }
}
