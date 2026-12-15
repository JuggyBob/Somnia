package com.example.ui.mix

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.text.format.DateFormat
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.PlaybackLabelFormatter
import com.example.model.FocusTimerState
import com.example.model.NightClockTint
import com.example.model.SleepStage
import com.example.model.SleepTimerState
import com.example.model.SoundLayer
import com.example.ui.components.formatDurationMmSs
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay
import java.util.Date
import kotlin.math.roundToInt

private val ClockTintAmber = Color(0xFFE09F5A)
private val ClockTintRed = Color(0xFFD95858)
private val ClockTintSage = Color(0xFF79B890)

@Composable
fun NightClockScreen(
    layers: List<SoundLayer>,
    isPlaying: Boolean,
    activePresetId: String?,
    activePresetName: String?,
    isPresetModified: Boolean,
    timerState: SleepTimerState,
    focusState: FocusTimerState,
    tint: NightClockTint,
    onSelectTint: (NightClockTint) -> Unit,
    onTogglePlayPause: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findNightClockActivity() }
    var dimmer by remember { mutableFloatStateOf(0.10f) }
    var controlsVisible by remember { mutableStateOf(true) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    BackHandler(onBack = onExit)

    DisposableEffect(activity) {
        val window = activity?.window
        val previousBrightness =
            window?.attributes?.screenBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        onDispose {
            window?.let { w ->
                val attrs = w.attributes
                attrs.screenBrightness = previousBrightness
                w.attributes = attrs
            }
        }
    }

    LaunchedEffect(activity, dimmer) {
        activity?.window?.let { w ->
            val attrs = w.attributes
            attrs.screenBrightness = dimmer.coerceIn(0.01f, 0.70f)
            w.attributes = attrs
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            nowMs = now
            val delayToNextMinute = (60_000L - (now % 60_000L)).coerceIn(250L, 60_000L)
            delay(delayToNextMinute)
        }
    }

    LaunchedEffect(controlsVisible, lastInteractionMs) {
        if (controlsVisible) {
            delay(6500L)
            controlsVisible = false
        }
    }

    val baseTintColor = when (tint) {
        NightClockTint.AMBER -> ClockTintAmber
        NightClockTint.RED -> ClockTintRed
        NightClockTint.SAGE -> ClockTintSage
    }
    val visualAlpha = (0.34f + dimmer * 0.66f).coerceIn(0.30f, 0.96f)
    val foregroundTint = baseTintColor.copy(alpha = visualAlpha)
    val subtleTint = baseTintColor.copy(alpha = (visualAlpha * 0.65f).coerceIn(0.20f, 0.72f))

    val timeText = remember(nowMs / 60_000L, context) {
        DateFormat.getTimeFormat(context).format(Date(nowMs))
    }

    val activeTitle = remember(layers, activePresetId, activePresetName, isPresetModified, context) {
        if (layers.isEmpty()) {
            null
        } else {
            PlaybackLabelFormatter.buildLocalizedPlaybackTitle(
                context = context,
                presetId = activePresetId,
                presetName = activePresetName,
                isPresetModified = isPresetModified,
                layers = layers,
                fallbackAppName = context.getString(R.string.app_name)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                controlsVisible = !controlsVisible
                lastInteractionMs = System.currentTimeMillis()
            }
            .testTag("night_clock_screen")
    ) {
        // Top minimal exit action when controls are visible
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            TextButton(
                onClick = onExit,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("night_clock_exit_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = foregroundTint,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.night_clock_exit),
                    color = foregroundTint,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        // Center distraction-free AMOLED clock + status
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 520.dp)
                .padding(horizontal = 24.dp)
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 62.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-1.5).sp
                ),
                color = foregroundTint,
                textAlign = TextAlign.Center,
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (activeTitle != null) {
                Text(
                    text = activeTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = subtleTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }

            if (timerState.isActive || focusState.isActive) {
                Spacer(modifier = Modifier.height(14.dp))
                val countdownLabel = when {
                    focusState.isActive -> formatDurationMmSs(focusState.remainingMs)
                    timerState.isStaged && timerState.totalDurationMs == 0L ->
                        stringResource(R.string.timer_staged_stage2_active)
                    timerState.isStaged && timerState.currentStage == SleepStage.STAGE_1 -> {
                        val stage1Time = formatDurationMmSs(timerState.stageRemainingMs)
                        val stage2Label = timerState.stage2Label?.takeIf { it.isNotBlank() }
                        if (stage2Label != null) {
                            stringResource(R.string.night_clock_stage_countdown, stage1Time, stage2Label)
                        } else {
                            stage1Time
                        }
                    }
                    else -> formatDurationMmSs(timerState.remainingMs)
                }
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, subtleTint.copy(alpha = 0.4f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = if (focusState.isActive) Icons.Rounded.Timer else Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = foregroundTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = countdownLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                            color = foregroundTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!controlsVisible) {
                Spacer(modifier = Modifier.height(26.dp))
                Text(
                    text = stringResource(R.string.night_clock_tap_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = baseTintColor.copy(alpha = 0.25f)
                )
            }
        }

        // Bottom dimmed nightstand control bar
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = Color(0xFF0E0E10),
                border = BorderStroke(1.dp, baseTintColor.copy(alpha = 0.24f)),
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BrightnessLow,
                            contentDescription = stringResource(R.string.night_clock_dimmer),
                            tint = foregroundTint,
                            modifier = Modifier.size(20.dp)
                        )
                        Slider(
                            value = dimmer,
                            onValueChange = {
                                dimmer = it
                                lastInteractionMs = System.currentTimeMillis()
                            },
                            valueRange = 0.02f..0.70f,
                            colors = SliderDefaults.colors(
                                thumbColor = baseTintColor,
                                activeTrackColor = baseTintColor,
                                inactiveTrackColor = baseTintColor.copy(alpha = 0.24f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("night_clock_dimmer_slider")
                        )
                        Text(
                            text = "${(dimmer * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = foregroundTint
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NightClockTint.entries.forEach { option ->
                                val selected = option == tint
                                val optionColor = when (option) {
                                    NightClockTint.AMBER -> ClockTintAmber
                                    NightClockTint.RED -> ClockTintRed
                                    NightClockTint.SAGE -> ClockTintSage
                                }
                                val label = when (option) {
                                    NightClockTint.AMBER -> stringResource(R.string.night_clock_tint_amber)
                                    NightClockTint.RED -> stringResource(R.string.night_clock_tint_red)
                                    NightClockTint.SAGE -> stringResource(R.string.night_clock_tint_sage)
                                }
                                Surface(
                                    shape = RoundedCornerShape(100.dp),
                                    color = if (selected) optionColor.copy(alpha = 0.22f) else Color.Transparent,
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (selected) optionColor else optionColor.copy(alpha = 0.30f)
                                    ),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .clickable {
                                            lastInteractionMs = System.currentTimeMillis()
                                            onSelectTint(option)
                                        }
                                        .testTag("night_clock_tint_${option.name.lowercase()}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .background(optionColor, CircleShape)
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = optionColor
                                        )
                                    }
                                }
                            }
                        }

                        if (layers.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    lastInteractionMs = System.currentTimeMillis()
                                    onTogglePlayPause()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(baseTintColor.copy(alpha = 0.16f), CircleShape)
                                    .testTag("night_clock_play_pause")
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(
                                        if (isPlaying) R.string.mix_pause else R.string.mix_play
                                    ),
                                    tint = baseTintColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findNightClockActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findNightClockActivity()
    else -> null
}
