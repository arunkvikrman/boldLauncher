package com.spiderlauncher.gameplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TheftPolicyTest {
    @Test fun protectsSettingsAndPhoneByDefault() {
        assertFalse(TheftPolicy.evaluate(AppTheftCandidate("com.android.settings", true)).eligible)
        assertFalse(TheftPolicy.evaluate(AppTheftCandidate("com.android.phone", true)).eligible)
    }

    @Test fun rejectsCriticalAndNonLaunchableApps() {
        assertFalse(TheftPolicy.evaluate(AppTheftCandidate("com.example.app", false)).eligible)
        assertEquals(
            "critical_system_function",
            TheftPolicy.evaluate(AppTheftCandidate("com.example.sos", true, isCriticalSystemFunction = true)).reason
        )
    }

    @Test fun respectsUserProtectedPackages() {
        val result = TheftPolicy.evaluate(
            AppTheftCandidate("com.example.bank", true),
            setOf("com.example.bank")
        )
        assertFalse(result.eligible)
        assertEquals("protected_by_user", result.reason)
    }

    @Test fun ordinaryLaunchableAppIsEligible() {
        val result = TheftPolicy.evaluate(AppTheftCandidate("com.example.notes", true))
        assertTrue(result.eligible)
    }
}
