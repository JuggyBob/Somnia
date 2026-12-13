package com.example.ui.soundbrowser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fireplace
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SoundCategory
import com.example.model.SoundType
import com.example.ui.components.CategoryEntryCard
import com.example.ui.components.SoundOptionRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSoundScreen(
    activeSoundTypes: Set<SoundType>,
    favoriteSoundTypes: Set<SoundType>,
    onBack: () -> Unit,
    onSelectSound: (SoundType) -> Unit,
    onToggleFavorite: (SoundType) -> Unit,
    onOpenColorNoises: () -> Unit,
    onOpenNatureSounds: () -> Unit,
    onOpenCozyTravelSounds: () -> Unit,
    onOpenMeditativeSounds: () -> Unit,
    onOpenBinauralBeats: () -> Unit,
    onOpenLocalAudioBrowser: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val noiseCount = remember { SoundType.entries.count { it.category == SoundCategory.NOISE } }
    val natureCount = remember { SoundType.entries.count { it.category == SoundCategory.NATURE } }
    val cozyCount = remember { SoundType.entries.count { it.category == SoundCategory.COZY_AND_TRAVEL } }
    val meditativeCount = remember { SoundType.entries.count { it.category == SoundCategory.MEDITATIVE } }

    val favoriteList = remember(favoriteSoundTypes) {
        SoundType.entries.filter { it in favoriteSoundTypes && it != SoundType.LOCAL_AUDIO }
    }

    val normalizedQuery = searchQuery.trim()
    val searchResults = remember(normalizedQuery, context) {
        if (normalizedQuery.isBlank()) {
            emptyList()
        } else {
            val q = normalizedQuery.lowercase()
            SoundType.entries.filter { type ->
                val title = context.getString(type.titleRes).lowercase()
                val desc = context.getString(type.descriptionRes).lowercase()
                val categoryLabel = context.getString(categoryTitleRes(type.category)).lowercase()
                title.contains(q) || desc.contains(q) || categoryLabel.contains(q)
            }
        }
    }

    fun handleSoundSelect(type: SoundType) {
        focusManager.clearFocus()
        when (type) {
            SoundType.BINAURAL_BEATS -> onOpenBinauralBeats()
            SoundType.LOCAL_AUDIO -> onOpenLocalAudioBrowser()
            else -> onSelectSound(type)
        }
    }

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
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.add_sound_search_placeholder)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        AnimatedVisibility(
                            visible = searchQuery.isNotEmpty(),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("add_sound_clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.add_sound_clear_search)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("add_sound_search_input")
                )

                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("add_sound_category_list")
                ) {
                    if (normalizedQuery.isNotBlank()) {
                        if (searchResults.isEmpty()) {
                            item(key = "search_empty") {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 48.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SearchOff,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = stringResource(R.string.add_sound_search_empty_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.add_sound_search_empty_body),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(18.dp))
                                    FilledTonalButton(onClick = { searchQuery = "" }) {
                                        Text(stringResource(R.string.add_sound_clear_search))
                                    }
                                }
                            }
                        } else {
                            item(key = "search_header") {
                                SectionHeaderRow(
                                    title = stringResource(R.string.add_sound_search_results),
                                    count = searchResults.size
                                )
                            }
                            items(searchResults, key = { "search_${it.name}" }) { type ->
                                SoundOptionRow(
                                    type = type,
                                    inMix = type in activeSoundTypes,
                                    onClick = { handleSoundSelect(type) },
                                    isFavorite = if (type == SoundType.LOCAL_AUDIO) null else type in favoriteSoundTypes,
                                    onToggleFavorite = if (type == SoundType.LOCAL_AUDIO) {
                                        null
                                    } else {
                                        { onToggleFavorite(type) }
                                    }
                                )
                            }
                        }
                    } else {
                        if (favoriteList.isNotEmpty()) {
                            item(key = "favorites_header") {
                                SectionHeaderRow(
                                    title = stringResource(R.string.add_sound_favorites_title),
                                    count = favoriteList.size,
                                    leadingIcon = Icons.Rounded.Star
                                )
                            }
                            items(favoriteList, key = { "fav_${it.name}" }) { type ->
                                SoundOptionRow(
                                    type = type,
                                    inMix = type in activeSoundTypes,
                                    onClick = { handleSoundSelect(type) },
                                    isFavorite = true,
                                    onToggleFavorite = { onToggleFavorite(type) }
                                )
                            }
                            item(key = "categories_header") {
                                Spacer(modifier = Modifier.height(4.dp))
                                SectionHeaderRow(
                                    title = stringResource(R.string.add_sound_categories_title)
                                )
                            }
                        } else {
                            item(key = "intro") {
                                Text(
                                    text = stringResource(R.string.add_sound_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }

                        item(key = "cat_noise") {
                            CategoryEntryCard(
                                title = stringResource(R.string.category_noise),
                                description = stringResource(R.string.category_noise_desc),
                                icon = Icons.Rounded.GraphicEq,
                                badgeText = stringResource(R.string.sound_category_count, noiseCount),
                                onClick = onOpenColorNoises,
                                testTag = "category_color_noises"
                            )
                        }

                        item(key = "cat_nature") {
                            CategoryEntryCard(
                                title = stringResource(R.string.category_nature),
                                description = stringResource(R.string.category_nature_desc),
                                icon = Icons.Rounded.WaterDrop,
                                badgeText = stringResource(R.string.sound_category_count, natureCount),
                                onClick = onOpenNatureSounds,
                                testTag = "category_nature_sounds"
                            )
                        }

                        item(key = "cat_cozy_travel") {
                            CategoryEntryCard(
                                title = stringResource(R.string.category_cozy_travel),
                                description = stringResource(R.string.category_cozy_travel_desc),
                                icon = Icons.Rounded.Fireplace,
                                badgeText = stringResource(R.string.sound_category_count, cozyCount),
                                onClick = onOpenCozyTravelSounds,
                                testTag = "category_cozy_travel"
                            )
                        }

                        item(key = "cat_meditative") {
                            CategoryEntryCard(
                                title = stringResource(R.string.category_meditative),
                                description = stringResource(R.string.category_meditative_desc),
                                icon = Icons.Rounded.SelfImprovement,
                                badgeText = stringResource(R.string.sound_category_count, meditativeCount),
                                onClick = onOpenMeditativeSounds,
                                testTag = "category_meditative_tones"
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

                    item(key = "bottom_pad") {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    count: Int? = null,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        if (count != null) {
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

private fun categoryTitleRes(category: SoundCategory): Int = when (category) {
    SoundCategory.NOISE -> R.string.category_noise
    SoundCategory.NATURE -> R.string.category_nature
    SoundCategory.COZY_AND_TRAVEL -> R.string.category_cozy_travel
    SoundCategory.MEDITATIVE -> R.string.category_meditative
    SoundCategory.TONE -> R.string.category_tone
    SoundCategory.LOCAL -> R.string.category_device
}
