package com.example

import com.example.audio.AmbientSynthesizer
import com.example.model.AmbientParameters
import com.example.model.BinauralSettings
import com.example.model.SoundLayer
import com.example.model.SoundType
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/**
 * Deterministic CPU benchmark measuring synthesis time (ms per 10s of 24 kHz stereo audio)
 * across every generated SoundType and representative overnight multi-layer sleep mixes.
 */
class SomniaEngineBenchmarkTest {

    private val sampleRate = AmbientSynthesizer.SAMPLE_RATE
    private val blockFrames = 4096

    private fun renderDurationMs(
        layers: List<SoundLayer>,
        warmupBlocks: Int,
        measureSeconds: Double,
        organicDrift: Boolean = true,
        masterWarmth: Float = 0.25f
    ): Pair<Double, Double> {
        val synth = AmbientSynthesizer(sampleRate = sampleRate)
        val buffer = ShortArray(blockFrames * 2)
        val measureBlocks = ((sampleRate * measureSeconds) / blockFrames).toInt().coerceAtLeast(1)

        // Warm up JIT and fill steady-state envelopes
        repeat(warmupBlocks) {
            synth.renderFrames(
                outBuffer = buffer,
                frameCount = blockFrames,
                layers = layers,
                targetMasterGain = 0.85f,
                fadeCoeff = 0.05f,
                masterWarmth = masterWarmth,
                organicDrift = organicDrift
            )
        }

        val startNs = System.nanoTime()
        var energySum = 0.0
        var sampleCount = 0L
        repeat(measureBlocks) {
            synth.renderFrames(
                outBuffer = buffer,
                frameCount = blockFrames,
                layers = layers,
                targetMasterGain = 0.85f,
                fadeCoeff = 0.05f,
                masterWarmth = masterWarmth,
                organicDrift = organicDrift
            )
            // Touch one sample per block to prevent dead-code elimination without distorting timing
            val s = buffer[it % buffer.size].toDouble()
            energySum += s * s
            sampleCount++
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        val renderedSeconds = (measureBlocks.toDouble() * blockFrames) / sampleRate.toDouble()
        val msPer10s = elapsedMs * (10.0 / renderedSeconds)
        val rms = sqrt(energySum / sampleCount.coerceAtLeast(1L))
        return msPer10s to rms
    }

    @Test
    fun `benchmark all sound types and overnight mixes`() {
        val generated = SoundType.entries.filter { it != SoundType.LOCAL_AUDIO }

        // Global JIT warmup across representative voices
        val globalWarmLayers = listOf(
            SoundLayer(id = "w1", type = SoundType.RAIN, volume = 0.6f, ambient = AmbientParameters(0.7f, 0.7f)),
            SoundLayer(id = "w2", type = SoundType.OCEAN_WAVES, volume = 0.6f, ambient = AmbientParameters(0.6f, 0.7f)),
            SoundLayer(id = "w3", type = SoundType.MOUNTAIN_BREEZE, volume = 0.5f, ambient = AmbientParameters(0.7f, 0.6f)),
            SoundLayer(id = "w4", type = SoundType.BINAURAL_BEATS, volume = 0.4f, binaural = BinauralSettings(160f, 163f))
        )
        renderDurationMs(globalWarmLayers, warmupBlocks = 25, measureSeconds = 4.0)

        val singleResults = ArrayList<Pair<SoundType, Double>>(generated.size)
        var totalSingleMs = 0.0
        for (type in generated) {
            val layer = listOf(
                SoundLayer(
                    id = type.name,
                    type = type,
                    volume = 0.75f,
                    ambient = AmbientParameters(primary = 0.7f, secondary = 0.7f),
                    binaural = BinauralSettings(leftHz = 180f, rightHz = 184f)
                )
            )
            // Keep per-sound measurement concise (~3s audio) so routine unit tests stay fast
            val (msPer10s, _) = renderDurationMs(layer, warmupBlocks = 6, measureSeconds = 3.0)
            singleResults.add(type to msPer10s)
            totalSingleMs += msPer10s
        }

        singleResults.sortByDescending { it.second }
        println("=== SOMNIA DSP BENCHMARK (ms per 10s of 24 kHz stereo audio) ===")
        println("TOTAL_SINGLE_82_MS_PER_10S=%.3f  AVG=%.3f".format(totalSingleMs, totalSingleMs / generated.size))
        println("--- Top 20 Slowest Individual Sounds ---")
        singleResults.take(20).forEachIndexed { idx, (type, ms) ->
            println("%2d. %-22s %7.3f ms/10s".format(idx + 1, type.name, ms))
        }

        val stormMix = listOf(
            SoundLayer(id = "m1", type = SoundType.RAIN_ON_TENT, volume = 0.70f, ambient = AmbientParameters(0.7f, 0.6f)),
            SoundLayer(id = "m2", type = SoundType.DISTANT_THUNDER, volume = 0.65f, ambient = AmbientParameters(0.6f, 0.8f)),
            SoundLayer(id = "m3", type = SoundType.CAMPFIRE_NIGHT, volume = 0.50f, ambient = AmbientParameters(0.7f, 0.6f)),
            SoundLayer(id = "m4", type = SoundType.WIND, volume = 0.45f, ambient = AmbientParameters(0.6f, 0.5f)),
            SoundLayer(id = "m5", type = SoundType.BINAURAL_BEATS, volume = 0.35f, binaural = BinauralSettings(140f, 143f))
        )
        val natureMix = listOf(
            SoundLayer(id = "n1", type = SoundType.OCEAN_WAVES, volume = 0.70f, ambient = AmbientParameters(0.6f, 0.7f)),
            SoundLayer(id = "n2", type = SoundType.NIGHT_FOREST, volume = 0.55f, ambient = AmbientParameters(0.7f, 0.6f)),
            SoundLayer(id = "n3", type = SoundType.BROWN_NOISE, volume = 0.50f, ambient = AmbientParameters(0.6f, 0.7f)),
            SoundLayer(id = "n4", type = SoundType.SOFT_HUMIDIFIER, volume = 0.45f, ambient = AmbientParameters(0.6f, 0.5f)),
            SoundLayer(id = "n5", type = SoundType.CELLO_DRONE, volume = 0.40f, ambient = AmbientParameters(0.5f, 0.6f))
        )
        val windCafeMix = listOf(
            SoundLayer(id = "c1", type = SoundType.BLIZZARD_WIND, volume = 0.60f, ambient = AmbientParameters(0.7f, 0.6f)),
            SoundLayer(id = "c2", type = SoundType.MOUNTAIN_BREEZE, volume = 0.55f, ambient = AmbientParameters(0.7f, 0.6f)),
            SoundLayer(id = "c3", type = SoundType.COFFEE_SHOP, volume = 0.60f, ambient = AmbientParameters(0.7f, 0.7f)),
            SoundLayer(id = "c4", type = SoundType.PELLET_STOVE, volume = 0.55f, ambient = AmbientParameters(0.6f, 0.7f)),
            SoundLayer(id = "c5", type = SoundType.WIND_CHIMES, volume = 0.45f, ambient = AmbientParameters(0.8f, 0.7f))
        )

        val (stormMs, _) = renderDurationMs(stormMix, warmupBlocks = 15, measureSeconds = 15.0)
        val (natureMs, _) = renderDurationMs(natureMix, warmupBlocks = 15, measureSeconds = 15.0)
        val (windCafeMs, _) = renderDurationMs(windCafeMix, warmupBlocks = 15, measureSeconds = 15.0)
        val (stormNoDriftMs, _) = renderDurationMs(stormMix, warmupBlocks = 15, measureSeconds = 15.0, organicDrift = false, masterWarmth = 0f)

        // Also simulate active thunder + singing bowl + chimes peak CPU load
        val peakSynth = AmbientSynthesizer(sampleRate = sampleRate)
        val peakBuf = ShortArray(blockFrames * 2)
        val peakLayers = listOf(
            SoundLayer(id = "p1", type = SoundType.THUNDERSTORM, volume = 0.8f, ambient = AmbientParameters(0.8f, 0.9f)),
            SoundLayer(id = "p2", type = SoundType.SINGING_BOWL, volume = 0.6f, ambient = AmbientParameters(0.9f, 0.8f)),
            SoundLayer(id = "p3", type = SoundType.WIND_CHIMES, volume = 0.5f, ambient = AmbientParameters(0.9f, 0.8f)),
            SoundLayer(id = "p4", type = SoundType.TANPURA_DRONE, volume = 0.5f, ambient = AmbientParameters(0.6f, 0.7f)),
            SoundLayer(id = "p5", type = SoundType.WARM_DRONE_PAD, volume = 0.5f, ambient = AmbientParameters(0.6f, 0.7f))
        )
        repeat(6) {
            peakSynth.renderFrames(peakBuf, blockFrames, peakLayers, targetMasterGain = 0.85f, fadeCoeff = 0.05f, masterWarmth = 0.3f, organicDrift = true)
        }
        peakSynth.triggerLayerPreview("p1")
        peakSynth.triggerLayerPreview("p2")
        val pStart = System.nanoTime()
        val pBlocks = ((sampleRate * 12.0) / blockFrames).toInt()
        repeat(pBlocks) {
            if (it % 18 == 0) peakSynth.triggerLayerPreview("p1")
            if (it % 24 == 0) peakSynth.triggerLayerPreview("p3")
            peakSynth.renderFrames(peakBuf, blockFrames, peakLayers, targetMasterGain = 0.85f, fadeCoeff = 0.05f, masterWarmth = 0.3f, organicDrift = true)
        }
        val peakMs = ((System.nanoTime() - pStart) / 1_000_000.0) * (10.0 / ((pBlocks.toDouble() * blockFrames) / sampleRate))

        println("--- Multi-Layer Overnight Mixes (ms per 10s of audio) ---")
        println("MIX_STORM_5L=%.3f ms/10s".format(stormMs))
        println("MIX_STORM_5L_NO_DRIFT_WARMTH=%.3f ms/10s".format(stormNoDriftMs))
        println("MIX_NATURE_5L=%.3f ms/10s".format(natureMs))
        println("MIX_WINDS_CAFE_5L=%.3f ms/10s".format(windCafeMs))
        println("MIX_PEAK_EVENTS_5L=%.3f ms/10s".format(peakMs))
        println("============================================================")

        assertTrue("Benchmarks must produce positive timings", totalSingleMs > 0.0 && stormMs > 0.0)
    }
}
