package com.spiderlauncher.gameplay

enum class SpiderState {
    REST,
    IDLE,
    OBSERVE,
    EXPLORE,
    SELECT_TARGET,
    APPROACH,
    STEAL,
    HIDE,
    ESCAPE,
    CAPTURED
}

data class StateTransition(
    val previous: SpiderState,
    val current: SpiderState,
    val accepted: Boolean
)

/**
 * Pure finite-state machine for spider behaviour.
 *
 * This class deliberately owns no Android lifecycle, timers, views, or app-launch
 * operations. The UI/game coordinator decides when to request a transition.
 */
class SpiderStateMachine(initialState: SpiderState = SpiderState.REST) {
    var state: SpiderState = initialState
        private set

    fun transitionTo(next: SpiderState): StateTransition {
        val previous = state
        val accepted = next in ALLOWED_TRANSITIONS.getValue(previous)
        if (accepted) state = next
        return StateTransition(previous, state, accepted)
    }

    fun reset() {
        state = SpiderState.REST
    }

    companion object {
        private val ALLOWED_TRANSITIONS: Map<SpiderState, Set<SpiderState>> = mapOf(
            SpiderState.REST to setOf(SpiderState.IDLE),
            SpiderState.IDLE to setOf(SpiderState.OBSERVE, SpiderState.EXPLORE, SpiderState.REST),
            SpiderState.OBSERVE to setOf(SpiderState.EXPLORE, SpiderState.SELECT_TARGET, SpiderState.IDLE),
            SpiderState.EXPLORE to setOf(SpiderState.OBSERVE, SpiderState.SELECT_TARGET, SpiderState.IDLE),
            SpiderState.SELECT_TARGET to setOf(SpiderState.APPROACH, SpiderState.EXPLORE, SpiderState.ESCAPE),
            SpiderState.APPROACH to setOf(SpiderState.STEAL, SpiderState.ESCAPE),
            SpiderState.STEAL to setOf(SpiderState.HIDE, SpiderState.ESCAPE),
            SpiderState.HIDE to setOf(SpiderState.ESCAPE, SpiderState.OBSERVE, SpiderState.IDLE),
            SpiderState.ESCAPE to setOf(SpiderState.REST, SpiderState.CAPTURED),
            SpiderState.CAPTURED to setOf(SpiderState.REST)
        )
    }
}
