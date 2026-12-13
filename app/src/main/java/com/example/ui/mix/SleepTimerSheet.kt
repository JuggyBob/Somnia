package com.example.ui.mix

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FocusConfig
import com.example.model.FocusPhase
import com.example.model.FocusTimerState
import com.example.model.MixPreset
import com.example.model.SleepTimerState
import com.example.model.TimerMode
import com.example.model.localizedName
import com.example.ui.components.formatDurationMmSs
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExpressiveAnimations

private val QuickTimerPresetsMinutes = listOf(15, 30, 45, 60, 90)
private val FocusDurationsMinutes = listOf(15, 25, 45, 50)
private val BreakDurationsMinutes = listOf(5, 10, 15)
private val FocusCycleOptions = listOf(2, 4, 6, 0) // 0 = continuous

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    timerState: SleepTimerState,
    focusState: FocusTimerState,
    availablePresets: List<MixPreset>,
    onStartOrUpdateTimer: (minutes: Int) -> Unit,
    onCancelTimer: () -> Unit,
    onStartFocusTimer: (FocusConfig) -> Unit,
    onCancelFocusTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val expressive = LocalExpressiveAnimations.current

    var selectedMode by remember {
        mutableStateOf(if (focusState.isActive) TimerMode.FOCUS else TimerMode.SLEEP)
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
                .padding(bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (selectedMode == TimerMode.SLEEP) {
                        Icons.Rounded.Bedtime
                    } else {
                        Icons.Rounded.Timer
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(
                        if (selectedMode == TimerMode.SLEEP) R.string.timer_title else R.string.focus_timer_title
                    ),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("timer_mode_segmented")
            ) {
                SegmentedButton(
                    selected = selectedMode == TimerMode.SLEEP,
                    onClick = { selectedMode = TimerMode.SLEEP },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {
                        SegmentedButtonDefaults.Icon(active = selectedMode == TimerMode.SLEEP) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    },
                    modifier = Modifier.testTag("timer_mode_sleep")
                ) {
                    Text(stringResource(R.string.timer_mode_sleep))
                }
                SegmentedButton(
                    selected = selectedMode == TimerMode.FOCUS,
                    onClick = { selectedMode = TimerMode.FOCUS },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {
                        SegmentedButtonDefaults.Icon(active = selectedMode == TimerMode.FOCUS) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    },
                    modifier = Modifier.testTag("timer_mode_focus")
                ) {
                    Text(stringResource(R.string.timer_mode_focus))
                }
            }

            if (selectedMode == TimerMode.SLEEP) {
                SleepTimerTabContent(
                    timerState = timerState,
                    expressive = expressive,
                    onStartOrUpdateTimer = onStartOrUpdateTimer,
                    onCancelTimer = onCancelTimer,
                    onDismiss = onDismiss
                )
            } else {
                FocusTimerTabContent(
                    focusState = focusState,
                    availablePresets = availablePresets,
                    expressive = expressive,
                    onStartFocusTimer = onStartFocusTimer,
                    onCancelFocusTimer = onCancelFocusTimer,
                    onDismiss = onDismiss
                )
            }
        }
    }
}

@Composable
private fun SleepTimerTabContent(
    timerState: SleepTimerState,
    expressive: Boolean,
    onStartOrUpdateTimer: (minutes: Int) -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMinutes by remember(timerState.isActive) {
        mutableStateOf(
            if (timerState.isActive && timerState.remainingMs > 0L) {
                ((timerState.remainingMs / 60_000L).toInt()).coerceAtLeast(1)
            } else {
                30
            }
        )
    }
    var customInput by remember(selectedMinutes) { mutableStateOf(selectedMinutes.toString()) }
    val parsedMinutes = customInput.toIntOrNull()
    val isValid = parsedMinutes != null && parsedMinutes in 1..480

    AnimatedVisibility(
        visible = timerState.isActive,
        enter = if (expressive) expandVertically(tween(200)) + fadeIn(tween(180)) else fadeIn(tween(60)),
        exit = if (expressive) shrinkVertically(tween(160)) + fadeOut(tween(140)) else fadeOut(tween(60))
    ) {
        Column {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(
                                if (timerState.isFadingOut) R.string.timer_fading_out else R.string.timer_time_remaining
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = formatDurationMmSs(timerState.remainingMs),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = JetBrainsMonoFamily
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("timer_remaining_text")
                        )
                    }
                    val progress = if (timerState.totalDurationMs > 0L) {
                        (timerState.remainingMs.toFloat() / timerState.totalDurationMs.toFloat())
                            .coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(18.dp))

    TimerPresetGrid(
        selectedMinutes = parsedMinutes,
        expressive = expressive,
        onSelectPreset = { mins ->
            selectedMinutes = mins
            customInput = mins.toString()
        }
    )

    Spacer(modifier = Modifier.height(16.dp))

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        FilledTonalIconButton(
            onClick = {
                val next = ((parsedMinutes ?: selectedMinutes) - 5).coerceAtLeast(1)
                selectedMinutes = next
                customInput = next.toString()
            },
            modifier = Modifier.testTag("timer_minus_button")
        ) {
            Icon(
                Icons.Rounded.Remove,
                contentDescription = stringResource(R.string.timer_decrease_5_min)
            )
        }

        OutlinedTextField(
            value = customInput,
            onValueChange = { raw ->
                if (raw.length <= 3 && raw.all { it.isDigit() }) {
                    customInput = raw
                    raw.toIntOrNull()?.let { if (it in 1..480) selectedMinutes = it }
                }
            },
            label = { Text(stringResource(R.string.timer_custom_label)) },
            isError = customInput.isNotEmpty() && !isValid,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .weight(1f)
                .testTag("timer_custom_input")
        )

        FilledTonalIconButton(
            onClick = {
                val next = ((parsedMinutes ?: selectedMinutes) + 5).coerceAtMost(480)
                selectedMinutes = next
                customInput = next.toString()
            },
            modifier = Modifier.testTag("timer_plus_button")
        ) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = stringResource(R.string.timer_increase_5_min)
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Text(
        text = stringResource(R.string.timer_fade_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Spacer(modifier = Modifier.height(20.dp))

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (timerState.isActive) {
            OutlinedButton(
                onClick = {
                    onCancelTimer()
                    onDismiss()
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("timer_cancel_button")
            ) {
                Text(stringResource(R.string.timer_cancel))
            }
        }
        Button(
            onClick = {
                val mins = parsedMinutes ?: return@Button
                onStartOrUpdateTimer(mins)
                onDismiss()
            },
            enabled = isValid,
            modifier = Modifier
                .weight(1f)
                .testTag("timer_confirm_button")
        ) {
            Text(
                if (timerState.isActive) {
                    stringResource(R.string.timer_update)
                } else {
                    stringResource(R.string.timer_start)
                }
            )
        }
    }
}

@Composable
private fun FocusTimerTabContent(
    focusState: FocusTimerState,
    availablePresets: List<MixPreset>,
    expressive: Boolean,
    onStartFocusTimer: (FocusConfig) -> Unit,
    onCancelFocusTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    var focusMinutes by remember { mutableIntStateOf(focusState.focusMinutes) }
    var breakMinutes by remember { mutableIntStateOf(focusState.breakMinutes) }
    var totalCycles by remember { mutableIntStateOf(focusState.totalCycles) }
    var playChime by remember { mutableStateOf(focusState.playTransitionChime) }
    var pauseOnBreak by remember { mutableStateOf(focusState.pauseOnBreak) }
    var focusPresetId by remember { mutableStateOf(focusState.focusPresetId) }
    var breakPresetId by remember { mutableStateOf(focusState.breakPresetId) }

    AnimatedVisibility(
        visible = focusState.isActive,
        enter = if (expressive) expandVertically(tween(200)) + fadeIn(tween(180)) else fadeIn(tween(60)),
        exit = if (expressive) shrinkVertically(tween(160)) + fadeOut(tween(140)) else fadeOut(tween(60))
    ) {
        Column {
            Spacer(modifier = Modifier.height(16.dp))
            val isBreak = focusState.phase == FocusPhase.BREAK
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (isBreak) {
                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isBreak) Icons.Rounded.Coffee else Icons.Rounded.Timer,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isBreak) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                                Text(
                                    text = stringResource(
                                        if (isBreak) R.string.focus_phase_break else R.string.focus_phase_focus
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isBreak) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                            }
                            Text(
                                text = if (focusState.totalCycles > 0) {
                                    stringResource(
                                        R.string.focus_cycle_progress,
                                        focusState.currentCycle,
                                        focusState.totalCycles
                                    )
                                } else {
                                    stringResource(R.string.focus_cycle_number, focusState.currentCycle)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isBreak) {
                                    MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                }
                            )
                        }
                        Text(
                            text = formatDurationMmSs(focusState.remainingMs),
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = if (isBreak) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.testTag("focus_remaining_text")
                        )
                    }
                    val progress = if (focusState.totalPhaseMs > 0L) {
                        (focusState.remainingMs.toFloat() / focusState.totalPhaseMs.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        color = if (isBreak) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(18.dp))

    FocusSectionLabel(text = stringResource(R.string.focus_duration_label))
    Spacer(modifier = Modifier.height(8.dp))
    FocusMinuteTileGrid(
        options = FocusDurationsMinutes,
        selectedMinutes = focusMinutes,
        expressive = expressive,
        testTagPrefix = "focus_mins_",
        onSelect = { focusMinutes = it }
    )

    Spacer(modifier = Modifier.height(14.dp))

    FocusSectionLabel(text = stringResource(R.string.focus_break_duration_label))
    Spacer(modifier = Modifier.height(8.dp))
    FocusMinuteTileGrid(
        options = BreakDurationsMinutes,
        selectedMinutes = breakMinutes,
        expressive = expressive,
        testTagPrefix = "break_mins_",
        onSelect = { breakMinutes = it }
    )

    Spacer(modifier = Modifier.height(14.dp))

    FocusSectionLabel(text = stringResource(R.string.focus_cycles_label))
    Spacer(modifier = Modifier.height(8.dp))
    FocusCycleTileGrid(
        selectedCycles = totalCycles,
        expressive = expressive,
        onSelect = { totalCycles = it }
    )

    Spacer(modifier = Modifier.height(16.dp))

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            PresetSelectorRow(
                icon = Icons.Rounded.GraphicEq,
                label = stringResource(R.string.focus_preset_label),
                selectedPresetId = focusPresetId,
                presets = availablePresets,
                onSelect = { focusPresetId = it }
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            PresetSelectorRow(
                icon = Icons.Rounded.Coffee,
                label = stringResource(R.string.focus_break_preset_label),
                selectedPresetId = breakPresetId,
                presets = availablePresets,
                onSelect = { breakPresetId = it }
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clickable { playChime = !playChime }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.focus_transition_chime),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = playChime,
                    onCheckedChange = { playChime = it },
                    modifier = Modifier.testTag("focus_chime_switch")
                )
            }
            if (breakPresetId == null) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .clickable { pauseOnBreak = !pauseOnBreak }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PauseCircleOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.focus_pause_on_break),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = pauseOnBreak,
                        onCheckedChange = { pauseOnBreak = it },
                        modifier = Modifier.testTag("focus_pause_break_switch")
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(20.dp))

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (focusState.isActive) {
            OutlinedButton(
                onClick = {
                    onCancelFocusTimer()
                    onDismiss()
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("focus_cancel_button")
            ) {
                Text(stringResource(R.string.timer_cancel))
            }
        }
        Button(
            onClick = {
                onStartFocusTimer(
                    FocusConfig(
                        focusMinutes = focusMinutes,
                        breakMinutes = breakMinutes,
                        totalCycles = totalCycles,
                        playTransitionChime = playChime,
                        pauseOnBreak = pauseOnBreak,
                        focusPresetId = focusPresetId,
                        breakPresetId = breakPresetId
                    )
                )
                onDismiss()
            },
            modifier = Modifier
                .weight(1f)
                .testTag("focus_confirm_button")
        ) {
            Text(
                stringResource(
                    if (focusState.isActive) R.string.focus_restart else R.string.focus_start
                )
            )
        }
    }
}

@Composable
private fun FocusSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun FocusMinuteTileGrid(
    options: List<Int>,
    selectedMinutes: Int,
    expressive: Boolean,
    testTagPrefix: String,
    onSelect: (Int) -> Unit
) {
    val fontScale = LocalDensity.current.fontScale
    val minUnit = stringResource(R.string.timer_preset_min_unit)

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val singleRowFits = maxWidth >= 280.dp && fontScale <= 1.3f
        val rows = if (singleRowFits || options.size <= 3) {
            listOf(options)
        } else {
            options.chunked(2)
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            rows.forEach { rowOptions ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowOptions.forEach { mins ->
                        val accessibilityText = stringResource(R.string.timer_preset_accessibility, mins)
                        TimerPresetTileFrame(
                            selected = selectedMinutes == mins,
                            expressive = expressive,
                            accessibilityText = accessibilityText,
                            onClick = { onSelect(mins) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("$testTagPrefix$mins")
                        ) { contentColor ->
                            Text(
                                text = mins.toString(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                            Text(
                                text = minUnit,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selectedMinutes == mins) {
                                    contentColor
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusCycleTileGrid(
    selectedCycles: Int,
    expressive: Boolean,
    onSelect: (Int) -> Unit
) {
    val fontScale = LocalDensity.current.fontScale
    val continuousLabel = stringResource(R.string.focus_cycles_continuous)

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val singleRowFits = maxWidth >= 320.dp && fontScale <= 1.2f
        val rows = if (singleRowFits) listOf(FocusCycleOptions) else FocusCycleOptions.chunked(2)

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            rows.forEach { rowOptions ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowOptions.forEach { cycles ->
                        val selected = selectedCycles == cycles
                        val accessibilityText = if (cycles == 0) {
                            continuousLabel
                        } else {
                            cycles.toString()
                        }
                        TimerPresetTileFrame(
                            selected = selected,
                            expressive = expressive,
                            accessibilityText = accessibilityText,
                            onClick = { onSelect(cycles) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("focus_cycles_$cycles")
                        ) { contentColor ->
                            if (cycles == 0) {
                                Text(
                                    text = "∞",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = contentColor,
                                    maxLines = 1
                                )
                                Text(
                                    text = continuousLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) {
                                        contentColor
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    text = cycles.toString(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = contentColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetSelectorRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selectedPresetId: String?,
    presets: List<MixPreset>,
    onSelect: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedPreset = presets.firstOrNull { it.id == selectedPresetId }
    val currentText = selectedPreset?.localizedName() ?: stringResource(R.string.focus_keep_current_mix)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable { expanded = true }
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Box {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (selectedPresetId != null) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selectedPresetId != null) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    }
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Text(
                        text = currentText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selectedPresetId != null) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 156.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ArrowDropDown,
                        contentDescription = null,
                        tint = if (selectedPresetId != null) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.focus_keep_current_mix),
                            fontWeight = if (selectedPresetId == null) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    trailingIcon = if (selectedPresetId == null) {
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
                        expanded = false
                        onSelect(null)
                    }
                )
                presets.forEach { preset ->
                    val isSelected = selectedPresetId == preset.id
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = preset.localizedName(),
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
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
                            expanded = false
                            onSelect(preset.id)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TimerPresetGrid(
    selectedMinutes: Int?,
    expressive: Boolean,
    onSelectPreset: (Int) -> Unit
) {
    val fontScale = LocalDensity.current.fontScale

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val availableWidth = maxWidth
        val singleRowFits = availableWidth >= 295.dp && fontScale <= 1.25f
        val compactStackedInGrid = fontScale > 1.35f || availableWidth < 260.dp

        if (singleRowFits) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                QuickTimerPresetsMinutes.forEach { mins ->
                    TimerPresetTile(
                        minutes = mins,
                        selected = selectedMinutes == mins,
                        compactStacked = true,
                        expressive = expressive,
                        onClick = { onSelectPreset(mins) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            val topRow = QuickTimerPresetsMinutes.take(3)
            val bottomRow = QuickTimerPresetsMinutes.drop(3)
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    topRow.forEach { mins ->
                        TimerPresetTile(
                            minutes = mins,
                            selected = selectedMinutes == mins,
                            compactStacked = compactStackedInGrid,
                            expressive = expressive,
                            onClick = { onSelectPreset(mins) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    bottomRow.forEach { mins ->
                        TimerPresetTile(
                            minutes = mins,
                            selected = selectedMinutes == mins,
                            compactStacked = compactStackedInGrid,
                            expressive = expressive,
                            onClick = { onSelectPreset(mins) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimerPresetTileFrame(
    selected: Boolean,
    expressive: Boolean,
    accessibilityText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (contentColor: androidx.compose.ui.graphics.Color) -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(durationMillis = if (expressive) 180 else 0),
        label = "timerTileColor"
    )
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = accessibilityText
            }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp)
        ) {
            content(contentColor)
        }
    }
}

@Composable
private fun TimerPresetTile(
    minutes: Int,
    selected: Boolean,
    compactStacked: Boolean,
    expressive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(durationMillis = if (expressive) 180 else 0),
        label = "timerTileColor"
    )
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    }
    val accessibilityText = stringResource(R.string.timer_preset_accessibility, minutes)
    val minUnit = stringResource(R.string.timer_preset_min_unit)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = accessibilityText
            }
            .testTag("timer_chip_$minutes")
    ) {
        if (compactStacked) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp)
            ) {
                Text(
                    text = minutes.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
                Text(
                    text = minUnit,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.timer_preset_chip_label, minutes, minUnit),
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
