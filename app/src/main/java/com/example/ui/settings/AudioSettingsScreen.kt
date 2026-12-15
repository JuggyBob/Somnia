package com.example.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppSettings
import com.example.ui.components.LabeledSliderControl
import com.example.ui.components.SettingsActionRow
import com.example.ui.components.SettingsToggleRow
import kotlin.math.roundToInt

private val FadeDurationOptions = listOf(2, 3, 5, 10)
private val CrossfadeDurationOptions = listOf(1, 2, 3, 5)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioSettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onFadeDurationChange: (Int) -> Unit,
    onSmoothCrossfadeEnabledChange: (Boolean) -> Unit = {},
    onCrossfadeSecondsChange: (Int) -> Unit = {},
    onResumeAfterInterruptionChange: (Boolean) -> Unit,
    onMasterWarmthChange: (Float) -> Unit,
    onOrganicDriftChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showFadeDialog by remember { mutableStateOf(false) }
    var showCrossfadeDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_audio)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("audio_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .testTag("audio_settings_list")
            ) {
                item(key = "fade_duration") {
                    SettingsActionRow(
                        title = stringResource(R.string.settings_fade_duration),
                        valueSummary = stringResource(
                            R.string.settings_fade_seconds_short,
                            settings.fadeDurationSeconds
                        ),
                        onClick = { showFadeDialog = true },
                        testTag = "settings_fade_duration_row"
                    )
                }

                item(key = "smooth_crossfade") {
                    SettingsToggleRow(
                        title = stringResource(R.string.settings_smooth_crossfade),
                        subtitle = stringResource(R.string.settings_smooth_crossfade_desc),
                        checked = settings.smoothCrossfadeEnabled,
                        onCheckedChange = onSmoothCrossfadeEnabledChange,
                        testTag = "switch_smooth_crossfade"
                    )
                }

                if (settings.smoothCrossfadeEnabled) {
                    item(key = "crossfade_duration") {
                        SettingsActionRow(
                            title = stringResource(R.string.settings_crossfade_duration),
                            valueSummary = stringResource(
                                R.string.settings_fade_seconds_short,
                                settings.crossfadeSeconds
                            ),
                            onClick = { showCrossfadeDialog = true },
                            testTag = "settings_crossfade_duration_row"
                        )
                    }
                }

                item(key = "resume_interruption") {
                    SettingsToggleRow(
                        title = stringResource(R.string.settings_resume_interruption),
                        subtitle = stringResource(R.string.settings_resume_interruption_desc),
                        checked = settings.resumeAfterInterruption,
                        onCheckedChange = onResumeAfterInterruptionChange,
                        testTag = "switch_resume_interruption"
                    )
                }

                item(key = "master_warmth") {
                    val warmthPct = (settings.masterWarmth.coerceIn(0f, 1f) * 100f).roundToInt()
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            LabeledSliderControl(
                                label = stringResource(R.string.tone_master_warmth),
                                valueText = if (warmthPct <= 1) {
                                    stringResource(R.string.ambient_off)
                                } else {
                                    stringResource(R.string.mix_volume_label, warmthPct)
                                },
                                value = settings.masterWarmth,
                                valueRange = 0f..1f,
                                onValueChange = onMasterWarmthChange,
                                testTag = "settings_master_warmth_slider"
                            )
                            Text(
                                text = stringResource(R.string.tone_master_warmth_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item(key = "organic_drift") {
                    SettingsToggleRow(
                        title = stringResource(R.string.tone_organic_drift),
                        subtitle = stringResource(R.string.tone_organic_drift_desc),
                        checked = settings.organicDrift,
                        onCheckedChange = onOrganicDriftChange,
                        testTag = "switch_organic_drift"
                    )
                }
            }
        }
    }

    if (showFadeDialog) {
        AlertDialog(
            onDismissRequest = { showFadeDialog = false },
            title = { Text(stringResource(R.string.settings_fade_duration)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FadeDurationOptions.forEach { secs ->
                        val selected = settings.fadeDurationSeconds == secs
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showFadeDialog = false
                                    onFadeDurationChange(secs)
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp)
                                .testTag("fade_duration_$secs")
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    showFadeDialog = false
                                    onFadeDurationChange(secs)
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = pluralStringResource(R.plurals.settings_seconds_plural, secs, secs),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFadeDialog = false }) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        )
    }

    if (showCrossfadeDialog) {
        AlertDialog(
            onDismissRequest = { showCrossfadeDialog = false },
            title = { Text(stringResource(R.string.settings_crossfade_duration)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    CrossfadeDurationOptions.forEach { secs ->
                        val selected = settings.crossfadeSeconds == secs
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showCrossfadeDialog = false
                                    onCrossfadeSecondsChange(secs)
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp)
                                .testTag("crossfade_duration_$secs")
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    showCrossfadeDialog = false
                                    onCrossfadeSecondsChange(secs)
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = pluralStringResource(R.plurals.settings_seconds_plural, secs, secs),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCrossfadeDialog = false }) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        )
    }
}
