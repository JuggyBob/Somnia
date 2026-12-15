package com.example.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.AppSettings
import com.example.model.MixPreset
import com.example.model.localizedName
import com.example.ui.components.SettingsActionRow
import com.example.ui.components.SettingsToggleRow
import java.util.Calendar

private val TimerDefaultOptions = listOf(0, 15, 30, 45, 60, 90)
private val BedtimeFadeInOptions = listOf(15, 30, 60, 90)
private val SunriseFadeInOptions = listOf(30, 60, 120, 180, 300)

private enum class NotificationPermissionTarget {
    BEDTIME,
    SUNRISE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaybackSettingsScreen(
    settings: AppSettings,
    availablePresets: List<MixPreset>,
    onBack: () -> Unit,
    onDefaultTimerChange: (Int) -> Unit,
    onPauseOnHeadphonesChange: (Boolean) -> Unit,
    onBedtimeReminderEnabledChange: (Boolean) -> Unit,
    onBedtimeTimeChange: (Int, Int) -> Unit,
    onBedtimeFadeInSecondsChange: (Int) -> Unit,
    onBedtimePresetIdChange: (String?) -> Unit,
    onSunriseAlarmEnabledChange: (Boolean) -> Unit = {},
    onSunriseTimeChange: (Int, Int) -> Unit = { _, _ -> },
    onSunriseFadeInSecondsChange: (Int) -> Unit = {},
    onSunrisePresetIdChange: (String?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showTimerDialog by remember { mutableStateOf(false) }
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var showFadeInDialog by remember { mutableStateOf(false) }
    var showPresetDialog by remember { mutableStateOf(false) }

    var showSunriseTimePickerDialog by remember { mutableStateOf(false) }
    var showSunriseFadeInDialog by remember { mutableStateOf(false) }
    var showSunrisePresetDialog by remember { mutableStateOf(false) }
    var pendingPermTarget by remember { mutableStateOf<NotificationPermissionTarget?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            when (pendingPermTarget) {
                NotificationPermissionTarget.BEDTIME -> onBedtimeReminderEnabledChange(true)
                NotificationPermissionTarget.SUNRISE -> onSunriseAlarmEnabledChange(true)
                null -> Unit
            }
        }
        pendingPermTarget = null
    }

    val is24Hour = DateFormat.is24HourFormat(context)
    val formattedBedtime = remember(settings.bedtimeHour, settings.bedtimeMinute, context) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, settings.bedtimeHour)
            set(Calendar.MINUTE, settings.bedtimeMinute)
        }
        DateFormat.getTimeFormat(context).format(cal.time)
    }
    val formattedSunriseTime = remember(settings.sunriseHour, settings.sunriseMinute, context) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, settings.sunriseHour)
            set(Calendar.MINUTE, settings.sunriseMinute)
        }
        DateFormat.getTimeFormat(context).format(cal.time)
    }

    val selectedBedtimePresetName = availablePresets
        .firstOrNull { it.id == settings.bedtimePresetId }
        ?.localizedName()
        ?: stringResource(R.string.bedtime_preset_current_mix)

    val selectedSunrisePresetName = availablePresets
        .firstOrNull { it.id == settings.sunrisePresetId }
        ?.localizedName()
        ?: stringResource(R.string.bedtime_preset_current_mix)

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

                item(key = "bedtime_section_header") {
                    Text(
                        text = stringResource(R.string.bedtime_section_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
                    )
                }

                item(key = "bedtime_toggle") {
                    SettingsToggleRow(
                        title = stringResource(R.string.bedtime_reminder_title),
                        subtitle = stringResource(R.string.bedtime_reminder_desc),
                        checked = settings.bedtimeReminderEnabled,
                        onCheckedChange = { wantEnabled ->
                            if (wantEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!hasPerm) {
                                    pendingPermTarget = NotificationPermissionTarget.BEDTIME
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onBedtimeReminderEnabledChange(true)
                                }
                            } else {
                                onBedtimeReminderEnabledChange(wantEnabled)
                            }
                        },
                        testTag = "switch_bedtime_reminder"
                    )
                }

                if (settings.bedtimeReminderEnabled) {
                    item(key = "bedtime_time") {
                        SettingsActionRow(
                            title = stringResource(R.string.bedtime_time_label),
                            valueSummary = formattedBedtime,
                            onClick = { showTimePickerDialog = true },
                            testTag = "settings_bedtime_time_row"
                        )
                    }

                    item(key = "bedtime_fade_in") {
                        SettingsActionRow(
                            title = stringResource(R.string.bedtime_fade_in_label),
                            valueSummary = stringResource(
                                R.string.settings_fade_seconds_short,
                                settings.bedtimeFadeInSeconds
                            ),
                            onClick = { showFadeInDialog = true },
                            testTag = "settings_bedtime_fade_row"
                        )
                    }

                    item(key = "bedtime_preset") {
                        SettingsActionRow(
                            title = stringResource(R.string.bedtime_preset_label),
                            valueSummary = selectedBedtimePresetName,
                            onClick = { showPresetDialog = true },
                            testTag = "settings_bedtime_preset_row"
                        )
                    }
                }

                item(key = "sunrise_section_header") {
                    Text(
                        text = stringResource(R.string.sunrise_section_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
                    )
                }

                item(key = "sunrise_toggle") {
                    SettingsToggleRow(
                        title = stringResource(R.string.sunrise_alarm_title),
                        subtitle = stringResource(R.string.sunrise_alarm_desc),
                        checked = settings.sunriseAlarmEnabled,
                        onCheckedChange = { wantEnabled ->
                            if (wantEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!hasPerm) {
                                    pendingPermTarget = NotificationPermissionTarget.SUNRISE
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onSunriseAlarmEnabledChange(true)
                                }
                            } else {
                                onSunriseAlarmEnabledChange(wantEnabled)
                            }
                        },
                        testTag = "switch_sunrise_alarm"
                    )
                }

                if (settings.sunriseAlarmEnabled) {
                    item(key = "sunrise_time") {
                        SettingsActionRow(
                            title = stringResource(R.string.sunrise_time_label),
                            valueSummary = formattedSunriseTime,
                            onClick = { showSunriseTimePickerDialog = true },
                            testTag = "settings_sunrise_time_row"
                        )
                    }

                    item(key = "sunrise_fade_in") {
                        SettingsActionRow(
                            title = stringResource(R.string.sunrise_fade_in_label),
                            valueSummary = stringResource(
                                R.string.settings_fade_seconds_short,
                                settings.sunriseFadeInSeconds
                            ),
                            onClick = { showSunriseFadeInDialog = true },
                            testTag = "settings_sunrise_fade_row"
                        )
                    }

                    item(key = "sunrise_preset") {
                        SettingsActionRow(
                            title = stringResource(R.string.sunrise_preset_label),
                            valueSummary = selectedSunrisePresetName,
                            onClick = { showSunrisePresetDialog = true },
                            testTag = "settings_sunrise_preset_row"
                        )
                    }
                }
            }
        }
    }

    if (showTimerDialog) {
        AlertDialog(
            onDismissRequest = { showTimerDialog = false },
            title = { Text(stringResource(R.string.settings_default_timer)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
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

    if (showTimePickerDialog) {
        val timePickerState = rememberTimePickerState(
            initialHour = settings.bedtimeHour,
            initialMinute = settings.bedtimeMinute,
            is24Hour = is24Hour
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            title = { Text(stringResource(R.string.bedtime_time_label)) },
            text = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showTimePickerDialog = false
                        onBedtimeTimeChange(timePickerState.hour, timePickerState.minute)
                    }
                ) {
                    Text(stringResource(R.string.action_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        )
    }

    if (showFadeInDialog) {
        AlertDialog(
            onDismissRequest = { showFadeInDialog = false },
            title = { Text(stringResource(R.string.bedtime_fade_in_label)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    BedtimeFadeInOptions.forEach { secs ->
                        val selected = settings.bedtimeFadeInSeconds == secs
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showFadeInDialog = false
                                    onBedtimeFadeInSecondsChange(secs)
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp)
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    showFadeInDialog = false
                                    onBedtimeFadeInSecondsChange(secs)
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
                TextButton(onClick = { showFadeInDialog = false }) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        )
    }

    if (showPresetDialog) {
        AlertDialog(
            onDismissRequest = { showPresetDialog = false },
            title = { Text(stringResource(R.string.bedtime_preset_label)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showPresetDialog = false
                                onBedtimePresetIdChange(null)
                            }
                            .padding(horizontal = 4.dp, vertical = 10.dp)
                    ) {
                        RadioButton(
                            selected = settings.bedtimePresetId == null,
                            onClick = {
                                showPresetDialog = false
                                onBedtimePresetIdChange(null)
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.bedtime_preset_current_mix),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    availablePresets.forEach { preset ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showPresetDialog = false
                                    onBedtimePresetIdChange(preset.id)
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp)
                        ) {
                            RadioButton(
                                selected = settings.bedtimePresetId == preset.id,
                                onClick = {
                                    showPresetDialog = false
                                    onBedtimePresetIdChange(preset.id)
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = preset.localizedName(),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPresetDialog = false }) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        )
    }

    if (showSunriseTimePickerDialog) {
        val timePickerState = rememberTimePickerState(
            initialHour = settings.sunriseHour,
            initialMinute = settings.sunriseMinute,
            is24Hour = is24Hour
        )
        AlertDialog(
            onDismissRequest = { showSunriseTimePickerDialog = false },
            title = { Text(stringResource(R.string.sunrise_time_label)) },
            text = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSunriseTimePickerDialog = false
                        onSunriseTimeChange(timePickerState.hour, timePickerState.minute)
                    }
                ) {
                    Text(stringResource(R.string.action_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSunriseTimePickerDialog = false }) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        )
    }

    if (showSunriseFadeInDialog) {
        AlertDialog(
            onDismissRequest = { showSunriseFadeInDialog = false },
            title = { Text(stringResource(R.string.sunrise_fade_in_label)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    SunriseFadeInOptions.forEach { secs ->
                        val selected = settings.sunriseFadeInSeconds == secs
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showSunriseFadeInDialog = false
                                    onSunriseFadeInSecondsChange(secs)
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp)
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    showSunriseFadeInDialog = false
                                    onSunriseFadeInSecondsChange(secs)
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
                TextButton(onClick = { showSunriseFadeInDialog = false }) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        )
    }

    if (showSunrisePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSunrisePresetDialog = false },
            title = { Text(stringResource(R.string.sunrise_preset_label)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showSunrisePresetDialog = false
                                onSunrisePresetIdChange(null)
                            }
                            .padding(horizontal = 4.dp, vertical = 10.dp)
                    ) {
                        RadioButton(
                            selected = settings.sunrisePresetId == null,
                            onClick = {
                                showSunrisePresetDialog = false
                                onSunrisePresetIdChange(null)
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.bedtime_preset_current_mix),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    availablePresets.forEach { preset ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    showSunrisePresetDialog = false
                                    onSunrisePresetIdChange(preset.id)
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp)
                        ) {
                            RadioButton(
                                selected = settings.sunrisePresetId == preset.id,
                                onClick = {
                                    showSunrisePresetDialog = false
                                    onSunrisePresetIdChange(preset.id)
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = preset.localizedName(),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSunrisePresetDialog = false }) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        )
    }
}
