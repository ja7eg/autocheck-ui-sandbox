package com.handleprobe.clicker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStateMachineTest {

    @Test
    fun enforcesSingleSessionAndManualPauseGuard() {
        val sm = AppStateMachine()
        assertTrue(sm.transitionTo(EngineState.INITIALIZING, "init", sessionId = "s1").ok)
        assertTrue(sm.transitionTo(EngineState.READY, "ready").ok)
        assertTrue(sm.transitionTo(EngineState.RUNNING, "run", manualUserAction = true).ok)

        // Second parallel session blocked
        assertFalse(sm.transitionTo(EngineState.INITIALIZING, "parallel", sessionId = "s2").ok)

        // User pauses manually
        assertTrue(sm.transitionTo(EngineState.PAUSED, "user pause", manualUserAction = true).ok)
        // Automatic resume must be rejected
        assertFalse(sm.transitionTo(EngineState.RUNNING, "auto resume", manualUserAction = false).ok)
        // Manual resume succeeds
        assertTrue(sm.transitionTo(EngineState.RUNNING, "user resume", manualUserAction = true).ok)
        assertEquals(EngineState.RUNNING, sm.currentState)
    }
}
