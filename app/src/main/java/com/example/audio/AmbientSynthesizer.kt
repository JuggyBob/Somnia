package com.example.audio

import com.example.model.SoundLayer
import com.example.model.SoundType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real-time stereo PCM synthesizer for color noises, procedural nature/ambient
 * textures, and stereo-separated binaural beats.
 *
 * Uses a 24 kHz power-efficient default sample rate (with automatic rate-compensated
 * filter/decay coefficients), pre-computed sine LUT, inline XorShift32 PRNG, Padé
 * soft-clipping, and pre-resolved per-block render slots to minimize overnight CPU draw.
 */
class AmbientSynthesizer(
    val sampleRate: Int = SAMPLE_RATE
) {
    companion object {
        const val SAMPLE_RATE = 24000
        private const val BASE_RATE = 44100.0
        private const val TWO_PI = 2.0 * PI
        private const val SIN_LUT_BITS = 12
        private const val SIN_LUT_SIZE = 1 shl SIN_LUT_BITS // 4096
        private const val SIN_LUT_MASK = SIN_LUT_SIZE - 1
        private const val SIN_LUT_QUARTER = SIN_LUT_SIZE / 4
        private const val RAD_TO_LUT = SIN_LUT_SIZE / TWO_PI

        private val SIN_LUT = FloatArray(SIN_LUT_SIZE + 1) { idx ->
            sin(idx * TWO_PI / SIN_LUT_SIZE).toFloat()
        }

        private fun fastSin(radians: Double): Float {
            val scaled = radians * RAD_TO_LUT
            val base = scaled.toInt()
            val idx = base and SIN_LUT_MASK
            val frac = (scaled - base).toFloat()
            val s0 = SIN_LUT[idx]
            return s0 + (SIN_LUT[idx + 1] - s0) * frac
        }

        private fun fastCos(radians: Double): Float {
            val scaled = radians * RAD_TO_LUT + SIN_LUT_QUARTER
            val base = scaled.toInt()
            val idx = base and SIN_LUT_MASK
            val frac = (scaled - base).toFloat()
            val s0 = SIN_LUT[idx]
            return s0 + (SIN_LUT[idx + 1] - s0) * frac
        }

        private fun fastSoftClip(x: Float): Float {
            if (x <= -3f) return -1f
            if (x >= 3f) return 1f
            val x2 = x * x
            return x * (27f + x2) / (27f + 9f * x2)
        }

        fun renderStandaloneChimePcm(
            pitchHz: Double = 528.0,
            sampleRate: Int = SAMPLE_RATE,
            durationMs: Int = 1100
        ): ShortArray {
            val totalFrames = (sampleRate * durationMs) / 1000
            val out = ShortArray(totalFrames * 2)
            var phase1 = 0.0
            var phase2 = 0.0
            var phase3 = 0.0
            val f1 = pitchHz.coerceIn(220.0, 1200.0)
            val f2 = f1 * 2.003
            val f3 = f1 * 3.005
            val inc1 = TWO_PI * f1 / sampleRate
            val inc2 = TWO_PI * f2 / sampleRate
            val inc3 = TWO_PI * f3 / sampleRate
            val attackInv = 1.0 / (sampleRate * 0.012).coerceAtLeast(1.0)
            val decayStep = kotlin.math.exp(-4.2 / sampleRate.toDouble())
            var decayEnv = 1.0
            for (i in 0 until totalFrames) {
                val attack = (i * attackInv).coerceAtMost(1.0)
                val env = attack * decayEnv * 0.28
                decayEnv *= decayStep
                phase1 += inc1
                phase2 += inc2
                phase3 += inc3
                if (phase1 >= TWO_PI) phase1 -= TWO_PI
                if (phase2 >= TWO_PI) phase2 -= TWO_PI
                if (phase3 >= TWO_PI) phase3 -= TWO_PI
                val toneL = (fastSin(phase1) * 0.72f + fastSin(phase2) * 0.20f + fastSin(phase3) * 0.08f) * env
                val toneR = (fastSin(phase1 + 0.08) * 0.72f + fastSin(phase2 - 0.12) * 0.20f + fastSin(phase3) * 0.08f) * env
                out[i * 2] = (toneL * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                out[i * 2 + 1] = (toneR * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            return out
        }
    }

    private val dtScale = BASE_RATE / sampleRate.toDouble()
    private val dtScaleF = dtScale.toFloat()
    private val brownRmsScale = (1.0 / sqrt(dtScale)).toFloat()

    private val dtScaleMinus1 = (dtScale - 1.0).toFloat()
    private val dtScaleQuad = (0.5f * dtScaleMinus1 * (dtScaleMinus1 - 1f))

    private fun scaleAlpha(alpha44100: Float): Float {
        if (sampleRate == 44100) return alpha44100
        return (1.0 - (1.0 - alpha44100.coerceIn(0f, 0.99f)).pow(dtScale))
            .toFloat()
            .coerceIn(0.0001f, 0.96f)
    }

    /** Fast branch-minimal alpha scaling for per-sample modulated cutoffs (avoids Double.pow per sample). */
    private fun scaleAlphaFast(alpha44100: Float): Float {
        if (sampleRate == 44100) return alpha44100
        val a = alpha44100.coerceIn(0f, 0.95f)
        val oneMinusA = 1f - a
        val powPart = (1f - a * dtScaleMinus1 + a * a * dtScaleQuad).coerceIn(0.04f, 1f)
        return (1f - oneMinusA * powPart).coerceIn(0.0001f, 0.96f)
    }

    private fun scaleDecay(decay44100: Float): Float {
        if (sampleRate == 44100) return decay44100
        return decay44100.toDouble().pow(dtScale).toFloat()
    }

    // Pre-scaled sample-rate-invariant exponential decay constants
    private val decayDropRain = scaleDecay(0.9925f)
    private val decayDropLightRain = scaleDecay(0.991f)
    private val decayDropRoof = scaleDecay(0.989f)
    private val decayDropStream1 = scaleDecay(0.994f)
    private val decayDropStream2 = scaleDecay(0.995f)
    private val decayDropPellet1 = scaleDecay(0.992f)
    private val decayDropPellet2 = scaleDecay(0.986f)
    private val decayCrackleFire = scaleDecay(0.986f)
    private val decayPopFire = scaleDecay(0.965f)
    private val decayCrackleLeaves = scaleDecay(0.9965f)
    private val decayCracklePellet = scaleDecay(0.985f)
    private val decayRailPulse = scaleDecay(0.9982f)
    private val decayThunderSlow = scaleDecay(0.999972f)
    private val decayThunderFast = scaleDecay(0.9992f)
    private val decayLub = scaleDecay(0.99905f)
    private val decayDub = scaleDecay(0.99885f)
    private val decayTick = scaleDecay(0.9942f)
    private val decayChimeWind = scaleDecay(0.999935f)
    private val decayChimeCue = scaleDecay(0.99990f)

    private val alphaHpRain = scaleAlpha(0.008f)
    private val alphaHpLightRain = scaleAlpha(0.012f)
    private val alphaHpThunder = scaleAlpha(0.009f)
    private val alphaHpDownpour = scaleAlpha(0.005f)
    private val alphaHpWaterfall = scaleAlpha(0.06f)
    private val alphaSleetHp = scaleAlpha(0.22f)
    private val alphaThunderLp = scaleAlpha(0.025f)
    private val alphaThunderMod = scaleAlpha(0.00025f)
    private val alphaThunderEnv = scaleAlpha(0.00018f)
    private val alphaWindMod1 = scaleAlpha(0.000045f)
    private val alphaWindMod2 = scaleAlpha(0.000060f)
    private val alphaDownpourMod = scaleAlpha(0.00012f)
    private val alphaBlizzardMod1 = scaleAlpha(0.000055f)
    private val alphaBlizzardMod2 = scaleAlpha(0.000075f)
    private val alphaLeavesMod1 = scaleAlpha(0.00010f)
    private val alphaLeavesMod2 = scaleAlpha(0.00014f)
    private val alphaHeartbeatLp = scaleAlpha(0.035f)
    private val alphaSpaceshipLp = scaleAlpha(0.05f)
    private val alphaPelletLp1 = scaleAlpha(0.09f)
    private val alphaPelletLp2 = scaleAlpha(0.065f)
    private val alphaPelletAuger = scaleAlpha(0.00018f)
    private val alphaBowlAttack = scaleAlpha(0.0025f)
    private val alphaFrogLp = scaleAlpha(0.08f)
    private val alphaWindChimesAir = scaleAlpha(0.08f)
    private val alphaBinauralFreq = scaleAlpha(0.002f)

    private val probScale = dtScaleF
    private val counter50ms = (sampleRate / 20).coerceAtLeast(1)
    private val counter72ms = (sampleRate * 3200 / 44100).coerceAtLeast(1)
    private val counter80ms = (sampleRate * 3600 / 44100).coerceAtLeast(1)
    private val counter100ms = (sampleRate / 10).coerceAtLeast(1)
    private val doubleGapSamples = (sampleRate * 0.16).toInt().coerceAtLeast(1)
    private val augerCycleSamples = sampleRate * 9
    private val augerActiveSamples = (sampleRate * 2.8).toInt()

    private class LayerDspState {
        var smoothedGain: Float = 0f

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
        var hpL = 0f
        var hpR = 0f

        // Rain / stream droplet resonators
        var dropAmpL = 0f
        var dropAmpR = 0f
        var dropPhase = 0.0
        var dropFreq = 1400.0
        var drop2AmpL = 0f
        var drop2AmpR = 0f
        var drop2Phase = 0.0
        var drop2Freq = 620.0

        // Ocean wave / cyclic phase
        var wavePhase = 0.0

        // Wind / general modulator + 2-pole resonant bandpass states
        var windMod1 = 0.35f
        var windMod2 = 0.55f
        var windTarget1 = 0.4f
        var windTarget2 = 0.6f
        var windSampleCounter = 0
        var bpLowL = 0f; var bpBandL = 0f
        var bpLowR = 0f; var bpBandR = 0f

        // Fire crackle burst state
        var crackleEnvL = 0f
        var crackleEnvR = 0f
        var popEnvL = 0f
        var popEnvR = 0f

        // Distant thunder rumble state
        var thunderEnv = 0f
        var thunderTarget = 0f
        var thunderCooldown = 0
        var thunderPan = 0.5f
        var thunderLpL = 0f
        var thunderLpR = 0f

        // Night ambience cricket chirp state
        var chirpPhase1 = 0.0
        var chirpPhase2 = 0.0
        var chirpCooldown = 0
        var chirpActiveSamples = 0
        var chirpTotalSamples = 1
        var chirpPan = 0.5f

        // Fan / Train cabin harmonic & cadence phases
        var motorPhase = 0.0
        var railSampleCounter = 0
        var railPulseEnv = 0f

        // Binaural double-precision phase accumulators + smoothed frequencies
        var phaseL = 0.0
        var phaseR = 0.0
        var currentFreqL = 200.0
        var currentFreqR = 206.0

        // Extended filter & modulation states for additional procedural soundscapes
        var lp2L = 0f
        var lp2R = 0f
        var bpLow2L = 0f; var bpBand2L = 0f
        var bpLow2R = 0f; var bpBand2R = 0f

        var cycleCounter = 0
        var tickIsTock = false

        var eventCooldown = 441
        var eventActiveSamples = 0
        var eventTotalSamples = 1
        var eventPan = 0.5f
        var subBurstRemaining = 0
        var subBurstCooldown = 0

        var auxPhase1 = 0.0
        var auxPhase2 = 0.0
        var auxPhase3 = 0.0
        var auxPhase4 = 0.0
        var auxPhase5 = 0.0
        var auxPhase6 = 0.0

        var auxEnv1 = 0f
        var auxEnv2 = 0f

        var auxFreq1 = 216.0
        var auxFreq2 = 523.25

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

    private class RenderSlot {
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
    }

    private val layerStates = HashMap<String, LayerDspState>(16)
    private val activeIdScratch = HashSet<String>(16)
    private val renderSlots = ArrayList<RenderSlot>(16)

    private var rngState: Int = ((System.nanoTime().toInt() xor 0x5F3759DF) or 1)
    private var smoothedMasterGain = 0f
    private var smoothedBreathGain = 1f
    private var masterLpL = 0f
    private var masterLpR = 0f

    @Volatile
    private var pendingChimeHz = 0.0
    private var activeChimeHz = 528.0
    private var chimePhase1 = 0.0
    private var chimePhase2 = 0.0
    private var chimeEnv = 0f

    private fun nextXorShift(): Int {
        var x = rngState
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        if (x == 0) x = 0x6D2B79F5
        rngState = x
        return x
    }

    private fun nextUnitFloat(): Float =
        ((nextXorShift() ushr 8) and 0x00FFFFFF) * (1f / 16777216f)

    private fun nextSignedFloat(): Float =
        (nextXorShift() shr 8) * (1f / 8388608f)

    private fun nextIntBound(bound: Int): Int =
        ((nextXorShift() ushr 1) % bound)

    fun reset() {
        layerStates.clear()
        renderSlots.clear()
        smoothedMasterGain = 0f
        smoothedBreathGain = 1f
        masterLpL = 0f
        masterLpR = 0f
        chimeEnv = 0f
        pendingChimeHz = 0.0
    }

    fun triggerChimeCue(pitchHz: Double = 528.0) {
        pendingChimeHz = pitchHz.coerceIn(220.0, 1200.0)
    }

    private fun computePanGains(type: SoundType, pan: Float): Pair<Float, Float> {
        if (type == SoundType.BINAURAL_BEATS) return 1f to 1f
        val p = pan.coerceIn(-1f, 1f)
        if (abs(p) < 0.005f) return 1f to 1f
        val angle = (p + 1f) * (PI / 4.0)
        val gainL = (cos(angle) * 1.41421356237).toFloat().coerceIn(0f, 1.42f)
        val gainR = (sin(angle) * 1.41421356237).toFloat().coerceIn(0f, 1.42f)
        return gainL to gainR
    }

    private fun populateSlot(
        slot: RenderSlot,
        type: SoundType,
        state: LayerDspState,
        targetLayerGain: Float,
        primary: Float,
        secondary: Float,
        binauralLeft: Double,
        binauralRight: Double,
        pan: Float,
        breathSync: Boolean
    ) {
        slot.type = type
        slot.state = state
        slot.targetGain = targetLayerGain
        slot.breathSync = breathSync
        val (panL, panR) = computePanGains(type, pan)
        slot.targetPanGainL = panL
        slot.targetPanGainR = panR
        if (!state.panInitialized) {
            state.smoothedPanGainL = panL
            state.smoothedPanGainR = panR
            state.panInitialized = true
        }
        slot.primary = primary.coerceIn(0f, 1f)
        slot.secondary = secondary.coerceIn(0f, 1f)
        slot.binauralLeft = binauralLeft.coerceIn(40.0, 600.0)
        slot.binauralRight = binauralRight.coerceIn(40.0, 600.0)

        state.lastType = type
        state.lastPrimary = slot.primary
        state.lastSecondary = slot.secondary
        state.lastBinauralLeft = slot.binauralLeft
        state.lastBinauralRight = slot.binauralRight
        state.lastPan = pan
        state.lastBreathSync = breathSync

        when (type) {
            SoundType.WHITE_NOISE -> {
                slot.coef1 = scaleAlpha(0.08f + slot.primary * 0.78f)
            }
                SoundType.PINK_NOISE -> {
                    slot.coef1 = scaleAlpha(0.10f + slot.primary * 0.80f)
                }
                SoundType.BROWN_NOISE -> {
                    slot.coef1 = scaleAlpha(0.06f + slot.primary * 0.55f)
                }
                SoundType.BLUE_NOISE -> {
                    slot.coef1 = scaleAlpha(0.35f + slot.primary * 0.55f)
                }
                SoundType.VIOLET_NOISE -> {
                    slot.coef1 = scaleAlpha(0.42f + slot.primary * 0.48f)
                }
                SoundType.GRAY_NOISE -> {
                    slot.coef1 = scaleAlpha(0.35f + slot.primary * 0.55f)
                }
                SoundType.GREEN_NOISE -> {
                    val centerHz = 360f + slot.primary * 360f
                    slot.coef1 = (2.0 * sin(PI * centerHz / sampleRate)).toFloat()
                }
                SoundType.RAIN -> {
                    val intensity = slot.primary.coerceAtLeast(0.1f)
                    slot.primary = intensity
                    slot.coef1 = scaleAlpha(0.18f + intensity * 0.45f)
                    slot.coef2 = (0.00018f + slot.secondary * 0.00085f) * probScale
                }
                SoundType.LIGHT_RAIN -> {
                    val mist = slot.primary.coerceAtLeast(0.1f)
                    slot.primary = mist
                    slot.coef1 = scaleAlpha(0.14f + mist * 0.25f)
                    slot.coef2 = (0.00015f + slot.secondary * 0.00095f) * probScale
                }
                SoundType.DISTANT_THUNDER -> {
                    val rainIntensity = slot.primary.coerceAtLeast(0.1f)
                    slot.primary = rainIntensity
                    slot.coef1 = scaleAlpha(0.16f + rainIntensity * 0.34f)
                }
                SoundType.OCEAN_WAVES -> {
                    val cycleSec = 14.0 - slot.primary * 7.5
                    slot.doubleParam1 = TWO_PI / (sampleRate * cycleSec)
                }
                SoundType.FLOWING_STREAM -> {
                    val flowSpeed = slot.primary.coerceAtLeast(0.1f)
                    slot.primary = flowSpeed
                    val centerHz = 420f + flowSpeed * 380f
                    slot.coef1 = (2.0 * sin(PI * centerHz / sampleRate)).toFloat()
                    slot.coef2 = (0.00045f + slot.secondary * 0.0014f) * probScale
                    slot.coef3 = (0.00035f + slot.secondary * 0.0011f) * probScale
                }
                SoundType.WIND -> {
                    slot.coef1 = 190f + (1f - slot.secondary) * 210f
                    slot.coef2 = (0.22f + slot.primary * 0.35f)
                    slot.coef3 = 0.36f - slot.primary * 0.12f
                }
                SoundType.NIGHT_AMBIENCE -> {
                    slot.coef1 = scaleAlpha(0.04f + slot.secondary * 0.12f)
                }
                SoundType.FIRE -> {
                    slot.coef1 = scaleAlpha(0.04f + slot.secondary * 0.18f)
                    slot.coef2 = (0.00012f + slot.primary * 0.0009f) * probScale
                    slot.coef3 = (0.00004f + slot.primary * 0.00025f) * probScale
                }
                SoundType.FAN_HUM -> {
                    slot.coef1 = scaleAlpha(0.06f + slot.primary * 0.22f)
                    slot.doubleParam1 = TWO_PI * (52.0 + slot.primary * 18.0) / sampleRate
                }
                SoundType.TRAIN_CABIN -> {
                    slot.coef1 = scaleAlpha(0.045f + (1f - slot.secondary) * 0.14f)
                    slot.intParam1 = (sampleRate * (2.2 - slot.primary * 1.1)).toInt()
                        .coerceAtLeast(sampleRate / 2)
                }
                SoundType.RAIN_ON_ROOF -> {
                    slot.coef1 = scaleAlpha(0.06f + (1f - slot.primary) * 0.24f)
                    val roofHz = 190.0 + (1.0 - slot.primary) * 90.0
                    slot.coef2 = (2.0 * sin(PI * roofHz / sampleRate)).toFloat()
                    slot.coef3 = (0.00025f + (1f - slot.primary * 0.4f) * 0.00055f) * probScale
                }
                SoundType.HEAVY_DOWNPOUR -> {
                    val intensity = slot.primary.coerceAtLeast(0.1f)
                    slot.primary = intensity
                    slot.coef1 = scaleAlpha(0.26f + intensity * 0.46f)
                    slot.coef2 = (0.0007f + intensity * 0.0014f) * probScale
                }
                SoundType.WATERFALL -> {
                    val flowPower = slot.primary.coerceAtLeast(0.1f)
                    slot.primary = flowPower
                    slot.coef1 = scaleAlpha(0.14f + flowPower * 0.26f)
                    slot.coef2 = scaleAlpha(0.22f + slot.secondary * 0.45f)
                    slot.doubleParam1 = TWO_PI / (sampleRate * 9.5)
                }
                SoundType.BLIZZARD_WIND -> {
                    slot.coef1 = 0.20f - slot.primary * 0.06f
                    slot.coef2 = 0.28f + slot.primary * 0.35f
                }
                SoundType.RUSTLING_LEAVES -> {
                    val centerHz = 1350f + slot.secondary * 1350f
                    slot.coef1 = (2.0 * sin(PI * centerHz / sampleRate)).toFloat()
                    slot.coef2 = (0.00025f + slot.primary * 0.00095f) * probScale
                }
                SoundType.POND_FROGS -> {
                    slot.coef1 = scaleAlpha(0.045f + slot.secondary * 0.14f)
                }
                SoundType.SUMMER_CICADAS -> {
                    val swellHz = 0.20 + slot.primary * 0.45
                    slot.doubleParam1 = TWO_PI * swellHz / sampleRate
                    val centerHz = 2850f + slot.secondary * 950f
                    slot.coef1 = (2.0 * sin(PI * centerHz / sampleRate)).toFloat()
                }
                SoundType.HEARTBEAT -> {
                    val bpm = 45.0 + slot.primary * 35.0
                    val cycle = (sampleRate * 60.0 / bpm).toInt().coerceAtLeast(sampleRate / 2)
                    slot.intParam1 = cycle
                    slot.intParam2 = (cycle * 0.23).toInt().coerceIn(sampleRate * 8 / 44, sampleRate * 14 / 44)
                }
                SoundType.AIRPLANE_CABIN -> {
                    slot.coef1 = scaleAlpha(0.055f + slot.primary * 0.14f)
                    slot.coef2 = scaleAlpha(0.12f + slot.secondary * 0.30f)
                    slot.doubleParam1 = TWO_PI * (54.0 + slot.primary * 8.0) / sampleRate
                }
                SoundType.CAR_IN_RAIN -> {
                    slot.coef1 = scaleAlpha(0.045f + slot.primary * 0.12f)
                    slot.coef2 = scaleAlpha(0.14f + slot.secondary * 0.24f)
                    slot.coef3 = (0.00018f + slot.secondary * 0.00075f) * probScale
                }
                SoundType.SPACESHIP_HUM -> {
                    val baseHz = 46.0 + slot.primary * 14.0
                    slot.doubleParam1 = TWO_PI * baseHz / sampleRate
                    slot.doubleParam2 = TWO_PI * (baseHz + 0.35) / sampleRate
                }
                SoundType.WASHING_MACHINE -> {
                    val tumbleHz = 0.55 + slot.primary * 0.80
                    slot.doubleParam1 = TWO_PI * tumbleHz / sampleRate
                    slot.coef1 = (2.0 * sin(PI * (220.0 + slot.primary * 120.0) / sampleRate)).toFloat()
                    slot.doubleParam2 = TWO_PI * (56.0 + slot.primary * 12.0) / sampleRate
                    slot.coef2 = scaleAlpha(0.04f + slot.secondary * 0.12f)
                }
                SoundType.CLOCK_TICK -> {
                    val ticksPerMin = 44.0 + slot.primary * 28.0
                    slot.intParam1 = (sampleRate * 60.0 / ticksPerMin).toInt().coerceAtLeast(sampleRate * 18 / 44)
                    slot.coef1 = scaleAlpha(0.07f + slot.secondary * 0.36f)
                }
                SoundType.PELLET_STOVE -> {
                    slot.doubleParam1 = TWO_PI * 92.0 / sampleRate
                }
                SoundType.SINGING_BOWL -> {
                    slot.coef1 = scaleDecay(0.999982f + slot.secondary * 0.000011f)
                }
                SoundType.WIND_CHIMES -> Unit
                SoundType.WARM_DRONE_PAD -> {
                    slot.doubleParam1 = TWO_PI / (sampleRate * 11.0)
                    slot.coef1 = scaleAlpha(0.04f + slot.secondary * 0.08f)
                }
                SoundType.BINAURAL_BEATS, SoundType.LOCAL_AUDIO -> Unit
            }
    }

    /**
     * Renders [frameCount] stereo interleaved 16-bit PCM frames into [outBuffer].
     * [outBuffer] must have length >= frameCount * 2.
     */
    fun renderFrames(
        outBuffer: ShortArray,
        frameCount: Int,
        layers: List<SoundLayer>,
        targetMasterGain: Float,
        fadeCoeff: Float = 0.0015f,
        masterWarmth: Float = 0f,
        organicDrift: Boolean = false,
        breathingEnvelope: Float = 1f
    ) {
        activeIdScratch.clear()
        var slotCount = 0

        for (index in 0 until layers.size) {
            val layer = layers[index]
            if (layer.type == SoundType.LOCAL_AUDIO) continue
            activeIdScratch.add(layer.id)

            var state = layerStates[layer.id]
            if (state == null) {
                val hash = abs(layer.id.hashCode() + index * 31)
                val periodSec = 26.0 + (hash % 31).toDouble()
                state = LayerDspState().apply {
                    currentFreqL = layer.binaural.leftHz.toDouble()
                    currentFreqR = layer.binaural.rightHz.toDouble()
                    thunderCooldown = sampleRate * 3
                    chirpCooldown = sampleRate / 2
                    eventCooldown = (sampleRate / 100).coerceAtLeast(1)
                    driftPhase = ((hash % 360) / 360.0) * TWO_PI
                    driftSpeed = TWO_PI / (sampleRate * periodSec)
                }
                layerStates[layer.id] = state
            }

            val targetLayerGain = if (layer.isMuted) 0f else layer.volume.coerceIn(0f, 1f)
            if (state.smoothedGain < 0.00005f && targetLayerGain == 0f) {
                continue
            }

            val slot = if (slotCount < renderSlots.size) {
                renderSlots[slotCount]
            } else {
                RenderSlot().also { renderSlots.add(it) }
            }
            slotCount++

            populateSlot(
                slot = slot,
                type = layer.type,
                state = state,
                targetLayerGain = targetLayerGain,
                primary = layer.ambient.primary,
                secondary = layer.ambient.secondary,
                binauralLeft = layer.binaural.leftHz.toDouble(),
                binauralRight = layer.binaural.rightHz.toDouble(),
                pan = layer.pan,
                breathSync = layer.breathSync
            )
        }

        // Smoothly fade out any recently removed layers before reclaiming their DSP state (prevents pops/clicks)
        if (layerStates.size > activeIdScratch.size) {
            val iterator = layerStates.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (!activeIdScratch.contains(entry.key)) {
                    val state = entry.value
                    if (state.smoothedGain < 0.00025f) {
                        iterator.remove()
                    } else {
                        val slot = if (slotCount < renderSlots.size) {
                            renderSlots[slotCount]
                        } else {
                            RenderSlot().also { renderSlots.add(it) }
                        }
                        slotCount++
                        populateSlot(
                            slot = slot,
                            type = state.lastType,
                            state = state,
                            targetLayerGain = 0f,
                            primary = state.lastPrimary,
                            secondary = state.lastSecondary,
                            binauralLeft = state.lastBinauralLeft,
                            binauralRight = state.lastBinauralRight,
                            pan = state.lastPan,
                            breathSync = state.lastBreathSync
                        )
                    }
                }
            }
        }

        val requestedChime = pendingChimeHz
        if (requestedChime > 0.0) {
            pendingChimeHz = 0.0
            activeChimeHz = requestedChime
            chimePhase1 = 0.0
            chimePhase2 = 0.0
            chimeEnv = 0.24f
        }

        // Pure silence fast-path when nothing is audible or ringing
        if (slotCount == 0 && smoothedMasterGain < 0.00005f && targetMasterGain == 0f && chimeEnv <= 0.0002f) {
            smoothedMasterGain = 0f
            outBuffer.fill(0, 0, frameCount * 2)
            return
        }

        val gainSmoothCoeff = fadeCoeff.coerceIn(0.0001f, 0.08f)
        val layerGainCoeff = scaleAlpha(0.0025f)
        val clampedWarmth = masterWarmth.coerceIn(0f, 1f)
        val warmthAlpha = if (clampedWarmth <= 0.005f) {
            1f
        } else {
            val cutoffHz = 14000.0 * (850.0 / 14000.0).pow(clampedWarmth.toDouble())
            (1.0 - kotlin.math.exp(-TWO_PI * cutoffHz / sampleRate)).toFloat().coerceIn(0.05f, 1f)
        }
        val useWarmth = warmthAlpha < 0.999f
        val targetBreathGain = breathingEnvelope.coerceIn(0.20f, 1.15f)
        val chimeInc1 = TWO_PI * activeChimeHz / sampleRate
        val chimeInc2 = TWO_PI * (activeChimeHz * 2.003) / sampleRate
        val invSampleRate = 1.0 / sampleRate
        val brownStep = 0.024f * dtScaleF
        val pinkBrownStep = 0.020f * dtScaleF

        for (i in 0 until frameCount) {
            smoothedMasterGain += (targetMasterGain - smoothedMasterGain) * gainSmoothCoeff
            smoothedBreathGain += (targetBreathGain - smoothedBreathGain) * layerGainCoeff

            var mixL = 0f
            var mixR = 0f

            for (sIdx in 0 until slotCount) {
                val slot = renderSlots[sIdx]
                val state = slot.state
                state.smoothedGain += (slot.targetGain - state.smoothedGain) * layerGainCoeff
                state.smoothedPanGainL += (slot.targetPanGainL - state.smoothedPanGainL) * layerGainCoeff
                state.smoothedPanGainR += (slot.targetPanGainR - state.smoothedPanGainR) * layerGainCoeff

                if (state.smoothedGain < 0.00005f && slot.targetGain == 0f) continue

                var sampleL = 0f
                var sampleR = 0f

                when (slot.type) {
                    SoundType.WHITE_NOISE -> {
                        val wL = (nextUnitFloat() - nextUnitFloat()) * 0.48f
                        val wR = (nextUnitFloat() - nextUnitFloat()) * 0.48f
                        val cutoff = slot.coef1
                        state.lpL += (wL - state.lpL) * cutoff
                        state.lpR += (wR - state.lpR) * cutoff
                        sampleL = state.lpL * 0.42f
                        sampleR = state.lpR * 0.42f
                    }

                    SoundType.PINK_NOISE -> {
                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.85f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.85f)
                        val cutoff = slot.coef1
                        state.lpL += (pL - state.lpL) * cutoff
                        state.lpR += (pR - state.lpR) * cutoff
                        sampleL = state.lpL * 0.24f
                        sampleR = state.lpR * 0.24f
                    }

                    SoundType.BROWN_NOISE -> {
                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        state.brownL = (state.brownL + brownStep * wL) / (1f + brownStep)
                        state.brownR = (state.brownR + brownStep * wR) / (1f + brownStep)
                        val warmth = slot.coef1
                        state.lpL += (state.brownL * brownRmsScale - state.lpL) * warmth
                        state.lpR += (state.brownR * brownRmsScale - state.lpR) * warmth
                        sampleL = (state.lpL * 0.82f + state.lpR * 0.18f) * 1.45f
                        sampleR = (state.lpR * 0.82f + state.lpL * 0.18f) * 1.45f
                    }

                    SoundType.BLUE_NOISE -> {
                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.90f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.90f)
                        val diffL = pL - 0.86f * state.prevL
                        val diffR = pR - 0.86f * state.prevR
                        state.prevL = pL
                        state.prevR = pR
                        val cutoff = slot.coef1
                        state.lpL += (diffL - state.lpL) * cutoff
                        state.lpR += (diffR - state.lpR) * cutoff
                        sampleL = state.lpL * 0.26f
                        sampleR = state.lpR * 0.26f
                    }

                    SoundType.VIOLET_NOISE -> {
                        val wL = (nextUnitFloat() - nextUnitFloat()) * 0.55f
                        val wR = (nextUnitFloat() - nextUnitFloat()) * 0.55f
                        val diffL = wL - 0.92f * state.prevL
                        val diffR = wR - 0.92f * state.prevR
                        state.prevL = wL
                        state.prevR = wR
                        val cutoff = slot.coef1
                        state.lpL += (diffL - state.lpL) * cutoff
                        state.lpR += (diffR - state.lpR) * cutoff
                        sampleL = state.lpL * 0.20f
                        sampleR = state.lpR * 0.20f
                    }

                    SoundType.GRAY_NOISE -> {
                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        val step = 0.028f * dtScaleF
                        state.brownL = (state.brownL + step * wL) / (1f + step)
                        state.brownR = (state.brownR + step * wR) / (1f + step)
                        val pL = nextPinkL(state, wL * 0.45f)
                        val pR = nextPinkR(state, wR * 0.45f)
                        val diffL = wL * 0.35f - 0.88f * state.prevL
                        val diffR = wR * 0.35f - 0.88f * state.prevR
                        state.prevL = wL * 0.35f
                        state.prevR = wR * 0.35f
                        val tone = slot.coef1
                        state.lpL += ((state.brownL * brownRmsScale * 0.85f + pL * 0.14f + diffL * 0.10f) - state.lpL) * tone
                        state.lpR += ((state.brownR * brownRmsScale * 0.85f + pR * 0.14f + diffR * 0.10f) - state.lpR) * tone
                        sampleL = state.lpL * 0.52f
                        sampleR = state.lpR * 0.52f
                    }

                    SoundType.GREEN_NOISE -> {
                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.85f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.85f)
                        val f = slot.coef1
                        state.bpLowL += f * state.bpBandL
                        state.bpBandL += f * (pL - state.bpLowL - 0.65f * state.bpBandL)
                        state.bpLowR += f * state.bpBandR
                        state.bpBandR += f * (pR - state.bpLowR - 0.65f * state.bpBandR)
                        sampleL = state.bpBandL * 0.24f + pL * 0.05f
                        sampleR = state.bpBandR * 0.24f + pR * 0.05f
                    }

                    SoundType.RAIN -> {
                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.8f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.8f)
                        state.lpL += (pL - state.lpL) * slot.coef1
                        state.lpR += (pR - state.lpR) * slot.coef1

                        state.hpL += (state.lpL - state.hpL) * alphaHpRain
                        state.hpR += (state.lpR - state.hpR) * alphaHpRain
                        val bedScale = 0.20f + slot.primary * 0.14f
                        val rainBedL = (state.lpL - state.hpL) * bedScale
                        val rainBedR = (state.lpR - state.hpR) * bedScale

                        if (nextUnitFloat() < slot.coef2) {
                            val pan = nextUnitFloat()
                            val amp = 0.04f + nextUnitFloat() * 0.09f
                            state.dropAmpL = amp * (1f - pan * 0.7f)
                            state.dropAmpR = amp * (0.3f + pan * 0.7f)
                            state.dropFreq = 900.0 + nextUnitFloat() * 1700.0
                        }
                        if (state.dropAmpL > 0.00015f || state.dropAmpR > 0.00015f) {
                            state.dropPhase += TWO_PI * state.dropFreq * invSampleRate
                            if (state.dropPhase >= TWO_PI) state.dropPhase -= TWO_PI
                            val ping = fastSin(state.dropPhase)
                            sampleL = rainBedL + ping * state.dropAmpL
                            sampleR = rainBedR + ping * state.dropAmpR
                            state.dropAmpL *= decayDropRain
                            state.dropAmpR *= decayDropRain
                        } else {
                            state.dropAmpL = 0f
                            state.dropAmpR = 0f
                            sampleL = rainBedL
                            sampleR = rainBedR
                        }
                    }

                    SoundType.LIGHT_RAIN -> {
                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.65f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.65f)
                        state.lpL += (pL - state.lpL) * slot.coef1
                        state.lpR += (pR - state.lpR) * slot.coef1
                        state.hpL += (state.lpL - state.hpL) * alphaHpLightRain
                        state.hpR += (state.lpR - state.hpR) * alphaHpLightRain

                        val bedScale = 0.12f + slot.primary * 0.10f
                        val bedL = (state.lpL - state.hpL) * bedScale
                        val bedR = (state.lpR - state.hpR) * bedScale

                        if (nextUnitFloat() < slot.coef2) {
                            val pan = nextUnitFloat()
                            val amp = 0.045f + nextUnitFloat() * 0.085f
                            state.dropAmpL = amp * (1f - pan * 0.85f)
                            state.dropAmpR = amp * (0.15f + pan * 0.85f)
                            state.dropFreq = 780.0 + nextUnitFloat() * 1850.0
                        }
                        if (state.dropAmpL > 0.00015f || state.dropAmpR > 0.00015f) {
                            state.dropPhase += TWO_PI * state.dropFreq * invSampleRate
                            if (state.dropPhase >= TWO_PI) state.dropPhase -= TWO_PI
                            val ping = fastSin(state.dropPhase)
                            sampleL = bedL + ping * state.dropAmpL
                            sampleR = bedR + ping * state.dropAmpR
                            state.dropAmpL *= decayDropLightRain
                            state.dropAmpR *= decayDropLightRain
                        } else {
                            state.dropAmpL = 0f
                            state.dropAmpR = 0f
                            sampleL = bedL
                            sampleR = bedR
                        }
                    }

                    SoundType.DISTANT_THUNDER -> {
                        val thunderFreq = slot.secondary
                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.72f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.72f)
                        state.lpL += (pL - state.lpL) * slot.coef1
                        state.lpR += (pR - state.lpR) * slot.coef1
                        state.hpL += (state.lpL - state.hpL) * alphaHpThunder
                        state.hpR += (state.lpR - state.hpR) * alphaHpThunder

                        val bedScale = 0.15f + slot.primary * 0.12f
                        val rainBedL = (state.lpL - state.hpL) * bedScale
                        val rainBedR = (state.lpR - state.hpR) * bedScale

                        var thunderL = 0f
                        var thunderR = 0f
                        if (thunderFreq > 0.01f) {
                            state.thunderCooldown--
                            if (state.thunderCooldown <= 0) {
                                val minSec = 18.0 - thunderFreq * 11.0
                                state.thunderCooldown = ((minSec + nextUnitFloat() * 8.0) * sampleRate).toInt()
                                state.thunderTarget = 0.55f + nextUnitFloat() * 0.45f
                                state.thunderPan = 0.25f + nextUnitFloat() * 0.50f
                            }
                            if (state.thunderTarget > 0.01f) {
                                state.thunderEnv += (state.thunderTarget - state.thunderEnv) * alphaThunderEnv
                                if (state.thunderEnv >= state.thunderTarget * 0.88f) {
                                    state.thunderTarget = 0f
                                }
                            } else {
                                state.thunderEnv *= decayThunderSlow
                            }
                        } else {
                            state.thunderTarget = 0f
                            state.thunderEnv *= decayThunderFast
                        }

                        if (state.thunderEnv > 0.001f) {
                            val tW1 = nextSignedFloat()
                            val tW2 = nextSignedFloat()
                            val step = 0.018f * dtScaleF
                            state.brownL = (state.brownL + step * tW1) / (1f + step)
                            state.brownR = (state.brownR + step * tW2) / (1f + step)
                            state.thunderLpL += (state.brownL * brownRmsScale - state.thunderLpL) * alphaThunderLp
                            state.thunderLpR += (state.brownR * brownRmsScale - state.thunderLpR) * alphaThunderLp

                            state.windSampleCounter++
                            if (state.windSampleCounter >= counter50ms) {
                                state.windSampleCounter = 0
                                state.windTarget1 = 0.45f + nextUnitFloat() * 0.55f
                            }
                            state.windMod1 += (state.windTarget1 - state.windMod1) * alphaThunderMod
                            val rumbleLevel = state.thunderEnv * (0.55f + 0.45f * state.windMod1) * 2.1f
                            thunderL = state.thunderLpL * rumbleLevel * (1.15f - state.thunderPan * 0.45f)
                            thunderR = state.thunderLpR * rumbleLevel * (0.70f + state.thunderPan * 0.45f)
                        }

                        sampleL = rainBedL + thunderL
                        sampleR = rainBedR + thunderR
                    }

                    SoundType.OCEAN_WAVES -> {
                        val surfBrightness = slot.secondary
                        state.wavePhase += slot.doubleParam1
                        if (state.wavePhase >= TWO_PI) state.wavePhase -= TWO_PI

                        val rawSine = (1f - fastCos(state.wavePhase)) * 0.5f
                        val swell = rawSine * rawSine * (3f - 2f * rawSine)
                        val envelope = 0.18f + 0.82f * swell

                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        val step = 0.025f * dtScaleF
                        state.brownL = (state.brownL + step * wL) / (1f + step)
                        state.brownR = (state.brownR + step * wR) / (1f + step)

                        val pL = nextPinkL(state, wL * 0.45f)
                        val pR = nextPinkR(state, wR * 0.45f)

                        val foamCutoff = scaleAlphaFast(0.05f + (0.10f + surfBrightness * 0.45f) * swell)
                        state.lpL += (pL - state.lpL) * foamCutoff
                        state.lpR += (pR - state.lpR) * foamCutoff

                        val deepGain = 1.15f * brownRmsScale * (0.45f + 0.55f * envelope)
                        val surfGain = (0.14f + 0.22f * surfBrightness) * envelope
                        sampleL = state.brownL * deepGain + state.lpL * surfGain
                        sampleR = state.brownR * deepGain + state.lpR * surfGain
                    }

                    SoundType.FLOWING_STREAM -> {
                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.80f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.80f)
                        val f = slot.coef1
                        state.bpLowL += f * state.bpBandL
                        state.bpBandL += f * (pL - state.bpLowL - 0.55f * state.bpBandL)
                        state.bpLowR += f * state.bpBandR
                        state.bpBandR += f * (pR - state.bpLowR - 0.55f * state.bpBandR)

                        val bedGain = 0.14f + slot.primary * 0.12f
                        var sL = state.bpBandL * bedGain
                        var sR = state.bpBandR * bedGain

                        if (nextUnitFloat() < slot.coef2) {
                            val pan = nextUnitFloat()
                            val amp = 0.03f + nextUnitFloat() * 0.06f
                            state.dropAmpL = amp * (1f - pan * 0.7f)
                            state.dropAmpR = amp * (0.3f + pan * 0.7f)
                            state.dropFreq = 450.0 + nextUnitFloat() * 750.0
                        }
                        if (nextUnitFloat() < slot.coef3) {
                            val pan = nextUnitFloat()
                            val amp = 0.03f + nextUnitFloat() * 0.055f
                            state.drop2AmpL = amp * (1f - pan * 0.7f)
                            state.drop2AmpR = amp * (0.3f + pan * 0.7f)
                            state.drop2Freq = 320.0 + nextUnitFloat() * 520.0
                        }

                        if (state.dropAmpL > 0.00015f || state.dropAmpR > 0.00015f) {
                            state.dropPhase += TWO_PI * state.dropFreq * invSampleRate
                            if (state.dropPhase >= TWO_PI) state.dropPhase -= TWO_PI
                            val b1 = fastSin(state.dropPhase)
                            sL += b1 * state.dropAmpL
                            sR += b1 * state.dropAmpR
                            state.dropAmpL *= decayDropStream1
                            state.dropAmpR *= decayDropStream1
                        }
                        if (state.drop2AmpL > 0.00015f || state.drop2AmpR > 0.00015f) {
                            state.drop2Phase += TWO_PI * state.drop2Freq * invSampleRate
                            if (state.drop2Phase >= TWO_PI) state.drop2Phase -= TWO_PI
                            val b2 = fastSin(state.drop2Phase)
                            sL += b2 * state.drop2AmpL
                            sR += b2 * state.drop2AmpR
                            state.drop2AmpL *= decayDropStream2
                            state.drop2AmpR *= decayDropStream2
                        }

                        sampleL = sL
                        sampleR = sR
                    }

                    SoundType.WIND -> {
                        state.windSampleCounter++
                        if (state.windSampleCounter >= counter100ms) {
                            state.windSampleCounter = 0
                            if (nextUnitFloat() < slot.coef2) {
                                state.windTarget1 = 0.2f + nextUnitFloat() * 0.8f
                            }
                            if (nextUnitFloat() < 0.28f) {
                                state.windTarget2 = 0.15f + nextUnitFloat() * 0.75f
                            }
                        }
                        state.windMod1 += (state.windTarget1 - state.windMod1) * alphaWindMod1
                        state.windMod2 += (state.windTarget2 - state.windMod2) * alphaWindMod2

                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.75f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.75f)

                        val sweepHz = (slot.coef1 + state.windMod1 * (120f + slot.primary * 320f))
                            .coerceIn(100f, 1100f)
                        val f = 2f * fastSin(PI * sweepHz * invSampleRate)
                        val q = slot.coef3

                        state.bpLowL += f * state.bpBandL
                        state.bpBandL += f * (pL - state.bpLowL - q * state.bpBandL)
                        state.bpLowR += f * state.bpBandR
                        state.bpBandR += f * (pR - state.bpLowR - q * state.bpBandR)

                        val gustGain = 0.22f * (0.42f + 0.58f * (state.windMod1 * 0.65f + state.windMod2 * 0.35f))
                        sampleL = state.bpBandL * gustGain
                        sampleR = state.bpBandR * gustGain
                    }

                    SoundType.NIGHT_AMBIENCE -> {
                        val cricketActivity = slot.primary
                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        state.brownL = (state.brownL + pinkBrownStep * wL) / (1f + pinkBrownStep)
                        state.brownR = (state.brownR + pinkBrownStep * wR) / (1f + pinkBrownStep)
                        state.lpL += (state.brownL * brownRmsScale - state.lpL) * slot.coef1
                        state.lpR += (state.brownR * brownRmsScale - state.lpR) * slot.coef1
                        val airGain = 0.40f + slot.secondary * 0.35f
                        val airL = state.lpL * airGain
                        val airR = state.lpR * airGain

                        var cricketL = 0f
                        var cricketR = 0f
                        if (cricketActivity > 0.02f) {
                            if (state.chirpActiveSamples > 0) {
                                val progress = 1f - (state.chirpActiveSamples.toFloat() / state.chirpTotalSamples.toFloat())
                                val pulseGate = 0.5f - 0.5f * fastCos(progress * 6.0 * PI)
                                val phraseWindow = fastSin(progress * PI)
                                val env = pulseGate * phraseWindow * (0.022f + cricketActivity * 0.028f)

                                state.chirpPhase1 += TWO_PI * 3650.0 * invSampleRate
                                state.chirpPhase2 += TWO_PI * 3920.0 * invSampleRate
                                if (state.chirpPhase1 >= TWO_PI) state.chirpPhase1 -= TWO_PI
                                if (state.chirpPhase2 >= TWO_PI) state.chirpPhase2 -= TWO_PI

                                val tone = (fastSin(state.chirpPhase1) * 0.65f + fastSin(state.chirpPhase2) * 0.35f) * env
                                cricketL = tone * (1f - state.chirpPan * 0.7f)
                                cricketR = tone * (0.3f + state.chirpPan * 0.7f)
                                state.chirpActiveSamples--
                            } else {
                                state.chirpCooldown--
                                if (state.chirpCooldown <= 0) {
                                    state.chirpTotalSamples = (sampleRate * (0.20 + nextUnitFloat() * 0.08)).toInt().coerceAtLeast(1)
                                    state.chirpActiveSamples = state.chirpTotalSamples
                                    state.chirpPan = 0.15f + nextUnitFloat() * 0.70f
                                    val minPause = 1.9 - cricketActivity * 1.25
                                    state.chirpCooldown = (sampleRate * (minPause + nextUnitFloat() * 1.6)).toInt()
                                }
                            }
                        }

                        sampleL = airL + cricketL
                        sampleR = airR + cricketR
                    }

                    SoundType.FIRE -> {
                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        val step = 0.022f * dtScaleF
                        state.brownL = (state.brownL + step * wL) / (1f + step)
                        state.brownR = (state.brownR + step * wR) / (1f + step)
                        state.lpL += (state.brownL * brownRmsScale - state.lpL) * slot.coef1
                        state.lpR += (state.brownR * brownRmsScale - state.lpR) * slot.coef1

                        if (nextUnitFloat() < slot.coef2) {
                            val pan = nextUnitFloat()
                            val burst = 0.25f + nextUnitFloat() * 0.55f
                            state.crackleEnvL = burst * (1f - pan * 0.7f)
                            state.crackleEnvR = burst * (0.3f + pan * 0.7f)
                        }
                        if (nextUnitFloat() < slot.coef3) {
                            if ((nextXorShift() and 1) == 0) {
                                state.popEnvL = 0.35f + nextUnitFloat() * 0.45f
                            } else {
                                state.popEnvR = 0.35f + nextUnitFloat() * 0.45f
                            }
                        }

                        var cL = 0f
                        var cR = 0f
                        if (state.crackleEnvL > 0.0005f || state.popEnvL > 0.0005f) {
                            state.crackleEnvL *= decayCrackleFire
                            state.popEnvL *= decayPopFire
                            cL = nextSignedFloat() * state.crackleEnvL * 0.35f + nextSignedFloat() * state.popEnvL * 0.42f
                        }
                        if (state.crackleEnvR > 0.0005f || state.popEnvR > 0.0005f) {
                            state.crackleEnvR *= decayCrackleFire
                            state.popEnvR *= decayPopFire
                            cR = nextSignedFloat() * state.crackleEnvR * 0.35f + nextSignedFloat() * state.popEnvR * 0.42f
                        }

                        sampleL = state.lpL * 1.35f + cL
                        sampleR = state.lpR * 1.35f + cR
                    }

                    SoundType.FAN_HUM -> {
                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.75f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.75f)
                        state.lpL += (pL - state.lpL) * slot.coef1
                        state.lpR += (pR - state.lpR) * slot.coef1

                        state.motorPhase += slot.doubleParam1
                        if (state.motorPhase >= TWO_PI) state.motorPhase -= TWO_PI
                        val hum = (fastSin(state.motorPhase) * 0.032f + fastSin(state.motorPhase * 2.0) * 0.014f) *
                            (0.3f + slot.secondary * 0.7f)

                        sampleL = state.lpL * 0.24f + hum
                        sampleR = state.lpR * 0.24f + hum
                    }

                    SoundType.TRAIN_CABIN -> {
                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        val step = 0.022f * dtScaleF
                        state.brownL = (state.brownL + step * wL) / (1f + step)
                        state.brownR = (state.brownR + step * wR) / (1f + step)
                        state.lpL += (state.brownL * brownRmsScale - state.lpL) * slot.coef1
                        state.lpR += (state.brownR * brownRmsScale - state.lpR) * slot.coef1

                        val cycleSamples = slot.intParam1
                        state.railSampleCounter = (state.railSampleCounter + 1) % cycleSamples
                        if (state.railSampleCounter == 0 || state.railSampleCounter == doubleGapSamples) {
                            state.railPulseEnv = 0.45f + slot.primary * 0.25f
                        }
                        state.railPulseEnv *= decayRailPulse

                        val bodyGain = 1.18f + state.railPulseEnv * 0.65f
                        sampleL = (state.lpL * 0.85f + state.lpR * 0.15f) * bodyGain
                        sampleR = (state.lpR * 0.85f + state.lpL * 0.15f) * bodyGain
                    }

                    SoundType.RAIN_ON_ROOF -> {
                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.78f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.78f)
                        state.lpL += (pL - state.lpL) * slot.coef1
                        state.lpR += (pR - state.lpR) * slot.coef1

                        val f = slot.coef2
                        state.bpLowL += f * state.bpBandL
                        state.bpBandL += f * (pL - state.bpLowL - 0.55f * state.bpBandL)
                        state.bpLowR += f * state.bpBandR
                        state.bpBandR += f * (pR - state.bpLowR - 0.55f * state.bpBandR)

                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        state.brownL = (state.brownL + pinkBrownStep * wL) / (1f + pinkBrownStep)
                        state.brownR = (state.brownR + pinkBrownStep * wR) / (1f + pinkBrownStep)

                        if (nextUnitFloat() < slot.coef3) {
                            val pan = nextUnitFloat()
                            val amp = 0.045f + nextUnitFloat() * 0.07f
                            state.dropAmpL = amp * (1f - pan * 0.7f)
                            state.dropAmpR = amp * (0.3f + pan * 0.7f)
                            state.dropFreq = 320.0 + nextUnitFloat() * 540.0
                        }
                        val brownGain = brownRmsScale * (0.28f + slot.secondary * 0.55f)
                        val baseL = state.lpL * 0.22f + state.bpBandL * 0.09f + state.brownL * brownGain
                        val baseR = state.lpR * 0.22f + state.bpBandR * 0.09f + state.brownR * brownGain

                        if (state.dropAmpL > 0.00015f || state.dropAmpR > 0.00015f) {
                            state.dropPhase += TWO_PI * state.dropFreq * invSampleRate
                            if (state.dropPhase >= TWO_PI) state.dropPhase -= TWO_PI
                            val roofTap = fastSin(state.dropPhase)
                            sampleL = baseL + roofTap * state.dropAmpL
                            sampleR = baseR + roofTap * state.dropAmpR
                            state.dropAmpL *= decayDropRoof
                            state.dropAmpR *= decayDropRoof
                        } else {
                            sampleL = baseL
                            sampleR = baseR
                        }
                    }

                    SoundType.HEAVY_DOWNPOUR -> {
                        state.windSampleCounter++
                        if (state.windSampleCounter >= counter72ms) {
                            state.windSampleCounter = 0
                            state.windTarget1 = 0.75f + nextUnitFloat() * 0.30f
                        }
                        state.windMod1 += (state.windTarget1 - state.windMod1) * alphaDownpourMod

                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.95f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.95f)
                        state.lpL += (pL - state.lpL) * slot.coef1
                        state.lpR += (pR - state.lpR) * slot.coef1
                        state.hpL += (state.lpL - state.hpL) * alphaHpDownpour
                        state.hpR += (state.lpR - state.hpR) * alphaHpDownpour

                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        val step = 0.028f * dtScaleF
                        state.brownL = (state.brownL + step * wL) / (1f + step)
                        state.brownR = (state.brownR + step * wR) / (1f + step)

                        if (nextUnitFloat() < slot.coef2) {
                            val pan = nextUnitFloat()
                            val amp = 0.045f + nextUnitFloat() * 0.08f
                            state.dropAmpL = amp * (1f - pan * 0.65f)
                            state.dropAmpR = amp * (0.35f + pan * 0.65f)
                            state.dropFreq = 750.0 + nextUnitFloat() * 1900.0
                        }
                        val washGain = (0.24f + slot.primary * 0.16f) * state.windMod1
                        val rushGain = brownRmsScale * (0.45f + slot.secondary * 0.65f)
                        val washL = (state.lpL - state.hpL) * washGain + state.brownL * rushGain
                        val washR = (state.lpR - state.hpR) * washGain + state.brownR * rushGain

                        if (state.dropAmpL > 0.00015f || state.dropAmpR > 0.00015f) {
                            state.dropPhase += TWO_PI * state.dropFreq * invSampleRate
                            if (state.dropPhase >= TWO_PI) state.dropPhase -= TWO_PI
                            val splash = fastSin(state.dropPhase)
                            sampleL = washL + splash * state.dropAmpL
                            sampleR = washR + splash * state.dropAmpR
                            state.dropAmpL *= decayDropLightRain
                            state.dropAmpR *= decayDropLightRain
                        } else {
                            sampleL = washL
                            sampleR = washR
                        }
                    }

                    SoundType.WATERFALL -> {
                        state.wavePhase += slot.doubleParam1
                        if (state.wavePhase >= TWO_PI) state.wavePhase -= TWO_PI
                        val breath = 0.92f + 0.08f * fastSin(state.wavePhase)

                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        val step = 0.028f * dtScaleF
                        state.brownL = (state.brownL + step * wL) / (1f + step)
                        state.brownR = (state.brownR + step * wR) / (1f + step)
                        state.lpL += (state.brownL * brownRmsScale - state.lpL) * slot.coef1
                        state.lpR += (state.brownR * brownRmsScale - state.lpR) * slot.coef1

                        val pL = nextPinkL(state, wL * 0.62f)
                        val pR = nextPinkR(state, wR * 0.62f)
                        state.lp2L += (pL - state.lp2L) * slot.coef2
                        state.lp2R += (pR - state.lp2R) * slot.coef2
                        state.hpL += (state.lp2L - state.hpL) * alphaHpWaterfall
                        state.hpR += (state.lp2R - state.hpR) * alphaHpWaterfall

                        val roarGain = 0.85f + slot.primary * 0.65f
                        val mistGain = 0.08f + slot.secondary * 0.20f
                        sampleL = (state.lpL * roarGain + (state.lp2L - state.hpL) * mistGain) * breath
                        sampleR = (state.lpR * roarGain + (state.lp2R - state.hpR) * mistGain) * breath
                    }

                    SoundType.BLIZZARD_WIND -> {
                        state.windSampleCounter++
                        if (state.windSampleCounter >= counter80ms) {
                            state.windSampleCounter = 0
                            if (nextUnitFloat() < slot.coef2) {
                                state.windTarget1 = 0.25f + nextUnitFloat() * 0.75f
                            }
                            if (nextUnitFloat() < 0.32f) {
                                state.windTarget2 = 0.20f + nextUnitFloat() * 0.80f
                            }
                        }
                        state.windMod1 += (state.windTarget1 - state.windMod1) * alphaBlizzardMod1
                        state.windMod2 += (state.windTarget2 - state.windMod2) * alphaBlizzardMod2

                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.75f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.75f)

                        val howlHz = (210f + state.windMod1 * (240f + slot.primary * 420f)).coerceIn(140f, 1100f)
                        val f1 = 2f * fastSin(PI * howlHz * invSampleRate)
                        state.bpLowL += f1 * state.bpBandL
                        state.bpBandL += f1 * (pL - state.bpLowL - slot.coef1 * state.bpBandL)
                        state.bpLowR += f1 * state.bpBandR
                        state.bpBandR += f1 * (pR - state.bpLowR - slot.coef1 * state.bpBandR)

                        val whistleHz = (540f + state.windMod2 * (260f + slot.primary * 460f)).coerceIn(300f, 1600f)
                        val f2 = 2f * fastSin(PI * whistleHz * invSampleRate)
                        state.bpLow2L += f2 * state.bpBand2L
                        state.bpBand2L += f2 * (pL - state.bpLow2L - 0.16f * state.bpBand2L)
                        state.bpLow2R += f2 * state.bpBand2R
                        state.bpBand2R += f2 * (pR - state.bpLow2R - 0.16f * state.bpBand2R)

                        val rawSleetL = (nextUnitFloat() - nextUnitFloat()) * 0.35f
                        val rawSleetR = (nextUnitFloat() - nextUnitFloat()) * 0.35f
                        state.hpL += (rawSleetL - state.hpL) * alphaSleetHp
                        state.hpR += (rawSleetR - state.hpR) * alphaSleetHp
                        val sleetGain = (0.04f + slot.secondary * 0.18f) * (0.45f + 0.55f * state.windMod1)

                        val windGain = 0.14f + slot.primary * 0.11f
                        val whistleGain = windGain * 0.42f * state.windMod2
                        sampleL = state.bpBandL * windGain + state.bpBand2L * whistleGain + (rawSleetL - state.hpL) * sleetGain
                        sampleR = state.bpBandR * windGain + state.bpBand2R * whistleGain + (rawSleetR - state.hpR) * sleetGain
                    }

                    SoundType.RUSTLING_LEAVES -> {
                        state.windSampleCounter++
                        if (state.windSampleCounter >= counter72ms) {
                            state.windSampleCounter = 0
                            state.windTarget1 = 0.25f + nextUnitFloat() * 0.75f
                            state.windTarget2 = 0.20f + nextUnitFloat() * 0.80f
                        }
                        state.windMod1 += (state.windTarget1 - state.windMod1) * alphaLeavesMod1
                        state.windMod2 += (state.windTarget2 - state.windMod2) * alphaLeavesMod2

                        if (nextUnitFloat() < slot.coef2) {
                            val pan = nextUnitFloat()
                            val burst = 0.30f + nextUnitFloat() * 0.65f
                            state.crackleEnvL = (state.crackleEnvL + burst * (1f - pan * 0.65f)).coerceAtMost(1f)
                            state.crackleEnvR = (state.crackleEnvR + burst * (0.35f + pan * 0.65f)).coerceAtMost(1f)
                        }
                        state.crackleEnvL *= decayCrackleLeaves
                        state.crackleEnvR *= decayCrackleLeaves

                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.82f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.82f)
                        val f = slot.coef1
                        state.bpLowL += f * state.bpBandL
                        state.bpBandL += f * (pL - state.bpLowL - 0.55f * state.bpBandL)
                        state.bpLowR += f * state.bpBandR
                        state.bpBandR += f * (pR - state.bpLowR - 0.55f * state.bpBandR)

                        val swayL = 0.20f * (0.35f + 0.45f * state.windMod1 + 0.55f * state.crackleEnvL)
                        val swayR = 0.20f * (0.35f + 0.45f * state.windMod2 + 0.55f * state.crackleEnvR)
                        sampleL = state.bpBandL * swayL
                        sampleR = state.bpBandR * swayR
                    }

                    SoundType.POND_FROGS -> {
                        val frogActivity = slot.primary
                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        state.brownL = (state.brownL + pinkBrownStep * wL) / (1f + pinkBrownStep)
                        state.brownR = (state.brownR + pinkBrownStep * wR) / (1f + pinkBrownStep)
                        state.lpL += (state.brownL * brownRmsScale - state.lpL) * slot.coef1
                        state.lpR += (state.brownR * brownRmsScale - state.lpR) * slot.coef1
                        val waterGain = 0.38f + slot.secondary * 0.42f
                        val waterL = state.lpL * waterGain
                        val waterR = state.lpR * waterGain

                        var frogL = 0f
                        var frogR = 0f
                        if (frogActivity > 0.02f) {
                            if (state.eventActiveSamples > 0) {
                                val progress = 1f - (state.eventActiveSamples.toFloat() / state.eventTotalSamples.toFloat())
                                val bellEnv = fastSin(progress * PI)
                                val ribbitPulse = 0.55f + 0.45f * fastSin(progress * 10.0 * PI)
                                state.auxPhase1 += TWO_PI * state.auxFreq1 * invSampleRate
                                if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                                val rawCall = fastSin(state.auxPhase1) * 0.65f + fastSin(state.auxPhase1 * 2.0) * 0.25f
                                state.lp2L += (rawCall - state.lp2L) * alphaFrogLp
                                val callAmp = bellEnv * ribbitPulse * (0.08f + frogActivity * 0.09f)
                                val tone = state.lp2L * callAmp
                                frogL = tone * (1f - state.eventPan * 0.72f)
                                frogR = tone * (0.28f + state.eventPan * 0.72f)
                                state.eventActiveSamples--
                            } else if (state.subBurstRemaining > 0) {
                                state.subBurstCooldown--
                                if (state.subBurstCooldown <= 0) {
                                    state.subBurstRemaining--
                                    state.eventTotalSamples = (sampleRate * (0.14 + nextUnitFloat() * 0.07)).toInt().coerceAtLeast(1)
                                    state.eventActiveSamples = state.eventTotalSamples
                                    state.subBurstCooldown = (sampleRate * (0.18 + nextUnitFloat() * 0.14)).toInt().coerceAtLeast(1)
                                }
                            } else {
                                state.eventCooldown--
                                if (state.eventCooldown <= 0) {
                                    state.eventPan = 0.15f + nextUnitFloat() * 0.70f
                                    state.auxFreq1 = 98.0 + nextUnitFloat() * 68.0
                                    state.subBurstRemaining = 1 + nextIntBound(3)
                                    state.subBurstCooldown = 1
                                    val minPause = 2.6 - frogActivity * 1.8
                                    state.eventCooldown = (sampleRate * (minPause + nextUnitFloat() * 2.4)).toInt()
                                }
                            }
                        }

                        sampleL = waterL + frogL
                        sampleR = waterR + frogR
                    }

                    SoundType.SUMMER_CICADAS -> {
                        state.wavePhase += slot.doubleParam1
                        if (state.wavePhase >= TWO_PI) state.wavePhase -= TWO_PI
                        val pulseEnv = 0.42f + 0.58f * ((1f - fastCos(state.wavePhase)) * 0.5f)

                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.72f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.72f)

                        val f = slot.coef1
                        state.bpLowL += f * state.bpBandL
                        state.bpBandL += f * (pL - state.bpLowL - 0.30f * state.bpBandL)
                        state.bpLowR += f * state.bpBandR
                        state.bpBandR += f * (pR - state.bpLowR - 0.30f * state.bpBandR)

                        state.auxPhase1 += TWO_PI * 3380.0 * invSampleRate
                        state.auxPhase2 += TWO_PI * 3840.0 * invSampleRate
                        if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                        if (state.auxPhase2 >= TWO_PI) state.auxPhase2 -= TWO_PI
                        val shimmer = (fastSin(state.auxPhase1) + fastSin(state.auxPhase2)) * 0.014f * pulseEnv

                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        state.brownL = (state.brownL + pinkBrownStep * wL) / (1f + pinkBrownStep)
                        state.brownR = (state.brownR + pinkBrownStep * wR) / (1f + pinkBrownStep)

                        val cicadaGain = (0.08f + slot.secondary * 0.07f) * pulseEnv
                        val bGain = 0.38f * brownRmsScale
                        sampleL = state.brownL * bGain + state.bpBandL * cicadaGain + shimmer
                        sampleR = state.brownR * bGain + state.bpBandR * cicadaGain + shimmer
                    }

                    SoundType.HEARTBEAT -> {
                        val cycleSamples = slot.intParam1
                        if (state.cycleCounter == 0) {
                            state.auxEnv1 = 1f
                            state.auxFreq1 = 68.0
                        } else if (state.cycleCounter == slot.intParam2) {
                            state.auxEnv2 = 0.68f
                            state.auxFreq2 = 82.0
                        }
                        state.cycleCounter = (state.cycleCounter + 1) % cycleSamples

                        var thump = 0f
                        if (state.auxEnv1 > 0.0005f) {
                            state.auxFreq1 += (38.0 - state.auxFreq1) * (0.0008 * dtScale)
                            state.auxPhase1 += TWO_PI * state.auxFreq1 * invSampleRate
                            if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                            thump += fastSin(state.auxPhase1) * state.auxEnv1
                            state.auxEnv1 *= decayLub
                        }
                        if (state.auxEnv2 > 0.0005f) {
                            state.auxFreq2 += (45.0 - state.auxFreq2) * (0.0010 * dtScale)
                            state.auxPhase2 += TWO_PI * state.auxFreq2 * invSampleRate
                            if (state.auxPhase2 >= TWO_PI) state.auxPhase2 -= TWO_PI
                            thump += fastSin(state.auxPhase2) * state.auxEnv2
                            state.auxEnv2 *= decayDub
                        }
                        thump *= (0.28f + slot.secondary * 0.24f)

                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        val step = 0.016f * dtScaleF
                        state.brownL = (state.brownL + step * wL) / (1f + step)
                        state.brownR = (state.brownR + step * wR) / (1f + step)
                        state.lpL += (state.brownL * brownRmsScale - state.lpL) * alphaHeartbeatLp
                        state.lpR += (state.brownR * brownRmsScale - state.lpR) * alphaHeartbeatLp

                        val airGain = 0.14f + slot.secondary * 0.22f
                        sampleL = thump + state.lpL * airGain
                        sampleR = thump + state.lpR * airGain
                    }

                    SoundType.AIRPLANE_CABIN -> {
                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        val step = 0.025f * dtScaleF
                        state.brownL = (state.brownL + step * wL) / (1f + step)
                        state.brownR = (state.brownR + step * wR) / (1f + step)
                        state.lpL += (state.brownL * brownRmsScale - state.lpL) * slot.coef1
                        state.lpR += (state.brownR * brownRmsScale - state.lpR) * slot.coef1

                        val pL = nextPinkL(state, wL * 0.65f)
                        val pR = nextPinkR(state, wR * 0.65f)
                        state.lp2L += (pL - state.lp2L) * slot.coef2
                        state.lp2R += (pR - state.lp2R) * slot.coef2

                        state.motorPhase += slot.doubleParam1
                        if (state.motorPhase >= 2.0 * TWO_PI) state.motorPhase -= 2.0 * TWO_PI
                        val engine = (fastSin(state.motorPhase) * 0.026f + fastSin(state.motorPhase * 1.5) * 0.012f) *
                            (0.4f + slot.primary * 0.6f)

                        val rGain = 0.95f + slot.primary * 0.45f
                        val aGain = 0.06f + slot.secondary * 0.14f
                        sampleL = state.lpL * rGain + state.lp2L * aGain + engine
                        sampleR = state.lpR * rGain + state.lp2R * aGain + engine
                    }

                    SoundType.CAR_IN_RAIN -> {
                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        state.brownL = (state.brownL + brownStep * wL) / (1f + brownStep)
                        state.brownR = (state.brownR + brownStep * wR) / (1f + brownStep)
                        state.lpL += (state.brownL * brownRmsScale - state.lpL) * slot.coef1
                        state.lpR += (state.brownR * brownRmsScale - state.lpR) * slot.coef1

                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.72f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.72f)
                        state.lp2L += (pL - state.lp2L) * slot.coef2
                        state.lp2R += (pR - state.lp2R) * slot.coef2

                        if (nextUnitFloat() < slot.coef3) {
                            val pan = nextUnitFloat()
                            val amp = 0.035f + nextUnitFloat() * 0.055f
                            state.dropAmpL = amp * (1f - pan * 0.75f)
                            state.dropAmpR = amp * (0.25f + pan * 0.75f)
                            state.dropFreq = 620.0 + nextUnitFloat() * 880.0
                        }
                        val roadGain = 0.75f + slot.primary * 0.65f
                        val glassGain = 0.06f + slot.secondary * 0.16f
                        val baseL = state.lpL * roadGain + state.lp2L * glassGain
                        val baseR = state.lpR * roadGain + state.lp2R * glassGain

                        if (state.dropAmpL > 0.00015f || state.dropAmpR > 0.00015f) {
                            state.dropPhase += TWO_PI * state.dropFreq * invSampleRate
                            if (state.dropPhase >= TWO_PI) state.dropPhase -= TWO_PI
                            val drop = fastSin(state.dropPhase)
                            sampleL = baseL + drop * state.dropAmpL
                            sampleR = baseR + drop * state.dropAmpR
                            state.dropAmpL *= decayDropRoof
                            state.dropAmpR *= decayDropRoof
                        } else {
                            sampleL = baseL
                            sampleR = baseR
                        }
                    }

                    SoundType.SPACESHIP_HUM -> {
                        state.auxPhase1 += slot.doubleParam1
                        state.auxPhase2 += slot.doubleParam2
                        state.auxPhase3 += slot.doubleParam1 * 2.0
                        state.auxPhase4 += slot.doubleParam1 * 3.0 + TWO_PI * 0.2 * invSampleRate
                        if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                        if (state.auxPhase2 >= TWO_PI) state.auxPhase2 -= TWO_PI
                        if (state.auxPhase3 >= TWO_PI) state.auxPhase3 -= TWO_PI
                        if (state.auxPhase4 >= TWO_PI) state.auxPhase4 -= TWO_PI

                        val h2 = fastSin(state.auxPhase3) * 0.05f
                        val coreL = fastSin(state.auxPhase1) * 0.14f + h2
                        val coreR = fastSin(state.auxPhase2) * 0.14f + h2
                        val shimmer = fastSin(state.auxPhase4) * 0.045f * slot.secondary

                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        val step = 0.018f * dtScaleF
                        state.brownL = (state.brownL + step * wL) / (1f + step)
                        state.brownR = (state.brownR + step * wR) / (1f + step)
                        state.lpL += (state.brownL * brownRmsScale - state.lpL) * alphaSpaceshipLp
                        state.lpR += (state.brownR * brownRmsScale - state.lpR) * alphaSpaceshipLp

                        val cGain = 0.65f + slot.primary * 0.45f
                        sampleL = coreL * cGain + shimmer + state.lpL * 0.55f
                        sampleR = coreR * cGain + shimmer + state.lpR * 0.55f
                    }

                    SoundType.WASHING_MACHINE -> {
                        state.wavePhase += slot.doubleParam1
                        if (state.wavePhase >= TWO_PI) state.wavePhase -= TWO_PI
                        val swish = 0.35f + 0.65f * ((1f - fastCos(state.wavePhase)) * 0.5f)

                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.72f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.72f)
                        val f = slot.coef1
                        state.bpLowL += f * state.bpBandL
                        state.bpBandL += f * (pL - state.bpLowL - 0.55f * state.bpBandL)
                        state.bpLowR += f * state.bpBandR
                        state.bpBandR += f * (pR - state.bpLowR - 0.55f * state.bpBandR)

                        state.motorPhase += slot.doubleParam2
                        if (state.motorPhase >= TWO_PI) state.motorPhase -= TWO_PI
                        val drumHum = (fastSin(state.motorPhase) * 0.042f + fastSin(state.motorPhase * 2.0) * 0.016f) *
                            (0.4f + slot.secondary * 0.6f)

                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        state.brownL = (state.brownL + pinkBrownStep * wL) / (1f + pinkBrownStep)
                        state.brownR = (state.brownR + pinkBrownStep * wR) / (1f + pinkBrownStep)
                        state.lpL += (state.brownL * brownRmsScale - state.lpL) * slot.coef2
                        state.lpR += (state.brownR * brownRmsScale - state.lpR) * slot.coef2

                        val swishGain = 0.18f * swish
                        sampleL = state.bpBandL * swishGain + state.lpL * 0.85f + drumHum
                        sampleR = state.bpBandR * swishGain + state.lpR * 0.85f + drumHum
                    }

                    SoundType.CLOCK_TICK -> {
                        if (state.cycleCounter == 0) {
                            state.auxEnv1 = 1f
                            state.tickIsTock = !state.tickIsTock
                            state.auxFreq1 = if (state.tickIsTock) 640.0 else 790.0
                            state.auxFreq2 = if (state.tickIsTock) 300.0 else 360.0
                        }
                        state.cycleCounter = (state.cycleCounter + 1) % slot.intParam1

                        val pAir = (nextUnitFloat() - nextUnitFloat()) * 0.008f
                        if (state.auxEnv1 > 0.0002f) {
                            state.auxPhase1 += TWO_PI * state.auxFreq1 * invSampleRate
                            state.auxPhase2 += TWO_PI * state.auxFreq2 * invSampleRate
                            if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                            if (state.auxPhase2 >= TWO_PI) state.auxPhase2 -= TWO_PI

                            val rawTick = (fastSin(state.auxPhase1) * 0.55f + fastSin(state.auxPhase2) * 0.45f) * state.auxEnv1
                            state.auxEnv1 *= decayTick

                            state.lpL += (rawTick - state.lpL) * slot.coef1
                            state.lpR += (rawTick - state.lpR) * slot.coef1

                            val panBias = if (state.tickIsTock) 0.56f else 0.44f
                            sampleL = state.lpL * (0.48f * (1.15f - panBias)) + pAir
                            sampleR = state.lpR * (0.48f * (0.15f + panBias)) + pAir
                        } else {
                            state.auxEnv1 = 0f
                            sampleL = pAir
                            sampleR = pAir
                        }
                    }

                    SoundType.PELLET_STOVE -> {
                        val blowerHumLevel = slot.primary
                        val pelletDropRate = slot.secondary

                        val wL = nextSignedFloat()
                        val wR = nextSignedFloat()
                        val step = 0.021f * dtScaleF
                        state.brownL = (state.brownL + step * wL) / (1f + step)
                        state.brownR = (state.brownR + step * wR) / (1f + step)
                        state.lpL += (state.brownL * brownRmsScale - state.lpL) * alphaPelletLp1
                        state.lpR += (state.brownR * brownRmsScale - state.lpR) * alphaPelletLp1

                        val pL = nextPinkL(state, wL * 0.45f)
                        val pR = nextPinkR(state, wR * 0.45f)
                        state.lp2L += (pL - state.lp2L) * alphaPelletLp2
                        state.lp2R += (pR - state.lp2R) * alphaPelletLp2

                        if (nextUnitFloat() < 0.00028f * probScale) {
                            val pan = nextUnitFloat()
                            val burst = 0.16f + nextUnitFloat() * 0.25f
                            state.crackleEnvL = burst * (1f - pan * 0.6f)
                            state.crackleEnvR = burst * (0.4f + pan * 0.6f)
                        }
                        state.crackleEnvL *= decayCracklePellet
                        state.crackleEnvR *= decayCracklePellet
                        val fireL = state.lpL * 0.88f + state.lp2L * 0.10f + wL * state.crackleEnvL * 0.07f
                        val fireR = state.lpR * 0.88f + state.lp2R * 0.10f + wR * state.crackleEnvR * 0.07f

                        state.cycleCounter = (state.cycleCounter + 1) % augerCycleSamples
                        val targetAugerEnv = if (state.cycleCounter < augerActiveSamples) 1f else 0f
                        state.auxEnv1 += (targetAugerEnv - state.auxEnv1) * alphaPelletAuger

                        state.motorPhase += slot.doubleParam1
                        if (state.motorPhase >= 5.0 * TWO_PI) state.motorPhase -= 5.0 * TWO_PI
                        val steadyFanHum = fastSin(state.motorPhase * 0.6) * 0.015f * (0.25f + blowerHumLevel * 0.55f)
                        val periodicAugerHum = if (state.auxEnv1 > 0.001f) {
                            (fastSin(state.motorPhase) * 0.042f + fastSin(state.motorPhase * 2.0) * 0.018f) *
                                state.auxEnv1 * (0.15f + blowerHumLevel * 0.85f)
                        } else {
                            0f
                        }

                        if (pelletDropRate > 0.02f) {
                            if (state.subBurstRemaining > 0) {
                                state.subBurstCooldown--
                                if (state.subBurstCooldown <= 0) {
                                    state.subBurstRemaining--
                                    val pan = 0.25f + nextUnitFloat() * 0.50f
                                    val amp = 0.09f + nextUnitFloat() * 0.11f
                                    state.dropAmpL = amp * (1f - pan * 0.65f)
                                    state.dropAmpR = amp * (0.35f + pan * 0.65f)
                                    state.dropFreq = 980.0 + nextUnitFloat() * 1150.0
                                    state.drop2AmpL = state.dropAmpL * 0.45f
                                    state.drop2AmpR = state.dropAmpR * 0.45f
                                    state.drop2Freq = state.dropFreq * 1.68
                                    state.subBurstCooldown = (sampleRate * (0.065 + nextUnitFloat() * 0.11)).toInt().coerceAtLeast(1)
                                }
                            } else {
                                state.eventCooldown--
                                if (state.eventCooldown <= 0) {
                                    state.subBurstRemaining = 1 + nextIntBound(3)
                                    state.subBurstCooldown = 1
                                    val minWait = 3.2 - pelletDropRate * 2.2
                                    state.eventCooldown = (sampleRate * (minWait + nextUnitFloat() * 2.6)).toInt()
                                }
                            }
                        }

                        var clinkL = 0f
                        var clinkR = 0f
                        if (state.dropAmpL > 0.00015f || state.dropAmpR > 0.00015f ||
                            state.drop2AmpL > 0.00015f || state.drop2AmpR > 0.00015f
                        ) {
                            state.dropPhase += TWO_PI * state.dropFreq * invSampleRate
                            state.drop2Phase += TWO_PI * state.drop2Freq * invSampleRate
                            if (state.dropPhase >= TWO_PI) state.dropPhase -= TWO_PI
                            if (state.drop2Phase >= TWO_PI) state.drop2Phase -= TWO_PI
                            val s1 = fastSin(state.dropPhase)
                            val s2 = fastSin(state.drop2Phase)
                            val pelletTink = s1 * 0.72f + s2 * 0.28f
                            clinkL = pelletTink * state.dropAmpL + s2 * state.drop2AmpL * 0.4f
                            clinkR = pelletTink * state.dropAmpR + s2 * state.drop2AmpR * 0.4f
                            state.dropAmpL *= decayDropPellet1
                            state.dropAmpR *= decayDropPellet1
                            state.drop2AmpL *= decayDropPellet2
                            state.drop2AmpR *= decayDropPellet2
                        }

                        val humTotal = steadyFanHum + periodicAugerHum
                        sampleL = fireL + humTotal + clinkL
                        sampleR = fireR + humTotal + clinkR
                    }

                    SoundType.SINGING_BOWL -> {
                        state.eventCooldown--
                        if (state.eventCooldown <= 0) {
                            val noteIdx = nextIntBound(4)
                            state.auxFreq1 = when (noteIdx) {
                                0 -> 216.0
                                1 -> 243.0
                                2 -> 270.0
                                else -> 288.0
                            }
                            state.auxEnv2 = 1f
                            state.eventPan = 0.30f + nextUnitFloat() * 0.40f
                            val intervalSec = 13.0 - slot.primary * 7.5
                            state.eventCooldown = (sampleRate * (intervalSec + nextUnitFloat() * 3.0)).toInt()
                        }

                        if (state.auxEnv2 > 0.01f) {
                            state.auxEnv1 += (1f - state.auxEnv1) * alphaBowlAttack
                            if (state.auxEnv1 >= 0.94f) {
                                state.auxEnv2 = 0f
                            }
                        } else {
                            state.auxEnv1 *= slot.coef1
                        }

                        if (state.auxEnv1 > 0.0001f || state.auxEnv2 > 0.01f) {
                            state.auxPhase1 += TWO_PI * state.auxFreq1 * invSampleRate
                            state.auxPhase2 += TWO_PI * (state.auxFreq1 * 2.756) * invSampleRate
                            state.auxPhase3 += TWO_PI * (state.auxFreq1 * 5.404) * invSampleRate
                            state.auxPhase4 += TWO_PI * 1.4 * invSampleRate
                            if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                            if (state.auxPhase2 >= TWO_PI) state.auxPhase2 -= TWO_PI
                            if (state.auxPhase3 >= TWO_PI) state.auxPhase3 -= TWO_PI
                            if (state.auxPhase4 >= TWO_PI) state.auxPhase4 -= TWO_PI

                            val shimmer = 0.88f + 0.12f * fastSin(state.auxPhase4)
                            val overtoneFade = (state.auxEnv1 * state.auxEnv1).coerceIn(0f, 1f)
                            val tone = (fastSin(state.auxPhase1) * 0.24f * state.auxEnv1 +
                                fastSin(state.auxPhase2) * 0.065f * overtoneFade +
                                fastSin(state.auxPhase3) * 0.022f * overtoneFade) * shimmer

                            sampleL = tone * (1.08f - state.eventPan * 0.24f)
                            sampleR = tone * (0.84f + state.eventPan * 0.24f)
                        }
                    }

                    SoundType.WIND_CHIMES -> {
                        val pL = nextPinkL(state, (nextUnitFloat() - nextUnitFloat()) * 0.5f)
                        val pR = nextPinkR(state, (nextUnitFloat() - nextUnitFloat()) * 0.5f)
                        state.lpL += (pL - state.lpL) * alphaWindChimesAir
                        state.lpR += (pR - state.lpR) * alphaWindChimesAir

                        state.eventCooldown--
                        if (state.eventCooldown <= 0) {
                            val note = when (nextIntBound(6)) {
                                0 -> 523.25
                                1 -> 587.33
                                2 -> 659.25
                                3 -> 783.99
                                4 -> 880.0
                                else -> 1046.50
                            }
                            val pan = 0.15f + nextUnitFloat() * 0.70f
                            val amp = 0.09f + nextUnitFloat() * 0.08f
                            if (state.auxEnv1 <= state.auxEnv2) {
                                state.auxFreq1 = note
                                state.auxEnv1 = amp
                                state.dropAmpL = 1f - pan * 0.65f
                                state.dropAmpR = 0.35f + pan * 0.65f
                            } else {
                                state.auxFreq2 = note
                                state.auxEnv2 = amp
                                state.drop2AmpL = 1f - pan * 0.65f
                                state.drop2AmpR = 0.35f + pan * 0.65f
                            }
                            val minGap = 2.8 - slot.primary * 2.1
                            state.eventCooldown = (sampleRate * (minGap + nextUnitFloat() * 1.9)).toInt()
                        }

                        var outL = state.lpL * 0.09f
                        var outR = state.lpR * 0.09f
                        val overtoneGain = 0.10f + slot.secondary * 0.16f

                        if (state.auxEnv1 > 0.0001f) {
                            state.auxPhase1 += TWO_PI * state.auxFreq1 * invSampleRate
                            state.auxPhase2 += TWO_PI * (state.auxFreq1 * 2.003) * invSampleRate
                            if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                            if (state.auxPhase2 >= TWO_PI) state.auxPhase2 -= TWO_PI
                            val voice1 = (fastSin(state.auxPhase1) * 0.78f + fastSin(state.auxPhase2) * overtoneGain) * state.auxEnv1
                            outL += voice1 * state.dropAmpL
                            outR += voice1 * state.dropAmpR
                            state.auxEnv1 *= decayChimeWind
                        }
                        if (state.auxEnv2 > 0.0001f) {
                            state.auxPhase3 += TWO_PI * state.auxFreq2 * invSampleRate
                            state.auxPhase4 += TWO_PI * (state.auxFreq2 * 2.002) * invSampleRate
                            if (state.auxPhase3 >= TWO_PI) state.auxPhase3 -= TWO_PI
                            if (state.auxPhase4 >= TWO_PI) state.auxPhase4 -= TWO_PI
                            val voice2 = (fastSin(state.auxPhase3) * 0.78f + fastSin(state.auxPhase4) * overtoneGain) * state.auxEnv2
                            outL += voice2 * state.drop2AmpL
                            outR += voice2 * state.drop2AmpR
                            state.auxEnv2 *= decayChimeWind
                        }

                        sampleL = outL
                        sampleR = outR
                    }

                    SoundType.WARM_DRONE_PAD -> {
                        state.wavePhase += slot.doubleParam1
                        if (state.wavePhase >= TWO_PI) state.wavePhase -= TWO_PI
                        val breath = (1f - slot.primary * 0.48f) + slot.primary * 0.48f * ((1f - fastCos(state.wavePhase)) * 0.5f)

                        state.auxPhase1 += TWO_PI * 110.0 * invSampleRate
                        state.auxPhase2 += TWO_PI * 164.81 * invSampleRate
                        state.auxPhase3 += TWO_PI * 220.4 * invSampleRate
                        state.auxPhase4 += TWO_PI * 219.6 * invSampleRate
                        state.auxPhase5 += TWO_PI * 246.94 * invSampleRate
                        state.auxPhase6 += TWO_PI * 329.63 * invSampleRate
                        if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                        if (state.auxPhase2 >= TWO_PI) state.auxPhase2 -= TWO_PI
                        if (state.auxPhase3 >= TWO_PI) state.auxPhase3 -= TWO_PI
                        if (state.auxPhase4 >= TWO_PI) state.auxPhase4 -= TWO_PI
                        if (state.auxPhase5 >= TWO_PI) state.auxPhase5 -= TWO_PI
                        if (state.auxPhase6 >= TWO_PI) state.auxPhase6 -= TWO_PI

                        val common = fastSin(state.auxPhase1) * 0.12f +
                            fastSin(state.auxPhase2) * 0.08f +
                            (fastSin(state.auxPhase5) * 0.045f + fastSin(state.auxPhase6) * 0.03f) * slot.secondary
                        val rawL = common + fastSin(state.auxPhase3) * 0.06f
                        val rawR = common + fastSin(state.auxPhase4) * 0.06f

                        state.lpL += (rawL - state.lpL) * slot.coef1
                        state.lpR += (rawR - state.lpR) * slot.coef1

                        sampleL = state.lpL * breath
                        sampleR = state.lpR * breath
                    }

                    SoundType.BINAURAL_BEATS -> {
                        state.currentFreqL += (slot.binauralLeft - state.currentFreqL) * alphaBinauralFreq
                        state.currentFreqR += (slot.binauralRight - state.currentFreqR) * alphaBinauralFreq

                        state.phaseL += TWO_PI * state.currentFreqL * invSampleRate
                        state.phaseR += TWO_PI * state.currentFreqR * invSampleRate
                        if (state.phaseL >= TWO_PI) state.phaseL -= TWO_PI
                        if (state.phaseR >= TWO_PI) state.phaseR -= TWO_PI

                        sampleL = fastSin(state.phaseL) * 0.30f
                        sampleR = fastSin(state.phaseR) * 0.30f
                    }

                    SoundType.LOCAL_AUDIO -> Unit
                }

                val driftGain = if (organicDrift && slot.type != SoundType.BINAURAL_BEATS) {
                    state.driftPhase += state.driftSpeed
                    if (state.driftPhase >= TWO_PI) state.driftPhase -= TWO_PI
                    1f - 0.18f * ((1f - fastCos(state.driftPhase)) * 0.5f)
                } else {
                    1f
                }

                val breathMul = if (slot.breathSync) smoothedBreathGain else 1f
                val layerAmp = state.smoothedGain * driftGain * breathMul
                mixL += sampleL * layerAmp * state.smoothedPanGainL
                mixR += sampleR * layerAmp * state.smoothedPanGainR
            }

            if (chimeEnv > 0.0002f) {
                chimePhase1 += chimeInc1
                chimePhase2 += chimeInc2
                if (chimePhase1 >= TWO_PI) chimePhase1 -= TWO_PI
                if (chimePhase2 >= TWO_PI) chimePhase2 -= TWO_PI
                val chimeSample = (fastSin(chimePhase1) * 0.78f + fastSin(chimePhase2) * 0.22f) * chimeEnv
                chimeEnv *= decayChimeCue
                mixL += chimeSample
                mixR += chimeSample
            } else {
                chimeEnv = 0f
            }

            val shapedL: Float
            val shapedR: Float
            if (useWarmth) {
                masterLpL += (mixL - masterLpL) * warmthAlpha
                masterLpR += (mixR - masterLpR) * warmthAlpha
                shapedL = masterLpL
                shapedR = masterLpR
            } else {
                masterLpL = mixL
                masterLpR = mixR
                shapedL = mixL
                shapedR = mixR
            }

            val scaledL = shapedL * smoothedMasterGain
            val scaledR = shapedR * smoothedMasterGain
            val limitedL = fastSoftClip(scaledL)
            val limitedR = fastSoftClip(scaledR)

            val pcmL = (limitedL * 32767f).toInt().coerceIn(-32767, 32767).toShort()
            val pcmR = (limitedR * 32767f).toInt().coerceIn(-32767, 32767).toShort()

            val baseIdx = i * 2
            outBuffer[baseIdx] = pcmL
            outBuffer[baseIdx + 1] = pcmR
        }
    }

    private fun nextPinkL(s: LayerDspState, white: Float): Float {
        s.b0L = 0.99886f * s.b0L + white * 0.0555179f
        s.b1L = 0.99332f * s.b1L + white * 0.0750759f
        s.b2L = 0.96900f * s.b2L + white * 0.1538520f
        s.b3L = 0.86650f * s.b3L + white * 0.3104856f
        s.b4L = 0.55000f * s.b4L + white * 0.5329522f
        s.b5L = -0.7616f * s.b5L - white * 0.0168980f
        val pink = s.b0L + s.b1L + s.b2L + s.b3L + s.b4L + s.b5L + s.b6L + white * 0.5362f
        s.b6L = white * 0.115926f
        return pink * 0.18f
    }

    private fun nextPinkR(s: LayerDspState, white: Float): Float {
        s.b0R = 0.99886f * s.b0R + white * 0.0555179f
        s.b1R = 0.99332f * s.b1R + white * 0.0750759f
        s.b2R = 0.96900f * s.b2R + white * 0.1538520f
        s.b3R = 0.86650f * s.b3R + white * 0.3104856f
        s.b4R = 0.55000f * s.b4R + white * 0.5329522f
        s.b5R = -0.7616f * s.b5R - white * 0.0168980f
        val pink = s.b0R + s.b1R + s.b2R + s.b3R + s.b4R + s.b5R + s.b6R + white * 0.5362f
        s.b6R = white * 0.115926f
        return pink * 0.18f
    }
}
