package com.spiderlauncher.gameplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EncounterSchedulerTest {
    private fun eligibleContext(
        successes: Int = 0,
        failures: Int = 0,
        ignored: Int = 0,
        thefts: Int = 0
    ) = EncounterContext(
        launcherVisible = true,
        mischiefPaused = false,
        userBusy = false,
        minutesSinceLastEncounter = 30,
        minutesSinceLastTheft = 30,
        consecutiveSuccessfulHunts = successes,
        consecutiveFailedHunts = failures,
        ignoredEncounters = ignored,
        recentThefts = thefts
    )

    @Test fun pausedOrInvisibleLauncherNeverStartsEncounter() {
        val paused = eligibleContext().copy(mischiefPaused = true)
        val invisible = eligibleContext().copy(launcherVisible = false)
        assertEquals("mischief_paused", EncounterScheduler.evaluate(paused, 0.0).reason)
        assertEquals("launcher_not_visible", EncounterScheduler.evaluate(invisible, 0.0).reason)
    }

    @Test fun userInteractionAndCooldownBlockEncounter() {
        val busy = eligibleContext().copy(userBusy = true)
        val cooldown = eligibleContext().copy(minutesSinceLastEncounter = 2)
        val theftCooldown = eligibleContext().copy(minutesSinceLastTheft = 5)
        assertFalse(EncounterScheduler.evaluate(busy, 0.0).eligible)
        assertEquals("encounter_cooldown", EncounterScheduler.evaluate(cooldown, 0.0).reason)
        assertEquals("theft_cooldown", EncounterScheduler.evaluate(theftCooldown, 0.0).reason)
    }

    @Test fun successfulHuntsRaiseAndFailuresLowerChance() {
        val base = EncounterScheduler.calculateProbability(eligibleContext())
        val afterSuccess = EncounterScheduler.calculateProbability(eligibleContext(successes = 3))
        val afterFailure = EncounterScheduler.calculateProbability(eligibleContext(failures = 3))
        assertTrue(afterSuccess > base)
        assertTrue(afterFailure < base)
    }

    @Test fun probabilityRemainsBounded() {
        val veryLow = EncounterScheduler.calculateProbability(
            eligibleContext(failures = 100, ignored = 100, thefts = 100)
        )
        val veryHigh = EncounterScheduler.calculateProbability(
            eligibleContext(successes = 100).copy(chaosPreference = 5)
        )
        assertEquals(0.02, veryLow, 0.000001)
        assertTrue(veryHigh <= 0.18)
    }

    @Test fun deterministicRollControlsDecision() {
        val context = eligibleContext()
        val probability = EncounterScheduler.calculateProbability(context)
        assertTrue(EncounterScheduler.evaluate(context, probability / 2).eligible)
        assertFalse(EncounterScheduler.evaluate(context, probability).eligible)
    }
}
