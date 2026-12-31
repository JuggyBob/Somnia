package com.example.ui.mix

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SleepTimerState
import com.example.model.localizedPresetName
import com.example.ui.components.formatDurationMmSs
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExpressiveAnimations
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MixScreen(
    uiState: MixUiState,
    onTogglePlayPause: () -> Unit,
    onOpenAddSound: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenBreathingGuide: () -> Unit,
    onOpenInsights: () -> Unit = {},
    onOpenNightClock: () -> Unit = {},
    onOpenToneSheet: () -> Unit,
    onOpenLayerDetails: (String) -> Unit,
    onLayerVolumeChange: (String, Float) -> Unit,
    onToggleLayerMute: (String) -> Unit,
    onRemoveLayer: (String) -> Unit,
    onOpenSavePresetDialog: () -> Unit,
    onClearAllLayers: () -> Unit,
    onSurpriseMix: () -> Unit,
    modifier: Modifier = Modifier
) {
    var overflowExpanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent
            ),
            actions = {
                val expressiveMotion = LocalExpressiveAnimations.current
                if (uiState.layers.isNotEmpty()) {
                    IconButton(
                        onClick = onSurpriseMix,
                        modifier = Modifier.testTag("surprise_mix_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(R.string.mix_surprise_me)
                        )
                    }
                }
                IconButton(
                    onClick = onOpenInsights,
                    modifier = Modifier.testTag("insights_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Insights,
                        contentDescription = stringResource(R.string.insights_title)
                    )
                }
                IconButton(
                    onClick = onOpenBreathingGuide,
                    modifier = Modifier.testTag("breathing_guide_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Spa,
                        contentDescription = stringResource(R.string.breathing_title)
                    )
                }

                // Compact Sleep / Focus Timer trigger with synchronized perimeter progress ring when active
                if (uiState.timerState.isActive || uiState.focusState.isActive) {
                    SleepTimerPillButton(
                        timerState = uiState.timerState,
                        focusState = uiState.focusState,
                        expressive = expressiveMotion,
                        onClick = onOpenSleepTimer
                    )
                } else {
                    IconButton(
                        onClick = onOpenSleepTimer,
                        modifier = Modifier.testTag("sleep_timer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = stringResource(R.string.timer_title)
                        )
                    }
                }

                // Overflow menu for current mix & nightstand actions
                Box {
                    IconButton(
                        onClick = { overflowExpanded = true },
                        modifier = Modifier.testTag("mix_options_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.mix_more_options)
                        )
                    }
                    DropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.night_clock_title)) },
                            leadingIcon = {
                                Icon(Icons.Rounded.NightsStay, contentDescription = null)
                            },
                            onClick = {
                                overflowExpanded = false
                                onOpenNightClock()
                            },
                            modifier = Modifier.testTag("night_clock_menu_item")
                        )
                        if (uiState.layers.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.tone_sheet_title)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Tune, contentDescription = null)
                                },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenToneSheet()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.mix_save_preset)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null)
                                },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenSavePresetDialog()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.mix_clear_all)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.ClearAll, contentDescription = null)
                                },
                                onClick = {
                                    overflowExpanded = false
                                    onClearAllLayers()
                                }
                            )
                        }
                    }
                }
            }
        )

        val expressive = LocalExpressiveAnimations.current

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.End))
                .padding(horizontal = 16.dp)
        ) {
            AnimatedContent(
                targetState = uiState.layers.isEmpty(),
                transitionSpec = {
                    if (expressive) {
                        (fadeIn(tween(210)) + scaleIn(tween(210), initialScale = 0.98f))
                            .togetherWith(fadeOut(tween(150)))
                    } else {
                        fadeIn(tween(60)).togetherWith(fadeOut(tween(50)))
                    }
                },
                label = "mixEmptyActiveTransition",
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
            ) { isEmpty ->
                if (isEmpty) {
                    EmptyMixState(
                        onAddSound = onOpenAddSound,
                        onSurpriseMix = onSurpriseMix,
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                            .padding(bottom = 104.dp)
                    )
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Compact active preset / sound-shaping pills if active
                        val hasToneShaping = uiState.masterWarmth > 0.02f || uiState.organicDrift
                        AnimatedVisibility(
                            visible = uiState.activePresetName != null || hasToneShaping,
                            enter = fadeIn(tween(if (expressive) 180 else 60)),
                            exit = fadeOut(tween(if (expressive) 140 else 50))
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(bottom = 10.dp)
                            ) {
                                uiState.activePresetName?.let { presetName ->
                                    val resolvedPresetName = localizedPresetName(
                                        context = LocalContext.current,
                                        presetId = uiState.activePresetId,
                                        fallbackName = presetName
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(100.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .testTag("active_preset_label")
                                    ) {
                                        Text(
                                            text = if (uiState.isPresetModified) {
                                                stringResource(R.string.mix_preset_modified_format, resolvedPresetName)
                                            } else {
                                                resolvedPresetName
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                if (hasToneShaping) {
                                    val warmthPct = (uiState.masterWarmth * 100f).toInt()
                                    val toneChipText = when {
                                        warmthPct > 2 && uiState.organicDrift ->
                                            stringResource(R.string.tone_badge_warmth_drift, warmthPct)
                                        warmthPct > 2 ->
                                            stringResource(R.string.tone_badge_warmth_only, warmthPct)
                                        else ->
                                            stringResource(R.string.tone_organic_drift)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(100.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(100.dp))
                                            .clickable(onClick = onOpenToneSheet)
                                            .testTag("active_tone_badge")
                                    ) {
                                        Text(
                                            text = toneChipText,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Prominent calm master Play / Pause transport card
                        MasterTransportBar(
                            isPlaying = uiState.isPlaying,
                            layerCount = uiState.layers.size,
                            onTogglePlayPause = onTogglePlayPause,
                            onAddSound = onOpenAddSound
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        val navBottomInset = WindowInsets.navigationBars
                            .only(WindowInsetsSides.Bottom)
                            .asPaddingValues()
                            .calculateBottomPadding()

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 104.dp + navBottomInset),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("active_layers_list")
                        ) {
                            items(
                                items = uiState.layers,
                                key = { it.id }
                            ) { layer ->
                                SoundLayerCard(
                                    layer = layer,
                                    isMixPlaying = uiState.isPlaying,
                                    onVolumeChange = { onLayerVolumeChange(layer.id, it) },
                                    onToggleMute = { onToggleLayerMute(layer.id) },
                                    onOpenDetails = { onOpenLayerDetails(layer.id) },
                                    onRemove = { onRemoveLayer(layer.id) },
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = if (expressive) tween(200) else null,
                                        placementSpec = if (expressive) {
                                            spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        } else {
                                            null
                                        },
                                        fadeOutSpec = if (expressive) tween(160) else null
                                    )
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
private fun MasterTransportBar(
    isPlaying: Boolean,
    layerCount: Int,
    onTogglePlayPause: () -> Unit,
    onAddSound: () -> Unit
) {
    val expressive = LocalExpressiveAnimations.current
    val buttonScale by animateFloatAsState(
        targetValue = if (isPlaying && expressive) 1.04f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "playButtonScale"
    )

    val pulseAlpha = if (isPlaying && expressive) {
        val transition = rememberInfiniteTransition(label = "breathingHalo")
        val anim by transition.animateFloat(
            initialValue = 0.14f,
            targetValue = 0.34f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseAlpha"
        )
        anim
    } else {
        0f
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(64.dp)
            ) {
                if (pulseAlpha > 0f) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = pulseAlpha))
                    )
                }
                FilledIconButton(
                    onClick = onTogglePlayPause,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .size(56.dp)
                        .scale(buttonScale)
                        .testTag("master_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) {
                            stringResource(R.string.mix_pause)
                        } else {
                            stringResource(R.string.mix_play)
                        },
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isPlaying) {
                        stringResource(R.string.mix_status_playing)
                    } else {
                        stringResource(R.string.mix_status_paused)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = pluralStringResource(R.plurals.mix_active_layers, layerCount, layerCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FilledTonalButton(
                onClick = onAddSound,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.testTag("add_sound_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.mix_add_sound))
            }
        }
    }
}

@Composable
private fun EmptyMixState(
    onAddSound: () -> Unit,
    onSurpriseMix: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(horizontal = 24.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.mix_empty_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.mix_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onAddSound,
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
            modifier = Modifier.testTag("empty_add_sound_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.mix_add_sound))
        }
        Spacer(modifier = Modifier.height(12.dp))
        FilledTonalButton(
            onClick = onSurpriseMix,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            modifier = Modifier.testTag("empty_surprise_mix_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.mix_surprise_me))
        }
    }
}

@Composable
private fun SleepTimerPillButton(
    timerState: SleepTimerState,
    focusState: com.example.model.FocusTimerState,
    expressive: Boolean,
    onClick: () -> Unit
) {
    val isFocus = focusState.isActive
    val isStagedHold = !isFocus && timerState.isStaged && timerState.totalDurationMs == 0L
    val totalMs = if (isFocus) focusState.totalPhaseMs else timerState.totalDurationMs
    val remainingMs = if (isFocus) focusState.remainingMs else timerState.remainingMs
    val rawProgress = when {
        isStagedHold -> 1f
        totalMs > 0L -> (1f - (remainingMs.toFloat() / totalMs.toFloat())).coerceIn(0f, 1f)
        else -> 0f
    }

    val animatedProgress = remember { Animatable(rawProgress) }
    var lastTotalDurationMs by remember { mutableLongStateOf(totalMs) }

    LaunchedEffect(rawProgress, totalMs, expressive) {
        val durationChanged = totalMs != lastTotalDurationMs
        val jumpedBackwards = rawProgress < animatedProgress.value - 0.04f
        if (durationChanged || jumpedBackwards) {
            lastTotalDurationMs = totalMs
            animatedProgress.snapTo(rawProgress)
        } else {
            val delta = rawProgress - animatedProgress.value
            if (delta > 0.12f) {
                animatedProgress.animateTo(
                    targetValue = rawProgress,
                    animationSpec = tween(
                        durationMillis = if (expressive) 180 else 0,
                        easing = FastOutSlowInEasing
                    )
                )
            } else {
                animatedProgress.animateTo(
                    targetValue = rawProgress,
                    animationSpec = tween(
                        durationMillis = if (expressive) 230 else 60,
                        easing = LinearEasing
                    )
                )
            }
        }
    }

    val snakePhase = if (expressive) {
        val transition = rememberInfiniteTransition(label = "timerSnakeMotion")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "snakePhase"
        )
        phase
    } else {
        0f
    }

    val targetStrokeColor = if (timerState.isFadingOut || (isFocus && focusState.phase == com.example.model.FocusPhase.BREAK)) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val strokeColor by animateColorAsState(
        targetValue = targetStrokeColor,
        animationSpec = tween(durationMillis = if (expressive) 260 else 80),
        label = "timerStrokeColor"
    )
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.34f)

    val perimeterPath = remember { Path() }
    val segmentPath = remember { Path() }
    val snakePath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    val formattedTime = if (isStagedHold) {
        stringResource(R.string.timer_staged_stage2_pill)
    } else {
        formatDurationMmSs(remainingMs)
    }
    val accessibilityText = stringResource(R.string.timer_active_accessibility, formattedTime)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(end = 4.dp)
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityText
                stateDescription = formattedTime
            }
            .testTag("sleep_timer_button")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(2.dp)
                .drawWithContent {
                    drawContent()

                    val strokeWidthPx = 2.2.dp.toPx()
                    val inset = 2.dp.toPx()
                    val left = inset
                    val top = inset
                    val right = (size.width - inset).coerceAtLeast(left + 2f)
                    val bottom = (size.height - inset).coerceAtLeast(top + 2f)
                    val capsuleHeight = bottom - top
                    val radius = capsuleHeight / 2f
                    val centerX = (left + right) * 0.5f

                    perimeterPath.reset()
                    if (right - left > capsuleHeight) {
                        perimeterPath.moveTo(centerX, top)
                        perimeterPath.lineTo(right - radius, top)
                        perimeterPath.arcTo(
                            rect = Rect(right - capsuleHeight, top, right, bottom),
                            startAngleDegrees = -90f,
                            sweepAngleDegrees = 180f,
                            forceMoveTo = false
                        )
                        perimeterPath.lineTo(left + radius, bottom)
                        perimeterPath.arcTo(
                            rect = Rect(left, top, left + capsuleHeight, bottom),
                            startAngleDegrees = 90f,
                            sweepAngleDegrees = 180f,
                            forceMoveTo = false
                        )
                        perimeterPath.close()
                    } else {
                        perimeterPath.moveTo(centerX, top)
                        perimeterPath.arcTo(
                            rect = Rect(left, top, right, bottom),
                            startAngleDegrees = -90f,
                            sweepAngleDegrees = 180f,
                            forceMoveTo = false
                        )
                        perimeterPath.arcTo(
                            rect = Rect(left, top, right, bottom),
                            startAngleDegrees = 90f,
                            sweepAngleDegrees = 180f,
                            forceMoveTo = false
                        )
                        perimeterPath.close()
                    }

                    drawPath(
                        path = perimeterPath,
                        color = trackColor,
                        style = Stroke(
                            width = strokeWidthPx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    pathMeasure.setPath(perimeterPath, forceClosed = true)
                    val totalLength = pathMeasure.length
                    val progress = animatedProgress.value.coerceIn(0f, 1f)
                    val targetLength = totalLength * progress

                    if (totalLength > 1f) {
                        if (!expressive) {
                            if (targetLength > 0.5f) {
                                segmentPath.reset()
                                pathMeasure.getSegment(
                                    startDistance = 0f,
                                    stopDistance = targetLength,
                                    destination = segmentPath,
                                    startWithMoveTo = true
                                )
                                drawPath(
                                    path = segmentPath,
                                    color = strokeColor,
                                    style = Stroke(
                                        width = strokeWidthPx,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }
                        } else {
                            if (targetLength > 1.5f) {
                                val stepPx = 1.6.dp.toPx()
                                val steps = ceil((targetLength / stepPx).toDouble()).toInt().coerceAtLeast(12)
                                val wavelengthPx = 22.dp.toPx()
                                val maxAmplitudePx = 0.85.dp.toPx()

                                snakePath.reset()
                                for (i in 0..steps) {
                                    val fraction = i.toFloat() / steps.toFloat()
                                    val distance = (targetLength * fraction).coerceIn(0f, totalLength)
                                    val pos = pathMeasure.getPosition(distance)
                                    val tan = pathMeasure.getTangent(distance)
                                    val nx = tan.y
                                    val ny = -tan.x

                                    val tailTaper = (fraction / 0.08f).coerceIn(0f, 1f)
                                    val headTaper = ((1f - fraction) / 0.12f).coerceIn(0f, 1f)
                                    val envelope = tailTaper * headTaper
                                    val wave = sin((distance / wavelengthPx) * (2.0 * PI).toFloat() - snakePhase)
                                    val offset = maxAmplitudePx * envelope * wave

                                    val x = pos.x + nx * offset
                                    val y = pos.y + ny * offset
                                    if (i == 0) {
                                        snakePath.moveTo(x, y)
                                    } else {
                                        snakePath.lineTo(x, y)
                                    }
                                }

                                drawPath(
                                    path = snakePath,
                                    color = strokeColor,
                                    style = Stroke(
                                        width = strokeWidthPx,
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }

                            val tipPos = pathMeasure.getPosition(targetLength.coerceIn(0f, totalLength))
                            drawCircle(
                                color = strokeColor,
                                radius = strokeWidthPx * 0.72f,
                                center = tipPos
                            )
                        }
                    }
                }
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isFocus && focusState.phase == com.example.model.FocusPhase.BREAK -> Icons.Rounded.Coffee
                            isFocus -> Icons.Rounded.Timer
                            else -> Icons.Rounded.Bedtime
                        },
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFamily
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
