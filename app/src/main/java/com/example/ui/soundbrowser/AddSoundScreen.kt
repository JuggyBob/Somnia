package com.example.ui.soundbrowser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import com.example.ui.components.CategoryEntryCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSoundScreen(
    onBack: () -> Unit,
    onOpenColorNoises: () -> Unit,
    onOpenNatureSounds: () -> Unit,
    onOpenBinauralBeats: () -> Unit,
    onOpenLocalAudioBrowser: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.add_sound_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("add_sound_back_button")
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
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .testTag("add_sound_category_list")
            ) {
                item(key = "intro") {
                    Text(
                        text = stringResource(R.string.add_sound_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                item(key = "cat_noise") {
                    CategoryEntryCard(
                        title = stringResource(R.string.category_noise),
                        description = stringResource(R.string.category_noise_desc),
                        icon = Icons.Rounded.GraphicEq,
                        onClick = onOpenColorNoises,
                        testTag = "category_color_noises"
                    )
                }

                item(key = "cat_nature") {
                    CategoryEntryCard(
                        title = stringResource(R.string.category_nature),
                        description = stringResource(R.string.category_nature_desc),
                        icon = Icons.Rounded.WaterDrop,
                        onClick = onOpenNatureSounds,
                        testTag = "category_nature_sounds"
                    )
                }

                item(key = "cat_tone") {
                    CategoryEntryCard(
                        title = stringResource(R.string.category_tone),
                        description = stringResource(R.string.category_tone_desc),
                        icon = Icons.Rounded.Headphones,
                        onClick = onOpenBinauralBeats,
                        testTag = "category_binaural_beats"
                    )
                }

                item(key = "cat_device") {
                    CategoryEntryCard(
                        title = stringResource(R.string.category_device),
                        description = stringResource(R.string.category_device_desc),
                        icon = Icons.Rounded.FolderOpen,
                        onClick = onOpenLocalAudioBrowser,
                        testTag = "sound_choice_local_audio",
                        emphasized = true
                    )
                }
            }
        }
    }
}
