package com.spiderlauncher.gameplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpiderStateMachineTest {
    @Test fun followsExpectedHuntSequence() {
        val machine = SpiderStateMachine()
        val sequence = listOf(
            SpiderState.IDLE,
            SpiderState.OBSERVE,
            SpiderState.SELECT_TARGET,
            SpiderState.APPROACH,
            SpiderState.STEAL,
            SpiderState.HIDE,
            SpiderState.ESCAPE,
            SpiderState.REST
        )
        sequence.forEach { next ->
            assertTrue("Transition to $next should be accepted", machine.transitionTo(next).accepted)
        }
        assertEquals(SpiderState.REST, machine.state)
    }

    @Test fun rejectsUnsafeOrOutOfOrderTransition() {
        val machine = SpiderStateMachine()
        val result = machine.transitionTo(SpiderState.STEAL)
        assertFalse(result.accepted)
        assertEquals(SpiderState.REST, machine.state)
    }

    @Test fun capturedSpiderMustReturnToRest() {
        val machine = SpiderStateMachine(SpiderState.ESCAPE)
        assertTrue(machine.transitionTo(SpiderState.CAPTURED).accepted)
        assertTrue(machine.transitionTo(SpiderState.REST).accepted)
        assertEquals(SpiderState.REST, machine.state)
    }
}
