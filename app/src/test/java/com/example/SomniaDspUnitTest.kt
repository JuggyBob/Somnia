package com.example

import android.media.AudioManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import com.example.audio.AmbientSynthesizer
import com.example.audio.AudioFocusTracker
import com.example.audio.BedtimeScheduler
import com.example.audio.FocusTimerController
import com.example.audio.PlaybackLabelFormatter
import com.example.audio.SleepTimerController
import com.example.audio.SurpriseMixGenerator
import com.example.audio.computeEffectiveLocalVolume
import com.example.audio.computeStereoVolumes
import com.example.data.AppUpdateRepository
import com.example.data.AppVersionComparator
import com.example.data.BuiltInPresets
import com.example.data.InsightsCalculator
import com.example.data.PresetShareCodec
import com.example.data.UpdateCheckResult
import com.example.model.AmbientParameters
import com.example.model.AppFont
import com.example.model.AppLanguage
import com.example.model.AppSettings
import com.example.model.BinauralPreset
import com.example.model.BinauralSettings
import com.example.model.BuiltInBinauralPresets
import com.example.model.FocusConfig
import com.example.model.FocusPhase
import com.example.model.LocalAudioTrack
import com.example.model.MixPreset
import com.example.model.PresetTag
import com.example.model.SessionInsightItem
import com.example.model.SessionInsightType
import com.example.model.SleepStage
import com.example.model.SoundCategory
import com.example.model.SoundLayer
import com.example.model.SoundType
import com.example.model.StageTransitionTarget
import com.example.model.StagedSleepConfig
import com.example.ui.components.formatReleaseNotesAnnotatedString
import com.example.ui.components.paginateBinauralPresets
import com.example.ui.components.parseHzInput
import com.example.ui.settings.SupportLinks
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class SomniaDspUnitTest {

    @Test
    fun `synthesizer renders non-clipping stereo audio across all generated types`() {
        val synth = AmbientSynthesizer()
        val generatedTypes = SoundType.entries.filter { it != SoundType.LOCAL_AUDIO }
        val layers = generatedTypes.mapIndexed { idx, type ->
            SoundLayer(
                id = "layer_$idx",
                type = type,
                volume = 1f,
                binaural = BinauralSettings(leftHz = 180f, rightHz = 210f)
            )
        }
        val buffer = ShortArray(2048 * 2)
        repeat(4) {
            synth.renderFrames(buffer, 2048, layers, targetMasterGain = 1f, fadeCoeff = 0.02f)
        }

        var maxAbs = 0
        var sumAbs = 0L
        for (sample in buffer) {
            val a = abs(sample.toInt())
            if (a > maxAbs) maxAbs = a
            sumAbs += a
        }
        assertTrue("Expected audible PCM output", sumAbs > 0L)
        assertTrue("Expected soft-limiter to prevent clipping", maxAbs <= 32767)
    }

    @Test
    fun `every generated sound type produces audible output independently`() {
        val generatedTypes = SoundType.entries.filter { it != SoundType.LOCAL_AUDIO }
        for (type in generatedTypes) {
            val synth = AmbientSynthesizer()
            val layers = listOf(
                SoundLayer(
                    id = type.name,
                    type = type,
                    volume = 0.8f,
                    ambient = AmbientParameters(primary = 0.7f, secondary = 0.6f)
                )
            )
            val buffer = ShortArray(2048 * 2)
            repeat(3) {
                synth.renderFrames(buffer, 2048, layers, targetMasterGain = 1f, fadeCoeff = 0.05f)
            }
            val sumAbs = buffer.sumOf { abs(it.toInt()).toLong() }
            assertTrue("Expected audible output for $type", sumAbs > 0L)
        }
    }

    @Test
    fun `distant thunder renders smoothly even when thunder events are disabled`() {
        val synth = AmbientSynthesizer()
        val layers = listOf(
            SoundLayer(
                id = "thunder_off",
                type = SoundType.DISTANT_THUNDER,
                volume = 0.7f,
                ambient = AmbientParameters(primary = 0.5f, secondary = 0f)
            )
        )
        val buffer = ShortArray(2048 * 2)
        repeat(3) {
            synth.renderFrames(buffer, 2048, layers, targetMasterGain = 1f, fadeCoeff = 0.05f)
        }
        val sumAbs = buffer.sumOf { abs(it.toInt()).toLong() }
        assertTrue("Expected rain bed output when thunder events disabled", sumAbs > 0L)
    }

    @Test
    fun `binaural beats generate distinct left and right stereo channels`() {
        val synth = AmbientSynthesizer()
        val layers = listOf(
            SoundLayer(
                id = "bin",
                type = SoundType.BINAURAL_BEATS,
                volume = 1f,
                binaural = BinauralSettings(leftHz = 150f, rightHz = 300f)
            )
        )
        val buffer = ShortArray(1024 * 2)
        synth.renderFrames(buffer, 1024, layers, targetMasterGain = 1f, fadeCoeff = 0.05f)

        var diffCount = 0
        for (i in 0 until 1024) {
            if (buffer[i * 2] != buffer[i * 2 + 1]) diffCount++
        }
        assertTrue("Expected distinct L and R binaural waveforms", diffCount > 500)
    }

    @Test
    fun `sound categories contain expected sound counts across all categories`() {
        val noises = SoundType.entries.filter { it.category == SoundCategory.NOISE }
        val natures = SoundType.entries.filter { it.category == SoundCategory.NATURE }
        val cozyTravel = SoundType.entries.filter { it.category == SoundCategory.COZY_AND_TRAVEL }
        val meditative = SoundType.entries.filter { it.category == SoundCategory.MEDITATIVE }
        val tones = SoundType.entries.filter { it.category == SoundCategory.TONE }
        val locals = SoundType.entries.filter { it.category == SoundCategory.LOCAL }

        assertEquals(12, noises.size)
        assertEquals(31, natures.size)
        assertEquals(23, cozyTravel.size)
        assertEquals(14, meditative.size)
        assertEquals(1, tones.size)
        assertEquals(1, locals.size)
        assertEquals(82, SoundType.entries.size)
    }

    @Test
    fun `all 30 new sleep sounds render finite audible stereo across 24kHz and 44_1kHz`() {
        val newTypes = listOf(
            SoundType.PULSED_PINK_NOISE,
            SoundType.DEEP_BROWN_RUMBLE,
            SoundType.SOFT_VELVET_NOISE,
            SoundType.WARM_AMBER_NOISE,
            SoundType.SLEEP_FAN_NOISE,
            SoundType.RAIN_ON_LEAVES,
            SoundType.RAIN_ON_WINDOW,
            SoundType.MISTY_WATERFALL,
            SoundType.GLACIER_STREAM,
            SoundType.GENTLE_SURF,
            SoundType.NIGHT_FOREST,
            SoundType.DESERT_WIND,
            SoundType.CEDAR_GROVE,
            SoundType.EVENING_MEADOW,
            SoundType.SNOWFALL_NIGHT,
            SoundType.WOMB_AMBIENCE,
            SoundType.BOX_FAN,
            SoundType.AIR_PURIFIER,
            SoundType.SOFT_HUMIDIFIER,
            SoundType.LIBRARY_QUIET,
            SoundType.SLEEPER_TRAIN,
            SoundType.DISTANT_HARBOR,
            SoundType.DELTA_ISOCHRONIC,
            SoundType.THETA_ISOCHRONIC,
            SoundType.SCHUMANN_RESONANCE,
            SoundType.BREATH_WAVE_PACER,
            SoundType.CELLO_DRONE,
            SoundType.TANPURA_DRONE,
            SoundType.LOW_OM_HUM,
            SoundType.SOLFEGGIO_DRIFT
        )
        assertEquals(30, newTypes.size)
        for (sr in listOf(24000, 44100)) {
            val frames = sr / 10 // 100ms
            val buffer = ShortArray(frames * 2)
            for (type in newTypes) {
                val synth = AmbientSynthesizer(sampleRate = sr)
                val layer = SoundLayer(
                    id = "${type.name}_$sr",
                    type = type,
                    volume = 0.85f,
                    ambient = AmbientParameters(primary = 0.7f, secondary = 0.65f)
                )
                var sumAbs = 0L
                var maxAbs = 0
                repeat(8) {
                    synth.renderFrames(buffer, frames, listOf(layer), targetMasterGain = 1f, fadeCoeff = 0.05f)
                    for (s in buffer) {
                        val a = abs(s.toInt())
                        if (a > maxAbs) maxAbs = a
                        sumAbs += a
                    }
                }
                assertTrue("Expected audible output for $type at $sr Hz", sumAbs > 0L)
                assertTrue("Expected non-clipping bounded output for $type at $sr Hz", maxAbs in 50..32767)
            }
        }
    }

    @Test
    fun `qr payload encodes compactly and safely rejects invalid or oversized payloads`() {
        val preset = BuiltInPresets.all.first()
        val qrPayload = PresetShareCodec.encodeQrPayload(listOf(preset))
        assertTrue("Expected somnia://p1/ prefix", qrPayload != null && qrPayload.startsWith(PresetShareCodec.QR_PREFIX))
        val legacyJson = PresetShareCodec.encodeBackup(listOf(preset))
        assertTrue("Compact QR payload should be shorter than pretty JSON", qrPayload!!.length < legacyJson.length)

        val decoded = PresetShareCodec.decodeBackup(qrPayload)
        assertTrue("QR payload must decode cleanly", decoded.isSuccess)
        assertEquals(preset.name, decoded.getOrThrow().mixPresets.first().name)
        assertEquals(
            preset.layers.filter { it.type != SoundType.LOCAL_AUDIO }.map { it.type.name },
            decoded.getOrThrow().mixPresets.first().layers.map { it.type }
        )

        // Malformed / wrong prefix / invalid base64 / oversized payload rejected cleanly
        assertTrue(PresetShareCodec.decodeQrPayload("https://example.com").isFailure)
        assertTrue(PresetShareCodec.decodeQrPayload("${PresetShareCodec.QR_PREFIX}!!!invalid!!!").isFailure)
        assertTrue(PresetShareCodec.decodeQrPayload("${PresetShareCodec.QR_PREFIX}${"A".repeat(10_000)}").isFailure)
    }

    @Test
    fun `widget pagination slices and wraps cleanly across unlimited presets`() {
        val items = (1..14).map { "Preset $it" }
        val page0 = com.example.system.SomniaWidgetRenderer.computePageSlice(items, requestedPage = 0, pageSize = 6)
        assertEquals(0, page0.pageIndex)
        assertEquals(3, page0.totalPages)
        assertEquals(listOf("Preset 1", "Preset 2", "Preset 3", "Preset 4", "Preset 5", "Preset 6"), page0.items)

        val page2 = com.example.system.SomniaWidgetRenderer.computePageSlice(items, requestedPage = 99, pageSize = 6)
        assertEquals(2, page2.pageIndex)
        assertEquals(listOf("Preset 13", "Preset 14"), page2.items)

        assertEquals(2, com.example.system.SomniaWidgetRenderer.stepPage(0, -1, items.size, 6))
        assertEquals(0, com.example.system.SomniaWidgetRenderer.stepPage(2, 1, items.size, 6))
        assertEquals(0, com.example.system.SomniaWidgetRenderer.stepPage(0, 1, 3, 6))
    }

    @Test
    fun `pellet stove and periodic event soundscapes stay bounded and audible across extended windows`() {
        val periodicTypes = listOf(
            SoundType.PELLET_STOVE,
            SoundType.HEARTBEAT,
            SoundType.CLOCK_TICK,
            SoundType.SINGING_BOWL,
            SoundType.WIND_CHIMES,
            SoundType.POND_FROGS,
            SoundType.TEMPLE_BELLS,
            SoundType.CAVE_DRIPPING,
            SoundType.FOREST_MORNING,
            SoundType.GLASS_HARP
        )
        val chunkFrames = 4410 // 100ms at 44.1kHz
        val buffer = ShortArray(chunkFrames * 2)

        for (type in periodicTypes) {
            val synth = AmbientSynthesizer()
            val layers = listOf(
                SoundLayer(
                    id = "extended_${type.name}",
                    type = type,
                    volume = 0.85f
                )
            )
            var sumAbs = 0L
            var maxAbs = 0
            // Render 10 seconds to exercise auger/pellet/strike/croak cycles
            repeat(100) {
                synth.renderFrames(buffer, chunkFrames, layers, targetMasterGain = 1f, fadeCoeff = 0.05f)
                for (sample in buffer) {
                    val a = abs(sample.toInt())
                    if (a > maxAbs) maxAbs = a
                    sumAbs += a
                }
            }
            assertTrue("Expected non-zero extended output for $type", sumAbs > 0L)
            assertTrue("Expected bounded output for $type", maxAbs in 100..32767)
        }
    }

    @Test
    fun `binaural settings clamp frequencies to valid limits`() {
        val clamped = BinauralSettings(leftHz = 10f, rightHz = 1200f).clamped()
        assertEquals(BinauralSettings.MIN_FREQUENCY_HZ, clamped.leftHz, 0.01f)
        assertEquals(BinauralSettings.MAX_FREQUENCY_HZ, clamped.rightHz, 0.01f)
    }

    @Test
    fun `built-in presets serialize and deserialize cleanly`() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        for (preset in BuiltInPresets.all) {
            val encoded = json.encodeToString(preset.layers)
            val decoded = json.decodeFromString<List<SoundLayer>>(encoded)
            assertEquals(preset.layers.size, decoded.size)
            assertEquals(preset.layers.map { it.type }, decoded.map { it.type })
        }
    }

    @Test
    fun `font library includes 15 distinct fonts with Plus Jakarta Sans default`() {
        val fonts = AppFont.entries
        assertEquals(15, fonts.size)
        assertEquals(AppFont.PLUS_JAKARTA_SANS, AppSettings().appFont)
        assertTrue(fonts.contains(AppFont.POPPINS))
        assertTrue(fonts.contains(AppFont.JETBRAINS_MONO))
        assertTrue(AppFont.JETBRAINS_MONO.isMonospace)
        assertFalse(AppFont.POPPINS.isMonospace)
        assertEquals(15, fonts.map { it.fontResId }.toSet().size)
    }

    @Test
    fun `support links match expected external urls`() {
        assertEquals("https://www.youtube.com/@juggybob", SupportLinks.MAIN_YOUTUBE)
        assertEquals("https://www.youtube.com/@JuggyCode", SupportLinks.CODING_YOUTUBE)
        assertEquals("https://github.com/JuggyBob", SupportLinks.GITHUB)
        assertEquals("https://juggybob.github.io", SupportLinks.WEBSITE)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `sleep timer controller counts down, fades out, and restores gain on finish`() = runTest {
        var latestFade = 1f
        var finishCount = 0
        val controller = SleepTimerController(
            scope = backgroundScope,
            onFadeFactorChanged = { latestFade = it },
            onTimerFinished = { finishCount++ },
            nowMs = { testScheduler.currentTime }
        )

        controller.start(minutes = 1, fadeDurationSeconds = 10)
        assertTrue(controller.state.value.isActive)
        assertEquals(60_000L, controller.state.value.totalDurationMs)
        assertEquals(60_000L, controller.state.value.remainingMs)
        assertEquals(1f, latestFade, 0.001f)

        advanceTimeBy(30_000L)
        runCurrent()
        assertTrue(controller.state.value.isActive)
        assertEquals(30_000L, controller.state.value.remainingMs)
        assertFalse(controller.state.value.isFadingOut)
        assertEquals(1f, latestFade, 0.001f)

        advanceTimeBy(25_000L)
        runCurrent()
        assertTrue(controller.state.value.isActive)
        assertEquals(5_000L, controller.state.value.remainingMs)
        assertTrue(controller.state.value.isFadingOut)
        assertEquals(0.5f, latestFade, 0.01f)

        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(1, finishCount)
        assertFalse(controller.state.value.isActive)
        assertEquals(0L, controller.state.value.remainingMs)

        advanceTimeBy(200L)
        runCurrent()
        assertEquals(1f, latestFade, 0.001f)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `sleep timer controller supports updating duration and canceling cleanly`() = runTest {
        var latestFade = 1f
        var finishCount = 0
        val controller = SleepTimerController(
            scope = backgroundScope,
            onFadeFactorChanged = { latestFade = it },
            onTimerFinished = { finishCount++ },
            nowMs = { testScheduler.currentTime }
        )

        controller.start(minutes = 1, fadeDurationSeconds = 10)
        advanceTimeBy(55_000L)
        runCurrent()
        assertTrue(controller.state.value.isFadingOut)
        assertTrue(latestFade < 1f)

        controller.start(minutes = 2, fadeDurationSeconds = 15)
        assertTrue(controller.state.value.isActive)
        assertEquals(120_000L, controller.state.value.totalDurationMs)
        assertEquals(120_000L, controller.state.value.remainingMs)
        assertFalse(controller.state.value.isFadingOut)
        assertEquals(1f, latestFade, 0.001f)

        advanceTimeBy(10_000L)
        runCurrent()
        controller.cancel()
        assertFalse(controller.state.value.isActive)
        assertEquals(0L, controller.state.value.totalDurationMs)
        assertEquals(0L, controller.state.value.remainingMs)
        assertEquals(1f, latestFade, 0.001f)

        advanceTimeBy(120_000L)
        runCurrent()
        assertEquals(0, finishCount)
    }

    @Test
    fun `playback label formatter builds clear titles across preset, single, and multi-layer mixes`() {
        val pink = SoundLayer(id = "p", type = SoundType.PINK_NOISE, name = "Pink Noise", isMuted = true)
        val rain = SoundLayer(id = "r", type = SoundType.RAIN, name = "Steady Rain", isMuted = false)
        val local = SoundLayer(
            id = "l",
            type = SoundType.LOCAL_AUDIO,
            name = "Ocean Nocturne",
            isMuted = false,
            localTrack = LocalAudioTrack(uriString = "content://track/1", displayName = "Ocean Nocturne")
        )

        assertEquals(
            "Deep Sleep",
            PlaybackLabelFormatter.buildPlaybackTitle("Deep Sleep", false, listOf(rain), "Somnia")
        )
        assertEquals(
            "Deep Sleep · Modified",
            PlaybackLabelFormatter.buildPlaybackTitle("Deep Sleep", true, listOf(rain), "Somnia")
        )
        assertEquals(
            "Somnia",
            PlaybackLabelFormatter.buildPlaybackTitle(null, false, emptyList(), "Somnia")
        )
        assertEquals(
            "Ocean Nocturne",
            PlaybackLabelFormatter.buildPlaybackTitle(null, false, listOf(local), "Somnia")
        )
        assertEquals(
            "Ocean Nocturne + 2 more",
            PlaybackLabelFormatter.buildPlaybackTitle(null, false, listOf(pink, rain, local), "Somnia")
        )
        assertEquals(
            "Steady Rain + 1 more",
            PlaybackLabelFormatter.buildPlaybackTitle(null, false, listOf(pink, rain), "Somnia")
        )
    }

    @Test
    fun `supported languages cover all 10 locales with bundled flags and native names`() {
        val languages = AppLanguage.selectableLanguages
        assertEquals(10, languages.size)
        assertEquals(10, languages.mapNotNull { it.flagDrawableRes }.toSet().size)
        assertEquals(10, languages.map { it.languageTag }.toSet().size)
        assertEquals(10, languages.map { it.nativeName }.toSet().size)
        assertEquals("हिन्दी", AppLanguage.HI.nativeName)
        assertFalse(languages.any { it.nativeName.contains("Indian", ignoreCase = true) })
    }

    @Test
    fun `language tag matching resolves regional variants and falls back to system`() {
        assertEquals(AppLanguage.EN, AppLanguage.fromLanguageTag("en"))
        assertEquals(AppLanguage.EN, AppLanguage.fromLanguageTag("en-US"))
        assertEquals(AppLanguage.DE, AppLanguage.fromLanguageTag("de-AT"))
        assertEquals(AppLanguage.IT, AppLanguage.fromLanguageTag("it-IT"))
        assertEquals(AppLanguage.FR, AppLanguage.fromLanguageTag("fr-CA"))
        assertEquals(AppLanguage.ES, AppLanguage.fromLanguageTag("es-419"))
        assertEquals(AppLanguage.PT_BR, AppLanguage.fromLanguageTag("pt-BR"))
        assertEquals(AppLanguage.PT_BR, AppLanguage.fromLanguageTag("pt"))
        assertEquals(AppLanguage.ZH_HANS, AppLanguage.fromLanguageTag("zh-CN"))
        assertEquals(AppLanguage.ZH_HANS, AppLanguage.fromLanguageTag("zh-Hans"))
        assertEquals(AppLanguage.ZH_HANS, AppLanguage.fromLanguageTag("zh-SG"))
        assertEquals(AppLanguage.JA, AppLanguage.fromLanguageTag("ja-JP"))
        assertEquals(AppLanguage.HI, AppLanguage.fromLanguageTag("hi-IN"))
        assertEquals(AppLanguage.RU, AppLanguage.fromLanguageTag("ru-RU"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTag(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTag(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTag("ko-KR"))
    }

    @Test
    fun `binaural frequency parser accepts both dot and comma decimals`() {
        assertEquals(162.5f, parseHzInput("162.5") ?: -1f, 0.001f)
        assertEquals(162.5f, parseHzInput("162,5") ?: -1f, 0.001f)
        assertEquals(200f, parseHzInput(" 200 ") ?: -1f, 0.001f)
        assertEquals(null, parseHzInput("abc"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `canceling sleep timer during fade-out prevents delayed callbacks and keeps subsequent sessions isolated`() = runTest {
        val fadeCallbacks = mutableListOf<Float>()
        var finishCount = 0
        val controller = SleepTimerController(
            scope = backgroundScope,
            onFadeFactorChanged = { fadeCallbacks.add(it) },
            onTimerFinished = { finishCount++ },
            nowMs = { testScheduler.currentTime }
        )

        controller.start(minutes = 1, fadeDurationSeconds = 10)
        advanceTimeBy(55_000L)
        runCurrent()
        assertTrue(controller.state.value.isActive)
        assertTrue(controller.state.value.isFadingOut)
        assertTrue(fadeCallbacks.last() < 1f)

        // Simulate explicit Stop canceling the timer mid-fade
        controller.cancel()
        assertFalse(controller.state.value.isActive)
        assertFalse(controller.state.value.isFadingOut)
        assertEquals(0L, controller.state.value.remainingMs)
        assertEquals(1f, fadeCallbacks.last(), 0.001f)

        val callbackCountAtStop = fadeCallbacks.size
        advanceTimeBy(60_000L)
        runCurrent()

        assertEquals(0, finishCount)
        assertFalse(controller.state.value.isActive)
        assertEquals(callbackCountAtStop, fadeCallbacks.size)

        // Starting a fresh timer afterward runs cleanly from scratch
        controller.start(minutes = 2, fadeDurationSeconds = 5)
        assertTrue(controller.state.value.isActive)
        assertEquals(120_000L, controller.state.value.remainingMs)
        advanceTimeBy(120_000L)
        runCurrent()
        assertEquals(1, finishCount)
    }

    @Test
    fun `binaural presets paginate into groups of four for horizontal 2x2 paging`() {
        assertTrue(BuiltInBinauralPresets.all { it.isBuiltIn })
        assertEquals(4, BuiltInBinauralPresets.size)
        assertEquals(1, paginateBinauralPresets(BuiltInBinauralPresets).size)
        assertTrue(paginateBinauralPresets(emptyList()).isEmpty())

        val five = BuiltInBinauralPresets + BinauralPreset(
            id = "binaural_custom_1",
            name = "Evening Alpha",
            settings = BinauralSettings(leftHz = 210f, rightHz = 219f),
            isBuiltIn = false
        )
        val twoPages = paginateBinauralPresets(five)
        assertEquals(2, twoPages.size)
        assertEquals(4, twoPages[0].size)
        assertEquals(1, twoPages[1].size)
        assertEquals("binaural_custom_1", twoPages[1].first().id)

        val nine = five + (2..5).map { idx ->
            BinauralPreset(
                id = "binaural_custom_$idx",
                name = "Beat $idx",
                settings = BinauralSettings(leftHz = 200f + idx, rightHz = 206f + idx),
                isBuiltIn = false
            )
        }
        val threePages = paginateBinauralPresets(nine)
        assertEquals(3, threePages.size)
        assertEquals(listOf(4, 4, 1), threePages.map { it.size })
    }

    @Test
    fun `transient audio focus loss retains focus and resumes on gain`() {
        val tracker = AudioFocusTracker()
        tracker.onFocusRequested(granted = true)
        assertTrue(tracker.hasAudioFocus)
        assertFalse(tracker.pausedByTransientFocusLoss)

        val transientLoss = tracker.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertTrue(transientLoss.shouldPause)
        assertTrue(transientLoss.isTransientPause)
        assertFalse(transientLoss.shouldResume)
        assertTrue(tracker.hasAudioFocus)
        assertTrue(tracker.pausedByTransientFocusLoss)

        val focusGain = tracker.onFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        assertFalse(focusGain.shouldPause)
        assertTrue(focusGain.shouldResume)
        assertTrue(tracker.hasAudioFocus)
        assertFalse(tracker.pausedByTransientFocusLoss)

        // Subsequent gain without prior transient loss should not double-trigger resume
        val redundantGain = tracker.onFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        assertFalse(redundantGain.shouldResume)
    }

    @Test
    fun `permanent audio focus loss or manual abandon clears transient resume state`() {
        val tracker = AudioFocusTracker()
        tracker.onFocusRequested(granted = true)

        tracker.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertTrue(tracker.pausedByTransientFocusLoss)

        // Upgrading to permanent focus loss clears transient state and drops focus
        val permanentLoss = tracker.onFocusChange(AudioManager.AUDIOFOCUS_LOSS)
        assertTrue(permanentLoss.shouldPause)
        assertFalse(permanentLoss.isTransientPause)
        assertFalse(tracker.hasAudioFocus)
        assertFalse(tracker.pausedByTransientFocusLoss)

        // Regaining focus later must not auto-resume after permanent loss
        val laterGain = tracker.onFocusChange(AudioManager.AUDIOFOCUS_GAIN)
        assertFalse(laterGain.shouldResume)

        // Manual abandon during transient loss also prevents later resume
        tracker.onFocusRequested(granted = true)
        tracker.onFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertTrue(tracker.onFocusAbandoned())
        assertFalse(tracker.hasAudioFocus)
        assertFalse(tracker.pausedByTransientFocusLoss)
    }

    @Test
    fun `version comparator detects newer semantic and v-prefixed releases accurately`() {
        assertTrue(AppVersionComparator.isNewer("v1.0.1", "1.0"))
        assertTrue(AppVersionComparator.isNewer("1.1", "1.0"))
        assertTrue(AppVersionComparator.isNewer("v1.10.0", "1.2.0"))
        assertTrue(AppVersionComparator.isNewer("2.0.0", "1.9.9"))
        assertTrue(AppVersionComparator.isNewer("1.0.0", "1.0.0-beta.1"))

        assertFalse(AppVersionComparator.isNewer("v1.0.0", "1.0"))
        assertFalse(AppVersionComparator.isNewer("1.0", "1.0"))
        assertFalse(AppVersionComparator.isNewer("v0.9.9", "1.0"))
        assertFalse(AppVersionComparator.isNewer("1.0.0-rc.1", "1.0"))
        assertFalse(AppVersionComparator.isNewer("invalid", "1.0"))
    }

    @Test
    fun `release evaluator picks attached apk asset or falls back to release page`() {
        val repo = AppUpdateRepository(currentVersionName = "1.0")

        val withApkJson = """
            {
              "tag_name": "v1.1.0",
              "name": "Somnia 1.1.0",
              "body": "## What's New\n- Added calm night sound\n- See [notes](https://github.com/JuggyBob/Somnia)",
              "html_url": "https://github.com/JuggyBob/Somnia/releases/tag/v1.1.0",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "somnia-1.1.0.apk",
                  "content_type": "application/vnd.android.package-archive",
                  "browser_download_url": "https://github.com/JuggyBob/Somnia/releases/download/v1.1.0/somnia-1.1.0.apk"
                }
              ]
            }
        """.trimIndent()
        val resultWithApk = repo.evaluateReleasePayload(withApkJson)
        assertTrue(resultWithApk is UpdateCheckResult.UpdateAvailable)
        val releaseWithApk = (resultWithApk as UpdateCheckResult.UpdateAvailable).release
        assertEquals("v1.1.0", releaseWithApk.versionTag)
        assertEquals("Somnia 1.1.0", releaseWithApk.title)
        assertTrue(releaseWithApk.hasDirectApkAsset)
        assertEquals(
            "https://github.com/JuggyBob/Somnia/releases/download/v1.1.0/somnia-1.1.0.apk",
            releaseWithApk.installUrl
        )

        val withoutApkJson = """
            {
              "tag_name": "v1.2.0",
              "name": "",
              "body": "- Bug fixes",
              "html_url": "https://github.com/JuggyBob/Somnia/releases/tag/v1.2.0",
              "assets": []
            }
        """.trimIndent()
        val resultNoApk = repo.evaluateReleasePayload(withoutApkJson)
        assertTrue(resultNoApk is UpdateCheckResult.UpdateAvailable)
        val releaseNoApk = (resultNoApk as UpdateCheckResult.UpdateAvailable).release
        assertFalse(releaseNoApk.hasDirectApkAsset)
        assertEquals("https://github.com/JuggyBob/Somnia/releases/tag/v1.2.0", releaseNoApk.installUrl)

        val sameVersionJson = """
            {
              "tag_name": "v1.0.0",
              "name": "Somnia 1.0",
              "html_url": "https://github.com/JuggyBob/Somnia/releases/tag/v1.0.0"
            }
        """.trimIndent()
        assertEquals(UpdateCheckResult.UpToDate, repo.evaluateReleasePayload(sameVersionJson))
    }

    @Test
    fun `release notes formatter renders headings, bullets, and clickable links`() {
        val formatted = formatReleaseNotesAnnotatedString(
            markdown = """
                ## Highlights
                - **Faster** mix loading
                - Check [changelog](https://github.com/JuggyBob/Somnia/releases) or https://juggybob.github.io
            """.trimIndent(),
            headingColor = Color.White,
            bodyColor = Color.LightGray,
            linkColor = Color.Cyan,
            codeBackground = Color.DarkGray
        )
        val plain = formatted.text
        assertTrue(plain.contains("Highlights"))
        assertTrue(plain.contains("•  Faster mix loading"))
        assertFalse(plain.contains("##"))
        assertFalse(plain.contains("**"))
        val links = formatted.getLinkAnnotations(0, plain.length)
        assertEquals(2, links.size)
        assertEquals(
            "https://github.com/JuggyBob/Somnia/releases",
            (links[0].item as LinkAnnotation.Url).url
        )
        assertEquals(
            "https://juggybob.github.io",
            (links[1].item as LinkAnnotation.Url).url
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `focus timer controller steps through focus and break phases before completing`() = runTest {
        val transitions = mutableListOf<FocusPhase>()
        var finishes = 0
        val controller = FocusTimerController(
            scope = backgroundScope,
            onPhaseTransition = { phase, _ -> transitions.add(phase) },
            onSessionFinished = { finishes++ },
            nowMs = { testScheduler.currentTime }
        )

        controller.start(
            FocusConfig(
                focusMinutes = 1,
                breakMinutes = 1,
                totalCycles = 2
            )
        )
        assertTrue(controller.state.value.isActive)
        assertEquals(FocusPhase.FOCUS, controller.state.value.phase)
        assertEquals(1, controller.state.value.currentCycle)

        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(listOf(FocusPhase.BREAK), transitions)
        assertEquals(FocusPhase.BREAK, controller.state.value.phase)
        assertEquals(1, controller.state.value.currentCycle)

        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(listOf(FocusPhase.BREAK, FocusPhase.FOCUS), transitions)
        assertEquals(FocusPhase.FOCUS, controller.state.value.phase)
        assertEquals(2, controller.state.value.currentCycle)

        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(1, finishes)
        assertFalse(controller.state.value.isActive)
    }

    @Test
    fun `master warmth low-pass, organic drift, and standalone chime render cleanly`() {
        val layer = listOf(
            SoundLayer(
                id = "rain_warm",
                type = SoundType.WHITE_NOISE,
                volume = 0.8f
            )
        )
        val synthBright = AmbientSynthesizer()
        val synthWarm = AmbientSynthesizer()
        val brightBuf = ShortArray(4096 * 2)
        val warmBuf = ShortArray(4096 * 2)

        repeat(4) {
            synthBright.renderFrames(brightBuf, 4096, layer, targetMasterGain = 1f, fadeCoeff = 0.2f, masterWarmth = 0f, organicDrift = true)
            synthWarm.renderFrames(warmBuf, 4096, layer, targetMasterGain = 1f, fadeCoeff = 0.2f, masterWarmth = 0.9f, organicDrift = true)
        }

        // Measure high-frequency adjacent sample differences — warmth should reduce crisp HF energy
        var brightDiff = 0L
        var warmDiff = 0L
        for (i in 1 until 4096) {
            brightDiff += abs(brightBuf[i * 2].toInt() - brightBuf[(i - 1) * 2].toInt())
            warmDiff += abs(warmBuf[i * 2].toInt() - warmBuf[(i - 1) * 2].toInt())
        }
        assertTrue("Expected warmth filter to soften high frequencies ($warmDiff vs $brightDiff)", warmDiff < brightDiff)

        val chimePcm = AmbientSynthesizer.renderStandaloneChimePcm(pitchHz = 528.0)
        assertTrue(chimePcm.isNotEmpty())
        val chimeSum = chimePcm.sumOf { abs(it.toInt()).toLong() }
        assertTrue("Expected audible chime PCM", chimeSum > 0L)
    }

    @Test
    fun `preset share codec round-trips mix and binaural presets while rejecting invalid input`() {
        val mix = MixPreset(
            id = "u1",
            name = "Late Study",
            description = "Rain + Brown Noise",
            isBuiltIn = false,
            layers = listOf(
                SoundLayer(id = "l1", type = SoundType.RAIN, volume = 0.7f),
                SoundLayer(id = "l2", type = SoundType.BROWN_NOISE, volume = 0.45f)
            ),
            tag = PresetTag.STUDY,
            isPinned = true
        )
        val binaural = BinauralPreset(
            id = "b1",
            name = "Evening Theta",
            settings = BinauralSettings(leftHz = 180f, rightHz = 186f),
            isBuiltIn = false
        )

        val json = PresetShareCodec.encodeBackup(listOf(mix), listOf(binaural))
        val decoded = PresetShareCodec.decodeBackup(json).getOrThrow()

        assertEquals(1, decoded.mixPresets.size)
        assertEquals("Late Study", decoded.mixPresets.first().name)
        assertEquals(PresetTag.STUDY, PresetShareCodec.resolveTag(decoded.mixPresets.first().tag))
        assertTrue(decoded.mixPresets.first().isPinned)
        assertEquals(2, PresetShareCodec.toSoundLayers(decoded.mixPresets.first()).size)

        assertEquals(1, decoded.binauralPresets.size)
        assertEquals("Evening Theta", decoded.binauralPresets.first().name)
        assertEquals(186f, decoded.binauralPresets.first().rightHz, 0.01f)

        assertTrue(PresetShareCodec.decodeBackup("{}").isFailure)
        assertTrue(PresetShareCodec.decodeBackup("not json").isFailure)
    }

    @Test
    fun `bedtime scheduler chooses future time today or wraps cleanly to tomorrow`() {
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 10, 21, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nowMs = cal.timeInMillis

        val laterToday = BedtimeScheduler.nextTriggerEpochMs(hour = 22, minute = 30, nowEpochMs = nowMs)
        assertEquals(nowMs + 90 * 60_000L, laterToday)

        val wrappedTomorrow = BedtimeScheduler.nextTriggerEpochMs(hour = 20, minute = 0, nowEpochMs = nowMs)
        assertEquals(nowMs + 23 * 60 * 60_000L, wrappedTomorrow)
    }

    @Test
    fun `effective local audio volume reaches full target gain without attenuation cap`() {
        assertEquals(0.85f, computeEffectiveLocalVolume(0.85f, 1f, isPlaying = true, isMuted = false), 0.001f)
        assertEquals(1.0f, computeEffectiveLocalVolume(1f, 1f, isPlaying = true, isMuted = false), 0.001f)
        assertEquals(0.40f, computeEffectiveLocalVolume(0.80f, 0.50f, isPlaying = true, isMuted = false), 0.001f)
        assertEquals(0f, computeEffectiveLocalVolume(0.85f, 1f, isPlaying = false, isMuted = false), 0.001f)
        assertEquals(0f, computeEffectiveLocalVolume(0.85f, 1f, isPlaying = true, isMuted = true), 0.001f)
        assertEquals(1f, computeEffectiveLocalVolume(1.5f, 1.2f, isPlaying = true, isMuted = false), 0.001f)
    }

    @Test
    fun `surprise mix generator creates balanced non-clashing mixes and avoids immediate repeats`() {
        val rainGroup = setOf(
            SoundType.RAIN, SoundType.LIGHT_RAIN, SoundType.RAIN_ON_ROOF,
            SoundType.RAIN_ON_TENT, SoundType.HEAVY_DOWNPOUR, SoundType.CAR_IN_RAIN,
            SoundType.THUNDERSTORM
        )
        val noiseGroup = setOf(
            SoundType.WHITE_NOISE, SoundType.PINK_NOISE, SoundType.BROWN_NOISE,
            SoundType.BLUE_NOISE, SoundType.VIOLET_NOISE, SoundType.GRAY_NOISE,
            SoundType.GREEN_NOISE
        )
        val waterGroup = setOf(
            SoundType.FLOWING_STREAM, SoundType.WATERFALL, SoundType.OCEAN_WAVES,
            SoundType.UNDERWATER, SoundType.SAILING_BOAT
        )
        val windGroup = setOf(SoundType.WIND, SoundType.BLIZZARD_WIND, SoundType.MOUNTAIN_BREEZE)
        val hearthGroup = setOf(SoundType.FIRE, SoundType.PELLET_STOVE, SoundType.CAMPFIRE_NIGHT)
        val cabinGroup = setOf(
            SoundType.FAN_HUM, SoundType.WASHING_MACHINE, SoundType.TRAIN_CABIN,
            SoundType.SUBWAY_HUM, SoundType.AIRPLANE_CABIN, SoundType.SPACESHIP_HUM,
            SoundType.STEAM_RADIATOR
        )
        val collisionGroups = listOf(rainGroup, noiseGroup, waterGroup, windGroup, hearthGroup, cabinGroup)

        val random = Random(42)
        var previousTypes = emptySet<SoundType>()
        repeat(40) {
            val layers = SurpriseMixGenerator.generate(avoidSameTypes = previousTypes, random = random)
            assertTrue("Expected 2 or 3 layers, got ${layers.size}", layers.size in 2..3)
            val types = layers.map { it.type }
            assertEquals("Expected unique sound types", types.size, types.toSet().size)
            assertFalse("Expected mix not to repeat exact previous types $previousTypes", types.toSet() == previousTypes)

            for (group in collisionGroups) {
                assertTrue(
                    "Expected at most 1 layer from colliding group $group in $types",
                    types.count { it in group } <= 1
                )
            }

            layers.forEach { layer ->
                assertTrue("Volume ${layer.volume} out of bounds", layer.volume in 0.25f..0.70f)
                assertTrue("Ambient primary ${layer.ambient.primary} out of bounds", layer.ambient.primary in 0.25f..0.80f)
                assertTrue("Ambient secondary ${layer.ambient.secondary} out of bounds", layer.ambient.secondary in 0.25f..0.80f)
                if (layer.type == SoundType.BINAURAL_BEATS) {
                    assertTrue(
                        "Expected built-in binaural preset frequencies",
                        BuiltInBinauralPresets.any {
                            it.settings.leftHz == layer.binaural.leftHz &&
                                it.settings.rightHz == layer.binaural.rightHz
                        }
                    )
                }
            }

            previousTypes = types.toSet()
        }
    }

    @Test
    fun `synthesizer renders cleanly at both 24kHz power-saving default and 44_1kHz fallback and skips work on silence`() {
        val layer = listOf(
            SoundLayer(
                id = "rain_rate_test",
                type = SoundType.RAIN,
                volume = 0.75f
            )
        )
        for (rate in listOf(AmbientSynthesizer.SAMPLE_RATE, 44100)) {
            val synth = AmbientSynthesizer(sampleRate = rate)
            assertEquals(rate, synth.sampleRate)
            val buf = ShortArray(2048 * 2)
            repeat(3) {
                synth.renderFrames(buf, 2048, layer, targetMasterGain = 1f, fadeCoeff = 0.05f)
            }
            var maxAbs = 0
            var sumAbs = 0L
            for (s in buf) {
                val a = abs(s.toInt())
                if (a > maxAbs) maxAbs = a
                sumAbs += a
            }
            assertTrue("Expected audible output at ${rate}Hz", sumAbs > 0L)
            assertTrue("Expected bounded output at ${rate}Hz", maxAbs <= 32767)
        }

        // Silence fast-path should zero the buffer when no layers are active and gain is zero
        val silentSynth = AmbientSynthesizer()
        val silentBuf = ShortArray(512 * 2) { 123 }
        silentSynth.renderFrames(
            outBuffer = silentBuf,
            frameCount = 512,
            layers = emptyList(),
            targetMasterGain = 0f,
            fadeCoeff = 1f
        )
        assertTrue("Expected silence fast-path to clear buffer", silentBuf.all { it == 0.toShort() })
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `sleep timer controller deduplicates steady gain callbacks before fade-out window`() = runTest {
        val fadeCallbacks = mutableListOf<Float>()
        var finishCount = 0
        val controller = SleepTimerController(
            scope = backgroundScope,
            onFadeFactorChanged = { fadeCallbacks.add(it) },
            onTimerFinished = { finishCount++ },
            nowMs = { testScheduler.currentTime }
        )

        controller.start(minutes = 1, fadeDurationSeconds = 5)
        assertEquals(1, fadeCallbacks.size)
        assertEquals(1f, fadeCallbacks.first(), 0.0001f)

        // Advance 45 seconds (well before the 5s fade window) — no redundant 1f callbacks should fire
        advanceTimeBy(45_000L)
        runCurrent()
        assertEquals(1, fadeCallbacks.size)
        assertEquals(15_000L, controller.state.value.remainingMs)
        assertFalse(controller.state.value.isFadingOut)

        // Enter fade window and finish
        advanceTimeBy(15_000L)
        runCurrent()
        assertEquals(1, finishCount)
        assertTrue("Expected fade-out steps to emit callbacks", fadeCallbacks.size > 2)

        advanceTimeBy(200L)
        runCurrent()
        assertEquals(1f, fadeCallbacks.last(), 0.0001f)
    }

    @Test
    fun `24kHz synthesis matches 44_1kHz RMS loudness across all generated sound types and binaural frequencies`() {
        val generatedTypes = SoundType.entries.filter { it != SoundType.LOCAL_AUDIO }
        val frames24 = 24000 // 1.0s at 24kHz
        val frames44 = 44100 // 1.0s at 44.1kHz
        val buf24 = ShortArray(frames24 * 2)
        val buf44 = ShortArray(frames44 * 2)

        for (type in generatedTypes) {
            // Skip sparse intermittent sounds that can legitimately have quiet seconds
            val synth24 = AmbientSynthesizer(sampleRate = 24000)
            val synth44 = AmbientSynthesizer(sampleRate = 44100)
            val layers = listOf(
                SoundLayer(
                    id = "parity_${type.name}",
                    type = type,
                    volume = 0.8f,
                    ambient = AmbientParameters(primary = 0.6f, secondary = 0.6f),
                    binaural = BinauralSettings(leftHz = 180f, rightHz = 188f)
                )
            )
            // Warm up 1s then measure RMS (full tide cycle for ultra-slow ocean waves with random start phase)
            synth24.renderFrames(buf24, frames24, layers, targetMasterGain = 1f, fadeCoeff = 0.08f)
            synth44.renderFrames(buf44, frames44, layers, targetMasterGain = 1f, fadeCoeff = 0.08f)

            val measureSeconds = when (type) {
                SoundType.GENTLE_SURF,
                SoundType.OCEAN_WAVES,
                SoundType.SAILING_BOAT,
                SoundType.MISTY_WATERFALL,
                SoundType.DISTANT_HARBOR,
                SoundType.SOLFEGGIO_DRIFT,
                SoundType.LOW_OM_HUM -> 18
                else -> 1
            }
            var sumSq24 = 0.0
            var sumSq44 = 0.0
            repeat(measureSeconds) {
                synth24.renderFrames(buf24, frames24, layers, targetMasterGain = 1f, fadeCoeff = 0.08f)
                synth44.renderFrames(buf44, frames44, layers, targetMasterGain = 1f, fadeCoeff = 0.08f)
                for (s in buf24) sumSq24 += s.toDouble() * s.toDouble()
                for (s in buf44) sumSq44 += s.toDouble() * s.toDouble()
            }
            val rms24 = kotlin.math.sqrt(sumSq24 / (buf24.size.toDouble() * measureSeconds))
            val rms44 = kotlin.math.sqrt(sumSq44 / (buf44.size.toDouble() * measureSeconds))

            if (type !in setOf(
                    SoundType.SINGING_BOWL,
                    SoundType.WIND_CHIMES,
                    SoundType.POND_FROGS,
                    SoundType.DISTANT_THUNDER,
                    SoundType.THUNDERSTORM,
                    SoundType.TEMPLE_BELLS,
                    SoundType.CAVE_DRIPPING,
                    SoundType.FOREST_MORNING
                )
            ) {
                assertTrue("Expected audible 24kHz output for $type ($rms24)", rms24 > 50.0)
                val ratio = rms24 / rms44.coerceAtLeast(1.0)
                assertTrue(
                    "Expected 24kHz/44.1kHz RMS parity within reasonable bounds for $type (ratio=$ratio, rms24=$rms24, rms44=$rms44)",
                    ratio in 0.45..2.0
                )
            }
        }

        // Verify exact binaural carrier frequencies via zero-crossing count over 1s at 24kHz
        val binSynth = AmbientSynthesizer(sampleRate = 24000)
        val binLayer = listOf(
            SoundLayer(
                id = "bin_freq_check",
                type = SoundType.BINAURAL_BEATS,
                volume = 1f,
                binaural = BinauralSettings(leftHz = 200f, rightHz = 210f)
            )
        )
        val binBuf = ShortArray(24000 * 2)
        // Stabilize gain first
        binSynth.renderFrames(binBuf, 24000, binLayer, targetMasterGain = 1f, fadeCoeff = 0.08f)
        binSynth.renderFrames(binBuf, 24000, binLayer, targetMasterGain = 1f, fadeCoeff = 0.08f)

        var risingL = 0
        var risingR = 0
        for (i in 1 until 24000) {
            if (binBuf[(i - 1) * 2] <= 0 && binBuf[i * 2] > 0) risingL++
            if (binBuf[(i - 1) * 2 + 1] <= 0 && binBuf[i * 2 + 1] > 0) risingR++
        }
        assertTrue("Expected ~200 Hz left carrier, measured $risingL", risingL in 198..202)
        assertTrue("Expected ~210 Hz right carrier, measured $risingR", risingR in 208..212)
    }

    @Test
    fun `synthesizer stereo panning shifts ambient L-R energy while keeping binaural beats locked centered`() {
        val frames = 2400
        val leftBuf = ShortArray(frames * 2)
        val rightBuf = ShortArray(frames * 2)

        val synthLeft = AmbientSynthesizer(sampleRate = 24000)
        val leftLayer = listOf(SoundLayer(id = "pan_l", type = SoundType.PINK_NOISE, volume = 0.8f, pan = -1f))
        repeat(3) { synthLeft.renderFrames(leftBuf, frames, leftLayer, targetMasterGain = 1f, fadeCoeff = 0.25f) }

        val synthRight = AmbientSynthesizer(sampleRate = 24000)
        val rightLayer = listOf(SoundLayer(id = "pan_r", type = SoundType.PINK_NOISE, volume = 0.8f, pan = 1f))
        repeat(3) { synthRight.renderFrames(rightBuf, frames, rightLayer, targetMasterGain = 1f, fadeCoeff = 0.25f) }

        var leftChEnergyOnLeftPan = 0L
        var rightChEnergyOnLeftPan = 0L
        var leftChEnergyOnRightPan = 0L
        var rightChEnergyOnRightPan = 0L
        for (i in 0 until frames) {
            leftChEnergyOnLeftPan += abs(leftBuf[i * 2].toInt())
            rightChEnergyOnLeftPan += abs(leftBuf[i * 2 + 1].toInt())
            leftChEnergyOnRightPan += abs(rightBuf[i * 2].toInt())
            rightChEnergyOnRightPan += abs(rightBuf[i * 2 + 1].toInt())
        }
        assertTrue("Expected left pan to steer energy left", leftChEnergyOnLeftPan > rightChEnergyOnLeftPan * 4)
        assertTrue("Expected right pan to steer energy right", rightChEnergyOnRightPan > leftChEnergyOnRightPan * 4)

        // Binaural beats ignore pan to preserve L/R headphone ear separation
        val binSynth = AmbientSynthesizer(sampleRate = 24000)
        val binLayer = listOf(
            SoundLayer(
                id = "bin_pan_locked",
                type = SoundType.BINAURAL_BEATS,
                volume = 0.8f,
                binaural = BinauralSettings(leftHz = 180f, rightHz = 186f),
                pan = -1f
            )
        )
        val binBuf = ShortArray(frames * 2)
        repeat(3) { binSynth.renderFrames(binBuf, frames, binLayer, targetMasterGain = 1f, fadeCoeff = 0.25f) }
        var binR = 0L
        for (i in 0 until frames) binR += abs(binBuf[i * 2 + 1].toInt())
        assertTrue("Expected right binaural channel to remain audible despite pan=-1", binR > 50_000L)
    }

    @Test
    fun `synthesizer breath sync modulates synced layers and leaves unsynced layers unchanged`() {
        val frames = 2400
        val synthFull = AmbientSynthesizer(sampleRate = 24000)
        val synthDipped = AmbientSynthesizer(sampleRate = 24000)
        val synced = listOf(SoundLayer(id = "breath_on", type = SoundType.PINK_NOISE, volume = 0.8f, breathSync = true))

        val fullBuf = ShortArray(frames * 2)
        val dippedBuf = ShortArray(frames * 2)
        repeat(4) {
            synthFull.renderFrames(fullBuf, frames, synced, targetMasterGain = 1f, fadeCoeff = 0.3f, breathingEnvelope = 1.0f)
            synthDipped.renderFrames(dippedBuf, frames, synced, targetMasterGain = 1f, fadeCoeff = 0.3f, breathingEnvelope = 0.38f)
        }
        val fullSum = fullBuf.sumOf { abs(it.toInt()).toLong() }
        val dippedSum = dippedBuf.sumOf { abs(it.toInt()).toLong() }
        assertTrue("Expected breath-synced layer to attenuate during exhale ($dippedSum vs $fullSum)", dippedSum < fullSum * 0.55)

        val uSynthFull = AmbientSynthesizer(sampleRate = 24000)
        val uSynthDipped = AmbientSynthesizer(sampleRate = 24000)
        val unsynced = listOf(SoundLayer(id = "breath_off", type = SoundType.PINK_NOISE, volume = 0.8f, breathSync = false))
        val uFull = ShortArray(24000 * 2)
        val uDipped = ShortArray(24000 * 2)
        // Warm up, then measure 1.0s average so pink noise low-end randomness averages out cleanly
        uSynthFull.renderFrames(uFull, 24000, unsynced, targetMasterGain = 1f, fadeCoeff = 0.3f, breathingEnvelope = 1.0f)
        uSynthDipped.renderFrames(uDipped, 24000, unsynced, targetMasterGain = 1f, fadeCoeff = 0.3f, breathingEnvelope = 0.38f)
        uSynthFull.renderFrames(uFull, 24000, unsynced, targetMasterGain = 1f, fadeCoeff = 0.3f, breathingEnvelope = 1.0f)
        uSynthDipped.renderFrames(uDipped, 24000, unsynced, targetMasterGain = 1f, fadeCoeff = 0.3f, breathingEnvelope = 0.38f)
        val uFullSum = uFull.sumOf { abs(it.toInt()).toLong() }
        val uDippedSum = uDipped.sumOf { abs(it.toInt()).toLong() }
        val ratio = uDippedSum.toDouble() / uFullSum.coerceAtLeast(1L).toDouble()
        assertTrue("Expected unsynced layer to remain steady across breath envelopes (ratio=$ratio)", ratio in 0.85..1.15)
    }

    @Test
    fun `local audio stereo balance helper attenuates opposite channel cleanly`() {
        val (cL, cR) = computeStereoVolumes(0.8f, 0f)
        assertEquals(0.8f, cL, 0.001f)
        assertEquals(0.8f, cR, 0.001f)

        val (lL, lR) = computeStereoVolumes(0.8f, -0.75f)
        assertEquals(0.8f, lL, 0.001f)
        assertEquals(0.2f, lR, 0.001f)

        val (rL, rR) = computeStereoVolumes(0.8f, 1f)
        assertEquals(0f, rL, 0.001f)
        assertEquals(0.8f, rR, 0.001f)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `staged sleep timer transitions from stage 1 to stage 2 and honors both timed finish and hold mode`() = runTest {
        var latestFade = 1f
        var finishes = 0
        val transitions = mutableListOf<StagedSleepConfig>()
        val controller = SleepTimerController(
            scope = backgroundScope,
            onFadeFactorChanged = { latestFade = it },
            onTimerFinished = { finishes++ },
            onStageTransition = { transitions.add(it) },
            nowMs = { testScheduler.currentTime }
        )

        val stagedConfig = StagedSleepConfig(
            stage1Minutes = 1,
            stage2Minutes = 1,
            targetType = StageTransitionTarget.BINAURAL_SHIFT,
            stage2BinauralLeftHz = 160f,
            stage2BinauralRightHz = 162.5f
        )
        controller.startStaged(stagedConfig, fadeDurationSeconds = 5, stage2Label = "Delta · 2.5 Hz")
        assertTrue(controller.state.value.isActive)
        assertTrue(controller.state.value.isStaged)
        assertEquals(SleepStage.STAGE_1, controller.state.value.currentStage)
        assertEquals(120_000L, controller.state.value.remainingMs)

        // Transition happens at 60s
        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(1, transitions.size)
        assertEquals(SleepStage.STAGE_2, controller.state.value.currentStage)
        assertEquals(60_000L, controller.state.value.stageRemainingMs)
        assertEquals(0, finishes)

        // Stage 2 finishes after another 60s
        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(1, finishes)
        assertFalse(controller.state.value.isActive)

        // Hold mode (stage2Minutes = 0) executes transition and leaves playback running indefinitely
        transitions.clear()
        controller.startStaged(
            stagedConfig.copy(stage1Minutes = 1, stage2Minutes = 0),
            fadeDurationSeconds = 5,
            stage2Label = "Hold"
        )
        advanceTimeBy(60_000L)
        runCurrent()
        assertEquals(1, transitions.size)
        assertFalse(controller.state.value.isActive)
        advanceTimeBy(120_000L)
        runCurrent()
        assertEquals(1, finishes)
        assertEquals(1f, latestFade, 0.001f)
    }

    @Test
    fun `insights calculator aggregates weekly totals, active streak, 7-day chart, and top mixes`() {
        val tz = java.util.TimeZone.getTimeZone("UTC")
        val nowCal = java.util.Calendar.getInstance(tz).apply {
            set(2026, java.util.Calendar.DECEMBER, 15, 22, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nowMs = nowCal.timeInMillis
        val dayMs = 86_400_000L

        val items = listOf(
            SessionInsightItem(
                id = "1",
                type = SessionInsightType.SLEEP,
                startedAtEpochMs = nowMs - 3_600_000L,
                durationMinutes = 45,
                mixLabel = "Midnight Rain",
                completedFully = true
            ),
            SessionInsightItem(
                id = "2",
                type = SessionInsightType.FOCUS,
                startedAtEpochMs = nowMs - dayMs,
                durationMinutes = 50,
                mixLabel = "Quiet Focus",
                completedFully = true
            ),
            SessionInsightItem(
                id = "3",
                type = SessionInsightType.SLEEP,
                startedAtEpochMs = nowMs - 2 * dayMs,
                durationMinutes = 60,
                mixLabel = "Midnight Rain",
                completedFully = true
            ),
            // Gap 3 days ago breaks streak; 9 days ago falls outside 7-day window
            SessionInsightItem(
                id = "4",
                type = SessionInsightType.SLEEP,
                startedAtEpochMs = nowMs - 9 * dayMs,
                durationMinutes = 120,
                mixLabel = "Ocean Dusk",
                completedFully = true
            )
        )

        val summary = InsightsCalculator.buildSummary(items, nowEpochMs = nowMs, timeZone = tz)
        assertEquals(155, summary.weeklyTotalMinutes)
        assertEquals(105, summary.weeklySleepMinutes)
        assertEquals(50, summary.weeklyFocusMinutes)
        assertEquals(4, summary.totalSessionsCount)
        assertEquals(3, summary.currentStreakDays)
        assertEquals(7, summary.dailyPoints.size)
        assertEquals("Ocean Dusk", summary.topMixes.first().mixLabel)
        assertEquals(120, summary.topMixes.first().totalMinutes)
        assertEquals("Midnight Rain", summary.topMixes[1].mixLabel)
        assertEquals(105, summary.topMixes[1].totalMinutes)
    }

    @Test
    fun `insights calculator excludes zero or negative duration entries from totalSessionsCount`() {
        val tz = java.util.TimeZone.getTimeZone("UTC")
        val nowMs = 1_797_372_000_000L
        val items = listOf(
            SessionInsightItem(
                id = "valid-1",
                type = SessionInsightType.SLEEP,
                startedAtEpochMs = nowMs - 10_000L,
                durationMinutes = 30,
                mixLabel = "Rain",
                completedFully = true
            ),
            SessionInsightItem(
                id = "invalid-0",
                type = SessionInsightType.SLEEP,
                startedAtEpochMs = nowMs - 20_000L,
                durationMinutes = 0,
                mixLabel = "Broken",
                completedFully = false
            ),
            SessionInsightItem(
                id = "invalid-neg",
                type = SessionInsightType.FOCUS,
                startedAtEpochMs = nowMs - 30_000L,
                durationMinutes = -5,
                mixLabel = "Broken",
                completedFully = false
            )
        )

        val summary = InsightsCalculator.buildSummary(items, nowEpochMs = nowMs, timeZone = tz)
        assertEquals(1, summary.totalSessionsCount)
        assertEquals(1, summary.recentSessions.size)
        assertEquals("valid-1", summary.recentSessions.single().id)
        assertEquals(30, summary.weeklyTotalMinutes)
    }

    @Test
    fun `staged sleep config default stage2Minutes matches selectable preset options`() {
        val defaultConfig = StagedSleepConfig()
        assertTrue(defaultConfig.stage2Minutes in listOf(0, 30, 60, 120))
        assertEquals(60, defaultConfig.stage2Minutes)
    }

    @Test
    fun `distant thunder and rolling storm produce clearly audible thunder rumbles and immediate previews`() {
        val sampleRate = 24000
        val chunkFrames = 2400 // 100ms
        val bufOn = ShortArray(chunkFrames * 2)
        val bufOff = ShortArray(chunkFrames * 2)

        for ((idx, type) in listOf(SoundType.DISTANT_THUNDER, SoundType.THUNDERSTORM).withIndex()) {
            val synthOn = AmbientSynthesizer(sampleRate = sampleRate).apply {
                setRngSeedForTest(0x13572468 + idx * 0x10203)
            }
            val synthOff = AmbientSynthesizer(sampleRate = sampleRate).apply {
                setRngSeedForTest(0x24681357 + idx * 0x20304)
            }
            val layerOn = listOf(
                SoundLayer(
                    id = "${type.name}_on",
                    type = type,
                    volume = 0.85f,
                    ambient = AmbientParameters(primary = 0.45f, secondary = 0.85f)
                )
            )
            val layerOff = listOf(
                SoundLayer(
                    id = "${type.name}_off",
                    type = type,
                    volume = 0.85f,
                    ambient = AmbientParameters(primary = 0.45f, secondary = 0f)
                )
            )

            var maxPeakOn = 0
            var maxPeakOff = 0
            var totalRmsOn = 0.0
            var totalRmsOff = 0.0
            // Render 45 seconds so multiple natural heavy-tailed organic thunder rolls occur
            repeat(450) {
                synthOn.renderFrames(bufOn, chunkFrames, layerOn, targetMasterGain = 1f, fadeCoeff = 0.1f)
                synthOff.renderFrames(bufOff, chunkFrames, layerOff, targetMasterGain = 1f, fadeCoeff = 0.1f)
                var sqOn = 0.0
                var sqOff = 0.0
                for (i in bufOn.indices) {
                    val aOn = abs(bufOn[i].toInt())
                    val aOff = abs(bufOff[i].toInt())
                    if (aOn > maxPeakOn) maxPeakOn = aOn
                    if (aOff > maxPeakOff) maxPeakOff = aOff
                    sqOn += aOn.toDouble() * aOn.toDouble()
                    sqOff += aOff.toDouble() * aOff.toDouble()
                }
                totalRmsOn += kotlin.math.sqrt(sqOn / bufOn.size)
                totalRmsOff += kotlin.math.sqrt(sqOff / bufOff.size)
            }
            assertTrue(
                "Expected $type thunder ON to exceed rain-only peak ($maxPeakOn vs $maxPeakOff)",
                maxPeakOn > (maxPeakOff * 1.65).toInt()
            )
            assertTrue(
                "Expected $type thunder ON to carry higher energy than rain-only ($totalRmsOn vs $totalRmsOff)",
                totalRmsOn > totalRmsOff * 1.12
            )
        }

        // Verify triggerLayerPreview fires an immediate thunder surge even right after start
        val previewSynth = AmbientSynthesizer(sampleRate = sampleRate).apply {
            setRngSeedForTest(0x55AA33CC)
        }
        val previewLayer = listOf(
            SoundLayer(
                id = "thunder_preview_id",
                type = SoundType.DISTANT_THUNDER,
                volume = 0.85f,
                ambient = AmbientParameters(primary = 0.35f, secondary = 0f)
            )
        )
        // Warm up layer state, then fire preview
        previewSynth.renderFrames(bufOff, chunkFrames, previewLayer, targetMasterGain = 1f, fadeCoeff = 0.25f)
        var baselinePeak = 0
        repeat(5) {
            previewSynth.renderFrames(bufOff, chunkFrames, previewLayer, targetMasterGain = 1f, fadeCoeff = 0.25f)
            for (s in bufOff) baselinePeak = maxOf(baselinePeak, abs(s.toInt()))
        }
        previewSynth.triggerLayerPreview("thunder_preview_id")
        var previewPeak = 0
        repeat(15) {
            previewSynth.renderFrames(bufOn, chunkFrames, previewLayer, targetMasterGain = 1f, fadeCoeff = 0.25f)
            for (s in bufOn) previewPeak = maxOf(previewPeak, abs(s.toInt()))
        }
        assertTrue(
            "Expected preview trigger to fire immediate audible thunder rumble ($previewPeak vs baseline $baselinePeak)",
            previewPeak > baselinePeak * 2
        )
    }

    @Test
    fun `color noise stereo width parameter smoothly widens L-R difference`() {
        val frames = 4800
        val narrowBuf = ShortArray(frames * 2)
        val wideBuf = ShortArray(frames * 2)

        val synthNarrow = AmbientSynthesizer(sampleRate = 24000)
        val synthWide = AmbientSynthesizer(sampleRate = 24000)
        val narrowLayer = listOf(
            SoundLayer(
                id = "pink_narrow",
                type = SoundType.PINK_NOISE,
                volume = 0.8f,
                ambient = AmbientParameters(primary = 0.5f, secondary = 0f)
            )
        )
        val wideLayer = listOf(
            SoundLayer(
                id = "pink_wide",
                type = SoundType.PINK_NOISE,
                volume = 0.8f,
                ambient = AmbientParameters(primary = 0.5f, secondary = 1f)
            )
        )

        repeat(4) {
            synthNarrow.renderFrames(narrowBuf, frames, narrowLayer, targetMasterGain = 1f, fadeCoeff = 0.25f)
            synthWide.renderFrames(wideBuf, frames, wideLayer, targetMasterGain = 1f, fadeCoeff = 0.25f)
        }

        var narrowDiff = 0L
        var wideDiff = 0L
        for (i in 0 until frames) {
            narrowDiff += abs(narrowBuf[i * 2].toInt() - narrowBuf[i * 2 + 1].toInt())
            wideDiff += abs(wideBuf[i * 2].toInt() - wideBuf[i * 2 + 1].toInt())
        }
        assertTrue(
            "Expected wide stereo setting to produce larger L-R separation ($wideDiff vs $narrowDiff)",
            wideDiff > narrowDiff * 2.5
        )
    }

    @Test
    fun `thunder preview strikes spread across both left and right earbuds`() {
        val sampleRate = 24000
        val chunkFrames = 2400 // 100ms
        val buf = ShortArray(chunkFrames * 2)
        var leftDominantCount = 0
        var rightDominantCount = 0
        var maxRatio = 1.0

        repeat(16) { attempt ->
            val synth = AmbientSynthesizer(sampleRate = sampleRate)
            val layer = listOf(
                SoundLayer(
                    id = "spatial_thunder_$attempt",
                    type = SoundType.DISTANT_THUNDER,
                    volume = 0.9f,
                    ambient = AmbientParameters(primary = 0.0f, secondary = 0.0f)
                )
            )
            synth.renderFrames(buf, chunkFrames, layer, targetMasterGain = 1f, fadeCoeff = 0.35f)
            synth.triggerLayerPreview("spatial_thunder_$attempt")

            var sumSqL = 0.0
            var sumSqR = 0.0
            // Measure first 1.2s before late echoes drift across the opposite ridge
            repeat(12) {
                synth.renderFrames(buf, chunkFrames, layer, targetMasterGain = 1f, fadeCoeff = 0.35f)
                for (i in 0 until chunkFrames) {
                    val l = buf[i * 2].toDouble()
                    val r = buf[i * 2 + 1].toDouble()
                    sumSqL += l * l
                    sumSqR += r * r
                }
            }
            val rmsL = kotlin.math.sqrt(sumSqL / (chunkFrames * 12))
            val rmsR = kotlin.math.sqrt(sumSqR / (chunkFrames * 12))
            val ratio = maxOf(rmsL, rmsR) / minOf(rmsL, rmsR).coerceAtLeast(1.0)
            if (ratio > maxRatio) maxRatio = ratio
            if (rmsL > rmsR * 1.18) leftDominantCount++
            if (rmsR > rmsL * 1.18) rightDominantCount++
        }

        assertTrue(
            "Expected thunder strikes to pan noticeably to the left earbud (left=$leftDominantCount, right=$rightDominantCount, maxRatio=$maxRatio)",
            leftDominantCount >= 2
        )
        assertTrue(
            "Expected thunder strikes to pan noticeably to the right earbud (left=$leftDominantCount, right=$rightDominantCount, maxRatio=$maxRatio)",
            rightDominantCount >= 2
        )
        assertTrue(
            "Expected clear L/R stereo contrast on off-center thunder strikes (maxRatio=$maxRatio)",
            maxRatio > 1.5
        )
    }

    @Test
    fun `organic timing distribution produces wide non-metronomic spacing and equal-power pan conserves energy`() {
        val rng = Random(12345)
        val waits = DoubleArray(400) {
            com.example.audio.DspMath.nextOrganicWaitSeconds(
                meanSec = 18.0,
                minSec = 4.0,
                maxSec = 48.0,
                nextUnit = { rng.nextFloat() }
            )
        }
        val minW = waits.minOrNull() ?: 0.0
        val maxW = waits.maxOrNull() ?: 0.0
        val meanW = waits.average()
        val stdDev = kotlin.math.sqrt(waits.sumOf { (it - meanW) * (it - meanW) } / waits.size)

        assertTrue("Expected minimum waits near minSec ($minW)", minW < 7.0)
        assertTrue("Expected long calm stretches well above mean ($maxW)", maxW > 36.0)
        assertTrue("Expected high organic variance rather than metronomic spacing (stdDev=$stdDev)", stdDev > 7.5)

        // Verify equal-power stereo energy conservation across pan positions
        for (i in 0..10) {
            val pan = i / 10f
            val l = com.example.audio.DspMath.equalPowerPanL(pan, spread = 1f)
            val r = com.example.audio.DspMath.equalPowerPanR(pan, spread = 1f)
            val power = l * l + r * r
            assertEquals("Equal-power pan energy at pan=$pan", 1.0f, power, 0.01f)
        }

        // Verify non-repeating picker never returns the previous index back-to-back
        var last = -1
        repeat(200) {
            val next = com.example.audio.DspMath.pickNonRepeating(8, last) { bound -> rng.nextInt(bound) }
            assertTrue("Expected $next != $last", next != last)
            assertTrue("Expected index in 0..7", next in 0..7)
            last = next
        }
    }

    @Test
    fun `glass harp transitions smoothly without harsh single-sample discontinuities`() {
        val synth = AmbientSynthesizer(sampleRate = 24000)
        val layer = listOf(
            SoundLayer(
                id = "glass_glide_test",
                type = SoundType.GLASS_HARP,
                volume = 0.85f,
                ambient = AmbientParameters(primary = 0.8f, secondary = 0.6f)
            )
        )
        val chunkFrames = 2400
        val buf = ShortArray(chunkFrames * 2)
        synth.renderFrames(buf, chunkFrames, layer, targetMasterGain = 1f, fadeCoeff = 0.25f)
        var maxDelta = 0
        repeat(10) { idx ->
            if (idx % 3 == 0) synth.triggerLayerPreview("glass_glide_test")
            synth.renderFrames(buf, chunkFrames, layer, targetMasterGain = 1f, fadeCoeff = 0.25f)
            for (i in 1 until chunkFrames) {
                val dL = abs(buf[i * 2].toInt() - buf[(i - 1) * 2].toInt())
                val dR = abs(buf[i * 2 + 1].toInt() - buf[(i - 1) * 2 + 1].toInt())
                if (dL > maxDelta) maxDelta = dL
                if (dR > maxDelta) maxDelta = dR
            }
        }
        assertTrue("Expected silky smooth glass harp waveform without click jumps (maxDelta=$maxDelta)", maxDelta < 4500)
    }

    @Test
    fun `separate synthesizer instances initialize with varied event timing`() {
        val sampleRate = 24000
        val chunkFrames = 2400 // 100ms
        val buf = ShortArray(chunkFrames * 2)
        val peaksPerInstance = mutableListOf<Int>()

        repeat(6) {
            val synth = AmbientSynthesizer(sampleRate = sampleRate)
            val layer = listOf(
                SoundLayer(
                    id = "same_built_in_id",
                    type = SoundType.SINGING_BOWL,
                    volume = 0.85f,
                    ambient = AmbientParameters(primary = 0.5f, secondary = 0.5f)
                )
            )
            // Capture the first 600ms waveform peak and first-audible frame index
            var firstAudibleFrame = -1
            var frameCursor = 0
            repeat(6) {
                synth.renderFrames(buf, chunkFrames, layer, targetMasterGain = 1f, fadeCoeff = 0.35f)
                if (firstAudibleFrame < 0) {
                    for (i in 0 until chunkFrames) {
                        if (abs(buf[i * 2].toInt()) > 50 || abs(buf[i * 2 + 1].toInt()) > 50) {
                            firstAudibleFrame = frameCursor + i
                            break
                        }
                    }
                }
                frameCursor += chunkFrames
            }
            assertTrue("Expected singing bowl to strike promptly", firstAudibleFrame >= 0)
            peaksPerInstance.add(firstAudibleFrame)
        }

        // Same layer.id must NOT always start on the exact same sample frame across launches
        assertTrue(
            "Expected varied start times for identical layer IDs ($peaksPerInstance)",
            peaksPerInstance.toSet().size >= 3
        )
    }

    @Test
    fun `preset share codec preserves pan and breath sync in both JSON and QR payloads`() {
        val mix = MixPreset(
            id = "p_pan",
            name = "Spatial Breath",
            description = "Panned rain with breath sync",
            isBuiltIn = false,
            layers = listOf(
                SoundLayer(
                    id = "l_rain",
                    type = SoundType.RAIN,
                    volume = 0.72f,
                    pan = -0.65f,
                    breathSync = true
                ),
                SoundLayer(
                    id = "l_bowl",
                    type = SoundType.SINGING_BOWL,
                    volume = 0.50f,
                    pan = 0.45f,
                    breathSync = false
                )
            )
        )

        val jsonDecoded = PresetShareCodec.decodeBackup(PresetShareCodec.encodeBackup(listOf(mix))).getOrThrow()
        val jsonLayers = PresetShareCodec.toSoundLayers(jsonDecoded.mixPresets.first())
        assertEquals(-0.65f, jsonLayers[0].pan, 0.001f)
        assertTrue(jsonLayers[0].breathSync)
        assertEquals(0.45f, jsonLayers[1].pan, 0.001f)
        assertFalse(jsonLayers[1].breathSync)

        val qrPayload = PresetShareCodec.encodeQrPayload(listOf(mix))!!
        val qrDecoded = PresetShareCodec.decodeBackup(qrPayload).getOrThrow()
        val qrLayers = PresetShareCodec.toSoundLayers(qrDecoded.mixPresets.first())
        assertEquals(-0.65f, qrLayers[0].pan, 0.001f)
        assertTrue(qrLayers[0].breathSync)
        assertEquals(0.45f, qrLayers[1].pan, 0.001f)
        assertFalse(qrLayers[1].breathSync)
    }

    @Test
    fun `synthesizer fast-paths silence for local-only layers and handles preview on brand-new layers`() {
        val synth = AmbientSynthesizer(sampleRate = 24000)
        val localOnly = listOf(SoundLayer(id = "loc_1", type = SoundType.LOCAL_AUDIO, volume = 0.9f))
        val buf = ShortArray(256 * 2) { 77 }
        synth.renderFrames(buf, 256, localOnly, targetMasterGain = 1f, fadeCoeff = 0.1f)
        assertTrue("Expected zeroed buffer when only LOCAL_AUDIO is present", buf.all { it == 0.toShort() })

        // Triggering preview before first renderFrames must not throw or be dropped
        val thunderLayer = listOf(
            SoundLayer(
                id = "new_thunder",
                type = SoundType.DISTANT_THUNDER,
                volume = 0.85f,
                ambient = AmbientParameters(primary = 0.15f, secondary = 0.7f)
            )
        )
        synth.triggerLayerPreview("new_thunder")
        val thunderBuf = ShortArray(4800 * 2)
        synth.renderFrames(thunderBuf, 4800, thunderLayer, targetMasterGain = 1f, fadeCoeff = 0.3f)
        assertTrue("Expected audible output after preview trigger", thunderBuf.any { it != 0.toShort() })
    }

    @Test
    fun `zero-boxing multi-layer ambient mix renders cleanly and warmth cache updates accurately`() {
        val multiLayers = listOf(
            SoundLayer(id = "r_tent", type = SoundType.RAIN_ON_TENT, volume = 0.7f, ambient = AmbientParameters(primary = 0.6f, secondary = 0.5f)),
            SoundLayer(id = "t_storm", type = SoundType.THUNDERSTORM, volume = 0.6f, ambient = AmbientParameters(primary = 0.5f, secondary = 0.8f)),
            SoundLayer(id = "f_morn", type = SoundType.FOREST_MORNING, volume = 0.5f, ambient = AmbientParameters(primary = 0.7f, secondary = 0.5f)),
            SoundLayer(id = "c_fire", type = SoundType.CAMPFIRE_NIGHT, volume = 0.55f, ambient = AmbientParameters(primary = 0.6f, secondary = 0.4f)),
            SoundLayer(id = "cafe", type = SoundType.COFFEE_SHOP, volume = 0.45f, ambient = AmbientParameters(primary = 0.5f, secondary = 0.6f)),
            SoundLayer(id = "bells", type = SoundType.TEMPLE_BELLS, volume = 0.4f, ambient = AmbientParameters(primary = 0.6f, secondary = 0.5f))
        )

        for (rate in listOf(24000, 44100)) {
            val synth = AmbientSynthesizer(sampleRate = rate)
            multiLayers.forEach { synth.triggerLayerPreview(it.id) }
            val buf = ShortArray(4096 * 2)
            var peak = 0
            repeat(8) { blockIdx ->
                val warmth = when {
                    blockIdx < 3 -> 0f
                    blockIdx < 6 -> 0.85f
                    else -> 0f
                }
                synth.renderFrames(
                    outBuffer = buf,
                    frameCount = 4096,
                    layers = multiLayers,
                    targetMasterGain = 1f,
                    fadeCoeff = 0.15f,
                    masterWarmth = warmth,
                    organicDrift = blockIdx % 2 == 0
                )
                for (s in buf) {
                    val a = abs(s.toInt())
                    if (a > peak) peak = a
                }
            }
            assertTrue("Expected audible multi-layer mix at $rate Hz (peak=$peak)", peak > 800)
            assertTrue("Expected soft-clipped headroom at $rate Hz (peak=$peak)", peak <= 32767)
        }
    }
}
