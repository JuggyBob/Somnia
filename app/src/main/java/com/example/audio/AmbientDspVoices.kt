package com.example.audio

import com.example.model.SoundType
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

internal object DspMath {
    const val BASE_RATE = 44100.0
    const val TWO_PI = 2.0 * PI
    private const val SIN_LUT_BITS = 12
    private const val SIN_LUT_SIZE = 1 shl SIN_LUT_BITS
    private const val SIN_LUT_MASK = SIN_LUT_SIZE - 1
    private const val SIN_LUT_QUARTER = SIN_LUT_SIZE / 4
    private const val RAD_TO_LUT = SIN_LUT_SIZE / TWO_PI

    private val SIN_LUT = FloatArray(SIN_LUT_SIZE + 1) { idx ->
        sin(idx * TWO_PI / SIN_LUT_SIZE).toFloat()
    }

    fun fastSin(radians: Double): Float {
        val scaled = radians * RAD_TO_LUT
        val base = scaled.toInt()
        val idx = base and SIN_LUT_MASK
        val frac = (scaled - base).toFloat()
        val s0 = SIN_LUT[idx]
        return s0 + (SIN_LUT[idx + 1] - s0) * frac
    }

    fun fastCos(radians: Double): Float {
        val scaled = radians * RAD_TO_LUT + SIN_LUT_QUARTER
        val base = scaled.toInt()
        val idx = base and SIN_LUT_MASK
        val frac = (scaled - base).toFloat()
        val s0 = SIN_LUT[idx]
        return s0 + (SIN_LUT[idx + 1] - s0) * frac
    }

    fun fastSoftClip(x: Float): Float {
        if (x <= -3f) return -1f
        if (x >= 3f) return 1f
        val x2 = x * x
        return x * (27f + x2) / (27f + 9f * x2)
    }

    fun scaleAlpha(alpha44100: Float, sampleRate: Int, dtScale: Double): Float {
        if (sampleRate == 44100) return alpha44100
        return (1.0 - (1.0 - alpha44100.coerceIn(0f, 0.99f)).pow(dtScale))
            .toFloat()
            .coerceIn(0.0001f, 0.96f)
    }

    fun scaleDecay(decay44100: Float, sampleRate: Int, dtScale: Double): Float {
        if (sampleRate == 44100) return decay44100
        return decay44100.toDouble().pow(dtScale).toFloat()
    }

    fun stereoWidthMixL(l: Float, r: Float, width: Float): Float {
        val cross = (1f - width.coerceIn(0f, 1f)) * 0.44f
        return l * (1f - cross) + r * cross
    }

    fun stereoWidthMixR(l: Float, r: Float, width: Float): Float {
        val cross = (1f - width.coerceIn(0f, 1f)) * 0.44f
        return r * (1f - cross) + l * cross
    }
}

internal class LayerDspState {
    var smoothedGain: Float = 0f

    @Volatile
    var previewPending: Boolean = false

    // Pink filter state (Paul Kellet's 7-stage filter, stereo)
    var b0L = 0f; var b1L = 0f; var b2L = 0f; var b3L = 0f; var b4L = 0f; var b5L = 0f; var b6L = 0f
    var b0R = 0f; var b1R = 0f; var b2R = 0f; var b3R = 0f; var b4R = 0f; var b5R = 0f; var b6R = 0f

    // Brown / differentiator / 1-pole LP & HP states
    var brownL = 0f
    var brownR = 0f
    var prevL = 0f
    var prevR = 0f
    var lpL = 0f
    var lpR = 0f
    var lp2L = 0f
    var lp2R = 0f
    var hpL = 0f
    var hpR = 0f

    // 3-voice overlapping droplet / bubble / chime resonators
    var dropAmpL = 0f; var dropAmpR = 0f; var dropPhase = 0.0; var dropFreq = 1400.0; var dropChirp = 0.0
    var drop2AmpL = 0f; var drop2AmpR = 0f; var drop2Phase = 0.0; var drop2Freq = 620.0; var drop2Chirp = 0.0
    var drop3AmpL = 0f; var drop3AmpR = 0f; var drop3Phase = 0.0; var drop3Freq = 980.0; var drop3Chirp = 0.0
    var nextDropVoice = 0

    // Cyclic phases
    var wavePhase = 0.0
    var wavePhase2 = 0.0

    // Wind / general modulators + dual 2-pole resonant bandpass states
    var windMod1 = 0.42f
    var windMod2 = 0.52f
    var windMod3 = 0.48f
    var windTarget1 = 0.45f
    var windTarget2 = 0.55f
    var windTarget3 = 0.50f
    var windSampleCounter = 0
    var bpLowL = 0f; var bpBandL = 0f
    var bpLowR = 0f; var bpBandR = 0f
    var bpLow2L = 0f; var bpBand2L = 0f
    var bpLow2R = 0f; var bpBand2R = 0f

    // Fire / vinyl / radiator crackle burst state
    var crackleEnvL = 0f
    var crackleEnvR = 0f
    var popEnvL = 0f
    var popEnvR = 0f

    // Dedicated multi-stage distant thunder & rolling storm engine
    var thunderEnv = 0f
    var thunderTarget = 0f
    var thunderClapEnv = 0f
    var thunderEchoEnv = 0f
    var thunderEchoCooldown = 0
    var thunderEchoPan = 0.7f
    var thunderCooldown = 0
    var thunderPan = 0.35f
    var thunderLpL = 0f
    var thunderLpR = 0f
    var thunderNoiseL = 0f
    var thunderNoiseR = 0f
    var thunderSubPhase = 0.0
    var thunderSubFreq = 54.0
    var thunderRollPhase = 0.0
    var thunderClapBpLowL = 0f; var thunderClapBpBandL = 0f
    var thunderClapBpLowR = 0f; var thunderClapBpBandR = 0f
    var thunderStrength = 1f

    // Dual-voice cricket / birdsong chirp state
    var chirpPhase1 = 0.0
    var chirpPhase2 = 0.0
    var chirpCooldown = 0
    var chirpActiveSamples = 0
    var chirpTotalSamples = 1
    var chirpPan = 0.5f
    var chirp2Cooldown = 0
    var chirp2ActiveSamples = 0
    var chirp2TotalSamples = 1
    var chirp2Pan = 0.25f

    // Fan / Train / Subway harmonic & cadence phases
    var motorPhase = 0.0
    var motorPhase2 = 0.0
    var railSampleCounter = 0
    var railPulseEnv = 0f
    var cycleCounter = 0
    var tickIsTock = false

    // Binaural double-precision phase accumulators + smoothed frequencies
    var phaseL = 0.0
    var phaseR = 0.0
    var currentFreqL = 200.0
    var currentFreqR = 206.0

    // Event scheduling & echo states
    var eventCooldown = 441
    var eventActiveSamples = 0
    var eventTotalSamples = 1
    var eventPan = 0.5f
    var subBurstRemaining = 0
    var subBurstCooldown = 0

    // Cave drip echo tap queue (2 delayed echoes per drip)
    var echo1Delay = 0; var echo1AmpL = 0f; var echo1AmpR = 0f; var echo1Freq = 900.0
    var echo2Delay = 0; var echo2AmpL = 0f; var echo2AmpR = 0f; var echo2Freq = 900.0

    // Aux oscillators & envelopes (bowls, bells, chimes, glass harp, drones, heartbeat)
    var auxPhase1 = 0.0
    var auxPhase2 = 0.0
    var auxPhase3 = 0.0
    var auxPhase4 = 0.0
    var auxPhase5 = 0.0
    var auxPhase6 = 0.0
    var auxPhase7 = 0.0
    var auxPhase8 = 0.0

    var auxEnv1 = 0f
    var auxEnv2 = 0f
    var auxEnv3 = 0f
    var auxEnv4 = 0f

    var auxFreq1 = 216.0
    var auxFreq2 = 523.25
    var auxFreq3 = 659.25

    // Organic drift LFO state (uncorrelated per-layer slow breathing)
    var driftPhase = 0.0
    var driftSpeed = 0.0

    // Per-layer stereo panning + fade-out metadata retention
    var smoothedPanGainL: Float = 1f
    var smoothedPanGainR: Float = 1f
    var panInitialized: Boolean = false
    var lastType: SoundType = SoundType.WHITE_NOISE
    var lastPrimary: Float = 0.5f
    var lastSecondary: Float = 0.5f
    var lastBinauralLeft: Double = 200.0
    var lastBinauralRight: Double = 206.0
    var lastPan: Float = 0f
    var lastBreathSync: Boolean = false
}

internal class RenderSlot {
    var type: SoundType = SoundType.WHITE_NOISE
    lateinit var state: LayerDspState
    var targetGain: Float = 0f
    var targetPanGainL: Float = 1f
    var targetPanGainR: Float = 1f
    var breathSync: Boolean = false
    var primary: Float = 0f
    var secondary: Float = 0f
    var binauralLeft: Double = 200.0
    var binauralRight: Double = 206.0
    var coef1: Float = 0f
    var coef2: Float = 0f
    var coef3: Float = 0f
    var intParam1: Int = 1
    var intParam2: Int = 1
    var doubleParam1: Double = 0.0
    var doubleParam2: Double = 0.0
    var previewRequested: Boolean = false
}

/**
 * Modular per-sample voice helpers for the multi-stage thunder engine and
 * the 16 newly added procedural ambient/meditative soundscapes.
 */
internal class AmbientDspVoices(
    private val sampleRate: Int
) {
    val dtScale = DspMath.BASE_RATE / sampleRate.toDouble()
    val dtScaleF = dtScale.toFloat()
    val brownRmsScale = (1.0 / sqrt(dtScale)).toFloat()
    val invSampleRate = 1.0 / sampleRate
    val probScale = dtScaleF

    val decayThunderAttack = DspMath.scaleAlpha(0.0018f, sampleRate, dtScale)
    val decayThunderSlow = DspMath.scaleDecay(0.999974f, sampleRate, dtScale)
    val decayThunderEcho = DspMath.scaleDecay(0.999966f, sampleRate, dtScale)
    val decayThunderClap = DspMath.scaleDecay(0.99952f, sampleRate, dtScale)
    val decayThunderFast = DspMath.scaleDecay(0.9992f, sampleRate, dtScale)
    val alphaThunderLp = DspMath.scaleAlpha(0.042f, sampleRate, dtScale)
    val alphaThunderLpStorm = DspMath.scaleAlpha(0.072f, sampleRate, dtScale)
    val alphaThunderMod = DspMath.scaleAlpha(0.00055f, sampleRate, dtScale)
    val alphaHpThunder = DspMath.scaleAlpha(0.009f, sampleRate, dtScale)
    val alphaHpRain = DspMath.scaleAlpha(0.008f, sampleRate, dtScale)
    val alphaHpDownpour = DspMath.scaleAlpha(0.005f, sampleRate, dtScale)
    val decayDrop = DspMath.scaleDecay(0.9922f, sampleRate, dtScale)
    val decayDropCave = DspMath.scaleDecay(0.9945f, sampleRate, dtScale)
    val decayBubble = DspMath.scaleDecay(0.9948f, sampleRate, dtScale)
    val decayCrackle = DspMath.scaleDecay(0.986f, sampleRate, dtScale)
    val decayPop = DspMath.scaleDecay(0.968f, sampleRate, dtScale)
    val decayVinylTick = DspMath.scaleDecay(0.972f, sampleRate, dtScale)
    val decayVinylPop = DspMath.scaleDecay(0.986f, sampleRate, dtScale)
    val decayRadiatorTick = DspMath.scaleDecay(0.989f, sampleRate, dtScale)
    val decayCafeClink = DspMath.scaleDecay(0.9986f, sampleRate, dtScale)
    val decayRailPulse = DspMath.scaleDecay(0.9984f, sampleRate, dtScale)
    val alphaBowlAttack = DspMath.scaleAlpha(0.0028f, sampleRate, dtScale)
    val alphaBellAttack = DspMath.scaleAlpha(0.0085f, sampleRate, dtScale)
    val alphaGlassSwell = DspMath.scaleAlpha(0.00018f, sampleRate, dtScale)
    val alphaBreezeMod1 = DspMath.scaleAlpha(0.00005f, sampleRate, dtScale)
    val alphaBreezeMod2 = DspMath.scaleAlpha(0.00007f, sampleRate, dtScale)
    val alphaCafeMod1 = DspMath.scaleAlpha(0.00045f, sampleRate, dtScale)
    val alphaCafeMod2 = DspMath.scaleAlpha(0.00060f, sampleRate, dtScale)
    val alphaCaveAirLp = DspMath.scaleAlpha(0.032f, sampleRate, dtScale)
    val alphaSteamLp = DspMath.scaleAlpha(0.32f, sampleRate, dtScale)
    val alphaSteamHp = DspMath.scaleAlpha(0.045f, sampleRate, dtScale)
    val alphaVinylLp = DspMath.scaleAlpha(0.28f, sampleRate, dtScale)
    val alphaVinylHp = DspMath.scaleAlpha(0.025f, sampleRate, dtScale)
    val alphaPurrLp = DspMath.scaleAlpha(0.055f, sampleRate, dtScale)
    val alphaFluteAir = DspMath.scaleAlpha(0.085f, sampleRate, dtScale)
    val counter50ms = (sampleRate / 20).coerceAtLeast(1)
    val counter80ms = (sampleRate * 3600 / 44100).coerceAtLeast(1)
    val subwayGapSamples = (sampleRate * 0.21).toInt().coerceAtLeast(1)
    val pinkBrownStep = 0.020f * dtScaleF

    fun triggerThunderStrike(
        state: LayerDspState,
        isStorm: Boolean,
        thunderFreq: Float,
        nextUnit: () -> Float
    ) {
        val minSec = if (isStorm) 7.5 - thunderFreq * 4.2 else 13.5 - thunderFreq * 8.0
        val jitterSec = if (isStorm) 3.5 else 5.0
        state.thunderCooldown = ((minSec + nextUnit() * jitterSec) * sampleRate).toInt().coerceAtLeast(sampleRate * 3)
        state.thunderStrength = if (isStorm) 0.90f + nextUnit() * 0.45f else 0.72f + nextUnit() * 0.38f
        state.thunderTarget = state.thunderStrength
        state.thunderClapEnv = if (isStorm) 0.85f + nextUnit() * 0.45f else 0.48f + nextUnit() * 0.32f
        state.thunderPan = 0.16f + nextUnit() * 0.68f
        state.thunderSubFreq = if (isStorm) 48.0 + nextUnit() * 14.0 else 42.0 + nextUnit() * 12.0
        state.thunderRollPhase = 0.0
        state.thunderEchoCooldown = ((0.85 + nextUnit() * 0.95) * sampleRate).toInt()
        state.thunderEchoPan = (1f - state.thunderPan).coerceIn(0.15f, 0.85f)
    }

    /**
     * Multi-stage distant thunder and rolling storm engine:
     * soft initial crack burst -> deep rolling lowpassed brown+pink rumble ->
     * subtle sub-bass harmonic swell (projects on small phone speakers!) ->
     * delayed stereo-mirrored horizon echo.
     */
    fun renderThunderComponent(
        state: LayerDspState,
        thunderFreq: Float,
        isStorm: Boolean,
        previewNow: Boolean,
        nextUnit: () -> Float,
        nextSigned: () -> Float,
        outPair: FloatArray
    ) {
        if (previewNow) {
            triggerThunderStrike(state, isStorm, thunderFreq.coerceAtLeast(0.5f), nextUnit)
        } else if (thunderFreq > 0.01f) {
            state.thunderCooldown--
            if (state.thunderCooldown <= 0) {
                triggerThunderStrike(state, isStorm, thunderFreq, nextUnit)
            }
        }

        if (thunderFreq > 0.01f || previewNow || state.thunderTarget > 0.01f) {
            if (state.thunderTarget > 0.01f) {
                state.thunderEnv += (state.thunderTarget - state.thunderEnv) * decayThunderAttack
                if (state.thunderEnv >= state.thunderTarget * 0.90f) {
                    state.thunderTarget = 0f
                }
            } else {
                state.thunderEnv *= decayThunderSlow
            }

            if (state.thunderEchoCooldown > 0) {
                state.thunderEchoCooldown--
                if (state.thunderEchoCooldown == 0 && state.thunderStrength > 0.1f) {
                    state.thunderEchoEnv = state.thunderStrength * if (isStorm) 0.72f else 0.58f
                }
            }
            state.thunderEchoEnv *= decayThunderEcho
            state.thunderClapEnv *= decayThunderClap
        } else {
            state.thunderTarget = 0f
            state.thunderEnv *= decayThunderFast
            state.thunderEchoEnv *= decayThunderFast
            state.thunderClapEnv *= decayThunderFast
            state.thunderEchoCooldown = 0
        }

        val combinedEnv = state.thunderEnv + state.thunderEchoEnv * 0.85f
        if (combinedEnv > 0.001f || state.thunderClapEnv > 0.002f) {
            val tW1 = nextSigned()
            val tW2 = nextSigned()
            // Richer low-mid rumble generator (higher step gives usable energy after LP!)
            val step = 0.036f * dtScaleF
            state.thunderNoiseL = (state.thunderNoiseL + step * tW1) / (1f + step)
            state.thunderNoiseR = (state.thunderNoiseR + step * tW2) / (1f + step)

            val lpAlpha = if (isStorm) alphaThunderLpStorm else alphaThunderLp
            val boostedL = state.thunderNoiseL * brownRmsScale * 3.1f
            val boostedR = state.thunderNoiseR * brownRmsScale * 3.1f
            state.thunderLpL += (boostedL - state.thunderLpL) * lpAlpha
            state.thunderLpR += (boostedR - state.thunderLpR) * lpAlpha

            state.windSampleCounter++
            if (state.windSampleCounter >= counter50ms) {
                state.windSampleCounter = 0
                state.windTarget1 = 0.40f + nextUnit() * 0.60f
            }
            state.windMod1 += (state.windTarget1 - state.windMod1) * alphaThunderMod

            state.thunderRollPhase += DspMath.TWO_PI * (0.48 + state.windMod1 * 0.35) * invSampleRate
            if (state.thunderRollPhase >= DspMath.TWO_PI) state.thunderRollPhase -= DspMath.TWO_PI
            val rollingSwell = 0.62f + 0.38f * (0.5f + 0.5f * DspMath.fastSin(state.thunderRollPhase))

            state.thunderSubPhase += DspMath.TWO_PI * state.thunderSubFreq * invSampleRate
            if (state.thunderSubPhase >= DspMath.TWO_PI) state.thunderSubPhase -= DspMath.TWO_PI
            // Subtle 2nd harmonic so distant thunder is clearly audible on small phone speakers too
            val subBody = (DspMath.fastSin(state.thunderSubPhase) * 0.65f +
                DspMath.fastSin(state.thunderSubPhase * 2.01) * 0.35f) * 0.095f * rollingSwell

            // Muffled distant initial crack/clap bandpass (~190 Hz distant, ~340 Hz storm)
            var clapL = 0f
            var clapR = 0f
            if (state.thunderClapEnv > 0.002f) {
                val clapHz = if (isStorm) 320.0 else 185.0
                val fClap = (2.0 * sin(PI * clapHz / sampleRate)).toFloat()
                state.thunderClapBpLowL += fClap * state.thunderClapBpBandL
                state.thunderClapBpBandL += fClap * (tW1 * 0.55f - state.thunderClapBpLowL - 0.62f * state.thunderClapBpBandL)
                state.thunderClapBpLowR += fClap * state.thunderClapBpBandR
                state.thunderClapBpBandR += fClap * (tW2 * 0.55f - state.thunderClapBpLowR - 0.62f * state.thunderClapBpBandR)
                val clapGain = state.thunderClapEnv * (if (isStorm) 0.36f else 0.22f)
                clapL = state.thunderClapBpBandL * clapGain
                clapR = state.thunderClapBpBandR * clapGain
            }

            val rumbleScale = if (isStorm) 0.92f else 0.72f
            val mainLevel = state.thunderEnv * rollingSwell * (0.68f + 0.32f * state.windMod1) * rumbleScale
            val echoLevel = state.thunderEchoEnv * (0.58f + 0.42f * state.windMod1) * rumbleScale * 0.78f

            val mainPanL = 1.18f - state.thunderPan * 0.52f
            val mainPanR = 0.66f + state.thunderPan * 0.52f
            val echoPanL = 1.14f - state.thunderEchoPan * 0.48f
            val echoPanR = 0.66f + state.thunderEchoPan * 0.48f

            outPair[0] = (state.thunderLpL + subBody) * mainLevel * mainPanL +
                state.thunderLpL * echoLevel * echoPanL + clapL * mainPanL
            outPair[1] = (state.thunderLpR + subBody) * mainLevel * mainPanR +
                state.thunderLpR * echoLevel * echoPanR + clapR * mainPanR
        } else {
            outPair[0] = 0f
            outPair[1] = 0f
        }
    }

    fun triggerDropVoice(
        state: LayerDspState,
        amp: Float,
        pan: Float,
        freq: Double,
        chirpPerSample: Double = 0.0,
        panSpread: Float = 0.72f
    ) {
        val gL = amp * (1f - pan * panSpread)
        val gR = amp * ((1f - panSpread) + pan * panSpread)
        when (state.nextDropVoice) {
            0 -> {
                state.dropAmpL = gL; state.dropAmpR = gR; state.dropFreq = freq; state.dropChirp = chirpPerSample; state.dropPhase = 0.0
            }
            1 -> {
                state.drop2AmpL = gL; state.drop2AmpR = gR; state.drop2Freq = freq; state.drop2Chirp = chirpPerSample; state.drop2Phase = 0.0
            }
            else -> {
                state.drop3AmpL = gL; state.drop3AmpR = gR; state.drop3Freq = freq; state.drop3Chirp = chirpPerSample; state.drop3Phase = 0.0
            }
        }
        state.nextDropVoice = (state.nextDropVoice + 1) % 3
    }

    fun stepThreeDropVoices(
        state: LayerDspState,
        decay1: Float,
        decay2: Float,
        decay3: Float,
        outPair: FloatArray
    ) {
        var sL = 0f
        var sR = 0f
        if (state.dropAmpL > 0.00012f || state.dropAmpR > 0.00012f) {
            state.dropFreq = (state.dropFreq + state.dropChirp).coerceIn(120.0, 6000.0)
            state.dropPhase += DspMath.TWO_PI * state.dropFreq * invSampleRate
            if (state.dropPhase >= DspMath.TWO_PI) state.dropPhase -= DspMath.TWO_PI
            val p = DspMath.fastSin(state.dropPhase)
            sL += p * state.dropAmpL
            sR += p * state.dropAmpR
            state.dropAmpL *= decay1
            state.dropAmpR *= decay1
        }
        if (state.drop2AmpL > 0.00012f || state.drop2AmpR > 0.00012f) {
            state.drop2Freq = (state.drop2Freq + state.drop2Chirp).coerceIn(120.0, 6000.0)
            state.drop2Phase += DspMath.TWO_PI * state.drop2Freq * invSampleRate
            if (state.drop2Phase >= DspMath.TWO_PI) state.drop2Phase -= DspMath.TWO_PI
            val p = DspMath.fastSin(state.drop2Phase)
            sL += p * state.drop2AmpL
            sR += p * state.drop2AmpR
            state.drop2AmpL *= decay2
            state.drop2AmpR *= decay2
        }
        if (state.drop3AmpL > 0.00012f || state.drop3AmpR > 0.00012f) {
            state.drop3Freq = (state.drop3Freq + state.drop3Chirp).coerceIn(120.0, 6000.0)
            state.drop3Phase += DspMath.TWO_PI * state.drop3Freq * invSampleRate
            if (state.drop3Phase >= DspMath.TWO_PI) state.drop3Phase -= DspMath.TWO_PI
            val p = DspMath.fastSin(state.drop3Phase)
            sL += p * state.drop3AmpL
            sR += p * state.drop3AmpR
            state.drop3AmpL *= decay3
            state.drop3AmpR *= decay3
        }
        outPair[0] = sL
        outPair[1] = sR
    }

    fun populateNewVoiceSlot(slot: RenderSlot) {
        when (slot.type) {
            SoundType.RAIN_ON_TENT -> {
                slot.coef1 = DspMath.scaleAlpha(0.14f + slot.primary * 0.28f, sampleRate, dtScale)
                val bodyHz = 280.0 + (1.0 - slot.secondary) * 210.0
                slot.coef2 = (2.0 * sin(PI * bodyHz / sampleRate)).toFloat()
                slot.coef3 = (0.0008f + slot.primary * 0.0018f) * probScale
            }
            SoundType.FOREST_MORNING -> {
                slot.coef1 = DspMath.scaleAlpha(0.05f + slot.secondary * 0.14f, sampleRate, dtScale)
                val breezeHz = 360.0 + slot.secondary * 340.0
                slot.coef2 = (2.0 * sin(PI * breezeHz / sampleRate)).toFloat()
            }
            SoundType.MOUNTAIN_BREEZE -> {
                slot.coef1 = 220f + slot.secondary * 220f
                slot.coef2 = 0.28f + slot.primary * 0.38f
                slot.coef3 = 0.32f - slot.primary * 0.10f
            }
            SoundType.UNDERWATER -> {
                slot.coef1 = DspMath.scaleAlpha(0.035f + (1f - slot.primary) * 0.075f, sampleRate, dtScale)
                slot.coef2 = (0.0003f + slot.secondary * 0.0012f) * probScale
                slot.doubleParam1 = DspMath.TWO_PI / (sampleRate * (9.5 - slot.primary * 3.0))
            }
            SoundType.CAVE_DRIPPING -> {
                slot.coef1 = DspMath.scaleAlpha(0.04f + slot.secondary * 0.06f, sampleRate, dtScale)
                val caveHz = 120.0 + (1.0 - slot.secondary) * 90.0
                slot.coef2 = (2.0 * sin(PI * caveHz / sampleRate)).toFloat()
            }
            SoundType.CAMPFIRE_NIGHT -> {
                slot.coef1 = DspMath.scaleAlpha(0.05f + slot.primary * 0.12f, sampleRate, dtScale)
                slot.coef2 = (0.00018f + slot.primary * 0.00095f) * probScale
                slot.coef3 = (0.00005f + slot.primary * 0.00028f) * probScale
            }
            SoundType.THUNDERSTORM -> {
                val intensity = slot.primary.coerceAtLeast(0.15f)
                slot.primary = intensity
                slot.coef1 = DspMath.scaleAlpha(0.24f + intensity * 0.42f, sampleRate, dtScale)
                slot.coef2 = (0.00065f + intensity * 0.0014f) * probScale
            }
            SoundType.CAT_PURRING -> {
                val breathSec = 4.2 - slot.primary * 1.4
                slot.doubleParam1 = DspMath.TWO_PI / (sampleRate * breathSec)
                slot.doubleParam2 = DspMath.TWO_PI * (24.5 + slot.primary * 3.5) / sampleRate
            }
            SoundType.VINYL_CRACKLE -> {
                slot.coef1 = (0.00022f + slot.primary * 0.0011f) * probScale
                slot.coef2 = (0.00005f + slot.primary * 0.00026f) * probScale
                slot.coef3 = DspMath.scaleAlpha(0.12f + (1f - slot.secondary) * 0.24f, sampleRate, dtScale)
            }
            SoundType.COFFEE_SHOP -> {
                slot.coef1 = DspMath.scaleAlpha(0.045f + slot.primary * 0.10f, sampleRate, dtScale)
                slot.coef2 = (0.00003f + slot.secondary * 0.00012f) * probScale
            }
            SoundType.SAILING_BOAT -> {
                val swellSec = 6.8 - slot.primary * 2.2
                slot.doubleParam1 = DspMath.TWO_PI / (sampleRate * swellSec)
                slot.coef1 = DspMath.scaleAlpha(0.06f + slot.primary * 0.12f, sampleRate, dtScale)
            }
            SoundType.STEAM_RADIATOR -> {
                slot.coef1 = DspMath.scaleAlpha(0.18f + slot.primary * 0.34f, sampleRate, dtScale)
                slot.coef2 = (0.00006f + slot.secondary * 0.00024f) * probScale
                slot.doubleParam1 = DspMath.TWO_PI * 108.0 / sampleRate
            }
            SoundType.SUBWAY_HUM -> {
                val cycleSec = 1.65 - slot.primary * 0.72
                slot.intParam1 = (sampleRate * cycleSec).toInt().coerceAtLeast(sampleRate / 2)
                slot.coef1 = DspMath.scaleAlpha(0.04f + (1f - slot.secondary) * 0.11f, sampleRate, dtScale)
                slot.doubleParam1 = DspMath.TWO_PI * (52.0 + slot.primary * 16.0) / sampleRate
            }
            SoundType.GLASS_HARP -> {
                slot.doubleParam1 = DspMath.TWO_PI / (sampleRate * (11.0 - slot.primary * 5.0))
                slot.coef1 = DspMath.scaleAlpha(0.035f + slot.secondary * 0.09f, sampleRate, dtScale)
            }
            SoundType.SOFT_FLUTE_DRONE -> {
                slot.doubleParam1 = DspMath.TWO_PI / (sampleRate * 8.5)
                slot.doubleParam2 = DspMath.TWO_PI * 5.2 / sampleRate
                slot.coef1 = DspMath.scaleAlpha(0.03f + slot.secondary * 0.08f, sampleRate, dtScale)
            }
            SoundType.TEMPLE_BELLS -> {
                slot.coef1 = DspMath.scaleDecay(0.999985f + slot.secondary * 0.000010f, sampleRate, dtScale)
            }
            else -> Unit
        }
    }

    fun renderNewVoice(
        slot: RenderSlot,
        nextUnit: () -> Float,
        nextSigned: () -> Float,
        nextIntBound: (Int) -> Int,
        nextPinkL: (LayerDspState, Float) -> Float,
        nextPinkR: (LayerDspState, Float) -> Float,
        pairScratch: FloatArray,
        outPair: FloatArray
    ) {
        val state = slot.state
        val preview = slot.previewRequested
        when (slot.type) {
            SoundType.RAIN_ON_TENT -> {
                val pL = nextPinkL(state, (nextUnit() - nextUnit()) * 0.78f)
                val pR = nextPinkR(state, (nextUnit() - nextUnit()) * 0.78f)
                state.lpL += (pL - state.lpL) * slot.coef1
                state.lpR += (pR - state.lpR) * slot.coef1
                state.hpL += (state.lpL - state.hpL) * alphaHpRain
                state.hpR += (state.lpR - state.hpR) * alphaHpRain

                val f = slot.coef2
                state.bpLowL += f * state.bpBandL
                state.bpBandL += f * (pL - state.bpLowL - 0.36f * state.bpBandL)
                state.bpLowR += f * state.bpBandR
                state.bpBandR += f * (pR - state.bpLowR - 0.36f * state.bpBandR)

                if (nextUnit() < slot.coef3) {
                    val pan = nextUnit()
                    val amp = 0.045f + nextUnit() * 0.085f
                    val baseFreq = 520.0 + nextUnit() * 680.0 + (1.0 - slot.secondary) * 260.0
                    triggerDropVoice(state, amp, pan, baseFreq, -0.028 * dtScale, panSpread = 0.76f)
                }
                stepThreeDropVoices(state, decayDrop, decayDrop, decayDrop, pairScratch)

                val bedScale = 0.14f + slot.primary * 0.12f
                val tentScale = 0.12f + (1f - slot.secondary) * 0.10f
                outPair[0] = (state.lpL - state.hpL) * bedScale + state.bpBandL * tentScale + pairScratch[0]
                outPair[1] = (state.lpR - state.hpR) * bedScale + state.bpBandR * tentScale + pairScratch[1]
            }

            SoundType.FOREST_MORNING -> {
                state.windSampleCounter++
                if (state.windSampleCounter >= counter80ms) {
                    state.windSampleCounter = 0
                    state.windTarget1 = 0.30f + nextUnit() * 0.70f
                    state.windTarget2 = 0.25f + nextUnit() * 0.75f
                }
                state.windMod1 += (state.windTarget1 - state.windMod1) * alphaBreezeMod1
                state.windMod2 += (state.windTarget2 - state.windMod2) * alphaBreezeMod2

                val pL = nextPinkL(state, (nextUnit() - nextUnit()) * 0.72f)
                val pR = nextPinkR(state, (nextUnit() - nextUnit()) * 0.72f)
                val f = slot.coef2
                state.bpLowL += f * state.bpBandL
                state.bpBandL += f * (pL - state.bpLowL - 0.58f * state.bpBandL)
                state.bpLowR += f * state.bpBandR
                state.bpBandR += f * (pR - state.bpLowR - 0.58f * state.bpBandR)
                val breezeL = state.bpBandL * (0.14f + slot.secondary * 0.14f) * (0.55f + 0.45f * state.windMod1)
                val breezeR = state.bpBandR * (0.14f + slot.secondary * 0.14f) * (0.55f + 0.45f * state.windMod2)

                val birdActivity = slot.primary
                var birdL = 0f
                var birdR = 0f
                if (preview || (birdActivity > 0.02f && state.chirpActiveSamples <= 0 && state.chirpCooldown <= 0)) {
                    state.chirpTotalSamples = (sampleRate * (0.28 + nextUnit() * 0.24)).toInt().coerceAtLeast(1)
                    state.chirpActiveSamples = state.chirpTotalSamples
                    state.chirpPan = 0.12f + nextUnit() * 0.76f
                    state.auxFreq1 = 1850.0 + nextUnit() * 1150.0
                    val minPause = 3.8 - birdActivity * 2.5
                    state.chirpCooldown = (sampleRate * (minPause + nextUnit() * 3.0)).toInt()
                }
                if (state.chirpActiveSamples > 0) {
                    val prog = 1f - (state.chirpActiveSamples.toFloat() / state.chirpTotalSamples.toFloat())
                    val twoSyllable = if (prog < 0.45f) {
                        DspMath.fastSin((prog / 0.45f) * PI)
                    } else if (prog > 0.55f) {
                        DspMath.fastSin(((prog - 0.55f) / 0.45f) * PI)
                    } else 0f
                    val glideHz = state.auxFreq1 * (1.0 + 0.22 * DspMath.fastSin(prog * 3.5 * PI))
                    state.chirpPhase1 += DspMath.TWO_PI * glideHz * invSampleRate
                    if (state.chirpPhase1 >= DspMath.TWO_PI) state.chirpPhase1 -= DspMath.TWO_PI
                    val tone = DspMath.fastSin(state.chirpPhase1) * twoSyllable * (0.045f + birdActivity * 0.035f)
                    birdL = tone * (1f - state.chirpPan * 0.75f)
                    birdR = tone * (0.25f + state.chirpPan * 0.75f)
                    state.chirpActiveSamples--
                } else {
                    state.chirpCooldown--
                }
                outPair[0] = breezeL + birdL
                outPair[1] = breezeR + birdR
            }

            SoundType.MOUNTAIN_BREEZE -> {
                state.windSampleCounter++
                if (state.windSampleCounter >= counter80ms) {
                    state.windSampleCounter = 0
                    if (nextUnit() < slot.coef2) state.windTarget1 = 0.20f + nextUnit() * 0.80f
                    if (nextUnit() < 0.35f) state.windTarget2 = 0.18f + nextUnit() * 0.82f
                    if (nextUnit() < 0.25f) state.windTarget3 = 0.25f + nextUnit() * 0.75f
                }
                state.windMod1 += (state.windTarget1 - state.windMod1) * alphaBreezeMod1
                state.windMod2 += (state.windTarget2 - state.windMod2) * alphaBreezeMod2
                state.windMod3 += (state.windTarget3 - state.windMod3) * alphaBreezeMod1

                val pL = nextPinkL(state, (nextUnit() - nextUnit()) * 0.82f)
                val pR = nextPinkR(state, (nextUnit() - nextUnit()) * 0.82f)

                val ridgeHzL = (slot.coef1 + state.windMod1 * (160f + slot.primary * 380f)).coerceIn(140f, 1200f)
                val ridgeHzR = (slot.coef1 + state.windMod2 * (160f + slot.primary * 380f)).coerceIn(140f, 1200f)
                val fL = 2f * DspMath.fastSin(PI * ridgeHzL * invSampleRate)
                val fR = 2f * DspMath.fastSin(PI * ridgeHzR * invSampleRate)
                state.bpLowL += fL * state.bpBandL
                state.bpBandL += fL * (pL - state.bpLowL - slot.coef3 * state.bpBandL)
                state.bpLowR += fR * state.bpBandR
                state.bpBandR += fR * (pR - state.bpLowR - slot.coef3 * state.bpBandR)

                val highHz = (680f + state.windMod3 * 640f).coerceIn(500f, 2000f)
                val f2 = 2f * DspMath.fastSin(PI * highHz * invSampleRate)
                state.bpLow2L += f2 * state.bpBand2L
                state.bpBand2L += f2 * (pL - state.bpLow2L - 0.38f * state.bpBand2L)
                state.bpLow2R += f2 * state.bpBand2R
                state.bpBand2R += f2 * (pR - state.bpLow2R - 0.38f * state.bpBand2R)

                val gL = 0.22f * (0.45f + 0.55f * state.windMod1)
                val gR = 0.22f * (0.45f + 0.55f * state.windMod2)
                val air = 0.08f + slot.secondary * 0.14f
                outPair[0] = state.bpBandL * gL + state.bpBand2L * air * state.windMod3
                outPair[1] = state.bpBandR * gR + state.bpBand2R * air * state.windMod3
            }

            SoundType.UNDERWATER -> {
                state.wavePhase += slot.doubleParam1
                if (state.wavePhase >= DspMath.TWO_PI) state.wavePhase -= DspMath.TWO_PI
                val swell = 0.72f + 0.28f * ((1f - DspMath.fastCos(state.wavePhase)) * 0.5f)

                val wL = nextSigned()
                val wR = nextSigned()
                val step = 0.022f * dtScaleF
                state.brownL = (state.brownL + step * wL) / (1f + step)
                state.brownR = (state.brownR + step * wR) / (1f + step)
                state.lpL += (state.brownL * brownRmsScale * 1.4f - state.lpL) * slot.coef1
                state.lpR += (state.brownR * brownRmsScale * 1.4f - state.lpR) * slot.coef1

                val pL = nextPinkL(state, wL * 0.35f)
                val pR = nextPinkR(state, wR * 0.35f)
                state.lp2L += (pL - state.lp2L) * slot.coef1 * 0.65f
                state.lp2R += (pR - state.lp2R) * slot.coef1 * 0.65f

                if (preview || nextUnit() < slot.coef2) {
                    val pan = nextUnit()
                    val amp = 0.055f + nextUnit() * 0.075f
                    val startHz = 240.0 + nextUnit() * 380.0
                    triggerDropVoice(state, amp, pan, startHz, 0.075 * dtScale, panSpread = 0.80f)
                }
                stepThreeDropVoices(state, decayBubble, decayBubble, decayBubble, pairScratch)

                val depthGain = (0.78f + slot.primary * 0.42f) * swell
                outPair[0] = (state.lpL + state.lp2L * 0.28f) * depthGain + pairScratch[0]
                outPair[1] = (state.lpR + state.lp2R * 0.28f) * depthGain + pairScratch[1]
            }

            SoundType.CAVE_DRIPPING -> {
                val pL = nextPinkL(state, (nextUnit() - nextUnit()) * 0.55f)
                val pR = nextPinkR(state, (nextUnit() - nextUnit()) * 0.55f)
                state.lpL += (pL - state.lpL) * alphaCaveAirLp
                state.lpR += (pR - state.lpR) * alphaCaveAirLp
                val f = slot.coef2
                state.bpLowL += f * state.bpBandL
                state.bpBandL += f * (pL - state.bpLowL - 0.30f * state.bpBandL)
                state.bpLowR += f * state.bpBandR
                state.bpBandR += f * (pR - state.bpLowR - 0.30f * state.bpBandR)
                val airL = state.lpL * 0.14f + state.bpBandL * (0.09f + slot.secondary * 0.10f)
                val airR = state.lpR * 0.14f + state.bpBandR * (0.09f + slot.secondary * 0.10f)

                if (preview) {
                    state.eventCooldown = 0
                } else {
                    state.eventCooldown--
                }
                if (state.eventCooldown <= 0) {
                    val pan = 0.18f + nextUnit() * 0.64f
                    val amp = 0.14f + nextUnit() * 0.08f
                    val freq = 720.0 + nextUnit() * 1100.0
                    triggerDropVoice(state, amp, pan, freq, 0.045 * dtScale, panSpread = 0.80f)
                    // Queue 2 authentic cavernous stone echoes
                    val echoScale = 0.32f + slot.secondary * 0.34f
                    state.echo1Delay = (sampleRate * (0.19 + nextUnit() * 0.08)).toInt()
                    state.echo1AmpL = amp * echoScale * (0.35f + pan * 0.55f)
                    state.echo1AmpR = amp * echoScale * (0.90f - pan * 0.55f)
                    state.echo1Freq = freq * 0.992
                    state.echo2Delay = (sampleRate * (0.44 + nextUnit() * 0.14)).toInt()
                    state.echo2AmpL = amp * echoScale * echoScale * 0.85f
                    state.echo2AmpR = amp * echoScale * echoScale * 0.85f
                    state.echo2Freq = freq * 0.985
                    val minWait = 3.2 - slot.primary * 2.2
                    state.eventCooldown = (sampleRate * (minWait + nextUnit() * 2.4)).toInt().coerceAtLeast(sampleRate / 2)
                }
                if (state.echo1Delay > 0) {
                    state.echo1Delay--
                    if (state.echo1Delay == 0) {
                        triggerDropVoice(state, state.echo1AmpL.coerceAtLeast(state.echo1AmpR), 0.7f, state.echo1Freq, 0.02 * dtScale, 0.4f)
                    }
                }
                if (state.echo2Delay > 0) {
                    state.echo2Delay--
                    if (state.echo2Delay == 0) {
                        triggerDropVoice(state, state.echo2AmpL.coerceAtLeast(state.echo2AmpR), 0.3f, state.echo2Freq, 0.015 * dtScale, 0.3f)
                    }
                }
                stepThreeDropVoices(state, decayDropCave, decayDropCave, decayDropCave, pairScratch)
                outPair[0] = airL + pairScratch[0]
                outPair[1] = airR + pairScratch[1]
            }

            SoundType.CAMPFIRE_NIGHT -> {
                val wL = nextSigned()
                val wR = nextSigned()
                val step = 0.022f * dtScaleF
                state.brownL = (state.brownL + step * wL) / (1f + step)
                state.brownR = (state.brownR + step * wR) / (1f + step)
                state.lpL += (state.brownL * brownRmsScale - state.lpL) * slot.coef1
                state.lpR += (state.brownR * brownRmsScale - state.lpR) * slot.coef1

                if (preview || nextUnit() < slot.coef2) {
                    val pan = nextUnit()
                    val burst = 0.30f + nextUnit() * 0.55f
                    state.crackleEnvL = burst * (1f - pan * 0.7f)
                    state.crackleEnvR = burst * (0.3f + pan * 0.7f)
                }
                if (preview || nextUnit() < slot.coef3) {
                    if ((nextIntBound(2)) == 0) state.popEnvL = 0.42f + nextUnit() * 0.48f
                    else state.popEnvR = 0.42f + nextUnit() * 0.48f
                }
                var cL = 0f; var cR = 0f
                if (state.crackleEnvL > 0.0005f || state.popEnvL > 0.0005f) {
                    state.crackleEnvL *= decayCrackle
                    state.popEnvL *= decayPop
                    cL = nextSigned() * (state.crackleEnvL * 0.34f + state.popEnvL * 0.44f)
                }
                if (state.crackleEnvR > 0.0005f || state.popEnvR > 0.0005f) {
                    state.crackleEnvR *= decayCrackle
                    state.popEnvR *= decayPop
                    cR = nextSigned() * (state.crackleEnvR * 0.34f + state.popEnvR * 0.44f)
                }

                // Soft distant night cricket chorus
                val cricketAct = slot.secondary
                var crL = 0f; var crR = 0f
                if (cricketAct > 0.02f) {
                    if (state.chirpActiveSamples > 0) {
                        val prog = 1f - (state.chirpActiveSamples.toFloat() / state.chirpTotalSamples.toFloat())
                        val pulse = 0.5f - 0.5f * DspMath.fastCos(prog * 6.0 * PI)
                        val win = DspMath.fastSin(prog * PI)
                        val env = pulse * win * (0.018f + cricketAct * 0.028f)
                        state.chirpPhase1 += DspMath.TWO_PI * 3720.0 * invSampleRate
                        state.chirpPhase2 += DspMath.TWO_PI * 4080.0 * invSampleRate
                        if (state.chirpPhase1 >= DspMath.TWO_PI) state.chirpPhase1 -= DspMath.TWO_PI
                        if (state.chirpPhase2 >= DspMath.TWO_PI) state.chirpPhase2 -= DspMath.TWO_PI
                        val tone = (DspMath.fastSin(state.chirpPhase1) * 0.65f + DspMath.fastSin(state.chirpPhase2) * 0.35f) * env
                        crL = tone * (1f - state.chirpPan * 0.7f)
                        crR = tone * (0.3f + state.chirpPan * 0.7f)
                        state.chirpActiveSamples--
                    } else {
                        state.chirpCooldown--
                        if (state.chirpCooldown <= 0) {
                            state.chirpTotalSamples = (sampleRate * (0.20 + nextUnit() * 0.08)).toInt().coerceAtLeast(1)
                            state.chirpActiveSamples = state.chirpTotalSamples
                            state.chirpPan = 0.15f + nextUnit() * 0.70f
                            val minPause = 2.4 - cricketAct * 1.6
                            state.chirpCooldown = (sampleRate * (minPause + nextUnit() * 1.8)).toInt()
                        }
                    }
                }
                outPair[0] = state.lpL * 1.15f + cL + crL
                outPair[1] = state.lpR * 1.15f + cR + crR
            }

            SoundType.THUNDERSTORM -> {
                val pL = nextPinkL(state, (nextUnit() - nextUnit()) * 0.90f)
                val pR = nextPinkR(state, (nextUnit() - nextUnit()) * 0.90f)
                state.lpL += (pL - state.lpL) * slot.coef1
                state.lpR += (pR - state.lpR) * slot.coef1
                state.hpL += (state.lpL - state.hpL) * alphaHpDownpour
                state.hpR += (state.lpR - state.hpR) * alphaHpDownpour

                if (nextUnit() < slot.coef2) {
                    triggerDropVoice(state, 0.04f + nextUnit() * 0.07f, nextUnit(), 780.0 + nextUnit() * 1800.0, 0.0, 0.70f)
                }
                stepThreeDropVoices(state, decayDrop, decayDrop, decayDrop, pairScratch)

                val rainScale = 0.18f + slot.primary * 0.16f
                val bedL = (state.lpL - state.hpL) * rainScale + pairScratch[0]
                val bedR = (state.lpR - state.hpR) * rainScale + pairScratch[1]

                renderThunderComponent(state, slot.secondary, isStorm = true, previewNow = preview, nextUnit, nextSigned, pairScratch)
                outPair[0] = bedL + pairScratch[0]
                outPair[1] = bedR + pairScratch[1]
            }

            SoundType.CAT_PURRING -> {
                state.wavePhase += slot.doubleParam1
                if (state.wavePhase >= DspMath.TWO_PI) state.wavePhase -= DspMath.TWO_PI
                // Inhale/exhale bi-phasic envelope (gentle pause between purrs)
                val rawBreath = DspMath.fastSin(state.wavePhase)
                val inhale = (rawBreath.coerceAtLeast(0f))
                val exhale = ((-rawBreath).coerceAtLeast(0f)) * 0.72f
                val purrEnv = 0.18f + 0.82f * (inhale * 0.95f + exhale)

                state.motorPhase += slot.doubleParam2
                if (state.motorPhase >= DspMath.TWO_PI) state.motorPhase -= DspMath.TWO_PI
                val purrTone = DspMath.fastSin(state.motorPhase) * 0.55f +
                    DspMath.fastSin(state.motorPhase * 2.0) * 0.30f +
                    DspMath.fastSin(state.motorPhase * 3.0) * 0.15f

                val pL = nextPinkL(state, nextSigned() * 0.45f)
                val pR = nextPinkR(state, nextSigned() * 0.45f)
                state.lpL += (pL * (0.45f + 0.55f * (purrTone * 0.5f + 0.5f)) - state.lpL) * alphaPurrLp
                state.lpR += (pR * (0.45f + 0.55f * (purrTone * 0.5f + 0.5f)) - state.lpR) * alphaPurrLp

                val rumble = (0.14f + slot.secondary * 0.18f) * purrEnv
                val breathy = (0.28f + slot.secondary * 0.18f) * purrEnv
                outPair[0] = purrTone * rumble + state.lpL * breathy
                outPair[1] = purrTone * rumble + state.lpR * breathy
            }

            SoundType.VINYL_CRACKLE -> {
                val pL = nextPinkL(state, nextSigned() * 0.42f)
                val pR = nextPinkR(state, nextSigned() * 0.42f)
                state.lpL += (pL - state.lpL) * slot.coef3
                state.lpR += (pR - state.lpR) * slot.coef3
                state.hpL += (state.lpL - state.hpL) * alphaVinylHp
                state.hpR += (state.lpR - state.hpR) * alphaVinylHp

                // Subtle 33 RPM turntable surface swell
                state.wavePhase += DspMath.TWO_PI * 0.555 * invSampleRate
                if (state.wavePhase >= DspMath.TWO_PI) state.wavePhase -= DspMath.TWO_PI
                val wobble = 0.85f + 0.15f * DspMath.fastSin(state.wavePhase)

                if (nextUnit() < slot.coef1) {
                    val pan = nextUnit()
                    val b = 0.20f + nextUnit() * 0.45f
                    state.crackleEnvL = b * (1f - pan * 0.65f)
                    state.crackleEnvR = b * (0.35f + pan * 0.65f)
                }
                if (preview || nextUnit() < slot.coef2) {
                    if (nextIntBound(2) == 0) state.popEnvL = 0.48f + nextUnit() * 0.50f
                    else state.popEnvR = 0.48f + nextUnit() * 0.50f
                }
                state.crackleEnvL *= decayVinylTick
                state.crackleEnvR *= decayVinylTick
                state.popEnvL *= decayVinylPop
                state.popEnvR *= decayVinylPop

                val noiseL = (state.lpL - state.hpL) * (0.28f + slot.secondary * 0.16f) * wobble
                val noiseR = (state.lpR - state.hpR) * (0.28f + slot.secondary * 0.16f) * wobble
                val tickL = nextSigned() * (state.crackleEnvL * 0.28f + state.popEnvL * 0.46f)
                val tickR = nextSigned() * (state.crackleEnvR * 0.28f + state.popEnvR * 0.46f)
                outPair[0] = noiseL + tickL
                outPair[1] = noiseR + tickR
            }

            SoundType.COFFEE_SHOP -> {
                state.windSampleCounter++
                if (state.windSampleCounter >= counter50ms) {
                    state.windSampleCounter = 0
                    state.windTarget1 = 0.30f + nextUnit() * 0.70f
                    state.windTarget2 = 0.25f + nextUnit() * 0.75f
                }
                state.windMod1 += (state.windTarget1 - state.windMod1) * alphaCafeMod1
                state.windMod2 += (state.windTarget2 - state.windMod2) * alphaCafeMod2

                val wL = nextSigned()
                val wR = nextSigned()
                state.brownL = (state.brownL + pinkBrownStep * wL) / (1f + pinkBrownStep)
                state.brownR = (state.brownR + pinkBrownStep * wR) / (1f + pinkBrownStep)
                state.lpL += (state.brownL * brownRmsScale - state.lpL) * slot.coef1
                state.lpR += (state.brownR * brownRmsScale - state.lpR) * slot.coef1

                val pL = nextPinkL(state, wL * 0.65f)
                val pR = nextPinkR(state, wR * 0.65f)
                // Soft muffled conversation-like formant swells (completely unintelligible/cozy)
                val f1 = (2.0 * sin(PI * (340.0 + state.windMod1 * 210.0) / sampleRate)).toFloat()
                val f2 = (2.0 * sin(PI * (520.0 + state.windMod2 * 240.0) / sampleRate)).toFloat()
                state.bpLowL += f1 * state.bpBandL
                state.bpBandL += f1 * (pL - state.bpLowL - 0.55f * state.bpBandL)
                state.bpLowR += f2 * state.bpBandR
                state.bpBandR += f2 * (pR - state.bpLowR - 0.55f * state.bpBandR)

                if (preview || nextUnit() < slot.coef2) {
                    val pan = 0.15f + nextUnit() * 0.70f
                    state.auxEnv1 = 0.10f + nextUnit() * 0.08f
                    state.auxFreq1 = 2350.0 + nextUnit() * 900.0
                    state.eventPan = pan
                }
                var clinkL = 0f; var clinkR = 0f
                if (state.auxEnv1 > 0.0005f) {
                    state.auxPhase1 += DspMath.TWO_PI * state.auxFreq1 * invSampleRate
                    state.auxPhase2 += DspMath.TWO_PI * (state.auxFreq1 * 1.48) * invSampleRate
                    if (state.auxPhase1 >= DspMath.TWO_PI) state.auxPhase1 -= DspMath.TWO_PI
                    if (state.auxPhase2 >= DspMath.TWO_PI) state.auxPhase2 -= DspMath.TWO_PI
                    val c = (DspMath.fastSin(state.auxPhase1) * 0.72f + DspMath.fastSin(state.auxPhase2) * 0.28f) * state.auxEnv1
                    clinkL = c * (1f - state.eventPan * 0.7f)
                    clinkR = c * (0.3f + state.eventPan * 0.7f)
                    state.auxEnv1 *= decayCafeClink
                }
                val murmur = 0.16f + slot.primary * 0.14f
                outPair[0] = state.lpL * 0.78f + state.bpBandL * murmur * (0.65f + 0.35f * state.windMod1) + clinkL
                outPair[1] = state.lpR * 0.78f + state.bpBandR * murmur * (0.65f + 0.35f * state.windMod2) + clinkR
            }

            SoundType.SAILING_BOAT -> {
                state.wavePhase += slot.doubleParam1
                if (state.wavePhase >= DspMath.TWO_PI) state.wavePhase -= DspMath.TWO_PI
                val lapL = 0.28f + 0.72f * ((1f - DspMath.fastCos(state.wavePhase)) * 0.5f)
                val lapR = 0.28f + 0.72f * ((1f - DspMath.fastCos(state.wavePhase + 0.9)) * 0.5f)

                val wL = nextSigned()
                val wR = nextSigned()
                val step = 0.025f * dtScaleF
                state.brownL = (state.brownL + step * wL) / (1f + step)
                state.brownR = (state.brownR + step * wR) / (1f + step)
                state.lpL += (state.brownL * brownRmsScale - state.lpL) * slot.coef1
                state.lpR += (state.brownR * brownRmsScale - state.lpR) * slot.coef1

                val pL = nextPinkL(state, wL * 0.55f)
                val pR = nextPinkR(state, wR * 0.55f)
                state.lp2L += (pL - state.lp2L) * 0.12f
                state.lp2R += (pR - state.lp2R) * 0.12f

                // Sparse warm wooden hull creak
                if (preview) state.eventCooldown = 0 else state.eventCooldown--
                if (slot.secondary > 0.02f && state.eventCooldown <= 0) {
                    state.eventTotalSamples = (sampleRate * (0.45 + nextUnit() * 0.45)).toInt().coerceAtLeast(1)
                    state.eventActiveSamples = state.eventTotalSamples
                    state.auxFreq1 = 155.0 + nextUnit() * 85.0
                    state.eventPan = 0.20f + nextUnit() * 0.60f
                    val minWait = 6.5 - slot.secondary * 3.8
                    state.eventCooldown = (sampleRate * (minWait + nextUnit() * 4.0)).toInt()
                }
                var creakL = 0f; var creakR = 0f
                if (state.eventActiveSamples > 0) {
                    val prog = 1f - (state.eventActiveSamples.toFloat() / state.eventTotalSamples.toFloat())
                    val env = DspMath.fastSin(prog * PI) * (0.045f + slot.secondary * 0.045f)
                    val f = state.auxFreq1 * (1.0 - 0.18 * prog) + 6.0 * DspMath.fastSin(prog * 22.0 * PI)
                    state.auxPhase1 += DspMath.TWO_PI * f * invSampleRate
                    if (state.auxPhase1 >= DspMath.TWO_PI) state.auxPhase1 -= DspMath.TWO_PI
                    val c = (DspMath.fastSin(state.auxPhase1) * 0.7f + DspMath.fastSin(state.auxPhase1 * 2.02) * 0.3f) * env
                    creakL = c * (1f - state.eventPan * 0.65f)
                    creakR = c * (0.35f + state.eventPan * 0.65f)
                    state.eventActiveSamples--
                }

                outPair[0] = (state.lpL * 1.1f + state.lp2L * 0.20f) * lapL + creakL
                outPair[1] = (state.lpR * 1.1f + state.lp2R * 0.20f) * lapR + creakR
            }

            SoundType.STEAM_RADIATOR -> {
                val pL = nextPinkL(state, (nextUnit() - nextUnit()) * 0.68f)
                val pR = nextPinkR(state, (nextUnit() - nextUnit()) * 0.68f)
                state.lpL += (pL - state.lpL) * slot.coef1
                state.lpR += (pR - state.lpR) * slot.coef1
                state.hpL += (state.lpL - state.hpL) * alphaSteamHp
                state.hpR += (state.lpR - state.hpR) * alphaSteamHp

                state.wavePhase += DspMath.TWO_PI * 0.22 * invSampleRate
                if (state.wavePhase >= DspMath.TWO_PI) state.wavePhase -= DspMath.TWO_PI
                val steamPulse = 0.76f + 0.24f * DspMath.fastSin(state.wavePhase)

                state.motorPhase += slot.doubleParam1
                if (state.motorPhase >= DspMath.TWO_PI) state.motorPhase -= DspMath.TWO_PI
                val pipeHum = DspMath.fastSin(state.motorPhase) * 0.018f

                if (preview || nextUnit() < slot.coef2) {
                    val pan = 0.25f + nextUnit() * 0.50f
                    state.auxEnv1 = 0.16f + nextUnit() * 0.14f
                    state.auxFreq1 = 1650.0 + nextUnit() * 1200.0
                    state.eventPan = pan
                }
                var tickL = 0f; var tickR = 0f
                if (state.auxEnv1 > 0.0005f) {
                    state.auxPhase1 += DspMath.TWO_PI * state.auxFreq1 * invSampleRate
                    if (state.auxPhase1 >= DspMath.TWO_PI) state.auxPhase1 -= DspMath.TWO_PI
                    val t = DspMath.fastSin(state.auxPhase1) * state.auxEnv1
                    tickL = t * (1f - state.eventPan * 0.6f)
                    tickR = t * (0.4f + state.eventPan * 0.6f)
                    state.auxEnv1 *= decayRadiatorTick
                }

                val hissScale = (0.16f + slot.primary * 0.18f) * steamPulse
                outPair[0] = (state.lpL - state.hpL) * hissScale + pipeHum + tickL
                outPair[1] = (state.lpR - state.hpR) * hissScale + pipeHum + tickR
            }

            SoundType.SUBWAY_HUM -> {
                val wL = nextSigned()
                val wR = nextSigned()
                val step = 0.025f * dtScaleF
                state.brownL = (state.brownL + step * wL) / (1f + step)
                state.brownR = (state.brownR + step * wR) / (1f + step)
                state.lpL += (state.brownL * brownRmsScale - state.lpL) * slot.coef1
                state.lpR += (state.brownR * brownRmsScale - state.lpR) * slot.coef1

                val cycle = slot.intParam1
                state.railSampleCounter = (state.railSampleCounter + 1) % cycle
                if (state.railSampleCounter == 0 || state.railSampleCounter == subwayGapSamples) {
                    state.railPulseEnv = 0.50f + slot.primary * 0.25f
                }
                state.railPulseEnv *= decayRailPulse

                state.motorPhase += slot.doubleParam1
                if (state.motorPhase >= DspMath.TWO_PI) state.motorPhase -= DspMath.TWO_PI
                val traction = (DspMath.fastSin(state.motorPhase) * 0.036f +
                    DspMath.fastSin(state.motorPhase * 1.5) * 0.018f) * (0.45f + 0.55f * slot.primary)

                val tunnelGain = 1.25f + slot.secondary * 0.40f + state.railPulseEnv * 0.72f
                outPair[0] = (state.lpL * 0.85f + state.lpR * 0.15f) * tunnelGain + traction
                outPair[1] = (state.lpR * 0.85f + state.lpL * 0.15f) * tunnelGain + traction
            }

            SoundType.GLASS_HARP -> {
                state.wavePhase += slot.doubleParam1
                if (state.wavePhase >= DspMath.TWO_PI) state.wavePhase -= DspMath.TWO_PI

                if (preview) state.eventCooldown = 0 else state.eventCooldown--
                if (state.eventCooldown <= 0) {
                    val notes = doubleArrayOf(349.23, 440.0, 523.25, 587.33, 659.25, 783.99)
                    state.auxFreq1 = notes[nextIntBound(notes.size)]
                    state.auxFreq2 = notes[nextIntBound(notes.size)]
                    if (state.auxFreq2 == state.auxFreq1) state.auxFreq2 = state.auxFreq1 * 1.498
                    state.eventCooldown = (sampleRate * (9.0 - slot.primary * 4.5 + nextUnit() * 2.5)).toInt()
                }
                // Silky smooth cross-fade pitch glide toward current ethereal dyad
                val tgt1 = state.auxFreq1
                val tgt2 = state.auxFreq2
                state.auxPhase1 += DspMath.TWO_PI * tgt1 * invSampleRate
                state.auxPhase2 += DspMath.TWO_PI * (tgt1 * 1.0028) * invSampleRate
                state.auxPhase3 += DspMath.TWO_PI * tgt2 * invSampleRate
                state.auxPhase4 += DspMath.TWO_PI * (tgt2 * 0.9974) * invSampleRate
                if (state.auxPhase1 >= DspMath.TWO_PI) state.auxPhase1 -= DspMath.TWO_PI
                if (state.auxPhase2 >= DspMath.TWO_PI) state.auxPhase2 -= DspMath.TWO_PI
                if (state.auxPhase3 >= DspMath.TWO_PI) state.auxPhase3 -= DspMath.TWO_PI
                if (state.auxPhase4 >= DspMath.TWO_PI) state.auxPhase4 -= DspMath.TWO_PI

                val swell1 = 0.35f + 0.65f * ((1f - DspMath.fastCos(state.wavePhase)) * 0.5f)
                val swell2 = 0.35f + 0.65f * ((1f - DspMath.fastCos(state.wavePhase + 2.1)) * 0.5f)
                val rawL = (DspMath.fastSin(state.auxPhase1) * 0.11f * swell1 +
                    DspMath.fastSin(state.auxPhase3) * 0.08f * swell2)
                val rawR = (DspMath.fastSin(state.auxPhase2) * 0.11f * swell1 +
                    DspMath.fastSin(state.auxPhase4) * 0.08f * swell2)
                state.lpL += (rawL - state.lpL) * slot.coef1
                state.lpR += (rawR - state.lpR) * slot.coef1
                outPair[0] = state.lpL
                outPair[1] = state.lpR
            }

            SoundType.SOFT_FLUTE_DRONE -> {
                state.wavePhase += slot.doubleParam1
                if (state.wavePhase >= DspMath.TWO_PI) state.wavePhase -= DspMath.TWO_PI
                state.wavePhase2 += slot.doubleParam2
                if (state.wavePhase2 >= DspMath.TWO_PI) state.wavePhase2 -= DspMath.TWO_PI

                val breathSwell = 0.55f + 0.45f * ((1f - DspMath.fastCos(state.wavePhase)) * 0.5f)
                val vib = 1.0 + 0.0045 * DspMath.fastSin(state.wavePhase2)

                // Warm fifth drone (D3 + A3)
                state.auxPhase1 += DspMath.TWO_PI * 146.83 * invSampleRate
                state.auxPhase2 += DspMath.TWO_PI * 220.00 * invSampleRate
                state.auxPhase3 += DspMath.TWO_PI * 293.66 * vib * invSampleRate
                state.auxPhase4 += DspMath.TWO_PI * 587.33 * vib * invSampleRate
                if (state.auxPhase1 >= DspMath.TWO_PI) state.auxPhase1 -= DspMath.TWO_PI
                if (state.auxPhase2 >= DspMath.TWO_PI) state.auxPhase2 -= DspMath.TWO_PI
                if (state.auxPhase3 >= DspMath.TWO_PI) state.auxPhase3 -= DspMath.TWO_PI
                if (state.auxPhase4 >= DspMath.TWO_PI) state.auxPhase4 -= DspMath.TWO_PI

                val drone = (DspMath.fastSin(state.auxPhase1) * 0.095f + DspMath.fastSin(state.auxPhase2) * 0.06f) *
                    (0.45f + slot.secondary * 0.55f)
                val fluteTone = (DspMath.fastSin(state.auxPhase3) * 0.09f + DspMath.fastSin(state.auxPhase4) * 0.025f) * breathSwell

                val pL = nextPinkL(state, (nextUnit() - nextUnit()) * 0.50f)
                val pR = nextPinkR(state, (nextUnit() - nextUnit()) * 0.50f)
                state.lpL += (pL - state.lpL) * alphaFluteAir
                state.lpR += (pR - state.lpR) * alphaFluteAir
                val breathAir = (0.04f + slot.primary * 0.14f) * breathSwell

                outPair[0] = drone + fluteTone + state.lpL * breathAir
                outPair[1] = drone + fluteTone + state.lpR * breathAir
            }

            SoundType.TEMPLE_BELLS -> {
                if (preview) state.eventCooldown = 0 else state.eventCooldown--
                if (state.eventCooldown <= 0) {
                    state.auxFreq1 = when (nextIntBound(4)) {
                        0 -> 144.0
                        1 -> 162.0
                        2 -> 192.0
                        else -> 216.0
                    }
                    state.auxEnv2 = 1f
                    state.eventPan = 0.28f + nextUnit() * 0.44f
                    val intervalSec = 14.5 - slot.primary * 8.0
                    state.eventCooldown = (sampleRate * (intervalSec + nextUnit() * 3.5)).toInt()
                }
                if (state.auxEnv2 > 0.01f) {
                    state.auxEnv1 += (1f - state.auxEnv1) * alphaBellAttack
                    if (state.auxEnv1 >= 0.94f) state.auxEnv2 = 0f
                } else {
                    state.auxEnv1 *= slot.coef1
                }
                if (state.auxEnv1 > 0.0001f || state.auxEnv2 > 0.01f) {
                    val f0 = state.auxFreq1
                    state.auxPhase1 += DspMath.TWO_PI * f0 * invSampleRate
                    state.auxPhase2 += DspMath.TWO_PI * (f0 * 1.0035) * invSampleRate
                    state.auxPhase3 += DspMath.TWO_PI * (f0 * 2.002) * invSampleRate
                    state.auxPhase4 += DspMath.TWO_PI * (f0 * 2.756) * invSampleRate
                    state.auxPhase5 += DspMath.TWO_PI * (f0 * 4.07) * invSampleRate
                    if (state.auxPhase1 >= DspMath.TWO_PI) state.auxPhase1 -= DspMath.TWO_PI
                    if (state.auxPhase2 >= DspMath.TWO_PI) state.auxPhase2 -= DspMath.TWO_PI
                    if (state.auxPhase3 >= DspMath.TWO_PI) state.auxPhase3 -= DspMath.TWO_PI
                    if (state.auxPhase4 >= DspMath.TWO_PI) state.auxPhase4 -= DspMath.TWO_PI
                    if (state.auxPhase5 >= DspMath.TWO_PI) state.auxPhase5 -= DspMath.TWO_PI

                    val e1 = state.auxEnv1
                    val e2 = (e1 * e1).coerceIn(0f, 1f)
                    val toneL = DspMath.fastSin(state.auxPhase1) * 0.22f * e1 +
                        DspMath.fastSin(state.auxPhase3) * 0.08f * e1 +
                        DspMath.fastSin(state.auxPhase4) * 0.045f * e2 +
                        DspMath.fastSin(state.auxPhase5) * 0.022f * e2
                    val toneR = DspMath.fastSin(state.auxPhase2) * 0.22f * e1 +
                        DspMath.fastSin(state.auxPhase3 + 0.14) * 0.08f * e1 +
                        DspMath.fastSin(state.auxPhase4 - 0.10) * 0.045f * e2 +
                        DspMath.fastSin(state.auxPhase5) * 0.022f * e2
                    outPair[0] = toneL * (1.08f - state.eventPan * 0.22f)
                    outPair[1] = toneR * (0.86f + state.eventPan * 0.22f)
                } else {
                    outPair[0] = 0f
                    outPair[1] = 0f
                }
            }

            else -> {
                outPair[0] = 0f
                outPair[1] = 0f
            }
        }
    }
}
