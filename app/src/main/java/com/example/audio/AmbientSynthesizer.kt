package com.example.audio

import com.example.model.SoundLayer
import com.example.model.SoundType
import kotlin.math.PI
import kotlin.math.cos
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
    }

    private val layerStates = HashMap<String, LayerDspState>()
    private val rng = Random(System.nanoTime())
    private var smoothedMasterGain = 0f

    fun reset() {
        layerStates.clear()
        smoothedMasterGain = 0f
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
        fadeCoeff: Float = 0.0015f
    ) {
        val activeIds = HashSet<String>(layers.size)
        for (layer in layers) {
            if (layer.type != SoundType.LOCAL_AUDIO) {
                activeIds.add(layer.id)
                if (!layerStates.containsKey(layer.id)) {
                    layerStates[layer.id] = LayerDspState().apply {
                        currentFreqL = layer.binaural.leftHz.toDouble()
                        currentFreqR = layer.binaural.rightHz.toDouble()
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

                mixL += sampleL * state.smoothedGain
                mixR += sampleR * state.smoothedGain
            }

            val scaledL = mixL * smoothedMasterGain
            val scaledR = mixR * smoothedMasterGain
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
