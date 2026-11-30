package com.spiderlauncher.gameplay

import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressionTest {
    @Test fun levelProgressionUsesHundredXpSteps() {
        assertEquals(1, Progression.levelForExperience(0))
        assertEquals(1, Progression.levelForExperience(99))
        assertEquals(2, Progression.levelForExperience(100))
        assertEquals(3, Progression.levelForExperience(200))
    }

    @Test fun evolutionChangesAtDefinedLevels() {
        assertEquals("Tiny Jumper", Progression.evolutionForLevel(1))
        assertEquals("Forest Hunter", Progression.evolutionForLevel(4))
        assertEquals("Web Stalker", Progression.evolutionForLevel(8))
        assertEquals("Shadow Weaver", Progression.evolutionForLevel(12))
    }
}
