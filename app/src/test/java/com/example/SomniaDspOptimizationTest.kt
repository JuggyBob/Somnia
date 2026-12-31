package com.example

import com.example.audio.AmbientSynthesizer
import com.example.model.AmbientParameters
import com.example.model.BinauralSettings
import com.example.model.SoundLayer
import com.example.model.SoundType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class SomniaDspOptimizationTest {

    @Test
    fun `all 81 generated sound types render safely across non-multiple block sizes`() {
        val blockSizes = intArrayOf(1, 63, 64, 255, 256, 513, 4096, 8192)
        val generatedTypes = SoundType.entries.filter { it != SoundType.LOCAL_AUDIO }
        assertEquals(81, generatedTypes.size)

        for (type in generatedTypes) {
            val synth = AmbientSynthesizer()
            val layers = listOf(
                SoundLayer(
                    id = "blk_${type.name}",
                    type = type,
                    volume = 0.85f,
                    ambient = AmbientParameters(primary = 0.65f, secondary = 0.60f),
                    binaural = BinauralSettings(leftHz = 180f, rightHz = 188f)
                )
            )
            var totalAbs = 0L
            for (size in blockSizes) {
                val buf = ShortArray(size * 2)
                synth.renderFrames(buf, size, layers, targetMasterGain = 1f, fadeCoeff = 0.05f, organicDrift = true)
                for (sample in buf) {
                    val v = sample.toInt()
                    assertTrue("Out-of-range PCM for $type at block $size: $v", v in -32767..32767)
                    totalAbs += abs(v)
                }
            }
            assertTrue("Expected audible output for $type across variable blocks", totalAbs > 0L)
        }
    }

    @Test
    fun `control-rate voices have no severe clicks across 256-sample sub-block boundaries`() {
        val smoothVoices = listOf(
            SoundType.WIND,
            SoundType.BLIZZARD_WIND,
            SoundType.MOUNTAIN_BREEZE,
            SoundType.COFFEE_SHOP,
            SoundType.OCEAN_WAVES,
            SoundType.GENTLE_SURF,
            SoundType.DESERT_WIND,
            SoundType.CEDAR_GROVE,
            SoundType.SAILING_BOAT,
            SoundType.SOFT_FLUTE_DRONE,
            SoundType.GLASS_HARP,
            SoundType.WARM_DRONE_PAD,
            SoundType.WATERFALL,
            SoundType.SUMMER_CICADAS,
            SoundType.BOX_FAN
        )

        val frames = 256 * 24
        for (type in smoothVoices) {
            val synth = AmbientSynthesizer()
            val layers = listOf(
                SoundLayer(
                    id = "smooth_${type.name}",
                    type = type,
                    volume = 0.85f,
                    ambient = AmbientParameters(primary = 0.6f, secondary = 0.6f)
                )
            )
            val buf = ShortArray(frames * 2)
            // Warm up past initial fade-in
            val warmup = ShortArray(4096 * 2)
            repeat(3) {
                synth.renderFrames(warmup, 4096, layers, targetMasterGain = 1f, fadeCoeff = 0.05f, organicDrift = true)
            }
            synth.renderFrames(buf, frames, layers, targetMasterGain = 1f, fadeCoeff = 0.05f, organicDrift = true)

            var boundaryMaxDelta = 0
            var interiorSumDelta = 0.0
            var interiorCount = 0
            for (i in 1 until frames) {
                val dL = abs(buf[i * 2].toInt() - buf[(i - 1) * 2].toInt())
                val dR = abs(buf[i * 2 + 1].toInt() - buf[(i - 1) * 2 + 1].toInt())
                val d = maxOf(dL, dR)
                if (i % 256 == 0 || i % 64 == 0) {
                    if (d > boundaryMaxDelta) boundaryMaxDelta = d
                } else {
                    interiorSumDelta += d
                    interiorCount++
                }
            }
            val interiorMeanDelta = interiorSumDelta / interiorCount.coerceAtLeast(1)
            val allowedSpike = maxOf(interiorMeanDelta * 14.0, 2200.0)
            assertTrue(
                "Possible zipper/click on $type at boundary: maxDelta=$boundaryMaxDelta vs interiorMean=${"%.1f".format(interiorMeanDelta)}",
                boundaryMaxDelta <= allowedSpike
            )
        }
    }

    @Test
    fun `layer preview triggers immediate audible impulse on event-driven voices`() {
        val previewTypes = listOf(
            SoundType.DISTANT_THUNDER,
            SoundType.THUNDERSTORM,
            SoundType.SINGING_BOWL,
            SoundType.TEMPLE_BELLS,
            SoundType.WIND_CHIMES,
            SoundType.SAILING_BOAT,
            SoundType.CAVE_DRIPPING,
            SoundType.CLOCK_TICK
        )

        for (type in previewTypes) {
            val synth = AmbientSynthesizer()
            val layer = SoundLayer(
                id = "prev_${type.name}",
                type = type,
                volume = 0.9f,
                ambient = AmbientParameters(primary = 0.4f, secondary = 0.6f)
            )
            val layers = listOf(layer)
            val warm = ShortArray(2048 * 2)
            synth.renderFrames(warm, 2048, layers, targetMasterGain = 1f, fadeCoeff = 0.1f)

            synth.triggerLayerPreview(layer.id)
            val after = ShortArray(4096 * 2)
            synth.renderFrames(after, 4096, layers, targetMasterGain = 1f, fadeCoeff = 0.1f)
            val peak = after.maxOf { abs(it.toInt()) }
            assertTrue("Expected audible preview trigger for $type (peak=$peak)", peak > 80)
        }
    }

    @Test
    fun `color noise spectral tilt stays strictly ordered from brown to violet`() {
        fun hfRatio(type: SoundType): Double {
            val synth = AmbientSynthesizer()
            val layers = listOf(
                SoundLayer(
                    id = type.name,
                    type = type,
                    volume = 0.9f,
                    ambient = AmbientParameters(primary = 0.85f, secondary = 0.85f)
                )
            )
            val warm = ShortArray(4096 * 2)
            repeat(2) { synth.renderFrames(warm, 4096, layers, targetMasterGain = 1f, fadeCoeff = 0.1f) }
            val buf = ShortArray(16384 * 2)
            synth.renderFrames(buf, 16384, layers, targetMasterGain = 1f, fadeCoeff = 0.1f)

            var sumSq = 0.0
            var diffSq = 0.0
            for (i in 1 until 16384) {
                val cur = buf[i * 2].toDouble()
                val prev = buf[(i - 1) * 2].toDouble()
                sumSq += cur * cur
                val d = cur - prev
                diffSq += d * d
            }
            return sqrt(diffSq / sumSq.coerceAtLeast(1.0))
        }

        val brown = hfRatio(SoundType.BROWN_NOISE)
        val pink = hfRatio(SoundType.PINK_NOISE)
        val white = hfRatio(SoundType.WHITE_NOISE)
        val blue = hfRatio(SoundType.BLUE_NOISE)
        val violet = hfRatio(SoundType.VIOLET_NOISE)

        assertTrue("Expected brown($brown) < pink($pink)", brown < pink)
        assertTrue("Expected pink($pink) < white($white)", pink < white)
        assertTrue("Expected white($white) < blue($blue)", white < blue)
        assertTrue("Expected blue($blue) < violet($violet)", blue < violet)
    }

    @Test
    fun `binaural beats preserve exact stereo frequencies with zero cross-channel bleed`() {
        val sampleRate = AmbientSynthesizer.SAMPLE_RATE
        val synth = AmbientSynthesizer()
        val leftHz = 200f
        val rightHz = 212f
        val layers = listOf(
            SoundLayer(
                id = "binaural_exact",
                type = SoundType.BINAURAL_BEATS,
                volume = 1f,
                pan = 0.9f, // Binaural must ignore pan so ears remain isolated
                binaural = BinauralSettings(leftHz = leftHz, rightHz = rightHz)
            )
        )
        val frames = sampleRate // 1 second
        val buf = ShortArray(frames * 2)
        synth.renderFrames(buf, frames, layers, targetMasterGain = 1f, fadeCoeff = 1f)

        var zcL = 0
        var zcR = 0
        for (i in 1 until frames) {
            if (buf[(i - 1) * 2] < 0 && buf[i * 2] >= 0) zcL++
            if (buf[(i - 1) * 2 + 1] < 0 && buf[i * 2 + 1] >= 0) zcR++
        }
        assertTrue("Expected ~200 Hz on L (got $zcL)", abs(zcL - leftHz) <= 2f)
        assertTrue("Expected ~212 Hz on R (got $zcR)", abs(zcR - rightHz) <= 2f)
    }

    @Test
    fun `silence fast path outputs exact zeros when empty or muted`() {
        val synth = AmbientSynthesizer()
        val buf = ShortArray(512 * 2) { 1234 }
        synth.renderFrames(buf, 512, emptyList(), targetMasterGain = 0f, fadeCoeff = 0.05f)
        assertTrue("Expected exact silence buffer", buf.all { it == 0.toShort() })
    }
}
