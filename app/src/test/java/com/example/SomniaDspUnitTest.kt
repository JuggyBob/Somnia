package com.example

import android.media.AudioManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import com.example.audio.AmbientSynthesizer
import com.example.audio.AudioFocusTracker
import com.example.audio.PlaybackLabelFormatter
import com.example.audio.SleepTimerController
import com.example.data.AppUpdateRepository
import com.example.data.AppVersionComparator
import com.example.data.BuiltInPresets
import com.example.data.UpdateCheckResult
import com.example.model.AmbientParameters
import com.example.model.AppFont
import com.example.model.AppLanguage
import com.example.model.AppSettings
import com.example.model.BinauralPreset
import com.example.model.BinauralSettings
import com.example.model.BuiltInBinauralPresets
import com.example.model.LocalAudioTrack
import com.example.model.SoundCategory
import com.example.model.SoundLayer
import com.example.model.SoundType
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
    fun `sound categories contain expected color noises and nature sounds`() {
        val noises = SoundType.entries.filter { it.category == SoundCategory.NOISE }
        val natures = SoundType.entries.filter { it.category == SoundCategory.NATURE }
        assertEquals(7, noises.size)
        assertEquals(10, natures.size)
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
}
