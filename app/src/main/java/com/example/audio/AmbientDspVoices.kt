package com.example.audio

import com.example.model.SoundType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

internal object DspMath {
    const val BASE_RATE = 44100.0
    const val TWO_PI = 2.0 * PI
    const val HALF_PI = PI * 0.5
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

    fun equalPowerPanL(pan: Float, spread: Float = 0.88f): Float {
        val centered = 0.5f + (pan.coerceIn(0f, 1f) - 0.5f) * spread.coerceIn(0f, 1f)
        return fastCos(centered * HALF_PI)
    }

    fun equalPowerPanR(pan: Float, spread: Float = 0.88f): Float {
        val centered = 0.5f + (pan.coerceIn(0f, 1f) - 0.5f) * spread.coerceIn(0f, 1f)
        return fastSin(centered * HALF_PI)
    }

    fun nextOrganicWaitSeconds(
        meanSec: Double,
        minSec: Double,
        maxSec: Double,
        nextUnit: () -> Float
    ): Double {
        val lo = minSec.coerceAtLeast(0.05)
        val hi = maxSec.coerceAtLeast(lo + 0.1)
        val m = meanSec.coerceIn(lo + 0.05, hi)
        val u = nextUnit().toDouble().coerceIn(0.004, 0.996)
        val expSample = -ln(u)
        return (lo + (m - lo) * expSample).coerceIn(lo, hi)
    }

    fun nextTriangular(nextUnit: () -> Float): Float = nextUnit() + nextUnit() - 1f

    fun pickNonRepeating(count: Int, lastIndex: Int, nextIntBound: (Int) -> Int): Int {
        if (count <= 1) return 0
        if (lastIndex !in 0 until count) return nextIntBound(count)
        val idx = nextIntBound(count - 1)
        return if (idx >= lastIndex) idx + 1 else idx
    }

    fun pickNonRepeating(count: Int, lastIndex: Int, synth: AmbientSynthesizer): Int {
        if (count <= 1) return 0
        if (lastIndex !in 0 until count) return synth.nextIntInline(count)
        val idx = synth.nextIntInline(count - 1)
        return if (idx >= lastIndex) idx + 1 else idx
    }
}

internal class ThunderVoice {
    var env = 0f
    var targetEnv = 0f
    var attackAlpha = 0.0018f
    var decayFactor = 0.999974f
    var strength = 1f
    var distance = 0.5f

    var clapEnv = 0f
    var clapDecay = 0.9995f
    var clapHz = 220.0
    var clapF = 0.05f
    var clap2Delay = 0
    var clap2Strength = 0f
    var clapBpLowL = 0f; var clapBpBandL = 0f
    var clapBpLowR = 0f; var clapBpBandR = 0f

    var pan = 0.5f
    var panDriftPerSample = 0f
    var lpAlpha = 0.045f
    var farEarAlpha = 0.16f
    var brownStep = 0.02f
    var invOnePlusBrownStep = 1f / 1.02f

    var noiseL = 0f
    var noiseR = 0f
    var lpL = 0f
    var lpR = 0f
    var monoNoise = 0f
    var monoLp = 0f
    var farLp = 0f

    var swellMod = 0.7f
    var swellTarget = 0.7f
    var swellCounter = 0
    var swellAlpha = 0.0005f

    var bodyPhase = 0.0
    var bodyFreq = 58.0
    var bodyInc = 0.015
    var bodyEnv = 0f
    var bodyDecay = 0.9999f

    var echo1Delay = 0
    var echo1Strength = 0f
    var echo1Pan = 0.5f
    var echo1Distance = 0.85f
    var echo2Delay = 0
    var echo2Strength = 0f
    var echo2Pan = 0.5f

    val itdBuf = FloatArray(64)
    var itdIdx = 0

    fun isActive(): Boolean =
        env > 0.0008f || targetEnv > 0.005f || clapEnv > 0.0015f ||
            clap2Delay > 0 || echo1Delay > 0 || echo2Delay > 0 || bodyEnv > 0.001f
}

internal class LayerDspState {
    var smoothedGain: Float = 0f
    var initialized: Boolean = false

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
    var dropAmpL = 0f; var dropAmpR = 0f; var dropPhase = 0.0; var dropFreq = 1400.0; var dropChirp = 0.0; var dropDecay = 0.992f
    var drop2AmpL = 0f; var drop2AmpR = 0f; var drop2Phase = 0.0; var drop2Freq = 620.0; var drop2Chirp = 0.0; var drop2Decay = 0.992f
    var drop3AmpL = 0f; var drop3AmpR = 0f; var drop3Phase = 0.0; var drop3Freq = 980.0; var drop3Chirp = 0.0; var drop3Decay = 0.992f
    var nextDropVoice = 0

    // Cyclic phases + organic swell modulation
    var wavePhase = 0.0
    var wavePhase2 = 0.0
    var swellModPhase = 0.0
    var swellSpeedMul = 1.0
    var swellHeightMul = 1.0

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
    var popDecayL = 0.968f
    var popDecayR = 0.968f
    var popFilterAlpha = 0.45f
    var popLpL = 0f
    var popLpR = 0f

    // Dual-voice spatial distant thunder engine
    val thunder1 = ThunderVoice()
    val thunder2 = ThunderVoice()
    var thunderCooldown = 0
    var thunderClusterRemaining = 0
    var lastThunderPan = 0.5f

    // Multi-species bird / dual varied cricket chirp state + cached equal-power pan gains
    var chirpPhase1 = 0.0
    var chirpPhase2 = 0.0
    var chirpCooldown = 0
    var chirpActiveSamples = 0
    var chirpTotalSamples = 1
    var chirpPan = 0.5f
    var chirpPanL = 0.7071f
    var chirpPanR = 0.7071f
    var chirp2Cooldown = 0
    var chirp2ActiveSamples = 0
    var chirp2TotalSamples = 1
    var chirp2Pan = 0.25f
    var chirp2PanL = 0.7071f
    var chirp2PanR = 0.7071f

    var birdMotif = 0
    var birdLastMotif = -1
    var birdPitch2 = 2200.0
    var birdTimbre = 0.15f
    var birdDistGain = 1f
    var birdLp = 0f
    var birdLpAlpha = 0.35f

    var cricketPitch1 = 3680.0
    var cricketPitch2 = 4120.0
    var cricketPulses1 = 3
    var cricketPulses2 = 3
    var cricketGain1 = 1f
    var cricketGain2 = 1f

    // Frog call variation state
    var frogPulseRate = 10.0
    var frogStyle = 0
    var frogGain = 1f
    var frogGlide = -0.14

    // Fan / Train / Subway / Heartbeat / Clock cadence phases
    var motorPhase = 0.0
    var motorPhase2 = 0.0
    var railSampleCounter = 0
    var railPulseEnv = 0f
    var railNextCycleSamples = 40000
    var railNextGapSamples = 4000
    var railPulseAmp = 0.5f
    var railSwayBias = 0.5f
    var cycleCounter = 0
    var currentCycleSamples = 24000
    var currentDubOffset = 5500
    var beatStrength = 1f
    var hrvPhase = 0.0
    var tickIsTock = false
    var tickGainMul = 1f

    // Randomized pellet stove auger cycle state
    var augerCycleLength = 240000
    var augerTargetSamples = 60000
    var augerPitchMul = 1.0

    // Binaural double-precision phase accumulators + smoothed frequencies
    var phaseL = 0.0
    var phaseR = 0.0
    var currentFreqL = 200.0
    var currentFreqR = 206.0

    // Event scheduling & cached pan gains
    var eventCooldown = 441
    var eventActiveSamples = 0
    var eventTotalSamples = 1
    var eventPan = 0.5f
    var eventPanL = 0.7071f
    var eventPanR = 0.7071f
    var subBurstRemaining = 0
    var subBurstCooldown = 0
    var lastNoteIdx = -1
    var lastNoteIdx2 = -1

    // Cave drip 3-tap stereo echo queue
    var echo1Delay = 0; var echo1Amp = 0f; var echo1Pan = 0.5f; var echo1Freq = 900.0; var echo1Decay = 0.994f; var echo1Chirp = 0.02
    var echo2Delay = 0; var echo2Amp = 0f; var echo2Pan = 0.5f; var echo2Freq = 900.0; var echo2Decay = 0.994f; var echo2Chirp = 0.015
    var echo3Delay = 0; var echo3Amp = 0f; var echo3Pan = 0.5f; var echo3Freq = 900.0; var echo3Decay = 0.994f; var echo3Chirp = 0.012

    // Aux oscillators & envelopes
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
    var auxFreq4 = 783.99
    var auxTargetFreq1 = 216.0
    var auxTargetFreq2 = 523.25

    // Per-strike mallet / shimmer / decay variation for bowls, bells & chimes
    var strikeDecay = 0.999985f
    var strikeAttack = 0.004f
    var strikeBrightness = 1f
    var strikeShimmerHz = 1.15
    var strikeLevel = 1f
    var strikePendingFreq = 0.0
    var strikePendingPan = 0.5f
    var strikePendingLevel = 1f
    var strikePendingBright = 1f
    var strikePendingDecay = 0.999985f
    var strikePendingShimmer = 1.15
    var strikePendingAttack = 0.004f

    // Wind-gust-driven 4-voice chime state
    var chimeGustEnv = 0.35f
    var chimeGustTarget = 0.4f
    var chimeGustCounter = 0
    var chimeDecay1 = 0.99994f
    var chimeDecay2 = 0.99994f
    var chimeDecay3 = 0.99994f
    var chimeDecay4 = 0.99994f
    var chimePan4L = 0.5f
    var chimePan4R = 0.5f
    var chimeBright1 = 0.14f
    var chimeBright2 = 0.14f
    var chimeBright3 = 0.14f
    var chimeBright4 = 0.14f

    // Creak / cafe clink / radiator tick variation
    var creakStyle = 0
    var creakNoiseEnv = 0f
    var clinkRatio = 1.48
    var clinkDecay = 0.9986f
    var clinkDoublePending = 0

    // Organic drift LFO state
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

    val sleep = SleepVoiceState()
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
    var smoothGain: Boolean = false
    var smoothPanL: Boolean = false
    var smoothPanR: Boolean = false
}

/**
 * Modular, block-rendered voice helpers for the spatial dual-voice thunder engine and
 * 16 rich procedural ambient/meditative soundscapes. Each sound executes in its own compact
 * method (< 1 KB bytecode) so HotSpot C2 and Android ART compile every hot loop natively.
 */
internal class AmbientDspVoices(
    private val sampleRate: Int
) {
    private companion object {
        const val CTRL_CHUNK = 64
        const val VIBRATO_CHUNK = 32
    }

    val dtScale = DspMath.BASE_RATE / sampleRate.toDouble()
    val dtScaleF = dtScale.toFloat()
    val brownRmsScale = (1.0 / sqrt(dtScale)).toFloat()
    val invSampleRate = 1.0 / sampleRate
    val twoPiInvSr = DspMath.TWO_PI * invSampleRate
    val probScale = dtScaleF

    val decayThunderFast = DspMath.scaleDecay(0.9992f, sampleRate, dtScale)
    val decayDamp = DspMath.scaleDecay(0.99945f, sampleRate, dtScale)
    val alphaHpRain = DspMath.scaleAlpha(0.008f, sampleRate, dtScale)
    val alphaHpDownpour = DspMath.scaleAlpha(0.005f, sampleRate, dtScale)
    val decayDrop = DspMath.scaleDecay(0.9922f, sampleRate, dtScale)
    val decayCrackle = DspMath.scaleDecay(0.986f, sampleRate, dtScale)
    val decayVinylTick = DspMath.scaleDecay(0.972f, sampleRate, dtScale)
    val decayRailPulse = DspMath.scaleDecay(0.9984f, sampleRate, dtScale)
    val alphaGlassGlide = DspMath.scaleAlpha(0.00008f, sampleRate, dtScale)
    val alphaGlassGlide32 = DspMath.scaleAlpha(0.00008f, sampleRate, dtScale * VIBRATO_CHUNK)
    val alphaBreezeMod1 = DspMath.scaleAlpha(0.00005f, sampleRate, dtScale)
    val alphaBreezeMod2 = DspMath.scaleAlpha(0.00007f, sampleRate, dtScale)
    val alphaCafeMod1 = DspMath.scaleAlpha(0.00045f, sampleRate, dtScale)
    val alphaCafeMod2 = DspMath.scaleAlpha(0.00060f, sampleRate, dtScale)
    val alphaCaveAirLp = DspMath.scaleAlpha(0.032f, sampleRate, dtScale)
    val alphaSteamHp = DspMath.scaleAlpha(0.045f, sampleRate, dtScale)
    val alphaVinylHp = DspMath.scaleAlpha(0.025f, sampleRate, dtScale)
    val alphaPurrLp = DspMath.scaleAlpha(0.055f, sampleRate, dtScale)
    val alphaFluteAir = DspMath.scaleAlpha(0.085f, sampleRate, dtScale)
    val alphaSailingLp = DspMath.scaleAlpha(0.12f, sampleRate, dtScale)
    val counter50ms = (sampleRate / 20).coerceAtLeast(1)
    val counter80ms = (sampleRate * 3600 / 44100).coerceAtLeast(1)
    val subwayGapSamples = (sampleRate * 0.21).toInt().coerceAtLeast(1)
    val pinkBrownStep = 0.020f * dtScaleF
    val invPinkBrownStep = 1f / (1f + pinkBrownStep)
    val step022 = 0.022f * dtScaleF
    val invStep022 = 1f / (1f + step022)
    val step025 = 0.025f * dtScaleF
    val invStep025 = 1f / (1f + step025)
    val maxItdSamples = (sampleRate * 0.00068).toInt().coerceIn(8, 30)

    private val incUnderwaterLfo = twoPiInvSr * 0.024
    private val incCatLfo = twoPiInvSr * 0.045
    private val incVinylWobble = twoPiInvSr * 0.555
    private val incSailingLfo = twoPiInvSr * 0.032
    private val incGlassLfo = twoPiInvSr * 0.025
    private val incFluteLfo = twoPiInvSr * 0.028
    private val incFluteD1 = twoPiInvSr * 146.83
    private val incFluteD2 = twoPiInvSr * 220.00
    private val incFluteF1 = twoPiInvSr * 293.66
    private val incFluteF2 = twoPiInvSr * 587.33

    private val glassNotes = doubleArrayOf(
        293.66, 329.63, 349.23, 392.00, 440.00, 493.88, 523.25, 587.33, 659.25, 783.99
    )
    private val bellNotes = doubleArrayOf(
        136.10, 144.00, 152.00, 162.00, 174.61, 192.00, 204.00, 216.00, 228.00
    )

    private fun pickThunderVoice(state: LayerDspState): ThunderVoice = when {
        !state.thunder1.isActive() -> state.thunder1
        !state.thunder2.isActive() -> state.thunder2
        state.thunder1.env <= state.thunder2.env -> state.thunder1
        else -> state.thunder2
    }

    private fun pickWideThunderPan(state: LayerDspState, synth: AmbientSynthesizer): Float {
        var pan = 0.04f + synth.nextUnitInline() * 0.92f
        if (abs(pan - state.lastThunderPan) < 0.26f) {
            pan = if (state.lastThunderPan < 0.5f) {
                (0.58f + synth.nextUnitInline() * 0.38f).coerceAtMost(0.96f)
            } else {
                (0.04f + synth.nextUnitInline() * 0.38f).coerceAtLeast(0.04f)
            }
        }
        state.lastThunderPan = pan
        return pan
    }

    private fun configureThunderVoice(
        v: ThunderVoice,
        isStorm: Boolean,
        distance: Float,
        strength: Float,
        pan: Float,
        isEcho: Boolean,
        synth: AmbientSynthesizer
    ) {
        val clampedDist = distance.coerceIn(0f, 1f)
        v.distance = clampedDist
        v.strength = strength
        v.targetEnv = strength
        v.pan = pan.coerceIn(0.03f, 0.97f)
        v.panDriftPerSample = ((synth.nextUnitInline() - 0.5f) * (if (isEcho) 0.08f else 0.14f)) / sampleRate.toFloat()
        v.brownStep = (0.032f + (1f - clampedDist) * 0.014f) * dtScaleF
        v.invOnePlusBrownStep = 1f / (1f + v.brownStep)

        val atk44 = if (isEcho) {
            0.00028f + synth.nextUnitInline() * 0.00060f
        } else {
            (0.00045f + (1f - clampedDist) * 0.0028f) * (0.65f + synth.nextUnitInline() * 0.85f)
        }
        v.attackAlpha = DspMath.scaleAlpha(atk44.coerceIn(0.00018f, 0.0055f), sampleRate, dtScale)

        val tailSeconds = if (isEcho) {
            2.6 + synth.nextUnitInline() * 4.2
        } else {
            (if (isStorm) 3.8 + synth.nextUnitInline() * 5.8 else 3.2 + synth.nextUnitInline() * 6.4) *
                (0.85 + clampedDist * 0.42)
        }
        v.decayFactor = kotlin.math.exp(-3.4 / (tailSeconds * sampleRate)).toFloat()

        val lp44 = if (isEcho) {
            0.018f + synth.nextUnitInline() * 0.022f
        } else if (isStorm) {
            0.034f + (1f - clampedDist) * 0.068f + synth.nextUnitInline() * 0.018f
        } else {
            0.022f + (1f - clampedDist) * 0.042f + synth.nextUnitInline() * 0.014f
        }
        v.lpAlpha = DspMath.scaleAlpha(lp44.coerceIn(0.014f, 0.14f), sampleRate, dtScale)
        v.farEarAlpha = DspMath.scaleAlpha((lp44 * 2.1f).coerceIn(0.05f, 0.42f), sampleRate, dtScale)

        v.swellMod = 0.55f + synth.nextUnitInline() * 0.45f
        v.swellTarget = 0.35f + synth.nextUnitInline() * 0.70f
        v.swellCounter = (sampleRate * (0.14 + synth.nextUnitInline() * 0.34)).toInt()
        v.swellAlpha = DspMath.scaleAlpha(0.00028f + synth.nextUnitInline() * 0.00095f, sampleRate, dtScale)

        v.bodyFreq = 38.0 + (1.0 - clampedDist) * 26.0 + synth.nextUnitInline() * 14.0
        v.bodyInc = v.bodyFreq * twoPiInvSr
        v.bodyPhase = synth.nextUnitInline() * DspMath.TWO_PI
        v.bodyEnv = if (isEcho) 0f else strength * (0.045f + (1f - clampedDist) * 0.040f) * (0.5f + synth.nextUnitInline() * 0.8f)
        v.bodyDecay = kotlin.math.exp(-1.9 / ((1.0 + synth.nextUnitInline() * 1.4) * sampleRate)).toFloat()

        if (!isEcho && clampedDist < (if (isStorm) 0.78f else 0.58f)) {
            val closeness = (1f - clampedDist).coerceIn(0f, 1f)
            v.clapEnv = strength * closeness * (if (isStorm) 0.65f + synth.nextUnitInline() * 0.55f else 0.30f + synth.nextUnitInline() * 0.40f)
            v.clapHz = if (isStorm) 190.0 + synth.nextUnitInline() * 290.0 else 135.0 + synth.nextUnitInline() * 145.0
            v.clapF = 2f * DspMath.fastSin(PI * v.clapHz.coerceIn(110.0, 750.0) * invSampleRate)
            v.clapDecay = kotlin.math.exp(-3.6 / ((0.16 + synth.nextUnitInline() * 0.34) * sampleRate)).toFloat()
            if (synth.nextUnitInline() < 0.40f) {
                v.clap2Delay = (sampleRate * (0.09 + synth.nextUnitInline() * 0.24)).toInt()
                v.clap2Strength = v.clapEnv * (0.35f + synth.nextUnitInline() * 0.40f)
            } else {
                v.clap2Delay = 0; v.clap2Strength = 0f
            }
        } else {
            v.clapEnv = 0f; v.clap2Delay = 0; v.clap2Strength = 0f
        }

        if (!isEcho) {
            val echoRoll = synth.nextUnitInline()
            if (echoRoll > 0.18f) {
                v.echo1Delay = (sampleRate * (0.75 + synth.nextUnitInline() * 1.85)).toInt()
                v.echo1Strength = strength * (0.32f + synth.nextUnitInline() * 0.34f)
                v.echo1Pan = if (synth.nextUnitInline() < 0.58f) {
                    (1f - v.pan + (synth.nextUnitInline() - 0.5f) * 0.36f).coerceIn(0.05f, 0.95f)
                } else {
                    (v.pan + (synth.nextUnitInline() - 0.5f) * 0.48f).coerceIn(0.05f, 0.95f)
                }
                v.echo1Distance = (clampedDist + 0.22f + synth.nextUnitInline() * 0.25f).coerceIn(0.45f, 1f)
            } else {
                v.echo1Delay = 0
            }
            if (echoRoll > 0.62f) {
                v.echo2Delay = v.echo1Delay + (sampleRate * (0.95 + synth.nextUnitInline() * 1.95)).toInt()
                v.echo2Strength = strength * (0.18f + synth.nextUnitInline() * 0.20f)
                v.echo2Pan = 0.08f + synth.nextUnitInline() * 0.84f
            } else {
                v.echo2Delay = 0
            }
        } else {
            v.echo1Delay = 0; v.echo2Delay = 0
        }
    }

    private fun triggerThunderStrike(
        state: LayerDspState,
        isStorm: Boolean,
        thunderFreq: Float,
        synth: AmbientSynthesizer,
        isClusterFollowUp: Boolean = false,
        isPreview: Boolean = false
    ) {
        val v = pickThunderVoice(state)
        if (!v.isActive()) {
            v.itdBuf.fill(0f); v.farLp = 0f
        }
        val distance = when {
            isPreview && isStorm -> 0.08f + synth.nextUnitInline() * 0.54f
            isPreview -> 0.18f + synth.nextUnitInline() * 0.50f
            isClusterFollowUp -> 0.45f + synth.nextUnitInline() * 0.55f
            isStorm -> synth.nextUnitInline() * 0.88f
            else -> 0.30f + synth.nextUnitInline() * 0.70f
        }
        val baseStrength = when {
            isPreview && isStorm -> 0.92f + synth.nextUnitInline() * 0.45f
            isPreview -> 0.82f + synth.nextUnitInline() * 0.40f
            isStorm -> 0.82f + synth.nextUnitInline() * 0.55f
            else -> 0.64f + synth.nextUnitInline() * 0.48f
        }
        val strength = (baseStrength * (1f - distance * 0.34f) * if (isClusterFollowUp) 0.76f else 1f).coerceIn(0.38f, 1.38f)
        configureThunderVoice(v, isStorm, distance, strength, pickWideThunderPan(state, synth), false, synth)

        if (!isClusterFollowUp && state.thunderClusterRemaining <= 0 && synth.nextUnitInline() < 0.26f) {
            state.thunderClusterRemaining = 1 + if (synth.nextUnitInline() < 0.25f) 1 else 0
        }
        if (state.thunderClusterRemaining > 0) {
            state.thunderClusterRemaining--
            val clusterWait = synth.nextOrganicWait(if (isStorm) 3.4 else 5.2, if (isStorm) 1.6 else 2.8, if (isStorm) 7.5 else 11.5)
            state.thunderCooldown = (clusterWait * sampleRate).toInt().coerceAtLeast(sampleRate)
        } else {
            val f = thunderFreq.coerceIn(0.05f, 1f)
            val meanSec = if (isStorm) 19.0 - f * 12.2 else 34.0 - f * 24.5
            val minSec = if (isStorm) 3.8 - f * 1.8 else 7.2 - f * 3.8
            state.thunderCooldown = (synth.nextOrganicWait(meanSec, minSec, meanSec * if (isStorm) 2.7 else 2.6) * sampleRate)
                .toInt().coerceAtLeast(sampleRate * 2)
        }
    }

    private fun spawnThunderEcho(state: LayerDspState, isStorm: Boolean, strength: Float, pan: Float, distance: Float, synth: AmbientSynthesizer): ThunderVoice {
        val echoVoice = pickThunderVoice(state)
        if (!echoVoice.isActive()) {
            echoVoice.itdBuf.fill(0f); echoVoice.farLp = 0f
        }
        configureThunderVoice(echoVoice, isStorm, distance, strength.coerceIn(0.14f, 0.85f), pan, true, synth)
        return echoVoice
    }

    private fun stepThunderVoiceBlock(
        v: ThunderVoice,
        state: LayerDspState,
        isStorm: Boolean,
        thunderEnabled: Boolean,
        synth: AmbientSynthesizer,
        outL: FloatArray,
        outR: FloatArray,
        count: Int
    ) {
        val bScale = brownRmsScale * 3.15f
        val rumbleScale = if (isStorm) 1.02f else 0.84f
        val clapGainMul = if (isStorm) 0.38f else 0.24f
        val step = v.brownStep
        val invStep = v.invOnePlusBrownStep
        val lpA = v.lpAlpha
        val farA = v.farEarAlpha
        val bodyInc = v.bodyInc
        val atkA = v.attackAlpha
        val decF = v.decayFactor
        val clapDec = v.clapDecay
        val bodyDec = v.bodyDecay
        val swellA = v.swellAlpha
        val panDrift = v.panDriftPerSample
        val dFast = decayThunderFast
        val itd = v.itdBuf
        val twoPi = DspMath.TWO_PI

        var env = v.env
        var targetEnv = v.targetEnv
        var clapEnv = v.clapEnv
        var bodyEnv = v.bodyEnv
        var clapF = v.clapF
        var pan = v.pan
        var monoNoise = v.monoNoise
        var noiseL = v.noiseL
        var noiseR = v.noiseR
        var monoLp = v.monoLp
        var lpL = v.lpL
        var lpR = v.lpR
        var farLp = v.farLp
        var swellMod = v.swellMod
        var swellTarget = v.swellTarget
        var swellCounter = v.swellCounter
        var bodyPhase = v.bodyPhase
        var clapBpLowL = v.clapBpLowL
        var clapBpBandL = v.clapBpBandL
        var clapBpLowR = v.clapBpLowR
        var clapBpBandR = v.clapBpBandR
        var itdIdx = v.itdIdx
        var echo1Delay = v.echo1Delay
        var echo2Delay = v.echo2Delay
        var clap2Delay = v.clap2Delay

        var i = 0
        while (i < count) {
            val end = (i + CTRL_CHUNK).coerceAtMost(count)
            val panL = DspMath.equalPowerPanL(pan, spread = 0.86f)
            val panR = DspMath.equalPowerPanR(pan, spread = 0.86f)
            val panSigned = pan * 2f - 1f
            val delaySamples = (abs(panSigned) * maxItdSamples).toInt().coerceIn(0, 62)
            val leftSource = panSigned <= 0f
            val diffGainL = 0.24f + 0.16f * panL
            val diffGainR = 0.24f + 0.16f * panR

            for (j in i until end) {
                if (echo1Delay > 0) {
                    echo1Delay--
                    if (echo1Delay == 0 && thunderEnabled) {
                        v.env = env; v.targetEnv = targetEnv; v.clapEnv = clapEnv; v.bodyEnv = bodyEnv; v.echo1Delay = 0
                        if (spawnThunderEcho(state, isStorm, v.echo1Strength, v.echo1Pan, v.echo1Distance, synth) === v) return
                    }
                }
                if (echo2Delay > 0) {
                    echo2Delay--
                    if (echo2Delay == 0 && thunderEnabled) {
                        v.env = env; v.targetEnv = targetEnv; v.clapEnv = clapEnv; v.bodyEnv = bodyEnv; v.echo2Delay = 0
                        if (spawnThunderEcho(state, isStorm, v.echo2Strength, v.echo2Pan, 0.92f, synth) === v) return
                    }
                }
                if (clap2Delay > 0) {
                    clap2Delay--
                    if (clap2Delay == 0 && thunderEnabled) {
                        clapEnv = maxOf(clapEnv, v.clap2Strength)
                        val newHz = (v.clapHz * (0.78 + synth.nextUnitInline() * 0.44)).coerceIn(110.0, 750.0)
                        v.clapHz = newHz
                        clapF = 2f * DspMath.fastSin(PI * newHz * invSampleRate)
                    }
                }

                if (thunderEnabled) {
                    if (targetEnv > 0.005f) {
                        env += (targetEnv - env) * atkA
                        if (env >= targetEnv * 0.90f) targetEnv = 0f
                    } else {
                        env *= decF
                    }
                    clapEnv *= clapDec
                    bodyEnv *= bodyDec
                } else {
                    targetEnv = 0f
                    env *= dFast; clapEnv *= dFast; bodyEnv *= dFast
                    echo1Delay = 0; echo2Delay = 0; clap2Delay = 0
                }

                if (env <= 0.0008f && clapEnv <= 0.0015f && bodyEnv <= 0.001f) continue

                pan = (pan + panDrift).coerceIn(0.03f, 0.97f)
                val tWMono = synth.nextSignedInline()
                val tWL = synth.nextSignedInline()
                val tWR = synth.nextSignedInline()
                monoNoise = (monoNoise + step * tWMono) * invStep
                noiseL = (noiseL + step * tWL) * invStep
                noiseR = (noiseR + step * tWR) * invStep

                monoLp += (monoNoise * bScale - monoLp) * lpA
                lpL += (noiseL * bScale - lpL) * lpA
                lpR += (noiseR * bScale - lpR) * lpA

                if (--swellCounter <= 0) {
                    swellCounter = (sampleRate * (0.14 + synth.nextUnitInline() * 0.36)).toInt()
                    swellTarget = if (synth.nextUnitInline() < 0.32f) 0.28f + synth.nextUnitInline() * 0.28f else 0.58f + synth.nextUnitInline() * 0.52f
                }
                swellMod += (swellTarget - swellMod) * swellA

                var body = 0f
                if (bodyEnv > 0.001f) {
                    bodyPhase += bodyInc
                    if (bodyPhase >= twoPi) bodyPhase -= twoPi
                    body = (DspMath.fastSin(bodyPhase) * 0.68f + DspMath.fastSin(bodyPhase * 2.02) * 0.32f) *
                        bodyEnv * (0.55f + 0.45f * swellMod)
                }

                var clapL = 0f; var clapR = 0f
                if (clapEnv > 0.0015f) {
                    clapBpLowL += clapF * clapBpBandL
                    clapBpBandL += clapF * ((tWMono * 0.7f + tWL * 0.3f) * 0.58f - clapBpLowL - 0.58f * clapBpBandL)
                    clapBpLowR += clapF * clapBpBandR
                    clapBpBandR += clapF * ((tWMono * 0.7f + tWR * 0.3f) * 0.58f - clapBpLowR - 0.58f * clapBpBandR)
                    val clapGain = clapEnv * clapGainMul
                    clapL = clapBpBandL * clapGain; clapR = clapBpBandR * clapGain
                }

                val mainLevel = env * swellMod * rumbleScale
                val coreSample = (monoLp + body) * mainLevel
                itd[itdIdx] = coreSample
                val delayedSample = itd[(itdIdx - delaySamples) and 63]
                itdIdx = (itdIdx + 1) and 63
                farLp += (delayedSample - farLp) * farA

                val locL = if (leftSource) coreSample * panL else farLp * panL
                val locR = if (leftSource) farLp * panR else coreSample * panR
                outL[j] += locL + lpL * (mainLevel * diffGainL) + clapL * panL
                outR[j] += locR + lpR * (mainLevel * diffGainR) + clapR * panR
            }
            i = end
        }

        v.env = env; v.targetEnv = targetEnv; v.clapEnv = clapEnv; v.bodyEnv = bodyEnv
        v.clapF = clapF; v.pan = pan
        v.monoNoise = monoNoise; v.noiseL = noiseL; v.noiseR = noiseR
        v.monoLp = monoLp; v.lpL = lpL; v.lpR = lpR; v.farLp = farLp
        v.swellMod = swellMod; v.swellTarget = swellTarget; v.swellCounter = swellCounter
        v.bodyPhase = bodyPhase
        v.clapBpLowL = clapBpLowL; v.clapBpBandL = clapBpBandL
        v.clapBpLowR = clapBpLowR; v.clapBpBandR = clapBpBandR
        v.itdIdx = itdIdx; v.echo1Delay = echo1Delay; v.echo2Delay = echo2Delay; v.clap2Delay = clap2Delay
    }

    /**
     * Adds dual-voice spatial distant thunder directly into [outL]/[outR] for [count] frames.
     */
    fun addThunderBlock(
        state: LayerDspState,
        thunderFreq: Float,
        isStorm: Boolean,
        previewNow: Boolean,
        synth: AmbientSynthesizer,
        outL: FloatArray,
        outR: FloatArray,
        count: Int
    ) {
        if (previewNow) {
            state.thunderClusterRemaining = 0
            triggerThunderStrike(
                state,
                isStorm,
                thunderFreq.coerceAtLeast(0.55f),
                synth,
                isClusterFollowUp = false,
                isPreview = true
            )
        } else if (thunderFreq > 0.01f) {
            state.thunderCooldown -= count
            if (state.thunderCooldown <= 0) {
                triggerThunderStrike(state, isStorm, thunderFreq, synth, state.thunderClusterRemaining > 0)
            }
        } else {
            state.thunderClusterRemaining = 0
        }

        val thunderEnabled = thunderFreq > 0.01f || previewNow ||
            state.thunder1.targetEnv > 0.005f || state.thunder2.targetEnv > 0.005f ||
            state.thunder1.env > 0.001f || state.thunder2.env > 0.001f

        if (state.thunder1.isActive()) {
            stepThunderVoiceBlock(state.thunder1, state, isStorm, thunderEnabled, synth, outL, outR, count)
        }
        if (state.thunder2.isActive()) {
            stepThunderVoiceBlock(state.thunder2, state, isStorm, thunderEnabled, synth, outL, outR, count)
        }
    }

    fun triggerDropVoice(
        state: LayerDspState,
        amp: Float,
        pan: Float,
        freq: Double,
        chirpPerSample: Double = 0.0,
        panSpread: Float = 0.88f,
        decay: Float = decayDrop
    ) {
        val gL = amp * DspMath.equalPowerPanL(pan, panSpread)
        val gR = amp * DspMath.equalPowerPanR(pan, panSpread)
        when (state.nextDropVoice) {
            0 -> {
                state.dropAmpL = gL; state.dropAmpR = gR; state.dropFreq = freq
                state.dropChirp = chirpPerSample; state.dropDecay = decay; state.dropPhase = 0.0
            }
            1 -> {
                state.drop2AmpL = gL; state.drop2AmpR = gR; state.drop2Freq = freq
                state.drop2Chirp = chirpPerSample; state.drop2Decay = decay; state.drop2Phase = 0.0
            }
            else -> {
                state.drop3AmpL = gL; state.drop3AmpR = gR; state.drop3Freq = freq
                state.drop3Chirp = chirpPerSample; state.drop3Decay = decay; state.drop3Phase = 0.0
            }
        }
        state.nextDropVoice = (state.nextDropVoice + 1) % 3
    }

    fun addThreeDropVoicesBlock(state: LayerDspState, outL: FloatArray, outR: FloatArray, count: Int) {
        val srInv = twoPiInvSr
        var d1L = state.dropAmpL; var d1R = state.dropAmpR; var d1F = state.dropFreq; val d1C = state.dropChirp; var d1P = state.dropPhase; val d1Dec = state.dropDecay
        var d2L = state.drop2AmpL; var d2R = state.drop2AmpR; var d2F = state.drop2Freq; val d2C = state.drop2Chirp; var d2P = state.drop2Phase; val d2Dec = state.drop2Decay
        var d3L = state.drop3AmpL; var d3R = state.drop3AmpR; var d3F = state.drop3Freq; val d3C = state.drop3Chirp; var d3P = state.drop3Phase; val d3Dec = state.drop3Decay

        if (d1L > 0.00012f || d1R > 0.00012f) {
            for (i in 0 until count) {
                if (d1L <= 0.00012f && d1R <= 0.00012f) break
                d1F = (d1F + d1C).coerceIn(120.0, 6000.0)
                d1P += d1F * srInv; if (d1P >= DspMath.TWO_PI) d1P -= DspMath.TWO_PI
                val p = DspMath.fastSin(d1P)
                outL[i] += p * d1L; outR[i] += p * d1R
                d1L *= d1Dec; d1R *= d1Dec
            }
            state.dropAmpL = d1L; state.dropAmpR = d1R; state.dropFreq = d1F; state.dropPhase = d1P
        }
        if (d2L > 0.00012f || d2R > 0.00012f) {
            for (i in 0 until count) {
                if (d2L <= 0.00012f && d2R <= 0.00012f) break
                d2F = (d2F + d2C).coerceIn(120.0, 6000.0)
                d2P += d2F * srInv; if (d2P >= DspMath.TWO_PI) d2P -= DspMath.TWO_PI
                val p = DspMath.fastSin(d2P)
                outL[i] += p * d2L; outR[i] += p * d2R
                d2L *= d2Dec; d2R *= d2Dec
            }
            state.drop2AmpL = d2L; state.drop2AmpR = d2R; state.drop2Freq = d2F; state.drop2Phase = d2P
        }
        if (d3L > 0.00012f || d3R > 0.00012f) {
            for (i in 0 until count) {
                if (d3L <= 0.00012f && d3R <= 0.00012f) break
                d3F = (d3F + d3C).coerceIn(120.0, 6000.0)
                d3P += d3F * srInv; if (d3P >= DspMath.TWO_PI) d3P -= DspMath.TWO_PI
                val p = DspMath.fastSin(d3P)
                outL[i] += p * d3L; outR[i] += p * d3R
                d3L *= d3Dec; d3R *= d3Dec
            }
            state.drop3AmpL = d3L; state.drop3AmpR = d3R; state.drop3Freq = d3F; state.drop3Phase = d3P
        }
    }

    fun stepThreeDropVoices(
        state: LayerDspState,
        decay1: Float = state.dropDecay,
        decay2: Float = state.drop2Decay,
        decay3: Float = state.drop3Decay,
        outPair: FloatArray
    ) {
        var sL = 0f; var sR = 0f
        if (state.dropAmpL > 0.00012f || state.dropAmpR > 0.00012f) {
            state.dropFreq = (state.dropFreq + state.dropChirp).coerceIn(120.0, 6000.0)
            state.dropPhase += state.dropFreq * twoPiInvSr
            if (state.dropPhase >= DspMath.TWO_PI) state.dropPhase -= DspMath.TWO_PI
            val p = DspMath.fastSin(state.dropPhase)
            sL += p * state.dropAmpL; sR += p * state.dropAmpR
            state.dropAmpL *= decay1; state.dropAmpR *= decay1
        }
        if (state.drop2AmpL > 0.00012f || state.drop2AmpR > 0.00012f) {
            state.drop2Freq = (state.drop2Freq + state.drop2Chirp).coerceIn(120.0, 6000.0)
            state.drop2Phase += state.drop2Freq * twoPiInvSr
            if (state.drop2Phase >= DspMath.TWO_PI) state.drop2Phase -= DspMath.TWO_PI
            val p = DspMath.fastSin(state.drop2Phase)
            sL += p * state.drop2AmpL; sR += p * state.drop2AmpR
            state.drop2AmpL *= decay2; state.drop2AmpR *= decay2
        }
        if (state.drop3AmpL > 0.00012f || state.drop3AmpR > 0.00012f) {
            state.drop3Freq = (state.drop3Freq + state.drop3Chirp).coerceIn(120.0, 6000.0)
            state.drop3Phase += state.drop3Freq * twoPiInvSr
            if (state.drop3Phase >= DspMath.TWO_PI) state.drop3Phase -= DspMath.TWO_PI
            val p = DspMath.fastSin(state.drop3Phase)
            sL += p * state.drop3AmpL; sR += p * state.drop3AmpR
            state.drop3AmpL *= decay3; state.drop3AmpR *= decay3
        }
        outPair[0] = sL; outPair[1] = sR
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
                slot.coef2 = (2.0 * sin(PI * (360.0 + slot.secondary * 340.0) / sampleRate)).toFloat()
            }
            SoundType.MOUNTAIN_BREEZE -> {
                slot.coef1 = 220f + slot.secondary * 220f
                slot.coef2 = 0.28f + slot.primary * 0.38f
                slot.coef3 = 0.32f - slot.primary * 0.10f
            }
            SoundType.UNDERWATER -> {
                slot.coef1 = DspMath.scaleAlpha(0.035f + (1f - slot.primary) * 0.075f, sampleRate, dtScale)
                slot.coef2 = (0.00022f + slot.secondary * 0.00085f) * probScale
                slot.doubleParam1 = DspMath.TWO_PI / (sampleRate * (9.5 - slot.primary * 3.0))
            }
            SoundType.CAVE_DRIPPING -> {
                slot.coef1 = DspMath.scaleAlpha(0.04f + slot.secondary * 0.06f, sampleRate, dtScale)
                slot.coef2 = (2.0 * sin(PI * (120.0 + (1.0 - slot.secondary) * 90.0) / sampleRate)).toFloat()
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
                slot.doubleParam1 = DspMath.TWO_PI / (sampleRate * (4.2 - slot.primary * 1.4))
                slot.doubleParam2 = twoPiInvSr * (24.5 + slot.primary * 3.5)
            }
            SoundType.VINYL_CRACKLE -> {
                slot.coef1 = (0.00022f + slot.primary * 0.0011f) * probScale
                slot.coef2 = (0.00005f + slot.primary * 0.00026f) * probScale
                slot.coef3 = DspMath.scaleAlpha(0.12f + (1f - slot.secondary) * 0.24f, sampleRate, dtScale)
            }
            SoundType.COFFEE_SHOP -> {
                slot.coef1 = DspMath.scaleAlpha(0.045f + slot.primary * 0.10f, sampleRate, dtScale)
                slot.coef2 = (0.00003f + slot.secondary * 0.00013f) * probScale
            }
            SoundType.SAILING_BOAT -> {
                slot.doubleParam1 = DspMath.TWO_PI / (sampleRate * (6.8 - slot.primary * 2.2))
                slot.coef1 = DspMath.scaleAlpha(0.06f + slot.primary * 0.12f, sampleRate, dtScale)
            }
            SoundType.STEAM_RADIATOR -> {
                slot.coef1 = DspMath.scaleAlpha(0.18f + slot.primary * 0.34f, sampleRate, dtScale)
                slot.coef2 = (0.00006f + slot.secondary * 0.00024f) * probScale
                slot.doubleParam1 = twoPiInvSr * 108.0
            }
            SoundType.SUBWAY_HUM -> {
                slot.intParam1 = (sampleRate * (1.65 - slot.primary * 0.72)).toInt().coerceAtLeast(sampleRate / 2)
                slot.coef1 = DspMath.scaleAlpha(0.04f + (1f - slot.secondary) * 0.11f, sampleRate, dtScale)
                slot.doubleParam1 = twoPiInvSr * (52.0 + slot.primary * 16.0)
            }
            SoundType.GLASS_HARP -> {
                slot.doubleParam1 = DspMath.TWO_PI / (sampleRate * (11.5 - slot.primary * 5.0))
                slot.coef1 = DspMath.scaleAlpha(0.035f + slot.secondary * 0.09f, sampleRate, dtScale)
            }
            SoundType.SOFT_FLUTE_DRONE -> {
                slot.doubleParam1 = DspMath.TWO_PI / (sampleRate * 8.5)
                slot.doubleParam2 = twoPiInvSr * 5.1
                slot.coef1 = DspMath.scaleAlpha(0.03f + slot.secondary * 0.08f, sampleRate, dtScale)
            }
            SoundType.TEMPLE_BELLS -> {
                slot.coef1 = DspMath.scaleDecay(0.999985f + slot.secondary * 0.000010f, sampleRate, dtScale)
            }
            else -> Unit
        }
    }

    fun renderNewVoiceBlock(
        slot: RenderSlot,
        synth: AmbientSynthesizer,
        pairScratch: FloatArray,
        outL: FloatArray,
        outR: FloatArray,
        count: Int
    ) {
        when (slot.type) {
            SoundType.RAIN_ON_TENT -> renderRainOnTent(slot, synth, pairScratch, outL, outR, count)
            SoundType.FOREST_MORNING -> renderForestMorning(slot, synth, outL, outR, count)
            SoundType.MOUNTAIN_BREEZE -> renderMountainBreeze(slot, synth, outL, outR, count)
            SoundType.UNDERWATER -> renderUnderwater(slot, synth, pairScratch, outL, outR, count)
            SoundType.CAVE_DRIPPING -> renderCaveDripping(slot, synth, pairScratch, outL, outR, count)
            SoundType.CAMPFIRE_NIGHT -> renderCampfireNight(slot, synth, outL, outR, count)
            SoundType.THUNDERSTORM -> renderThunderstorm(slot, synth, pairScratch, outL, outR, count)
            SoundType.CAT_PURRING -> renderCatPurring(slot, synth, outL, outR, count)
            SoundType.VINYL_CRACKLE -> renderVinylCrackle(slot, synth, outL, outR, count)
            SoundType.COFFEE_SHOP -> renderCoffeeShop(slot, synth, outL, outR, count)
            SoundType.SAILING_BOAT -> renderSailingBoat(slot, synth, outL, outR, count)
            SoundType.STEAM_RADIATOR -> renderSteamRadiator(slot, synth, outL, outR, count)
            SoundType.SUBWAY_HUM -> renderSubwayHum(slot, synth, outL, outR, count)
            SoundType.GLASS_HARP -> renderGlassHarp(slot, synth, outL, outR, count)
            SoundType.SOFT_FLUTE_DRONE -> renderSoftFluteDrone(slot, synth, outL, outR, count)
            SoundType.TEMPLE_BELLS -> renderTempleBells(slot, synth, outL, outR, count)
            else -> {
                outL.fill(0f, 0, count)
                outR.fill(0f, 0, count)
            }
        }
    }

    private fun renderRainOnTent(slot: RenderSlot, synth: AmbientSynthesizer, ps: FloatArray, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val f = slot.coef2; val c3 = slot.coef3
        val hpA = alphaHpRain; val m1A = alphaBreezeMod1; val m2A = alphaBreezeMod2
        val bedScale = 0.14f + slot.primary * 0.12f; val tentScale = 0.12f + (1f - slot.secondary) * 0.10f
        val oneMinusSec = 1.0 - slot.secondary
        var lpL = state.lpL; var lpR = state.lpR; var hpL = state.hpL; var hpR = state.hpR
        var bpLowL = state.bpLowL; var bpBandL = state.bpBandL; var bpLowR = state.bpLowR; var bpBandR = state.bpBandR
        var wm1 = state.windMod1; var wm2 = state.windMod2; var wt1 = state.windTarget1; var wt2 = state.windTarget2; var wc = state.windSampleCounter
        for (i in 0 until count) {
            wc++
            if (wc >= counter80ms) {
                wc = 0
                if (synth.nextUnitInline() < 0.25f) wt1 = 0.72f + synth.nextUnitInline() * 0.36f
                if (synth.nextUnitInline() < 0.25f) wt2 = 0.72f + synth.nextUnitInline() * 0.36f
            }
            wm1 += (wt1 - wm1) * m1A; wm2 += (wt2 - wm2) * m2A
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.78f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.78f)
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            hpL += (lpL - hpL) * hpA; hpR += (lpR - hpR) * hpA
            bpLowL += f * bpBandL; bpBandL += f * (pL - bpLowL - 0.36f * bpBandL)
            bpLowR += f * bpBandR; bpBandR += f * (pR - bpLowR - 0.36f * bpBandR)
            if (synth.nextUnitInline() < c3) {
                val dropDec = DspMath.scaleDecay(0.9885f + synth.nextUnitInline() * 0.0058f, sampleRate, dtScale)
                triggerDropVoice(state, 0.032f + synth.nextUnitInline() * 0.095f, 0.05f + synth.nextUnitInline() * 0.90f,
                    440.0 + synth.nextUnitInline() * 880.0 + oneMinusSec * 260.0,
                    (-0.014 - synth.nextUnitInline() * 0.032) * dtScale, 0.90f, dropDec)
            }
            stepThreeDropVoices(state, state.dropDecay, state.drop2Decay, state.drop3Decay, ps)
            outL[i] = ((lpL - hpL) * bedScale + bpBandL * tentScale) * wm1 + ps[0]
            outR[i] = ((lpR - hpR) * bedScale + bpBandR * tentScale) * wm2 + ps[1]
        }
        state.lpL = lpL; state.lpR = lpR; state.hpL = hpL; state.hpR = hpR
        state.bpLowL = bpLowL; state.bpBandL = bpBandL; state.bpLowR = bpLowR; state.bpBandR = bpBandR
        state.windMod1 = wm1; state.windMod2 = wm2; state.windTarget1 = wt1; state.windTarget2 = wt2; state.windSampleCounter = wc
    }

    private fun renderForestMorning(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val f = slot.coef2; val birdActivity = slot.primary; val breezeMul = 0.14f + slot.secondary * 0.14f
        val m1A = alphaBreezeMod1; val m2A = alphaBreezeMod2
        var preview = slot.previewRequested
        var wc = state.windSampleCounter; var wm1 = state.windMod1; var wm2 = state.windMod2
        var wt1 = state.windTarget1; var wt2 = state.windTarget2
        var bpLowL = state.bpLowL; var bpBandL = state.bpBandL; var bpLowR = state.bpLowR; var bpBandR = state.bpBandR
        var cAct = state.chirpActiveSamples; var cTot = state.chirpTotalSamples; var cCd = state.chirpCooldown
        var cPh = state.chirpPhase1; var bLp = state.birdLp; var panL = state.chirpPanL; var panR = state.chirpPanR
        for (i in 0 until count) {
            wc++
            if (wc >= counter80ms) {
                wc = 0
                if (synth.nextUnitInline() < 0.32f) wt1 = 0.25f + synth.nextUnitInline() * 0.75f
                if (synth.nextUnitInline() < 0.32f) wt2 = 0.22f + synth.nextUnitInline() * 0.78f
            }
            wm1 += (wt1 - wm1) * m1A; wm2 += (wt2 - wm2) * m2A
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.72f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.72f)
            bpLowL += f * bpBandL; bpBandL += f * (pL - bpLowL - 0.58f * bpBandL)
            bpLowR += f * bpBandR; bpBandR += f * (pR - bpLowR - 0.58f * bpBandR)
            val breezeL = bpBandL * breezeMul * (0.50f + 0.50f * wm1)
            val breezeR = bpBandR * breezeMul * (0.50f + 0.50f * wm2)

            if (preview || (birdActivity > 0.02f && cAct <= 0 && cCd <= 0)) {
                val motif = DspMath.pickNonRepeating(5, state.birdLastMotif, synth)
                state.birdLastMotif = motif; state.birdMotif = motif
                val durSec = when (motif) {
                    0 -> 0.16 + synth.nextUnitInline() * 0.14
                    1 -> 0.32 + synth.nextUnitInline() * 0.22
                    2 -> 0.42 + synth.nextUnitInline() * 0.26
                    3 -> 0.28 + synth.nextUnitInline() * 0.24
                    else -> 0.38 + synth.nextUnitInline() * 0.30
                }
                cTot = (sampleRate * durSec).toInt().coerceAtLeast(1); cAct = cTot
                val pan = 0.04f + synth.nextUnitInline() * 0.92f
                state.chirpPan = pan; panL = DspMath.equalPowerPanL(pan, 0.90f); panR = DspMath.equalPowerPanR(pan, 0.90f)
                state.auxFreq1 = 1550.0 + synth.nextUnitInline() * 1650.0
                state.birdPitch2 = state.auxFreq1 * (if (synth.nextUnitInline() < 0.5f) 0.78 + synth.nextUnitInline() * 0.14 else 1.12 + synth.nextUnitInline() * 0.22)
                state.birdTimbre = 0.04f + synth.nextUnitInline() * 0.18f
                val dist = synth.nextUnitInline()
                state.birdDistGain = 0.52f + (1f - dist) * 0.58f
                state.birdLpAlpha = DspMath.scaleAlpha(0.18f + (1f - dist) * 0.42f, sampleRate, dtScale)
                if (!preview && state.subBurstRemaining <= 0 && synth.nextUnitInline() < 0.28f) {
                    state.subBurstRemaining = 1; cCd = (sampleRate * (0.45 + synth.nextUnitInline() * 1.1)).toInt()
                } else {
                    if (state.subBurstRemaining > 0) state.subBurstRemaining--
                    val meanPause = 10.5 - birdActivity * 6.8
                    cCd = (sampleRate * synth.nextOrganicWait(meanPause, 1.8, meanPause * 2.8)).toInt()
                }
                preview = false
            }
            var birdL = 0f; var birdR = 0f
            if (cAct > 0) {
                val prog = 1f - (cAct.toFloat() / cTot.toFloat())
                val env: Float; val freqHz: Double
                when (state.birdMotif) {
                    0 -> { val s = DspMath.fastSin(prog * PI); env = s * (1f - prog * 0.2f); freqHz = state.auxFreq1 * (1.0 + 0.08 * s) }
                    1 -> if (prog < 0.44f) {
                        env = DspMath.fastSin((prog / 0.44f) * PI); freqHz = state.auxFreq1 * (1.0 + 0.06 * prog)
                    } else if (prog > 0.56f) {
                        val p2 = (prog - 0.56f) / 0.44f; env = DspMath.fastSin(p2 * PI) * 0.88f; freqHz = state.birdPitch2 * (1.0 - 0.08 * p2)
                    } else { env = 0f; freqHz = state.birdPitch2 }
                    2 -> {
                        val seg = (prog * 3f).toInt().coerceIn(0, 2); val local = prog * 3f - seg
                        env = if (local < 0.78f) DspMath.fastSin((local / 0.78f) * PI) else 0f
                        freqHz = when (seg) {
                            0 -> state.auxFreq1
                            1 -> (state.auxFreq1 + state.birdPitch2) * 0.5 * (1.0 + 0.05 * DspMath.fastSin(local * PI))
                            else -> state.birdPitch2
                        }
                    }
                    3 -> { env = DspMath.fastSin(prog * PI); freqHz = state.auxFreq1 * (1.12 - 0.30 * prog) }
                    else -> {
                        val sTr = DspMath.fastSin(prog * 14.0 * PI)
                        env = DspMath.fastSin(prog * PI) * (0.55f + 0.45f * sTr) * 0.82f
                        freqHz = state.auxFreq1 * (1.0 + 0.07 * sTr)
                    }
                }
                cPh += freqHz * twoPiInvSr; if (cPh >= DspMath.TWO_PI) cPh -= DspMath.TWO_PI
                val rawTone = (DspMath.fastSin(cPh) + DspMath.fastSin(cPh * 2.0) * state.birdTimbre) *
                    env * state.birdDistGain * (0.042f + birdActivity * 0.036f)
                bLp += (rawTone - bLp) * state.birdLpAlpha
                birdL = bLp * panL; birdR = bLp * panR
                cAct--
            } else {
                cCd--
            }
            outL[i] = breezeL + birdL; outR[i] = breezeR + birdR
        }
        state.windSampleCounter = wc; state.windMod1 = wm1; state.windMod2 = wm2; state.windTarget1 = wt1; state.windTarget2 = wt2
        state.bpLowL = bpLowL; state.bpBandL = bpBandL; state.bpLowR = bpLowR; state.bpBandR = bpBandR
        state.chirpActiveSamples = cAct; state.chirpTotalSamples = cTot; state.chirpCooldown = cCd
        state.chirpPhase1 = cPh; state.birdLp = bLp; state.chirpPanL = panL; state.chirpPanR = panR
    }

    private fun renderMountainBreeze(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val baseHz = slot.coef1; val prob = slot.coef2 * 0.72f; val q = slot.coef3
        val spanHz = 160f + slot.primary * 380f; val air = 0.08f + slot.secondary * 0.14f
        val m1A = alphaBreezeMod1; val m2A = alphaBreezeMod2
        var wc = state.windSampleCounter; var wm1 = state.windMod1; var wm2 = state.windMod2; var wm3 = state.windMod3
        var wt1 = state.windTarget1; var wt2 = state.windTarget2; var wt3 = state.windTarget3
        var bpLowL = state.bpLowL; var bpBandL = state.bpBandL; var bpLowR = state.bpLowR; var bpBandR = state.bpBandR
        var bpLow2L = state.bpLow2L; var bpBand2L = state.bpBand2L; var bpLow2R = state.bpLow2R; var bpBand2R = state.bpBand2R
        var i = 0
        while (i < count) {
            val end = (i + CTRL_CHUNK).coerceAtMost(count)
            // Control-rate cutoff updates eliminate 3x fastSin per sample with zero zippering
            val fL = 2f * DspMath.fastSin(PI * (baseHz + wm1 * spanHz).coerceIn(140f, 1200f) * invSampleRate)
            val fR = 2f * DspMath.fastSin(PI * (baseHz + wm2 * spanHz).coerceIn(140f, 1200f) * invSampleRate)
            val f2 = 2f * DspMath.fastSin(PI * (680f + wm3 * 640f).coerceIn(500f, 2000f) * invSampleRate)
            for (j in i until end) {
                wc++
                if (wc >= counter80ms) {
                    wc = 0
                    if (synth.nextUnitInline() < prob) wt1 = 0.16f + synth.nextUnitInline() * 0.84f
                    if (synth.nextUnitInline() < 0.28f) wt2 = 0.14f + synth.nextUnitInline() * 0.86f
                    if (synth.nextUnitInline() < 0.20f) wt3 = 0.18f + synth.nextUnitInline() * 0.82f
                }
                wm1 += (wt1 - wm1) * m1A; wm2 += (wt2 - wm2) * m2A; wm3 += (wt3 - wm3) * m1A
                val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.82f)
                val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.82f)
                bpLowL += fL * bpBandL; bpBandL += fL * (pL - bpLowL - q * bpBandL)
                bpLowR += fR * bpBandR; bpBandR += fR * (pR - bpLowR - q * bpBandR)
                bpLow2L += f2 * bpBand2L; bpBand2L += f2 * (pL - bpLow2L - 0.38f * bpBand2L)
                bpLow2R += f2 * bpBand2R; bpBand2R += f2 * (pR - bpLow2R - 0.38f * bpBand2R)
                val airG = air * wm3
                outL[j] = bpBandL * (0.22f * (0.45f + 0.55f * wm1)) + bpBand2L * airG
                outR[j] = bpBandR * (0.22f * (0.45f + 0.55f * wm2)) + bpBand2R * airG
            }
            i = end
        }
        state.windSampleCounter = wc; state.windMod1 = wm1; state.windMod2 = wm2; state.windMod3 = wm3
        state.windTarget1 = wt1; state.windTarget2 = wt2; state.windTarget3 = wt3
        state.bpLowL = bpLowL; state.bpBandL = bpBandL; state.bpLowR = bpLowR; state.bpBandR = bpBandR
        state.bpLow2L = bpLow2L; state.bpBand2L = bpBand2L; state.bpLow2R = bpLow2R; state.bpBand2R = bpBand2R
    }

    private fun renderUnderwater(slot: RenderSlot, synth: AmbientSynthesizer, ps: FloatArray, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val c1b = c1 * 0.65f; val bubbleProb = slot.coef2 * 0.55f
        val baseInc = slot.doubleParam1; val depthBase = 0.78f + slot.primary * 0.42f
        val step = step022; val invStep = invStep022; val bScale = brownRmsScale * 1.4f
        var preview = slot.previewRequested
        var modPh = state.swellModPhase; var wPh = state.wavePhase
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        var lp2L = state.lp2L; var lp2R = state.lp2R
        var i = 0
        while (i < count) {
            val end = (i + CTRL_CHUNK).coerceAtMost(count)
            val swell = 0.68f + 0.32f * ((1f - DspMath.fastCos(wPh)) * 0.5f)
            val depthGain = depthBase * swell
            val speedDrift = 0.78 + 0.42 * DspMath.fastSin(modPh)
            for (j in i until end) {
                val wL = synth.nextSignedInline(); val wR = synth.nextSignedInline()
                bL = (bL + step * wL) * invStep; bR = (bR + step * wR) * invStep
                lpL += (bL * bScale - lpL) * c1; lpR += (bR * bScale - lpR) * c1
                val pL = synth.nextPinkLInline(state, wL * 0.35f)
                val pR = synth.nextPinkRInline(state, wR * 0.35f)
                lp2L += (pL - lp2L) * c1b; lp2R += (pR - lp2R) * c1b
                if (preview) {
                    preview = false; state.subBurstRemaining = 3; state.subBurstCooldown = 1
                    state.eventPan = 0.12f + synth.nextUnitInline() * 0.76f
                }
                if (state.subBurstRemaining > 0) {
                    state.subBurstCooldown--
                    if (state.subBurstCooldown <= 0) {
                        state.subBurstRemaining--
                        val pan = (state.eventPan + (synth.nextUnitInline() - 0.5f) * 0.18f).coerceIn(0.05f, 0.95f)
                        val dec = DspMath.scaleDecay(0.9928f + synth.nextUnitInline() * 0.0040f, sampleRate, dtScale)
                        triggerDropVoice(state, 0.042f + synth.nextUnitInline() * 0.080f, pan,
                            210.0 + synth.nextUnitInline() * 440.0, (0.055 + synth.nextUnitInline() * 0.065) * dtScale, 0.88f, dec)
                        state.subBurstCooldown = (sampleRate * (0.09 + synth.nextUnitInline() * 0.22)).toInt().coerceAtLeast(1)
                    }
                } else if (synth.nextUnitInline() < bubbleProb) {
                    state.eventPan = 0.08f + synth.nextUnitInline() * 0.84f
                    state.subBurstRemaining = 1 + synth.nextIntInline(3); state.subBurstCooldown = 1
                }
                stepThreeDropVoices(state, state.dropDecay, state.drop2Decay, state.drop3Decay, ps)
                outL[j] = (lpL + lp2L * 0.28f) * depthGain + ps[0]
                outR[j] = (lpR + lp2R * 0.28f) * depthGain + ps[1]
            }
            val n = end - i
            modPh += incUnderwaterLfo * n; if (modPh >= DspMath.TWO_PI) modPh -= DspMath.TWO_PI
            wPh += baseInc * speedDrift * n; if (wPh >= DspMath.TWO_PI) wPh -= DspMath.TWO_PI
            i = end
        }
        state.swellModPhase = modPh; state.wavePhase = wPh
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR; state.lp2L = lp2L; state.lp2R = lp2R
    }

    private fun renderCaveDripping(slot: RenderSlot, synth: AmbientSynthesizer, ps: FloatArray, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val f = slot.coef2; val airBpScale = 0.09f + slot.secondary * 0.10f; val airLp = alphaCaveAirLp
        var preview = slot.previewRequested
        var lpL = state.lpL; var lpR = state.lpR
        var bpLowL = state.bpLowL; var bpBandL = state.bpBandL; var bpLowR = state.bpLowR; var bpBandR = state.bpBandR
        for (i in 0 until count) {
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.55f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.55f)
            lpL += (pL - lpL) * airLp; lpR += (pR - lpR) * airLp
            bpLowL += f * bpBandL; bpBandL += f * (pL - bpLowL - 0.30f * bpBandL)
            bpLowR += f * bpBandR; bpBandR += f * (pR - bpLowR - 0.30f * bpBandR)
            if (preview) { preview = false; state.eventCooldown = 0 } else state.eventCooldown--
            if (state.eventCooldown <= 0) {
                val pan = 0.06f + synth.nextUnitInline() * 0.88f
                val size = synth.nextUnitInline()
                val amp = 0.11f + (1f - size * 0.45f) * 0.10f
                val freq = 580.0 + size * 1350.0 + (synth.nextUnitInline() - 0.5) * 180.0
                val chirp = (0.025 + size * 0.048) * dtScale
                val dec = DspMath.scaleDecay(0.9926f + (1f - size) * 0.0034f, sampleRate, dtScale)
                triggerDropVoice(state, amp, pan, freq, chirp, 0.90f, dec)
                val d1 = 0.14 + synth.nextUnitInline() * 0.16
                state.echo1Delay = (sampleRate * d1).toInt()
                state.echo1Amp = amp * (0.28f + slot.secondary * 0.38f) * (0.80f + synth.nextUnitInline() * 0.30f)
                state.echo1Pan = (1f - pan + (synth.nextUnitInline() - 0.5f) * 0.35f).coerceIn(0.08f, 0.92f)
                state.echo1Freq = freq * (0.978 + synth.nextUnitInline() * 0.032)
                state.echo1Decay = DspMath.scaleDecay(0.9935f + synth.nextUnitInline() * 0.0025f, sampleRate, dtScale)
                state.echo1Chirp = chirp * 0.55
                if (slot.secondary > 0.18f && synth.nextUnitInline() < 0.78f) {
                    state.echo2Delay = (sampleRate * (d1 + 0.18 + synth.nextUnitInline() * 0.24)).toInt()
                    state.echo2Amp = state.echo1Amp * (0.50f + synth.nextUnitInline() * 0.25f)
                    state.echo2Pan = 0.12f + synth.nextUnitInline() * 0.76f
                    state.echo2Freq = state.echo1Freq * (0.975 + synth.nextUnitInline() * 0.025)
                    state.echo2Decay = state.echo1Decay; state.echo2Chirp = chirp * 0.35
                } else state.echo2Delay = 0
                if (slot.secondary > 0.45f && synth.nextUnitInline() < 0.42f) {
                    state.echo3Delay = (sampleRate * ((state.echo2Delay.toDouble() / sampleRate) + 0.22 + synth.nextUnitInline() * 0.30)).toInt()
                    state.echo3Amp = state.echo2Amp * (0.45f + synth.nextUnitInline() * 0.25f)
                    state.echo3Pan = 0.15f + synth.nextUnitInline() * 0.70f
                    state.echo3Freq = state.echo2Freq * 0.985; state.echo3Decay = state.echo2Decay; state.echo3Chirp = chirp * 0.20
                } else state.echo3Delay = 0
                val waitSec = if (state.subBurstRemaining <= 0 && synth.nextUnitInline() < 0.24f) {
                    state.subBurstRemaining = 1; 0.28 + synth.nextUnitInline() * 0.55
                } else {
                    if (state.subBurstRemaining > 0) state.subBurstRemaining--
                    synth.nextOrganicWait(5.4 - slot.primary * 3.8, 0.9, (5.4 - slot.primary * 3.8) * 3.0)
                }
                state.eventCooldown = (sampleRate * waitSec).toInt().coerceAtLeast(sampleRate / 4)
            }
            if (state.echo1Delay > 0 && --state.echo1Delay == 0) triggerDropVoice(state, state.echo1Amp, state.echo1Pan, state.echo1Freq, state.echo1Chirp, 0.80f, state.echo1Decay)
            if (state.echo2Delay > 0 && --state.echo2Delay == 0) triggerDropVoice(state, state.echo2Amp, state.echo2Pan, state.echo2Freq, state.echo2Chirp, 0.72f, state.echo2Decay)
            if (state.echo3Delay > 0 && --state.echo3Delay == 0) triggerDropVoice(state, state.echo3Amp, state.echo3Pan, state.echo3Freq, state.echo3Chirp, 0.60f, state.echo3Decay)
            stepThreeDropVoices(state, state.dropDecay, state.drop2Decay, state.drop3Decay, ps)
            outL[i] = lpL * 0.14f + bpBandL * airBpScale + ps[0]
            outR[i] = lpR * 0.14f + bpBandR * airBpScale + ps[1]
        }
        state.lpL = lpL; state.lpR = lpR; state.bpLowL = bpLowL; state.bpBandL = bpBandL; state.bpLowR = bpLowR; state.bpBandR = bpBandR
    }

    private fun renderCampfireNight(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val c2 = slot.coef2; val c3 = slot.coef3
        val step = step022; val invStep = invStep022; val bScale = brownRmsScale
        val cricketAct = slot.secondary; val crGainBase = 0.016f + cricketAct * 0.028f
        var preview = slot.previewRequested
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        var cAct = state.chirpActiveSamples; var cTot = state.chirpTotalSamples; var cCd = state.chirpCooldown
        var cPh1 = state.chirpPhase1; var cPh2 = state.chirpPhase2; var panL = state.chirpPanL; var panR = state.chirpPanR
        var cInc1 = state.cricketPitch1 * twoPiInvSr; var cInc2 = cInc1 * 1.076
        for (i in 0 until count) {
            bL = (bL + step * synth.nextSignedInline()) * invStep
            bR = (bR + step * synth.nextSignedInline()) * invStep
            lpL += (bL * bScale - lpL) * c1; lpR += (bR * bScale - lpR) * c1
            if (preview || synth.nextUnitInline() < c2) {
                val pan = 0.06f + synth.nextUnitInline() * 0.88f
                val burst = 0.24f + synth.nextUnitInline() * 0.62f
                state.crackleEnvL = burst * DspMath.equalPowerPanL(pan, 0.90f)
                state.crackleEnvR = burst * DspMath.equalPowerPanR(pan, 0.90f)
                state.popFilterAlpha = DspMath.scaleAlpha(0.28f + synth.nextUnitInline() * 0.56f, sampleRate, dtScale)
            }
            if (preview || synth.nextUnitInline() < c3) {
                preview = false
                val pan = 0.08f + synth.nextUnitInline() * 0.84f
                val pop = 0.36f + synth.nextUnitInline() * 0.54f
                state.popEnvL = pop * DspMath.equalPowerPanL(pan, 0.92f)
                state.popEnvR = pop * DspMath.equalPowerPanR(pan, 0.92f)
                val d = DspMath.scaleDecay(0.958f + synth.nextUnitInline() * 0.022f, sampleRate, dtScale)
                state.popDecayL = d; state.popDecayR = d
            }
            var cL = 0f; var cR = 0f
            if (state.crackleEnvL > 0.0005f || state.popEnvL > 0.0005f) {
                state.crackleEnvL *= decayCrackle; state.popEnvL *= state.popDecayL
                state.popLpL += (synth.nextSignedInline() * (state.crackleEnvL * 0.36f + state.popEnvL * 0.48f) - state.popLpL) * state.popFilterAlpha
                cL = state.popLpL
            }
            if (state.crackleEnvR > 0.0005f || state.popEnvR > 0.0005f) {
                state.crackleEnvR *= decayCrackle; state.popEnvR *= state.popDecayR
                state.popLpR += (synth.nextSignedInline() * (state.crackleEnvR * 0.36f + state.popEnvR * 0.48f) - state.popLpR) * state.popFilterAlpha
                cR = state.popLpR
            }
            var crL = 0f; var crR = 0f
            if (cricketAct > 0.02f) {
                if (cAct > 0) {
                    val prog = 1f - (cAct.toFloat() / cTot.toFloat())
                    val pulse = 0.5f - 0.5f * DspMath.fastCos(prog * (state.cricketPulses1 * 2.0) * PI)
                    val env = pulse * DspMath.fastSin(prog * PI) * state.cricketGain1 * crGainBase
                    cPh1 += cInc1; cPh2 += cInc2
                    if (cPh1 >= DspMath.TWO_PI) cPh1 -= DspMath.TWO_PI
                    if (cPh2 >= DspMath.TWO_PI) cPh2 -= DspMath.TWO_PI
                    val tone = (DspMath.fastSin(cPh1) * 0.68f + DspMath.fastSin(cPh2) * 0.32f) * env
                    crL = tone * panL; crR = tone * panR
                    cAct--
                } else {
                    cCd--
                    if (cCd <= 0) {
                        state.cricketPulses1 = 2 + synth.nextIntInline(3)
                        state.cricketPitch1 = 3450.0 + synth.nextUnitInline() * 680.0
                        cInc1 = state.cricketPitch1 * twoPiInvSr; cInc2 = cInc1 * 1.076
                        state.cricketGain1 = 0.68f + synth.nextUnitInline() * 0.45f
                        cTot = (sampleRate * (0.14 + state.cricketPulses1 * 0.042 + synth.nextUnitInline() * 0.06)).toInt().coerceAtLeast(1)
                        cAct = cTot
                        val pan = 0.05f + synth.nextUnitInline() * 0.90f
                        state.chirpPan = pan; panL = DspMath.equalPowerPanL(pan, 0.88f); panR = DspMath.equalPowerPanR(pan, 0.88f)
                        val meanPause = 3.8 - cricketAct * 2.3
                        cCd = (sampleRate * synth.nextOrganicWait(meanPause, 0.55, meanPause * 3.0)).toInt()
                    }
                }
            }
            outL[i] = lpL * 1.15f + cL + crL
            outR[i] = lpR * 1.15f + cR + crR
        }
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR
        state.chirpActiveSamples = cAct; state.chirpTotalSamples = cTot; state.chirpCooldown = cCd
        state.chirpPhase1 = cPh1; state.chirpPhase2 = cPh2; state.chirpPanL = panL; state.chirpPanR = panR
    }

    private fun renderThunderstorm(slot: RenderSlot, synth: AmbientSynthesizer, ps: FloatArray, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val c2 = slot.coef2; val hpA = alphaHpDownpour
        val rainScale = 0.18f + slot.primary * 0.16f; val m1A = alphaBreezeMod1; val m2A = alphaBreezeMod2
        var lpL = state.lpL; var lpR = state.lpR; var hpL = state.hpL; var hpR = state.hpR
        var wc = state.windSampleCounter; var wm1 = state.windMod1; var wm2 = state.windMod2; var wt1 = state.windTarget1; var wt2 = state.windTarget2
        for (i in 0 until count) {
            wc++
            if (wc >= counter80ms) {
                wc = 0
                if (synth.nextUnitInline() < 0.28f) wt1 = 0.78f + synth.nextUnitInline() * 0.32f
                if (synth.nextUnitInline() < 0.28f) wt2 = 0.78f + synth.nextUnitInline() * 0.32f
            }
            wm1 += (wt1 - wm1) * m1A; wm2 += (wt2 - wm2) * m2A
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.90f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.90f)
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            hpL += (lpL - hpL) * hpA; hpR += (lpR - hpR) * hpA
            if (synth.nextUnitInline() < c2) {
                val dec = DspMath.scaleDecay(0.989f + synth.nextUnitInline() * 0.0055f, sampleRate, dtScale)
                triggerDropVoice(state, 0.035f + synth.nextUnitInline() * 0.075f, 0.04f + synth.nextUnitInline() * 0.92f,
                    680.0 + synth.nextUnitInline() * 2000.0, (-0.01 + synth.nextUnitInline() * 0.03) * dtScale, 0.88f, dec)
            }
            stepThreeDropVoices(state, state.dropDecay, state.drop2Decay, state.drop3Decay, ps)
            outL[i] = (lpL - hpL) * (rainScale * wm1) + ps[0]
            outR[i] = (lpR - hpR) * (rainScale * wm2) + ps[1]
        }
        state.lpL = lpL; state.lpR = lpR; state.hpL = hpL; state.hpR = hpR
        state.windSampleCounter = wc; state.windMod1 = wm1; state.windMod2 = wm2; state.windTarget1 = wt1; state.windTarget2 = wt2
        addThunderBlock(state, slot.secondary, true, slot.previewRequested, synth, outL, outR, count)
    }

    private fun renderCatPurring(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val incBreath = slot.doubleParam1; val incPurr = slot.doubleParam2; val lpP = alphaPurrLp
        val rBase = 0.14f + slot.secondary * 0.18f; val bBase = 0.28f + slot.secondary * 0.18f
        var modPh = state.swellModPhase; var wPh = state.wavePhase; var mPh = state.motorPhase
        var hMul = state.swellHeightMul.toFloat(); var lpL = state.lpL; var lpR = state.lpR
        var i = 0
        while (i < count) {
            val end = (i + VIBRATO_CHUNK).coerceAtMost(count)
            val breathPace = 0.90 + 0.18 * DspMath.fastSin(modPh)
            val rawBreath = DspMath.fastSin(wPh)
            val inhale = rawBreath.coerceAtLeast(0f)
            val purrEnv = (0.16f + 0.84f * (inhale * 0.95f + (-rawBreath).coerceAtLeast(0f) * 0.72f)) * hMul
            val pInc = incPurr * (0.96 + 0.07 * inhale)
            val rumble = rBase * purrEnv; val breathy = bBase * purrEnv
            for (j in i until end) {
                mPh += pInc; if (mPh >= DspMath.TWO_PI) mPh -= DspMath.TWO_PI
                val purrTone = DspMath.fastSin(mPh) * 0.55f + DspMath.fastSin(mPh * 2.0) * 0.30f + DspMath.fastSin(mPh * 3.0) * 0.15f
                val modPink = 0.45f + 0.55f * (purrTone * 0.5f + 0.5f)
                val pL = synth.nextPinkLInline(state, synth.nextSignedInline() * 0.45f)
                val pR = synth.nextPinkRInline(state, synth.nextSignedInline() * 0.45f)
                lpL += (pL * modPink - lpL) * lpP; lpR += (pR * modPink - lpR) * lpP
                val tR = purrTone * rumble
                outL[j] = tR + lpL * breathy; outR[j] = tR + lpR * breathy
            }
            val n = end - i
            modPh += incCatLfo * n; if (modPh >= DspMath.TWO_PI) modPh -= DspMath.TWO_PI
            wPh += incBreath * breathPace * n
            if (wPh >= DspMath.TWO_PI) {
                wPh -= DspMath.TWO_PI; hMul = 0.84f + synth.nextUnitInline() * 0.28f
            }
            i = end
        }
        state.swellModPhase = modPh; state.wavePhase = wPh; state.motorPhase = mPh
        state.swellHeightMul = hMul.toDouble(); state.lpL = lpL; state.lpR = lpR
    }

    private fun renderVinylCrackle(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val c2 = slot.coef2; val c3 = slot.coef3; val hpA = alphaVinylHp
        val noiseMul = 0.28f + slot.secondary * 0.16f; val tDec = decayVinylTick
        var preview = slot.previewRequested
        var lpL = state.lpL; var lpR = state.lpR; var hpL = state.hpL; var hpR = state.hpR; var wPh = state.wavePhase
        var i = 0
        while (i < count) {
            val end = (i + CTRL_CHUNK).coerceAtMost(count)
            val nGain = noiseMul * (0.84f + 0.16f * DspMath.fastSin(wPh))
            for (j in i until end) {
                val pL = synth.nextPinkLInline(state, synth.nextSignedInline() * 0.42f)
                val pR = synth.nextPinkRInline(state, synth.nextSignedInline() * 0.42f)
                lpL += (pL - lpL) * c3; lpR += (pR - lpR) * c3
                hpL += (lpL - hpL) * hpA; hpR += (lpR - hpR) * hpA
                if (synth.nextUnitInline() < c1) {
                    val pan = 0.08f + synth.nextUnitInline() * 0.84f; val b = 0.16f + synth.nextUnitInline() * 0.52f
                    state.crackleEnvL = b * DspMath.equalPowerPanL(pan, 0.84f)
                    state.crackleEnvR = b * DspMath.equalPowerPanR(pan, 0.84f)
                    state.popFilterAlpha = DspMath.scaleAlpha(0.32f + synth.nextUnitInline() * 0.58f, sampleRate, dtScale)
                }
                if (preview || synth.nextUnitInline() < c2) {
                    preview = false
                    val pan = 0.08f + synth.nextUnitInline() * 0.84f; val pop = 0.36f + synth.nextUnitInline() * 0.62f
                    state.popEnvL = pop * DspMath.equalPowerPanL(pan, 0.88f)
                    state.popEnvR = pop * DspMath.equalPowerPanR(pan, 0.88f)
                    val d = DspMath.scaleDecay(0.968f + synth.nextUnitInline() * 0.022f, sampleRate, dtScale)
                    state.popDecayL = d; state.popDecayR = d
                }
                state.crackleEnvL *= tDec; state.crackleEnvR *= tDec
                state.popEnvL *= state.popDecayL; state.popEnvR *= state.popDecayR
                state.popLpL += (synth.nextSignedInline() * (state.crackleEnvL * 0.28f + state.popEnvL * 0.46f) - state.popLpL) * state.popFilterAlpha
                state.popLpR += (synth.nextSignedInline() * (state.crackleEnvR * 0.28f + state.popEnvR * 0.46f) - state.popLpR) * state.popFilterAlpha
                outL[j] = (lpL - hpL) * nGain + state.popLpL
                outR[j] = (lpR - hpR) * nGain + state.popLpR
            }
            wPh += incVinylWobble * (end - i); if (wPh >= DspMath.TWO_PI) wPh -= DspMath.TWO_PI
            i = end
        }
        state.lpL = lpL; state.lpR = lpR; state.hpL = hpL; state.hpR = hpR; state.wavePhase = wPh
    }

    private fun renderCoffeeShop(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val c2 = slot.coef2; val murmur = 0.16f + slot.primary * 0.14f
        val pStep = pinkBrownStep; val invPStep = invPinkBrownStep; val bScale = brownRmsScale
        val m1A = alphaCafeMod1; val m2A = alphaCafeMod2
        var preview = slot.previewRequested
        var wc = state.windSampleCounter; var wm1 = state.windMod1; var wm2 = state.windMod2; var wt1 = state.windTarget1; var wt2 = state.windTarget2
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        var bpLowL = state.bpLowL; var bpBandL = state.bpBandL; var bpLowR = state.bpLowR; var bpBandR = state.bpBandR
        var panL = state.eventPanL; var panR = state.eventPanR
        var cInc1 = state.auxFreq1 * twoPiInvSr; var cInc2 = cInc1 * state.clinkRatio
        var i = 0
        while (i < count) {
            val end = (i + CTRL_CHUNK).coerceAtMost(count)
            // Control-rate formant cutoff updates save 2x fastSin per sample (was #1 hotspot!)
            val f1 = 2f * DspMath.fastSin(PI * (310.0 + wm1 * 260.0) * invSampleRate)
            val f2 = 2f * DspMath.fastSin(PI * (460.0 + wm2 * 290.0) * invSampleRate)
            for (j in i until end) {
                wc++
                if (wc >= counter50ms) {
                    wc = 0
                    if (synth.nextUnitInline() < 0.35f) wt1 = 0.24f + synth.nextUnitInline() * 0.76f
                    if (synth.nextUnitInline() < 0.35f) wt2 = 0.22f + synth.nextUnitInline() * 0.78f
                }
                wm1 += (wt1 - wm1) * m1A; wm2 += (wt2 - wm2) * m2A
                val wL = synth.nextSignedInline(); val wR = synth.nextSignedInline()
                bL = (bL + pStep * wL) * invPStep; bR = (bR + pStep * wR) * invPStep
                lpL += (bL * bScale - lpL) * c1; lpR += (bR * bScale - lpR) * c1
                val pL = synth.nextPinkLInline(state, wL * 0.65f); val pR = synth.nextPinkRInline(state, wR * 0.65f)
                bpLowL += f1 * bpBandL; bpBandL += f1 * (pL - bpLowL - 0.55f * bpBandL)
                bpLowR += f2 * bpBandR; bpBandR += f2 * (pR - bpLowR - 0.55f * bpBandR)
                if (state.clinkDoublePending > 0 && --state.clinkDoublePending == 0) {
                    state.auxEnv1 = 0.06f + synth.nextUnitInline() * 0.07f
                    state.auxFreq1 *= (0.94 + synth.nextUnitInline() * 0.14)
                    cInc1 = state.auxFreq1 * twoPiInvSr; cInc2 = cInc1 * state.clinkRatio
                }
                if (preview || synth.nextUnitInline() < c2) {
                    preview = false
                    val pan = 0.06f + synth.nextUnitInline() * 0.88f
                    state.eventPan = pan; panL = DspMath.equalPowerPanL(pan, 0.88f); panR = DspMath.equalPowerPanR(pan, 0.88f)
                    state.auxEnv1 = 0.07f + synth.nextUnitInline() * 0.11f
                    state.auxFreq1 = 1950.0 + synth.nextUnitInline() * 1650.0
                    state.clinkRatio = 1.32 + synth.nextUnitInline() * 0.46
                    cInc1 = state.auxFreq1 * twoPiInvSr; cInc2 = cInc1 * state.clinkRatio
                    state.clinkDecay = DspMath.scaleDecay(0.9972f + synth.nextUnitInline() * 0.0020f, sampleRate, dtScale)
                    if (synth.nextUnitInline() < 0.34f) state.clinkDoublePending = (sampleRate * (0.14 + synth.nextUnitInline() * 0.22)).toInt()
                }
                var clinkL = 0f; var clinkR = 0f
                if (state.auxEnv1 > 0.0005f) {
                    state.auxPhase1 += cInc1; state.auxPhase2 += cInc2
                    if (state.auxPhase1 >= DspMath.TWO_PI) state.auxPhase1 -= DspMath.TWO_PI
                    if (state.auxPhase2 >= DspMath.TWO_PI) state.auxPhase2 -= DspMath.TWO_PI
                    val c = (DspMath.fastSin(state.auxPhase1) * 0.72f + DspMath.fastSin(state.auxPhase2) * 0.28f) * state.auxEnv1
                    clinkL = c * panL; clinkR = c * panR
                    state.auxEnv1 *= state.clinkDecay
                }
                outL[j] = lpL * 0.78f + bpBandL * murmur * (0.65f + 0.35f * wm1) + clinkL
                outR[j] = lpR * 0.78f + bpBandR * murmur * (0.65f + 0.35f * wm2) + clinkR
            }
            i = end
        }
        state.windSampleCounter = wc; state.windMod1 = wm1; state.windMod2 = wm2; state.windTarget1 = wt1; state.windTarget2 = wt2
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR
        state.bpLowL = bpLowL; state.bpBandL = bpBandL; state.bpLowR = bpLowR; state.bpBandR = bpBandR
        state.eventPanL = panL; state.eventPanR = panR
    }

    private fun renderSailingBoat(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val baseInc = slot.doubleParam1; val sec = slot.secondary
        val step = step025; val invStep = invStep025; val bScale = brownRmsScale; val sLp = alphaSailingLp
        var preview = slot.previewRequested
        val hadPreview = preview
        var modPh = state.swellModPhase; var wPh = state.wavePhase; var hMul = state.swellHeightMul.toFloat()
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        var lp2L = state.lp2L; var lp2R = state.lp2R; var panL = state.eventPanL; var panR = state.eventPanR
        var i = 0
        while (i < count) {
            val end = (i + CTRL_CHUNK).coerceAtMost(count)
            val swellSpeed = 0.76 + 0.44 * DspMath.fastSin(modPh)
            val lapL = 0.26f + 0.74f * ((1f - DspMath.fastCos(wPh)) * 0.5f) * hMul
            val lapR = 0.26f + 0.74f * ((1f - DspMath.fastCos(wPh + 0.85)) * 0.5f) * hMul
            for (j in i until end) {
                val wL = synth.nextSignedInline(); val wR = synth.nextSignedInline()
                bL = (bL + step * wL) * invStep; bR = (bR + step * wR) * invStep
                lpL += (bL * bScale - lpL) * c1; lpR += (bR * bScale - lpR) * c1
                lp2L += (synth.nextPinkLInline(state, wL * 0.55f) - lp2L) * sLp
                lp2R += (synth.nextPinkRInline(state, wR * 0.55f) - lp2R) * sLp
                if (preview) { preview = false; state.eventCooldown = 0 } else state.eventCooldown--
                if ((sec > 0.02f || hadPreview) && state.eventCooldown <= 0) {
                    state.eventTotalSamples = (sampleRate * (0.35 + synth.nextUnitInline() * 0.72)).toInt().coerceAtLeast(1)
                    state.eventActiveSamples = state.eventTotalSamples
                    state.auxFreq1 = 115.0 + synth.nextUnitInline() * 145.0
                    state.creakStyle = synth.nextIntInline(3)
                    val pan = 0.08f + synth.nextUnitInline() * 0.84f
                    state.eventPan = pan; panL = DspMath.equalPowerPanL(pan, 0.88f); panR = DspMath.equalPowerPanR(pan, 0.88f)
                    state.creakNoiseEnv = 0.55f + synth.nextUnitInline() * 0.60f
                    val waitSec = if (state.subBurstRemaining <= 0 && synth.nextUnitInline() < 0.28f) {
                        state.subBurstRemaining = 1; 0.45 + synth.nextUnitInline() * 0.95
                    } else {
                        if (state.subBurstRemaining > 0) state.subBurstRemaining--
                        val meanWait = 12.5 - sec * 7.8
                        synth.nextOrganicWait(meanWait, 2.2, meanWait * 2.8)
                    }
                    state.eventCooldown = (sampleRate * waitSec).toInt()
                }
                var creakL = 0f; var creakR = 0f
                if (state.eventActiveSamples > 0) {
                    val prog = 1f - (state.eventActiveSamples.toFloat() / state.eventTotalSamples.toFloat())
                    val env = DspMath.fastSin(prog * PI) * state.creakNoiseEnv * (0.042f + sec * 0.048f)
                    val bend = when (state.creakStyle) {
                        0 -> 1.0 - 0.22 * prog
                        1 -> 0.92 + 0.20 * DspMath.fastSin(prog * PI)
                        else -> 1.0 + 0.14 * prog
                    }
                    val f = state.auxFreq1 * bend + 5.5 * DspMath.fastSin(prog * (16.0 + state.creakStyle * 6.0) * PI)
                    state.auxPhase1 += f * twoPiInvSr; if (state.auxPhase1 >= DspMath.TWO_PI) state.auxPhase1 -= DspMath.TWO_PI
                    val c = (DspMath.fastSin(state.auxPhase1) * 0.66f + DspMath.fastSin(state.auxPhase1 * 2.04) * 0.24f +
                        DspMath.fastSin(state.auxPhase1 * 3.09) * 0.10f) * env
                    creakL = c * panL; creakR = c * panR
                    state.eventActiveSamples--
                }
                outL[j] = (lpL * 1.1f + lp2L * 0.20f) * lapL + creakL
                outR[j] = (lpR * 1.1f + lp2R * 0.20f) * lapR + creakR
            }
            val n = end - i
            modPh += incSailingLfo * n; if (modPh >= DspMath.TWO_PI) modPh -= DspMath.TWO_PI
            wPh += baseInc * swellSpeed * n
            if (wPh >= DspMath.TWO_PI) { wPh -= DspMath.TWO_PI; hMul = 0.72f + synth.nextUnitInline() * 0.50f }
            i = end
        }
        state.swellModPhase = modPh; state.wavePhase = wPh; state.swellHeightMul = hMul.toDouble()
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR
        state.lp2L = lp2L; state.lp2R = lp2R; state.eventPanL = panL; state.eventPanR = panR
    }

    private fun renderSteamRadiator(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val c2 = slot.coef2; val hpA = alphaSteamHp; val m1A = alphaBreezeMod1
        val motorInc = slot.doubleParam1; val hissBase = 0.16f + slot.primary * 0.18f
        var preview = slot.previewRequested
        var wc = state.windSampleCounter; var wm1 = state.windMod1; var wt1 = state.windTarget1
        var lpL = state.lpL; var lpR = state.lpR; var hpL = state.hpL; var hpR = state.hpR
        var wPh = state.wavePhase; var mPh = state.motorPhase
        var panL = state.eventPanL; var panR = state.eventPanR; var tickInc = state.auxFreq1 * twoPiInvSr
        for (i in 0 until count) {
            wc++
            if (wc >= counter80ms) {
                wc = 0; if (synth.nextUnitInline() < 0.24f) wt1 = 0.65f + synth.nextUnitInline() * 0.45f
            }
            wm1 += (wt1 - wm1) * m1A
            val pL = synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.68f)
            val pR = synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.68f)
            lpL += (pL - lpL) * c1; lpR += (pR - lpR) * c1
            hpL += (lpL - hpL) * hpA; hpR += (lpR - hpR) * hpA
            wPh += (0.18 + 0.08 * wm1) * twoPiInvSr; if (wPh >= DspMath.TWO_PI) wPh -= DspMath.TWO_PI
            val hissScale = hissBase * (0.72f + 0.28f * DspMath.fastSin(wPh)) * wm1
            mPh += motorInc; if (mPh >= DspMath.TWO_PI) mPh -= DspMath.TWO_PI
            val pipeHum = DspMath.fastSin(mPh) * 0.018f
            if (state.clinkDoublePending > 0 && --state.clinkDoublePending == 0) {
                state.auxEnv1 = 0.12f + synth.nextUnitInline() * 0.16f
                state.auxFreq1 = (state.auxFreq1 * (0.86 + synth.nextUnitInline() * 0.30)).coerceIn(950.0, 3400.0)
                tickInc = state.auxFreq1 * twoPiInvSr
                state.clinkDecay = DspMath.scaleDecay(0.985f + synth.nextUnitInline() * 0.008f, sampleRate, dtScale)
            }
            if (preview || synth.nextUnitInline() < c2) {
                preview = false
                val pan = 0.08f + synth.nextUnitInline() * 0.84f
                state.eventPan = pan; panL = DspMath.equalPowerPanL(pan, 0.86f); panR = DspMath.equalPowerPanR(pan, 0.86f)
                state.auxEnv1 = 0.12f + synth.nextUnitInline() * 0.18f
                state.auxFreq1 = 1150.0 + synth.nextUnitInline() * 1950.0; tickInc = state.auxFreq1 * twoPiInvSr
                state.clinkDecay = DspMath.scaleDecay(0.984f + synth.nextUnitInline() * 0.009f, sampleRate, dtScale)
                if (synth.nextUnitInline() < 0.32f) state.clinkDoublePending = (sampleRate * (0.18 + synth.nextUnitInline() * 0.42)).toInt()
            }
            var tickL = 0f; var tickR = 0f
            if (state.auxEnv1 > 0.0005f) {
                state.auxPhase1 += tickInc; if (state.auxPhase1 >= DspMath.TWO_PI) state.auxPhase1 -= DspMath.TWO_PI
                val t = (DspMath.fastSin(state.auxPhase1) * 0.78f + DspMath.fastSin(state.auxPhase1 * 2.13) * 0.22f) * state.auxEnv1
                tickL = t * panL; tickR = t * panR; state.auxEnv1 *= state.clinkDecay
            }
            outL[i] = (lpL - hpL) * hissScale + pipeHum + tickL
            outR[i] = (lpR - hpR) * hissScale + pipeHum + tickR
        }
        state.windSampleCounter = wc; state.windMod1 = wm1; state.windTarget1 = wt1
        state.lpL = lpL; state.lpR = lpR; state.hpL = hpL; state.hpR = hpR
        state.wavePhase = wPh; state.motorPhase = mPh; state.eventPanL = panL; state.eventPanR = panR
    }

    private fun renderSubwayHum(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val baseCyc = slot.intParam1; val mInc = slot.doubleParam1
        val step = step025; val invStep = invStep025; val bScale = brownRmsScale
        val tractionScale = 0.45f + 0.55f * slot.primary; val tunnelBase = 1.25f + slot.secondary * 0.40f
        var bL = state.brownL; var bR = state.brownR; var lpL = state.lpL; var lpR = state.lpR
        var mPh = state.motorPhase; var rc = state.railSampleCounter; var rNext = state.railNextCycleSamples
        var rGap = state.railNextGapSamples; var rEnv = state.railPulseEnv; var rAmp = state.railPulseAmp; var sway = state.railSwayBias
        for (i in 0 until count) {
            bL = (bL + step * synth.nextSignedInline()) * invStep
            bR = (bR + step * synth.nextSignedInline()) * invStep
            lpL += (bL * bScale - lpL) * c1; lpR += (bR * bScale - lpR) * c1
            rc++
            if (rc >= rNext) {
                rc = 0
                rAmp = 0.36f + slot.primary * 0.26f + (synth.nextUnitInline() - 0.5f) * 0.18f
                rEnv = rAmp; sway = 0.38f + synth.nextUnitInline() * 0.24f
                rGap = (subwayGapSamples * (0.86 + synth.nextUnitInline() * 0.28)).toInt().coerceAtLeast(1)
                rNext = (baseCyc * (0.90 + synth.nextUnitInline() * 0.22)).toInt().coerceAtLeast(sampleRate / 2)
            } else if (rc == rGap) {
                rEnv = rAmp * (0.72f + synth.nextUnitInline() * 0.34f)
            }
            rEnv *= decayRailPulse
            mPh += mInc; if (mPh >= DspMath.TWO_PI) mPh -= DspMath.TWO_PI
            val traction = (DspMath.fastSin(mPh) * 0.036f + DspMath.fastSin(mPh * 1.5) * 0.018f) * tractionScale
            val tGain = tunnelBase + rEnv * 0.72f
            outL[i] = (lpL * (0.75f + (1f - sway) * 0.28f) + lpR * 0.15f) * tGain + traction
            outR[i] = (lpR * (0.75f + sway * 0.28f) + lpL * 0.15f) * tGain + traction
        }
        state.brownL = bL; state.brownR = bR; state.lpL = lpL; state.lpR = lpR; state.motorPhase = mPh
        state.railSampleCounter = rc; state.railNextCycleSamples = rNext; state.railNextGapSamples = rGap
        state.railPulseEnv = rEnv; state.railPulseAmp = rAmp; state.railSwayBias = sway
    }

    private fun renderGlassHarp(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val c1 = slot.coef1; val baseInc = slot.doubleParam1; val glide32 = alphaGlassGlide32
        var preview = slot.previewRequested
        var modPh = state.swellModPhase; var wPh = state.wavePhase
        var lpL = state.lpL; var lpR = state.lpR
        var p1 = state.auxPhase1; var p2 = state.auxPhase2; var p3 = state.auxPhase3; var p4 = state.auxPhase4
        var i = 0
        while (i < count) {
            val end = (i + VIBRATO_CHUNK).coerceAtMost(count)
            val n = end - i
            if (preview) { preview = false; state.eventCooldown = 0 } else state.eventCooldown -= n
            if (state.eventCooldown <= 0) {
                val idx1 = DspMath.pickNonRepeating(glassNotes.size, state.lastNoteIdx, synth)
                state.lastNoteIdx = idx1
                var idx2 = synth.nextIntInline(glassNotes.size)
                if (idx2 == idx1 || idx2 == state.lastNoteIdx2) idx2 = (idx1 + 2 + synth.nextIntInline(3)) % glassNotes.size
                state.lastNoteIdx2 = idx2
                state.auxTargetFreq1 = glassNotes[idx1]; state.auxTargetFreq2 = glassNotes[idx2]
                val meanWait = 14.0 - slot.primary * 6.5
                state.eventCooldown = (sampleRate * synth.nextOrganicWait(meanWait, 4.5, meanWait * 2.4)).toInt()
            }
            state.auxFreq1 += (state.auxTargetFreq1 - state.auxFreq1) * glide32
            state.auxFreq2 += (state.auxTargetFreq2 - state.auxFreq2) * glide32
            val inc1 = state.auxFreq1 * twoPiInvSr; val inc2 = inc1 * 1.0028
            val inc3 = state.auxFreq2 * twoPiInvSr; val inc4 = inc3 * 0.9974
            val s1 = (0.30f + 0.70f * ((1f - DspMath.fastCos(wPh)) * 0.5f)) * 0.11f
            val s2 = (0.30f + 0.70f * ((1f - DspMath.fastCos(wPh + 2.15)) * 0.5f)) * 0.08f
            val speed = 0.78 + 0.42 * DspMath.fastSin(modPh)
            for (j in i until end) {
                p1 += inc1; p2 += inc2; p3 += inc3; p4 += inc4
                if (p1 >= DspMath.TWO_PI) p1 -= DspMath.TWO_PI
                if (p2 >= DspMath.TWO_PI) p2 -= DspMath.TWO_PI
                if (p3 >= DspMath.TWO_PI) p3 -= DspMath.TWO_PI
                if (p4 >= DspMath.TWO_PI) p4 -= DspMath.TWO_PI
                lpL += ((DspMath.fastSin(p1) * s1 + DspMath.fastSin(p3) * s2) - lpL) * c1
                lpR += ((DspMath.fastSin(p2) * s1 + DspMath.fastSin(p4) * s2) - lpR) * c1
                outL[j] = lpL; outR[j] = lpR
            }
            modPh += incGlassLfo * n; if (modPh >= DspMath.TWO_PI) modPh -= DspMath.TWO_PI
            wPh += baseInc * speed * n; if (wPh >= DspMath.TWO_PI) wPh -= DspMath.TWO_PI
            i = end
        }
        state.swellModPhase = modPh; state.wavePhase = wPh; state.lpL = lpL; state.lpR = lpR
        state.auxPhase1 = p1; state.auxPhase2 = p2; state.auxPhase3 = p3; state.auxPhase4 = p4
    }

    private fun renderSoftFluteDrone(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val incBreath = slot.doubleParam1; val incVib = slot.doubleParam2
        val droneGain = 0.45f + slot.secondary * 0.55f; val airBase = 0.04f + slot.primary * 0.14f
        val fAir = alphaFluteAir; val d1Inc = incFluteD1; val d2Inc = incFluteD2
        var modPh = state.swellModPhase; var wPh = state.wavePhase; var wPh2 = state.wavePhase2
        var p1 = state.auxPhase1; var p2 = state.auxPhase2; var p3 = state.auxPhase3; var p4 = state.auxPhase4
        var lpL = state.lpL; var lpR = state.lpR
        var i = 0
        while (i < count) {
            val end = (i + VIBRATO_CHUNK).coerceAtMost(count)
            val n = end - i
            val breathPace = 0.80 + 0.38 * DspMath.fastSin(modPh)
            val vibPace = 0.88 + 0.22 * DspMath.fastSin(modPh * 0.7)
            val breathSwell = 0.48f + 0.52f * ((1f - DspMath.fastCos(wPh)) * 0.5f)
            val vib = 1.0 + (0.0032 + 0.0024 * breathSwell) * DspMath.fastSin(wPh2)
            val f1Inc = incFluteF1 * vib; val f2Inc = incFluteF2 * vib
            val breathAir = airBase * breathSwell
            for (j in i until end) {
                p1 += d1Inc; p2 += d2Inc; p3 += f1Inc; p4 += f2Inc
                if (p1 >= DspMath.TWO_PI) p1 -= DspMath.TWO_PI
                if (p2 >= DspMath.TWO_PI) p2 -= DspMath.TWO_PI
                if (p3 >= DspMath.TWO_PI) p3 -= DspMath.TWO_PI
                if (p4 >= DspMath.TWO_PI) p4 -= DspMath.TWO_PI
                val tone = (DspMath.fastSin(p1) * 0.095f + DspMath.fastSin(p2) * 0.06f) * droneGain +
                    (DspMath.fastSin(p3) * 0.09f + DspMath.fastSin(p4) * 0.025f) * breathSwell
                lpL += (synth.nextPinkLInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.50f) - lpL) * fAir
                lpR += (synth.nextPinkRInline(state, (synth.nextUnitInline() - synth.nextUnitInline()) * 0.50f) - lpR) * fAir
                outL[j] = tone + lpL * breathAir; outR[j] = tone + lpR * breathAir
            }
            modPh += incFluteLfo * n; if (modPh >= DspMath.TWO_PI) modPh -= DspMath.TWO_PI
            wPh += incBreath * breathPace * n; if (wPh >= DspMath.TWO_PI) wPh -= DspMath.TWO_PI
            wPh2 += incVib * vibPace * n; if (wPh2 >= DspMath.TWO_PI) wPh2 -= DspMath.TWO_PI
            i = end
        }
        state.swellModPhase = modPh; state.wavePhase = wPh; state.wavePhase2 = wPh2
        state.auxPhase1 = p1; state.auxPhase2 = p2; state.auxPhase3 = p3; state.auxPhase4 = p4
        state.lpL = lpL; state.lpR = lpR
    }

    private fun renderTempleBells(slot: RenderSlot, synth: AmbientSynthesizer, outL: FloatArray, outR: FloatArray, count: Int) {
        val state = slot.state
        val damp = decayDamp
        var preview = slot.previewRequested
        var p1 = state.auxPhase1; var p2 = state.auxPhase2; var p3 = state.auxPhase3; var p4 = state.auxPhase4; var p5 = state.auxPhase5
        var e1 = state.auxEnv1; var e2 = state.auxEnv2
        var panL = state.eventPanL; var panR = state.eventPanR
        var inc1 = state.auxFreq1 * twoPiInvSr; var inc2 = inc1 * 1.0035; var inc3 = inc1 * 2.002; var inc4 = inc1 * 2.756; var inc5 = inc1 * 4.07
        for (i in 0 until count) {
            if (preview) { preview = false; state.eventCooldown = 0 } else state.eventCooldown--
            if (state.eventCooldown <= 0) {
                val idx = DspMath.pickNonRepeating(bellNotes.size, state.lastNoteIdx, synth)
                state.lastNoteIdx = idx
                val nextFreq = bellNotes[idx] * (0.996 + synth.nextUnitInline() * 0.008)
                val nextPan = 0.08f + synth.nextUnitInline() * 0.84f
                val nextBright = 0.55f + synth.nextUnitInline() * 0.90f
                val nextLevel = 0.72f + synth.nextUnitInline() * 0.36f
                val nextDecay = DspMath.scaleDecay((0.999982f + slot.secondary * 0.000012f + (synth.nextUnitInline() - 0.5f) * 0.000012f).coerceIn(0.999968f, 0.999996f), sampleRate, dtScale)
                val nextAtk = DspMath.scaleAlpha(0.0045f + synth.nextUnitInline() * 0.011f, sampleRate, dtScale)
                if (e1 < 0.06f) {
                    state.auxFreq1 = nextFreq; state.eventPan = nextPan
                    panL = DspMath.equalPowerPanL(nextPan, 0.72f); panR = DspMath.equalPowerPanR(nextPan, 0.72f)
                    inc1 = nextFreq * twoPiInvSr; inc2 = inc1 * 1.0035; inc3 = inc1 * 2.002; inc4 = inc1 * 2.756; inc5 = inc1 * 4.07
                    state.strikeBrightness = nextBright; state.strikeLevel = nextLevel
                    state.strikeDecay = nextDecay; state.strikeAttack = nextAtk; e2 = 1f; state.strikePendingFreq = 0.0
                } else {
                    state.strikePendingFreq = nextFreq; state.strikePendingPan = nextPan
                    state.strikePendingBright = nextBright; state.strikePendingLevel = nextLevel
                    state.strikePendingDecay = nextDecay; state.strikePendingAttack = nextAtk; e2 = 0f
                }
                val meanSec = 20.0 - slot.primary * 11.5
                state.eventCooldown = (sampleRate * synth.nextOrganicWait(meanSec, 4.5, meanSec * 2.5)).toInt()
            }
            if (state.strikePendingFreq > 0.0) {
                e1 *= damp
                if (e1 < 0.035f) {
                    state.auxFreq1 = state.strikePendingFreq; state.eventPan = state.strikePendingPan
                    panL = DspMath.equalPowerPanL(state.eventPan, 0.72f); panR = DspMath.equalPowerPanR(state.eventPan, 0.72f)
                    inc1 = state.auxFreq1 * twoPiInvSr; inc2 = inc1 * 1.0035; inc3 = inc1 * 2.002; inc4 = inc1 * 2.756; inc5 = inc1 * 4.07
                    state.strikeBrightness = state.strikePendingBright; state.strikeLevel = state.strikePendingLevel
                    state.strikeDecay = state.strikePendingDecay; state.strikeAttack = state.strikePendingAttack
                    state.strikePendingFreq = 0.0; e2 = 1f
                }
            } else if (e2 > 0.01f) {
                e1 += (state.strikeLevel - e1) * state.strikeAttack; if (e1 >= state.strikeLevel * 0.94f) e2 = 0f
            } else {
                e1 *= state.strikeDecay
            }
            if (e1 > 0.0001f || e2 > 0.01f) {
                p1 += inc1; p2 += inc2; p3 += inc3; p4 += inc4; p5 += inc5
                if (p1 >= DspMath.TWO_PI) p1 -= DspMath.TWO_PI
                if (p2 >= DspMath.TWO_PI) p2 -= DspMath.TWO_PI
                if (p3 >= DspMath.TWO_PI) p3 -= DspMath.TWO_PI
                if (p4 >= DspMath.TWO_PI) p4 -= DspMath.TWO_PI
                if (p5 >= DspMath.TWO_PI) p5 -= DspMath.TWO_PI
                val ov = (e1 * e1).coerceIn(0f, 1f) * state.strikeBrightness
                val s3a = DspMath.fastSin(p3) * 0.08f * e1; val s4a = DspMath.fastSin(p4) * 0.045f * ov; val s5a = DspMath.fastSin(p5) * 0.022f * ov
                outL[i] = (DspMath.fastSin(p1) * 0.22f * e1 + s3a + s4a + s5a) * panL
                outR[i] = (DspMath.fastSin(p2) * 0.22f * e1 + DspMath.fastSin(p3 + 0.14) * 0.08f * e1 +
                    DspMath.fastSin(p4 - 0.10) * 0.045f * ov + s5a) * panR
            } else {
                outL[i] = 0f; outR[i] = 0f
            }
        }
        state.auxPhase1 = p1; state.auxPhase2 = p2; state.auxPhase3 = p3; state.auxPhase4 = p4; state.auxPhase5 = p5
        state.auxEnv1 = e1; state.auxEnv2 = e2; state.eventPanL = panL; state.eventPanR = panR
    }
}
