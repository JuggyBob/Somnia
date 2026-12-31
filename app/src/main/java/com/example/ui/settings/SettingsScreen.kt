package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppSettings
import com.example.model.localizedAccentDisplayLabel
import com.example.ui.components.SettingsActionRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onOpenAppearance: () -> Unit,
    onOpenPlayback: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenOnboarding: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val appearanceSummary = stringResource(
        R.string.settings_summary_appearance,
        stringResource(settings.themeMode.labelRes),
        settings.localizedAccentDisplayLabel(),
        settings.appFont.displayName
    )
    val timerPart = if (settings.defaultTimerMinutes == 0) {
        stringResource(R.string.settings_summary_timer_off)
    } else {
        stringResource(R.string.settings_summary_timer_min, settings.defaultTimerMinutes)
    }
    val playbackSummary = if (settings.pauseOnHeadphonesDisconnected) {
        stringResource(R.string.settings_summary_pause_unplug, timerPart)
    } else {
        timerPart
    }
    val audioSummary = if (settings.resumeAfterInterruption) {
        stringResource(R.string.settings_summary_fade_resume, settings.fadeDurationSeconds)
    } else {
        stringResource(R.string.settings_summary_fade, settings.fadeDurationSeconds)
    }

    ColumnWrapper(modifier = modifier) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        )

        val navBottomInset = WindowInsets.navigationBars
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues()
            .calculateBottomPadding()

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.End))
                .padding(horizontal = 16.dp)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(top = 6.dp, bottom = 104.dp + navBottomInset),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .testTag("settings_overview_list")
            ) {
                item(key = "appearance") {
                    SettingsActionRow(
                        title = stringResource(R.string.settings_appearance),
                        subtitle = appearanceSummary,
                        leadingIcon = Icons.Outlined.Palette,
                        onClick = onOpenAppearance,
                        testTag = "settings_category_appearance"
                    )
                }

                item(key = "playback") {
                    SettingsActionRow(
                        title = stringResource(R.string.settings_playback),
                        subtitle = playbackSummary,
                        leadingIcon = Icons.Outlined.Tune,
                        onClick = onOpenPlayback,
                        testTag = "settings_category_playback"
                    )
                }

                item(key = "audio") {
                    SettingsActionRow(
                        title = stringResource(R.string.settings_audio),
                        subtitle = audioSummary,
                        leadingIcon = Icons.Outlined.GraphicEq,
                        onClick = onOpenAudio,
                        testTag = "settings_category_audio"
                    )
                }

                item(key = "support") {
                    SettingsActionRow(
                        title = stringResource(R.string.settings_support),
                        subtitle = stringResource(R.string.settings_support_summary),
                        leadingIcon = Icons.Outlined.FavoriteBorder,
                        onClick = onOpenSupport,
                        testTag = "settings_category_support"
                    )
                }

                item(key = "welcome_guide") {
                    SettingsActionRow(
                        title = stringResource(R.string.settings_welcome_guide),
                        subtitle = stringResource(R.string.settings_welcome_guide_summary),
                        leadingIcon = Icons.Outlined.AutoAwesome,
                        onClick = onOpenOnboarding,
                        testTag = "settings_category_welcome_guide"
                    )
                }

                item(key = "about") {
                    SettingsActionRow(
                        title = stringResource(R.string.settings_about),
                        subtitle = stringResource(R.string.settings_about_summary),
                        leadingIcon = Icons.Outlined.Info,
                        onClick = onOpenAbout,
                        testTag = "settings_category_about"
                    )
                }
            }
        }
    }
}

@Composable
internal fun ColumnWrapper(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    androidx.compose.foundation.layout.Column(
        modifier = modifier.fillMaxSize()
    ) {
        content()
    }
}
