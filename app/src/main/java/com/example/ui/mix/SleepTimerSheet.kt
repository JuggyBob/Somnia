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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.model.SleepTimerState
import com.example.ui.components.formatDurationMmSs
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExpressiveAnimations

private val QuickTimerPresetsMinutes = listOf(15, 30, 45, 60, 90)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    timerState: SleepTimerState,
    onStartOrUpdateTimer: (minutes: Int) -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val expressive = LocalExpressiveAnimations.current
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bedtime,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.timer_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }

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
        // On standard phone widths (360dp+, where sheet inner width >= 295dp) and normal-to-medium
        // system text scales, all 5 equal tiles fit on one clean horizontal row.
        // On narrow phones (<295dp inner width) or large accessibility font scales, switch to a
        // deliberate balanced 3 + 2 grid so 90 min is never stranded alone on a second row.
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
