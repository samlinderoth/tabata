package com.samuel.tabata

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface TimerPhase {
    data object Idle : TimerPhase
    data class Countdown(val secondsLeft: Int) : TimerPhase
    data class Work(
        val round: Int,
        val totalRounds: Int,
        val secondsLeft: Int,
        val totalSeconds: Int,
    ) : TimerPhase
    data class Rest(
        val round: Int,
        val totalRounds: Int,
        val secondsLeft: Int,
        val totalSeconds: Int,
    ) : TimerPhase
    data object Finished : TimerPhase
}

object TimerStateHolder {
    private val _phase = MutableStateFlow<TimerPhase>(TimerPhase.Idle)
    val phase: StateFlow<TimerPhase> = _phase.asStateFlow()

    fun update(phase: TimerPhase) {
        _phase.value = phase
    }
}
