package com.spiderlauncher.gameplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenAppRecordTest {
    private fun record() = HiddenAppRecord(
        packageName = "com.example.notes",
        activityClassName = "com.example.notes.MainActivity",
        appLabel = "Notes",
        originalPage = 0,
        originalPosition = 5,
        currentPage = 1,
        currentPosition = 0,
        hidingType = HidingType.TEMPORARILY_REMOVED_FROM_WORKSPACE,
        hiddenAtEpochMillis = 1_000L
    )

    @Test fun recoveryPreservesOriginalWorkspaceCoordinates() {
        val recovered = record().markRecovered(2_000L)
        assertTrue(recovered.isRecovered)
        assertEquals(0, recovered.originalPage)
        assertEquals(5, recovered.originalPosition)
    }

    @Test fun recoveredRecordCannotBeMarkedBeforeItWasHidden() {
        assertFalse(runCatching { record().markRecovered(999L) }.isSuccess)
    }

    @Test fun gameStateExposesOnlyUnrecoveredAppRecords() {
        val active = record()
        val recovered = active.markRecovered(2_000L)
        val state = GameState(hiddenApps = listOf(active, recovered))
        assertEquals(listOf(active), state.activeHiddenApps)
    }
}
