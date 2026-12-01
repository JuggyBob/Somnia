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
import com.example.ui.components.SettingsActionRow
import com.example.ui.components.SettingsToggleRow

private val TimerDefaultOptions = listOf(0, 15, 30, 45, 60, 90)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaybackSettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onDefaultTimerChange: (Int) -> Unit,
    onPauseOnHeadphonesChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showTimerDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_playback)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("playback_back_button")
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
                    .testTag("playback_settings_list")
            ) {
                item(key = "default_timer") {
                    SettingsActionRow(
                        title = stringResource(R.string.settings_default_timer),
                        valueSummary = if (settings.defaultTimerMinutes == 0) {
                            stringResource(R.string.timer_off)
                        } else {
                            stringResource(R.string.settings_default_timer_min, settings.defaultTimerMinutes)
                        },
                        onClick = { showTimerDialog = true },
                        testTag = "settings_default_timer_row"
                    )
                }

                item(key = "headphone_pause") {
                    SettingsToggleRow(
                        title = stringResource(R.string.settings_headphone_pause),
                        subtitle = stringResource(R.string.settings_headphone_pause_desc),
                        checked = settings.pauseOnHeadphonesDisconnected,
                        onCheckedChange = onPauseOnHeadphonesChange,
                        testTag = "switch_headphone_pause"
                    )
                }
            }
        }
    }

    if (showTimerDialog) {
        AlertDialog(
            onDismissRequest = { showTimerDialog = false },
            title = { Text(stringResource(R.string.settings_default_timer)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TimerDefaultOptions.forEach { mins ->
                        val selected = settings.defaultTimerMinutes == mins
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showTimerDialog = false
                                    onDefaultTimerChange(mins)
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp)
                                .testTag("default_timer_$mins")
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    showTimerDialog = false
                                    onDefaultTimerChange(mins)
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (mins == 0) {
                                    stringResource(R.string.timer_off)
                                } else {
                                    pluralStringResource(R.plurals.settings_minutes_plural, mins, mins)
                                },
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimerDialog = false }) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        )
    }
}
