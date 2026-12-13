package com.example.ui.soundbrowser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SoundCategory
import com.example.model.SoundType
import com.example.ui.components.SoundOptionRow

@Composable
fun NatureSoundsScreen(
    activeSoundTypes: Set<SoundType>,
    favoriteSoundTypes: Set<SoundType>,
    onBack: () -> Unit,
    onSelectNatureSound: (SoundType) -> Unit,
    onToggleFavorite: (SoundType) -> Unit,
    modifier: Modifier = Modifier
) {
    CategorySoundsScreen(
        category = SoundCategory.NATURE,
        title = stringResource(R.string.category_nature),
        backTestTag = "nature_sounds_back_button",
        listTestTag = "nature_sounds_list",
        activeSoundTypes = activeSoundTypes,
        favoriteSoundTypes = favoriteSoundTypes,
        onBack = onBack,
        onSelectSound = onSelectNatureSound,
        onToggleFavorite = onToggleFavorite,
        modifier = modifier
    )
}

@Composable
fun CozyTravelSoundsScreen(
    activeSoundTypes: Set<SoundType>,
    favoriteSoundTypes: Set<SoundType>,
    onBack: () -> Unit,
    onSelectSound: (SoundType) -> Unit,
    onToggleFavorite: (SoundType) -> Unit,
    modifier: Modifier = Modifier
) {
    CategorySoundsScreen(
        category = SoundCategory.COZY_AND_TRAVEL,
        title = stringResource(R.string.category_cozy_travel),
        backTestTag = "cozy_travel_sounds_back_button",
        listTestTag = "cozy_travel_sounds_list",
        activeSoundTypes = activeSoundTypes,
        favoriteSoundTypes = favoriteSoundTypes,
        onBack = onBack,
        onSelectSound = onSelectSound,
        onToggleFavorite = onToggleFavorite,
        modifier = modifier
    )
}

@Composable
fun MeditativeSoundsScreen(
    activeSoundTypes: Set<SoundType>,
    favoriteSoundTypes: Set<SoundType>,
    onBack: () -> Unit,
    onSelectSound: (SoundType) -> Unit,
    onToggleFavorite: (SoundType) -> Unit,
    modifier: Modifier = Modifier
) {
    CategorySoundsScreen(
        category = SoundCategory.MEDITATIVE,
        title = stringResource(R.string.category_meditative),
        backTestTag = "meditative_sounds_back_button",
        listTestTag = "meditative_sounds_list",
        activeSoundTypes = activeSoundTypes,
        favoriteSoundTypes = favoriteSoundTypes,
        onBack = onBack,
        onSelectSound = onSelectSound,
        onToggleFavorite = onToggleFavorite,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategorySoundsScreen(
    category: SoundCategory,
    title: String,
    backTestTag: String,
    listTestTag: String,
    activeSoundTypes: Set<SoundType>,
    favoriteSoundTypes: Set<SoundType>,
    onBack: () -> Unit,
    onSelectSound: (SoundType) -> Unit,
    onToggleFavorite: (SoundType) -> Unit,
    modifier: Modifier = Modifier
) {
    val categoryTypes = remember(category) {
        SoundType.entries.filter { it.category == category }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag(backTestTag)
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
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .testTag(listTestTag)
            ) {
                if (categoryTypes.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = stringResource(R.string.sound_empty_category),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    items(categoryTypes, key = { it.name }) { type ->
                        SoundOptionRow(
                            type = type,
                            inMix = type in activeSoundTypes,
                            onClick = { onSelectSound(type) },
                            isFavorite = type in favoriteSoundTypes,
                            onToggleFavorite = { onToggleFavorite(type) }
                        )
                    }
                    item(key = "bottom_pad") {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}
