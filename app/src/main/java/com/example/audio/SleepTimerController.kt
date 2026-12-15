package com.example.audio

import com.example.model.SleepTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Manages the sleep timer countdown and smooth fade-out multiplier as the timer concludes.
 */
class SleepTimerController(
    private val scope: CoroutineScope,
    private val onFadeFactorChanged: (Float) -> Unit,
    private val onTimerFinished: () -> Unit,
    private val nowMs: () -> Long = { System.nanoTime() / 1_000_000L }
) {
    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private val lock = Any()
    private var timerJob: Job? = null
    private var generation: Long = 0L
    private var fadeOutWindowMs: Long = 10_000L

    fun start(minutes: Int, fadeDurationSeconds: Int) {
        if (minutes <= 0) {
            cancel()
            return
        }
        val myGen: Long
        val totalMs = minutes * 60_000L
        val endTimeMs: Long
        synchronized(lock) {
            generation++
            myGen = generation
            timerJob?.cancel()
            fadeOutWindowMs = (fadeDurationSeconds.coerceIn(2, 30) * 1000L).coerceAtMost(totalMs / 2L)
            endTimeMs = nowMs() + totalMs
            _state.value = SleepTimerState(
                isActive = true,
                totalDurationMs = totalMs,
                remainingMs = totalMs,
                isFadingOut = false
            )
        }
        var lastAppliedFactor = 1f
        onFadeFactorChanged(1f)

        val job = scope.launch {
            var remainingMs = totalMs
            while (true) {
                val tickMs = if (remainingMs > fadeOutWindowMs + 1_500L) 1000L else 250L
                delay(tickMs)
                var finished = false
                var factorToApply: Float? = null
                synchronized(lock) {
                    if (generation != myGen) return@launch
                    val remaining = (endTimeMs - nowMs()).coerceAtLeast(0L)
                    remainingMs = remaining
                    val fading = remaining <= fadeOutWindowMs && fadeOutWindowMs > 0L
                    val nextFactor = if (fading) {
                        (remaining.toFloat() / fadeOutWindowMs.toFloat()).coerceIn(0f, 1f)
                    } else {
                        1f
                    }
                    if (kotlin.math.abs(nextFactor - lastAppliedFactor) > 0.0005f) {
                        lastAppliedFactor = nextFactor
                        factorToApply = nextFactor
                    }
                    if (remaining <= 0L) {
                        finished = true
                    } else {
                        _state.value = SleepTimerState(
                            isActive = true,
                            totalDurationMs = totalMs,
                            remainingMs = remaining,
                            isFadingOut = fading
                        )
                    }
                }
                factorToApply?.let(onFadeFactorChanged)
                if (finished) {
                    break
                }
            }
            val shouldFinish = synchronized(lock) {
                if (generation != myGen) {
                    false
                } else {
                    _state.value = SleepTimerState()
                    true
                }
            }
            if (!shouldFinish) return@launch
            onTimerFinished()
            // Restore fade factor after playback pauses so the next manual play starts at full mix level.
            delay(150L)
            val shouldRestore = synchronized(lock) { generation == myGen }
            if (shouldRestore) {
                onFadeFactorChanged(1f)
            }
        }
        synchronized(lock) {
            if (generation == myGen) {
                timerJob = job
            } else {
                job.cancel()
            }
        }
    }

    fun cancel() {
        synchronized(lock) {
            generation++
            timerJob?.cancel()
            timerJob = null
            _state.value = SleepTimerState()
        }
        onFadeFactorChanged(1f)
    }
}
