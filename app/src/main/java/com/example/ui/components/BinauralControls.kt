package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.model.BinauralPreset
import com.example.model.BinauralSettings
import com.example.model.BuiltInBinauralPresets
import com.example.model.localizedName
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalExpressiveAnimations
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

internal fun parseHzInput(raw: String): Float? =
    raw.trim().replace(',', '.').toFloatOrNull()

internal fun paginateBinauralPresets(presets: List<BinauralPreset>): List<List<BinauralPreset>> =
    presets.chunked(4)

@Composable
fun BinauralControlsContent(
    settings: BinauralSettings,
    onUpdate: (BinauralSettings) -> Unit,
    presets: List<BinauralPreset> = BuiltInBinauralPresets,
    lastSavedPresetId: String? = null,
    onDeletePreset: ((BinauralPreset) -> Unit)? = null,
    onSavePresetAction: (() -> Unit)? = null,
    savePresetLabel: String = stringResource(R.string.binaural_save_preset),
    modifier: Modifier = Modifier
) {
    var advancedExpanded by remember { mutableStateOf(false) }
    var leftInput by remember(settings.leftHz) { mutableStateOf(formatHz(settings.leftHz)) }
    var rightInput by remember(settings.rightHz) { mutableStateOf(formatHz(settings.rightHz)) }
    var leftError by remember { mutableStateOf(false) }
    var rightError by remember { mutableStateOf(false) }
    var presetSelectionTick by remember { mutableIntStateOf(0) }
    var pendingDeletePreset by remember { mutableStateOf<BinauralPreset?>(null) }

    LaunchedEffect(settings.leftHz, presetSelectionTick) {
        val parsed = parseHzInput(leftInput)
        if (parsed == null || abs(parsed - settings.leftHz) > 0.05f || leftError) {
            leftInput = formatHz(settings.leftHz)
            leftError = false
        }
    }
    LaunchedEffect(settings.rightHz, presetSelectionTick) {
        val parsed = parseHzInput(rightInput)
        if (parsed == null || abs(parsed - settings.rightHz) > 0.05f || rightError) {
            rightInput = formatHz(settings.rightHz)
            rightError = false
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Headphones,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.binaural_headphones_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        val expressive = LocalExpressiveAnimations.current

        BinauralPresetSelector(
            presets = presets,
            settings = settings,
            lastSavedPresetId = lastSavedPresetId,
            expressive = expressive,
            onSelectPreset = {
                presetSelectionTick++
                onUpdate(it.settings)
            },
            onRequestDeletePreset = if (onDeletePreset != null) {
                { preset -> pendingDeletePreset = preset }
            } else {
                null
            }
        )

        val beatDiff = settings.beatHz.coerceIn(
            BinauralSettings.MIN_BEAT_HZ,
            BinauralSettings.MAX_BEAT_HZ
        )
        LabeledSliderControl(
            label = stringResource(R.string.binaural_beat_diff),
            valueText = stringResource(R.string.binaural_hz_value, formatHz(settings.beatHz)),
            value = beatDiff,
            valueRange = BinauralSettings.MIN_BEAT_HZ..BinauralSettings.MAX_BEAT_HZ,
            onValueChange = { newBeat ->
                val snapped = (newBeat * 2f).roundToInt() / 2f
                val newRight = (settings.leftHz + snapped).coerceAtMost(BinauralSettings.MAX_FREQUENCY_HZ)
                val newLeft = if (settings.leftHz + snapped > BinauralSettings.MAX_FREQUENCY_HZ) {
                    (BinauralSettings.MAX_FREQUENCY_HZ - snapped).coerceAtLeast(BinauralSettings.MIN_FREQUENCY_HZ)
                } else {
                    settings.leftHz
                }
                onUpdate(BinauralSettings(leftHz = newLeft, rightHz = newRight))
            },
            testTag = "binaural_beat_slider"
        )

        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = stringResource(R.string.binaural_left_short, formatHz(settings.leftHz)),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                )
                Text(
                    text = stringResource(R.string.binaural_right_short, formatHz(settings.rightHz)),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                )
            }
        }

        OutlinedButton(
            onClick = { advancedExpanded = !advancedExpanded },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("binaural_advanced_toggle")
        ) {
            Text(stringResource(R.string.binaural_advanced))
            Spacer(modifier = Modifier.weight(1f))
            Icon(
                imageVector = if (advancedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null
            )
        }

        AnimatedVisibility(
            visible = advancedExpanded,
            enter = if (expressive) expandVertically(tween(200)) + fadeIn(tween(180)) else fadeIn(tween(60)),
            exit = if (expressive) shrinkVertically(tween(160)) + fadeOut(tween(140)) else fadeOut(tween(60))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LabeledSliderControl(
                    label = stringResource(R.string.binaural_left_hz),
                    valueText = stringResource(R.string.binaural_hz_value, formatHz(settings.leftHz)),
                    value = settings.leftHz,
                    valueRange = BinauralSettings.MIN_FREQUENCY_HZ..BinauralSettings.MAX_FREQUENCY_HZ,
                    onValueChange = { onUpdate(settings.copy(leftHz = (it * 2f).roundToInt() / 2f)) },
                    testTag = "binaural_left_slider"
                )

                LabeledSliderControl(
                    label = stringResource(R.string.binaural_right_hz),
                    valueText = stringResource(R.string.binaural_hz_value, formatHz(settings.rightHz)),
                    value = settings.rightHz,
                    valueRange = BinauralSettings.MIN_FREQUENCY_HZ..BinauralSettings.MAX_FREQUENCY_HZ,
                    onValueChange = { onUpdate(settings.copy(rightHz = (it * 2f).roundToInt() / 2f)) },
                    testTag = "binaural_right_slider"
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = leftInput,
                        onValueChange = { raw ->
                            leftInput = raw
                            val parsed = parseHzInput(raw)
                            if (parsed != null &&
                                parsed in BinauralSettings.MIN_FREQUENCY_HZ..BinauralSettings.MAX_FREQUENCY_HZ
                            ) {
                                leftError = false
                                onUpdate(settings.copy(leftHz = parsed))
                            } else {
                                leftError = true
                            }
                        },
                        label = { Text(stringResource(R.string.binaural_left_short_label)) },
                        supportingText = {
                            Text(
                                if (leftError) stringResource(R.string.binaural_freq_error)
                                else stringResource(R.string.binaural_freq_hint)
                            )
                        },
                        isError = leftError,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("binaural_left_input")
                    )

                    OutlinedTextField(
                        value = rightInput,
                        onValueChange = { raw ->
                            rightInput = raw
                            val parsed = parseHzInput(raw)
                            if (parsed != null &&
                                parsed in BinauralSettings.MIN_FREQUENCY_HZ..BinauralSettings.MAX_FREQUENCY_HZ
                            ) {
                                rightError = false
                                onUpdate(settings.copy(rightHz = parsed))
                            } else {
                                rightError = true
                            }
                        },
                        label = { Text(stringResource(R.string.binaural_right_short_label)) },
                        supportingText = {
                            Text(
                                if (rightError) stringResource(R.string.binaural_freq_error)
                                else stringResource(R.string.binaural_freq_hint)
                            )
                        },
                        isError = rightError,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("binaural_right_input")
                    )
                }
            }
        }

        if (onSavePresetAction != null) {
            FilledTonalButton(
                onClick = onSavePresetAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("binaural_save_preset_button")
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(savePresetLabel)
            }
        }
    }

    pendingDeletePreset?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeletePreset = null },
            title = { Text(stringResource(R.string.binaural_delete_preset_title)) },
            text = {
                Text(stringResource(R.string.binaural_delete_preset_body, target.localizedName()))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeletePreset = null
                        onDeletePreset?.invoke(target)
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_binaural_preset_button")
                ) {
                    Text(stringResource(R.string.presets_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePreset = null }) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        )
    }
}

@Composable
private fun BinauralPresetSelector(
    presets: List<BinauralPreset>,
    settings: BinauralSettings,
    lastSavedPresetId: String?,
    expressive: Boolean,
    onSelectPreset: (BinauralPreset) -> Unit,
    onRequestDeletePreset: ((BinauralPreset) -> Unit)?
) {
    val fontScale = LocalDensity.current.fontScale
    val matchedPreset = presets.firstOrNull { preset ->
        abs(settings.leftHz - preset.settings.leftHz) < 0.2f &&
            abs(settings.rightHz - preset.settings.rightHz) < 0.2f
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.binaural_presets_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = if (matchedPreset != null) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ) {
                    Text(
                        text = matchedPreset?.localizedName()
                            ?: stringResource(R.string.binaural_preset_custom),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (matchedPreset != null) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (presets.isEmpty()) {
                Text(
                    text = stringResource(R.string.binaural_presets_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                val pages = remember(presets) { paginateBinauralPresets(presets) }

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val columns = if (maxWidth < 250.dp || fontScale > 1.35f) 1 else 2

                    if (pages.size <= 1) {
                        BinauralPresetGridPage(
                            pagePresets = pages.first(),
                            columns = columns,
                            matchedPresetId = matchedPreset?.id,
                            expressive = expressive,
                            padToTwoRows = false,
                            onSelectPreset = onSelectPreset,
                            onRequestDeletePreset = onRequestDeletePreset
                        )
                    } else {
                        val pagerState = rememberPagerState(
                            initialPage = 0,
                            pageCount = { pages.size }
                        )
                        val pagerScope = rememberCoroutineScope()

                        LaunchedEffect(lastSavedPresetId, presets) {
                            if (lastSavedPresetId != null) {
                                val index = presets.indexOfFirst { it.id == lastSavedPresetId }
                                if (index >= 0) {
                                    val targetPage = (index / 4).coerceIn(0, pages.lastIndex)
                                    if (pagerState.currentPage != targetPage) {
                                        pagerState.animateScrollToPage(targetPage)
                                    }
                                }
                            }
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                pageSpacing = 10.dp,
                                beyondViewportPageCount = 1,
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("binaural_presets_pager")
                            ) { pageIndex ->
                                BinauralPresetGridPage(
                                    pagePresets = pages[pageIndex],
                                    columns = columns,
                                    matchedPresetId = matchedPreset?.id,
                                    expressive = expressive,
                                    padToTwoRows = columns == 2,
                                    onSelectPreset = onSelectPreset,
                                    onRequestDeletePreset = onRequestDeletePreset
                                )
                            }

                            val pageIndicatorCd = stringResource(
                                R.string.binaural_page_indicator_cd,
                                pagerState.currentPage + 1,
                                pages.size
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("binaural_pager_controls")
                            ) {
                                IconButton(
                                    onClick = {
                                        val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                        pagerScope.launch { pagerState.animateScrollToPage(prev) }
                                    },
                                    enabled = pagerState.currentPage > 0,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("binaural_prev_page_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                        contentDescription = stringResource(R.string.binaural_prev_page_cd),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .semantics(mergeDescendants = true) {
                                            contentDescription = pageIndicatorCd
                                        }
                                        .testTag("binaural_page_dots")
                                ) {
                                    repeat(pages.size) { dotIndex ->
                                        val isCurrent = dotIndex == pagerState.currentPage
                                        val dotWidth by animateDpAsState(
                                            targetValue = if (isCurrent) 18.dp else 6.dp,
                                            animationSpec = tween(durationMillis = if (expressive) 180 else 0),
                                            label = "binauralPageDotWidth"
                                        )
                                        val dotColor by animateColorAsState(
                                            targetValue = if (isCurrent) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f)
                                            },
                                            animationSpec = tween(durationMillis = if (expressive) 180 else 0),
                                            label = "binauralPageDotColor"
                                        )
                                        Box(
                                            modifier = Modifier
                                                .height(6.dp)
                                                .width(dotWidth)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        val next = (pagerState.currentPage + 1).coerceAtMost(pages.lastIndex)
                                        pagerScope.launch { pagerState.animateScrollToPage(next) }
                                    },
                                    enabled = pagerState.currentPage < pages.lastIndex,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("binaural_next_page_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = stringResource(R.string.binaural_next_page_cd),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BinauralPresetGridPage(
    pagePresets: List<BinauralPreset>,
    columns: Int,
    matchedPresetId: String?,
    expressive: Boolean,
    padToTwoRows: Boolean,
    onSelectPreset: (BinauralPreset) -> Unit,
    onRequestDeletePreset: ((BinauralPreset) -> Unit)?
) {
    val rows = pagePresets.chunked(columns)

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        rows.forEach { rowPresets ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                rowPresets.forEach { preset ->
                    val isSelected = matchedPresetId == preset.id
                    BinauralPresetTile(
                        preset = preset,
                        selected = isSelected,
                        expressive = expressive,
                        onClick = { onSelectPreset(preset) },
                        onLongClick = if (!preset.isBuiltIn && onRequestDeletePreset != null) {
                            { onRequestDeletePreset(preset) }
                        } else {
                            null
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (columns == 2 && rowPresets.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        if (padToTwoRows && rows.size == 1) {
            Spacer(modifier = Modifier.height(56.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BinauralPresetTile(
    preset: BinauralPreset,
    selected: Boolean,
    expressive: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(durationMillis = if (expressive) 180 else 0),
        label = "binauralPresetTileColor"
    )
    val titleColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subtitleColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    }

    val deleteLabel = if (onLongClick != null) stringResource(R.string.presets_delete) else null

    Surface(
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(
                role = Role.RadioButton,
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = deleteLabel
            )
            .semantics { this.selected = selected }
            .testTag("binaural_preset_${preset.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Text(
                text = preset.localizedName(),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.binaural_beat_badge, formatHz(preset.settings.beatHz)),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
