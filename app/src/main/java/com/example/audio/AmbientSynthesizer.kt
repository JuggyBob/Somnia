package com.example.audio

import com.example.model.SoundLayer
import com.example.model.SoundType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Real-time stereo PCM synthesizer (44.1 kHz) for color noises, procedural nature/ambient
 * textures, and stereo-separated binaural beats.
 *
 * All layers share one render pass with per-sample exponential gain smoothing and
 * a master soft-clipping limiter so combining multiple layers at high volume never
 * produces harsh digital clipping or clicks.
 */
class AmbientSynthesizer(
    private val sampleRate: Int = SAMPLE_RATE
) {
    companion object {
        const val SAMPLE_RATE = 44100
        private const val TWO_PI = 2.0 * PI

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
            for (i in 0 until totalFrames) {
                val tSec = i.toDouble() / sampleRate.toDouble()
                val attack = (i / (sampleRate * 0.012)).coerceAtMost(1.0)
                val env = attack * exp(-tSec * 4.2)
                phase1 += TWO_PI * f1 / sampleRate
                phase2 += TWO_PI * f2 / sampleRate
                phase3 += TWO_PI * f3 / sampleRate
                val toneL = (sin(phase1) * 0.72 + sin(phase2) * 0.20 + sin(phase3) * 0.08) * env * 0.28
                val toneR = (sin(phase1 + 0.08) * 0.72 + sin(phase2 - 0.12) * 0.20 + sin(phase3) * 0.08) * env * 0.28
                out[i * 2] = (toneL * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                out[i * 2 + 1] = (toneR * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            return out
        }
    }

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
        var thunderCooldown = 44100 * 3
        var thunderPan = 0.5f
        var thunderLpL = 0f
        var thunderLpR = 0f

        // Night ambience cricket chirp state
        var chirpPhase1 = 0.0
        var chirpPhase2 = 0.0
        var chirpCooldown = 22050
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
        var hp2L = 0f
        var hp2R = 0f
        var bpLow2L = 0f; var bpBand2L = 0f
        var bpLow2R = 0f; var bpBand2R = 0f

        var cycleCounter = 0
        var subCycleCounter = 0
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
        var auxEnv3 = 0f
        var auxEnv4 = 0f

        var auxFreq1 = 216.0
        var auxFreq2 = 523.25
        var auxFreq3 = 659.25

        // Organic drift LFO state (uncorrelated per-layer slow breathing)
        var driftPhase = 0.0
        var driftSpeed = 0.0
    }

    private val layerStates = HashMap<String, LayerDspState>()
    private val rng = Random(System.nanoTime())
    private var smoothedMasterGain = 0f
    private var masterLpL = 0f
    private var masterLpR = 0f

    @Volatile
    private var pendingChimeHz = 0.0
    private var activeChimeHz = 528.0
    private var chimePhase1 = 0.0
    private var chimePhase2 = 0.0
    private var chimeEnv = 0f

    fun reset() {
        layerStates.clear()
        smoothedMasterGain = 0f
        masterLpL = 0f
        masterLpR = 0f
        chimeEnv = 0f
        pendingChimeHz = 0.0
    }

    fun triggerChimeCue(pitchHz: Double = 528.0) {
        pendingChimeHz = pitchHz.coerceIn(220.0, 1200.0)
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
        organicDrift: Boolean = false
    ) {
        val activeIds = HashSet<String>(layers.size)
        for ((index, layer) in layers.withIndex()) {
            if (layer.type != SoundType.LOCAL_AUDIO) {
                activeIds.add(layer.id)
                if (!layerStates.containsKey(layer.id)) {
                    val hash = abs(layer.id.hashCode() + index * 31)
                    val periodSec = 26.0 + (hash % 31).toDouble()
                    layerStates[layer.id] = LayerDspState().apply {
                        currentFreqL = layer.binaural.leftHz.toDouble()
                        currentFreqR = layer.binaural.rightHz.toDouble()
                        driftPhase = ((hash % 360) / 360.0) * TWO_PI
                        driftSpeed = TWO_PI / (sampleRate * periodSec)
                    }
                }
            }
        }
        val iterator = layerStates.keys.iterator()
        while (iterator.hasNext()) {
            if (!activeIds.contains(iterator.next())) {
                iterator.remove()
            }
        }

        val gainSmoothCoeff = fadeCoeff.coerceIn(0.0001f, 0.05f)
        val layerGainCoeff = 0.0025f
        val clampedWarmth = masterWarmth.coerceIn(0f, 1f)
        val warmthAlpha = if (clampedWarmth <= 0.005f) {
            1f
        } else {
            val cutoffHz = 14000.0 * (850.0 / 14000.0).pow(clampedWarmth.toDouble())
            (1.0 - exp(-TWO_PI * cutoffHz / sampleRate)).toFloat().coerceIn(0.05f, 1f)
        }

        val requestedChime = pendingChimeHz
        if (requestedChime > 0.0) {
            pendingChimeHz = 0.0
            activeChimeHz = requestedChime
            chimePhase1 = 0.0
            chimePhase2 = 0.0
            chimeEnv = 0.24f
        }

        for (i in 0 until frameCount) {
            smoothedMasterGain += (targetMasterGain - smoothedMasterGain) * gainSmoothCoeff

            var mixL = 0f
            var mixR = 0f

            for (layer in layers) {
                if (layer.type == SoundType.LOCAL_AUDIO) continue
                val state = layerStates[layer.id] ?: continue
                val targetLayerGain = if (layer.isMuted) 0f else layer.volume.coerceIn(0f, 1f)
                state.smoothedGain += (targetLayerGain - state.smoothedGain) * layerGainCoeff

                if (state.smoothedGain < 0.00005f && targetLayerGain == 0f) continue

                var sampleL = 0f
                var sampleR = 0f

                when (layer.type) {
                    SoundType.WHITE_NOISE -> {
                        val wL = (rng.nextFloat() - rng.nextFloat()) * 0.48f
                        val wR = (rng.nextFloat() - rng.nextFloat()) * 0.48f
                        val cutoff = 0.08f + layer.ambient.primary.coerceIn(0f, 1f) * 0.78f
                        state.lpL += (wL - state.lpL) * cutoff
                        state.lpR += (wR - state.lpR) * cutoff
                        sampleL = state.lpL * 0.42f
                        sampleR = state.lpR * 0.42f
                    }

                    SoundType.PINK_NOISE -> {
                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.85f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.85f)
                        val cutoff = 0.10f + layer.ambient.primary.coerceIn(0f, 1f) * 0.80f
                        state.lpL += (pL - state.lpL) * cutoff
                        state.lpR += (pR - state.lpR) * cutoff
                        sampleL = state.lpL * 0.24f
                        sampleR = state.lpR * 0.24f
                    }

                    SoundType.BROWN_NOISE -> {
                        val wL = (rng.nextFloat() * 2f - 1f)
                        val wR = (rng.nextFloat() * 2f - 1f)
                        state.brownL = (state.brownL + 0.024f * wL) / 1.024f
                        state.brownR = (state.brownR + 0.024f * wR) / 1.024f
                        val warmth = 0.06f + layer.ambient.primary.coerceIn(0f, 1f) * 0.55f
                        state.lpL += (state.brownL - state.lpL) * warmth
                        state.lpR += (state.brownR - state.lpR) * warmth
                        sampleL = (state.lpL * 0.82f + state.lpR * 0.18f) * 1.45f
                        sampleR = (state.lpR * 0.82f + state.lpL * 0.18f) * 1.45f
                    }

                    SoundType.BLUE_NOISE -> {
                        // +3 dB/oct approx: first-order differentiation of pink noise with soft HF roll-off
                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.90f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.90f)
                        val diffL = pL - 0.86f * state.prevL
                        val diffR = pR - 0.86f * state.prevR
                        state.prevL = pL
                        state.prevR = pR
                        val cutoff = 0.35f + layer.ambient.primary.coerceIn(0f, 1f) * 0.55f
                        state.lpL += (diffL - state.lpL) * cutoff
                        state.lpR += (diffR - state.lpR) * cutoff
                        sampleL = state.lpL * 0.26f
                        sampleR = state.lpR * 0.26f
                    }

                    SoundType.VIOLET_NOISE -> {
                        // +6 dB/oct approx: differentiated white noise with gentle upper smoothing
                        val wL = (rng.nextFloat() - rng.nextFloat()) * 0.55f
                        val wR = (rng.nextFloat() - rng.nextFloat()) * 0.55f
                        val diffL = wL - 0.92f * state.prevL
                        val diffR = wR - 0.92f * state.prevR
                        state.prevL = wL
                        state.prevR = wR
                        val cutoff = 0.42f + layer.ambient.primary.coerceIn(0f, 1f) * 0.48f
                        state.lpL += (diffL - state.lpL) * cutoff
                        state.lpR += (diffR - state.lpR) * cutoff
                        sampleL = state.lpL * 0.20f
                        sampleR = state.lpR * 0.20f
                    }

                    SoundType.GRAY_NOISE -> {
                        // Psychoacoustically gentle curve: warm brown lows + airy upper sheen, dipped 2-4 kHz
                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.028f * wL) / 1.028f
                        state.brownR = (state.brownR + 0.028f * wR) / 1.028f
                        val pL = nextPinkL(state, wL * 0.45f)
                        val pR = nextPinkR(state, wR * 0.45f)
                        val diffL = wL * 0.35f - 0.88f * state.prevL
                        val diffR = wR * 0.35f - 0.88f * state.prevR
                        state.prevL = wL * 0.35f
                        state.prevR = wR * 0.35f
                        val tone = 0.35f + layer.ambient.primary.coerceIn(0f, 1f) * 0.55f
                        state.lpL += ((state.brownL * 0.85f + pL * 0.14f + diffL * 0.10f) - state.lpL) * tone
                        state.lpR += ((state.brownR * 0.85f + pR * 0.14f + diffR * 0.10f) - state.lpR) * tone
                        sampleL = state.lpL * 0.52f
                        sampleR = state.lpR * 0.52f
                    }

                    SoundType.GREEN_NOISE -> {
                        // Approximate ambient mid-band texture centered near natural outdoor frequencies (~500 Hz)
                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.85f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.85f)
                        val centerHz = 360f + layer.ambient.primary.coerceIn(0f, 1f) * 360f
                        val f = (2.0 * sin(PI * centerHz / sampleRate)).toFloat()
                        val q = 0.65f
                        state.bpLowL += f * state.bpBandL
                        state.bpBandL += f * (pL - state.bpLowL - q * state.bpBandL)
                        state.bpLowR += f * state.bpBandR
                        state.bpBandR += f * (pR - state.bpLowR - q * state.bpBandR)
                        sampleL = (state.bpBandL * 0.24f + pL * 0.05f)
                        sampleR = (state.bpBandR * 0.24f + pR * 0.05f)
                    }

                    SoundType.RAIN -> {
                        val intensity = layer.ambient.primary.coerceIn(0.1f, 1f)
                        val dropletDensity = layer.ambient.secondary.coerceIn(0f, 1f)

                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.8f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.8f)
                        val brightness = 0.18f + intensity * 0.45f
                        state.lpL += (pL - state.lpL) * brightness
                        state.lpR += (pR - state.lpR) * brightness

                        state.hpL += (state.lpL - state.hpL) * 0.008f
                        state.hpR += (state.lpR - state.hpR) * 0.008f
                        val rainBedL = (state.lpL - state.hpL) * (0.20f + intensity * 0.14f)
                        val rainBedR = (state.lpR - state.hpR) * (0.20f + intensity * 0.14f)

                        if (rng.nextFloat() < 0.00018f + dropletDensity * 0.00085f) {
                            val pan = rng.nextFloat()
                            val amp = 0.04f + rng.nextFloat() * 0.09f
                            state.dropAmpL = amp * (1f - pan * 0.7f)
                            state.dropAmpR = amp * (0.3f + pan * 0.7f)
                            state.dropFreq = 900.0 + rng.nextDouble() * 1700.0
                        }
                        state.dropPhase += TWO_PI * state.dropFreq / sampleRate
                        if (state.dropPhase >= TWO_PI) state.dropPhase -= TWO_PI
                        val ping = sin(state.dropPhase).toFloat()
                        state.dropAmpL *= 0.9925f
                        state.dropAmpR *= 0.9925f

                        sampleL = rainBedL + ping * state.dropAmpL
                        sampleR = rainBedR + ping * state.dropAmpR
                    }

                    SoundType.LIGHT_RAIN -> {
                        val mist = layer.ambient.primary.coerceIn(0.1f, 1f)
                        val dropletRate = layer.ambient.secondary.coerceIn(0f, 1f)

                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.65f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.65f)
                        state.lpL += (pL - state.lpL) * (0.14f + mist * 0.25f)
                        state.lpR += (pR - state.lpR) * (0.14f + mist * 0.25f)
                        state.hpL += (state.lpL - state.hpL) * 0.012f
                        state.hpR += (state.lpR - state.hpR) * 0.012f

                        val bedL = (state.lpL - state.hpL) * (0.12f + mist * 0.10f)
                        val bedR = (state.lpR - state.hpR) * (0.12f + mist * 0.10f)

                        if (rng.nextFloat() < 0.00015f + dropletRate * 0.00095f) {
                            val pan = rng.nextFloat()
                            val amp = 0.045f + rng.nextFloat() * 0.085f
                            state.dropAmpL = amp * (1f - pan * 0.85f)
                            state.dropAmpR = amp * (0.15f + pan * 0.85f)
                            state.dropFreq = 780.0 + rng.nextDouble() * 1850.0
                        }
                        state.dropPhase += TWO_PI * state.dropFreq / sampleRate
                        if (state.dropPhase >= TWO_PI) state.dropPhase -= TWO_PI
                        val ping = sin(state.dropPhase).toFloat()
                        state.dropAmpL *= 0.991f
                        state.dropAmpR *= 0.991f

                        sampleL = bedL + ping * state.dropAmpL
                        sampleR = bedR + ping * state.dropAmpR
                    }

                    SoundType.DISTANT_THUNDER -> {
                        val rainIntensity = layer.ambient.primary.coerceIn(0.1f, 1f)
                        val thunderFreq = layer.ambient.secondary.coerceIn(0f, 1f)

                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.72f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.72f)
                        state.lpL += (pL - state.lpL) * (0.16f + rainIntensity * 0.34f)
                        state.lpR += (pR - state.lpR) * (0.16f + rainIntensity * 0.34f)
                        state.hpL += (state.lpL - state.hpL) * 0.009f
                        state.hpR += (state.lpR - state.hpR) * 0.009f

                        val rainBedL = (state.lpL - state.hpL) * (0.15f + rainIntensity * 0.12f)
                        val rainBedR = (state.lpR - state.hpR) * (0.15f + rainIntensity * 0.12f)

                        // Distant thunder event scheduler (disabled when thunderFreq <= 0.01f)
                        var thunderL = 0f
                        var thunderR = 0f
                        if (thunderFreq > 0.01f) {
                            state.thunderCooldown--
                            if (state.thunderCooldown <= 0) {
                                val minSec = 18.0 - thunderFreq * 11.0 // 7s..18s
                                val spanSec = 8.0
                                state.thunderCooldown = ((minSec + rng.nextDouble() * spanSec) * sampleRate).toInt()
                                state.thunderTarget = 0.55f + rng.nextFloat() * 0.45f
                                state.thunderPan = 0.25f + rng.nextFloat() * 0.50f
                            }
                            if (state.thunderTarget > 0.01f) {
                                state.thunderEnv += (state.thunderTarget - state.thunderEnv) * 0.00018f
                                if (state.thunderEnv >= state.thunderTarget * 0.88f) {
                                    state.thunderTarget = 0f
                                }
                            } else {
                                state.thunderEnv *= 0.999972f
                            }
                        } else {
                            state.thunderTarget = 0f
                            state.thunderEnv *= 0.9992f
                        }

                        if (state.thunderEnv > 0.001f) {
                            val tW1 = rng.nextFloat() * 2f - 1f
                            val tW2 = rng.nextFloat() * 2f - 1f
                            state.brownL = (state.brownL + 0.018f * tW1) / 1.018f
                            state.brownR = (state.brownR + 0.018f * tW2) / 1.018f
                            state.thunderLpL += (state.brownL - state.thunderLpL) * 0.025f
                            state.thunderLpR += (state.brownR - state.thunderLpR) * 0.025f

                            // Slow undulating roll modulation
                            state.windSampleCounter++
                            if (state.windSampleCounter >= 2205) {
                                state.windSampleCounter = 0
                                state.windTarget1 = 0.45f + rng.nextFloat() * 0.55f
                            }
                            state.windMod1 += (state.windTarget1 - state.windMod1) * 0.00025f
                            val rumbleLevel = state.thunderEnv * (0.55f + 0.45f * state.windMod1) * 2.1f
                            thunderL = state.thunderLpL * rumbleLevel * (1.15f - state.thunderPan * 0.45f)
                            thunderR = state.thunderLpR * rumbleLevel * (0.70f + state.thunderPan * 0.45f)
                        }

                        sampleL = rainBedL + thunderL
                        sampleR = rainBedR + thunderR
                    }

                    SoundType.OCEAN_WAVES -> {
                        val cycleSec = 14.0 - layer.ambient.primary.coerceIn(0f, 1f) * 7.5
                        val surfBrightness = layer.ambient.secondary.coerceIn(0f, 1f)

                        state.wavePhase += TWO_PI / (sampleRate * cycleSec)
                        if (state.wavePhase >= TWO_PI) state.wavePhase -= TWO_PI

                        val rawSine = ((1.0 - cos(state.wavePhase)) * 0.5).toFloat()
                        val swell = rawSine * rawSine * (3f - 2f * rawSine)
                        val envelope = 0.18f + 0.82f * swell

                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.025f * wL) / 1.025f
                        state.brownR = (state.brownR + 0.025f * wR) / 1.025f

                        val pL = nextPinkL(state, wL * 0.45f)
                        val pR = nextPinkR(state, wR * 0.45f)

                        val foamCutoff = 0.05f + (0.10f + surfBrightness * 0.45f) * swell
                        state.lpL += (pL - state.lpL) * foamCutoff
                        state.lpR += (pR - state.lpR) * foamCutoff

                        val deepL = state.brownL * 1.15f * (0.45f + 0.55f * envelope)
                        val deepR = state.brownR * 1.15f * (0.45f + 0.55f * envelope)
                        val surfL = state.lpL * (0.14f + 0.22f * surfBrightness) * envelope
                        val surfR = state.lpR * (0.14f + 0.22f * surfBrightness) * envelope

                        sampleL = deepL + surfL
                        sampleR = deepR + surfR
                    }

                    SoundType.FLOWING_STREAM -> {
                        val flowSpeed = layer.ambient.primary.coerceIn(0.1f, 1f)
                        val bubbleDetail = layer.ambient.secondary.coerceIn(0f, 1f)

                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.80f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.80f)

                        // Soft rushing brook mid-band
                        val centerHz = 420f + flowSpeed * 380f
                        val f = (2.0 * sin(PI * centerHz / sampleRate)).toFloat()
                        state.bpLowL += f * state.bpBandL
                        state.bpBandL += f * (pL - state.bpLowL - 0.55f * state.bpBandL)
                        state.bpLowR += f * state.bpBandR
                        state.bpBandR += f * (pR - state.bpLowR - 0.55f * state.bpBandR)

                        val streamBedL = state.bpBandL * (0.14f + flowSpeed * 0.12f)
                        val streamBedR = state.bpBandR * (0.14f + flowSpeed * 0.12f)

                        // Dual soft bubbling water-ripple resonators
                        if (rng.nextFloat() < 0.00045f + bubbleDetail * 0.0014f) {
                            val pan = rng.nextFloat()
                            val amp = 0.03f + rng.nextFloat() * 0.06f
                            state.dropAmpL = amp * (1f - pan * 0.7f)
                            state.dropAmpR = amp * (0.3f + pan * 0.7f)
                            state.dropFreq = 450.0 + rng.nextDouble() * 750.0
                        }
                        if (rng.nextFloat() < 0.00035f + bubbleDetail * 0.0011f) {
                            val pan = rng.nextFloat()
                            val amp = 0.03f + rng.nextFloat() * 0.055f
                            state.drop2AmpL = amp * (1f - pan * 0.7f)
                            state.drop2AmpR = amp * (0.3f + pan * 0.7f)
                            state.drop2Freq = 320.0 + rng.nextDouble() * 520.0
                        }

                        state.dropPhase += TWO_PI * state.dropFreq / sampleRate
                        if (state.dropPhase >= TWO_PI) state.dropPhase -= TWO_PI
                        state.drop2Phase += TWO_PI * state.drop2Freq / sampleRate
                        if (state.drop2Phase >= TWO_PI) state.drop2Phase -= TWO_PI

                        val b1 = sin(state.dropPhase).toFloat()
                        val b2 = sin(state.drop2Phase).toFloat()
                        state.dropAmpL *= 0.994f
                        state.dropAmpR *= 0.994f
                        state.drop2AmpL *= 0.995f
                        state.drop2AmpR *= 0.995f

                        sampleL = streamBedL + b1 * state.dropAmpL + b2 * state.drop2AmpL
                        sampleR = streamBedR + b1 * state.dropAmpR + b2 * state.drop2AmpR
                    }

                    SoundType.WIND -> {
                        val gustiness = layer.ambient.primary.coerceIn(0f, 1f)
                        val warmth = layer.ambient.secondary.coerceIn(0f, 1f)

                        state.windSampleCounter++
                        if (state.windSampleCounter >= 4410) {
                            state.windSampleCounter = 0
                            if (rng.nextFloat() < 0.22f + gustiness * 0.35f) {
                                state.windTarget1 = 0.2f + rng.nextFloat() * 0.8f
                            }
                            if (rng.nextFloat() < 0.28f) {
                                state.windTarget2 = 0.15f + rng.nextFloat() * 0.75f
                            }
                        }
                        state.windMod1 += (state.windTarget1 - state.windMod1) * 0.000045f
                        state.windMod2 += (state.windTarget2 - state.windMod2) * 0.000060f

                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.75f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.75f)

                        val baseFreq = 190f + (1f - warmth) * 210f
                        val sweepHz = baseFreq + state.windMod1 * (120f + gustiness * 320f)
                        val f = (2.0 * sin(PI * sweepHz.coerceIn(100f, 1100f) / sampleRate)).toFloat()
                        val q = 0.36f - gustiness * 0.12f

                        state.bpLowL += f * state.bpBandL
                        val highL = pL - state.bpLowL - q * state.bpBandL
                        state.bpBandL += f * highL

                        state.bpLowR += f * state.bpBandR
                        val highR = pR - state.bpLowR - q * state.bpBandR
                        state.bpBandR += f * highR

                        val gustGain = 0.42f + 0.58f * (state.windMod1 * 0.65f + state.windMod2 * 0.35f)
                        sampleL = state.bpBandL * 0.22f * gustGain
                        sampleR = state.bpBandR * 0.22f * gustGain
                    }

                    SoundType.NIGHT_AMBIENCE -> {
                        val cricketActivity = layer.ambient.primary.coerceIn(0f, 1f)
                        val airDepth = layer.ambient.secondary.coerceIn(0f, 1f)

                        // Quiet warm night air bed
                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.02f * wL) / 1.02f
                        state.brownR = (state.brownR + 0.02f * wR) / 1.02f
                        state.lpL += (state.brownL - state.lpL) * (0.04f + airDepth * 0.12f)
                        state.lpR += (state.brownR - state.lpR) * (0.04f + airDepth * 0.12f)
                        val airL = state.lpL * (0.40f + airDepth * 0.35f)
                        val airR = state.lpR * (0.40f + airDepth * 0.35f)

                        // Soft distant cricket chirp pulses
                        var cricketL = 0f
                        var cricketR = 0f
                        if (cricketActivity > 0.02f) {
                            if (state.chirpActiveSamples > 0) {
                                val progress = 1f - (state.chirpActiveSamples.toFloat() / state.chirpTotalSamples.toFloat())
                                // 3 gentle sub-pulses inside one soft chirp phrase
                                val pulseGate = (0.5f - 0.5f * cos((progress * 6.0 * PI).toFloat()))
                                val phraseWindow = sin((progress * PI).toFloat())
                                val env = pulseGate * phraseWindow * (0.022f + cricketActivity * 0.028f)

                                state.chirpPhase1 += TWO_PI * 3650.0 / sampleRate
                                state.chirpPhase2 += TWO_PI * 3920.0 / sampleRate
                                if (state.chirpPhase1 >= TWO_PI) state.chirpPhase1 -= TWO_PI
                                if (state.chirpPhase2 >= TWO_PI) state.chirpPhase2 -= TWO_PI

                                val tone = (sin(state.chirpPhase1) * 0.65 + sin(state.chirpPhase2) * 0.35).toFloat() * env
                                cricketL = tone * (1f - state.chirpPan * 0.7f)
                                cricketR = tone * (0.3f + state.chirpPan * 0.7f)
                                state.chirpActiveSamples--
                            } else {
                                state.chirpCooldown--
                                if (state.chirpCooldown <= 0) {
                                    state.chirpTotalSamples = (sampleRate * (0.20 + rng.nextDouble() * 0.08)).toInt()
                                    state.chirpActiveSamples = state.chirpTotalSamples
                                    state.chirpPan = 0.15f + rng.nextFloat() * 0.70f
                                    val minPause = 1.9 - cricketActivity * 1.25
                                    state.chirpCooldown = (sampleRate * (minPause + rng.nextDouble() * 1.6)).toInt()
                                }
                            }
                        }

                        sampleL = airL + cricketL
                        sampleR = airR + cricketR
                    }

                    SoundType.FIRE -> {
                        val crackleRate = layer.ambient.primary.coerceIn(0f, 1f)
                        val hearthWarmth = layer.ambient.secondary.coerceIn(0f, 1f)

                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.022f * wL) / 1.022f
                        state.brownR = (state.brownR + 0.022f * wR) / 1.022f
                        val rumbleCutoff = 0.04f + hearthWarmth * 0.18f
                        state.lpL += (state.brownL - state.lpL) * rumbleCutoff
                        state.lpR += (state.brownR - state.lpR) * rumbleCutoff

                        if (rng.nextFloat() < 0.00012f + crackleRate * 0.0009f) {
                            val pan = rng.nextFloat()
                            val burst = 0.25f + rng.nextFloat() * 0.55f
                            state.crackleEnvL = burst * (1f - pan * 0.7f)
                            state.crackleEnvR = burst * (0.3f + pan * 0.7f)
                        }
                        if (rng.nextFloat() < 0.00004f + crackleRate * 0.00025f) {
                            if (rng.nextBoolean()) {
                                state.popEnvL = 0.35f + rng.nextFloat() * 0.45f
                            } else {
                                state.popEnvR = 0.35f + rng.nextFloat() * 0.45f
                            }
                        }

                        state.crackleEnvL *= 0.986f
                        state.crackleEnvR *= 0.986f
                        state.popEnvL *= 0.965f
                        state.popEnvR *= 0.965f

                        val cNoiseL = (rng.nextFloat() * 2f - 1f) * state.crackleEnvL * 0.35f +
                            (rng.nextFloat() * 2f - 1f) * state.popEnvL * 0.42f
                        val cNoiseR = (rng.nextFloat() * 2f - 1f) * state.crackleEnvR * 0.35f +
                            (rng.nextFloat() * 2f - 1f) * state.popEnvR * 0.42f

                        sampleL = state.lpL * 1.35f + cNoiseL
                        sampleR = state.lpR * 1.35f + cNoiseR
                    }

                    SoundType.FAN_HUM -> {
                        val airflow = layer.ambient.primary.coerceIn(0f, 1f)
                        val motorWarmth = layer.ambient.secondary.coerceIn(0f, 1f)

                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.75f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.75f)
                        val airCutoff = 0.06f + airflow * 0.22f
                        state.lpL += (pL - state.lpL) * airCutoff
                        state.lpR += (pR - state.lpR) * airCutoff

                        // Gentle motor drone (~56 Hz + soft 112 Hz harmonic)
                        val humFreq = 52.0 + airflow * 18.0
                        state.motorPhase += TWO_PI * humFreq / sampleRate
                        if (state.motorPhase >= TWO_PI) state.motorPhase -= TWO_PI
                        val hum = (sin(state.motorPhase) * 0.032 + sin(state.motorPhase * 2.0) * 0.014).toFloat() *
                            (0.3f + motorWarmth * 0.7f)

                        sampleL = state.lpL * 0.24f + hum
                        sampleR = state.lpR * 0.24f + hum
                    }

                    SoundType.TRAIN_CABIN -> {
                        val speed = layer.ambient.primary.coerceIn(0f, 1f)
                        val cabinWarmth = layer.ambient.secondary.coerceIn(0f, 1f)

                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.022f * wL) / 1.022f
                        state.brownR = (state.brownR + 0.022f * wR) / 1.022f
                        val warmthCutoff = 0.045f + (1f - cabinWarmth) * 0.14f
                        state.lpL += (state.brownL - state.lpL) * warmthCutoff
                        state.lpR += (state.brownR - state.lpR) * warmthCutoff

                        // Soft rhythmic double-pulse rail joint cadence
                        val cycleSamples = (sampleRate * (2.2 - speed * 1.1)).toInt().coerceAtLeast(22050)
                        state.railSampleCounter = (state.railSampleCounter + 1) % cycleSamples
                        val doubleGap = (sampleRate * 0.16).toInt()
                        if (state.railSampleCounter == 0 || state.railSampleCounter == doubleGap) {
                            state.railPulseEnv = 0.45f + speed * 0.25f
                        }
                        state.railPulseEnv *= 0.9982f

                        val bodyGain = 1.18f + state.railPulseEnv * 0.65f
                        sampleL = (state.lpL * 0.85f + state.lpR * 0.15f) * bodyGain
                        sampleR = (state.lpR * 0.85f + state.lpL * 0.15f) * bodyGain
                    }

                    SoundType.RAIN_ON_ROOF -> {
                        val muffle = layer.ambient.primary.coerceIn(0f, 1f)
                        val warmth = layer.ambient.secondary.coerceIn(0f, 1f)

                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.78f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.78f)
                        val roofCutoff = 0.06f + (1f - muffle) * 0.24f
                        state.lpL += (pL - state.lpL) * roofCutoff
                        state.lpR += (pR - state.lpR) * roofCutoff

                        // Warm attic / wooden ceiling resonance around 210 Hz
                        val f = (2.0 * sin(PI * (190.0 + (1.0 - muffle) * 90.0) / sampleRate)).toFloat()
                        state.bpLowL += f * state.bpBandL
                        state.bpBandL += f * (pL - state.bpLowL - 0.55f * state.bpBandL)
                        state.bpLowR += f * state.bpBandR
                        state.bpBandR += f * (pR - state.bpLowR - 0.55f * state.bpBandR)

                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.02f * wL) / 1.02f
                        state.brownR = (state.brownR + 0.02f * wR) / 1.02f

                        // Muffled wooden/shingle roof drops
                        if (rng.nextFloat() < 0.00025f + (1f - muffle * 0.4f) * 0.00055f) {
                            val pan = rng.nextFloat()
                            val amp = 0.045f + rng.nextFloat() * 0.07f
                            state.dropAmpL = amp * (1f - pan * 0.7f)
                            state.dropAmpR = amp * (0.3f + pan * 0.7f)
                            state.dropFreq = 320.0 + rng.nextDouble() * 540.0
                        }
                        state.dropPhase += TWO_PI * state.dropFreq / sampleRate
                        if (state.dropPhase >= TWO_PI) state.dropPhase -= TWO_PI
                        val roofTap = sin(state.dropPhase).toFloat()
                        state.dropAmpL *= 0.989f
                        state.dropAmpR *= 0.989f

                        val baseL = state.lpL * 0.22f + state.bpBandL * 0.09f + state.brownL * (0.28f + warmth * 0.55f)
                        val baseR = state.lpR * 0.22f + state.bpBandR * 0.09f + state.brownR * (0.28f + warmth * 0.55f)
                        sampleL = baseL + roofTap * state.dropAmpL
                        sampleR = baseR + roofTap * state.dropAmpR
                    }

                    SoundType.HEAVY_DOWNPOUR -> {
                        val intensity = layer.ambient.primary.coerceIn(0.1f, 1f)
                        val fullness = layer.ambient.secondary.coerceIn(0f, 1f)

                        state.windSampleCounter++
                        if (state.windSampleCounter >= 3200) {
                            state.windSampleCounter = 0
                            state.windTarget1 = 0.75f + rng.nextFloat() * 0.30f
                        }
                        state.windMod1 += (state.windTarget1 - state.windMod1) * 0.00012f

                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.95f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.95f)
                        val rainCutoff = 0.26f + intensity * 0.46f
                        state.lpL += (pL - state.lpL) * rainCutoff
                        state.lpR += (pR - state.lpR) * rainCutoff
                        state.hpL += (state.lpL - state.hpL) * 0.005f
                        state.hpR += (state.lpR - state.hpR) * 0.005f

                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.028f * wL) / 1.028f
                        state.brownR = (state.brownR + 0.028f * wR) / 1.028f

                        if (rng.nextFloat() < 0.0007f + intensity * 0.0014f) {
                            val pan = rng.nextFloat()
                            val amp = 0.045f + rng.nextFloat() * 0.08f
                            state.dropAmpL = amp * (1f - pan * 0.65f)
                            state.dropAmpR = amp * (0.35f + pan * 0.65f)
                            state.dropFreq = 750.0 + rng.nextDouble() * 1900.0
                        }
                        state.dropPhase += TWO_PI * state.dropFreq / sampleRate
                        if (state.dropPhase >= TWO_PI) state.dropPhase -= TWO_PI
                        val splash = sin(state.dropPhase).toFloat()
                        state.dropAmpL *= 0.991f
                        state.dropAmpR *= 0.991f

                        val washL = (state.lpL - state.hpL) * (0.24f + intensity * 0.16f) * state.windMod1
                        val washR = (state.lpR - state.hpR) * (0.24f + intensity * 0.16f) * state.windMod1
                        val rushL = state.brownL * (0.45f + fullness * 0.65f)
                        val rushR = state.brownR * (0.45f + fullness * 0.65f)

                        sampleL = washL + rushL + splash * state.dropAmpL
                        sampleR = washR + rushR + splash * state.dropAmpR
                    }

                    SoundType.WATERFALL -> {
                        val flowPower = layer.ambient.primary.coerceIn(0.1f, 1f)
                        val mistBrightness = layer.ambient.secondary.coerceIn(0f, 1f)

                        state.wavePhase += TWO_PI / (sampleRate * 9.5)
                        if (state.wavePhase >= TWO_PI) state.wavePhase -= TWO_PI
                        val breath = 0.92f + 0.08f * sin(state.wavePhase).toFloat()

                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.028f * wL) / 1.028f
                        state.brownR = (state.brownR + 0.028f * wR) / 1.028f
                        state.lpL += (state.brownL - state.lpL) * (0.14f + flowPower * 0.26f)
                        state.lpR += (state.brownR - state.lpR) * (0.14f + flowPower * 0.26f)

                        val pL = nextPinkL(state, wL * 0.62f)
                        val pR = nextPinkR(state, wR * 0.62f)
                        state.lp2L += (pL - state.lp2L) * (0.22f + mistBrightness * 0.45f)
                        state.lp2R += (pR - state.lp2R) * (0.22f + mistBrightness * 0.45f)
                        state.hpL += (state.lp2L - state.hpL) * 0.06f
                        state.hpR += (state.lp2R - state.hpR) * 0.06f

                        val roarL = state.lpL * (0.85f + flowPower * 0.65f)
                        val roarR = state.lpR * (0.85f + flowPower * 0.65f)
                        val mistL = (state.lp2L - state.hpL) * (0.08f + mistBrightness * 0.20f)
                        val mistR = (state.lp2R - state.hpR) * (0.08f + mistBrightness * 0.20f)

                        sampleL = (roarL + mistL) * breath
                        sampleR = (roarR + mistR) * breath
                    }

                    SoundType.BLIZZARD_WIND -> {
                        val howlIntensity = layer.ambient.primary.coerceIn(0f, 1f)
                        val sleetCrisp = layer.ambient.secondary.coerceIn(0f, 1f)

                        state.windSampleCounter++
                        if (state.windSampleCounter >= 3600) {
                            state.windSampleCounter = 0
                            if (rng.nextFloat() < 0.28f + howlIntensity * 0.35f) {
                                state.windTarget1 = 0.25f + rng.nextFloat() * 0.75f
                            }
                            if (rng.nextFloat() < 0.32f) {
                                state.windTarget2 = 0.20f + rng.nextFloat() * 0.80f
                            }
                        }
                        state.windMod1 += (state.windTarget1 - state.windMod1) * 0.000055f
                        state.windMod2 += (state.windTarget2 - state.windMod2) * 0.000075f

                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.75f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.75f)

                        val howlHz = 210f + state.windMod1 * (240f + howlIntensity * 420f)
                        val f1 = (2.0 * sin(PI * howlHz.coerceIn(140f, 1100f) / sampleRate)).toFloat()
                        val q1 = 0.20f - howlIntensity * 0.06f
                        state.bpLowL += f1 * state.bpBandL
                        state.bpBandL += f1 * (pL - state.bpLowL - q1 * state.bpBandL)
                        state.bpLowR += f1 * state.bpBandR
                        state.bpBandR += f1 * (pR - state.bpLowR - q1 * state.bpBandR)

                        val whistleHz = 540f + state.windMod2 * (260f + howlIntensity * 460f)
                        val f2 = (2.0 * sin(PI * whistleHz.coerceIn(300f, 1600f) / sampleRate)).toFloat()
                        state.bpLow2L += f2 * state.bpBand2L
                        state.bpBand2L += f2 * (pL - state.bpLow2L - 0.16f * state.bpBand2L)
                        state.bpLow2R += f2 * state.bpBand2R
                        state.bpBand2R += f2 * (pR - state.bpLow2R - 0.16f * state.bpBand2R)

                        // Ice sleet crisp texture modulated by wind surge
                        val rawSleetL = (rng.nextFloat() - rng.nextFloat()) * 0.35f
                        val rawSleetR = (rng.nextFloat() - rng.nextFloat()) * 0.35f
                        state.hpL += (rawSleetL - state.hpL) * 0.22f
                        state.hpR += (rawSleetR - state.hpR) * 0.22f
                        val sleetGain = (0.04f + sleetCrisp * 0.18f) * (0.45f + 0.55f * state.windMod1)

                        val windGain = 0.14f + howlIntensity * 0.11f
                        sampleL = state.bpBandL * windGain + state.bpBand2L * (windGain * 0.42f * state.windMod2) + (rawSleetL - state.hpL) * sleetGain
                        sampleR = state.bpBandR * windGain + state.bpBand2R * (windGain * 0.42f * state.windMod2) + (rawSleetR - state.hpR) * sleetGain
                    }

                    SoundType.RUSTLING_LEAVES -> {
                        val breezeMotion = layer.ambient.primary.coerceIn(0f, 1f)
                        val crispness = layer.ambient.secondary.coerceIn(0f, 1f)

                        state.windSampleCounter++
                        if (state.windSampleCounter >= 3200) {
                            state.windSampleCounter = 0
                            state.windTarget1 = 0.25f + rng.nextFloat() * 0.75f
                            state.windTarget2 = 0.20f + rng.nextFloat() * 0.80f
                        }
                        state.windMod1 += (state.windTarget1 - state.windMod1) * 0.00010f
                        state.windMod2 += (state.windTarget2 - state.windMod2) * 0.00014f

                        if (rng.nextFloat() < 0.00025f + breezeMotion * 0.00095f) {
                            val pan = rng.nextFloat()
                            val burst = 0.30f + rng.nextFloat() * 0.65f
                            state.crackleEnvL = (state.crackleEnvL + burst * (1f - pan * 0.65f)).coerceAtMost(1f)
                            state.crackleEnvR = (state.crackleEnvR + burst * (0.35f + pan * 0.65f)).coerceAtMost(1f)
                        }
                        state.crackleEnvL *= 0.9965f
                        state.crackleEnvR *= 0.9965f

                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.82f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.82f)
                        val centerHz = 1350f + crispness * 1350f
                        val f = (2.0 * sin(PI * centerHz / sampleRate)).toFloat()
                        state.bpLowL += f * state.bpBandL
                        state.bpBandL += f * (pL - state.bpLowL - 0.55f * state.bpBandL)
                        state.bpLowR += f * state.bpBandR
                        state.bpBandR += f * (pR - state.bpLowR - 0.55f * state.bpBandR)

                        val swayL = 0.35f + 0.45f * state.windMod1 + 0.55f * state.crackleEnvL
                        val swayR = 0.35f + 0.45f * state.windMod2 + 0.55f * state.crackleEnvR
                        sampleL = state.bpBandL * 0.20f * swayL
                        sampleR = state.bpBandR * 0.20f * swayR
                    }

                    SoundType.POND_FROGS -> {
                        val frogActivity = layer.ambient.primary.coerceIn(0f, 1f)
                        val waterAmbience = layer.ambient.secondary.coerceIn(0f, 1f)

                        // Calm pond night water bed
                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.02f * wL) / 1.02f
                        state.brownR = (state.brownR + 0.02f * wR) / 1.02f
                        state.lpL += (state.brownL - state.lpL) * (0.045f + waterAmbience * 0.14f)
                        state.lpR += (state.brownR - state.lpR) * (0.045f + waterAmbience * 0.14f)
                        val waterL = state.lpL * (0.38f + waterAmbience * 0.42f)
                        val waterR = state.lpR * (0.38f + waterAmbience * 0.42f)

                        var frogL = 0f
                        var frogR = 0f
                        if (frogActivity > 0.02f) {
                            if (state.eventActiveSamples > 0) {
                                val progress = 1f - (state.eventActiveSamples.toFloat() / state.eventTotalSamples.toFloat())
                                val bellEnv = sin((progress * PI).toFloat())
                                val ribbitPulse = 0.55f + 0.45f * sin((progress * 10.0 * PI).toFloat())
                                state.auxPhase1 += TWO_PI * state.auxFreq1 / sampleRate
                                if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                                val rawCall = (sin(state.auxPhase1) * 0.65 + sin(state.auxPhase1 * 2.0) * 0.25).toFloat()
                                state.lp2L += (rawCall - state.lp2L) * 0.08f
                                val callAmp = bellEnv * ribbitPulse * (0.08f + frogActivity * 0.09f)
                                val tone = state.lp2L * callAmp
                                frogL = tone * (1f - state.eventPan * 0.72f)
                                frogR = tone * (0.28f + state.eventPan * 0.72f)
                                state.eventActiveSamples--
                            } else if (state.subBurstRemaining > 0) {
                                state.subBurstCooldown--
                                if (state.subBurstCooldown <= 0) {
                                    state.subBurstRemaining--
                                    state.eventTotalSamples = (sampleRate * (0.14 + rng.nextDouble() * 0.07)).toInt()
                                    state.eventActiveSamples = state.eventTotalSamples
                                    state.subBurstCooldown = (sampleRate * (0.18 + rng.nextDouble() * 0.14)).toInt()
                                }
                            } else {
                                state.eventCooldown--
                                if (state.eventCooldown <= 0) {
                                    state.eventPan = 0.15f + rng.nextFloat() * 0.70f
                                    state.auxFreq1 = 98.0 + rng.nextDouble() * 68.0
                                    state.subBurstRemaining = 1 + rng.nextInt(3)
                                    state.subBurstCooldown = 1
                                    val minPause = 2.6 - frogActivity * 1.8
                                    state.eventCooldown = (sampleRate * (minPause + rng.nextDouble() * 2.4)).toInt()
                                }
                            }
                        }

                        sampleL = waterL + frogL
                        sampleR = waterR + frogR
                    }

                    SoundType.SUMMER_CICADAS -> {
                        val pulseRate = layer.ambient.primary.coerceIn(0f, 1f)
                        val warmth = layer.ambient.secondary.coerceIn(0f, 1f)

                        val swellHz = 0.20 + pulseRate * 0.45
                        state.wavePhase += TWO_PI * swellHz / sampleRate
                        if (state.wavePhase >= TWO_PI) state.wavePhase -= TWO_PI
                        val pulseEnv = 0.42f + 0.58f * ((1.0 - cos(state.wavePhase)) * 0.5).toFloat()

                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.72f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.72f)

                        val centerHz = 2850f + warmth * 950f
                        val f = (2.0 * sin(PI * centerHz / sampleRate)).toFloat()
                        state.bpLowL += f * state.bpBandL
                        state.bpBandL += f * (pL - state.bpLowL - 0.30f * state.bpBandL)
                        state.bpLowR += f * state.bpBandR
                        state.bpBandR += f * (pR - state.bpLowR - 0.30f * state.bpBandR)

                        state.auxPhase1 += TWO_PI * 3380.0 / sampleRate
                        state.auxPhase2 += TWO_PI * 3840.0 / sampleRate
                        if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                        if (state.auxPhase2 >= TWO_PI) state.auxPhase2 -= TWO_PI
                        val shimmer = ((sin(state.auxPhase1) + sin(state.auxPhase2)) * 0.014).toFloat() * pulseEnv

                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.02f * wL) / 1.02f
                        state.brownR = (state.brownR + 0.02f * wR) / 1.02f

                        val cicadaGain = (0.08f + warmth * 0.07f) * pulseEnv
                        sampleL = state.brownL * 0.38f + state.bpBandL * cicadaGain + shimmer
                        sampleR = state.brownR * 0.38f + state.bpBandR * cicadaGain + shimmer
                    }

                    SoundType.HEARTBEAT -> {
                        val pace = layer.ambient.primary.coerceIn(0f, 1f)
                        val depth = layer.ambient.secondary.coerceIn(0f, 1f)

                        val bpm = 45.0 + pace * 35.0
                        val cycleSamples = (sampleRate * 60.0 / bpm).toInt().coerceAtLeast(22050)
                        val dubOffset = (cycleSamples * 0.23).toInt().coerceIn(8000, 14000)

                        if (state.cycleCounter == 0) {
                            state.auxEnv1 = 1f // Lub
                            state.auxFreq1 = 68.0
                        } else if (state.cycleCounter == dubOffset) {
                            state.auxEnv2 = 0.68f // Dub
                            state.auxFreq2 = 82.0
                        }
                        state.cycleCounter = (state.cycleCounter + 1) % cycleSamples

                        if (state.auxEnv1 > 0.0005f) {
                            state.auxFreq1 += (38.0 - state.auxFreq1) * 0.0008
                            state.auxPhase1 += TWO_PI * state.auxFreq1 / sampleRate
                            if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                            state.auxEnv1 *= 0.99905f
                        }
                        if (state.auxEnv2 > 0.0005f) {
                            state.auxFreq2 += (45.0 - state.auxFreq2) * 0.0010
                            state.auxPhase2 += TWO_PI * state.auxFreq2 / sampleRate
                            if (state.auxPhase2 >= TWO_PI) state.auxPhase2 -= TWO_PI
                            state.auxEnv2 *= 0.99885f
                        }

                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.016f * wL) / 1.016f
                        state.brownR = (state.brownR + 0.016f * wR) / 1.016f
                        state.lpL += (state.brownL - state.lpL) * 0.035f
                        state.lpR += (state.brownR - state.lpR) * 0.035f

                        val thump = (sin(state.auxPhase1).toFloat() * state.auxEnv1 +
                            sin(state.auxPhase2).toFloat() * state.auxEnv2) * (0.28f + depth * 0.24f)
                        sampleL = thump + state.lpL * (0.14f + depth * 0.22f)
                        sampleR = thump + state.lpR * (0.14f + depth * 0.22f)
                    }

                    SoundType.AIRPLANE_CABIN -> {
                        val rumble = layer.ambient.primary.coerceIn(0f, 1f)
                        val airflow = layer.ambient.secondary.coerceIn(0f, 1f)

                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.025f * wL) / 1.025f
                        state.brownR = (state.brownR + 0.025f * wR) / 1.025f
                        state.lpL += (state.brownL - state.lpL) * (0.055f + rumble * 0.14f)
                        state.lpR += (state.brownR - state.lpR) * (0.055f + rumble * 0.14f)

                        val pL = nextPinkL(state, wL * 0.65f)
                        val pR = nextPinkR(state, wR * 0.65f)
                        state.lp2L += (pL - state.lp2L) * (0.12f + airflow * 0.30f)
                        state.lp2R += (pR - state.lp2R) * (0.12f + airflow * 0.30f)

                        state.motorPhase += TWO_PI * (54.0 + rumble * 8.0) / sampleRate
                        if (state.motorPhase >= TWO_PI) state.motorPhase -= TWO_PI
                        val engine = (sin(state.motorPhase) * 0.026 + sin(state.motorPhase * 1.5) * 0.012).toFloat() * (0.4f + rumble * 0.6f)

                        sampleL = state.lpL * (0.95f + rumble * 0.45f) + state.lp2L * (0.06f + airflow * 0.14f) + engine
                        sampleR = state.lpR * (0.95f + rumble * 0.45f) + state.lp2R * (0.06f + airflow * 0.14f) + engine
                    }

                    SoundType.CAR_IN_RAIN -> {
                        val roadHum = layer.ambient.primary.coerceIn(0f, 1f)
                        val windshieldRain = layer.ambient.secondary.coerceIn(0f, 1f)

                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.024f * wL) / 1.024f
                        state.brownR = (state.brownR + 0.024f * wR) / 1.024f
                        state.lpL += (state.brownL - state.lpL) * (0.045f + roadHum * 0.12f)
                        state.lpR += (state.brownR - state.lpR) * (0.045f + roadHum * 0.12f)

                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.72f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.72f)
                        state.lp2L += (pL - state.lp2L) * (0.14f + windshieldRain * 0.24f)
                        state.lp2R += (pR - state.lp2R) * (0.14f + windshieldRain * 0.24f)

                        if (rng.nextFloat() < 0.00018f + windshieldRain * 0.00075f) {
                            val pan = rng.nextFloat()
                            val amp = 0.035f + rng.nextFloat() * 0.055f
                            state.dropAmpL = amp * (1f - pan * 0.75f)
                            state.dropAmpR = amp * (0.25f + pan * 0.75f)
                            state.dropFreq = 620.0 + rng.nextDouble() * 880.0
                        }
                        state.dropPhase += TWO_PI * state.dropFreq / sampleRate
                        if (state.dropPhase >= TWO_PI) state.dropPhase -= TWO_PI
                        val drop = sin(state.dropPhase).toFloat()
                        state.dropAmpL *= 0.990f
                        state.dropAmpR *= 0.990f

                        sampleL = state.lpL * (0.75f + roadHum * 0.65f) + state.lp2L * (0.06f + windshieldRain * 0.16f) + drop * state.dropAmpL
                        sampleR = state.lpR * (0.75f + roadHum * 0.65f) + state.lp2R * (0.06f + windshieldRain * 0.16f) + drop * state.dropAmpR
                    }

                    SoundType.SPACESHIP_HUM -> {
                        val engineDrone = layer.ambient.primary.coerceIn(0f, 1f)
                        val shimmerLevel = layer.ambient.secondary.coerceIn(0f, 1f)

                        val baseHz = 46.0 + engineDrone * 14.0
                        state.auxPhase1 += TWO_PI * baseHz / sampleRate
                        state.auxPhase2 += TWO_PI * (baseHz + 0.35) / sampleRate
                        state.auxPhase3 += TWO_PI * (baseHz * 2.0) / sampleRate
                        state.auxPhase4 += TWO_PI * (baseHz * 3.0 + 0.2) / sampleRate
                        if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                        if (state.auxPhase2 >= TWO_PI) state.auxPhase2 -= TWO_PI
                        if (state.auxPhase3 >= TWO_PI) state.auxPhase3 -= TWO_PI
                        if (state.auxPhase4 >= TWO_PI) state.auxPhase4 -= TWO_PI

                        val coreL = (sin(state.auxPhase1) * 0.14 + sin(state.auxPhase3) * 0.05).toFloat()
                        val coreR = (sin(state.auxPhase2) * 0.14 + sin(state.auxPhase3) * 0.05).toFloat()
                        val shimmer = (sin(state.auxPhase4) * 0.045 * shimmerLevel).toFloat()

                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.018f * wL) / 1.018f
                        state.brownR = (state.brownR + 0.018f * wR) / 1.018f
                        state.lpL += (state.brownL - state.lpL) * 0.05f
                        state.lpR += (state.brownR - state.lpR) * 0.05f

                        sampleL = coreL * (0.65f + engineDrone * 0.45f) + shimmer + state.lpL * 0.55f
                        sampleR = coreR * (0.65f + engineDrone * 0.45f) + shimmer + state.lpR * 0.55f
                    }

                    SoundType.WASHING_MACHINE -> {
                        val cadence = layer.ambient.primary.coerceIn(0f, 1f)
                        val drumWarmth = layer.ambient.secondary.coerceIn(0f, 1f)

                        val tumbleHz = 0.55 + cadence * 0.80
                        state.wavePhase += TWO_PI * tumbleHz / sampleRate
                        if (state.wavePhase >= TWO_PI) state.wavePhase -= TWO_PI
                        val swish = (0.35f + 0.65f * ((1.0 - cos(state.wavePhase)) * 0.5).toFloat())

                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.72f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.72f)
                        val f = (2.0 * sin(PI * (220.0 + cadence * 120.0) / sampleRate)).toFloat()
                        state.bpLowL += f * state.bpBandL
                        state.bpBandL += f * (pL - state.bpLowL - 0.55f * state.bpBandL)
                        state.bpLowR += f * state.bpBandR
                        state.bpBandR += f * (pR - state.bpLowR - 0.55f * state.bpBandR)

                        state.motorPhase += TWO_PI * (56.0 + cadence * 12.0) / sampleRate
                        if (state.motorPhase >= TWO_PI) state.motorPhase -= TWO_PI
                        val drumHum = (sin(state.motorPhase) * 0.042 + sin(state.motorPhase * 2.0) * 0.016).toFloat() *
                            (0.4f + drumWarmth * 0.6f)

                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.02f * wL) / 1.02f
                        state.brownR = (state.brownR + 0.02f * wR) / 1.02f
                        state.lpL += (state.brownL - state.lpL) * (0.04f + drumWarmth * 0.12f)
                        state.lpR += (state.brownR - state.lpR) * (0.04f + drumWarmth * 0.12f)

                        sampleL = state.bpBandL * 0.18f * swish + state.lpL * 0.85f + drumHum
                        sampleR = state.bpBandR * 0.18f * swish + state.lpR * 0.85f + drumHum
                    }

                    SoundType.CLOCK_TICK -> {
                        val cadence = layer.ambient.primary.coerceIn(0f, 1f)
                        val crispness = layer.ambient.secondary.coerceIn(0f, 1f)

                        val ticksPerMin = 44.0 + cadence * 28.0 // 44..72 ticks/min
                        val intervalSamples = (sampleRate * 60.0 / ticksPerMin).toInt().coerceAtLeast(18000)

                        if (state.cycleCounter == 0) {
                            state.auxEnv1 = 1f
                            state.tickIsTock = !state.tickIsTock
                            state.auxFreq1 = if (state.tickIsTock) 640.0 else 790.0
                            state.auxFreq2 = if (state.tickIsTock) 300.0 else 360.0
                        }
                        state.cycleCounter = (state.cycleCounter + 1) % intervalSamples

                        state.auxPhase1 += TWO_PI * state.auxFreq1 / sampleRate
                        state.auxPhase2 += TWO_PI * state.auxFreq2 / sampleRate
                        if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                        if (state.auxPhase2 >= TWO_PI) state.auxPhase2 -= TWO_PI

                        val rawTick = (sin(state.auxPhase1) * 0.55 + sin(state.auxPhase2) * 0.45).toFloat() * state.auxEnv1
                        state.auxEnv1 *= 0.9942f

                        val cutoff = 0.07f + crispness * 0.36f
                        state.lpL += (rawTick - state.lpL) * cutoff
                        state.lpR += (rawTick - state.lpR) * cutoff

                        val panBias = if (state.tickIsTock) 0.56f else 0.44f
                        val bodyL = state.lpL * (0.48f * (1.15f - panBias))
                        val bodyR = state.lpR * (0.48f * (0.15f + panBias))

                        // Whisper-quiet room air so silence never feels sterile
                        val pAir = (rng.nextFloat() - rng.nextFloat()) * 0.008f
                        sampleL = bodyL + pAir
                        sampleR = bodyR + pAir
                    }

                    SoundType.PELLET_STOVE -> {
                        val blowerHumLevel = layer.ambient.primary.coerceIn(0f, 1f)
                        val pelletDropRate = layer.ambient.secondary.coerceIn(0f, 1f)

                        // 1. Cozy stove chamber firebed & gentle muffled combustion warmth
                        val wL = rng.nextFloat() * 2f - 1f
                        val wR = rng.nextFloat() * 2f - 1f
                        state.brownL = (state.brownL + 0.021f * wL) / 1.021f
                        state.brownR = (state.brownR + 0.021f * wR) / 1.021f
                        state.lpL += (state.brownL - state.lpL) * 0.09f
                        state.lpR += (state.brownR - state.lpR) * 0.09f

                        val pL = nextPinkL(state, wL * 0.45f)
                        val pR = nextPinkR(state, wR * 0.45f)
                        state.lp2L += (pL - state.lp2L) * 0.065f
                        state.lp2R += (pR - state.lp2R) * 0.065f

                        // Subtle muffled flame crackle inside glass chamber
                        if (rng.nextFloat() < 0.00028f) {
                            val pan = rng.nextFloat()
                            val burst = 0.16f + rng.nextFloat() * 0.25f
                            state.crackleEnvL = burst * (1f - pan * 0.6f)
                            state.crackleEnvR = burst * (0.4f + pan * 0.6f)
                        }
                        state.crackleEnvL *= 0.985f
                        state.crackleEnvR *= 0.985f
                        val fireL = state.lpL * 0.88f + state.lp2L * 0.10f + wL * state.crackleEnvL * 0.07f
                        val fireR = state.lpR * 0.88f + state.lp2R * 0.10f + wR * state.crackleEnvR * 0.07f

                        // 2. Periodical auger & blower motor humming cycle
                        // Auger engages periodically (~every 8.5s for ~2.6s) with smooth ramp over steady quiet convection fan
                        val augerCycleSamples = sampleRate * 9
                        val augerActiveSamples = (sampleRate * 2.8).toInt()
                        state.cycleCounter = (state.cycleCounter + 1) % augerCycleSamples
                        val targetAugerEnv = if (state.cycleCounter < augerActiveSamples) 1f else 0f
                        state.auxEnv1 += (targetAugerEnv - state.auxEnv1) * 0.00018f

                        state.motorPhase += TWO_PI * 92.0 / sampleRate
                        if (state.motorPhase >= TWO_PI) state.motorPhase -= TWO_PI
                        val steadyFanHum = (sin(state.motorPhase * 0.6) * 0.015).toFloat() * (0.25f + blowerHumLevel * 0.55f)
                        val periodicAugerHum = (sin(state.motorPhase) * 0.042 + sin(state.motorPhase * 2.0) * 0.018).toFloat() *
                            state.auxEnv1 * (0.15f + blowerHumLevel * 0.85f)

                        // 3. Pellets periodically dropping into the stove container / burn pot
                        if (pelletDropRate > 0.02f) {
                            if (state.subBurstRemaining > 0) {
                                state.subBurstCooldown--
                                if (state.subBurstCooldown <= 0) {
                                    state.subBurstRemaining--
                                    val pan = 0.25f + rng.nextFloat() * 0.50f
                                    val amp = 0.09f + rng.nextFloat() * 0.11f
                                    state.dropAmpL = amp * (1f - pan * 0.65f)
                                    state.dropAmpR = amp * (0.35f + pan * 0.65f)
                                    state.dropFreq = 980.0 + rng.nextDouble() * 1150.0
                                    state.drop2AmpL = state.dropAmpL * 0.45f
                                    state.drop2AmpR = state.dropAmpR * 0.45f
                                    state.drop2Freq = state.dropFreq * 1.68
                                    state.subBurstCooldown = (sampleRate * (0.065 + rng.nextDouble() * 0.11)).toInt()
                                }
                            } else {
                                state.eventCooldown--
                                if (state.eventCooldown <= 0) {
                                    state.subBurstRemaining = 1 + rng.nextInt(3)
                                    state.subBurstCooldown = 1
                                    val minWait = 3.2 - pelletDropRate * 2.2
                                    state.eventCooldown = (sampleRate * (minWait + rng.nextDouble() * 2.6)).toInt()
                                }
                            }
                        }

                        state.dropPhase += TWO_PI * state.dropFreq / sampleRate
                        state.drop2Phase += TWO_PI * state.drop2Freq / sampleRate
                        if (state.dropPhase >= TWO_PI) state.dropPhase -= TWO_PI
                        if (state.drop2Phase >= TWO_PI) state.drop2Phase -= TWO_PI
                        val pelletTink = (sin(state.dropPhase) * 0.72 + sin(state.drop2Phase) * 0.28).toFloat()
                        state.dropAmpL *= 0.992f
                        state.dropAmpR *= 0.992f
                        state.drop2AmpL *= 0.986f
                        state.drop2AmpR *= 0.986f

                        val clinkL = pelletTink * state.dropAmpL + sin(state.drop2Phase).toFloat() * state.drop2AmpL * 0.4f
                        val clinkR = pelletTink * state.dropAmpR + sin(state.drop2Phase).toFloat() * state.drop2AmpR * 0.4f

                        sampleL = fireL + steadyFanHum + periodicAugerHum + clinkL
                        sampleR = fireR + steadyFanHum + periodicAugerHum + clinkR
                    }

                    SoundType.SINGING_BOWL -> {
                        val strikeFreq = layer.ambient.primary.coerceIn(0f, 1f)
                        val sustain = layer.ambient.secondary.coerceIn(0f, 1f)

                        state.eventCooldown--
                        if (state.eventCooldown <= 0) {
                            val notes = doubleArrayOf(216.0, 243.0, 270.0, 288.0)
                            state.auxFreq1 = notes[rng.nextInt(notes.size)]
                            state.auxEnv2 = 1f // trigger target ramp
                            state.eventPan = 0.30f + rng.nextFloat() * 0.40f
                            val intervalSec = 13.0 - strikeFreq * 7.5
                            state.eventCooldown = (sampleRate * (intervalSec + rng.nextDouble() * 3.0)).toInt()
                        }

                        // Soft mallet attack envelope avoids click, long smooth exponential decay
                        if (state.auxEnv2 > 0.01f) {
                            state.auxEnv1 += (1f - state.auxEnv1) * 0.0025f
                            if (state.auxEnv1 >= 0.94f) {
                                state.auxEnv2 = 0f
                            }
                        } else {
                            val decayCoeff = 0.999982f + sustain * 0.000011f
                            state.auxEnv1 *= decayCoeff
                        }

                        state.auxPhase1 += TWO_PI * state.auxFreq1 / sampleRate
                        state.auxPhase2 += TWO_PI * (state.auxFreq1 * 2.756) / sampleRate
                        state.auxPhase3 += TWO_PI * (state.auxFreq1 * 5.404) / sampleRate
                        state.auxPhase4 += TWO_PI * 1.4 / sampleRate
                        if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                        if (state.auxPhase2 >= TWO_PI) state.auxPhase2 -= TWO_PI
                        if (state.auxPhase3 >= TWO_PI) state.auxPhase3 -= TWO_PI
                        if (state.auxPhase4 >= TWO_PI) state.auxPhase4 -= TWO_PI

                        val shimmer = 0.88f + 0.12f * sin(state.auxPhase4).toFloat()
                        val overtoneFade = (state.auxEnv1 * state.auxEnv1).coerceIn(0f, 1f)
                        val tone = (sin(state.auxPhase1).toFloat() * 0.24f * state.auxEnv1 +
                            sin(state.auxPhase2).toFloat() * 0.065f * overtoneFade +
                            sin(state.auxPhase3).toFloat() * 0.022f * overtoneFade) * shimmer

                        sampleL = tone * (1.08f - state.eventPan * 0.24f)
                        sampleR = tone * (0.84f + state.eventPan * 0.24f)
                    }

                    SoundType.WIND_CHIMES -> {
                        val chimeRate = layer.ambient.primary.coerceIn(0f, 1f)
                        val shimmer = layer.ambient.secondary.coerceIn(0f, 1f)

                        // Soft airy breeze cushion
                        val pL = nextPinkL(state, (rng.nextFloat() - rng.nextFloat()) * 0.5f)
                        val pR = nextPinkR(state, (rng.nextFloat() - rng.nextFloat()) * 0.5f)
                        state.lpL += (pL - state.lpL) * 0.08f
                        state.lpR += (pR - state.lpR) * 0.08f

                        state.eventCooldown--
                        if (state.eventCooldown <= 0) {
                            val pentatonic = doubleArrayOf(523.25, 587.33, 659.25, 783.99, 880.0, 1046.50)
                            val note = pentatonic[rng.nextInt(pentatonic.size)]
                            val pan = 0.15f + rng.nextFloat() * 0.70f
                            val amp = 0.09f + rng.nextFloat() * 0.08f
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
                            val minGap = 2.8 - chimeRate * 2.1
                            state.eventCooldown = (sampleRate * (minGap + rng.nextDouble() * 1.9)).toInt()
                        }

                        state.auxPhase1 += TWO_PI * state.auxFreq1 / sampleRate
                        state.auxPhase2 += TWO_PI * (state.auxFreq1 * 2.003) / sampleRate
                        state.auxPhase3 += TWO_PI * state.auxFreq2 / sampleRate
                        state.auxPhase4 += TWO_PI * (state.auxFreq2 * 2.002) / sampleRate
                        if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                        if (state.auxPhase2 >= TWO_PI) state.auxPhase2 -= TWO_PI
                        if (state.auxPhase3 >= TWO_PI) state.auxPhase3 -= TWO_PI
                        if (state.auxPhase4 >= TWO_PI) state.auxPhase4 -= TWO_PI

                        state.auxEnv1 *= 0.999935f
                        state.auxEnv2 *= 0.999935f

                        val voice1 = (sin(state.auxPhase1) * 0.78 + sin(state.auxPhase2) * (0.10 + shimmer * 0.16)).toFloat() * state.auxEnv1
                        val voice2 = (sin(state.auxPhase3) * 0.78 + sin(state.auxPhase4) * (0.10 + shimmer * 0.16)).toFloat() * state.auxEnv2

                        sampleL = state.lpL * 0.09f + voice1 * state.dropAmpL + voice2 * state.drop2AmpL
                        sampleR = state.lpR * 0.09f + voice1 * state.dropAmpR + voice2 * state.drop2AmpR
                    }

                    SoundType.WARM_DRONE_PAD -> {
                        val swellDepth = layer.ambient.primary.coerceIn(0f, 1f)
                        val richness = layer.ambient.secondary.coerceIn(0f, 1f)

                        state.wavePhase += TWO_PI / (sampleRate * 11.0)
                        if (state.wavePhase >= TWO_PI) state.wavePhase -= TWO_PI
                        val breath = (1f - swellDepth * 0.48f) + swellDepth * 0.48f * ((1.0 - cos(state.wavePhase)) * 0.5).toFloat()

                        // Warm D-minor/A suspended ambient pad: 110 Hz, 164.81 Hz, 220 Hz, 246.94 Hz + soft stereo detune
                        state.auxPhase1 += TWO_PI * 110.0 / sampleRate
                        state.auxPhase2 += TWO_PI * 164.81 / sampleRate
                        state.auxPhase3 += TWO_PI * 220.4 / sampleRate
                        state.auxPhase4 += TWO_PI * 219.6 / sampleRate
                        state.auxPhase5 += TWO_PI * 246.94 / sampleRate
                        state.auxPhase6 += TWO_PI * 329.63 / sampleRate
                        if (state.auxPhase1 >= TWO_PI) state.auxPhase1 -= TWO_PI
                        if (state.auxPhase2 >= TWO_PI) state.auxPhase2 -= TWO_PI
                        if (state.auxPhase3 >= TWO_PI) state.auxPhase3 -= TWO_PI
                        if (state.auxPhase4 >= TWO_PI) state.auxPhase4 -= TWO_PI
                        if (state.auxPhase5 >= TWO_PI) state.auxPhase5 -= TWO_PI
                        if (state.auxPhase6 >= TWO_PI) state.auxPhase6 -= TWO_PI

                        val rawL = (sin(state.auxPhase1) * 0.12 +
                            sin(state.auxPhase2) * 0.08 +
                            sin(state.auxPhase3) * 0.06 +
                            (sin(state.auxPhase5) * 0.045 + sin(state.auxPhase6) * 0.03) * richness).toFloat()
                        val rawR = (sin(state.auxPhase1) * 0.12 +
                            sin(state.auxPhase2) * 0.08 +
                            sin(state.auxPhase4) * 0.06 +
                            (sin(state.auxPhase5) * 0.045 + sin(state.auxPhase6) * 0.03) * richness).toFloat()

                        state.lpL += (rawL - state.lpL) * (0.04f + richness * 0.08f)
                        state.lpR += (rawR - state.lpR) * (0.04f + richness * 0.08f)

                        sampleL = state.lpL * breath
                        sampleR = state.lpR * breath
                    }

                    SoundType.BINAURAL_BEATS -> {
                        val targetL = layer.binaural.leftHz.toDouble().coerceIn(40.0, 600.0)
                        val targetR = layer.binaural.rightHz.toDouble().coerceIn(40.0, 600.0)
                        state.currentFreqL += (targetL - state.currentFreqL) * 0.002
                        state.currentFreqR += (targetR - state.currentFreqR) * 0.002

                        state.phaseL += TWO_PI * state.currentFreqL / sampleRate
                        state.phaseR += TWO_PI * state.currentFreqR / sampleRate
                        if (state.phaseL >= TWO_PI) state.phaseL -= TWO_PI
                        if (state.phaseR >= TWO_PI) state.phaseR -= TWO_PI

                        sampleL = sin(state.phaseL).toFloat() * 0.30f
                        sampleR = sin(state.phaseR).toFloat() * 0.30f
                    }

                    SoundType.LOCAL_AUDIO -> Unit
                }

                val driftGain = if (organicDrift && layer.type != SoundType.BINAURAL_BEATS) {
                    state.driftPhase += state.driftSpeed
                    if (state.driftPhase >= TWO_PI) state.driftPhase -= TWO_PI
                    1f - 0.18f * ((1.0 - cos(state.driftPhase)) * 0.5).toFloat()
                } else {
                    1f
                }

                mixL += sampleL * state.smoothedGain * driftGain
                mixR += sampleR * state.smoothedGain * driftGain
            }

            if (chimeEnv > 0.0002f) {
                chimePhase1 += TWO_PI * activeChimeHz / sampleRate
                chimePhase2 += TWO_PI * (activeChimeHz * 2.003) / sampleRate
                if (chimePhase1 >= TWO_PI) chimePhase1 -= TWO_PI
                if (chimePhase2 >= TWO_PI) chimePhase2 -= TWO_PI
                val chimeSample = ((sin(chimePhase1) * 0.78 + sin(chimePhase2) * 0.22) * chimeEnv).toFloat()
                chimeEnv *= 0.99990f
                mixL += chimeSample
                mixR += chimeSample
            } else {
                chimeEnv = 0f
            }

            val shapedL: Float
            val shapedR: Float
            if (warmthAlpha < 0.999f) {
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
            val limitedL = tanh(scaledL.toDouble()).toFloat()
            val limitedR = tanh(scaledR.toDouble()).toFloat()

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
