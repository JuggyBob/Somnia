package com.example.audio

import com.example.model.FocusConfig
import com.example.model.FocusPhase
import com.example.model.FocusTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Manages Focus / Pomodoro intervals (Focus <-> Break) with optional transition chimes
 * and preset/playback transitions.
 */
class FocusTimerController(
    private val scope: CoroutineScope,
    private val onPhaseTransition: (newPhase: FocusPhase, config: FocusConfig) -> Unit,
    private val onSessionFinished: (config: FocusConfig) -> Unit,
    private val nowMs: () -> Long = { System.nanoTime() / 1_000_000L }
) {
    private val _state = MutableStateFlow(FocusTimerState())
    val state: StateFlow<FocusTimerState> = _state.asStateFlow()

    private val lock = Any()
    private var timerJob: Job? = null
    private var generation: Long = 0L

    fun start(rawConfig: FocusConfig) {
        val config = rawConfig.copy(
            focusMinutes = rawConfig.focusMinutes.coerceIn(1, 180),
            breakMinutes = rawConfig.breakMinutes.coerceIn(1, 60),
            totalCycles = rawConfig.totalCycles.coerceIn(0, 12)
        )
        val myGen: Long
        val focusTotalMs = config.focusMinutes * 60_000L
        synchronized(lock) {
            generation++
            myGen = generation
            timerJob?.cancel()
            _state.value = FocusTimerState(
                isActive = true,
                phase = FocusPhase.FOCUS,
                focusMinutes = config.focusMinutes,
                breakMinutes = config.breakMinutes,
                currentCycle = 1,
                totalCycles = config.totalCycles,
                totalPhaseMs = focusTotalMs,
                remainingMs = focusTotalMs,
                playTransitionChime = config.playTransitionChime,
                pauseOnBreak = config.pauseOnBreak,
                focusPresetId = config.focusPresetId,
                breakPresetId = config.breakPresetId
            )
        }

        val job = scope.launch {
            var currentPhase = FocusPhase.FOCUS
            var currentCycle = 1
            var phaseTotalMs = focusTotalMs
            var phaseEndMs = nowMs() + focusTotalMs
            var remainingMs = focusTotalMs

            while (true) {
                val tickMs = if (remainingMs > 2_000L) 1000L else 250L
                delay(tickMs)
                var transitionedTo: FocusPhase? = null
                var finishedAll = false

                synchronized(lock) {
                    if (generation != myGen) return@launch
                    val remaining = (phaseEndMs - nowMs()).coerceAtLeast(0L)
                    remainingMs = remaining
                    if (remaining > 0L) {
                        _state.value = _state.value.copy(
                            isActive = true,
                            phase = currentPhase,
                            currentCycle = currentCycle,
                            totalPhaseMs = phaseTotalMs,
                            remainingMs = remaining
                        )
                    } else {
                        if (currentPhase == FocusPhase.FOCUS) {
                            val reachedLastCycle = config.totalCycles > 0 && currentCycle >= config.totalCycles
                            if (reachedLastCycle) {
                                finishedAll = true
                                _state.value = FocusTimerState()
                            } else {
                                currentPhase = FocusPhase.BREAK
                                phaseTotalMs = config.breakMinutes * 60_000L
                                phaseEndMs = nowMs() + phaseTotalMs
                                transitionedTo = FocusPhase.BREAK
                                _state.value = _state.value.copy(
                                    isActive = true,
                                    phase = currentPhase,
                                    currentCycle = currentCycle,
                                    totalPhaseMs = phaseTotalMs,
                                    remainingMs = phaseTotalMs
                                )
                            }
                        } else {
                            currentPhase = FocusPhase.FOCUS
                            currentCycle++
                            phaseTotalMs = config.focusMinutes * 60_000L
                            phaseEndMs = nowMs() + phaseTotalMs
                            transitionedTo = FocusPhase.FOCUS
                            _state.value = _state.value.copy(
                                isActive = true,
                                phase = currentPhase,
                                currentCycle = currentCycle,
                                totalPhaseMs = phaseTotalMs,
                                remainingMs = phaseTotalMs
                            )
                        }
                    }
                }

                if (finishedAll) {
                    onSessionFinished(config)
                    return@launch
                }
                transitionedTo?.let { nextPhase ->
                    onPhaseTransition(nextPhase, config)
                }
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
            _state.value = FocusTimerState()
        }
    }
}
