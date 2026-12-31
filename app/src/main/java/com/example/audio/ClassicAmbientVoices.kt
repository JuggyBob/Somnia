package com.example.audio

import com.example.model.SoundType
import kotlin.math.PI

/**
 * Compact, block-rendered DSP voices for the 35 classic ambient, color-noise, nature,
 * cozy/travel, meditative, and binaural soundscapes.
 *
 * Every voice renders into L1-resident scratch arrays inside a small private method
 * (< 1.5 KB bytecode) so HotSpot C2 and Android ART compile every hot loop natively
 * without hitting huge-method compilation limits.
 */
internal class ClassicAmbientVoices(
    private val sampleRate: Int,
    private val voices: AmbientDspVoices
) {
    private companion object {
        const val CTRL_CHUNK = 64
        val BOWL_NOTES = doubleArrayOf(196.0, 216.0, 228.0, 243.0, 256.0, 270.0, 288.0, 324.0)
        val CHIME_NOTES = doubleArrayOf(523.25, 587.33, 659.25, 783.99, 880.0, 987.77, 1046.50, 1174.66)
    }

    private val dtScale = voices.dtScale
    private val dtScaleF = voices.dtScaleF
    private val brownRmsScale = voices.brownRmsScale
    private val invSampleRate = voices.invSampleRate
    private val twoPiInvSr = voices.twoPiInvSr
    private val probScale = voices.probScale

    private fun scaleAlpha(alpha44100: Float): Float =
        DspMath.scaleAlpha(alpha44100, sampleRate, dtScale)

    private fun scaleDecay(decay44100: Float): Float =
        DspMath.scaleDecay(decay44100, sampleRate, dtScale)

    // Precomputed brown-noise leaky integrator steps and reciprocals (eliminates per-sample FDIV)
    private val step016 = 0.016f * dtScaleF
    private val invStep016 = 1f / (1f + step016)
    private val step018 = 0.018f * dtScaleF
    private val invStep018 = 1f / (1f + step018)
    private val pinkBrownStep = voices.pinkBrownStep
    private val invPinkBrownStep = voices.invPinkBrownStep
    private val step021 = 0.021f * dtScaleF
    private val invStep021 = 1f / (1f + step021)
    private val step022 = voices.step022
    private val invStep022 = voices.invStep022
    private val brownStep = 0.024f * dtScaleF
    private val invBrownStep = 1f / (1f + brownStep)
    private val step025 = voices.step025
    private val invStep025 = voices.invStep025
    private val step028 = 0.028f * dtScaleF
    private val invStep028 = 1f / (1f + step028)

    // Pre-scaled sample-rate-invariant exponential decay constants
    private val decayDropPellet2 = scaleDecay(0.986f)
    private val decayCrackleFire = scaleDecay(0.986f)
    private val decayCrackleLeaves = scaleDecay(0.9965f)
    private val decayCracklePellet = scaleDecay(0.985f)
    private val decayRailPulse = scaleDecay(0.9982f)
    private val decayLub = scaleDecay(0.99905f)
    private val decayDub = scaleDecay(0.99885f)
    private val decayTick = scaleDecay(0.9942f)
    private val decayTickTransient = scaleDecay(0.960f)
    private val decayBowlDamp = scaleDecay(0.99945f)

    // Pre-scaled filter & envelope coefficients
    private val alphaHpRain = scaleAlpha(0.008f)
    private val alphaHpLightRain = scaleAlpha(0.012f)
    private val alphaHpThunder = scaleAlpha(0.009f)
    private val alphaHpDownpour = scaleAlpha(0.005f)
    private val alphaHpWaterfall = scaleAlpha(0.06f)
    private val alphaSleetHp = scaleAlpha(0.22f)
    private val alphaWindMod1 = scaleAlpha(0.000045f)
    private val alphaWindMod2 = scaleAlpha(0.000060f)
    private val alphaDownpourMod = scaleAlpha(0.00012f)
    private val alphaBlizzardMod1 = scaleAlpha(0.000055f)
    private val alphaBlizzardMod2 = scaleAlpha(0.000075f)
    private val alphaLeavesMod1 = scaleAlpha(0.00010f)
    private val alphaLeavesMod2 = scaleAlpha(0.00014f)
    private val alphaHeartbeatLp = scaleAlpha(0.032f)
    private val alphaSpaceshipLp = scaleAlpha(0.05f)
    private val alphaPelletLp1 = scaleAlpha(0.09f)
    private val alphaPelletLp2 = scaleAlpha(0.065f)
    private val alphaPelletAuger = scaleAlpha(0.00018f)
    private val alphaFrogLp = scaleAlpha(0.085f)
    private val alphaWindChimesAir = scaleAlpha(0.08f)
    private val alphaBinauralFreq = scaleAlpha(0.002f)
    private val alphaWarmDroneMin = scaleAlpha(0.01f)
    private val alphaWarmDroneMax = scaleAlpha(0.35f)

    // Precomputed fixed-frequency phase increments
    private val incSwell022 = twoPiInvSr * 0.022
    private val incSwell025 = twoPiInvSr * 0.025
    private val incSwell030 = twoPiInvSr * 0.030
    private val incSwell032 = twoPiInvSr * 0.032
    private val incHrv = twoPiInvSr * 0.14
    private val incDrone1 = twoPiInvSr * 110.0
    private val incDrone2 = twoPiInvSr * 164.81
    private val incDrone3 = twoPiInvSr * 220.45
    private val incDrone4 = twoPiInvSr * 219.55
    private val incDrone5 = twoPiInvSr * 246.94
    private val incDrone6 = twoPiInvSr * 329.63
    private val incSpaceshipShimmer = twoPiInvSr * 0.2

    private val counter72ms = (sampleRate * 3200 / 44100).coerceAtLeast(1)
    private val counter80ms = (sampleRate * 3600 / 44100).coerceAtLeast(1)
    private val counter100ms = (sampleRate / 10).coerceAtLeast(1)
    private val doubleGapSamples = (sampleRate * 0.16).toInt().coerceAtLeast(1)

    fun handles(type: SoundType): Boolean = when (type) {
        SoundType.WHITE_NOISE,
        SoundType.PINK_NOISE,
        SoundType.BROWN_NOISE,
        SoundType.BLUE_NOISE,
        SoundType.VIOLET_NOISE,
        SoundType.GRAY_NOISE,
        SoundType.GREEN_NOISE,
        SoundType.RAIN,
        SoundType.LIGHT_RAIN,
        SoundType.DISTANT_THUNDER,
        SoundType.OCEAN_WAVES,
        SoundType.FLOWING_STREAM,
        SoundType.WIND,
        SoundType.NIGHT_AMBIENCE,
        SoundType.FIRE,
        SoundType.FAN_HUM,
        SoundType.TRAIN_CABIN,
        SoundType.RAIN_ON_ROOF,
        SoundType.HEAVY_DOWNPOUR,
        SoundType.WATERFALL,
        SoundType.BLIZZARD_WIND,
        SoundType.RUSTLING_LEAVES,
        SoundType.POND_FROGS,
        SoundType.SUMMER_CICADAS,
        SoundType.HEARTBEAT,
        SoundType.AIRPLANE_CABIN,
        SoundType.CAR_IN_RAIN,
        SoundType.SPACESHIP_HUM,
        SoundType.WASHING_MACHINE,
        SoundType.CLOCK_TICK,
        SoundType.PELLET_STOVE,
        SoundType.SINGING_BOWL,
        SoundType.WIND_CHIMES,
        SoundType.WARM_DRONE_PAD,
        SoundType.BINAURAL_BEATS -> true
        else -> false
    }

    fun renderBlock(
        slot: RenderSlot,
        synth: AmbientSynthesizer,
        pairScratch: FloatArray,
        outL: FloatArray,
        outR: FloatArray,
        count: Int
    ) {
        when (slot.type) {
            SoundType.WHITE_NOISE -> renderWhiteNoise(slot, synth, outL, outR, count)
            SoundType.PINK_NOISE -> renderPinkNoise(slot, synth, outL, outR, count)
            SoundType.BROWN_NOISE -> renderBrownNoise(slot, synth, outL, outR, count)
            SoundType.BLUE_NOISE -> renderBlueNoise(slot, synth, outL, outR, count)
            SoundType.VIOLET_NOISE -> renderVioletNoise(slot, synth, outL, outR, count)
            SoundType.GRAY_NOISE -> renderGrayNoise(slot, synth, outL, outR, count)
            SoundType.GREEN_NOISE -> renderGreenNoise(slot, synth, outL, outR, count)
            SoundType.RAIN -> renderRain(slot, synth, pairScratch, outL, outR, count)
            SoundType.LIGHT_RAIN -> renderLightRain(slot, synth, pairScratch, outL, outR, count)
            SoundType.DISTANT_THUNDER -> renderDistantThunder(slot, synth, outL, outR, count)
            SoundType.OCEAN_WAVES -> renderOceanWaves(slot, synth, outL, outR, count)
            SoundType.FLOWING_STREAM -> renderFlowingStream(slot, synth, pairScratch, outL, outR, count)
            SoundType.WIND -> renderWind(slot, synth, outL, outR, count)
            SoundType.NIGHT_AMBIENCE -> renderNightAmbience(slot, synth, outL, outR, count)
            SoundType.FIRE -> renderFire(slot, synth, outL, outR, count)
            SoundType.FAN_HUM -> renderFanHum(slot, synth, outL, outR, count)
            SoundType.TRAIN_CABIN -> renderTrainCabin(slot, synth, outL, outR, count)
            SoundType.RAIN_ON_ROOF -> renderRainOnRoof(slot, synth, pairScratch, outL, outR, count)
            SoundType.HEAVY_DOWNPOUR -> renderHeavyDownpour(slot, synth, pairScratch, outL, outR, count)
            SoundType.WATERFALL -> renderWaterfall(slot, synth, outL, outR, count)
            SoundType.BLIZZARD_WIND -> renderBlizzardWind(slot, synth, outL, outR, count)
            SoundType.RUSTLING_LEAVES -> renderRustlingLeaves(slot, synth, outL, outR, count)
            SoundType.POND_FROGS -> renderPondFrogs(slot, synth, outL, outR, count)
            SoundType.SUMMER_CICADAS -> renderSummerCicadas(slot, synth, outL, outR, count)
            SoundType.HEARTBEAT -> renderHeartbeat(slot, synth, outL, outR, count)
            SoundType.AIRPLANE_CABIN -> renderAirplaneCabin(slot, synth, outL, outR, count)
            SoundType.CAR_IN_RAIN -> renderCarInRain(slot, synth, pairScratch, outL, outR, count)
            SoundType.SPACESHIP_HUM -> renderSpaceshipHum(slot, synth, outL, outR, count)
            SoundType.WASHING_MACHINE -> renderWashingMachine(slot, synth, outL, outR, count)
            SoundType.CLOCK_TICK -> renderClockTick(slot, synth, outL, outR, count)
            SoundType.PELLET_STOVE -> renderPelletStove(slot, synth, outL, outR, count)
            SoundType.SINGING_BOWL -> renderSingingBowl(slot, synth, outL, outR, count)
            SoundType.WIND_CHIMES -> renderWindChimes(slot, synth, outL, outR, count)
            SoundType.WARM_DRONE_PAD -> renderWarmDronePad(slot, outL, outR, count)
            SoundType.BINAURAL_BEATS -> renderBinauralBeats(slot, outL, outR, count)
            else -> {
                outL.fill(0f, 0, count)
                outR.fill(0f, 0, count)
            }
        }
    }

    private fun renderWhiteNoise(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val cutoff = slot.coef1
        val cross = (1f - slot.secondary.coerceIn(0f, 1f)) * 0.44f
        val main = (1f - cross) * 0.44f
        val bleed = cross * 0.44f
        var lpL = state.lpL; var lpR = state.lpR
        for (i in 0 until count) {
            val wL = (synth.nextUnitInline() - synth.nextUnitInline()) * 0.48f
            val wR = (synth.nextUnitInline() - synth.nextUnitInline()) * 0.48f
            lpL += (wL - lpL) * cutoff
            lpR += (wR - lpR) * cutoff
            outL[i] = lpL * main + lpR * bleed
            outR[i] = lpR * main + lpL * bleed
        }
        state.lpL = lpL; state.lpR = lpR
    }

    private fun renderPinkNoise(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val cutoff = slot.coef1
        val cross = (1f - slot.secondary.coerceIn(0f, 1f)) * 0.44f
        val main = (1f - cross) * 0.25f
        val bleed = cross * 0.25f
        var lpL = state.lpL; var lpR = state.lpR
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.85f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.85f)
            lpL += (pL - lpL) * cutoff
            lpR += (pR - lpR) * cutoff
            outL[i] = lpL * main + lpR * bleed
            outR[i] = lpR * main + lpL * bleed
        }
        state.lpL = lpL; state.lpR = lpR
    }

    private fun renderBrownNoise(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val warmth = slot.coef1
        val step = brownStep; val invStep = invBrownStep; val rms = brownRmsScale
        val cross = (1f - slot.secondary.coerceIn(0f, 1f)) * 0.44f
        val main = (1f - cross) * 1.48f
        val bleed = cross * 1.48f
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        for (i in 0 until count) {
            bL = (bL + step * synth.nextSignedInline()) * invStep
            bR = (bR + step * synth.nextSignedInline()) * invStep
            lpL += (bL * rms - lpL) * warmth
            lpR += (bR * rms - lpR) * warmth
            outL[i] = lpL * main + lpR * bleed
            outR[i] = lpR * main + lpL * bleed
        }
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR
    }

    private fun renderBlueNoise(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val cutoff = slot.coef1
        val cross = (1f - slot.secondary.coerceIn(0f, 1f)) * 0.44f
        val main = (1f - cross) * 0.27f
        val bleed = cross * 0.27f
        var prevL = state.prevL; var prevR = state.prevR; var lpL = state.lpL; var lpR = state.lpR
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.90f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.90f)
            val diffL = pL - 0.86f * prevL
            val diffR = pR - 0.86f * prevR
            prevL = pL; prevR = pR
            lpL += (diffL - lpL) * cutoff
            lpR += (diffR - lpR) * cutoff
            outL[i] = lpL * main + lpR * bleed
            outR[i] = lpR * main + lpL * bleed
        }
        state.prevL = prevL; state.prevR = prevR; state.lpL = lpL; state.lpR = lpR
    }

    private fun renderVioletNoise(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val cutoff = slot.coef1
        val cross = (1f - slot.secondary.coerceIn(0f, 1f)) * 0.44f
        val main = (1f - cross) * 0.21f
        val bleed = cross * 0.21f
        var prevL = state.prevL; var prevR = state.prevR; var lpL = state.lpL; var lpR = state.lpR
        for (i in 0 until count) {
            val wL = (synth.nextUnitInline() - synth.nextUnitInline()) * 0.55f
            val wR = (synth.nextUnitInline() - synth.nextUnitInline()) * 0.55f
            val diffL = wL - 0.92f * prevL
            val diffR = wR - 0.92f * prevR
            prevL = wL; prevR = wR
            lpL += (diffL - lpL) * cutoff
            lpR += (diffR - lpR) * cutoff
            outL[i] = lpL * main + lpR * bleed
            outR[i] = lpR * main + lpL * bleed
        }
        state.prevL = prevL; state.prevR = prevR; state.lpL = lpL; state.lpR = lpR
    }

    private fun renderGrayNoise(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val tone = slot.coef1
        val step = step028; val invStep = invStep028; val rmsScale = brownRmsScale * 0.88f
        val cross = (1f - slot.secondary.coerceIn(0f, 1f)) * 0.44f
        val main = (1f - cross) * 0.54f
        val bleed = cross * 0.54f
        var bL = state.brownL; var bR = state.brownR; var prevL = state.prevL; var prevR = state.prevR
        var lpL = state.lpL; var lpR = state.lpR
        for (i in 0 until count) {
            val wL = synth.nextSignedInline()
            val wR = synth.nextSignedInline()
            bL = (bL + step * wL) * invStep
            bR = (bR + step * wR) * invStep
            val pL = synth.nextPinkLInline(state, wL * 0.45f)
            val pR = synth.nextPinkRInline(state, wR * 0.45f)
            val curL = wL * 0.34f; val curR = wR * 0.34f
            val diffL = curL - 0.88f * prevL; val diffR = curR - 0.88f * prevR
            prevL = curL; prevR = curR
            lpL += (bL * rmsScale + pL * 0.16f + diffL * 0.11f - lpL) * tone
            lpR += (bR * rmsScale + pR * 0.16f + diffR * 0.11f - lpR) * tone
            outL[i] = lpL * main + lpR * bleed
            outR[i] = lpR * main + lpL * bleed
        }
        state.brownL = bL; state.brownR = bR; state.prevL = prevL; state.prevR = prevR; state.lpL = lpL; state.lpR = lpR
    }

    private fun renderGreenNoise(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val f = slot.coef1
        val cross = (1f - slot.secondary.coerceIn(0f, 1f)) * 0.44f
        val main = 1f - cross
        var bpLowL = state.bpLowL; var bpBandL = state.bpBandL
        var bpLowR = state.bpLowR; var bpBandR = state.bpBandR
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.85f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.85f)
            bpLowL += f * bpBandL
            bpBandL += f * (pL - bpLowL - 0.62f * bpBandL)
            bpLowR += f * bpBandR
            bpBandR += f * (pR - bpLowR - 0.62f * bpBandR)
            val rawL = bpBandL * 0.25f + pL * 0.06f
            val rawR = bpBandR * 0.25f + pR * 0.06f
            outL[i] = rawL * main + rawR * cross
            outR[i] = rawR * main + rawL * cross
        }
        state.bpLowL = bpLowL; state.bpBandL = bpBandL; state.bpLowR = bpLowR; state.bpBandR = bpBandR
    }

    private fun renderRain(slot: RenderSlot, synth: AmbientSynthesizer, ps: FloatArray, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val c2 = slot.coef2; val hpA = alphaHpRain
        val m1A = alphaWindMod1; val m2A = alphaWindMod2; val c80 = counter80ms
        val bedBase = 0.20f + slot.primary * 0.14f
        var lpL = state.lpL; var lpR = state.lpR; var hpL = state.hpL; var hpR = state.hpR
        var wm1 = state.windMod1; var wm2 = state.windMod2; var wt1 = state.windTarget1; var wt2 = state.windTarget2; var wc = state.windSampleCounter
        for (i in 0 until count) {
            wc++
            if (wc >= c80) {
                wc = 0
                if (synth.nextUnitInline() < 0.25f) wt1 = 0.80f + synth.nextUnitInline() * 0.30f
                if (synth.nextUnitInline() < 0.25f) wt2 = 0.80f + synth.nextUnitInline() * 0.30f
            }
            wm1 += (wt1 - wm1) * m1A
            wm2 += (wt2 - wm2) * m2A
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.8f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.8f)
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            hpL += (lpL - hpL) * hpA; hpR += (lpR - hpR) * hpA
            if (synth.nextUnitInline() < c2) {
                voices.triggerDropVoice(
                    state = state,
                    amp = 0.032f + synth.nextUnitInline() * 0.092f,
                    pan = 0.04f + synth.nextUnitInline() * 0.92f,
                    freq = 780.0 + synth.nextUnitInline() * 1950.0,
                    chirpPerSample = (0.010 + synth.nextUnitInline() * 0.032) * dtScale,
                    panSpread = 0.88f,
                    decay = scaleDecay(0.9888f + synth.nextUnitInline() * 0.0062f)
                )
            }
            voices.stepThreeDropVoices(state, state.dropDecay, state.drop2Decay, state.drop3Decay, ps)
            outL[i] = (lpL - hpL) * (bedBase * wm1) + ps[0]
            outR[i] = (lpR - hpR) * (bedBase * wm2) + ps[1]
        }
        state.lpL = lpL; state.lpR = lpR; state.hpL = hpL; state.hpR = hpR
        state.windMod1 = wm1; state.windMod2 = wm2; state.windTarget1 = wt1; state.windTarget2 = wt2; state.windSampleCounter = wc
    }

    private fun renderLightRain(slot: RenderSlot, synth: AmbientSynthesizer, ps: FloatArray, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val c2 = slot.coef2; val hpA = alphaHpLightRain
        val bedScale = 0.12f + slot.primary * 0.10f
        var lpL = state.lpL; var lpR = state.lpR; var hpL = state.hpL; var hpR = state.hpR
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.65f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.65f)
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            hpL += (lpL - hpL) * hpA; hpR += (lpR - hpR) * hpA
            if (synth.nextUnitInline() < c2) {
                voices.triggerDropVoice(
                    state = state,
                    amp = 0.036f + synth.nextUnitInline() * 0.088f,
                    pan = 0.04f + synth.nextUnitInline() * 0.92f,
                    freq = 720.0 + synth.nextUnitInline() * 1950.0,
                    chirpPerSample = (0.012 + synth.nextUnitInline() * 0.034) * dtScale,
                    panSpread = 0.92f,
                    decay = scaleDecay(0.9880f + synth.nextUnitInline() * 0.0058f)
                )
            }
            voices.stepThreeDropVoices(state, state.dropDecay, state.drop2Decay, state.drop3Decay, ps)
            outL[i] = (lpL - hpL) * bedScale + ps[0]
            outR[i] = (lpR - hpR) * bedScale + ps[1]
        }
        state.lpL = lpL; state.lpR = lpR; state.hpL = hpL; state.hpR = hpR
    }

    private fun renderDistantThunder(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val hpA = alphaHpThunder
        val bedScale = 0.14f + slot.primary * 0.11f
        val preview = slot.previewRequested
        slot.previewRequested = false
        var lpL = state.lpL; var lpR = state.lpR; var hpL = state.hpL; var hpR = state.hpR
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.72f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.72f)
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            hpL += (lpL - hpL) * hpA; hpR += (lpR - hpR) * hpA
            outL[i] = (lpL - hpL) * bedScale
            outR[i] = (lpR - hpR) * bedScale
        }
        state.lpL = lpL; state.lpR = lpR; state.hpL = hpL; state.hpR = hpR
        voices.addThunderBlock(
            state = state,
            thunderFreq = slot.secondary,
            isStorm = false,
            previewNow = preview,
            synth = synth,
            outL = outL,
            outR = outR,
            count = count
        )
    }

    private fun renderOceanWaves(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val surfBrightness = slot.secondary; val surfMix = 0.14f + 0.22f * surfBrightness
        val step = step025; val invStep = invStep025; val brownScale = 1.18f * brownRmsScale
        val dp1 = slot.doubleParam1; val incMod = incSwell022; val twoPi = DspMath.TWO_PI
        var swellModPhase = state.swellModPhase; var wavePhase = state.wavePhase
        var speedMul = state.swellSpeedMul; var heightMul = state.swellHeightMul
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        var i = 0
        while (i < count) {
            val chunkEnd = (i + CTRL_CHUNK).coerceAtMost(count)
            val chunkLen = chunkEnd - i
            swellModPhase += incMod * chunkLen
            if (swellModPhase >= twoPi) swellModPhase -= twoPi
            val speedMod = speedMul * (0.85 + 0.30 * DspMath.fastSin(swellModPhase))
            wavePhase += dp1 * speedMod * chunkLen
            if (wavePhase >= twoPi) {
                wavePhase -= twoPi
                speedMul = 0.78 + synth.nextUnitInline() * 0.48
                heightMul = 0.68 + synth.nextUnitInline() * 0.54
            }
            val rawL = (1f - DspMath.fastCos(wavePhase)) * 0.5f
            val rawR = (1f - DspMath.fastCos(wavePhase + 0.42)) * 0.5f
            val foamRaw = (1f - DspMath.fastCos(wavePhase - 0.55)) * 0.5f
            val hF = heightMul.toFloat()
            val swellL = rawL * rawL * (3f - 2f * rawL) * hF
            val swellR = rawR * rawR * (3f - 2f * rawR) * hF
            val foamSwell = (foamRaw * foamRaw * (3f - 2f * foamRaw) * hF).coerceIn(0f, 1.2f)
            val envL = brownScale * (0.45f + 0.55f * (0.18f + 0.82f * swellL))
            val envR = brownScale * (0.45f + 0.55f * (0.18f + 0.82f * swellR))
            val foamCutoff = synth.scaleAlphaFastInline((0.05f + (0.10f + surfBrightness * 0.45f) * foamSwell).coerceIn(0.03f, 0.85f))
            val surfGain = surfMix * (0.22f + 0.78f * foamSwell)
            for (j in i until chunkEnd) {
                val wL = synth.nextSignedInline(); val wR = synth.nextSignedInline()
                bL = (bL + step * wL) * invStep; bR = (bR + step * wR) * invStep
                val pL = synth.nextPinkLInline(state, wL * 0.45f); val pR = synth.nextPinkRInline(state, wR * 0.45f)
                lpL += (pL - lpL) * foamCutoff; lpR += (pR - lpR) * foamCutoff
                outL[j] = bL * envL + lpL * surfGain
                outR[j] = bR * envR + lpR * surfGain
            }
            i = chunkEnd
        }
        state.swellModPhase = swellModPhase; state.wavePhase = wavePhase
        state.swellSpeedMul = speedMul; state.swellHeightMul = heightMul
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR
    }

    private fun renderFlowingStream(slot: RenderSlot, synth: AmbientSynthesizer, ps: FloatArray, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val f = slot.coef1; val c2 = slot.coef2; val c3 = slot.coef3
        val bedGain = 0.14f + slot.primary * 0.12f
        var bpLowL = state.bpLowL; var bpBandL = state.bpBandL; var bpLowR = state.bpLowR; var bpBandR = state.bpBandR
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.80f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.80f)
            bpLowL += f * bpBandL; bpBandL += f * (pL - bpLowL - 0.55f * bpBandL)
            bpLowR += f * bpBandR; bpBandR += f * (pR - bpLowR - 0.55f * bpBandR)
            if (synth.nextUnitInline() < c2) {
                voices.triggerDropVoice(
                    state = state,
                    amp = 0.026f + synth.nextUnitInline() * 0.062f,
                    pan = 0.04f + synth.nextUnitInline() * 0.92f,
                    freq = 320.0 + synth.nextUnitInline() * 760.0,
                    chirpPerSample = (0.040 + synth.nextUnitInline() * 0.068) * dtScale,
                    panSpread = 0.88f,
                    decay = scaleDecay(0.9922f + synth.nextUnitInline() * 0.0046f)
                )
            }
            if (synth.nextUnitInline() < c3) {
                voices.triggerDropVoice(
                    state = state,
                    amp = 0.024f + synth.nextUnitInline() * 0.056f,
                    pan = 0.04f + synth.nextUnitInline() * 0.92f,
                    freq = 480.0 + synth.nextUnitInline() * 880.0,
                    chirpPerSample = (0.045 + synth.nextUnitInline() * 0.072) * dtScale,
                    panSpread = 0.90f,
                    decay = scaleDecay(0.9918f + synth.nextUnitInline() * 0.0044f)
                )
            }
            voices.stepThreeDropVoices(state, state.dropDecay, state.drop2Decay, state.drop3Decay, ps)
            outL[i] = bpBandL * bedGain + ps[0]
            outR[i] = bpBandR * bedGain + ps[1]
        }
        state.bpLowL = bpLowL; state.bpBandL = bpBandL; state.bpLowR = bpLowR; state.bpBandR = bpBandR
    }

    private fun renderWind(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val baseHz = slot.coef1; val p1 = slot.coef2; val q = slot.coef3; val sweepRange = 120f + slot.primary * 320f
        val m1A = alphaWindMod1; val m2A = alphaWindMod2; val c100 = counter100ms; val piInvSr = PI * invSampleRate
        var wm1 = state.windMod1; var wm2 = state.windMod2; var wt1 = state.windTarget1; var wt2 = state.windTarget2; var wc = state.windSampleCounter
        var bpLowL = state.bpLowL; var bpBandL = state.bpBandL; var bpLowR = state.bpLowR; var bpBandR = state.bpBandR
        var i = 0
        while (i < count) {
            val chunkEnd = (i + CTRL_CHUNK).coerceAtMost(count)
            val chunkLen = chunkEnd - i
            wc += chunkLen
            if (wc >= c100) {
                wc %= c100
                if (synth.nextUnitInline() < p1) wt1 = 0.2f + synth.nextUnitInline() * 0.8f
                if (synth.nextUnitInline() < 0.28f) wt2 = 0.15f + synth.nextUnitInline() * 0.75f
            }
            wm1 += (wt1 - wm1) * (m1A * chunkLen).coerceAtMost(0.5f)
            wm2 += (wt2 - wm2) * (m2A * chunkLen).coerceAtMost(0.5f)
            val sweepL = (baseHz + wm1 * sweepRange).coerceIn(100f, 1100f)
            val sweepR = (baseHz + (wm1 * 0.65f + wm2 * 0.35f) * sweepRange).coerceIn(100f, 1100f)
            val fL = 2f * DspMath.fastSin(piInvSr * sweepL)
            val fR = 2f * DspMath.fastSin(piInvSr * sweepR)
            val gL = 0.22f * (0.42f + 0.58f * (wm1 * 0.70f + wm2 * 0.30f))
            val gR = 0.22f * (0.42f + 0.58f * (wm1 * 0.45f + wm2 * 0.55f))
            for (j in i until chunkEnd) {
                val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.75f)
                val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.75f)
                bpLowL += fL * bpBandL; bpBandL += fL * (pL - bpLowL - q * bpBandL)
                bpLowR += fR * bpBandR; bpBandR += fR * (pR - bpLowR - q * bpBandR)
                outL[j] = bpBandL * gL
                outR[j] = bpBandR * gR
            }
            i = chunkEnd
        }
        state.windMod1 = wm1; state.windMod2 = wm2; state.windTarget1 = wt1; state.windTarget2 = wt2; state.windSampleCounter = wc
        state.bpLowL = bpLowL; state.bpBandL = bpBandL; state.bpLowR = bpLowR; state.bpBandR = bpBandR
    }

    private fun renderNightAmbience(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val cricketActivity = slot.primary; val c1 = slot.coef1
        val step = pinkBrownStep; val invStep = invPinkBrownStep; val rms = brownRmsScale
        val airGain = 0.40f + slot.secondary * 0.35f; val twoPi = DspMath.TWO_PI; val srInv = twoPiInvSr
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        var c1Inc = srInv * state.cricketPitch1; var c1Inc2 = c1Inc * 1.076; var c2Inc = srInv * state.cricketPitch2
        var c1PanL = state.chirpPanL; var c1PanR = state.chirpPanR
        var c2PanL = state.chirp2PanL; var c2PanR = state.chirp2PanR
        var c1Act = state.chirpActiveSamples; var c1Tot = state.chirpTotalSamples.coerceAtLeast(1); var c1Cd = state.chirpCooldown
        var c2Act = state.chirp2ActiveSamples; var c2Tot = state.chirp2TotalSamples.coerceAtLeast(1); var c2Cd = state.chirp2Cooldown
        var ph1 = state.chirpPhase1; var ph2 = state.chirpPhase2; var aux1 = state.auxPhase1
        val active = cricketActivity > 0.02f
        for (i in 0 until count) {
            bL = (bL + step * synth.nextSignedInline()) * invStep
            bR = (bR + step * synth.nextSignedInline()) * invStep
            lpL += (bL * rms - lpL) * c1; lpR += (bR * rms - lpR) * c1
            var cL = 0f; var cR = 0f
            if (active) {
                if (c1Act > 0) {
                    val progress = 1f - (c1Act.toFloat() / c1Tot.toFloat())
                    val pulseGate = 0.5f - 0.5f * DspMath.fastCos(progress * (state.cricketPulses1 * 2.0) * PI)
                    val env = pulseGate * DspMath.fastSin(progress * PI) * state.cricketGain1 * (0.020f + cricketActivity * 0.028f)
                    ph1 += c1Inc; ph2 += c1Inc2
                    if (ph1 >= twoPi) ph1 -= twoPi; if (ph2 >= twoPi) ph2 -= twoPi
                    val tone = (DspMath.fastSin(ph1) * 0.68f + DspMath.fastSin(ph2) * 0.32f) * env
                    cL += tone * c1PanL; cR += tone * c1PanR
                    c1Act--
                } else if (--c1Cd <= 0) {
                    val pulses = 2 + synth.nextIntInline(3)
                    state.cricketPulses1 = pulses
                    val pitch = 3420.0 + synth.nextUnitInline() * 640.0
                    state.cricketPitch1 = pitch; c1Inc = srInv * pitch; c1Inc2 = c1Inc * 1.076
                    state.cricketGain1 = 0.65f + synth.nextUnitInline() * 0.48f
                    c1Tot = (sampleRate * (0.14 + pulses * 0.042 + synth.nextUnitInline() * 0.06)).toInt().coerceAtLeast(1)
                    c1Act = c1Tot
                    val pan = 0.05f + synth.nextUnitInline() * 0.90f
                    state.chirpPan = pan; c1PanL = DspMath.equalPowerPanL(pan, 0.90f); c1PanR = DspMath.equalPowerPanR(pan, 0.90f)
                    val meanPause = 3.6 - cricketActivity * 2.1
                    c1Cd = (sampleRate * synth.nextOrganicWait(meanPause, 0.45, meanPause * 3.0)).toInt()
                }
                if (c2Act > 0) {
                    val progress = 1f - (c2Act.toFloat() / c2Tot.toFloat())
                    val pulseGate = 0.5f - 0.5f * DspMath.fastCos(progress * (state.cricketPulses2 * 2.0) * PI)
                    val env = pulseGate * DspMath.fastSin(progress * PI) * state.cricketGain2 * (0.014f + cricketActivity * 0.020f)
                    aux1 += c2Inc
                    if (aux1 >= twoPi) aux1 -= twoPi
                    val tone = DspMath.fastSin(aux1) * env
                    cL += tone * c2PanL; cR += tone * c2PanR
                    c2Act--
                } else if (--c2Cd <= 0) {
                    val pulses = 2 + synth.nextIntInline(3)
                    state.cricketPulses2 = pulses
                    val pitch = 3820.0 + synth.nextUnitInline() * 760.0
                    state.cricketPitch2 = pitch; c2Inc = srInv * pitch
                    state.cricketGain2 = 0.62f + synth.nextUnitInline() * 0.46f
                    c2Tot = (sampleRate * (0.13 + pulses * 0.040 + synth.nextUnitInline() * 0.07)).toInt().coerceAtLeast(1)
                    c2Act = c2Tot
                    val pan = 0.05f + synth.nextUnitInline() * 0.90f
                    state.chirp2Pan = pan; c2PanL = DspMath.equalPowerPanL(pan, 0.90f); c2PanR = DspMath.equalPowerPanR(pan, 0.90f)
                    val meanPause = 4.6 - cricketActivity * 2.4
                    c2Cd = (sampleRate * synth.nextOrganicWait(meanPause, 0.65, meanPause * 3.0)).toInt()
                }
            }
            outL[i] = lpL * airGain + cL
            outR[i] = lpR * airGain + cR
        }
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR
        state.chirpActiveSamples = c1Act; state.chirpTotalSamples = c1Tot; state.chirpCooldown = c1Cd
        state.chirp2ActiveSamples = c2Act; state.chirp2TotalSamples = c2Tot; state.chirp2Cooldown = c2Cd
        state.chirpPhase1 = ph1; state.chirpPhase2 = ph2; state.auxPhase1 = aux1
        state.chirpPanL = c1PanL; state.chirpPanR = c1PanR; state.chirp2PanL = c2PanL; state.chirp2PanR = c2PanR
    }

    private fun renderFire(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val c2 = slot.coef2; val c3 = slot.coef3
        val step = step022; val invStep = invStep022; val rms = brownRmsScale; val decCr = decayCrackleFire
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        var ceL = state.crackleEnvL; var ceR = state.crackleEnvR; var peL = state.popEnvL; var peR = state.popEnvR
        var pdL = state.popDecayL; var pdR = state.popDecayR; var pA = state.popFilterAlpha
        var pLpL = state.popLpL; var pLpR = state.popLpR
        for (i in 0 until count) {
            bL = (bL + step * synth.nextSignedInline()) * invStep
            bR = (bR + step * synth.nextSignedInline()) * invStep
            lpL += (bL * rms - lpL) * c1; lpR += (bR * rms - lpR) * c1
            if (synth.nextUnitInline() < c2) {
                val pan = 0.06f + synth.nextUnitInline() * 0.88f
                val burst = 0.24f + synth.nextUnitInline() * 0.62f
                ceL = burst * DspMath.equalPowerPanL(pan, 0.90f)
                ceR = burst * DspMath.equalPowerPanR(pan, 0.90f)
                pA = scaleAlpha(0.28f + synth.nextUnitInline() * 0.56f)
            }
            if (synth.nextUnitInline() < c3) {
                val pan = 0.08f + synth.nextUnitInline() * 0.84f
                val pop = 0.36f + synth.nextUnitInline() * 0.52f
                peL = pop * DspMath.equalPowerPanL(pan, 0.92f)
                peR = pop * DspMath.equalPowerPanR(pan, 0.92f)
                val d = scaleDecay(0.958f + synth.nextUnitInline() * 0.022f)
                pdL = d; pdR = d
            }
            var cL = 0f; var cR = 0f
            if (ceL > 0.0005f || peL > 0.0005f) {
                ceL *= decCr; peL *= pdL
                pLpL += (synth.nextSignedInline() * (ceL * 0.36f + peL * 0.48f) - pLpL) * pA
                cL = pLpL
            }
            if (ceR > 0.0005f || peR > 0.0005f) {
                ceR *= decCr; peR *= pdR
                pLpR += (synth.nextSignedInline() * (ceR * 0.36f + peR * 0.48f) - pLpR) * pA
                cR = pLpR
            }
            outL[i] = lpL * 1.38f + cL
            outR[i] = lpR * 1.38f + cR
        }
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR
        state.crackleEnvL = ceL; state.crackleEnvR = ceR; state.popEnvL = peL; state.popEnvR = peR
        state.popDecayL = pdL; state.popDecayR = pdR; state.popFilterAlpha = pA; state.popLpL = pLpL; state.popLpR = pLpR
    }

    private fun renderFanHum(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val dp1 = slot.doubleParam1; val dp2 = slot.doubleParam2
        val humScale = 0.3f + slot.secondary * 0.7f; val twoPi = DspMath.TWO_PI
        var lpL = state.lpL; var lpR = state.lpR; var mp = state.motorPhase; var mp2 = state.motorPhase2
        for (i in 0 until count) {
            mp2 += dp2; if (mp2 >= twoPi) mp2 -= twoPi
            val whooshGain = 0.24f * (0.90f + 0.10f * DspMath.fastSin(mp2))
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.75f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.75f)
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            mp += dp1; if (mp >= twoPi) mp -= twoPi
            val hum = (DspMath.fastSin(mp) * 0.032f + DspMath.fastSin(mp * 2.0) * 0.015f) * humScale
            outL[i] = lpL * whooshGain + hum
            outR[i] = lpR * whooshGain + hum
        }
        state.lpL = lpL; state.lpR = lpR; state.motorPhase = mp; state.motorPhase2 = mp2
    }

    private fun renderTrainCabin(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val baseCyc = slot.intParam1; val p1 = slot.primary
        val step = step022; val invStep = invStep022; val rms = brownRmsScale; val dec = decayRailPulse
        val minCyc = sampleRate / 2; val twoPi = DspMath.TWO_PI
        var swellMod = state.swellModPhase; var wavePh = state.wavePhase
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        var rCnt = state.railSampleCounter; var rEnv = state.railPulseEnv; var rAmp = state.railPulseAmp
        var rSway = state.railSwayBias; var rNextCyc = state.railNextCycleSamples; var rNextGap = state.railNextGapSamples
        for (i in 0 until count) {
            swellMod += incSwell030; if (swellMod >= twoPi) swellMod -= twoPi
            wavePh += twoPiInvSr * (0.07 + 0.03 * DspMath.fastSin(swellMod)); if (wavePh >= twoPi) wavePh -= twoPi
            val trackSwell = 0.90f + 0.10f * DspMath.fastSin(wavePh)
            bL = (bL + step * synth.nextSignedInline()) * invStep
            bR = (bR + step * synth.nextSignedInline()) * invStep
            lpL += (bL * rms - lpL) * c1; lpR += (bR * rms - lpR) * c1
            rCnt++
            if (rCnt >= rNextCyc) {
                rCnt = 0
                rAmp = 0.36f + p1 * 0.28f + (synth.nextUnitInline() - 0.5f) * 0.20f
                rEnv = rAmp
                rSway = 0.36f + synth.nextUnitInline() * 0.28f
                rNextGap = (doubleGapSamples * (0.86 + synth.nextUnitInline() * 0.28)).toInt().coerceAtLeast(1)
                rNextCyc = (baseCyc * (0.88 + synth.nextUnitInline() * 0.24)).toInt().coerceAtLeast(minCyc)
            } else if (rCnt == rNextGap) {
                rEnv = rAmp * (0.72f + synth.nextUnitInline() * 0.34f)
            }
            rEnv *= dec
            val bodyGain = (1.18f + rEnv * 0.68f) * trackSwell
            outL[i] = (lpL * (0.74f + (1f - rSway) * 0.30f) + lpR * 0.15f) * bodyGain
            outR[i] = (lpR * (0.74f + rSway * 0.30f) + lpL * 0.15f) * bodyGain
        }
        state.swellModPhase = swellMod; state.wavePhase = wavePh
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR
        state.railSampleCounter = rCnt; state.railPulseEnv = rEnv; state.railPulseAmp = rAmp
        state.railSwayBias = rSway; state.railNextCycleSamples = rNextCyc; state.railNextGapSamples = rNextGap
    }

    private fun renderRainOnRoof(slot: RenderSlot, synth: AmbientSynthesizer, ps: FloatArray, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val f = slot.coef2; val c3 = slot.coef3
        val step = pinkBrownStep; val invStep = invPinkBrownStep
        val brownGain = brownRmsScale * (0.28f + slot.secondary * 0.55f)
        var lpL = state.lpL; var lpR = state.lpR; var bL = state.brownL; var bR = state.brownR
        var bpLowL = state.bpLowL; var bpBandL = state.bpBandL; var bpLowR = state.bpLowR; var bpBandR = state.bpBandR
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.78f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.78f)
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            bpLowL += f * bpBandL; bpBandL += f * (pL - bpLowL - 0.55f * bpBandL)
            bpLowR += f * bpBandR; bpBandR += f * (pR - bpLowR - 0.55f * bpBandR)
            bL = (bL + step * synth.nextSignedInline()) * invStep
            bR = (bR + step * synth.nextSignedInline()) * invStep
            if (synth.nextUnitInline() < c3) {
                voices.triggerDropVoice(
                    state = state,
                    amp = 0.036f + synth.nextUnitInline() * 0.078f,
                    pan = 0.04f + synth.nextUnitInline() * 0.92f,
                    freq = 270.0 + synth.nextUnitInline() * 640.0,
                    chirpPerSample = (-0.008 - synth.nextUnitInline() * 0.020) * dtScale,
                    panSpread = 0.88f,
                    decay = scaleDecay(0.9865f + synth.nextUnitInline() * 0.0062f)
                )
            }
            voices.stepThreeDropVoices(state, state.dropDecay, state.drop2Decay, state.drop3Decay, ps)
            outL[i] = lpL * 0.22f + bpBandL * 0.09f + bL * brownGain + ps[0]
            outR[i] = lpR * 0.22f + bpBandR * 0.09f + bR * brownGain + ps[1]
        }
        state.lpL = lpL; state.lpR = lpR; state.brownL = bL; state.brownR = bR
        state.bpLowL = bpLowL; state.bpBandL = bpBandL; state.bpLowR = bpLowR; state.bpBandR = bpBandR
    }

    private fun renderHeavyDownpour(slot: RenderSlot, synth: AmbientSynthesizer, ps: FloatArray, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val c2 = slot.coef2; val hpA = alphaHpDownpour
        val mA = alphaDownpourMod; val c72 = counter72ms
        val step = step028; val invStep = invStep028
        val washBase = 0.24f + slot.primary * 0.16f; val rushGain = brownRmsScale * (0.45f + slot.secondary * 0.65f)
        var lpL = state.lpL; var lpR = state.lpR; var hpL = state.hpL; var hpR = state.hpR
        var bL = state.brownL; var bR = state.brownR
        var wm1 = state.windMod1; var wm2 = state.windMod2; var wt1 = state.windTarget1; var wt2 = state.windTarget2; var wc = state.windSampleCounter
        for (i in 0 until count) {
            wc++
            if (wc >= c72) {
                wc = 0
                if (synth.nextUnitInline() < 0.35f) wt1 = 0.72f + synth.nextUnitInline() * 0.36f
                if (synth.nextUnitInline() < 0.35f) wt2 = 0.72f + synth.nextUnitInline() * 0.36f
            }
            wm1 += (wt1 - wm1) * mA; wm2 += (wt2 - wm2) * mA
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.95f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.95f)
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            hpL += (lpL - hpL) * hpA; hpR += (lpR - hpR) * hpA
            bL = (bL + step * synth.nextSignedInline()) * invStep
            bR = (bR + step * synth.nextSignedInline()) * invStep
            if (synth.nextUnitInline() < c2) {
                voices.triggerDropVoice(
                    state = state,
                    amp = 0.036f + synth.nextUnitInline() * 0.088f,
                    pan = 0.04f + synth.nextUnitInline() * 0.92f,
                    freq = 660.0 + synth.nextUnitInline() * 2100.0,
                    chirpPerSample = (-0.012 + synth.nextUnitInline() * 0.032) * dtScale,
                    panSpread = 0.88f,
                    decay = scaleDecay(0.9885f + synth.nextUnitInline() * 0.0056f)
                )
            }
            voices.stepThreeDropVoices(state, state.dropDecay, state.drop2Decay, state.drop3Decay, ps)
            outL[i] = (lpL - hpL) * (washBase * wm1) + bL * rushGain + ps[0]
            outR[i] = (lpR - hpR) * (washBase * wm2) + bR * rushGain + ps[1]
        }
        state.lpL = lpL; state.lpR = lpR; state.hpL = hpL; state.hpR = hpR; state.brownL = bL; state.brownR = bR
        state.windMod1 = wm1; state.windMod2 = wm2; state.windTarget1 = wt1; state.windTarget2 = wt2; state.windSampleCounter = wc
    }

    private fun renderWaterfall(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val c2 = slot.coef2; val hpA = alphaHpWaterfall; val dp1 = slot.doubleParam1
        val step = step028; val invStep = invStep028; val rms = brownRmsScale
        val roarGain = 0.88f + slot.primary * 0.64f; val mistGain = 0.08f + slot.secondary * 0.22f
        val incMod = incSwell025; val twoPi = DspMath.TWO_PI
        var swellMod = state.swellModPhase; var wavePh = state.wavePhase
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        var lp2L = state.lp2L; var lp2R = state.lp2R; var hpL = state.hpL; var hpR = state.hpR
        var i = 0
        while (i < count) {
            val chunkEnd = (i + CTRL_CHUNK).coerceAtMost(count)
            val chunkLen = chunkEnd - i
            swellMod += incMod * chunkLen; if (swellMod >= twoPi) swellMod -= twoPi
            wavePh += dp1 * (0.78 + 0.42 * DspMath.fastSin(swellMod)) * chunkLen; if (wavePh >= twoPi) wavePh -= twoPi
            val breath = 0.90f + 0.10f * DspMath.fastSin(wavePh)
            val rG = roarGain * breath; val mG = mistGain * breath
            for (j in i until chunkEnd) {
                val wL = synth.nextSignedInline(); val wR = synth.nextSignedInline()
                bL = (bL + step * wL) * invStep; bR = (bR + step * wR) * invStep
                lpL += (bL * rms - lpL) * c1; lpR += (bR * rms - lpR) * c1
                val pL = synth.nextPinkLInline(state, wL * 0.62f); val pR = synth.nextPinkRInline(state, wR * 0.62f)
                lp2L += (pL - lp2L) * c2; lp2R += (pR - lp2R) * c2
                hpL += (lp2L - hpL) * hpA; hpR += (lp2R - hpR) * hpA
                outL[j] = lpL * rG + (lp2L - hpL) * mG
                outR[j] = lpR * rG + (lp2R - hpR) * mG
            }
            i = chunkEnd
        }
        state.swellModPhase = swellMod; state.wavePhase = wavePh
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR
        state.lp2L = lp2L; state.lp2R = lp2R; state.hpL = hpL; state.hpR = hpR
    }

    private fun renderBlizzardWind(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val q1 = slot.coef1; val p2 = slot.coef2; val howlSpan = 240f + slot.primary * 420f
        val whistleSpan = 260f + slot.primary * 460f; val windGain = 0.14f + slot.primary * 0.11f
        val sleetBase = 0.04f + slot.secondary * 0.18f; val m1A = alphaBlizzardMod1; val m2A = alphaBlizzardMod2
        val sleetHp = alphaSleetHp; val c80 = counter80ms; val piInvSr = PI * invSampleRate
        var wm1 = state.windMod1; var wm2 = state.windMod2; var wt1 = state.windTarget1; var wt2 = state.windTarget2; var wc = state.windSampleCounter
        var bpLowL = state.bpLowL; var bpBandL = state.bpBandL; var bpLowR = state.bpLowR; var bpBandR = state.bpBandR
        var bpLow2L = state.bpLow2L; var bpBand2L = state.bpBand2L; var bpLow2R = state.bpLow2R; var bpBand2R = state.bpBand2R
        var hpL = state.hpL; var hpR = state.hpR
        var i = 0
        while (i < count) {
            val chunkEnd = (i + CTRL_CHUNK).coerceAtMost(count)
            val chunkLen = chunkEnd - i
            wc += chunkLen
            if (wc >= c80) {
                wc %= c80
                if (synth.nextUnitInline() < p2) wt1 = 0.25f + synth.nextUnitInline() * 0.75f
                if (synth.nextUnitInline() < 0.32f) wt2 = 0.20f + synth.nextUnitInline() * 0.80f
            }
            wm1 += (wt1 - wm1) * (m1A * chunkLen).coerceAtMost(0.5f)
            wm2 += (wt2 - wm2) * (m2A * chunkLen).coerceAtMost(0.5f)
            val f1 = 2f * DspMath.fastSin(piInvSr * (210f + wm1 * howlSpan).coerceIn(140f, 1100f))
            val f2 = 2f * DspMath.fastSin(piInvSr * (540f + wm2 * whistleSpan).coerceIn(300f, 1600f))
            val sleetGain = sleetBase * (0.45f + 0.55f * wm1)
            val whistleGain = windGain * 0.42f * wm2
            for (j in i until chunkEnd) {
                val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.75f)
                val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.75f)
                bpLowL += f1 * bpBandL; bpBandL += f1 * (pL - bpLowL - q1 * bpBandL)
                bpLowR += f1 * bpBandR; bpBandR += f1 * (pR - bpLowR - q1 * bpBandR)
                bpLow2L += f2 * bpBand2L; bpBand2L += f2 * (pL - bpLow2L - 0.16f * bpBand2L)
                bpLow2R += f2 * bpBand2R; bpBand2R += f2 * (pR - bpLow2R - 0.16f * bpBand2R)
                val rawSL = (synth.nextUnitInline() - synth.nextUnitInline()) * 0.35f
                val rawSR = (synth.nextUnitInline() - synth.nextUnitInline()) * 0.35f
                hpL += (rawSL - hpL) * sleetHp; hpR += (rawSR - hpR) * sleetHp
                outL[j] = bpBandL * windGain + bpBand2L * whistleGain + (rawSL - hpL) * sleetGain
                outR[j] = bpBandR * windGain + bpBand2R * whistleGain + (rawSR - hpR) * sleetGain
            }
            i = chunkEnd
        }
        state.windMod1 = wm1; state.windMod2 = wm2; state.windTarget1 = wt1; state.windTarget2 = wt2; state.windSampleCounter = wc
        state.bpLowL = bpLowL; state.bpBandL = bpBandL; state.bpLowR = bpLowR; state.bpBandR = bpBandR
        state.bpLow2L = bpLow2L; state.bpBand2L = bpBand2L; state.bpLow2R = bpLow2R; state.bpBand2R = bpBand2R
        state.hpL = hpL; state.hpR = hpR
    }

    private fun renderRustlingLeaves(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val f = slot.coef1; val c2 = slot.coef2; val m1A = alphaLeavesMod1; val m2A = alphaLeavesMod2
        val decCr = decayCrackleLeaves; val c72 = counter72ms
        var wm1 = state.windMod1; var wm2 = state.windMod2; var wt1 = state.windTarget1; var wt2 = state.windTarget2; var wc = state.windSampleCounter
        var ceL = state.crackleEnvL; var ceR = state.crackleEnvR
        var bpLowL = state.bpLowL; var bpBandL = state.bpBandL; var bpLowR = state.bpLowR; var bpBandR = state.bpBandR
        for (i in 0 until count) {
            wc++
            if (wc >= c72) {
                wc = 0
                wt1 = 0.25f + synth.nextUnitInline() * 0.75f
                wt2 = 0.20f + synth.nextUnitInline() * 0.80f
            }
            wm1 += (wt1 - wm1) * m1A; wm2 += (wt2 - wm2) * m2A
            if (synth.nextUnitInline() < c2) {
                val pan = 0.05f + synth.nextUnitInline() * 0.90f
                val burst = 0.26f + synth.nextUnitInline() * 0.68f
                ceL = (ceL + burst * DspMath.equalPowerPanL(pan, 0.90f)).coerceAtMost(1f)
                ceR = (ceR + burst * DspMath.equalPowerPanR(pan, 0.90f)).coerceAtMost(1f)
            }
            ceL *= decCr; ceR *= decCr
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.82f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.82f)
            bpLowL += f * bpBandL; bpBandL += f * (pL - bpLowL - 0.55f * bpBandL)
            bpLowR += f * bpBandR; bpBandR += f * (pR - bpLowR - 0.55f * bpBandR)
            outL[i] = bpBandL * (0.20f * (0.35f + 0.45f * wm1 + 0.55f * ceL))
            outR[i] = bpBandR * (0.20f * (0.35f + 0.45f * wm2 + 0.55f * ceR))
        }
        state.windMod1 = wm1; state.windMod2 = wm2; state.windTarget1 = wt1; state.windTarget2 = wt2; state.windSampleCounter = wc
        state.crackleEnvL = ceL; state.crackleEnvR = ceR
        state.bpLowL = bpLowL; state.bpBandL = bpBandL; state.bpLowR = bpLowR; state.bpBandR = bpBandR
    }

    private fun renderPondFrogs(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val frogActivity = slot.primary; val c1 = slot.coef1; val waterGain = 0.38f + slot.secondary * 0.42f
        val step = pinkBrownStep; val invStep = invPinkBrownStep; val rms = brownRmsScale
        val lp2A = alphaFrogLp; val twoPi = DspMath.TWO_PI; val srInv = twoPiInvSr
        val preview = slot.previewRequested; slot.previewRequested = false
        val frogEnabled = frogActivity > 0.02f || preview
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR; var lp2L = state.lp2L
        var evAct = state.eventActiveSamples; var evTot = state.eventTotalSamples.coerceAtLeast(1)
        var evCd = if (preview) 0 else state.eventCooldown
        var subRem = state.subBurstRemaining; var subCd = state.subBurstCooldown
        var auxPh1 = state.auxPhase1; var baseInc = srInv * state.auxFreq1
        var panL = state.eventPanL; var panR = state.eventPanR
        for (i in 0 until count) {
            bL = (bL + step * synth.nextSignedInline()) * invStep
            bR = (bR + step * synth.nextSignedInline()) * invStep
            lpL += (bL * rms - lpL) * c1; lpR += (bR * rms - lpR) * c1
            var fL = 0f; var fR = 0f
            if (frogEnabled) {
                if (evAct > 0) {
                    val progress = 1f - (evAct.toFloat() / evTot.toFloat())
                    val bellEnv = DspMath.fastSin(progress * PI)
                    val ribbitPulse = 0.52f + 0.48f * DspMath.fastSin(progress * state.frogPulseRate * PI)
                    auxPh1 += baseInc * (1.0 + state.frogGlide * progress)
                    if (auxPh1 >= twoPi) auxPh1 -= twoPi
                    val rawCall = if (state.frogStyle == 2) {
                        DspMath.fastSin(auxPh1) * 0.78f + DspMath.fastSin(auxPh1 * 2.0) * 0.16f
                    } else {
                        DspMath.fastSin(auxPh1) * 0.65f + DspMath.fastSin(auxPh1 * 2.0) * 0.25f
                    }
                    lp2L += (rawCall - lp2L) * lp2A
                    val tone = lp2L * bellEnv * ribbitPulse * state.frogGain * (0.08f + frogActivity * 0.09f)
                    fL = tone * panL; fR = tone * panR
                    evAct--
                } else if (subRem > 0) {
                    if (--subCd <= 0) {
                        subRem--
                        evTot = (sampleRate * (0.12 + synth.nextUnitInline() * 0.11)).toInt().coerceAtLeast(1)
                        evAct = evTot
                        subCd = (sampleRate * (0.15 + synth.nextUnitInline() * 0.22)).toInt().coerceAtLeast(1)
                    }
                } else if (--evCd <= 0) {
                    val pan = 0.06f + synth.nextUnitInline() * 0.88f
                    state.eventPan = pan; panL = DspMath.equalPowerPanL(pan, 0.90f); panR = DspMath.equalPowerPanR(pan, 0.90f)
                    val style = synth.nextIntInline(3); state.frogStyle = style
                    val freq = when (style) {
                        0 -> { state.frogPulseRate = 6.0 + synth.nextUnitInline() * 4.0; state.frogGlide = -0.10 - synth.nextUnitInline() * 0.09; subRem = 1 + synth.nextIntInline(2); 82.0 + synth.nextUnitInline() * 44.0 }
                        1 -> { state.frogPulseRate = 10.0 + synth.nextUnitInline() * 5.0; state.frogGlide = -0.16 + synth.nextUnitInline() * 0.08; subRem = 2 + synth.nextIntInline(2); 128.0 + synth.nextUnitInline() * 56.0 }
                        else -> { state.frogPulseRate = 12.0 + synth.nextUnitInline() * 6.0; state.frogGlide = 0.06 - synth.nextUnitInline() * 0.14; subRem = 1 + synth.nextIntInline(3); 190.0 + synth.nextUnitInline() * 90.0 }
                    }
                    state.auxFreq1 = freq; baseInc = srInv * freq
                    state.frogGain = 0.65f + synth.nextUnitInline() * 0.50f
                    subCd = 1
                    val meanPause = 5.4 - frogActivity * 3.4
                    evCd = (sampleRate * synth.nextOrganicWait(meanPause, 1.0, meanPause * 3.0)).toInt()
                }
            }
            outL[i] = lpL * waterGain + fL
            outR[i] = lpR * waterGain + fR
        }
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR; state.lp2L = lp2L
        state.eventActiveSamples = evAct; state.eventTotalSamples = evTot; state.eventCooldown = evCd
        state.subBurstRemaining = subRem; state.subBurstCooldown = subCd; state.auxPhase1 = auxPh1
        state.eventPanL = panL; state.eventPanR = panR
    }

    private fun renderSummerCicadas(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val f = slot.coef1; val dp1 = slot.doubleParam1; val dp2 = slot.doubleParam2
        val bpBase = 0.08f + slot.secondary * 0.07f; val bGain = 0.38f * brownRmsScale
        val step = pinkBrownStep; val invStep = invPinkBrownStep; val twoPi = DspMath.TWO_PI
        val incMod = incSwell032; val srInv = twoPiInvSr
        var swellMod = state.swellModPhase; var wPh1 = state.wavePhase; var wPh2 = state.wavePhase2
        var aux1 = state.auxPhase1; var aux2 = state.auxPhase2
        var bpLowL = state.bpLowL; var bpBandL = state.bpBandL; var bpLowR = state.bpLowR; var bpBandR = state.bpBandR
        var bL = state.brownL; var bR = state.brownR
        var i = 0
        while (i < count) {
            val chunkEnd = (i + CTRL_CHUNK).coerceAtMost(count)
            val chunkLen = chunkEnd - i
            swellMod += incMod * chunkLen; if (swellMod >= twoPi) swellMod -= twoPi
            val sinMod = DspMath.fastSin(swellMod)
            val drift = 0.85 + 0.30 * sinMod
            wPh1 += dp1 * drift * chunkLen; wPh2 += dp2 * (2.0 - drift) * chunkLen
            if (wPh1 >= twoPi) wPh1 -= twoPi; if (wPh2 >= twoPi) wPh2 -= twoPi
            val pulseL = 0.42f + 0.58f * ((1f - DspMath.fastCos(wPh1)) * 0.5f)
            val pulseR = 0.42f + 0.58f * ((1f - DspMath.fastCos(wPh2 + 0.8)) * 0.5f)
            val bpGainL = bpBase * pulseL; val bpGainR = bpBase * pulseR
            val shGainL = 0.013f * pulseL; val shGainR = 0.013f * pulseR
            val inc1 = srInv * (3380.0 + 42.0 * sinMod)
            val inc2 = srInv * (3840.0 - 38.0 * sinMod)
            for (j in i until chunkEnd) {
                val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.72f)
                val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.72f)
                bpLowL += f * bpBandL; bpBandL += f * (pL - bpLowL - 0.30f * bpBandL)
                bpLowR += f * bpBandR; bpBandR += f * (pR - bpLowR - 0.30f * bpBandR)
                aux1 += inc1; aux2 += inc2
                if (aux1 >= twoPi) aux1 -= twoPi; if (aux2 >= twoPi) aux2 -= twoPi
                val shimmer = DspMath.fastSin(aux1) + DspMath.fastSin(aux2)
                bL = (bL + step * synth.nextSignedInline()) * invStep
                bR = (bR + step * synth.nextSignedInline()) * invStep
                outL[j] = bL * bGain + bpBandL * bpGainL + shimmer * shGainL
                outR[j] = bR * bGain + bpBandR * bpGainR + shimmer * shGainR
            }
            i = chunkEnd
        }
        state.swellModPhase = swellMod; state.wavePhase = wPh1; state.wavePhase2 = wPh2
        state.auxPhase1 = aux1; state.auxPhase2 = aux2
        state.bpLowL = bpLowL; state.bpBandL = bpBandL; state.bpLowR = bpLowR; state.bpBandR = bpBandR
        state.brownL = bL; state.brownR = bR
    }

    private fun renderHeartbeat(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val baseCyc = slot.intParam1; val thumpGain = 0.30f + slot.secondary * 0.24f
        val airGain = 0.14f + slot.secondary * 0.22f; val step = step016; val invStep = invStep016
        val rms = brownRmsScale; val lpA = alphaHeartbeatLp; val dLub = decayLub; val dDub = decayDub
        val minCyc = sampleRate / 2; val minDub = sampleRate * 8 / 44; val maxDub = sampleRate * 15 / 44
        val glide1 = 0.0008 * dtScale; val glide2 = 0.0010 * dtScale; val srInv = twoPiInvSr; val twoPi = DspMath.TWO_PI
        var hrvPh = state.hrvPhase; var cycCnt = state.cycleCounter; var curCyc = state.currentCycleSamples.coerceAtLeast(1)
        var curDub = state.currentDubOffset; var beatStr = state.beatStrength
        var e1 = state.auxEnv1; var e2 = state.auxEnv2; var f1 = state.auxFreq1; var f2 = state.auxFreq2
        var ph1 = state.auxPhase1; var ph2 = state.auxPhase2
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        for (i in 0 until count) {
            hrvPh += incHrv; if (hrvPh >= twoPi) hrvPh -= twoPi
            if (cycCnt == 0) {
                val hrvMul = 1.0 + 0.055 * DspMath.fastSin(hrvPh) + (synth.nextUnitInline() - 0.5) * 0.025
                curCyc = (baseCyc * hrvMul).toInt().coerceAtLeast(minCyc)
                curDub = (curCyc * (0.22 + synth.nextUnitInline() * 0.03)).toInt().coerceIn(minDub, maxDub)
                beatStr = 0.90f + synth.nextUnitInline() * 0.18f
                e1 = beatStr; f1 = 65.0 + synth.nextUnitInline() * 6.0
            } else if (cycCnt == curDub) {
                e2 = (0.62f + synth.nextUnitInline() * 0.12f) * beatStr
                f2 = 79.0 + synth.nextUnitInline() * 7.0
            }
            cycCnt++; if (cycCnt >= curCyc) cycCnt = 0
            var thump = 0f
            if (e1 > 0.0005f) {
                f1 += (38.0 - f1) * glide1
                ph1 += srInv * f1; if (ph1 >= twoPi) ph1 -= twoPi
                thump += DspMath.fastSin(ph1) * e1; e1 *= dLub
            }
            if (e2 > 0.0005f) {
                f2 += (45.0 - f2) * glide2
                ph2 += srInv * f2; if (ph2 >= twoPi) ph2 -= twoPi
                thump += DspMath.fastSin(ph2) * e2; e2 *= dDub
            }
            thump *= thumpGain
            bL = (bL + step * synth.nextSignedInline()) * invStep
            bR = (bR + step * synth.nextSignedInline()) * invStep
            lpL += (bL * rms - lpL) * lpA; lpR += (bR * rms - lpR) * lpA
            outL[i] = thump + lpL * airGain
            outR[i] = thump + lpR * airGain
        }
        state.hrvPhase = hrvPh; state.cycleCounter = cycCnt; state.currentCycleSamples = curCyc
        state.currentDubOffset = curDub; state.beatStrength = beatStr
        state.auxEnv1 = e1; state.auxEnv2 = e2; state.auxFreq1 = f1; state.auxFreq2 = f2
        state.auxPhase1 = ph1; state.auxPhase2 = ph2
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR
    }

    private fun renderAirplaneCabin(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val c2 = slot.coef2; val dp1 = slot.doubleParam1; val dp2 = slot.doubleParam2
        val step = step025; val invStep = invStep025; val rms = brownRmsScale
        val turbineScale = 0.4f + slot.primary * 0.6f; val rGain = 0.95f + slot.primary * 0.45f
        val aGain = 0.06f + slot.secondary * 0.15f; val twoPi = DspMath.TWO_PI; val fourPi = 2.0 * twoPi
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        var lp2L = state.lp2L; var lp2R = state.lp2R; var mp = state.motorPhase; var mp2 = state.motorPhase2
        for (i in 0 until count) {
            val wL = synth.nextSignedInline(); val wR = synth.nextSignedInline()
            bL = (bL + step * wL) * invStep; bR = (bR + step * wR) * invStep
            lpL += (bL * rms - lpL) * c1; lpR += (bR * rms - lpR) * c1
            val pL = synth.nextPinkLInline(state, wL * 0.65f); val pR = synth.nextPinkRInline(state, wR * 0.65f)
            lp2L += (pL - lp2L) * c2; lp2R += (pR - lp2R) * c2
            mp += dp1; mp2 += dp2
            if (mp >= fourPi) mp -= fourPi; if (mp2 >= twoPi) mp2 -= twoPi
            val engL = (DspMath.fastSin(mp) * 0.026f + DspMath.fastSin(mp2) * 0.012f) * turbineScale
            val engR = (DspMath.fastSin(mp + 0.22) * 0.026f + DspMath.fastSin(mp2 - 0.18) * 0.012f) * turbineScale
            outL[i] = lpL * rGain + lp2L * aGain + engL
            outR[i] = lpR * rGain + lp2R * aGain + engR
        }
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR
        state.lp2L = lp2L; state.lp2R = lp2R; state.motorPhase = mp; state.motorPhase2 = mp2
    }

    private fun renderCarInRain(slot: RenderSlot, synth: AmbientSynthesizer, ps: FloatArray, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val c2 = slot.coef2; val c3 = slot.coef3
        val step = brownStep; val invStep = invBrownStep; val rms = brownRmsScale
        val roadGain = 0.75f + slot.primary * 0.65f; val glassGain = 0.06f + slot.secondary * 0.16f
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        var lp2L = state.lp2L; var lp2R = state.lp2R
        for (i in 0 until count) {
            bL = (bL + step * synth.nextSignedInline()) * invStep
            bR = (bR + step * synth.nextSignedInline()) * invStep
            lpL += (bL * rms - lpL) * c1; lpR += (bR * rms - lpR) * c1
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.72f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.72f)
            lp2L += (pL - lp2L) * c2; lp2R += (pR - lp2R) * c2
            if (synth.nextUnitInline() < c3) {
                voices.triggerDropVoice(
                    state = state,
                    amp = 0.030f + synth.nextUnitInline() * 0.062f,
                    pan = 0.04f + synth.nextUnitInline() * 0.92f,
                    freq = 520.0 + synth.nextUnitInline() * 1080.0,
                    chirpPerSample = (-0.008 - synth.nextUnitInline() * 0.018) * dtScale,
                    panSpread = 0.90f,
                    decay = scaleDecay(0.9865f + synth.nextUnitInline() * 0.0060f)
                )
            }
            voices.stepThreeDropVoices(state, state.dropDecay, state.drop2Decay, state.drop3Decay, ps)
            outL[i] = lpL * roadGain + lp2L * glassGain + ps[0]
            outR[i] = lpR * roadGain + lp2R * glassGain + ps[1]
        }
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR; state.lp2L = lp2L; state.lp2R = lp2R
    }

    private fun renderSpaceshipHum(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val dp1 = slot.doubleParam1; val dp2 = slot.doubleParam2; val dp3 = dp1 * 2.0; val dp4 = dp1 * 3.0 + incSpaceshipShimmer
        val step = step018; val invStep = invStep018; val rms = brownRmsScale; val lpA = alphaSpaceshipLp
        val cGain = 0.65f + slot.primary * 0.45f; val shScale = 0.048f * slot.secondary; val twoPi = DspMath.TWO_PI
        var p1 = state.auxPhase1; var p2 = state.auxPhase2; var p3 = state.auxPhase3; var p4 = state.auxPhase4
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        for (i in 0 until count) {
            p1 += dp1; p2 += dp2; p3 += dp3; p4 += dp4
            if (p1 >= twoPi) p1 -= twoPi; if (p2 >= twoPi) p2 -= twoPi
            if (p3 >= twoPi) p3 -= twoPi; if (p4 >= twoPi) p4 -= twoPi
            val h2 = DspMath.fastSin(p3) * 0.05f
            val coreL = (DspMath.fastSin(p1) * 0.14f + h2) * cGain
            val coreR = (DspMath.fastSin(p2) * 0.14f + h2) * cGain
            val shimmer = DspMath.fastSin(p4) * shScale
            bL = (bL + step * synth.nextSignedInline()) * invStep
            bR = (bR + step * synth.nextSignedInline()) * invStep
            lpL += (bL * rms - lpL) * lpA; lpR += (bR * rms - lpR) * lpA
            outL[i] = coreL + shimmer + lpL * 0.56f
            outR[i] = coreR + shimmer + lpR * 0.56f
        }
        state.auxPhase1 = p1; state.auxPhase2 = p2; state.auxPhase3 = p3; state.auxPhase4 = p4
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR
    }

    private fun renderWashingMachine(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val f = slot.coef1; val c2 = slot.coef2; val dp1 = slot.doubleParam1; val dp2 = slot.doubleParam2
        val step = pinkBrownStep; val invStep = invPinkBrownStep; val rms = brownRmsScale
        val humScale = 0.4f + slot.secondary * 0.6f; val twoPi = DspMath.TWO_PI
        var wPh = state.wavePhase; var mp = state.motorPhase
        var bpLowL = state.bpLowL; var bpBandL = state.bpBandL; var bpLowR = state.bpLowR; var bpBandR = state.bpBandR
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        for (i in 0 until count) {
            wPh += dp1; if (wPh >= twoPi) wPh -= twoPi
            val swish = 0.32f + 0.68f * ((1f - DspMath.fastCos(wPh)) * 0.5f)
            val splash = (swish - 0.68f).coerceAtLeast(0f) * 2.2f
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.72f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.72f)
            bpLowL += f * bpBandL; bpBandL += f * (pL - bpLowL - 0.55f * bpBandL)
            bpLowR += f * bpBandR; bpBandR += f * (pR - bpLowR - 0.55f * bpBandR)
            mp += dp2; if (mp >= twoPi) mp -= twoPi
            val drumHum = (DspMath.fastSin(mp) * 0.042f + DspMath.fastSin(mp * 2.0) * 0.016f) * humScale
            bL = (bL + step * synth.nextSignedInline()) * invStep
            bR = (bR + step * synth.nextSignedInline()) * invStep
            lpL += (bL * rms - lpL) * c2; lpR += (bR * rms - lpR) * c2
            val swishGain = 0.18f * swish + 0.09f * splash
            outL[i] = bpBandL * swishGain + lpL * 0.85f + drumHum
            outR[i] = bpBandR * swishGain + lpR * 0.85f + drumHum
        }
        state.wavePhase = wPh; state.motorPhase = mp
        state.bpLowL = bpLowL; state.bpBandL = bpBandL; state.bpLowR = bpLowR; state.bpBandR = bpBandR
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR
    }

    private fun renderClockTick(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val period = slot.intParam1.coerceAtLeast(1); val c1 = slot.coef1
        val dTick = decayTick; val dTrans = decayTickTransient; val srInv = twoPiInvSr; val twoPi = DspMath.TWO_PI
        val preview = slot.previewRequested; slot.previewRequested = false
        var cyc = state.cycleCounter; var e1 = state.auxEnv1; var e2 = state.auxEnv2
        var isTock = state.tickIsTock; var gainMul = state.tickGainMul
        var ph1 = state.auxPhase1; var ph2 = state.auxPhase2
        var inc1 = srInv * state.auxFreq1; var inc2 = srInv * state.auxFreq2
        var lpL = state.lpL; var lpR = state.lpR
        for (i in 0 until count) {
            if ((preview && i == 0) || cyc == 0) {
                e1 = 0.92f + synth.nextUnitInline() * 0.16f
                e2 = 0.72f + synth.nextUnitInline() * 0.28f
                isTock = !isTock
                gainMul = 0.94f + synth.nextUnitInline() * 0.12f
                val f1 = (if (isTock) 640.0 else 790.0) * (0.985 + synth.nextUnitInline() * 0.030)
                val f2 = (if (isTock) 300.0 else 360.0) * (0.985 + synth.nextUnitInline() * 0.030)
                state.auxFreq1 = f1; state.auxFreq2 = f2; inc1 = srInv * f1; inc2 = srInv * f2
            }
            cyc++; if (cyc >= period) cyc = 0
            val pAir = (synth.nextUnitInline() - synth.nextUnitInline()) * 0.008f
            if (e1 > 0.0002f) {
                ph1 += inc1; ph2 += inc2
                if (ph1 >= twoPi) ph1 -= twoPi; if (ph2 >= twoPi) ph2 -= twoPi
                val click = synth.nextSignedInline() * e2 * 0.18f
                e2 *= dTrans
                val rawTick = (DspMath.fastSin(ph1) * 0.55f + DspMath.fastSin(ph2) * 0.45f) * e1 + click
                e1 *= dTick
                lpL += (rawTick - lpL) * c1; lpR += (rawTick - lpR) * c1
                val panBias = if (isTock) 0.58f else 0.42f
                val g = 0.48f * gainMul
                outL[i] = lpL * (g * (1.15f - panBias)) + pAir
                outR[i] = lpR * (g * (0.15f + panBias)) + pAir
            } else {
                e1 = 0f
                outL[i] = pAir; outR[i] = pAir
            }
        }
        state.cycleCounter = cyc; state.auxEnv1 = e1; state.auxEnv2 = e2; state.tickIsTock = isTock
        state.tickGainMul = gainMul; state.auxPhase1 = ph1; state.auxPhase2 = ph2; state.lpL = lpL; state.lpR = lpR
    }

    private fun renderPelletStove(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val blower = slot.primary; val dropRate = slot.secondary; val dp1 = slot.doubleParam1
        val step = step021; val invStep = invStep021; val rms = brownRmsScale
        val lp1A = alphaPelletLp1; val lp2A = alphaPelletLp2; val augA = alphaPelletAuger
        val decCr = decayCracklePellet; val decP2 = decayDropPellet2; val popProb = 0.00028f * probScale
        val fanScale = 0.015f * (0.25f + blower * 0.55f); val augScale = 0.15f + blower * 0.85f
        val srInv = twoPiInvSr; val twoPi = DspMath.TWO_PI; val fiveTwoPi = 5.0 * twoPi
        val preview = slot.previewRequested; slot.previewRequested = false
        if (preview) {
            state.subBurstRemaining = 3; state.subBurstCooldown = 1
        }
        val dropEnabled = dropRate > 0.02f || preview
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        var lp2L = state.lp2L; var lp2R = state.lp2R; var pLpL = state.popLpL; var pLpR = state.popLpR
        var ceL = state.crackleEnvL; var ceR = state.crackleEnvR; var pA = state.popFilterAlpha
        var cyc = state.cycleCounter; var augLen = state.augerCycleLength; var augTgt = state.augerTargetSamples
        var augPitch = state.augerPitchMul; var augEnv = state.auxEnv1; var mp = state.motorPhase
        var d1L = state.dropAmpL; var d1R = state.dropAmpR; var d2L = state.drop2AmpL; var d2R = state.drop2AmpR
        var d1Ph = state.dropPhase; var d2Ph = state.drop2Phase; var d1Dec = state.dropDecay
        var d1Inc = srInv * state.dropFreq; var d2Inc = srInv * state.drop2Freq
        var subRem = state.subBurstRemaining; var subCd = state.subBurstCooldown; var evCd = state.eventCooldown
        for (i in 0 until count) {
            val wL = synth.nextSignedInline(); val wR = synth.nextSignedInline()
            bL = (bL + step * wL) * invStep; bR = (bR + step * wR) * invStep
            lpL += (bL * rms - lpL) * lp1A; lpR += (bR * rms - lpR) * lp1A
            val pL = synth.nextPinkLInline(state, wL * 0.45f); val pR = synth.nextPinkRInline(state, wR * 0.45f)
            lp2L += (pL - lp2L) * lp2A; lp2R += (pR - lp2R) * lp2A
            if (synth.nextUnitInline() < popProb) {
                val pan = 0.08f + synth.nextUnitInline() * 0.84f
                val burst = 0.14f + synth.nextUnitInline() * 0.28f
                ceL = burst * DspMath.equalPowerPanL(pan, 0.88f)
                ceR = burst * DspMath.equalPowerPanR(pan, 0.88f)
                pA = scaleAlpha(0.28f + synth.nextUnitInline() * 0.52f)
            }
            ceL *= decCr; ceR *= decCr
            pLpL += (wL * ceL * 0.08f - pLpL) * pA; pLpR += (wR * ceR * 0.08f - pLpR) * pA
            cyc++
            if (cyc >= augLen) {
                cyc = 0
                augTgt = (sampleRate * (1.7 + synth.nextUnitInline() * 2.2)).toInt()
                augLen = augTgt + (sampleRate * synth.nextOrganicWait(10.5, 4.8, 22.0)).toInt()
                augPitch = 0.93 + synth.nextUnitInline() * 0.16
            }
            augEnv += ((if (cyc < augTgt) 1f else 0f) - augEnv) * augA
            mp += dp1 * augPitch; if (mp >= fiveTwoPi) mp -= fiveTwoPi
            var humTotal = DspMath.fastSin(mp * 0.6) * fanScale
            if (augEnv > 0.001f) {
                humTotal += (DspMath.fastSin(mp) * 0.042f + DspMath.fastSin(mp * 2.0) * 0.018f) * augEnv * augScale
            }
            if (dropEnabled) {
                if (subRem > 0) {
                    if (--subCd <= 0) {
                        subRem--
                        val pan = 0.10f + synth.nextUnitInline() * 0.80f
                        val amp = 0.085f + synth.nextUnitInline() * 0.135f
                        d1L = amp * DspMath.equalPowerPanL(pan, 0.84f); d1R = amp * DspMath.equalPowerPanR(pan, 0.84f)
                        val f1 = 860.0 + synth.nextUnitInline() * 1450.0; state.dropFreq = f1; d1Inc = srInv * f1
                        d2L = d1L * (0.30f + synth.nextUnitInline() * 0.35f); d2R = d1R * (0.30f + synth.nextUnitInline() * 0.35f)
                        val f2 = f1 * (1.42 + synth.nextUnitInline() * 0.52); state.drop2Freq = f2; d2Inc = srInv * f2
                        d1Dec = scaleDecay(0.989f + synth.nextUnitInline() * 0.0055f)
                        subCd = (sampleRate * (0.055 + synth.nextUnitInline() * 0.18)).toInt().coerceAtLeast(1)
                    }
                } else if (--evCd <= 0) {
                    subRem = 1 + synth.nextIntInline(3); subCd = 1
                    val meanWait = 6.2 - dropRate * 4.0
                    evCd = (sampleRate * synth.nextOrganicWait(meanWait, 1.1, meanWait * 2.8)).toInt()
                }
            }
            var clinkL = 0f; var clinkR = 0f
            if (d1L > 0.00015f || d1R > 0.00015f || d2L > 0.00015f || d2R > 0.00015f) {
                d1Ph += d1Inc; d2Ph += d2Inc
                if (d1Ph >= twoPi) d1Ph -= twoPi; if (d2Ph >= twoPi) d2Ph -= twoPi
                val s1 = DspMath.fastSin(d1Ph); val s2 = DspMath.fastSin(d2Ph)
                val tink = s1 * 0.72f + s2 * 0.28f
                clinkL = tink * d1L + s2 * d2L * 0.4f; clinkR = tink * d1R + s2 * d2R * 0.4f
                d1L *= d1Dec; d1R *= d1Dec; d2L *= decP2; d2R *= decP2
            }
            outL[i] = lpL * 0.88f + lp2L * 0.10f + pLpL + humTotal + clinkL
            outR[i] = lpR * 0.88f + lp2R * 0.10f + pLpR + humTotal + clinkR
        }
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR
        state.lp2L = lp2L; state.lp2R = lp2R; state.popLpL = pLpL; state.popLpR = pLpR
        state.crackleEnvL = ceL; state.crackleEnvR = ceR; state.popFilterAlpha = pA
        state.cycleCounter = cyc; state.augerCycleLength = augLen; state.augerTargetSamples = augTgt
        state.augerPitchMul = augPitch; state.auxEnv1 = augEnv; state.motorPhase = mp
        state.dropAmpL = d1L; state.dropAmpR = d1R; state.drop2AmpL = d2L; state.drop2AmpR = d2R
        state.dropPhase = d1Ph; state.drop2Phase = d2Ph; state.dropDecay = d1Dec
        state.subBurstRemaining = subRem; state.subBurstCooldown = subCd; state.eventCooldown = evCd
    }

    private fun renderSingingBowl(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val srInv = twoPiInvSr; val twoPi = DspMath.TWO_PI; val dDamp = decayBowlDamp
        val preview = slot.previewRequested; slot.previewRequested = false
        var evCd = if (preview) 0 else state.eventCooldown
        var e1 = state.auxEnv1; var e2 = state.auxEnv2
        var ph1 = state.auxPhase1; var ph2 = state.auxPhase2; var ph3 = state.auxPhase3; var ph4 = state.auxPhase4; var ph5 = state.auxPhase5
        var inc1 = srInv * state.auxFreq1; var inc2 = inc1 * 1.0038; var inc3 = inc1 * 2.756; var inc4 = inc1 * 5.404; var inc5 = srInv * state.strikeShimmerHz
        var panL = state.eventPanL; var panR = state.eventPanR
        for (i in 0 until count) {
            if (--evCd <= 0) {
                val idx = DspMath.pickNonRepeating(BOWL_NOTES.size, state.lastNoteIdx, synth)
                state.lastNoteIdx = idx
                val nextFreq = BOWL_NOTES[idx] * (0.996 + synth.nextUnitInline() * 0.008)
                val nextPan = 0.10f + synth.nextUnitInline() * 0.80f
                val nextBright = 0.55f + synth.nextUnitInline() * 0.90f
                val nextLevel = 0.72f + synth.nextUnitInline() * 0.36f
                val nextDecay = scaleDecay((0.999980f + slot.secondary * 0.000014f + (synth.nextUnitInline() - 0.5f) * 0.000010f).coerceIn(0.999968f, 0.999996f))
                val nextAtk = scaleAlpha(0.0014f + synth.nextUnitInline() * 0.0038f)
                val nextShimmer = 0.75 + synth.nextUnitInline() * 1.15
                if (e1 < 0.06f) {
                    state.auxFreq1 = nextFreq; state.eventPan = nextPan
                    panL = DspMath.equalPowerPanL(nextPan, 0.72f); panR = DspMath.equalPowerPanR(nextPan, 0.72f)
                    state.strikeBrightness = nextBright; state.strikeLevel = nextLevel
                    state.strikeDecay = nextDecay; state.strikeAttack = nextAtk; state.strikeShimmerHz = nextShimmer
                    inc1 = srInv * nextFreq; inc2 = inc1 * 1.0038; inc3 = inc1 * 2.756; inc4 = inc1 * 5.404; inc5 = srInv * nextShimmer
                    e2 = 1f; state.strikePendingFreq = 0.0
                } else {
                    state.strikePendingFreq = nextFreq; state.strikePendingPan = nextPan
                    state.strikePendingBright = nextBright; state.strikePendingLevel = nextLevel
                    state.strikePendingDecay = nextDecay; state.strikePendingAttack = nextAtk; state.strikePendingShimmer = nextShimmer
                    e2 = 0f
                }
                val meanSec = 18.0 - slot.primary * 10.5
                evCd = (sampleRate * synth.nextOrganicWait(meanSec, 4.2, meanSec * 2.5)).toInt()
            }
            if (state.strikePendingFreq > 0.0) {
                e1 *= dDamp
                if (e1 < 0.035f) {
                    val f = state.strikePendingFreq; val sh = state.strikePendingShimmer; val p = state.strikePendingPan
                    state.auxFreq1 = f; state.eventPan = p
                    panL = DspMath.equalPowerPanL(p, 0.72f); panR = DspMath.equalPowerPanR(p, 0.72f)
                    state.strikeBrightness = state.strikePendingBright; state.strikeLevel = state.strikePendingLevel
                    state.strikeDecay = state.strikePendingDecay; state.strikeAttack = state.strikePendingAttack; state.strikeShimmerHz = sh
                    inc1 = srInv * f; inc2 = inc1 * 1.0038; inc3 = inc1 * 2.756; inc4 = inc1 * 5.404; inc5 = srInv * sh
                    state.strikePendingFreq = 0.0; e2 = 1f
                }
            } else if (e2 > 0.01f) {
                e1 += (state.strikeLevel - e1) * state.strikeAttack
                if (e1 >= state.strikeLevel * 0.94f) e2 = 0f
            } else {
                e1 *= state.strikeDecay
            }
            if (e1 > 0.0001f || e2 > 0.01f) {
                ph1 += inc1; ph2 += inc2; ph3 += inc3; ph4 += inc4; ph5 += inc5
                if (ph1 >= twoPi) ph1 -= twoPi; if (ph2 >= twoPi) ph2 -= twoPi
                if (ph3 >= twoPi) ph3 -= twoPi; if (ph4 >= twoPi) ph4 -= twoPi; if (ph5 >= twoPi) ph5 -= twoPi
                val shimmer = 0.90f + 0.10f * DspMath.fastSin(ph5)
                val overtoneFade = (e1 * e1).coerceIn(0f, 1f) * state.strikeBrightness
                val overtones = (DspMath.fastSin(ph3) * 0.068f + DspMath.fastSin(ph4) * 0.022f) * overtoneFade
                val baseAmp = 0.24f * e1
                outL[i] = (DspMath.fastSin(ph1) * baseAmp + overtones) * shimmer * panL
                outR[i] = (DspMath.fastSin(ph2) * baseAmp + overtones) * shimmer * panR
            } else {
                outL[i] = 0f; outR[i] = 0f
            }
        }
        state.eventCooldown = evCd; state.auxEnv1 = e1; state.auxEnv2 = e2
        state.auxPhase1 = ph1; state.auxPhase2 = ph2; state.auxPhase3 = ph3; state.auxPhase4 = ph4; state.auxPhase5 = ph5
        state.eventPanL = panL; state.eventPanR = panR
    }

    private fun renderWindChimes(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val srInv = twoPiInvSr; val twoPi = DspMath.TWO_PI; val airA = alphaWindChimesAir; val gustA = alphaWindMod2
        val preview = slot.previewRequested; slot.previewRequested = false
        var gustCnt = state.chimeGustCounter; var gustEnv = state.chimeGustEnv; var gustTgt = state.chimeGustTarget
        var lpL = state.lpL; var lpR = state.lpR; var evCd = if (preview) 0 else state.eventCooldown
        var e1 = state.auxEnv1; var e2 = state.auxEnv2; var e3 = state.auxEnv3; var e4 = state.auxEnv4
        var ph1 = state.auxPhase1; var ph2 = state.auxPhase2; var ph3 = state.auxPhase3; var ph4 = state.auxPhase4
        var ph5 = state.auxPhase5; var ph6 = state.auxPhase6; var ph7 = state.auxPhase7; var ph8 = state.auxPhase8
        var i1 = srInv * state.auxFreq1; var i2 = i1 * 2.003; var i3 = srInv * state.auxFreq2; var i4 = i3 * 2.002
        var i5 = srInv * state.auxFreq3; var i6 = i5 * 2.756; var i7 = srInv * state.auxFreq4; var i8 = i7 * 2.004
        for (i in 0 until count) {
            if (--gustCnt <= 0) {
                gustCnt = (sampleRate * (1.2 + synth.nextUnitInline() * 2.8)).toInt()
                gustTgt = if (synth.nextUnitInline() < 0.38f) 0.10f + synth.nextUnitInline() * 0.22f else 0.45f + synth.nextUnitInline() * 0.55f
            }
            gustEnv += (gustTgt - gustEnv) * gustA
            lpL += (synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.5f) - lpL) * airA
            lpR += (synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.5f) - lpR) * airA
            if (--evCd <= 0) {
                val idx = DspMath.pickNonRepeating(CHIME_NOTES.size, state.lastNoteIdx, synth)
                state.lastNoteIdx = idx
                val note = CHIME_NOTES[idx] * (0.997 + synth.nextUnitInline() * 0.006)
                val pan = 0.06f + synth.nextUnitInline() * 0.88f
                val amp = (0.055f + synth.nextUnitInline() * 0.115f) * (0.65f + 0.45f * gustEnv)
                val sizeFrac = 1f - (idx.toFloat() / (CHIME_NOTES.size - 1).toFloat())
                val dec = scaleDecay(0.99990f + sizeFrac * 0.000058f + (synth.nextUnitInline() - 0.5f) * 0.000015f)
                val bright = 0.08f + slot.secondary * 0.18f * (0.65f + synth.nextUnitInline() * 0.70f)
                val panL = DspMath.equalPowerPanL(pan, 0.90f); val panR = DspMath.equalPowerPanR(pan, 0.90f)
                when {
                    e1 <= e2 && e1 <= e3 && e1 <= e4 -> { state.auxFreq1 = note; i1 = srInv * note; i2 = i1 * 2.003; e1 = amp; state.chimeDecay1 = dec; state.chimeBright1 = bright; state.dropAmpL = panL; state.dropAmpR = panR }
                    e2 <= e3 && e2 <= e4 -> { state.auxFreq2 = note; i3 = srInv * note; i4 = i3 * 2.002; e2 = amp; state.chimeDecay2 = dec; state.chimeBright2 = bright; state.drop2AmpL = panL; state.drop2AmpR = panR }
                    e3 <= e4 -> { state.auxFreq3 = note; i5 = srInv * note; i6 = i5 * 2.756; e3 = amp; state.chimeDecay3 = dec; state.chimeBright3 = bright; state.drop3AmpL = panL; state.drop3AmpR = panR }
                    else -> { state.auxFreq4 = note; i7 = srInv * note; i8 = i7 * 2.004; e4 = amp; state.chimeDecay4 = dec; state.chimeBright4 = bright; state.chimePan4L = panL; state.chimePan4R = panR }
                }
                val gustPauseFactor = (1.65 - gustEnv * 1.15).coerceIn(0.45, 1.8)
                val meanGap = (4.6 - slot.primary * 3.1) * gustPauseFactor
                val waitSec = if (synth.nextUnitInline() < gustEnv * 0.55f) 0.22 + synth.nextUnitInline() * 0.85 else synth.nextOrganicWait(meanGap, 0.8, meanGap * 2.8)
                evCd = (sampleRate * waitSec).toInt()
            }
            val air = 0.06f + 0.08f * gustEnv
            var sL = lpL * air; var sR = lpR * air
            if (e1 > 0.0001f) { ph1 += i1; ph2 += i2; if (ph1 >= twoPi) ph1 -= twoPi; if (ph2 >= twoPi) ph2 -= twoPi; val v = (DspMath.fastSin(ph1) * 0.78f + DspMath.fastSin(ph2) * state.chimeBright1) * e1; sL += v * state.dropAmpL; sR += v * state.dropAmpR; e1 *= state.chimeDecay1 }
            if (e2 > 0.0001f) { ph3 += i3; ph4 += i4; if (ph3 >= twoPi) ph3 -= twoPi; if (ph4 >= twoPi) ph4 -= twoPi; val v = (DspMath.fastSin(ph3) * 0.78f + DspMath.fastSin(ph4) * state.chimeBright2) * e2; sL += v * state.drop2AmpL; sR += v * state.drop2AmpR; e2 *= state.chimeDecay2 }
            if (e3 > 0.0001f) { ph5 += i5; ph6 += i6; if (ph5 >= twoPi) ph5 -= twoPi; if (ph6 >= twoPi) ph6 -= twoPi; val v = (DspMath.fastSin(ph5) * 0.76f + DspMath.fastSin(ph6) * (state.chimeBright3 * 0.55f)) * e3; sL += v * state.drop3AmpL; sR += v * state.drop3AmpR; e3 *= state.chimeDecay3 }
            if (e4 > 0.0001f) { ph7 += i7; ph8 += i8; if (ph7 >= twoPi) ph7 -= twoPi; if (ph8 >= twoPi) ph8 -= twoPi; val v = (DspMath.fastSin(ph7) * 0.78f + DspMath.fastSin(ph8) * state.chimeBright4) * e4; sL += v * state.chimePan4L; sR += v * state.chimePan4R; e4 *= state.chimeDecay4 }
            outL[i] = sL; outR[i] = sR
        }
        state.chimeGustCounter = gustCnt; state.chimeGustEnv = gustEnv; state.chimeGustTarget = gustTgt
        state.lpL = lpL; state.lpR = lpR; state.eventCooldown = evCd
        state.auxEnv1 = e1; state.auxEnv2 = e2; state.auxEnv3 = e3; state.auxEnv4 = e4
        state.auxPhase1 = ph1; state.auxPhase2 = ph2; state.auxPhase3 = ph3; state.auxPhase4 = ph4
        state.auxPhase5 = ph5; state.auxPhase6 = ph6; state.auxPhase7 = ph7; state.auxPhase8 = ph8
    }

    private fun renderWarmDronePad(slot: RenderSlot, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val dp1 = slot.doubleParam1; val c1 = slot.coef1; val p1 = slot.primary; val sec = slot.secondary
        val lpMin = alphaWarmDroneMin; val lpMax = alphaWarmDroneMax; val incMod = incSwell022; val twoPi = DspMath.TWO_PI
        val i1 = incDrone1; val i2 = incDrone2; val i3 = incDrone3; val i4 = incDrone4; val i5 = incDrone5; val i6 = incDrone6
        var swellMod = state.swellModPhase; var wPh = state.wavePhase
        var ph1 = state.auxPhase1; var ph2 = state.auxPhase2; var ph3 = state.auxPhase3
        var ph4 = state.auxPhase4; var ph5 = state.auxPhase5; var ph6 = state.auxPhase6
        var lpL = state.lpL; var lpR = state.lpR
        var i = 0
        while (i < count) {
            val chunkEnd = (i + CTRL_CHUNK).coerceAtMost(count)
            val chunkLen = chunkEnd - i
            swellMod += incMod * chunkLen; if (swellMod >= twoPi) swellMod -= twoPi
            wPh += dp1 * (0.76 + 0.44 * DspMath.fastSin(swellMod)) * chunkLen; if (wPh >= twoPi) wPh -= twoPi
            val swell = (1f - DspMath.fastCos(wPh)) * 0.5f
            val breath = (1f - p1 * 0.48f) + p1 * 0.48f * swell
            val lpA = (c1 * (0.65f + 0.65f * swell)).coerceIn(lpMin, lpMax)
            for (j in i until chunkEnd) {
                ph1 += i1; ph2 += i2; ph3 += i3; ph4 += i4; ph5 += i5; ph6 += i6
                if (ph1 >= twoPi) ph1 -= twoPi; if (ph2 >= twoPi) ph2 -= twoPi; if (ph3 >= twoPi) ph3 -= twoPi
                if (ph4 >= twoPi) ph4 -= twoPi; if (ph5 >= twoPi) ph5 -= twoPi; if (ph6 >= twoPi) ph6 -= twoPi
                val common = DspMath.fastSin(ph1) * 0.12f + DspMath.fastSin(ph2) * 0.08f +
                    (DspMath.fastSin(ph5) * 0.048f + DspMath.fastSin(ph6) * 0.032f) * sec
                lpL += (common + DspMath.fastSin(ph3) * 0.065f - lpL) * lpA
                lpR += (common + DspMath.fastSin(ph4) * 0.065f - lpR) * lpA
                outL[j] = lpL * breath
                outR[j] = lpR * breath
            }
            i = chunkEnd
        }
        state.swellModPhase = swellMod; state.wavePhase = wPh
        state.auxPhase1 = ph1; state.auxPhase2 = ph2; state.auxPhase3 = ph3
        state.auxPhase4 = ph4; state.auxPhase5 = ph5; state.auxPhase6 = ph6
        state.lpL = lpL; state.lpR = lpR
    }

    private fun renderBinauralBeats(slot: RenderSlot, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val tgtL = slot.binauralLeft; val tgtR = slot.binauralRight
        val fAlpha = alphaBinauralFreq; val srInv = twoPiInvSr; val twoPi = DspMath.TWO_PI
        var curL = state.currentFreqL; var curR = state.currentFreqR
        var phL = state.phaseL; var phR = state.phaseR
        for (i in 0 until count) {
            curL += (tgtL - curL) * fAlpha
            curR += (tgtR - curR) * fAlpha
            phL += srInv * curL; phR += srInv * curR
            if (phL >= twoPi) phL -= twoPi; if (phR >= twoPi) phR -= twoPi
            outL[i] = DspMath.fastSin(phL) * 0.30f
            outR[i] = DspMath.fastSin(phR) * 0.30f
        }
        state.currentFreqL = curL; state.currentFreqR = curR
        state.phaseL = phL; state.phaseR = phR
    }
}
