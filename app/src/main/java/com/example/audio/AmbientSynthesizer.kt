package com.example.audio

import com.example.model.SoundLayer
import com.example.model.SoundType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Real-time stereo PCM synthesizer for color noises, 80+ procedural nature/cozy/meditative
 * soundscapes, multi-stage distant thunder, and stereo-separated binaural beats.
 *
 * Uses a 24 kHz power-efficient default sample rate (with automatic rate-compensated
 * filter/decay coefficients), L1-resident slot-major sub-block rendering (256 frames),
 * compact per-voice DSP methods (unlocking full C2/ART native compilation), pre-computed
 * sine LUT, inline XorShift32 PRNG, and Padé soft-clipping to minimize overnight CPU draw.
 */
class AmbientSynthesizer(
    val sampleRate: Int = SAMPLE_RATE
) {
    companion object {
        const val SAMPLE_RATE = 24000
        internal const val SUB_BLOCK_SIZE = 256
        private const val TWO_PI = DspMath.TWO_PI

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
            val decayStep = exp(-4.2 / sampleRate.toDouble())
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
                val toneL = (DspMath.fastSin(phase1) * 0.72f + DspMath.fastSin(phase2) * 0.20f + DspMath.fastSin(phase3) * 0.08f) * env
                val toneR = (DspMath.fastSin(phase1 + 0.08) * 0.72f + DspMath.fastSin(phase2 - 0.12) * 0.20f + DspMath.fastSin(phase3) * 0.08f) * env
                out[i * 2] = (toneL * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                out[i * 2 + 1] = (toneR * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            return out
        }
    }

    private val voices = AmbientDspVoices(sampleRate)
    private val sleepVoices = SleepDspVoices(sampleRate)
    private val classicVoices = ClassicAmbientVoices(sampleRate, voices)
    private val dtScale = voices.dtScale
    private val probScale = voices.probScale

    private val dtScaleMinus1 = (dtScale - 1.0).toFloat()
    private val dtScaleQuad = (0.5f * dtScaleMinus1 * (dtScaleMinus1 - 1f))

    private fun scaleAlpha(alpha44100: Float): Float =
        DspMath.scaleAlpha(alpha44100, sampleRate, dtScale)

    private fun scaleAlphaFast(alpha44100: Float): Float {
        if (sampleRate == 44100) return alpha44100
        val a = alpha44100.coerceIn(0f, 0.95f)
        val oneMinusA = 1f - a
        val powPart = (1f - a * dtScaleMinus1 + a * a * dtScaleQuad).coerceIn(0.04f, 1f)
        return (1f - oneMinusA * powPart).coerceIn(0.0001f, 0.96f)
    }

    private fun scaleDecay(decay44100: Float): Float =
        DspMath.scaleDecay(decay44100, sampleRate, dtScale)

    internal fun scaleAlphaFastInline(alpha44100: Float): Float = scaleAlphaFast(alpha44100)

    private val decayDropRain = scaleDecay(0.9922f)
    private val decayChimeWind = scaleDecay(0.999938f)
    private val decayChimeCue = scaleDecay(0.99990f)
    private val layerGainCoeff = scaleAlpha(0.0025f)
    private val doubleGapSamples = (sampleRate * 0.16).toInt().coerceAtLeast(1)

    private val layerStates = HashMap<String, LayerDspState>(24)
    private val activeIdScratch = HashSet<String>(24)
    private val renderSlots = ArrayList<RenderSlot>(24)
    private val pairScratch = FloatArray(2)

    // Reusable L1-resident sub-block buffers (4 × 1 KB = 4 KB total, zero per-block heap churn)
    private val layerBufL = FloatArray(SUB_BLOCK_SIZE)
    private val layerBufR = FloatArray(SUB_BLOCK_SIZE)
    private val mixBufL = FloatArray(SUB_BLOCK_SIZE)
    private val mixBufR = FloatArray(SUB_BLOCK_SIZE)

    private var rngState: Int = ((System.nanoTime().toInt() xor System.identityHashCode(this) xor 0x5F3759DF) or 1)
    private var smoothedMasterGain = 0f
    private var smoothedBreathGain = 1f
    private var masterLpL = 0f
    private var masterLpR = 0f
    private var lastWarmthInput = -1f
    private var cachedWarmthAlpha = 1f

    @Volatile
    private var pendingChimeHz = 0.0
    @Volatile
    private var pendingPreviewLayerId: String? = null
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

    internal fun nextUnitInline(): Float = nextUnitFloat()
    internal fun nextSignedInline(): Float = nextSignedFloat()
    internal fun nextIntInline(bound: Int): Int = nextIntBound(bound)
    internal fun setRngSeedForTest(seed: Int) {
        rngState = if (seed == 0) 0x5F3759DF else seed
    }
    internal fun nextPinkLInline(s: LayerDspState, white: Float): Float = nextPinkL(s, white)
    internal fun nextPinkRInline(s: LayerDspState, white: Float): Float = nextPinkR(s, white)
    internal fun nextOrganicWait(meanSec: Double, minSec: Double, maxSec: Double): Double {
        val lo = minSec.coerceAtLeast(0.05)
        val hi = maxSec.coerceAtLeast(lo + 0.1)
        val m = meanSec.coerceIn(lo + 0.05, hi)
        val u = nextUnitFloat().toDouble().coerceIn(0.004, 0.996)
        return (lo + (m - lo) * (-kotlin.math.ln(u))).coerceIn(lo, hi)
    }

    fun reset() {
        layerStates.clear()
        renderSlots.clear()
        smoothedMasterGain = 0f
        smoothedBreathGain = 1f
        masterLpL = 0f
        masterLpR = 0f
        chimeEnv = 0f
        pendingChimeHz = 0.0
        pendingPreviewLayerId = null
    }

    fun triggerChimeCue(pitchHz: Double = 528.0) {
        pendingChimeHz = pitchHz.coerceIn(220.0, 1200.0)
    }

    /**
     * Immediately triggers a one-shot acoustic preview event (e.g., thunder roll,
     * singing bowl strike, wind chime, temple bell, cave drip, pellet burst, clock tick)
     * on the given layer during the next rendered audio block. Lock-free and thread-safe.
     */
    fun triggerLayerPreview(layerId: String) {
        pendingPreviewLayerId = layerId
    }

    private fun assignPanGains(slot: RenderSlot, type: SoundType, pan: Float) {
        if (type == SoundType.BINAURAL_BEATS) {
            slot.targetPanGainL = 1f
            slot.targetPanGainR = 1f
            return
        }
        val p = pan.coerceIn(-1f, 1f)
        if (abs(p) < 0.005f) {
            slot.targetPanGainL = 1f
            slot.targetPanGainR = 1f
            return
        }
        val angle = (p + 1f) * (PI / 4.0)
        slot.targetPanGainL = (cos(angle) * 1.41421356237).toFloat().coerceIn(0f, 1.42f)
        slot.targetPanGainR = (sin(angle) * 1.41421356237).toFloat().coerceIn(0f, 1.42f)
    }

    private fun createLayerState(layer: SoundLayer): LayerDspState {
        val periodSec = 24.0 + nextUnitFloat() * 38.0
        return LayerDspState().apply {
            initialized = true
            currentFreqL = layer.binaural.leftHz.toDouble()
            currentFreqR = layer.binaural.rightHz.toDouble()
            // True runtime randomization so sounds start at different times on every launch
            wavePhase = nextUnitFloat() * TWO_PI
            wavePhase2 = nextUnitFloat() * TWO_PI
            swellModPhase = nextUnitFloat() * TWO_PI
            swellSpeedMul = 0.86 + nextUnitFloat() * 0.28
            swellHeightMul = 0.82 + nextUnitFloat() * 0.34
            driftPhase = nextUnitFloat() * TWO_PI
            driftSpeed = TWO_PI / (sampleRate * periodSec)
            lastThunderPan = nextUnitFloat()
            thunderCooldown = (sampleRate * (1.2 + nextUnitFloat() * 4.3)).toInt()
            chirpCooldown = (sampleRate * (0.35 + nextUnitFloat() * 2.4)).toInt()
            chirp2Cooldown = (sampleRate * (1.1 + nextUnitFloat() * 3.6)).toInt()
            eventCooldown = when (layer.type) {
                SoundType.SINGING_BOWL, SoundType.TEMPLE_BELLS ->
                    (sampleRate * (0.08 + nextUnitFloat() * 0.14)).toInt().coerceAtLeast(1)
                SoundType.WIND_CHIMES ->
                    (sampleRate * (0.12 + nextUnitFloat() * 0.45)).toInt().coerceAtLeast(1)
                SoundType.CAVE_DRIPPING, SoundType.POND_FROGS, SoundType.PELLET_STOVE ->
                    (sampleRate * (0.20 + nextUnitFloat() * 1.6)).toInt().coerceAtLeast(1)
                SoundType.SAILING_BOAT ->
                    (sampleRate * (1.2 + nextUnitFloat() * 4.5)).toInt().coerceAtLeast(1)
                else -> (sampleRate * (0.25 + nextUnitFloat() * 1.4)).toInt().coerceAtLeast(1)
            }
            augerTargetSamples = (sampleRate * (1.8 + nextUnitFloat() * 2.0)).toInt()
            augerCycleLength = augerTargetSamples + (sampleRate * (6.5 + nextUnitFloat() * 9.5)).toInt()
            cycleCounter = (nextUnitFloat() * (augerCycleLength * 0.4f)).toInt()
            augerPitchMul = 0.94 + nextUnitFloat() * 0.14
            railNextCycleSamples = (sampleRate * (1.1 + nextUnitFloat() * 1.0)).toInt().coerceAtLeast(sampleRate / 2)
            railNextGapSamples = (doubleGapSamples * (0.88 + nextUnitFloat() * 0.24)).toInt().coerceAtLeast(1)
            hrvPhase = nextUnitFloat() * TWO_PI
            currentCycleSamples = sampleRate
            currentDubOffset = (sampleRate * 0.23).toInt()
            dropDecay = decayDropRain
            drop2Decay = decayDropRain
            drop3Decay = decayDropRain
            chimeGustEnv = 0.30f + nextUnitFloat() * 0.35f
            chimeGustTarget = 0.25f + nextUnitFloat() * 0.55f
            chimeDecay1 = decayChimeWind
            chimeDecay2 = decayChimeWind
            chimeDecay3 = decayChimeWind
            chimeDecay4 = decayChimeWind
            strikeDecay = scaleDecay(0.999983f)
            if (layer.type == SoundType.GLASS_HARP) {
                val pairIdx = nextIntBound(4)
                val f1 = when (pairIdx) { 0 -> 293.66; 1 -> 349.23; 2 -> 392.0; else -> 329.63 }
                val f2 = when (pairIdx) { 0 -> 440.0; 1 -> 523.25; 2 -> 587.33; else -> 493.88 }
                auxFreq1 = f1; auxTargetFreq1 = f1
                auxFreq2 = f2; auxTargetFreq2 = f2
            }
            when (layer.type) {
                SoundType.RAIN,
                SoundType.RAIN_ON_TENT,
                SoundType.HEAVY_DOWNPOUR,
                SoundType.THUNDERSTORM,
                SoundType.STEAM_RADIATOR -> {
                    val base1 = 0.88f + nextUnitFloat() * 0.16f
                    val base2 = 0.88f + nextUnitFloat() * 0.16f
                    windMod1 = base1; windTarget1 = base1
                    windMod2 = base2; windTarget2 = base2
                }
                else -> Unit
            }
            cricketPitch1 = 3450.0 + nextUnitFloat() * 620.0
            cricketPitch2 = 3850.0 + nextUnitFloat() * 680.0
            if (sleepVoices.handles(layer.type)) {
                sleepVoices.initState(layer.type, this, this@AmbientSynthesizer)
            }
        }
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
        assignPanGains(slot, type, pan)
        if (!state.panInitialized) {
            state.smoothedPanGainL = slot.targetPanGainL
            state.smoothedPanGainR = slot.targetPanGainR
            state.panInitialized = true
        }
        slot.primary = primary.coerceIn(0f, 1f)
        slot.secondary = secondary.coerceIn(0f, 1f)
        slot.binauralLeft = binauralLeft.coerceIn(40.0, 600.0)
        slot.binauralRight = binauralRight.coerceIn(40.0, 600.0)
        if (state.previewPending) {
            state.previewPending = false
            slot.previewRequested = true
        } else {
            slot.previewRequested = false
        }

        if ((type == SoundType.DISTANT_THUNDER || type == SoundType.THUNDERSTORM) &&
            state.lastType == type &&
            state.lastSecondary <= 0.01f &&
            slot.secondary > 0.01f
        ) {
            state.thunderCooldown = (sampleRate * (0.35 + nextUnitFloat() * 1.15)).toInt()
        }

        state.lastType = type
        state.lastPrimary = slot.primary
        state.lastSecondary = slot.secondary
        state.lastBinauralLeft = slot.binauralLeft
        state.lastBinauralRight = slot.binauralRight
        state.lastPan = pan
        state.lastBreathSync = breathSync

        when (type) {
            SoundType.WHITE_NOISE -> slot.coef1 = scaleAlpha(0.08f + slot.primary * 0.78f)
            SoundType.PINK_NOISE -> slot.coef1 = scaleAlpha(0.10f + slot.primary * 0.80f)
            SoundType.BROWN_NOISE -> slot.coef1 = scaleAlpha(0.06f + slot.primary * 0.55f)
            SoundType.BLUE_NOISE -> slot.coef1 = scaleAlpha(0.35f + slot.primary * 0.55f)
            SoundType.VIOLET_NOISE -> slot.coef1 = scaleAlpha(0.42f + slot.primary * 0.48f)
            SoundType.GRAY_NOISE -> slot.coef1 = scaleAlpha(0.35f + slot.primary * 0.55f)
            SoundType.GREEN_NOISE -> slot.coef1 = (2.0 * sin(PI * (360f + slot.primary * 360f) / sampleRate)).toFloat()
            SoundType.RAIN -> {
                val intensity = slot.primary.coerceAtLeast(0.1f)
                slot.primary = intensity
                slot.coef1 = scaleAlpha(0.18f + intensity * 0.45f)
                slot.coef2 = (0.00024f + slot.secondary * 0.00105f) * probScale
            }
            SoundType.LIGHT_RAIN -> {
                val mist = slot.primary.coerceAtLeast(0.1f)
                slot.primary = mist
                slot.coef1 = scaleAlpha(0.14f + mist * 0.25f)
                slot.coef2 = (0.00020f + slot.secondary * 0.00110f) * probScale
            }
            SoundType.DISTANT_THUNDER -> {
                val rainIntensity = slot.primary.coerceAtLeast(0.1f)
                slot.primary = rainIntensity
                slot.coef1 = scaleAlpha(0.16f + rainIntensity * 0.34f)
            }
            SoundType.OCEAN_WAVES -> slot.doubleParam1 = TWO_PI / (sampleRate * (14.0 - slot.primary * 7.5))
            SoundType.FLOWING_STREAM -> {
                val flowSpeed = slot.primary.coerceAtLeast(0.1f)
                slot.primary = flowSpeed
                slot.coef1 = (2.0 * sin(PI * (420f + flowSpeed * 380f) / sampleRate)).toFloat()
                slot.coef2 = (0.00060f + slot.secondary * 0.0017f) * probScale
                slot.coef3 = (0.00040f + slot.secondary * 0.0012f) * probScale
            }
            SoundType.WIND -> {
                slot.coef1 = 190f + (1f - slot.secondary) * 210f
                slot.coef2 = 0.22f + slot.primary * 0.35f
                slot.coef3 = 0.34f - slot.primary * 0.12f
            }
            SoundType.NIGHT_AMBIENCE -> slot.coef1 = scaleAlpha(0.04f + slot.secondary * 0.12f)
            SoundType.FIRE -> {
                slot.coef1 = scaleAlpha(0.04f + slot.secondary * 0.18f)
                slot.coef2 = (0.00014f + slot.primary * 0.00095f) * probScale
                slot.coef3 = (0.000045f + slot.primary * 0.00028f) * probScale
            }
            SoundType.FAN_HUM -> {
                slot.coef1 = scaleAlpha(0.06f + slot.primary * 0.22f)
                slot.doubleParam1 = TWO_PI * (52.0 + slot.primary * 18.0) / sampleRate
                slot.doubleParam2 = TWO_PI * (6.5 + slot.primary * 5.0) / sampleRate
            }
            SoundType.TRAIN_CABIN -> {
                slot.coef1 = scaleAlpha(0.045f + (1f - slot.secondary) * 0.14f)
                slot.intParam1 = (sampleRate * (2.2 - slot.primary * 1.1)).toInt().coerceAtLeast(sampleRate / 2)
            }
            SoundType.RAIN_ON_ROOF -> {
                slot.coef1 = scaleAlpha(0.06f + (1f - slot.primary) * 0.24f)
                slot.coef2 = (2.0 * sin(PI * (190.0 + (1.0 - slot.primary) * 90.0) / sampleRate)).toFloat()
                slot.coef3 = (0.00032f + (1f - slot.primary * 0.4f) * 0.00065f) * probScale
            }
            SoundType.HEAVY_DOWNPOUR -> {
                val intensity = slot.primary.coerceAtLeast(0.1f)
                slot.primary = intensity
                slot.coef1 = scaleAlpha(0.26f + intensity * 0.46f)
                slot.coef2 = (0.0008f + intensity * 0.0016f) * probScale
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
                slot.coef1 = (2.0 * sin(PI * (1350f + slot.secondary * 1350f) / sampleRate)).toFloat()
                slot.coef2 = (0.00028f + slot.primary * 0.00105f) * probScale
            }
            SoundType.POND_FROGS -> slot.coef1 = scaleAlpha(0.045f + slot.secondary * 0.14f)
            SoundType.SUMMER_CICADAS -> {
                val swellHz = 0.20 + slot.primary * 0.45
                slot.doubleParam1 = TWO_PI * swellHz / sampleRate
                slot.doubleParam2 = TWO_PI * (swellHz * 0.67) / sampleRate
                slot.coef1 = (2.0 * sin(PI * (2850f + slot.secondary * 950f) / sampleRate)).toFloat()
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
                slot.doubleParam2 = TWO_PI * (108.4 + slot.primary * 16.0) / sampleRate
            }
            SoundType.CAR_IN_RAIN -> {
                slot.coef1 = scaleAlpha(0.045f + slot.primary * 0.12f)
                slot.coef2 = scaleAlpha(0.14f + slot.secondary * 0.24f)
                slot.coef3 = (0.00026f + slot.secondary * 0.00095f) * probScale
            }
            SoundType.SPACESHIP_HUM -> {
                val baseHz = 46.0 + slot.primary * 14.0
                slot.doubleParam1 = TWO_PI * baseHz / sampleRate
                slot.doubleParam2 = TWO_PI * (baseHz + 0.35) / sampleRate
            }
            SoundType.WASHING_MACHINE -> {
                slot.doubleParam1 = TWO_PI * (0.55 + slot.primary * 0.80) / sampleRate
                slot.coef1 = (2.0 * sin(PI * (220.0 + slot.primary * 120.0) / sampleRate)).toFloat()
                slot.doubleParam2 = TWO_PI * (56.0 + slot.primary * 12.0) / sampleRate
                slot.coef2 = scaleAlpha(0.04f + slot.secondary * 0.12f)
            }
            SoundType.CLOCK_TICK -> {
                val ticksPerMin = 44.0 + slot.primary * 28.0
                slot.intParam1 = (sampleRate * 60.0 / ticksPerMin).toInt().coerceAtLeast(sampleRate * 18 / 44)
                slot.coef1 = scaleAlpha(0.07f + slot.secondary * 0.36f)
            }
            SoundType.PELLET_STOVE -> slot.doubleParam1 = TWO_PI * 92.0 / sampleRate
            SoundType.SINGING_BOWL -> slot.coef1 = scaleDecay(0.999983f + slot.secondary * 0.000011f)
            SoundType.WARM_DRONE_PAD -> {
                slot.doubleParam1 = TWO_PI / (sampleRate * 11.0)
                slot.coef1 = scaleAlpha(0.035f + slot.secondary * 0.095f)
            }
            SoundType.WIND_CHIMES, SoundType.BINAURAL_BEATS, SoundType.LOCAL_AUDIO -> Unit
            else -> if (sleepVoices.handles(type)) {
                sleepVoices.populateSlot(slot)
            } else {
                voices.populateNewVoiceSlot(slot)
            }
        }
    }

    private fun prepareActiveSlots(layers: List<SoundLayer>): Int {
        activeIdScratch.clear()
        val previewLayerId = pendingPreviewLayerId
        if (previewLayerId != null) {
            pendingPreviewLayerId = null
            layerStates[previewLayerId]?.previewPending = true
        }
        var slotCount = 0
        for (index in 0 until layers.size) {
            val layer = layers[index]
            if (layer.type == SoundType.LOCAL_AUDIO) continue
            activeIdScratch.add(layer.id)
            var state = layerStates[layer.id]
            if (state == null) {
                state = createLayerState(layer)
                layerStates[layer.id] = state
            }
            if (previewLayerId == layer.id) state.previewPending = true
            val targetLayerGain = if (layer.isMuted) 0f else layer.volume.coerceIn(0f, 1f)
            if (state.smoothedGain < 0.00005f && targetLayerGain == 0f) continue
            val slot = if (slotCount < renderSlots.size) renderSlots[slotCount] else RenderSlot().also { renderSlots.add(it) }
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
        if (layerStates.size > activeIdScratch.size) {
            val iterator = layerStates.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (!activeIdScratch.contains(entry.key)) {
                    val state = entry.value
                    if (state.smoothedGain < 0.00025f) {
                        iterator.remove()
                    } else {
                        val slot = if (slotCount < renderSlots.size) renderSlots[slotCount] else RenderSlot().also { renderSlots.add(it) }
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
        return slotCount
    }

    private fun resolveWarmthAlpha(masterWarmth: Float): Float {
        val clamped = masterWarmth.coerceIn(0f, 1f)
        if (clamped == lastWarmthInput) return cachedWarmthAlpha
        val alpha = if (clamped <= 0.005f) {
            1f
        } else {
            val cutoffHz = 14000.0 * (850.0 / 14000.0).pow(clamped.toDouble())
            (1.0 - exp(-TWO_PI * cutoffHz / sampleRate)).toFloat().coerceIn(0.05f, 1f)
        }
        lastWarmthInput = clamped
        cachedWarmthAlpha = alpha
        return alpha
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
        if (frameCount <= 0) return
        val slotCount = prepareActiveSlots(layers)

        val requestedChime = pendingChimeHz
        if (requestedChime > 0.0) {
            pendingChimeHz = 0.0
            activeChimeHz = requestedChime
            chimePhase1 = 0.0
            chimePhase2 = 0.0
            chimeEnv = 0.24f
        }

        val masterSilent = targetMasterGain == 0f && smoothedMasterGain < 0.00005f
        val layersSilent = slotCount == 0 && abs(masterLpL) < 0.0001f && abs(masterLpR) < 0.0001f
        if (chimeEnv <= 0.0002f && (masterSilent || layersSilent)) {
            if (masterSilent) smoothedMasterGain = 0f
            masterLpL = 0f
            masterLpR = 0f
            outBuffer.fill(0, 0, frameCount * 2)
            return
        }

        val gainSmoothCoeff = fadeCoeff.coerceIn(0.0001f, 0.08f)
        val warmthAlpha = resolveWarmthAlpha(masterWarmth)
        val useWarmth = warmthAlpha < 0.999f
        val targetBreathGain = breathingEnvelope.coerceIn(0.20f, 1.15f)
        val chimeInc1 = TWO_PI * activeChimeHz / sampleRate
        val chimeInc2 = TWO_PI * (activeChimeHz * 2.003) / sampleRate
        var smoothMaster = abs(targetMasterGain - smoothedMasterGain) >= 0.00005f
        if (!smoothMaster) smoothedMasterGain = targetMasterGain
        var smoothBreath = abs(targetBreathGain - smoothedBreathGain) >= 0.00005f
        if (!smoothBreath) smoothedBreathGain = targetBreathGain

        for (sIdx in 0 until slotCount) {
            val slot = renderSlots[sIdx]
            val state = slot.state
            slot.smoothGain = abs(slot.targetGain - state.smoothedGain) >= 0.00005f
            if (!slot.smoothGain) state.smoothedGain = slot.targetGain
            slot.smoothPanL = abs(slot.targetPanGainL - state.smoothedPanGainL) >= 0.00005f
            if (!slot.smoothPanL) state.smoothedPanGainL = slot.targetPanGainL
            slot.smoothPanR = abs(slot.targetPanGainR - state.smoothedPanGainR) >= 0.00005f
            if (!slot.smoothPanR) state.smoothedPanGainR = slot.targetPanGainR
        }

        var offset = 0
        while (offset < frameCount) {
            val subCount = (frameCount - offset).coerceAtMost(SUB_BLOCK_SIZE)
            mixBufL.fill(0f, 0, subCount)
            mixBufR.fill(0f, 0, subCount)

            val breathStart = smoothedBreathGain
            val breathStep = if (smoothBreath) {
                var endB = breathStart
                for (i in 0 until subCount) endB += (targetBreathGain - endB) * layerGainCoeff
                if (abs(targetBreathGain - endB) < 0.00005f) {
                    endB = targetBreathGain
                    smoothBreath = false
                }
                smoothedBreathGain = endB
                (endB - breathStart) / subCount
            } else 0f

            for (sIdx in 0 until slotCount) {
                val slot = renderSlots[sIdx]
                val state = slot.state
                if (state.smoothedGain < 0.00005f && slot.targetGain == 0f) continue
                renderSlotToBuffers(slot, subCount)
                slot.previewRequested = false
                accumulateLayerBlock(
                    slot = slot,
                    srcL = layerBufL,
                    srcR = layerBufR,
                    dstL = mixBufL,
                    dstR = mixBufR,
                    count = subCount,
                    organicDrift = organicDrift,
                    breathStart = breathStart,
                    breathStep = breathStep
                )
            }

            if (chimeEnv > 0.0002f) {
                applyChimeCue(mixBufL, mixBufR, subCount, chimeInc1, chimeInc2)
            } else {
                chimeEnv = 0f
            }

            if (useWarmth) {
                applyWarmthFilter(mixBufL, mixBufR, subCount, warmthAlpha)
            } else {
                masterLpL = mixBufL[subCount - 1]
                masterLpR = mixBufR[subCount - 1]
            }

            smoothMaster = writePcmBlock(outBuffer, offset, subCount, targetMasterGain, gainSmoothCoeff, smoothMaster)
            offset += subCount
        }
    }

    private fun renderSlotToBuffers(slot: RenderSlot, count: Int) {
        when {
            classicVoices.handles(slot.type) ->
                classicVoices.renderBlock(slot, this, pairScratch, layerBufL, layerBufR, count)
            sleepVoices.handles(slot.type) ->
                sleepVoices.renderBlock(slot, this, layerBufL, layerBufR, count)
            slot.type == SoundType.LOCAL_AUDIO -> {
                layerBufL.fill(0f, 0, count)
                layerBufR.fill(0f, 0, count)
            }
            else ->
                voices.renderNewVoiceBlock(slot, this, pairScratch, layerBufL, layerBufR, count)
        }
    }

    private fun accumulateLayerBlock(
        slot: RenderSlot,
        srcL: FloatArray,
        srcR: FloatArray,
        dstL: FloatArray,
        dstR: FloatArray,
        count: Int,
        organicDrift: Boolean,
        breathStart: Float,
        breathStep: Float
    ) {
        val state = slot.state
        val doDrift = organicDrift && slot.type != SoundType.BINAURAL_BEATS
        val doBreath = slot.breathSync

        // Fast steady-state vector path (zero per-sample branches, trig, or smoothing)
        if (!slot.smoothGain && !slot.smoothPanL && !slot.smoothPanR && !doDrift && !doBreath) {
            val gL = state.smoothedGain * state.smoothedPanGainL
            val gR = state.smoothedGain * state.smoothedPanGainR
            for (i in 0 until count) {
                dstL[i] += srcL[i] * gL
                dstR[i] += srcR[i] * gR
            }
            return
        }

        // Control-rate linear interpolation for 24–62s organic drift (zero per-sample trig)
        var drift = 1f
        var driftStep = 0f
        if (doDrift) {
            val dStart = 1f - 0.18f * ((1f - DspMath.fastCos(state.driftPhase)) * 0.5f)
            var nextPhase = state.driftPhase + state.driftSpeed * count
            if (nextPhase >= TWO_PI) nextPhase -= TWO_PI
            state.driftPhase = nextPhase
            val dEnd = 1f - 0.18f * ((1f - DspMath.fastCos(nextPhase)) * 0.5f)
            drift = dStart
            driftStep = (dEnd - dStart) / count
        }

        // Branchless drift-only fast path for steady overnight layers
        if (!slot.smoothGain && !slot.smoothPanL && !slot.smoothPanR && !doBreath) {
            val gL = state.smoothedGain * state.smoothedPanGainL
            val gR = state.smoothedGain * state.smoothedPanGainR
            for (i in 0 until count) {
                dstL[i] += srcL[i] * gL * drift
                dstR[i] += srcR[i] * gR * drift
                drift += driftStep
            }
            return
        }

        var g = state.smoothedGain
        var pL = state.smoothedPanGainL
        var pR = state.smoothedPanGainR
        val tG = slot.targetGain
        val tPL = slot.targetPanGainL
        val tPR = slot.targetPanGainR
        val coeff = layerGainCoeff
        var smG = slot.smoothGain
        var smPL = slot.smoothPanL
        var smPR = slot.smoothPanR
        var breath = if (doBreath) breathStart else 1f
        val bStep = if (doBreath) breathStep else 0f

        for (i in 0 until count) {
            if (smG) {
                val d = tG - g
                if (abs(d) >= 0.00005f) g += d * coeff else { g = tG; smG = false }
            }
            if (smPL) {
                val d = tPL - pL
                if (abs(d) >= 0.00005f) pL += d * coeff else { pL = tPL; smPL = false }
            }
            if (smPR) {
                val d = tPR - pR
                if (abs(d) >= 0.00005f) pR += d * coeff else { pR = tPR; smPR = false }
            }
            val amp = g * drift * breath
            dstL[i] += srcL[i] * amp * pL
            dstR[i] += srcR[i] * amp * pR
            drift += driftStep
            breath += bStep
        }
        state.smoothedGain = g
        state.smoothedPanGainL = pL
        state.smoothedPanGainR = pR
        slot.smoothGain = smG
        slot.smoothPanL = smPL
        slot.smoothPanR = smPR
    }

    private fun applyChimeCue(dstL: FloatArray, dstR: FloatArray, count: Int, inc1: Double, inc2: Double) {
        var ph1 = chimePhase1
        var ph2 = chimePhase2
        var env = chimeEnv
        val dec = decayChimeCue
        for (i in 0 until count) {
            if (env <= 0.0002f) { env = 0f; break }
            ph1 += inc1; ph2 += inc2
            if (ph1 >= TWO_PI) ph1 -= TWO_PI
            if (ph2 >= TWO_PI) ph2 -= TWO_PI
            val chime = (DspMath.fastSin(ph1) * 0.78f + DspMath.fastSin(ph2) * 0.22f) * env
            dstL[i] += chime
            dstR[i] += chime
            env *= dec
        }
        chimePhase1 = ph1
        chimePhase2 = ph2
        chimeEnv = env
    }

    private fun applyWarmthFilter(bufL: FloatArray, bufR: FloatArray, count: Int, alpha: Float) {
        var lpL = masterLpL
        var lpR = masterLpR
        for (i in 0 until count) {
            lpL += (bufL[i] - lpL) * alpha
            lpR += (bufR[i] - lpR) * alpha
            bufL[i] = lpL
            bufR[i] = lpR
        }
        masterLpL = lpL
        masterLpR = lpR
    }

    private fun writePcmBlock(
        outBuffer: ShortArray,
        offset: Int,
        count: Int,
        targetMasterGain: Float,
        gainSmoothCoeff: Float,
        smoothMasterInitial: Boolean
    ): Boolean {
        var smoothMaster = smoothMasterInitial
        var mGain = smoothedMasterGain
        var outIdx = offset * 2
        val srcL = mixBufL
        val srcR = mixBufR
        if (!smoothMaster) {
            for (i in 0 until count) {
                val pcmL = (DspMath.fastSoftClip(srcL[i] * mGain) * 32767f).toInt().coerceIn(-32767, 32767).toShort()
                val pcmR = (DspMath.fastSoftClip(srcR[i] * mGain) * 32767f).toInt().coerceIn(-32767, 32767).toShort()
                outBuffer[outIdx++] = pcmL
                outBuffer[outIdx++] = pcmR
            }
        } else {
            for (i in 0 until count) {
                val delta = targetMasterGain - mGain
                if (abs(delta) < 0.00005f) {
                    mGain = targetMasterGain
                    smoothMaster = false
                } else {
                    mGain += delta * gainSmoothCoeff
                }
                val pcmL = (DspMath.fastSoftClip(srcL[i] * mGain) * 32767f).toInt().coerceIn(-32767, 32767).toShort()
                val pcmR = (DspMath.fastSoftClip(srcR[i] * mGain) * 32767f).toInt().coerceIn(-32767, 32767).toShort()
                outBuffer[outIdx++] = pcmL
                outBuffer[outIdx++] = pcmR
            }
        }
        smoothedMasterGain = mGain
        return smoothMaster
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
