package com.example.ui.navigation

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.BuildConfig
import com.example.R
import com.example.SomniaApplication
import com.example.model.BinauralSettings
import com.example.model.MixPreset
import com.example.model.PresetTag
import com.example.model.SoundType
import com.example.model.localizedName
import com.example.model.localizedPresetName
import com.example.ui.components.SavePresetDialog
import com.example.ui.components.UpdateReleaseDialog
import com.example.ui.mix.BreathingGuideSheet
import com.example.ui.mix.InsightsSheet
import com.example.ui.mix.LayerDetailSheet
import com.example.ui.mix.MixScreen
import com.example.ui.mix.MixToneSheet
import com.example.ui.mix.MixViewModel
import com.example.ui.mix.NightClockScreen
import com.example.ui.mix.SleepTimerSheet
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.presets.PresetsScreen
import com.example.ui.presets.PresetsViewModel
import com.example.ui.settings.AboutSettingsScreen
import com.example.ui.settings.AppearanceSettingsScreen
import com.example.ui.settings.AudioSettingsScreen
import com.example.ui.settings.FontSettingsScreen
import com.example.ui.settings.PlaybackSettingsScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.settings.SupportSettingsScreen
import com.example.ui.soundbrowser.AddSoundScreen
import com.example.ui.soundbrowser.BinauralPresetsViewModel
import com.example.ui.soundbrowser.BinauralScreen
import com.example.ui.soundbrowser.ColorNoisesScreen
import com.example.ui.soundbrowser.CozyTravelSoundsScreen
import com.example.ui.soundbrowser.LocalAudioBrowserSheet
import com.example.ui.soundbrowser.LocalAudioBrowserViewModel
import com.example.ui.soundbrowser.MeditativeSoundsScreen
import com.example.ui.soundbrowser.NatureSoundsScreen
import com.example.ui.theme.LocalExpressiveAnimations
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
sealed interface SomniaRoute {
    @Serializable
    data object Mix : SomniaRoute

    @Serializable
    data object Presets : SomniaRoute

    @Serializable
    data object Settings : SomniaRoute

    // Sound picker destinations
    @Serializable
    data object AddSound : SomniaRoute

    @Serializable
    data object ColorNoises : SomniaRoute

    @Serializable
    data object NatureSounds : SomniaRoute

    @Serializable
    data object CozyTravelSounds : SomniaRoute

    @Serializable
    data object MeditativeSounds : SomniaRoute

    @Serializable
    data object BinauralBeats : SomniaRoute

    // Settings subscreens
    @Serializable
    data object SettingsAppearance : SomniaRoute

    @Serializable
    data object SettingsFont : SomniaRoute

    @Serializable
    data object SettingsPlayback : SomniaRoute

    @Serializable
    data object SettingsAudio : SomniaRoute

    @Serializable
    data object SettingsSupport : SomniaRoute

    @Serializable
    data object SettingsAbout : SomniaRoute
}

private data class TopLevelDestination(
    val route: SomniaRoute,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopLevelDestinations = listOf(
    TopLevelDestination(
        route = SomniaRoute.Mix,
        labelRes = R.string.nav_mix,
        selectedIcon = Icons.Rounded.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
        testTag = "nav_mix"
    ),
    TopLevelDestination(
        route = SomniaRoute.Presets,
        labelRes = R.string.nav_presets,
        selectedIcon = Icons.Rounded.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks,
        testTag = "nav_presets"
    ),
    TopLevelDestination(
        route = SomniaRoute.Settings,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings"
    )
)

@Composable
fun SomniaAppShell(
    app: SomniaApplication,
    settingsViewModel: SettingsViewModel
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    val expressive = LocalExpressiveAnimations.current
    val context = LocalContext.current

    val mixViewModel: MixViewModel = viewModel(
        factory = MixViewModel.Factory(
            audioEngine = app.audioEngine,
            presetRepository = app.presetRepository,
            settingsRepository = app.settingsRepository,
            sessionHistoryRepository = app.sessionHistoryRepository
        )
    )
    val presetsViewModel: PresetsViewModel = viewModel(
        factory = PresetsViewModel.Factory(
            app.presetRepository,
            app.binauralPresetRepository,
            app.settingsRepository,
            app.audioEngine
        )
    )
    val localAudioViewModel: LocalAudioBrowserViewModel = viewModel(
        factory = LocalAudioBrowserViewModel.Factory(app.localAudioBrowserRepository)
    )
    val binauralPresetsViewModel: BinauralPresetsViewModel = viewModel(
        factory = BinauralPresetsViewModel.Factory(app.binauralPresetRepository)
    )

    val mixUiState by mixViewModel.uiState.collectAsStateWithLifecycle()
    val insightsSummary by mixViewModel.insightsSummary.collectAsStateWithLifecycle()
    val presetsUiState by presetsViewModel.uiState.collectAsStateWithLifecycle()
    val allUserPresets by app.presetRepository.userPresetsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val binauralPresets by binauralPresetsViewModel.presets.collectAsStateWithLifecycle()
    val lastSavedBinauralPresetId by binauralPresetsViewModel.lastSavedPresetId.collectAsStateWithLifecycle()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val hasCompletedOnboarding by settingsViewModel.hasCompletedOnboarding.collectAsStateWithLifecycle()
    val updateState by settingsViewModel.updateState.collectAsStateWithLifecycle()

    val allAvailablePresets = remember(app.presetRepository.builtInPresets, allUserPresets, settings.pinnedBuiltInPresetIds) {
        val builtIns = app.presetRepository.builtInPresets
            .map { it.copy(isPinned = it.id in settings.pinnedBuiltInPresetIds) }
            .sortedByDescending { it.isPinned }
        val users = allUserPresets.sortedWith(
            compareByDescending<MixPreset> { it.isPinned }.thenByDescending { it.createdAt }
        )
        builtIns + users
    }

    var showOnboardingReplay by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showBreathingSheet by remember { mutableStateOf(false) }
    var showInsightsSheet by remember { mutableStateOf(false) }
    var showNightClock by remember { mutableStateOf(false) }
    var showToneSheet by remember { mutableStateOf(false) }
    var detailLayerId by remember { mutableStateOf<String?>(null) }
    var showLocalAudioSheet by remember { mutableStateOf(false) }
    var localAudioTargetLayerId by remember { mutableStateOf<String?>(null) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var pendingBinauralPresetSettings by remember { mutableStateOf<BinauralSettings?>(null) }
    var binauralSheetFeedback by remember { mutableStateOf<String?>(null) }
    var askedNotificationPermission by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        settingsViewModel.checkForUpdatesOnStartupIfEnabled()
    }
    LaunchedEffect(Unit) {
        settingsViewModel.updateMessages.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg.asString(context), duration = SnackbarDuration.Short)
        }
    }
    LaunchedEffect(Unit) {
        mixViewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg.asString(context))
        }
    }
    LaunchedEffect(Unit) {
        presetsViewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg.asString(context))
        }
    }
    LaunchedEffect(Unit) {
        binauralPresetsViewModel.messages.collect { msg ->
            val text = msg.asString(context)
            if (detailLayerId != null) {
                binauralSheetFeedback = text
            } else {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(text, duration = SnackbarDuration.Short)
            }
        }
    }
    LaunchedEffect(binauralSheetFeedback) {
        if (binauralSheetFeedback != null) {
            delay(2800L)
            binauralSheetFeedback = null
        }
    }
    LaunchedEffect(detailLayerId) {
        if (detailLayerId == null) {
            binauralSheetFeedback = null
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showMainNav = TopLevelDestinations.any { dest ->
        currentDestination?.hasRoute(dest.route::class) == true
    } || currentDestination == null

    fun navigateTopLevel(dest: TopLevelDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun showQuickToast(message: String) {
        uiScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    fun requestNotificationPermissionIfNeeded() {
        if (askedNotificationPermission) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                askedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = if (!useRail && showMainNav) {
                        Modifier
                            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                            .padding(bottom = 100.dp)
                    } else {
                        Modifier.windowInsetsPadding(
                            WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.End)
                        )
                    }
                )
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    visible = useRail && showMainNav,
                    enter = if (expressive) {
                        expandHorizontally(tween(200)) + fadeIn(tween(180))
                    } else {
                        fadeIn(tween(60))
                    },
                    exit = if (expressive) {
                        shrinkHorizontally(tween(160)) + fadeOut(tween(140))
                    } else {
                        fadeOut(tween(50))
                    }
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hasRoute(dest.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = SomniaRoute.Mix,
                        enterTransition = {
                            somniaEnterTransition(expressive = expressive)
                        },
                        exitTransition = {
                            somniaExitTransition(expressive = expressive)
                        },
                        popEnterTransition = {
                            somniaPopEnterTransition(expressive = expressive)
                        },
                        popExitTransition = {
                            somniaPopExitTransition(expressive = expressive)
                        }
                    ) {
                        composable<SomniaRoute.Mix> {
                            MixScreen(
                                uiState = mixUiState,
                                onTogglePlayPause = {
                                    if (!mixUiState.isPlaying) {
                                        requestNotificationPermissionIfNeeded()
                                    }
                                    mixViewModel.togglePlayPause()
                                },
                                onOpenAddSound = {
                                    navController.navigate(SomniaRoute.AddSound)
                                },
                                onOpenSleepTimer = { showSleepTimerSheet = true },
                                onOpenBreathingGuide = { showBreathingSheet = true },
                                onOpenInsights = { showInsightsSheet = true },
                                onOpenNightClock = { showNightClock = true },
                                onOpenToneSheet = { showToneSheet = true },
                                onOpenLayerDetails = { layerId -> detailLayerId = layerId },
                                onLayerVolumeChange = mixViewModel::setLayerVolume,
                                onToggleLayerMute = mixViewModel::toggleLayerMute,
                                onRemoveLayer = mixViewModel::removeLayer,
                                onOpenSavePresetDialog = { showSavePresetDialog = true },
                                onClearAllLayers = mixViewModel::clearAll,
                                onSurpriseMix = {
                                    requestNotificationPermissionIfNeeded()
                                    val hadPrevious = mixViewModel.generateSurpriseMix()
                                    uiScope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val res = snackbarHostState.showSnackbar(
                                            message = context.getString(R.string.mix_surprise_created),
                                            actionLabel = if (hadPrevious) context.getString(R.string.action_undo) else null,
                                            duration = SnackbarDuration.Short
                                        )
                                        if (res == SnackbarResult.ActionPerformed) {
                                            mixViewModel.undoSurpriseMix()
                                        }
                                    }
                                }
                            )
                        }

                        // Sound picker category chooser & focused subscreens
                        composable<SomniaRoute.AddSound> {
                            val activeTypes = mixUiState.layers.map { it.type }.toSet()
                            AddSoundScreen(
                                activeSoundTypes = activeTypes,
                                favoriteSoundTypes = mixUiState.favoriteSounds,
                                onBack = { navController.popBackStack() },
                                onSelectSound = { type ->
                                    val alreadyPresent = type in activeTypes
                                    mixViewModel.addSound(type)
                                    navController.popBackStack<SomniaRoute.Mix>(inclusive = false)
                                    val soundLabel = context.getString(type.titleRes)
                                    showQuickToast(
                                        if (alreadyPresent) {
                                            context.getString(R.string.mix_toast_already_in_mix, soundLabel)
                                        } else {
                                            context.getString(R.string.mix_toast_added_sound, soundLabel)
                                        }
                                    )
                                },
                                onToggleFavorite = mixViewModel::toggleFavoriteSound,
                                onOpenColorNoises = {
                                    navController.navigate(SomniaRoute.ColorNoises)
                                },
                                onOpenNatureSounds = {
                                    navController.navigate(SomniaRoute.NatureSounds)
                                },
                                onOpenCozyTravelSounds = {
                                    navController.navigate(SomniaRoute.CozyTravelSounds)
                                },
                                onOpenMeditativeSounds = {
                                    navController.navigate(SomniaRoute.MeditativeSounds)
                                },
                                onOpenBinauralBeats = {
                                    navController.navigate(SomniaRoute.BinauralBeats)
                                },
                                onOpenLocalAudioBrowser = {
                                    localAudioTargetLayerId = null
                                    showLocalAudioSheet = true
                                }
                            )
                        }

                        composable<SomniaRoute.ColorNoises> {
                            ColorNoisesScreen(
                                activeSoundTypes = mixUiState.layers.map { it.type }.toSet(),
                                favoriteSoundTypes = mixUiState.favoriteSounds,
                                onBack = { navController.popBackStack() },
                                onSelectNoise = { type ->
                                    val alreadyPresent = mixUiState.layers.any { it.type == type }
                                    mixViewModel.addSound(type)
                                    navController.popBackStack<SomniaRoute.Mix>(inclusive = false)
                                    val soundLabel = context.getString(type.titleRes)
                                    showQuickToast(
                                        if (alreadyPresent) {
                                            context.getString(R.string.mix_toast_already_in_mix, soundLabel)
                                        } else {
                                            context.getString(R.string.mix_toast_added_sound, soundLabel)
                                        }
                                    )
                                },
                                onToggleFavorite = mixViewModel::toggleFavoriteSound
                            )
                        }

                        composable<SomniaRoute.NatureSounds> {
                            NatureSoundsScreen(
                                activeSoundTypes = mixUiState.layers.map { it.type }.toSet(),
                                favoriteSoundTypes = mixUiState.favoriteSounds,
                                onBack = { navController.popBackStack() },
                                onSelectNatureSound = { type ->
                                    val alreadyPresent = mixUiState.layers.any { it.type == type }
                                    mixViewModel.addSound(type)
                                    navController.popBackStack<SomniaRoute.Mix>(inclusive = false)
                                    val soundLabel = context.getString(type.titleRes)
                                    showQuickToast(
                                        if (alreadyPresent) {
                                            context.getString(R.string.mix_toast_already_in_mix, soundLabel)
                                        } else {
                                            context.getString(R.string.mix_toast_added_sound, soundLabel)
                                        }
                                    )
                                },
                                onToggleFavorite = mixViewModel::toggleFavoriteSound
                            )
                        }

                        composable<SomniaRoute.CozyTravelSounds> {
                            CozyTravelSoundsScreen(
                                activeSoundTypes = mixUiState.layers.map { it.type }.toSet(),
                                favoriteSoundTypes = mixUiState.favoriteSounds,
                                onBack = { navController.popBackStack() },
                                onSelectSound = { type ->
                                    val alreadyPresent = mixUiState.layers.any { it.type == type }
                                    mixViewModel.addSound(type)
                                    navController.popBackStack<SomniaRoute.Mix>(inclusive = false)
                                    val soundLabel = context.getString(type.titleRes)
                                    showQuickToast(
                                        if (alreadyPresent) {
                                            context.getString(R.string.mix_toast_already_in_mix, soundLabel)
                                        } else {
                                            context.getString(R.string.mix_toast_added_sound, soundLabel)
                                        }
                                    )
                                },
                                onToggleFavorite = mixViewModel::toggleFavoriteSound
                            )
                        }

                        composable<SomniaRoute.MeditativeSounds> {
                            MeditativeSoundsScreen(
                                activeSoundTypes = mixUiState.layers.map { it.type }.toSet(),
                                favoriteSoundTypes = mixUiState.favoriteSounds,
                                onBack = { navController.popBackStack() },
                                onSelectSound = { type ->
                                    val alreadyPresent = mixUiState.layers.any { it.type == type }
                                    mixViewModel.addSound(type)
                                    navController.popBackStack<SomniaRoute.Mix>(inclusive = false)
                                    val soundLabel = context.getString(type.titleRes)
                                    showQuickToast(
                                        if (alreadyPresent) {
                                            context.getString(R.string.mix_toast_already_in_mix, soundLabel)
                                        } else {
                                            context.getString(R.string.mix_toast_added_sound, soundLabel)
                                        }
                                    )
                                },
                                onToggleFavorite = mixViewModel::toggleFavoriteSound
                            )
                        }

                        composable<SomniaRoute.BinauralBeats> {
                            val existingBinaural = mixUiState.layers.firstOrNull {
                                it.type == SoundType.BINAURAL_BEATS
                            }
                            BinauralScreen(
                                existingSettings = existingBinaural?.binaural,
                                presets = binauralPresets,
                                lastSavedPresetId = lastSavedBinauralPresetId,
                                onBack = { navController.popBackStack() },
                                onAddOrUpdateMix = { chosen ->
                                    val layer = existingBinaural ?: mixViewModel.addSound(SoundType.BINAURAL_BEATS)
                                    mixViewModel.updateBinaural(layer.id, chosen)
                                    navController.popBackStack<SomniaRoute.Mix>(inclusive = false)
                                    showQuickToast(
                                        context.getString(
                                            if (existingBinaural != null) R.string.mix_toast_updated_binaural
                                            else R.string.mix_toast_added_binaural
                                        )
                                    )
                                },
                                onSaveBinauralPreset = { chosen ->
                                    pendingBinauralPresetSettings = chosen
                                },
                                onDeleteBinauralPreset = binauralPresetsViewModel::deletePreset
                            )
                        }

                        composable<SomniaRoute.Presets> {
                            PresetsScreen(
                                uiState = presetsUiState,
                                onSelectTagFilter = presetsViewModel::setTagFilter,
                                onLoadPreset = { preset ->
                                    requestNotificationPermissionIfNeeded()
                                    presetsViewModel.loadPreset(preset) {
                                        navigateTopLevel(TopLevelDestinations.first())
                                    }
                                },
                                onSaveCurrentMix = { name, tag ->
                                    presetsViewModel.saveCurrentMix(
                                        name = name,
                                        fallbackName = context.getString(R.string.presets_default_custom_name),
                                        tag = tag
                                    )
                                },
                                onRenamePreset = presetsViewModel::renamePreset,
                                onUpdatePresetTag = presetsViewModel::updatePresetTag,
                                onTogglePinned = presetsViewModel::togglePinned,
                                onDeletePreset = presetsViewModel::deletePreset,
                                onBuildBackupJson = presetsViewModel::buildBackupJson,
                                onImportBackupJson = { raw ->
                                    presetsViewModel.importBackupJson(
                                        rawJson = raw,
                                        fallbackName = context.getString(R.string.presets_default_custom_name)
                                    )
                                },
                                onEmitMessage = presetsViewModel::emitMessage
                            )
                        }

                        // Settings overview & focused subscreens
                        composable<SomniaRoute.Settings> {
                            SettingsScreen(
                                settings = settings,
                                onOpenAppearance = {
                                    navController.navigate(SomniaRoute.SettingsAppearance)
                                },
                                onOpenPlayback = {
                                    navController.navigate(SomniaRoute.SettingsPlayback)
                                },
                                onOpenAudio = {
                                    navController.navigate(SomniaRoute.SettingsAudio)
                                },
                                onOpenSupport = {
                                    navController.navigate(SomniaRoute.SettingsSupport)
                                },
                                onOpenAbout = {
                                    navController.navigate(SomniaRoute.SettingsAbout)
                                },
                                onOpenOnboarding = {
                                    showOnboardingReplay = true
                                }
                            )
                        }

                        composable<SomniaRoute.SettingsAppearance> {
                            AppearanceSettingsScreen(
                                settings = settings,
                                onBack = { navController.popBackStack() },
                                onLanguageChange = { language ->
                                    settingsViewModel.setAppLanguage(
                                        context = context,
                                        language = language,
                                        activity = context.findActivity()
                                    )
                                },
                                onThemeModeChange = settingsViewModel::setThemeMode,
                                onAccentOptionChange = settingsViewModel::setAccentOption,
                                onCustomAccentChange = settingsViewModel::setCustomAccentArgb,
                                onOpenFontPicker = {
                                    navController.navigate(SomniaRoute.SettingsFont)
                                },
                                onExpressiveAnimationsChange = settingsViewModel::setExpressiveAnimations
                            )
                        }

                        composable<SomniaRoute.SettingsFont> {
                            FontSettingsScreen(
                                selectedFont = settings.appFont,
                                onSelectFont = settingsViewModel::setAppFont,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<SomniaRoute.SettingsPlayback> {
                            PlaybackSettingsScreen(
                                settings = settings,
                                availablePresets = allAvailablePresets,
                                onBack = { navController.popBackStack() },
                                onDefaultTimerChange = settingsViewModel::setDefaultTimerMinutes,
                                onPauseOnHeadphonesChange = settingsViewModel::setPauseOnHeadphonesDisconnected,
                                onBedtimeReminderEnabledChange = settingsViewModel::setBedtimeReminderEnabled,
                                onBedtimeTimeChange = settingsViewModel::setBedtimeTime,
                                onBedtimeFadeInSecondsChange = settingsViewModel::setBedtimeFadeInSeconds,
                                onBedtimePresetIdChange = settingsViewModel::setBedtimePresetId,
                                onSunriseAlarmEnabledChange = settingsViewModel::setSunriseAlarmEnabled,
                                onSunriseTimeChange = settingsViewModel::setSunriseTime,
                                onSunriseFadeInSecondsChange = settingsViewModel::setSunriseFadeInSeconds,
                                onSunrisePresetIdChange = settingsViewModel::setSunrisePresetId
                            )
                        }

                        composable<SomniaRoute.SettingsAudio> {
                            AudioSettingsScreen(
                                settings = settings,
                                onBack = { navController.popBackStack() },
                                onFadeDurationChange = settingsViewModel::setFadeDurationSeconds,
                                onSmoothCrossfadeEnabledChange = settingsViewModel::setSmoothCrossfadeEnabled,
                                onCrossfadeSecondsChange = settingsViewModel::setCrossfadeSeconds,
                                onResumeAfterInterruptionChange = settingsViewModel::setResumeAfterInterruption,
                                onMasterWarmthChange = settingsViewModel::setMasterWarmth,
                                onOrganicDriftChange = settingsViewModel::setOrganicDrift
                            )
                        }

                        composable<SomniaRoute.SettingsSupport> {
                            SupportSettingsScreen(
                                onBack = { navController.popBackStack() },
                                onLinkError = { message -> showQuickToast(message) }
                            )
                        }

                        composable<SomniaRoute.SettingsAbout> {
                            AboutSettingsScreen(
                                autoCheckUpdates = settings.autoCheckUpdates,
                                updateState = updateState,
                                onCheckForUpdates = settingsViewModel::checkForUpdatesManually,
                                onAutoCheckUpdatesChange = settingsViewModel::setAutoCheckUpdates,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
                }

                AnimatedVisibility(
                    visible = !useRail && showMainNav,
                    enter = if (expressive) {
                        expandVertically(tween(220)) + fadeIn(tween(180))
                    } else {
                        fadeIn(tween(60))
                    },
                    exit = if (expressive) {
                        shrinkVertically(tween(170)) + fadeOut(tween(140))
                    } else {
                        fadeOut(tween(50))
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    val selectedIndex = TopLevelDestinations.indexOfFirst { dest ->
                        currentDestination?.hasRoute(dest.route::class) == true
                    }.coerceAtLeast(0)
                    val navItems = TopLevelDestinations.map { dest ->
                        FloatingNavItem(
                            label = stringResource(dest.labelRes),
                            selectedIcon = dest.selectedIcon,
                            unselectedIcon = dest.unselectedIcon,
                            testTag = dest.testTag
                        )
                    }
                    FloatingBottomNavBar(
                        items = navItems,
                        selectedIndex = selectedIndex,
                        onSelectIndex = { idx ->
                            TopLevelDestinations.getOrNull(idx)?.let(::navigateTopLevel)
                        }
                    )
                }
            }
        }
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            timerState = mixUiState.timerState,
            focusState = mixUiState.focusState,
            availablePresets = allAvailablePresets,
            onStartOrUpdateTimer = mixViewModel::startTimer,
            onStartStagedSchedule = { config, label ->
                requestNotificationPermissionIfNeeded()
                mixViewModel.startStagedSleepSchedule(config, label)
            },
            onCancelTimer = mixViewModel::cancelTimer,
            onStartFocusTimer = { config ->
                requestNotificationPermissionIfNeeded()
                mixViewModel.startFocusTimer(config)
            },
            onCancelFocusTimer = mixViewModel::cancelFocusTimer,
            onDismiss = { showSleepTimerSheet = false }
        )
    }

    if (showBreathingSheet) {
        BreathingGuideSheet(
            hasBreathSyncedLayers = mixUiState.layers.any { it.breathSync },
            onBreathAmplitudeChanged = mixViewModel::setBreathingEnvelope,
            onBreathGuideStopped = mixViewModel::resetBreathingEnvelope,
            onPlayPhaseChime = { pitchHz -> mixViewModel.playChimeCue(pitchHz) },
            onDismiss = { showBreathingSheet = false }
        )
    }

    if (showInsightsSheet) {
        InsightsSheet(
            summary = insightsSummary,
            onClearHistory = mixViewModel::clearInsightsHistory,
            onDismiss = { showInsightsSheet = false }
        )
    }

    if (showNightClock) {
        NightClockScreen(
            layers = mixUiState.layers,
            isPlaying = mixUiState.isPlaying,
            activePresetId = mixUiState.activePresetId,
            activePresetName = mixUiState.activePresetName,
            isPresetModified = mixUiState.isPresetModified,
            timerState = mixUiState.timerState,
            focusState = mixUiState.focusState,
            tint = settings.nightClockTint,
            onSelectTint = settingsViewModel::setNightClockTint,
            onTogglePlayPause = {
                if (!mixUiState.isPlaying) {
                    requestNotificationPermissionIfNeeded()
                }
                mixViewModel.togglePlayPause()
            },
            onExit = { showNightClock = false }
        )
    }

    if (showToneSheet) {
        MixToneSheet(
            masterWarmth = mixUiState.masterWarmth,
            organicDrift = mixUiState.organicDrift,
            onWarmthChange = mixViewModel::setMasterWarmth,
            onOrganicDriftChange = mixViewModel::setOrganicDrift,
            onReset = {
                mixViewModel.setMasterWarmth(0f)
                mixViewModel.setOrganicDrift(false)
            },
            onDismiss = { showToneSheet = false }
        )
    }

    detailLayerId?.let { targetId ->
        val layer = mixUiState.layers.firstOrNull { it.id == targetId }
        if (layer != null) {
            LayerDetailSheet(
                layer = layer,
                binauralPresets = binauralPresets,
                lastSavedBinauralPresetId = lastSavedBinauralPresetId,
                binauralFeedbackMessage = binauralSheetFeedback,
                onVolumeChange = { mixViewModel.setLayerVolume(layer.id, it) },
                onPanChange = { mixViewModel.setLayerPan(layer.id, it) },
                onToggleBreathSync = { mixViewModel.setLayerBreathSync(layer.id, it) },
                onToggleMute = { mixViewModel.toggleLayerMute(layer.id) },
                onUpdateBinaural = { mixViewModel.updateBinaural(layer.id, it) },
                onUpdateAmbient = { mixViewModel.updateAmbient(layer.id, it) },
                onPreviewEvent = { mixViewModel.triggerLayerPreview(layer.id) },
                onChangeLocalFile = {
                    detailLayerId = null
                    localAudioTargetLayerId = layer.id
                    showLocalAudioSheet = true
                },
                onSaveBinauralPreset = {
                    pendingBinauralPresetSettings = layer.binaural
                },
                onDeleteBinauralPreset = binauralPresetsViewModel::deletePreset,
                onRemoveLayer = { mixViewModel.removeLayer(layer.id) },
                onDismiss = { detailLayerId = null }
            )
        } else {
            detailLayerId = null
        }
    }

    if (showLocalAudioSheet) {
        LocalAudioBrowserSheet(
            viewModel = localAudioViewModel,
            onSelectTrack = { track ->
                val added = mixViewModel.addOrReplaceLocalAudio(track, localAudioTargetLayerId)
                showLocalAudioSheet = false
                localAudioTargetLayerId = null
                navController.popBackStack<SomniaRoute.Mix>(inclusive = false)
                showQuickToast(
                    context.getString(R.string.mix_toast_added_sound, added.localizedName(context))
                )
            },
            onDismiss = {
                showLocalAudioSheet = false
                localAudioTargetLayerId = null
            }
        )
    }

    if (showSavePresetDialog) {
        SavePresetDialog(
            initialName = mixUiState.activePresetName?.let {
                localizedPresetName(context, mixUiState.activePresetId, it)
            } ?: "",
            initialTag = PresetTag.GENERAL,
            onDismiss = { showSavePresetDialog = false },
            onConfirm = { name ->
                showSavePresetDialog = false
                mixViewModel.saveCurrentMixAsPreset(
                    name = name,
                    fallbackName = context.getString(R.string.presets_default_custom_name)
                )
            },
            onConfirmWithTag = { name, tag ->
                showSavePresetDialog = false
                mixViewModel.saveCurrentMixAsPreset(
                    name = name,
                    fallbackName = context.getString(R.string.presets_default_custom_name),
                    tag = tag
                )
            }
        )
    }

    pendingBinauralPresetSettings?.let { targetSettings ->
        SavePresetDialog(
            initialName = "",
            title = stringResource(R.string.binaural_save_preset_dialog_title),
            fieldLabel = stringResource(R.string.binaural_preset_name_label),
            confirmLabel = stringResource(R.string.presets_save),
            onDismiss = { pendingBinauralPresetSettings = null },
            onConfirm = { name ->
                pendingBinauralPresetSettings = null
                binauralPresetsViewModel.savePreset(
                    name = name,
                    settings = targetSettings,
                    fallbackName = context.getString(R.string.binaural_default_custom_name)
                )
            }
        )
    }

    updateState.availableRelease?.let { release ->
        UpdateReleaseDialog(
            release = release,
            currentVersionName = BuildConfig.VERSION_NAME,
            onInstallUpdate = {
                settingsViewModel.dismissAvailableRelease()
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(release.installUrl)).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                }
                runCatching {
                    context.startActivity(intent)
                }.onFailure {
                    showQuickToast(context.getString(R.string.support_open_link_error))
                }
            },
            onDismiss = settingsViewModel::dismissAvailableRelease
        )
    }

    AnimatedVisibility(
        visible = hasCompletedOnboarding == false || showOnboardingReplay,
        enter = fadeIn(tween(if (expressive) 260 else 100)),
        exit = if (expressive) {
            fadeOut(tween(240)) + scaleOut(targetScale = 1.04f, animationSpec = tween(240))
        } else {
            fadeOut(tween(100))
        }
    ) {
        OnboardingScreen(
            onFinish = {
                showOnboardingReplay = false
                settingsViewModel.completeOnboarding()
            }
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun isTopLevelDestination(destination: androidx.navigation.NavDestination?): Boolean {
    return TopLevelDestinations.any { destination?.hasRoute(it.route::class) == true }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.somniaEnterTransition(
    expressive: Boolean
): EnterTransition {
    if (!expressive) return fadeIn(tween(65))
    val toTopLevel = isTopLevelDestination(targetState.destination)
    return if (toTopLevel) {
        fadeIn(tween(180, easing = FastOutSlowInEasing))
    } else {
        slideInHorizontally(
            animationSpec = tween(220, easing = FastOutSlowInEasing),
            initialOffsetX = { fullWidth -> fullWidth / 6 }
        ) + fadeIn(tween(190))
    }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.somniaExitTransition(
    expressive: Boolean
): ExitTransition {
    if (!expressive) return fadeOut(tween(55))
    val toTopLevel = isTopLevelDestination(targetState.destination)
    return if (toTopLevel) {
        fadeOut(tween(140, easing = FastOutSlowInEasing))
    } else {
        slideOutHorizontally(
            animationSpec = tween(200, easing = FastOutSlowInEasing),
            targetOffsetX = { fullWidth -> -fullWidth / 10 }
        ) + fadeOut(tween(150))
    }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.somniaPopEnterTransition(
    expressive: Boolean
): EnterTransition {
    if (!expressive) return fadeIn(tween(65))
    val fromTopLevel = isTopLevelDestination(initialState.destination)
    val toTopLevel = isTopLevelDestination(targetState.destination)
    return if (fromTopLevel && toTopLevel) {
        fadeIn(tween(180, easing = FastOutSlowInEasing))
    } else {
        slideInHorizontally(
            animationSpec = tween(210, easing = FastOutSlowInEasing),
            initialOffsetX = { fullWidth -> -fullWidth / 10 }
        ) + fadeIn(tween(180))
    }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.somniaPopExitTransition(
    expressive: Boolean
): ExitTransition {
    if (!expressive) return fadeOut(tween(55))
    val fromTopLevel = isTopLevelDestination(initialState.destination)
    val toTopLevel = isTopLevelDestination(targetState.destination)
    return if (fromTopLevel && toTopLevel) {
        fadeOut(tween(140, easing = FastOutSlowInEasing))
    } else {
        slideOutHorizontally(
            animationSpec = tween(210, easing = FastOutSlowInEasing),
            targetOffsetX = { fullWidth -> fullWidth / 6 }
        ) + fadeOut(tween(160))
    }
}
