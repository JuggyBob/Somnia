package com.example.audio

import com.example.model.SleepStage
import com.example.model.SleepTimerState
import com.example.model.StagedSleepConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Manages single-stage sleep timer countdowns as well as two-stage sleep schedules
 * (Stage 1 soundscape -> Stage 2 preset or binaural frequency transition -> optional fade-out).
 */
class SleepTimerController(
    private val scope: CoroutineScope,
    private val onFadeFactorChanged: (Float) -> Unit,
    private val onTimerFinished: () -> Unit,
    private val onStageTransition: (StagedSleepConfig) -> Unit = {},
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
                isFadingOut = false,
                isStaged = false,
                currentStage = SleepStage.STAGE_1,
                stageRemainingMs = totalMs,
                stageTotalMs = totalMs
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
                            isFadingOut = fading,
                            isStaged = false,
                            currentStage = SleepStage.STAGE_1,
                            stageRemainingMs = remaining,
                            stageTotalMs = totalMs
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

    fun startStaged(
        rawConfig: StagedSleepConfig,
        fadeDurationSeconds: Int,
        stage2Label: String? = null
    ) {
        val stage1Minutes = rawConfig.stage1Minutes.coerceIn(1, 240)
        val stage2Minutes = rawConfig.stage2Minutes.coerceIn(0, 480)
        val config = rawConfig.copy(
            stage1Minutes = stage1Minutes,
            stage2Minutes = stage2Minutes
        )

        val stage1Ms = stage1Minutes * 60_000L
        val stage2Ms = stage2Minutes * 60_000L
        val totalMs = stage1Ms + stage2Ms

        val myGen: Long
        val startMs = nowMs()
        val stage1EndMs = startMs + stage1Ms

        synchronized(lock) {
            generation++
            myGen = generation
            timerJob?.cancel()
            fadeOutWindowMs = if (stage2Ms > 0L) {
                (fadeDurationSeconds.coerceIn(2, 30) * 1000L).coerceAtMost(stage2Ms / 2L)
            } else {
                0L
            }
            _state.value = SleepTimerState(
                isActive = true,
                totalDurationMs = totalMs,
                remainingMs = totalMs,
                isFadingOut = false,
                isStaged = true,
                currentStage = SleepStage.STAGE_1,
                stageRemainingMs = stage1Ms,
                stageTotalMs = stage1Ms,
                stage2Label = stage2Label
            )
        }
        var lastAppliedFactor = 1f
        onFadeFactorChanged(1f)

        val job = scope.launch {
            var currentStage = SleepStage.STAGE_1
            var currentStageEndMs = stage1EndMs
            var stageTotalMs = stage1Ms
            var remainingStageMs = stage1Ms

            while (true) {
                val nearStageEnd = remainingStageMs <= fadeOutWindowMs + 1_500L
                delay(if (nearStageEnd) 250L else 1000L)

                var triggerTransition = false
                var continueIndefinitelyAfterTransition = false
                var finished = false
                var factorToApply: Float? = null

                synchronized(lock) {
                    if (generation != myGen) return@launch
                    val now = nowMs()
                    remainingStageMs = (currentStageEndMs - now).coerceAtLeast(0L)

                    if (currentStage == SleepStage.STAGE_1) {
                        if (remainingStageMs <= 0L) {
                            triggerTransition = true
                            if (stage2Ms == 0L) {
                                continueIndefinitelyAfterTransition = true
                                _state.value = SleepTimerState()
                            } else {
                                currentStage = SleepStage.STAGE_2
                                stageTotalMs = stage2Ms
                                currentStageEndMs = now + stage2Ms
                                remainingStageMs = stage2Ms
                                _state.value = SleepTimerState(
                                    isActive = true,
                                    totalDurationMs = totalMs,
                                    remainingMs = stage2Ms,
                                    isFadingOut = false,
                                    isStaged = true,
                                    currentStage = SleepStage.STAGE_2,
                                    stageRemainingMs = stage2Ms,
                                    stageTotalMs = stage2Ms,
                                    stage2Label = stage2Label
                                )
                            }
                        } else {
                            val totalRemaining = remainingStageMs + stage2Ms
                            _state.value = SleepTimerState(
                                isActive = true,
                                totalDurationMs = totalMs,
                                remainingMs = totalRemaining,
                                isFadingOut = false,
                                isStaged = true,
                                currentStage = SleepStage.STAGE_1,
                                stageRemainingMs = remainingStageMs,
                                stageTotalMs = stageTotalMs,
                                stage2Label = stage2Label
                            )
                        }
                    } else {
                        val fading = remainingStageMs <= fadeOutWindowMs && fadeOutWindowMs > 0L
                        val nextFactor = if (fading) {
                            (remainingStageMs.toFloat() / fadeOutWindowMs.toFloat()).coerceIn(0f, 1f)
                        } else {
                            1f
                        }
                        if (kotlin.math.abs(nextFactor - lastAppliedFactor) > 0.0005f) {
                            lastAppliedFactor = nextFactor
                            factorToApply = nextFactor
                        }
                        if (remainingStageMs <= 0L) {
                            finished = true
                        } else {
                            _state.value = SleepTimerState(
                                isActive = true,
                                totalDurationMs = totalMs,
                                remainingMs = remainingStageMs,
                                isFadingOut = fading,
                                isStaged = true,
                                currentStage = SleepStage.STAGE_2,
                                stageRemainingMs = remainingStageMs,
                                stageTotalMs = stageTotalMs,
                                stage2Label = stage2Label
                            )
                        }
                    }
                }

                factorToApply?.let(onFadeFactorChanged)
                if (triggerTransition) {
                    onStageTransition(config)
                    if (continueIndefinitelyAfterTransition) {
                        return@launch
                    }
                }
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
