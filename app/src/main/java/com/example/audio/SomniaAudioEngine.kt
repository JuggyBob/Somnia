package com.example.audio

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AppLocaleManager
import com.example.data.BuiltInPresets
import com.example.data.LocalAudioBrowserRepository
import com.example.data.PersistedMixSnapshot
import com.example.data.PresetRepository
import com.example.data.SessionHistoryRepository
import com.example.data.SettingsRepository
import com.example.model.AmbientParameters
import com.example.model.AppSettings
import com.example.model.BinauralSettings
import com.example.model.FocusConfig
import com.example.model.FocusPhase
import com.example.model.FocusTimerState
import com.example.model.LocalAudioTrack
import com.example.model.MixPreset
import com.example.model.SessionInsightType
import com.example.model.SleepTimerState
import com.example.model.SoundLayer
import com.example.model.SoundType
import com.example.model.StageTransitionTarget
import com.example.model.StagedSleepConfig
import com.example.model.UiText
import com.example.model.defaultAmbientParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

class SomniaAudioEngine(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val presetRepository: PresetRepository,
    private val localAudioBrowserRepository: LocalAudioBrowserRepository,
    private val sessionHistoryRepository: SessionHistoryRepository? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _layers = MutableStateFlow<List<SoundLayer>>(emptyList())
    val layers: StateFlow<List<SoundLayer>> = _layers.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _activePresetId = MutableStateFlow<String?>(null)
    val activePresetId: StateFlow<String?> = _activePresetId.asStateFlow()

    private val _activePresetName = MutableStateFlow<String?>(null)
    val activePresetName: StateFlow<String?> = _activePresetName.asStateFlow()

    private val _isPresetModified = MutableStateFlow(false)
    val isPresetModified: StateFlow<Boolean> = _isPresetModified.asStateFlow()

    private val _events = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val events: SharedFlow<UiText> = _events.asSharedFlow()

    @Volatile
    private var currentSettings = AppSettings()

    @Volatile
    private var synthesizer = AmbientSynthesizer()

    @Volatile
    private var duckMultiplier = 1f

    @Volatile
    private var timerFadeMultiplier = 1f

    @Volatile
    private var playFadeMultiplier = 0f

    @Volatile
    private var gentleFadeMultiplier = 1f

    @Volatile
    private var crossfadeMultiplier = 1f

    @Volatile
    private var breathingEnvelope = 1f

    @Volatile
    private var playbackStartedAtMs: Long? = null

    private val synthRunning = AtomicBoolean(false)
    private var synthThread: Thread? = null
    private var audioTrack: AudioTrack? = null
    private var pauseReleaseJob: Job? = null
    private var gentleFadeJob: Job? = null
    private var crossfadeJob: Job? = null
    private var duckJob: Job? = null
    private var persistJob: Job? = null
    private var preBreakFocusMix: PersistedMixSnapshot? = null
    private var undoSurpriseSnapshot: Pair<PersistedMixSnapshot, Boolean>? = null
    private val initialRestoreJob: Job

    private val localAudioController = LocalAudioController(
        context = context,
        onLayerUnavailable = { layerId, reasonRes ->
            markLocalLayerUnavailable(layerId, reasonRes)
        }
    )

    private fun localizedContext(): Context =
        AppLocaleManager.localizedContext(context, currentSettings.appLanguage)

    private val sessionCoordinator: AudioSessionCoordinator = AudioSessionCoordinator(
        context = context,
        onFocusLostPause = { isTransient ->
            pause(abandonAudioFocus = !isTransient)
        },
        onFocusRegainedResume = {
            if (currentSettings.resumeAfterInterruption) {
                play()
            } else {
                sessionCoordinator.abandonFocusAndUnregisterNoisy()
            }
        },
        onDuckChanged = { ducked ->
            animateDuckTo(if (ducked) 0.35f else 1f)
        },
        onHeadphonesDisconnected = {
            if (currentSettings.pauseOnHeadphonesDisconnected && _isPlaying.value) {
                pause()
            }
        }
    )

    private val sleepTimerController = SleepTimerController(
        scope = scope,
        onFadeFactorChanged = { factor ->
            timerFadeMultiplier = factor
            syncLocalAudio()
        },
        onTimerFinished = {
            recordActiveSessionIfMeaningful(
                type = SessionInsightType.SLEEP,
                completedFully = true
            )
            pause(immediate = false)
        },
        onStageTransition = { config ->
            handleStagedSleepTransition(config)
        },
        nowMs = { SystemClock.elapsedRealtime() }
    )

    val timerState: StateFlow<SleepTimerState> = sleepTimerController.state

    private val focusTimerController = FocusTimerController(
        scope = scope,
        onPhaseTransition = { newPhase, config ->
            if (config.playTransitionChime) {
                playChimeCue(if (newPhase == FocusPhase.BREAK) 440.0 else 587.33)
            }
            scope.launch {
                when (newPhase) {
                    FocusPhase.BREAK -> {
                        val breakPresetId = config.breakPresetId
                        if (breakPresetId != null) {
                            if (config.focusPresetId == null && preBreakFocusMix == null) {
                                preBreakFocusMix = PersistedMixSnapshot(
                                    layers = _layers.value,
                                    activePresetId = _activePresetId.value,
                                    activePresetName = _activePresetName.value,
                                    isPresetModified = _isPresetModified.value
                                )
                            }
                            presetRepository.findPresetById(breakPresetId)?.let {
                                loadPreset(it, autoPlay = true)
                            }
                        } else if (config.pauseOnBreak) {
                            pause(immediate = false)
                        }
                    }
                    FocusPhase.FOCUS -> {
                        val focusPresetId = config.focusPresetId
                        if (focusPresetId != null) {
                            preBreakFocusMix = null
                            presetRepository.findPresetById(focusPresetId)?.let {
                                loadPreset(it, autoPlay = true)
                            }
                        } else {
                            val savedMix = preBreakFocusMix
                            preBreakFocusMix = null
                            if (savedMix != null) {
                                restoreMixSnapshot(savedMix, autoPlay = true)
                            } else if (!_isPlaying.value && _layers.value.isNotEmpty()) {
                                play()
                            }
                        }
                    }
                }
                startOrUpdateService()
                ExternalControlsUpdater.notifyAll(context)
            }
        },
        onSessionFinished = { config ->
            preBreakFocusMix = null
            recordActiveSessionIfMeaningful(
                type = SessionInsightType.FOCUS,
                completedFully = true
            )
            if (config.playTransitionChime) {
                playChimeCue(659.25)
            }
            pause(immediate = false)
            ExternalControlsUpdater.notifyAll(context)
        },
        nowMs = { SystemClock.elapsedRealtime() }
    )

    val focusState: StateFlow<FocusTimerState> = focusTimerController.state

    init {
        scope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                currentSettings = settings
                ExternalControlsUpdater.notifyAll(context)
            }
        }
        scope.launch {
            presetRepository.deletedPresetIds.collect { deletedId ->
                onPresetDeleted(deletedId)
            }
        }
        scope.launch {
            presetRepository.userPresetsFlow.collect { userPresets ->
                val activeId = _activePresetId.value ?: return@collect
                val isBuiltIn = BuiltInPresets.all.any { it.id == activeId }
                if (!isBuiltIn && userPresets.none { it.id == activeId }) {
                    clearActivePresetReference()
                }
            }
        }
        initialRestoreJob = scope.launch {
            val snapshot = settingsRepository.mixSnapshotFlow.first()
            if (snapshot.layers.isNotEmpty() && _layers.value.isEmpty()) {
                val validated = snapshot.layers.map { layer ->
                    if (layer.type == SoundType.LOCAL_AUDIO && layer.localTrack != null) {
                        val ok = localAudioBrowserRepository.isUriReadable(layer.localTrack.uriString)
                        if (ok) layer else layer.copy(
                            localTrack = layer.localTrack.copy(
                                isAccessible = false,
                                errorMessage = localizedContext().getString(R.string.local_audio_unavailable)
                            )
                        )
                    } else {
                        layer
                    }
                }
                val restoredPresetId = snapshot.activePresetId
                val presetStillExists = restoredPresetId != null && (
                    BuiltInPresets.all.any { it.id == restoredPresetId } ||
                        presetRepository.userPresetsFlow.first().any { it.id == restoredPresetId }
                    )

                _layers.value = validated
                if (presetStillExists) {
                    _activePresetId.value = snapshot.activePresetId
                    _activePresetName.value = snapshot.activePresetName
                    _isPresetModified.value = snapshot.isPresetModified
                } else {
                    _activePresetId.value = null
                    _activePresetName.value = null
                    _isPresetModified.value = false
                    if (restoredPresetId != null || snapshot.activePresetName != null) {
                        persistSnapshotNow()
                    }
                }
                ExternalControlsUpdater.notifyAll(context)
            }
        }
    }

    suspend fun awaitInitialRestore() {
        initialRestoreJob.join()
    }

    fun notifyExternalControlsChanged() {
        ExternalControlsUpdater.notifyAll(context)
    }

    fun togglePlayPause() {
        if (_isPlaying.value) pause() else play()
    }

    fun play(startDefaultTimerIfIdle: Boolean = true) {
        val currentLayers = _layers.value
        if (currentLayers.isEmpty()) return

        pauseReleaseJob?.cancel()
        pauseReleaseJob = null
        gentleFadeJob?.cancel()
        gentleFadeJob = null
        crossfadeJob?.cancel()
        crossfadeJob = null

        val granted = sessionCoordinator.requestFocusAndRegisterNoisy()
        if (!granted) {
            _events.tryEmit(UiText.Resource(R.string.mix_audio_focus_error))
            return
        }

        _isPlaying.value = true
        playFadeMultiplier = 1f
        timerFadeMultiplier = 1f
        gentleFadeMultiplier = 1f
        crossfadeMultiplier = 1f
        if (playbackStartedAtMs == null) {
            playbackStartedAtMs = System.currentTimeMillis()
        }

        if (startDefaultTimerIfIdle &&
            !sleepTimerController.state.value.isActive &&
            !focusTimerController.state.value.isActive &&
            currentSettings.defaultTimerMinutes > 0
        ) {
            sleepTimerController.start(
                minutes = currentSettings.defaultTimerMinutes,
                fadeDurationSeconds = currentSettings.fadeDurationSeconds
            )
        }

        ensureSynthThreadIfNeeded(currentLayers)
        syncLocalAudio()
        startOrUpdateService()
        ExternalControlsUpdater.notifyAll(context)
    }

    fun playWithGentleFadeIn(fadeInSeconds: Int = 30, presetId: String? = null) {
        scope.launch {
            startGentleFadeInSuspended(fadeInSeconds = fadeInSeconds, presetId = presetId)
        }
    }

    suspend fun startSunriseFadeInSuspended(fadeInSeconds: Int = 120, presetId: String? = null): Boolean {
        val started = startGentleFadeInSuspended(
            fadeInSeconds = fadeInSeconds,
            presetId = presetId,
            maxFadeSeconds = 300
        )
        return started
    }

    suspend fun startGentleFadeInSuspended(
        fadeInSeconds: Int = 30,
        presetId: String? = null,
        maxFadeSeconds: Int = 120
    ): Boolean {
        awaitInitialRestore()
        sleepTimerController.cancel()
        focusTimerController.cancel()
        preBreakFocusMix = null

        if (!presetId.isNullOrBlank()) {
            presetRepository.findPresetById(presetId)?.let {
                loadPreset(it, autoPlay = false, allowCrossfade = false)
            }
        }
        if (_layers.value.isEmpty()) {
            BuiltInPresets.all.firstOrNull()?.let {
                loadPreset(it, autoPlay = false, allowCrossfade = false)
            }
        }
        val currentLayers = _layers.value
        if (currentLayers.isEmpty()) return false

        pauseReleaseJob?.cancel()
        pauseReleaseJob = null
        gentleFadeJob?.cancel()
        crossfadeJob?.cancel()
        crossfadeJob = null
        crossfadeMultiplier = 1f

        val granted = sessionCoordinator.requestFocusAndRegisterNoisy()
        if (!granted) {
            _events.tryEmit(UiText.Resource(R.string.mix_audio_focus_error))
            return false
        }

        gentleFadeMultiplier = 0.02f
        _isPlaying.value = true
        playFadeMultiplier = 1f
        timerFadeMultiplier = 1f
        if (playbackStartedAtMs == null) {
            playbackStartedAtMs = System.currentTimeMillis()
        }

        ensureSynthThreadIfNeeded(currentLayers)
        syncLocalAudio()
        startOrUpdateService()
        ExternalControlsUpdater.notifyAll(context)

        val totalMs = fadeInSeconds.coerceIn(3, maxFadeSeconds) * 1000L
        val steps = (totalMs / 250L).toInt().coerceAtLeast(5)
        gentleFadeJob = scope.launch {
            for (step in 1..steps) {
                delay(250L)
                if (!_isPlaying.value) break
                val fraction = step.toFloat() / steps.toFloat()
                // Smooth ease-in curve
                gentleFadeMultiplier = (0.02f + 0.98f * fraction * fraction).coerceIn(0f, 1f)
                syncLocalAudio()
            }
            if (_isPlaying.value) {
                gentleFadeMultiplier = 1f
                syncLocalAudio()
            }
        }
        return true
    }

    fun pause(immediate: Boolean = false, abandonAudioFocus: Boolean = true) {
        if (abandonAudioFocus) {
            sessionCoordinator.abandonFocusAndUnregisterNoisy()
        }
        gentleFadeJob?.cancel()
        gentleFadeJob = null
        gentleFadeMultiplier = 1f
        crossfadeJob?.cancel()
        crossfadeJob = null
        crossfadeMultiplier = 1f

        recordActiveSessionIfMeaningful(
            type = if (focusTimerController.state.value.isActive) {
                SessionInsightType.FOCUS
            } else {
                SessionInsightType.SLEEP
            },
            completedFully = false
        )

        if (!_isPlaying.value && !synthRunning.get()) return
        _isPlaying.value = false
        playFadeMultiplier = 0f
        syncLocalAudio()
        startOrUpdateService()
        ExternalControlsUpdater.notifyAll(context)

        pauseReleaseJob?.cancel()
        pauseReleaseJob = scope.launch {
            if (!immediate) {
                val fadeMs = (currentSettings.fadeDurationSeconds.coerceIn(1, 5) * 140L).coerceIn(580L, 850L)
                delay(fadeMs)
            }
            if (!_isPlaying.value) {
                stopSynthThread()
            }
        }
    }

    fun stop() {
        pauseReleaseJob?.cancel()
        pauseReleaseJob = null
        gentleFadeJob?.cancel()
        gentleFadeJob = null
        gentleFadeMultiplier = 1f
        crossfadeJob?.cancel()
        crossfadeJob = null
        crossfadeMultiplier = 1f
        duckJob?.cancel()
        duckJob = null
        duckMultiplier = 1f
        recordActiveSessionIfMeaningful(
            type = if (focusTimerController.state.value.isActive) {
                SessionInsightType.FOCUS
            } else {
                SessionInsightType.SLEEP
            },
            completedFully = false
        )
        preBreakFocusMix = null
        undoSurpriseSnapshot = null
        _isPlaying.value = false
        playFadeMultiplier = 0f
        sleepTimerController.cancel()
        focusTimerController.cancel()
        timerFadeMultiplier = 1f
        sessionCoordinator.abandonFocusAndUnregisterNoisy()
        localAudioController.releaseAll()
        stopSynthThread()
        stopService()
        ExternalControlsUpdater.notifyAll(context)
    }

    fun stopFromNotification() = stop()

    fun triggerLayerPreview(layerId: String) {
        if (!_isPlaying.value) {
            play()
        }
        synthesizer.triggerLayerPreview(layerId)
    }

    fun playChimeCue(pitchHz: Double = 528.0) {
        if (synthRunning.get() && _isPlaying.value) {
            synthesizer.triggerChimeCue(pitchHz)
            return
        }
        scope.launch(Dispatchers.IO) {
            val chimeRate = synthesizer.sampleRate
            val pcm = AmbientSynthesizer.renderStandaloneChimePcm(
                pitchHz = pitchHz,
                sampleRate = chimeRate
            )
            val byteSize = pcm.size * 2
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(chimeRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.getOrNull() ?: return@launch

            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                delay(1250L)
            } catch (_: Exception) {
                // Ignore transient audio release issues
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }

    private fun cancelCrossfade() {
        if (crossfadeJob != null || crossfadeMultiplier != 1f) {
            crossfadeJob?.cancel()
            crossfadeJob = null
            crossfadeMultiplier = 1f
            syncLocalAudio()
        }
    }

    fun addGeneratedSound(type: SoundType): SoundLayer {
        val existing = _layers.value.firstOrNull { it.type == type }
        if (existing != null && type != SoundType.LOCAL_AUDIO) {
            return existing
        }
        cancelCrossfade()
        val newLayer = SoundLayer(
            id = UUID.randomUUID().toString(),
            type = type,
            name = type.defaultName,
            volume = if (type == SoundType.BINAURAL_BEATS) 0.40f else 0.65f,
            ambient = defaultAmbientParameters(type),
            binaural = BinauralSettings()
        )
        updateLayers(_layers.value + newLayer, markPresetModified = true)
        return newLayer
    }

    fun addOrReplaceLocalAudio(track: LocalAudioTrack, replaceLayerId: String? = null): SoundLayer {
        cancelCrossfade()
        val current = _layers.value.toMutableList()
        if (replaceLayerId != null) {
            val idx = current.indexOfFirst { it.id == replaceLayerId }
            if (idx >= 0) {
                val updated = current[idx].copy(
                    name = track.displayName.substringBeforeLast('.').ifBlank { track.displayName },
                    localTrack = track.copy(isAccessible = true, errorMessage = null)
                )
                current[idx] = updated
                updateLayers(current, markPresetModified = true)
                return updated
            }
        }
        val newLayer = SoundLayer(
            id = UUID.randomUUID().toString(),
            type = SoundType.LOCAL_AUDIO,
            name = track.displayName.substringBeforeLast('.').ifBlank { track.displayName },
            volume = 0.65f,
            localTrack = track.copy(isAccessible = true, errorMessage = null)
        )
        updateLayers(current + newLayer, markPresetModified = true)
        return newLayer
    }

    fun setLayerVolume(layerId: String, volume: Float) {
        cancelCrossfade()
        val clamped = volume.coerceIn(0f, 1f)
        updateLayers(
            _layers.value.map { if (it.id == layerId) it.copy(volume = clamped) else it },
            markPresetModified = true
        )
    }

    fun setLayerPan(layerId: String, pan: Float) {
        cancelCrossfade()
        val clamped = pan.coerceIn(-1f, 1f).let { if (abs(it) < 0.035f) 0f else it }
        updateLayers(
            _layers.value.map { if (it.id == layerId) it.copy(pan = clamped) else it },
            markPresetModified = true
        )
    }

    fun setLayerBreathSync(layerId: String, enabled: Boolean) {
        cancelCrossfade()
        updateLayers(
            _layers.value.map { if (it.id == layerId) it.copy(breathSync = enabled) else it },
            markPresetModified = true
        )
    }

    fun setBreathingEnvelope(gain: Float) {
        val clamped = gain.coerceIn(0.25f, 1.10f)
        if (abs(clamped - breathingEnvelope) > 0.005f) {
            breathingEnvelope = clamped
            if (_isPlaying.value && _layers.value.any { it.breathSync && it.type == SoundType.LOCAL_AUDIO }) {
                syncLocalAudio()
            }
        }
    }

    fun resetBreathingEnvelope() {
        if (abs(breathingEnvelope - 1f) > 0.002f) {
            breathingEnvelope = 1f
            if (_isPlaying.value && _layers.value.any { it.breathSync && it.type == SoundType.LOCAL_AUDIO }) {
                syncLocalAudio()
            }
        }
    }

    fun toggleLayerMute(layerId: String) {
        cancelCrossfade()
        updateLayers(
            _layers.value.map { if (it.id == layerId) it.copy(isMuted = !it.isMuted) else it },
            markPresetModified = true
        )
    }

    fun updateBinauralSettings(layerId: String, settings: BinauralSettings) {
        cancelCrossfade()
        val clamped = settings.clamped()
        updateLayers(
            _layers.value.map { if (it.id == layerId) it.copy(binaural = clamped) else it },
            markPresetModified = true
        )
    }

    fun updateAmbientParameters(layerId: String, params: AmbientParameters) {
        cancelCrossfade()
        val clamped = AmbientParameters(
            primary = params.primary.coerceIn(0f, 1f),
            secondary = params.secondary.coerceIn(0f, 1f)
        )
        updateLayers(
            _layers.value.map { if (it.id == layerId) it.copy(ambient = clamped) else it },
            markPresetModified = true
        )
    }

    fun removeLayer(layerId: String) {
        cancelCrossfade()
        val updated = _layers.value.filterNot { it.id == layerId }
        updateLayers(updated, markPresetModified = true)
        if (updated.isEmpty()) {
            stopFromNotification()
            _activePresetId.value = null
            _activePresetName.value = null
            _isPresetModified.value = false
            schedulePersistSnapshot()
        }
    }

    fun clearAllLayers() {
        cancelCrossfade()
        _layers.value = emptyList()
        _activePresetId.value = null
        _activePresetName.value = null
        _isPresetModified.value = false
        stopFromNotification()
        schedulePersistSnapshot()
    }

    fun loadPreset(
        preset: MixPreset,
        autoPlay: Boolean = true,
        allowCrossfade: Boolean = true,
        startDefaultTimerIfIdle: Boolean = true
    ): Boolean {
        var hadMissingLocal = false
        val preparedLayers = preset.layers.map { spec ->
            val freshId = UUID.randomUUID().toString()
            if (spec.type == SoundType.LOCAL_AUDIO && spec.localTrack != null) {
                val readable = localAudioBrowserRepository.isUriReadable(spec.localTrack.uriString)
                if (!readable) {
                    hadMissingLocal = true
                    spec.copy(
                        id = freshId,
                        localTrack = spec.localTrack.copy(
                            isAccessible = false,
                            errorMessage = localizedContext().getString(R.string.local_audio_unavailable)
                        )
                    )
                } else {
                    spec.copy(
                        id = freshId,
                        localTrack = spec.localTrack.copy(isAccessible = true, errorMessage = null)
                    )
                }
            } else {
                spec.copy(id = freshId)
            }
        }

        val shouldCrossfade = allowCrossfade &&
            _isPlaying.value &&
            currentSettings.smoothCrossfadeEnabled &&
            _layers.value.isNotEmpty() &&
            preparedLayers.isNotEmpty()

        if (shouldCrossfade) {
            crossfadeToLayers(
                newLayers = preparedLayers,
                presetId = preset.id,
                presetName = preset.name,
                markPresetModified = false
            )
        } else {
            crossfadeJob?.cancel()
            crossfadeJob = null
            crossfadeMultiplier = 1f
            _activePresetId.value = preset.id
            _activePresetName.value = preset.name
            _isPresetModified.value = false
            updateLayers(preparedLayers, markPresetModified = false)

            if (autoPlay && preparedLayers.isNotEmpty() && !_isPlaying.value) {
                play(startDefaultTimerIfIdle = startDefaultTimerIfIdle)
            } else {
                startOrUpdateService()
            }
        }
        return !hadMissingLocal
    }

    fun markSavedAsPreset(preset: MixPreset) {
        _activePresetId.value = preset.id
        _activePresetName.value = preset.name
        _isPresetModified.value = false
        schedulePersistSnapshot()
        startOrUpdateService()
        ExternalControlsUpdater.notifyAll(context)
    }

    /**
     * Builds a curated 2- to 3-layer surprise soundscape and starts playback.
     * Returns true if a non-empty previous mix was replaced (enabling Undo).
     */
    fun generateSurpriseMix(): Boolean {
        cancelCrossfade()
        val previousLayers = _layers.value
        val hadPrevious = previousLayers.isNotEmpty()
        undoSurpriseSnapshot = if (hadPrevious) {
            PersistedMixSnapshot(
                layers = previousLayers,
                activePresetId = _activePresetId.value,
                activePresetName = _activePresetName.value,
                isPresetModified = _isPresetModified.value
            ) to _isPlaying.value
        } else {
            null
        }

        val generated = SurpriseMixGenerator.generate(
            avoidSameTypes = previousLayers.map { it.type }.toSet()
        )
        _activePresetId.value = null
        _activePresetName.value = null
        _isPresetModified.value = false
        updateLayers(generated, markPresetModified = false)
        play()
        return hadPrevious
    }

    fun undoSurpriseMix() {
        val (snapshot, wasPlaying) = undoSurpriseSnapshot ?: return
        undoSurpriseSnapshot = null
        restoreMixSnapshot(snapshot, autoPlay = wasPlaying)
        if (!wasPlaying) {
            pause(immediate = false)
        }
    }

    private fun restoreMixSnapshot(snapshot: PersistedMixSnapshot, autoPlay: Boolean) {
        cancelCrossfade()
        val restoredLayers = snapshot.layers.map { spec ->
            if (spec.type == SoundType.LOCAL_AUDIO && spec.localTrack != null) {
                val readable = localAudioBrowserRepository.isUriReadable(spec.localTrack.uriString)
                if (!readable) {
                    spec.copy(
                        localTrack = spec.localTrack.copy(
                            isAccessible = false,
                            errorMessage = localizedContext().getString(R.string.local_audio_unavailable)
                        )
                    )
                } else {
                    spec.copy(localTrack = spec.localTrack.copy(isAccessible = true, errorMessage = null))
                }
            } else {
                spec
            }
        }
        _activePresetId.value = snapshot.activePresetId
        _activePresetName.value = snapshot.activePresetName
        _isPresetModified.value = snapshot.isPresetModified
        updateLayers(restoredLayers, markPresetModified = false)
        if (autoPlay && restoredLayers.isNotEmpty()) {
            play()
        } else {
            startOrUpdateService()
        }
    }

    fun onPresetDeleted(deletedPresetId: String) {
        if (_activePresetId.value == deletedPresetId) {
            clearActivePresetReference()
        }
    }

    private fun clearActivePresetReference() {
        val hadReference = _activePresetId.value != null ||
            _activePresetName.value != null ||
            _isPresetModified.value
        if (!hadReference) return
        _activePresetId.value = null
        _activePresetName.value = null
        _isPresetModified.value = false
        persistJob?.cancel()
        scope.launch {
            persistSnapshotNow()
        }
        startOrUpdateService()
    }

    fun startSleepTimer(minutes: Int) {
        focusTimerController.cancel()
        sleepTimerController.start(minutes, currentSettings.fadeDurationSeconds)
        startOrUpdateService()
        ExternalControlsUpdater.notifyAll(context)
    }

    fun startStagedSleepSchedule(config: StagedSleepConfig, stage2Label: String? = null) {
        focusTimerController.cancel()
        sleepTimerController.startStaged(config, currentSettings.fadeDurationSeconds, stage2Label)
        if (!_isPlaying.value && _layers.value.isNotEmpty()) {
            play()
        } else {
            startOrUpdateService()
            ExternalControlsUpdater.notifyAll(context)
        }
    }

    fun cancelSleepTimer() {
        sleepTimerController.cancel()
        startOrUpdateService()
        ExternalControlsUpdater.notifyAll(context)
    }

    private fun handleStagedSleepTransition(config: StagedSleepConfig) {
        scope.launch {
            when (config.targetType) {
                StageTransitionTarget.PRESET -> {
                    val targetId = config.stage2PresetId
                    if (!targetId.isNullOrBlank()) {
                        presetRepository.findPresetById(targetId)?.let { preset ->
                            loadPreset(preset, autoPlay = true, startDefaultTimerIfIdle = false)
                        }
                    }
                }
                StageTransitionTarget.BINAURAL_SHIFT -> {
                    cancelCrossfade()
                    val targetBinaural = BinauralSettings(
                        leftHz = config.stage2BinauralLeftHz,
                        rightHz = config.stage2BinauralRightHz
                    ).clamped()
                    val current = _layers.value
                    val hasBinaural = current.any { it.type == SoundType.BINAURAL_BEATS }
                    val updated = if (hasBinaural) {
                        current.map { layer ->
                            if (layer.type == SoundType.BINAURAL_BEATS) {
                                layer.copy(binaural = targetBinaural, isMuted = false)
                            } else {
                                layer
                            }
                        }
                    } else {
                        current + SoundLayer(
                            id = UUID.randomUUID().toString(),
                            type = SoundType.BINAURAL_BEATS,
                            name = SoundType.BINAURAL_BEATS.defaultName,
                            volume = 0.38f,
                            binaural = targetBinaural
                        )
                    }
                    updateLayers(updated, markPresetModified = true)
                    if (!_isPlaying.value && updated.isNotEmpty()) {
                        play(startDefaultTimerIfIdle = false)
                    }
                }
            }
            startOrUpdateService()
            ExternalControlsUpdater.notifyAll(context)
        }
    }

    fun startFocusTimer(config: FocusConfig) {
        sleepTimerController.cancel()
        preBreakFocusMix = null
        scope.launch {
            awaitInitialRestore()
            if (config.focusPresetId != null) {
                presetRepository.findPresetById(config.focusPresetId)?.let {
                    loadPreset(it, autoPlay = false)
                }
            } else if (_layers.value.isEmpty()) {
                BuiltInPresets.all.firstOrNull { it.id == "builtin_quiet_focus" }?.let {
                    loadPreset(it, autoPlay = false)
                }
            }
            focusTimerController.start(config)
            if (!_isPlaying.value && _layers.value.isNotEmpty()) {
                play()
            } else {
                startOrUpdateService()
                ExternalControlsUpdater.notifyAll(context)
            }
        }
    }

    fun cancelFocusTimer() {
        preBreakFocusMix = null
        focusTimerController.cancel()
        startOrUpdateService()
        ExternalControlsUpdater.notifyAll(context)
    }

    private fun crossfadeToLayers(
        newLayers: List<SoundLayer>,
        presetId: String?,
        presetName: String?,
        markPresetModified: Boolean
    ) {
        crossfadeJob?.cancel()
        val halfMs = ((currentSettings.crossfadeSeconds.coerceIn(1, 5) * 1000L) / 2L).coerceIn(350L, 2000L)
        val steps = (halfMs / 40L).toInt().coerceAtLeast(6)
        crossfadeJob = scope.launch {
            val startGain = crossfadeMultiplier.coerceIn(0.15f, 1f)
            for (s in 1..steps) {
                if (!_isPlaying.value) {
                    crossfadeMultiplier = 1f
                    break
                }
                val t = s.toFloat() / steps.toFloat()
                crossfadeMultiplier = (startGain * (1f - t * 0.85f)).coerceIn(0.15f, 1f)
                syncLocalAudio()
                delay(40L)
            }
            _activePresetId.value = presetId
            _activePresetName.value = presetName
            _isPresetModified.value = markPresetModified
            updateLayers(newLayers, markPresetModified = markPresetModified)

            for (s in 1..steps) {
                if (!_isPlaying.value) {
                    crossfadeMultiplier = 1f
                    break
                }
                val t = s.toFloat() / steps.toFloat()
                crossfadeMultiplier = (0.15f + 0.85f * t).coerceIn(0.15f, 1f)
                syncLocalAudio()
                delay(40L)
            }
            crossfadeMultiplier = 1f
            syncLocalAudio()
        }
    }

    private fun animateDuckTo(target: Float) {
        duckJob?.cancel()
        val clampedTarget = target.coerceIn(0.1f, 1f)
        duckJob = scope.launch {
            val start = duckMultiplier
            if (abs(start - clampedTarget) < 0.01f) {
                duckMultiplier = clampedTarget
                syncLocalAudio()
                return@launch
            }
            val steps = 16
            for (s in 1..steps) {
                val frac = s.toFloat() / steps.toFloat()
                duckMultiplier = start + (clampedTarget - start) * frac
                syncLocalAudio()
                delay(28L)
            }
            duckMultiplier = clampedTarget
            syncLocalAudio()
        }
    }

    private fun recordActiveSessionIfMeaningful(type: SessionInsightType, completedFully: Boolean) {
        val repo = sessionHistoryRepository ?: return
        val startedAt = playbackStartedAtMs ?: return
        playbackStartedAtMs = null
        val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
        val durationMin = (elapsedMs / 60_000L).toInt()
        val minRequired = if (completedFully) 1 else 2
        if (durationMin < minRequired) return

        val localized = localizedContext()
        val currentLayers = _layers.value
        val mixLabel = PlaybackLabelFormatter.buildLocalizedPlaybackTitle(
            context = localized,
            presetId = _activePresetId.value,
            presetName = _activePresetName.value,
            isPresetModified = _isPresetModified.value,
            layers = currentLayers,
            fallbackAppName = localized.getString(R.string.app_name)
        )
        scope.launch {
            repo.recordSession(
                type = type,
                startedAtEpochMs = startedAt,
                durationMinutes = durationMin,
                mixLabel = mixLabel,
                completedFully = completedFully
            )
        }
    }

    private fun markLocalLayerUnavailable(layerId: String, @StringRes reasonRes: Int) {
        val localizedReason = localizedContext().getString(reasonRes)
        val updated = _layers.value.map { layer ->
            if (layer.id == layerId && layer.localTrack != null) {
                layer.copy(
                    localTrack = layer.localTrack.copy(
                        isAccessible = false,
                        errorMessage = localizedReason
                    )
                )
            } else {
                layer
            }
        }
        _layers.value = updated
        _events.tryEmit(UiText.Resource(reasonRes))
        schedulePersistSnapshot()
    }

    private fun updateLayers(newLayers: List<SoundLayer>, markPresetModified: Boolean) {
        _layers.value = newLayers
        if (markPresetModified && _activePresetId.value != null) {
            _isPresetModified.value = true
        }
        if (_isPlaying.value) {
            ensureSynthThreadIfNeeded(newLayers)
        }
        syncLocalAudio()
        if (_isPlaying.value) {
            startOrUpdateService()
        }
        ExternalControlsUpdater.notifyAll(context)
        schedulePersistSnapshot()
    }

    private fun syncLocalAudio() {
        val effectiveMaster = (
            playFadeMultiplier *
                duckMultiplier *
                timerFadeMultiplier *
                gentleFadeMultiplier *
                crossfadeMultiplier
            ).coerceIn(0f, 1f)
        localAudioController.sync(
            layers = _layers.value,
            isPlaying = _isPlaying.value,
            masterGain = effectiveMaster,
            breathingEnvelope = breathingEnvelope
        )
    }

    private fun ensureSynthThreadIfNeeded(currentLayers: List<SoundLayer>) {
        val needsSynth = currentLayers.any { it.type != SoundType.LOCAL_AUDIO }
        if (!needsSynth) {
            if (!_isPlaying.value) stopSynthThread()
            return
        }
        if (synthRunning.get()) return

        synthRunning.set(true)
        synthThread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            var sampleRate = AmbientSynthesizer.SAMPLE_RATE
            var minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBufBytes <= 0) {
                sampleRate = 44100
                minBufBytes = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
            }
            minBufBytes = minBufBytes.coerceAtLeast(8192)

            if (synthesizer.sampleRate != sampleRate) {
                synthesizer = AmbientSynthesizer(sampleRate = sampleRate)
            }

            // ~341ms blocks inside a ~2.4s deep ring buffer halve wakeups and JNI writes (~2.9/s vs ~5.9/s)
            // for overnight battery efficiency while keeping ample cushion against screen-off throttling.
            val framesPerBlock = 8192
            val blockBytes = framesPerBlock * 2 * 2
            val targetBufferFrames = ((sampleRate * 2.4).toInt() + framesPerBlock - 1) / framesPerBlock * framesPerBlock
            val desiredBufferBytes = (targetBufferFrames * 4)
                .coerceAtLeast(minBufBytes * 4)
                .coerceAtLeast(blockBytes * 4)
                .coerceAtMost(512 * 1024)

            fun buildTrack(bytes: Int, preferPowerSaving: Boolean): AudioTrack {
                val builder = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(bytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    builder.setPerformanceMode(
                        if (preferPowerSaving) AudioTrack.PERFORMANCE_MODE_POWER_SAVING
                        else AudioTrack.PERFORMANCE_MODE_NONE
                    )
                }
                return builder.build()
            }

            var track = try {
                try {
                    buildTrack(desiredBufferBytes, preferPowerSaving = true)
                } catch (_: Exception) {
                    buildTrack((minBufBytes * 4).coerceAtLeast(blockBytes * 3), preferPowerSaving = false)
                }
            } catch (_: Exception) {
                synthRunning.set(false)
                _events.tryEmit(UiText.Resource(R.string.mix_audio_init_error))
                return@Thread
            }

            // Some OEM deep-buffer routes ignore large buffer sizes and return a tiny buffer that starves when screen turns off.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && track.bufferSizeInFrames < framesPerBlock * 3) {
                runCatching {
                    val fallback = buildTrack(desiredBufferBytes, preferPowerSaving = false)
                    if (fallback.bufferSizeInFrames > track.bufferSizeInFrames) {
                        track.release()
                        track = fallback
                    } else {
                        fallback.release()
                    }
                }
            }

            // Hold a dedicated non-reference-counted partial wake lock directly inside the synth thread
            // so audio synthesis never stalls during the gap before the foreground service acquires its lock.
            val synthWakeLock = runCatching {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
                pm?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "Somnia:SynthWakeLock")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }.getOrNull()

            audioTrack = track
            val pcmBuffer = ShortArray(framesPerBlock * 2)
            val dtScale = DspMath.BASE_RATE / sampleRate.toDouble()
            var lastFadeDuration = -1
            var cachedFadeCoeff = 0.0014f

            try {
                synthesizer.reset()
                track.play()
                while (synthRunning.get()) {
                    val settings = currentSettings
                    val layersSnapshot = _layers.value
                    val targetMaster = (
                        playFadeMultiplier *
                            duckMultiplier *
                            timerFadeMultiplier *
                            gentleFadeMultiplier *
                            crossfadeMultiplier
                        ).coerceIn(0f, 1f)
                    if (settings.fadeDurationSeconds != lastFadeDuration) {
                        lastFadeDuration = settings.fadeDurationSeconds
                        val baseFadeCoeff = when {
                            lastFadeDuration <= 2 -> 0.0028f
                            lastFadeDuration <= 5 -> 0.0014f
                            else -> 0.0007f
                        }
                        cachedFadeCoeff = DspMath.scaleAlpha(baseFadeCoeff, sampleRate, dtScale).coerceIn(0.0001f, 0.08f)
                    }
                    synthesizer.renderFrames(
                        outBuffer = pcmBuffer,
                        frameCount = framesPerBlock,
                        layers = layersSnapshot,
                        targetMasterGain = targetMaster,
                        fadeCoeff = cachedFadeCoeff,
                        masterWarmth = settings.masterWarmth,
                        organicDrift = settings.organicDrift,
                        breathingEnvelope = breathingEnvelope
                    )
                    var offset = 0
                    val total = pcmBuffer.size
                    while (offset < total && synthRunning.get()) {
                        val written = track.write(pcmBuffer, offset, total - offset, AudioTrack.WRITE_BLOCKING)
                        if (written < 0) {
                            offset = -1
                            break
                        }
                        if (written == 0) {
                            Thread.sleep(4)
                        } else {
                            offset += written
                        }
                    }
                    if (offset < 0) break
                }
            } catch (_: Exception) {
                // Exit cleanly on teardown
            } finally {
                runCatching { track.pause() }
                runCatching { track.flush() }
                runCatching { track.release() }
                if (audioTrack === track) {
                    audioTrack = null
                }
                runCatching {
                    if (synthWakeLock?.isHeld == true) synthWakeLock.release()
                }
            }
        }, "SomniaSynthThread").apply { start() }
    }

    private fun stopSynthThread() {
        synthRunning.set(false)
        val thread = synthThread
        synthThread = null
        if (thread != null && thread !== Thread.currentThread()) {
            runCatching { thread.join(450) }
        }
    }

    private fun startOrUpdateService() {
        val shouldRunForeground = (_isPlaying.value && _layers.value.isNotEmpty()) ||
            focusTimerController.state.value.isActive
        if (!shouldRunForeground && !SomniaPlaybackService.isRunning) return
        val intent = Intent(context, SomniaPlaybackService::class.java).apply {
            action = SomniaPlaybackService.ACTION_SYNC
        }
        try {
            if (shouldRunForeground) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        } catch (_: Exception) {
            // Service might not be running yet when paused from background; safe to ignore.
        }
    }

    private fun stopService() {
        runCatching {
            context.stopService(Intent(context, SomniaPlaybackService::class.java))
        }
    }

    private fun schedulePersistSnapshot() {
        persistJob?.cancel()
        persistJob = scope.launch {
            delay(250L)
            persistSnapshotNow()
        }
    }

    private suspend fun persistSnapshotNow() {
        settingsRepository.saveMixSnapshot(
            PersistedMixSnapshot(
                layers = _layers.value,
                activePresetId = _activePresetId.value,
                activePresetName = _activePresetName.value,
                isPresetModified = _isPresetModified.value
            )
        )
    }

    fun release() {
        preBreakFocusMix = null
        sleepTimerController.cancel()
        focusTimerController.cancel()
        pause(immediate = true)
        localAudioController.releaseAll()
    }
}
