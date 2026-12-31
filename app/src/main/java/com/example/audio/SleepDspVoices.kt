package com.example.audio

import com.example.model.SoundType
import kotlin.math.PI
import kotlin.math.sin

/**
 * Extra per-layer DSP state reserved for the 30 scientifically grounded sleep soundscapes.
 * Allocated once per active layer (zero heap allocations during sample rendering).
 */
internal class SleepVoiceState {
    var phaseA = 0.0
    var phaseB = 0.0
    var phaseC = 0.0
    var phaseD = 0.0
    var phaseE = 0.0
    var phaseIncA = 0.0
    var phaseIncB = 0.0
    var phaseIncC = 0.0
    var envA = 0f
    var targetEnvA = 0f
    var envB = 0f
    var envC = 0f
    var filterA = 0f
    var filterB = 0f
    var filterC = 0f
    var filterD = 0f
    var panA = 0.5f
    var panAL = 0.7071f
    var panAR = 0.7071f
    var panB = 0.5f
    var panBL = 0.7071f
    var panBR = 0.7071f
    var cooldownA = 0
    var cooldownB = 0
    var activeA = 0
    var totalA = 1
    var freqA = 180.0
    var freqB = 270.0
    var velvetCounter = 0
    var velvetInterval = 12
    var velvetSignL = 0f
    var velvetSignR = 0f
    var breathCounter = 0
    var pageSweep = 0f
    var tanpuraStep = 0
}

/**
 * Dedicated, rate-invariant, zero-GC, block-rendered DSP engine for the 30 sleep soundscapes.
 * Each voice renders in a compact private method (< 1 KB bytecode) so HotSpot C2 and Android
 * ART compile every loop to native register-allocated code without hitting huge-method limits.
 */
internal class SleepDspVoices(private val sampleRate: Int) {
    private val dtScale = DspMath.BASE_RATE / sampleRate.toDouble()
    private val invSampleRate = 1.0 / sampleRate.toDouble()
    private val probScale = dtScale.toFloat()
    private val brownRmsScale = kotlin.math.sqrt(dtScale).toFloat()
    private val twoPiInvSr = DspMath.TWO_PI * invSampleRate

    private companion object {
        const val CTRL_CHUNK = 64
        val TANPURA_RATIOS = doubleArrayOf(1.5, 2.0, 2.0, 1.0)
    }

    private fun scaleAlpha(a44100: Float): Float = DspMath.scaleAlpha(a44100, sampleRate, dtScale)
    private fun scaleDecay(d44100: Float): Float = DspMath.scaleDecay(d44100, sampleRate, dtScale)

    private val decayDropLeaf = scaleDecay(0.9924f)
    private val decayDropWindow = scaleDecay(0.9898f)
    private val decayDropGlacier = scaleDecay(0.9946f)
    private val decayWombLub = scaleDecay(0.99912f)
    private val decayWombDub = scaleDecay(0.99890f)
    private val decayPageRustle = scaleDecay(0.9996f)
    private val decayFoghorn = scaleDecay(0.999985f)
    private val decayTanpura = scaleDecay(0.999962f)
    private val decayRail = scaleDecay(0.9988f)
    private val decayBrownRumble = scaleDecay(0.9965f)
    private val decayBrownSoft = scaleDecay(0.996f)
    private val alphaTanpuraAtk = scaleAlpha(0.0028f)
    private val alphaFoghornAtk = scaleAlpha(0.00018f)
    private val glacierChirpMul = Math.pow(1.0006, dtScale)
    private val pageSweepStep = 0.00018f * dtScale.toFloat()
    private val brownStepRumble = 0.022f * brownRmsScale
    private val brownStepSoft = 0.025f * brownRmsScale

    // Precomputed phase increments for fixed-rate LFOs & oscillators
    private val incRumbleLfo = twoPiInvSr * 0.045
    private val incSnowLfo = twoPiInvSr * 0.06
    private val incSchumannLfo = twoPiInvSr * 0.08
    private val incCelloLfo = twoPiInvSr * 0.11
    private val incOmLfo = twoPiInvSr * 0.09
    private val incSolfeggioLfo = twoPiInvSr * 0.07
    private val incWombLub = twoPiInvSr * 52.0
    private val incWombDub = twoPiInvSr * 44.0

    private val alphaSlowMod = scaleAlpha(0.00004f)
    private val alphaMedMod = scaleAlpha(0.00009f)
    private val alphaHpLeaf = scaleAlpha(0.015f)
    private val alphaHpWindow = scaleAlpha(0.011f)
    private val alphaHpMist = scaleAlpha(0.025f)
    private val alphaHpHumidifier = scaleAlpha(0.065f)
    private val alphaHpPurifier = scaleAlpha(0.014f)
    private val alphaWombLp = scaleAlpha(0.026f)
    private val alphaSnowLp = scaleAlpha(0.032f)
    private val alphaSleeperLp = scaleAlpha(0.038f)
    private val alphaOwlLp = scaleAlpha(0.09f)
    private val alphaBreathBase = scaleAlpha(0.04f)
    private val alphaBreathRange = scaleAlpha(0.14f) - alphaBreathBase
    private val alphaVelvetLp = scaleAlpha(0.42f)
    private val alphaPageHp = scaleAlpha(0.22f)
    private val alphaFoghornLp = scaleAlpha(0.055f)
    private val alphaCelloLp = scaleAlpha(0.065f)
    private val alphaOmLp = scaleAlpha(0.085f)
    private val alphaIsoLp = scaleAlpha(0.11f)
    private val alphaSurfMin = scaleAlpha(0.015f)
    private val alphaSurfMax = scaleAlpha(0.35f)
    private val counter2s = sampleRate * 2
    private val counter2_5s = (sampleRate * 2.5).toInt()
    private val counter3s = sampleRate * 3

    fun handles(type: SoundType): Boolean = when (type) {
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
        SoundType.SOLFEGGIO_DRIFT -> true
        else -> false
    }

    fun initState(type: SoundType, s: LayerDspState, synth: AmbientSynthesizer) {
        val v = s.sleep
        v.phaseA = if (type == SoundType.BREATH_WAVE_PACER) 0.8 else synth.nextUnitInline() * DspMath.TWO_PI
        v.phaseB = synth.nextUnitInline() * DspMath.TWO_PI
        v.phaseC = synth.nextUnitInline() * DspMath.TWO_PI
        v.phaseD = synth.nextUnitInline() * DspMath.TWO_PI
        v.phaseE = synth.nextUnitInline() * DspMath.TWO_PI
        v.panA = 0.14f + synth.nextUnitInline() * 0.72f
        v.panAL = DspMath.equalPowerPanL(v.panA, 0.85f)
        v.panAR = DspMath.equalPowerPanR(v.panA, 0.85f)
        v.panB = 0.14f + synth.nextUnitInline() * 0.72f
        v.panBL = DspMath.equalPowerPanL(v.panB, 0.90f)
        v.panBR = DspMath.equalPowerPanR(v.panB, 0.90f)
        v.cooldownA = when (type) {
            SoundType.NIGHT_FOREST -> (sampleRate * (2.0 + synth.nextUnitInline() * 6.5)).toInt()
            SoundType.LIBRARY_QUIET -> (sampleRate * (3.0 + synth.nextUnitInline() * 7.5)).toInt()
            SoundType.DISTANT_HARBOR -> (sampleRate * (2.5 + synth.nextUnitInline() * 7.0)).toInt()
            SoundType.TANPURA_DRONE -> 0
            else -> (sampleRate * (0.6 + synth.nextUnitInline() * 2.5)).toInt()
        }
        v.cooldownB = (sampleRate * (0.8 + synth.nextUnitInline() * 3.8)).toInt()
        s.windMod1 = 0.90f + synth.nextUnitInline() * 0.14f
        s.windTarget1 = s.windMod1
        s.windMod2 = 0.86f + synth.nextUnitInline() * 0.18f
        s.windTarget2 = s.windMod2
    }

    fun populateSlot(slot: RenderSlot) {
        val p = slot.primary
        val sec = slot.secondary
        when (slot.type) {
            SoundType.PULSED_PINK_NOISE -> {
                slot.doubleParam1 = twoPiInvSr * (0.10 + p * 0.90)
                slot.coef1 = scaleAlpha(0.14f + sec * 0.42f)
            }
            SoundType.DEEP_BROWN_RUMBLE -> {
                slot.coef1 = scaleAlpha(0.025f + p * 0.18f)
                slot.coef2 = scaleAlpha(0.018f + (1f - sec) * 0.08f)
            }
            SoundType.SOFT_VELVET_NOISE -> {
                val densityHz = 1400f + p * 5200f
                slot.intParam1 = (sampleRate / densityHz).toInt().coerceIn(3, 32)
                slot.coef1 = scaleAlpha(0.08f + sec * 0.45f)
            }
            SoundType.WARM_AMBER_NOISE -> {
                slot.coef1 = scaleAlpha(0.06f + p * 0.34f)
                slot.coef2 = 0.25f + sec * 0.50f
            }
            SoundType.SLEEP_FAN_NOISE -> {
                val centerHz = 210f + p * 260f
                slot.coef1 = (2.0 * sin(PI * centerHz * invSampleRate)).toFloat()
                slot.coef2 = scaleAlpha(0.07f + sec * 0.28f)
            }
            SoundType.RAIN_ON_LEAVES -> {
                slot.coef1 = scaleAlpha(0.16f + p * 0.32f)
                slot.coef2 = (0.00032f + sec * 0.0012f) * probScale
            }
            SoundType.RAIN_ON_WINDOW -> {
                slot.coef1 = scaleAlpha(0.10f + p * 0.22f)
                val glassHz = 950f + sec * 950f
                slot.coef2 = (2.0 * sin(PI * glassHz * invSampleRate)).toFloat()
                slot.coef3 = (0.00022f + sec * 0.0009f) * probScale
            }
            SoundType.MISTY_WATERFALL -> {
                slot.coef1 = scaleAlpha(0.055f + p * 0.16f)
                slot.coef2 = scaleAlpha(0.09f + sec * 0.18f)
                slot.doubleParam1 = DspMath.TWO_PI / (sampleRate * 13.0)
            }
            SoundType.GLACIER_STREAM -> {
                val centerHz = 520f + p * 440f
                slot.coef1 = (2.0 * sin(PI * centerHz * invSampleRate)).toFloat()
                slot.coef2 = (0.00045f + sec * 0.0014f) * probScale
            }
            SoundType.GENTLE_SURF -> {
                slot.doubleParam1 = DspMath.TWO_PI / (sampleRate * (18.0 - p * 8.0))
                slot.coef1 = scaleAlpha(0.06f + sec * 0.22f)
            }
            SoundType.NIGHT_FOREST -> slot.coef1 = scaleAlpha(0.045f + sec * 0.12f)
            SoundType.DESERT_WIND -> {
                val centerHz = 165f + sec * 200f
                slot.coef1 = (2.0 * sin(PI * centerHz * invSampleRate)).toFloat()
                slot.coef2 = 0.18f + p * 0.28f
            }
            SoundType.CEDAR_GROVE -> {
                val centerHz = 230f + sec * 240f
                slot.coef1 = (2.0 * sin(PI * centerHz * invSampleRate)).toFloat()
                slot.coef2 = 0.20f + p * 0.30f
            }
            SoundType.EVENING_MEADOW -> slot.coef1 = scaleAlpha(0.055f + sec * 0.16f)
            SoundType.SNOWFALL_NIGHT -> {
                slot.coef1 = scaleAlpha(0.025f + p * 0.075f)
                slot.coef2 = scaleAlpha(0.04f + sec * 0.10f)
            }
            SoundType.WOMB_AMBIENCE -> {
                val cycle = (sampleRate * 60.0 / (52.0 + p * 24.0)).toInt().coerceAtLeast(sampleRate / 2)
                slot.intParam1 = cycle
                slot.intParam2 = (cycle * 0.25).toInt().coerceAtLeast(1)
                slot.coef1 = scaleAlpha(0.018f + sec * 0.04f)
            }
            SoundType.BOX_FAN -> {
                slot.coef1 = scaleAlpha(0.065f + p * 0.22f)
                slot.doubleParam1 = twoPiInvSr * (58.0 + p * 22.0)
                slot.doubleParam2 = twoPiInvSr * (0.14 + sec * 0.22)
            }
            SoundType.AIR_PURIFIER -> {
                slot.coef1 = scaleAlpha(0.08f + p * 0.24f)
                slot.doubleParam1 = twoPiInvSr * (72.0 + sec * 28.0)
            }
            SoundType.SOFT_HUMIDIFIER -> {
                slot.coef1 = scaleAlpha(0.18f + p * 0.32f)
                slot.doubleParam1 = twoPiInvSr * (82.0 + sec * 24.0)
            }
            SoundType.LIBRARY_QUIET -> slot.coef1 = scaleAlpha(0.045f + sec * 0.11f)
            SoundType.SLEEPER_TRAIN -> {
                slot.coef1 = scaleAlpha(0.028f + (1f - sec) * 0.08f)
                slot.intParam1 = (sampleRate * (2.6 - p * 1.1)).toInt().coerceAtLeast(sampleRate / 2)
            }
            SoundType.DISTANT_HARBOR -> {
                slot.doubleParam1 = DspMath.TWO_PI / (sampleRate * 11.5)
                slot.coef1 = scaleAlpha(0.045f + sec * 0.12f)
            }
            SoundType.DELTA_ISOCHRONIC -> {
                slot.doubleParam1 = twoPiInvSr * (120.0 + sec * 110.0)
                slot.doubleParam2 = twoPiInvSr * (1.0 + p * 3.0)
            }
            SoundType.THETA_ISOCHRONIC -> {
                slot.doubleParam1 = twoPiInvSr * (148.0 + sec * 120.0)
                slot.doubleParam2 = twoPiInvSr * (4.0 + p * 4.0)
            }
            SoundType.SCHUMANN_RESONANCE -> {
                slot.doubleParam1 = twoPiInvSr * (96.0 + sec * 72.0)
                slot.doubleParam2 = twoPiInvSr * 7.83
            }
            SoundType.BREATH_WAVE_PACER -> {
                slot.doubleParam1 = DspMath.TWO_PI / (sampleRate * (14.0 - p * 6.0))
                slot.doubleParam2 = twoPiInvSr * (110.0 + sec * 65.0)
            }
            SoundType.CELLO_DRONE -> {
                val rootHz = 65.41 + p * 32.7
                slot.doubleParam1 = twoPiInvSr * rootHz
                slot.doubleParam2 = twoPiInvSr * (rootHz * 1.4983)
            }
            SoundType.TANPURA_DRONE -> {
                val rootHz = 98.0 + p * 36.0
                slot.doubleParam1 = twoPiInvSr * rootHz
                slot.doubleParam2 = rootHz // stored directly so render never divides per sample
                slot.coef1 = scaleAlpha(0.055f + sec * 0.14f)
            }
            SoundType.LOW_OM_HUM -> {
                slot.doubleParam1 = twoPiInvSr * (108.0 + p * 44.0)
                slot.coef1 = scaleAlpha(0.04f + sec * 0.11f)
            }
            SoundType.SOLFEGGIO_DRIFT -> {
                slot.doubleParam1 = twoPiInvSr * (432.0 + p * (528.0 - 432.0))
                slot.coef1 = scaleAlpha(0.055f + sec * 0.14f)
            }
            else -> Unit
        }
    }

    fun renderBlock(
        slot: RenderSlot,
        synth: AmbientSynthesizer,
        outL: FloatArray,
        outR: FloatArray,
        count: Int
    ) {
        when (slot.type) {
            SoundType.PULSED_PINK_NOISE -> renderPulsedPinkNoise(slot, synth, outL, outR, count)
            SoundType.DEEP_BROWN_RUMBLE -> renderDeepBrownRumble(slot, synth, outL, outR, count)
            SoundType.SOFT_VELVET_NOISE -> renderSoftVelvetNoise(slot, synth, outL, outR, count)
            SoundType.WARM_AMBER_NOISE -> renderWarmAmberNoise(slot, synth, outL, outR, count)
            SoundType.SLEEP_FAN_NOISE -> renderSleepFanNoise(slot, synth, outL, outR, count)
            SoundType.RAIN_ON_LEAVES -> renderRainOnLeaves(slot, synth, outL, outR, count)
            SoundType.RAIN_ON_WINDOW -> renderRainOnWindow(slot, synth, outL, outR, count)
            SoundType.MISTY_WATERFALL -> renderMistyWaterfall(slot, synth, outL, outR, count)
            SoundType.GLACIER_STREAM -> renderGlacierStream(slot, synth, outL, outR, count)
            SoundType.GENTLE_SURF -> renderGentleSurf(slot, synth, outL, outR, count)
            SoundType.NIGHT_FOREST -> renderNightForest(slot, synth, outL, outR, count)
            SoundType.DESERT_WIND -> renderDesertWind(slot, synth, outL, outR, count)
            SoundType.CEDAR_GROVE -> renderCedarGrove(slot, synth, outL, outR, count)
            SoundType.EVENING_MEADOW -> renderEveningMeadow(slot, synth, outL, outR, count)
            SoundType.SNOWFALL_NIGHT -> renderSnowfallNight(slot, synth, outL, outR, count)
            SoundType.WOMB_AMBIENCE -> renderWombAmbience(slot, synth, outL, outR, count)
            SoundType.BOX_FAN -> renderBoxFan(slot, synth, outL, outR, count)
            SoundType.AIR_PURIFIER -> renderAirPurifier(slot, synth, outL, outR, count)
            SoundType.SOFT_HUMIDIFIER -> renderSoftHumidifier(slot, synth, outL, outR, count)
            SoundType.LIBRARY_QUIET -> renderLibraryQuiet(slot, synth, outL, outR, count)
            SoundType.SLEEPER_TRAIN -> renderSleeperTrain(slot, synth, outL, outR, count)
            SoundType.DISTANT_HARBOR -> renderDistantHarbor(slot, synth, outL, outR, count)
            SoundType.DELTA_ISOCHRONIC, SoundType.THETA_ISOCHRONIC -> renderIsochronic(slot, outL, outR, count)
            SoundType.SCHUMANN_RESONANCE -> renderSchumannResonance(slot, outL, outR, count)
            SoundType.BREATH_WAVE_PACER -> renderBreathWavePacer(slot, synth, outL, outR, count)
            SoundType.CELLO_DRONE -> renderCelloDrone(slot, outL, outR, count)
            SoundType.TANPURA_DRONE -> renderTanpuraDrone(slot, synth, outL, outR, count)
            SoundType.LOW_OM_HUM -> renderLowOmHum(slot, outL, outR, count)
            SoundType.SOLFEGGIO_DRIFT -> renderSolfeggioDrift(slot, outL, outR, count)
            else -> {
                outL.fill(0f, 0, count)
                outR.fill(0f, 0, count)
            }
        }
    }

    private fun renderPulsedPinkNoise(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val inc = slot.doubleParam1; val coef = slot.coef1
        val depth = 0.22f + slot.secondary * 0.36f
        var ph = v.phaseA; var lpL = s.lpL; var lpR = s.lpR
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            ph += inc; if (ph >= DspMath.TWO_PI) ph -= DspMath.TWO_PI
            val pulse = 1f - depth * ((1f - DspMath.fastCos(ph)) * 0.5f)
            lpL += (pL - lpL) * coef; lpR += (pR - lpR) * coef
            outL[i] = lpL * pulse * 0.92f; outR[i] = lpR * pulse * 0.92f
        }
        v.phaseA = ph; s.lpL = lpL; s.lpR = lpR
    }

    private fun renderDeepBrownRumble(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val c1 = slot.coef1; val c2 = slot.coef2; val step = brownStepRumble; val dec = decayBrownRumble
        val inc = incRumbleLfo
        var bL = s.brownL; var bR = s.brownR; var lpL = s.lpL; var lpR = s.lpR
        var lp2L = s.lp2L; var lp2R = s.lp2R; var ph = v.phaseA
        for (i in 0 until count) {
            bL = ((bL + step * synth.nextSignedInline()) * dec).coerceIn(-1.4f, 1.4f)
            bR = ((bR + step * synth.nextSignedInline()) * dec).coerceIn(-1.4f, 1.4f)
            lpL += (bL - lpL) * c1; lpR += (bR - lpR) * c1
            lp2L += (lpL - lp2L) * c2; lp2R += (lpR - lp2R) * c2
            ph += inc; if (ph >= DspMath.TWO_PI) ph -= DspMath.TWO_PI
            val breathe = (0.90f + 0.10f * DspMath.fastSin(ph)) * 1.45f
            outL[i] = lp2L * breathe; outR[i] = lp2R * breathe
        }
        s.brownL = bL; s.brownR = bR; s.lpL = lpL; s.lpR = lpR; s.lp2L = lp2L; s.lp2R = lp2R; v.phaseA = ph
    }

    private fun renderSoftVelvetNoise(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val c1 = slot.coef1; val a2 = alphaVelvetLp; val baseInt = slot.intParam1
        var vc = v.velvetCounter; var vi = v.velvetInterval
        var vsL = v.velvetSignL; var vsR = v.velvetSignR
        var lpL = s.lpL; var lpR = s.lpR; var lp2L = s.lp2L; var lp2R = s.lp2R
        for (i in 0 until count) {
            vc++
            if (vc >= vi) {
                vc = 0
                vi = (baseInt * (0.55f + synth.nextUnitInline() * 0.9f)).toInt().coerceAtLeast(2)
                vsL = if (synth.nextUnitInline() < 0.5f) -1f else 1f
                vsR = if (synth.nextUnitInline() < 0.5f) -1f else 1f
            } else {
                vsL = 0f; vsR = 0f
            }
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            lpL += ((vsL * 0.42f + pL * 0.35f) - lpL) * c1
            lpR += ((vsR * 0.42f + pR * 0.35f) - lpR) * c1
            lp2L += (lpL - lp2L) * a2; lp2R += (lpR - lp2R) * a2
            outL[i] = lp2L * 1.25f; outR[i] = lp2R * 1.25f
        }
        v.velvetCounter = vc; v.velvetInterval = vi; v.velvetSignL = vsL; v.velvetSignR = vsR
        s.lpL = lpL; s.lpR = lpR; s.lp2L = lp2L; s.lp2R = lp2R
    }

    private fun renderWarmAmberNoise(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state
        val c1 = slot.coef1; val c2 = slot.coef2; val oneMinusC2 = 1f - c2; val c2Brown = c2 * 0.95f
        val step = brownStepSoft; val dec = decayBrownSoft
        var bL = s.brownL; var bR = s.brownR; var lpL = s.lpL; var lpR = s.lpR
        for (i in 0 until count) {
            val wL = synth.nextSignedInline(); val wR = synth.nextSignedInline()
            val pL = synth.nextPinkLInline(s, wL); val pR = synth.nextPinkRInline(s, wR)
            bL = ((bL + step * wL) * dec).coerceIn(-1.4f, 1.4f)
            bR = ((bR + step * wR) * dec).coerceIn(-1.4f, 1.4f)
            lpL += ((pL * oneMinusC2 + bL * c2Brown) - lpL) * c1
            lpR += ((pR * oneMinusC2 + bR * c2Brown) - lpR) * c1
            outL[i] = lpL * 1.05f; outR[i] = lpR * 1.05f
        }
        s.brownL = bL; s.brownR = bR; s.lpL = lpL; s.lpR = lpR
    }

    private fun renderSleepFanNoise(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state
        val f = slot.coef1; val c2 = slot.coef2
        var bpLowL = s.bpLowL; var bpBandL = s.bpBandL; var bpLowR = s.bpLowR; var bpBandR = s.bpBandR
        var lpL = s.lpL; var lpR = s.lpR
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            bpLowL += f * bpBandL; bpBandL += f * (pL - bpLowL - 0.62f * bpBandL)
            bpLowR += f * bpBandR; bpBandR += f * (pR - bpLowR - 0.62f * bpBandR)
            lpL += ((pL * 0.55f + bpLowL * 0.45f) - lpL) * c2
            lpR += ((pR * 0.55f + bpLowR * 0.45f) - lpR) * c2
            outL[i] = lpL * 1.08f; outR[i] = lpR * 1.08f
        }
        s.bpLowL = bpLowL; s.bpBandL = bpBandL; s.bpLowR = bpLowR; s.bpBandR = bpBandR
        s.lpL = lpL; s.lpR = lpR
    }

    private fun renderRainOnLeaves(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state
        val c1 = slot.coef1; val c2 = slot.coef2; val hpA = alphaHpLeaf; val slow = alphaSlowMod
        val sec = slot.secondary; val dropGainMul = 0.4f + sec * 0.7f
        var preview = slot.previewRequested
        var wc = s.windSampleCounter; var wm = s.windMod1; var wt = s.windTarget1
        var hpL = s.hpL; var hpR = s.hpR; var lpL = s.lpL; var lpR = s.lpR
        var dAmpL = s.dropAmpL; var dAmpR = s.dropAmpR; var dFreq = s.dropFreq; var dChirp = s.dropChirp
        var dPhase = s.dropPhase; var dDec = s.dropDecay; var dInc = dFreq * twoPiInvSr
        for (i in 0 until count) {
            wc++
            if (wc >= counter2s) {
                wc = 0; wt = 0.80f + synth.nextUnitInline() * 0.34f
            }
            wm += (wt - wm) * slow
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            hpL += (pL - hpL) * hpA; hpR += (pR - hpR) * hpA
            lpL += ((pL - hpL * 0.55f) - lpL) * c1; lpR += ((pR - hpR * 0.55f) - lpR) * c1
            if (preview || synth.nextUnitInline() < c2) {
                preview = false
                val pan = 0.05f + synth.nextUnitInline() * 0.90f
                val amp = (0.045f + synth.nextUnitInline() * 0.085f) * dropGainMul
                dAmpL = amp * DspMath.equalPowerPanL(pan, 0.90f)
                dAmpR = amp * DspMath.equalPowerPanR(pan, 0.90f)
                dFreq = 520.0 + synth.nextUnitInline() * 980.0
                dChirp = 1.0 + (0.008 + synth.nextUnitInline() * 0.015) * 0.002 * dtScale
                dInc = dFreq * twoPiInvSr
                dPhase = 0.0
                dDec = scaleDecay(0.988f + synth.nextUnitInline() * 0.007f)
            }
            var dL = 0f; var dR = 0f
            if (dAmpL > 0.0004f || dAmpR > 0.0004f) {
                dPhase += dInc; if (dPhase >= DspMath.TWO_PI) dPhase -= DspMath.TWO_PI
                dFreq = (dFreq * dChirp).coerceIn(120.0, 4200.0)
                dInc = dFreq * twoPiInvSr
                val osc = DspMath.fastSin(dPhase)
                dL = osc * dAmpL; dR = osc * dAmpR
                dAmpL *= dDec; dAmpR *= dDec
            }
            val g = 0.68f * wm
            outL[i] = lpL * g + dL; outR[i] = lpR * g + dR
        }
        s.windSampleCounter = wc; s.windMod1 = wm; s.windTarget1 = wt
        s.hpL = hpL; s.hpR = hpR; s.lpL = lpL; s.lpR = lpR
        s.dropAmpL = dAmpL; s.dropAmpR = dAmpR; s.dropFreq = dFreq
        s.dropPhase = dPhase; s.dropDecay = dDec
    }

    private fun renderRainOnWindow(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state
        val c1 = slot.coef1; val f = slot.coef2; val c3 = slot.coef3; val hpA = alphaHpWindow
        val dropGainMul = 0.4f + slot.secondary * 0.7f; val dDec = decayDropWindow
        var preview = slot.previewRequested
        var hpL = s.hpL; var hpR = s.hpR; var lpL = s.lpL; var lpR = s.lpR
        var bpLowL = s.bpLowL; var bpBandL = s.bpBandL; var bpLowR = s.bpLowR; var bpBandR = s.bpBandR
        var d2AmpL = s.drop2AmpL; var d2AmpR = s.drop2AmpR; var d2Phase = s.drop2Phase
        var d2Inc = s.drop2Freq * twoPiInvSr
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            hpL += (pL - hpL) * hpA; hpR += (pR - hpR) * hpA
            lpL += ((pL - hpL * 0.62f) - lpL) * c1; lpR += ((pR - hpR * 0.62f) - lpR) * c1
            if (preview || synth.nextUnitInline() < c3) {
                preview = false
                val pan = 0.06f + synth.nextUnitInline() * 0.88f
                val amp = (0.055f + synth.nextUnitInline() * 0.09f) * dropGainMul
                d2AmpL = amp * DspMath.equalPowerPanL(pan, 0.92f)
                d2AmpR = amp * DspMath.equalPowerPanR(pan, 0.92f)
                val fHz = 780.0 + synth.nextUnitInline() * 1450.0
                s.drop2Freq = fHz; d2Inc = fHz * twoPiInvSr; d2Phase = 0.0
            }
            var tL = 0f; var tR = 0f
            if (d2AmpL > 0.0004f || d2AmpR > 0.0004f) {
                d2Phase += d2Inc; if (d2Phase >= DspMath.TWO_PI) d2Phase -= DspMath.TWO_PI
                val osc = DspMath.fastSin(d2Phase)
                tL = osc * d2AmpL; tR = osc * d2AmpR
                d2AmpL *= dDec; d2AmpR *= dDec
            }
            bpLowL += f * bpBandL; bpBandL += f * (tL - bpLowL - 0.55f * bpBandL)
            bpLowR += f * bpBandR; bpBandR += f * (tR - bpLowR - 0.55f * bpBandR)
            outL[i] = lpL * 0.72f + bpBandL * 0.65f + tL * 0.55f
            outR[i] = lpR * 0.72f + bpBandR * 0.65f + tR * 0.55f
        }
        s.hpL = hpL; s.hpR = hpR; s.lpL = lpL; s.lpR = lpR
        s.bpLowL = bpLowL; s.bpBandL = bpBandL; s.bpLowR = bpLowR; s.bpBandR = bpBandR
        s.drop2AmpL = d2AmpL; s.drop2AmpR = d2AmpR; s.drop2Phase = d2Phase
    }

    private fun renderMistyWaterfall(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val c1 = slot.coef1; val c2 = slot.coef2; val hpA = alphaHpMist; val inc = slot.doubleParam1
        var ph = v.phaseA; var hpL = s.hpL; var hpR = s.hpR
        var lpL = s.lpL; var lpR = s.lpR; var lp2L = s.lp2L; var lp2R = s.lp2R
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            ph += inc; if (ph >= DspMath.TWO_PI) ph -= DspMath.TWO_PI
            val mist = 0.84f + 0.16f * DspMath.fastSin(ph)
            hpL += (pL - hpL) * hpA; hpR += (pR - hpR) * hpA
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            lp2L += ((pL - hpL) - lp2L) * c2; lp2R += ((pR - hpR) - lp2R) * c2
            outL[i] = (lpL * 0.62f + lp2L * 0.34f) * mist
            outR[i] = (lpR * 0.62f + lp2R * 0.34f) * mist
        }
        v.phaseA = ph; s.hpL = hpL; s.hpR = hpR; s.lpL = lpL; s.lpR = lpR; s.lp2L = lp2L; s.lp2R = lp2R
    }

    private fun renderGlacierStream(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state
        val f = slot.coef1; val c2 = slot.coef2; val gMul = 0.4f + slot.secondary * 0.6f
        val dDec = decayDropGlacier; val chirpMul = glacierChirpMul
        var bpLowL = s.bpLowL; var bpBandL = s.bpBandL; var bpLowR = s.bpLowR; var bpBandR = s.bpBandR
        var d3AmpL = s.drop3AmpL; var d3AmpR = s.drop3AmpR; var d3Phase = s.drop3Phase
        var d3Freq = s.drop3Freq; var d3Inc = d3Freq * twoPiInvSr
        val maxInc = 4200.0 * twoPiInvSr
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            bpLowL += f * bpBandL; bpBandL += f * (pL - bpLowL - 0.52f * bpBandL)
            bpLowR += f * bpBandR; bpBandR += f * (pR - bpLowR - 0.52f * bpBandR)
            if (synth.nextUnitInline() < c2) {
                val pan = 0.08f + synth.nextUnitInline() * 0.84f
                val amp = (0.04f + synth.nextUnitInline() * 0.06f) * gMul
                d3AmpL = amp * DspMath.equalPowerPanL(pan, 0.88f)
                d3AmpR = amp * DspMath.equalPowerPanR(pan, 0.88f)
                d3Freq = 460.0 + synth.nextUnitInline() * 720.0
                d3Inc = d3Freq * twoPiInvSr; d3Phase = 0.0
            }
            var bL = 0f; var bR = 0f
            if (d3AmpL > 0.0004f || d3AmpR > 0.0004f) {
                d3Phase += d3Inc; if (d3Phase >= DspMath.TWO_PI) d3Phase -= DspMath.TWO_PI
                d3Inc = (d3Inc * chirpMul).coerceAtMost(maxInc)
                val osc = DspMath.fastSin(d3Phase)
                bL = osc * d3AmpL; bR = osc * d3AmpR
                d3AmpL *= dDec; d3AmpR *= dDec
            }
            outL[i] = pL * 0.28f + bpBandL * 0.62f + bL
            outR[i] = pR * 0.28f + bpBandR * 0.62f + bR
        }
        s.bpLowL = bpLowL; s.bpBandL = bpBandL; s.bpLowR = bpLowR; s.bpBandR = bpBandR
        s.drop3AmpL = d3AmpL; s.drop3AmpR = d3AmpR; s.drop3Phase = d3Phase
        s.drop3Freq = d3Inc / twoPiInvSr
    }

    private fun renderGentleSurf(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val c1 = slot.coef1; val baseInc = slot.doubleParam1
        var ph = v.phaseA; var lpL = s.lpL; var lpR = s.lpR
        var speedMul = s.swellSpeedMul; var heightMul = s.swellHeightMul
        var i = 0
        while (i < count) {
            val end = (i + CTRL_CHUNK).coerceAtMost(count)
            val wave = (1f - DspMath.fastCos(ph)) * 0.5f
            val shaped = wave * wave * heightMul.toFloat()
            val surfAlpha = (c1 * (0.35f + 0.95f * shaped)).coerceIn(alphaSurfMin, alphaSurfMax)
            val bed = (0.24f + shaped * 0.68f) * 1.1f
            val stepInc = baseInc * speedMul
            for (j in i until end) {
                val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
                val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
                lpL += (pL - lpL) * surfAlpha; lpR += (pR - lpR) * surfAlpha
                outL[j] = lpL * bed; outR[j] = lpR * bed
            }
            ph += stepInc * (end - i)
            if (ph >= DspMath.TWO_PI) {
                ph -= DspMath.TWO_PI
                speedMul = 0.85 + synth.nextUnitInline() * 0.30
                heightMul = 0.84 + synth.nextUnitInline() * 0.28
            }
            i = end
        }
        v.phaseA = ph; s.lpL = lpL; s.lpR = lpR; s.swellSpeedMul = speedMul; s.swellHeightMul = heightMul
    }

    private fun renderNightForest(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val c1 = slot.coef1; val prim = slot.primary; val owlA = alphaOwlLp
        var preview = slot.previewRequested
        var lpL = s.lpL; var lpR = s.lpR; var ph = v.phaseB; var filt = v.filterA
        var env = v.envA; var cd = v.cooldownA; var act = v.activeA; var tot = v.totalA
        var panL = v.panAL; var panR = v.panAR; var incBase = v.freqA * twoPiInvSr
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            if (cd > 0 && !preview) {
                cd--
            } else if (env < 0.002f && (preview || prim > 0.03f)) {
                preview = false
                val pan = 0.08f + synth.nextUnitInline() * 0.84f
                v.panA = pan; panL = DspMath.equalPowerPanL(pan, 0.90f); panR = DspMath.equalPowerPanR(pan, 0.90f)
                v.freqA = 310.0 + synth.nextUnitInline() * 95.0; incBase = v.freqA * twoPiInvSr
                env = 0.08f + synth.nextUnitInline() * 0.06f * (0.4f + prim * 0.7f)
                act = 0; tot = (sampleRate * (1.2 + synth.nextUnitInline() * 0.9)).toInt().coerceAtLeast(1)
                cd = (sampleRate * synth.nextOrganicWait(26.0 - prim * 15.0, 8.0, 52.0)).toInt()
            }
            var owlL = 0f; var owlR = 0f
            if (env > 0.0006f && act < tot) {
                val t = act.toFloat() / tot.toFloat()
                val shape = when {
                    t < 0.26f -> DspMath.fastSin((t / 0.26f) * PI)
                    t < 0.42f -> 0.08f
                    else -> DspMath.fastSin(((t - 0.42f) / 0.58f) * PI) * 0.92f
                }.coerceAtLeast(0f)
                val bend = if (t < 0.26f) 1.0 else if (t < 0.42f) 1.0 - 0.04 * ((t - 0.26f) / 0.16f) else 0.96
                ph += incBase * bend; if (ph >= DspMath.TWO_PI) ph -= DspMath.TWO_PI
                filt += (DspMath.fastSin(ph) * shape * env - filt) * owlA
                owlL = filt * panL; owlR = filt * panR
                act++; if (act >= tot) env = 0f
            }
            outL[i] = lpL * 0.54f + owlL; outR[i] = lpR * 0.54f + owlR
        }
        s.lpL = lpL; s.lpR = lpR; v.phaseB = ph; v.filterA = filt; v.envA = env
        v.cooldownA = cd; v.activeA = act; v.totalA = tot; v.panAL = panL; v.panAR = panR
    }

    private fun renderDesertWind(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state
        val baseF = slot.coef1; val q = slot.coef2; val slow = alphaSlowMod
        var wc = s.windSampleCounter; var wm1 = s.windMod1; var wm2 = s.windMod2
        var wt1 = s.windTarget1; var wt2 = s.windTarget2
        var bpLowL = s.bpLowL; var bpBandL = s.bpBandL; var bpLowR = s.bpLowR; var bpBandR = s.bpBandR
        var i = 0
        while (i < count) {
            val end = (i + CTRL_CHUNK).coerceAtMost(count)
            val f = (baseF * (0.72f + 0.48f * wm1)).coerceIn(0.02f, 0.45f)
            for (j in i until end) {
                wc++
                if (wc >= counter3s) {
                    wc = 0
                    wt1 = 0.42f + synth.nextUnitInline() * 0.58f
                    wt2 = 0.38f + synth.nextUnitInline() * 0.56f
                }
                wm1 += (wt1 - wm1) * slow; wm2 += (wt2 - wm2) * slow
                val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
                val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
                bpLowL += f * bpBandL; bpBandL += f * (pL - bpLowL - q * bpBandL)
                bpLowR += f * bpBandR; bpBandR += f * (pR - bpLowR - q * bpBandR)
                outL[j] = (bpBandL * 0.72f + pL * 0.22f) * wm1
                outR[j] = (bpBandR * 0.72f + pR * 0.22f) * wm2
            }
            i = end
        }
        s.windSampleCounter = wc; s.windMod1 = wm1; s.windMod2 = wm2; s.windTarget1 = wt1; s.windTarget2 = wt2
        s.bpLowL = bpLowL; s.bpBandL = bpBandL; s.bpLowR = bpLowR; s.bpBandR = bpBandR
    }

    private fun renderCedarGrove(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state
        val baseF = slot.coef1; val q = slot.coef2; val med = alphaMedMod
        var wc = s.windSampleCounter; var wm1 = s.windMod1; var wm2 = s.windMod2
        var wt1 = s.windTarget1; var wt2 = s.windTarget2
        var bpLowL = s.bpLowL; var bpBandL = s.bpBandL; var bpLowR = s.bpLowR; var bpBandR = s.bpBandR
        var i = 0
        while (i < count) {
            val end = (i + CTRL_CHUNK).coerceAtMost(count)
            val f = (baseF * (0.80f + 0.35f * wm1)).coerceIn(0.02f, 0.48f)
            for (j in i until end) {
                wc++
                if (wc >= counter2_5s) {
                    wc = 0
                    wt1 = 0.48f + synth.nextUnitInline() * 0.54f
                    wt2 = 0.46f + synth.nextUnitInline() * 0.52f
                }
                wm1 += (wt1 - wm1) * med; wm2 += (wt2 - wm2) * med
                val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
                val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
                bpLowL += f * bpBandL; bpBandL += f * (pL - bpLowL - q * bpBandL)
                bpLowR += f * bpBandR; bpBandR += f * (pR - bpLowR - q * bpBandR)
                outL[j] = (bpLowL * 0.38f + bpBandL * 0.56f) * wm1
                outR[j] = (bpLowR * 0.38f + bpBandR * 0.56f) * wm2
            }
            i = end
        }
        s.windSampleCounter = wc; s.windMod1 = wm1; s.windMod2 = wm2; s.windTarget1 = wt1; s.windTarget2 = wt2
        s.bpLowL = bpLowL; s.bpBandL = bpBandL; s.bpLowR = bpLowR; s.bpBandR = bpBandR
    }

    private fun renderEveningMeadow(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val c1 = slot.coef1; val prim = slot.primary; val chirpActive = prim > 0.03f
        val baseGain = 0.022f * prim
        var lpL = s.lpL; var lpR = s.lpR; var ph = v.phaseC; var cd = v.cooldownB
        var act = v.activeA; var tot = v.totalA; var inc = v.freqB * twoPiInvSr
        var panL = v.panBL; var panR = v.panBR
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            if (cd > 0) {
                cd--
            } else if (chirpActive) {
                val pan = 0.08f + synth.nextUnitInline() * 0.84f
                v.panB = pan; panL = DspMath.equalPowerPanL(pan, 0.90f); panR = DspMath.equalPowerPanR(pan, 0.90f)
                v.freqB = 3450.0 + synth.nextUnitInline() * 580.0; inc = v.freqB * twoPiInvSr
                act = 0; tot = (sampleRate * (0.28 + synth.nextUnitInline() * 0.25)).toInt().coerceAtLeast(1)
                cd = (sampleRate * synth.nextOrganicWait(4.8 - prim * 3.0, 1.4, 12.0)).toInt()
            }
            var cL = 0f; var cR = 0f
            if (act < tot && chirpActive) {
                val t = act.toFloat() / tot.toFloat()
                val env = DspMath.fastSin(t * PI) * (0.55f + 0.45f * DspMath.fastSin(t * DspMath.TWO_PI * 3.0))
                ph += inc; if (ph >= DspMath.TWO_PI) ph -= DspMath.TWO_PI
                val raw = DspMath.fastSin(ph) * env * baseGain
                cL = raw * panL; cR = raw * panR
                act++
            }
            outL[i] = lpL * 0.56f + cL; outR[i] = lpR * 0.56f + cR
        }
        s.lpL = lpL; s.lpR = lpR; v.phaseC = ph; v.cooldownB = cd; v.activeA = act; v.totalA = tot
        v.panBL = panL; v.panBR = panR
    }

    private fun renderSnowfallNight(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val c1 = slot.coef1; val a2 = alphaSnowLp; val inc = incSnowLfo
        var lpL = s.lpL; var lpR = s.lpR; var lp2L = s.lp2L; var lp2R = s.lp2R; var ph = v.phaseA
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            lp2L += (lpL - lp2L) * a2; lp2R += (lpR - lp2R) * a2
            ph += inc; if (ph >= DspMath.TWO_PI) ph -= DspMath.TWO_PI
            val hush = (0.86f + 0.14f * DspMath.fastSin(ph)) * 0.88f
            outL[i] = lp2L * hush; outR[i] = lp2R * hush
        }
        s.lpL = lpL; s.lpR = lpR; s.lp2L = lp2L; s.lp2R = lp2R; v.phaseA = ph
    }

    private fun renderWombAmbience(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val c1 = slot.coef1; val cycLen = slot.intParam1; val dubOff = slot.intParam2
        val beatGain = 0.35f + slot.secondary * 0.70f
        val step = brownStepSoft; val decB = decayBrownSoft
        val decLub = decayWombLub; val decDub = decayWombDub; val lpWomb = alphaWombLp
        val incA = incWombLub; val incB = incWombDub
        var preview = slot.previewRequested
        var bL = s.brownL; var bR = s.brownR; var lpL = s.lpL; var lpR = s.lpR
        var cc = s.cycleCounter; var envA = v.envA; var envB = v.envB
        var phA = v.phaseA; var phB = v.phaseB; var filt = v.filterA
        for (i in 0 until count) {
            bL = ((bL + step * synth.nextSignedInline()) * decB).coerceIn(-1.2f, 1.2f)
            bR = ((bR + step * synth.nextSignedInline()) * decB).coerceIn(-1.2f, 1.2f)
            lpL += (bL - lpL) * c1; lpR += (bR - lpR) * c1
            cc++
            if (preview || cc >= cycLen) {
                preview = false; cc = 0; envA = 0.55f * beatGain
            }
            if (cc == dubOff) envB = 0.36f * beatGain
            phA += incA; phB += incB
            if (phA >= DspMath.TWO_PI) phA -= DspMath.TWO_PI
            if (phB >= DspMath.TWO_PI) phB -= DspMath.TWO_PI
            val pulse = DspMath.fastSin(phA) * envA + DspMath.fastSin(phB) * envB
            envA *= decLub; envB *= decDub
            filt += (pulse - filt) * lpWomb
            val fScaled = filt * 0.65f
            outL[i] = lpL * 0.78f + fScaled; outR[i] = lpR * 0.78f + fScaled
        }
        s.brownL = bL; s.brownR = bR; s.lpL = lpL; s.lpR = lpR
        s.cycleCounter = cc; v.envA = envA; v.envB = envB; v.phaseA = phA; v.phaseB = phB; v.filterA = filt
    }

    private fun renderBoxFan(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val c1 = slot.coef1; val incA = slot.doubleParam1; val incB = slot.doubleParam2
        val oscAmp = 0.24f * slot.secondary
        var phA = v.phaseA; var phB = v.phaseB; var lpL = s.lpL; var lpR = s.lpR
        var i = 0
        while (i < count) {
            val end = (i + CTRL_CHUNK).coerceAtMost(count)
            val oscPan = 0.5f + oscAmp * DspMath.fastSin(phB)
            val panL = 0.78f + 0.22f * DspMath.equalPowerPanL(oscPan, 0.72f)
            val panR = 0.78f + 0.22f * DspMath.equalPowerPanR(oscPan, 0.72f)
            for (j in i until end) {
                val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
                val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
                phA += incA; if (phA >= DspMath.TWO_PI) phA -= DspMath.TWO_PI
                val motor = DspMath.fastSin(phA) * 0.055f
                lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
                outL[j] = (lpL * 0.85f + motor) * panL
                outR[j] = (lpR * 0.85f + motor) * panR
            }
            phB += incB * (end - i); if (phB >= DspMath.TWO_PI) phB -= DspMath.TWO_PI
            i = end
        }
        v.phaseA = phA; v.phaseB = phB; s.lpL = lpL; s.lpR = lpR
    }

    private fun renderAirPurifier(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val c1 = slot.coef1; val hpA = alphaHpPurifier; val inc = slot.doubleParam1
        val humScale = 0.03f * slot.secondary
        var hpL = s.hpL; var hpR = s.hpR; var lpL = s.lpL; var lpR = s.lpR; var ph = v.phaseA
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            hpL += (pL - hpL) * hpA; hpR += (pR - hpR) * hpA
            lpL += ((pL - hpL * 0.5f) - lpL) * c1; lpR += ((pR - hpR * 0.5f) - lpR) * c1
            ph += inc; if (ph >= DspMath.TWO_PI) ph -= DspMath.TWO_PI
            val hum = DspMath.fastSin(ph) * humScale
            outL[i] = lpL * 0.74f + hum; outR[i] = lpR * 0.74f + hum
        }
        s.hpL = hpL; s.hpR = hpR; s.lpL = lpL; s.lpR = lpR; v.phaseA = ph
    }

    private fun renderSoftHumidifier(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val c1 = slot.coef1; val hpA = alphaHpHumidifier; val inc = slot.doubleParam1
        val humScale = 0.038f * slot.secondary
        var hpL = s.hpL; var hpR = s.hpR; var lpL = s.lpL; var lpR = s.lpR; var ph = v.phaseA
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            hpL += (pL - hpL) * hpA; hpR += (pR - hpR) * hpA
            lpL += (hpL - lpL) * c1; lpR += (hpR - lpR) * c1
            ph += inc; if (ph >= DspMath.TWO_PI) ph -= DspMath.TWO_PI
            val hum = DspMath.fastSin(ph) * humScale
            outL[i] = lpL * 0.48f + pL * 0.16f + hum
            outR[i] = lpR * 0.48f + pR * 0.16f + hum
        }
        s.hpL = hpL; s.hpR = hpR; s.lpL = lpL; s.lpR = lpR; v.phaseA = ph
    }

    private fun renderLibraryQuiet(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val c1 = slot.coef1; val prim = slot.primary
        val pStep = pageSweepStep; val pHp = alphaPageHp; val pDec = decayPageRustle
        var preview = slot.previewRequested
        var lpL = s.lpL; var lpR = s.lpR; var cd = v.cooldownA; var env = v.envA
        var sweep = v.pageSweep; var filt = v.filterA; var panL = v.panAL; var panR = v.panAR
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            if (cd > 0 && !preview) {
                cd--
            } else if (env < 0.002f && (preview || prim > 0.03f)) {
                preview = false
                val pan = 0.12f + synth.nextUnitInline() * 0.76f
                v.panA = pan; panL = DspMath.equalPowerPanL(pan, 0.85f); panR = DspMath.equalPowerPanR(pan, 0.85f)
                env = 0.14f + synth.nextUnitInline() * 0.08f
                sweep = 0f
                cd = (sampleRate * synth.nextOrganicWait(22.0 - prim * 12.0, 6.0, 48.0)).toInt()
            }
            var pgL = 0f; var pgR = 0f
            if (env > 0.001f) {
                sweep += pStep
                val bell = DspMath.fastSin(sweep.coerceAtMost(1f) * PI)
                val n = synth.nextSignedInline()
                filt += (n - filt) * pHp
                val raw = (n - filt) * 0.28f * bell * env
                pgL = raw * panL; pgR = raw * panR
                env *= pDec
            }
            outL[i] = lpL * 0.42f + pgL; outR[i] = lpR * 0.42f + pgR
        }
        s.lpL = lpL; s.lpR = lpR; v.cooldownA = cd; v.envA = env
        v.pageSweep = sweep; v.filterA = filt; v.panAL = panL; v.panAR = panR
    }

    private fun renderSleeperTrain(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state
        val c1 = slot.coef1; val baseCyc = slot.intParam1; val step = brownStepSoft
        val decB = decayBrownSoft; val lpS = alphaSleeperLp; val decR = decayRail
        var bL = s.brownL; var bR = s.brownR; var lpL = s.lpL; var lpR = s.lpR
        var lp2L = s.lp2L; var rCount = s.railSampleCounter; var rNext = s.railNextCycleSamples
        var rGap = s.railNextGapSamples; var rEnv = s.railPulseEnv
        for (i in 0 until count) {
            bL = ((bL + step * synth.nextSignedInline()) * decB).coerceIn(-1.4f, 1.4f)
            bR = ((bR + step * synth.nextSignedInline()) * decB).coerceIn(-1.4f, 1.4f)
            lpL += (bL - lpL) * c1; lpR += (bR - lpR) * c1
            rCount++
            if (rCount >= rNext) {
                rCount = 0
                rNext = (baseCyc * (0.88 + synth.nextUnitInline() * 0.28)).toInt().coerceAtLeast(sampleRate / 2)
                rGap = (sampleRate * (0.16 + synth.nextUnitInline() * 0.08)).toInt()
                rEnv = 0.22f + synth.nextUnitInline() * 0.14f
            } else if (rCount == rGap) {
                rEnv = 0.18f + synth.nextUnitInline() * 0.12f
            }
            lp2L += (rEnv - lp2L) * lpS; rEnv *= decR
            outL[i] = lpL * 0.88f + lp2L * 0.28f; outR[i] = lpR * 0.88f + lp2L * 0.26f
        }
        s.brownL = bL; s.brownR = bR; s.lpL = lpL; s.lpR = lpR
        s.lp2L = lp2L; s.railSampleCounter = rCount; s.railNextCycleSamples = rNext
        s.railNextGapSamples = rGap; s.railPulseEnv = rEnv
    }

    private fun renderDistantHarbor(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val c1 = slot.coef1; val incA = slot.doubleParam1; val prim = slot.primary
        val atk = alphaFoghornAtk; val lpF = alphaFoghornLp; val decF = decayFoghorn
        var preview = slot.previewRequested
        var lpL = s.lpL; var lpR = s.lpR; var phA = v.phaseA; var phB = v.phaseB; var phC = v.phaseC
        var cd = v.cooldownA; var env = v.envA; var tgt = v.targetEnvA; var filt = v.filterA
        var panL = v.panAL; var panR = v.panAR; var incB = v.freqA * twoPiInvSr; var incC = incB * 1.498
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            phA += incA; if (phA >= DspMath.TWO_PI) phA -= DspMath.TWO_PI
            val lap = (0.55f + 0.45f * DspMath.fastSin(phA)) * 0.68f
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            if (cd > 0 && !preview) {
                cd--
            } else if (env < 0.002f && tgt <= 0.002f && (preview || prim > 0.03f)) {
                preview = false
                val pan = 0.10f + synth.nextUnitInline() * 0.80f
                v.panA = pan; panL = DspMath.equalPowerPanL(pan, 0.85f); panR = DspMath.equalPowerPanR(pan, 0.85f)
                v.freqA = 88.0 + synth.nextUnitInline() * 24.0; incB = v.freqA * twoPiInvSr; incC = incB * 1.498
                tgt = 0.07f + synth.nextUnitInline() * 0.05f * (0.4f + prim * 0.7f)
                cd = (sampleRate * synth.nextOrganicWait(32.0 - prim * 18.0, 12.0, 62.0)).toInt()
            }
            if (tgt > 0.002f) {
                env += (tgt - env) * atk; if (env >= tgt * 0.94f) tgt = 0f
            }
            var fhL = 0f; var fhR = 0f
            if (env > 0.0005f) {
                phB += incB; phC += incC
                if (phB >= DspMath.TWO_PI) phB -= DspMath.TWO_PI
                if (phC >= DspMath.TWO_PI) phC -= DspMath.TWO_PI
                val raw = (DspMath.fastSin(phB) * 0.75f + DspMath.fastSin(phC) * 0.25f) * env
                filt += (raw - filt) * lpF
                fhL = filt * panL; fhR = filt * panR
                if (tgt <= 0.002f) env *= decF
            }
            outL[i] = lpL * lap + fhL; outR[i] = lpR * lap + fhR
        }
        s.lpL = lpL; s.lpR = lpR; v.phaseA = phA; v.phaseB = phB; v.phaseC = phC
        v.cooldownA = cd; v.envA = env; v.targetEnvA = tgt; v.filterA = filt; v.panAL = panL; v.panAR = panR
    }

    private fun renderIsochronic(slot: RenderSlot, outL: FloatArray, outR: FloatArray, count: Int) {
        val v = slot.state.sleep
        val incA = slot.doubleParam1; val incB = slot.doubleParam2; val lpI = alphaIsoLp
        var phA = v.phaseA; var phB = v.phaseB; var filt = v.filterA
        for (i in 0 until count) {
            phA += incA; phB += incB
            if (phA >= DspMath.TWO_PI) phA -= DspMath.TWO_PI
            if (phB >= DspMath.TWO_PI) phB -= DspMath.TWO_PI
            val pulse = 0.20f + 0.80f * ((1f - DspMath.fastCos(phB)) * 0.5f)
            val carrier = DspMath.fastSin(phA) * 0.20f + DspMath.fastSin(phA * 2.0) * 0.04f
            filt += (carrier * pulse - filt) * lpI
            outL[i] = filt; outR[i] = filt
        }
        v.phaseA = phA; v.phaseB = phB; v.filterA = filt
    }

    private fun renderSchumannResonance(slot: RenderSlot, outL: FloatArray, outR: FloatArray, count: Int) {
        val v = slot.state.sleep
        val incA = slot.doubleParam1; val incB = slot.doubleParam2; val incC = incSchumannLfo
        val depth = 0.20f + slot.primary * 0.45f; val lpO = alphaOmLp
        var phA = v.phaseA; var phB = v.phaseB; var phC = v.phaseC; var filt = v.filterA
        for (i in 0 until count) {
            phA += incA; phB += incB; phC += incC
            if (phA >= DspMath.TWO_PI) phA -= DspMath.TWO_PI
            if (phB >= DspMath.TWO_PI) phB -= DspMath.TWO_PI
            if (phC >= DspMath.TWO_PI) phC -= DspMath.TWO_PI
            val mod = 1f - depth * ((1f - DspMath.fastCos(phB)) * 0.5f)
            val shimmer = 0.88f + 0.12f * DspMath.fastSin(phC)
            val raw = (DspMath.fastSin(phA) * 0.18f + DspMath.fastSin(phA * 1.5) * 0.08f) * mod * shimmer
            filt += (raw - filt) * lpO
            outL[i] = filt; outR[i] = filt * 0.98f
        }
        v.phaseA = phA; v.phaseB = phB; v.phaseC = phC; v.filterA = filt
    }

    private fun renderBreathWavePacer(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val s = slot.state; val v = s.sleep
        val incA = slot.doubleParam1; val incB = slot.doubleParam2; val incC = incB * 1.498
        val bBase = alphaBreathBase; val bRange = alphaBreathRange
        var phA = v.phaseA; var phB = v.phaseB; var phC = v.phaseC; var lpL = s.lpL; var lpR = s.lpR
        for (i in 0 until count) {
            phA += incA; phB += incB; phC += incC
            if (phA >= DspMath.TWO_PI) phA -= DspMath.TWO_PI
            if (phB >= DspMath.TWO_PI) phB -= DspMath.TWO_PI
            if (phC >= DspMath.TWO_PI) phC -= DspMath.TWO_PI
            val wave = (1f - DspMath.fastCos(phA)) * 0.5f
            val shaped = wave * wave
            val pL = synth.nextPinkLInline(s, synth.nextSignedInline())
            val pR = synth.nextPinkRInline(s, synth.nextSignedInline())
            val breathLp = bBase + shaped * bRange
            lpL += (pL - lpL) * breathLp; lpR += (pR - lpR) * breathLp
            val chord = (DspMath.fastSin(phB) * 0.10f + DspMath.fastSin(phC) * 0.07f) * (0.25f + shaped * 0.75f)
            val noiseG = 0.08f + shaped * 0.24f
            outL[i] = chord + lpL * noiseG; outR[i] = chord + lpR * noiseG
        }
        v.phaseA = phA; v.phaseB = phB; v.phaseC = phC; s.lpL = lpL; s.lpR = lpR
    }

    private fun renderCelloDrone(slot: RenderSlot, outL: FloatArray, outR: FloatArray, count: Int) {
        val v = slot.state.sleep
        val incA = slot.doubleParam1; val incB = slot.doubleParam2; val incC = incCelloLfo
        val toneGain = 0.65f + slot.secondary * 0.55f; val lpC = alphaCelloLp
        var phA = v.phaseA; var phB = v.phaseB; var phC = v.phaseC; var filt = v.filterA
        for (i in 0 until count) {
            phA += incA; phB += incB; phC += incC
            if (phA >= DspMath.TWO_PI) phA -= DspMath.TWO_PI
            if (phB >= DspMath.TWO_PI) phB -= DspMath.TWO_PI
            if (phC >= DspMath.TWO_PI) phC -= DspMath.TWO_PI
            val sLfo = DspMath.fastSin(phC)
            val bow = (0.74f + 0.26f * sLfo) * toneGain
            val raw = (DspMath.fastSin(phA) * 0.14f + DspMath.fastSin(phA * 2.0) * 0.065f +
                DspMath.fastSin(phB) * 0.10f + DspMath.fastSin(phB * 2.0) * 0.04f) * bow
            filt += (raw - filt) * lpC
            val spread = 0.015f * sLfo
            outL[i] = filt * (1f + spread); outR[i] = filt * (1f - spread)
        }
        v.phaseA = phA; v.phaseB = phB; v.phaseC = phC; v.filterA = filt
    }

    private fun renderTanpuraDrone(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val v = slot.state.sleep
        val incC = slot.doubleParam1; val baseFreq = slot.doubleParam2; val c1 = slot.coef1
        val atk = alphaTanpuraAtk; val dec = decayTanpura
        var phA = v.phaseA; var phB = v.phaseB; var phC = v.phaseC
        var cd = v.cooldownA; var env = v.envA; var tgt = v.targetEnvA; var filt = v.filterA
        var step = v.tanpuraStep; var panL = v.panAL; var panR = v.panAR
        var incA = v.freqA * twoPiInvSr; var incB = incA * 2.002
        for (i in 0 until count) {
            if (cd > 0) {
                cd--
            } else {
                v.freqA = baseFreq * TANPURA_RATIOS[step and 3]
                step = (step + 1) and 3
                incA = v.freqA * twoPiInvSr; incB = incA * 2.002
                tgt = 0.14f
                val pan = 0.32f + synth.nextUnitInline() * 0.36f
                v.panA = pan; panL = DspMath.equalPowerPanL(pan, 0.55f); panR = DspMath.equalPowerPanR(pan, 0.55f)
                cd = (sampleRate * (1.85 + synth.nextUnitInline() * 0.55)).toInt()
            }
            if (tgt > 0.002f) {
                env += (tgt - env) * atk; if (env >= tgt * 0.94f) tgt = 0f
            } else {
                env *= dec
            }
            phA += incA; phB += incB; phC += incC
            if (phA >= DspMath.TWO_PI) phA -= DspMath.TWO_PI
            if (phB >= DspMath.TWO_PI) phB -= DspMath.TWO_PI
            if (phC >= DspMath.TWO_PI) phC -= DspMath.TWO_PI
            val raw = (DspMath.fastSin(phA) * 0.70f + DspMath.fastSin(phB) * 0.30f) * env +
                DspMath.fastSin(phC) * 0.042f
            filt += (raw - filt) * c1
            outL[i] = filt * panL; outR[i] = filt * panR
        }
        v.phaseA = phA; v.phaseB = phB; v.phaseC = phC; v.cooldownA = cd
        v.envA = env; v.targetEnvA = tgt; v.filterA = filt; v.tanpuraStep = step
        v.panAL = panL; v.panAR = panR
    }

    private fun renderLowOmHum(slot: RenderSlot, outL: FloatArray, outR: FloatArray, count: Int) {
        val v = slot.state.sleep
        val incA = slot.doubleParam1; val incB = incOmLfo; val c1 = slot.coef1
        var phA = v.phaseA; var phB = v.phaseB; var filt = v.filterA
        for (i in 0 until count) {
            phA += incA; phB += incB
            if (phA >= DspMath.TWO_PI) phA -= DspMath.TWO_PI
            if (phB >= DspMath.TWO_PI) phB -= DspMath.TWO_PI
            val swell = 0.78f + 0.22f * DspMath.fastSin(phB)
            val raw = (DspMath.fastSin(phA) * 0.18f + DspMath.fastSin(phA * 2.0) * 0.075f +
                DspMath.fastSin(phA * 3.0) * 0.032f) * swell
            filt += (raw - filt) * c1
            outL[i] = filt; outR[i] = filt * 0.99f
        }
        v.phaseA = phA; v.phaseB = phB; v.filterA = filt
    }

    private fun renderSolfeggioDrift(slot: RenderSlot, outL: FloatArray, outR: FloatArray, count: Int) {
        val v = slot.state.sleep
        val incA = slot.doubleParam1; val incB = incA * 0.5; val incC = incSolfeggioLfo; val c1 = slot.coef1
        var phA = v.phaseA; var phB = v.phaseB; var phC = v.phaseC; var fL = v.filterA; var fR = v.filterB
        for (i in 0 until count) {
            phA += incA; phB += incB; phC += incC
            if (phA >= DspMath.TWO_PI) phA -= DspMath.TWO_PI
            if (phB >= DspMath.TWO_PI) phB -= DspMath.TWO_PI
            if (phC >= DspMath.TWO_PI) phC -= DspMath.TWO_PI
            val bloom = 0.65f + 0.35f * DspMath.fastSin(phC)
            val rawL = (DspMath.fastSin(phA) * 0.11f + DspMath.fastSin(phB) * 0.12f) * bloom
            val rawR = (DspMath.fastSin(phA + 0.18) * 0.11f + DspMath.fastSin(phB - 0.12) * 0.12f) * bloom
            fL += (rawL - fL) * c1; fR += (rawR - fR) * c1
            outL[i] = fL; outR[i] = fR
        }
        v.phaseA = phA; v.phaseB = phB; v.phaseC = phC; v.filterA = fL; v.filterB = fR
    }
}
