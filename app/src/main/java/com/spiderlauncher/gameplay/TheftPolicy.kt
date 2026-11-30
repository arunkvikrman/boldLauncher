package com.spiderlauncher.gameplay

/**
 * Input facts supplied by PackageManager/user protection settings.
 * No app is disabled, uninstalled, modified, or permission-adjusted by this policy.
 */
data class AppTheftCandidate(
    val packageName: String,
    val hasLauncherEntry: Boolean,
    val isCriticalSystemFunction: Boolean = false,
    val protectedByUser: Boolean = false
)

data class TheftEligibility(
    val eligible: Boolean,
    val reason: String
)

object TheftPolicy {
    // Exact package identifiers only; device-specific emergency/SOS apps should
    // also be added to the user's protected list by the settings UI.
    val defaultProtectedPackages: Set<String> = setOf(
        "com.android.settings",
        "com.android.phone"
    )

    fun evaluate(
        candidate: AppTheftCandidate,
        userProtectedPackages: Set<String> = emptySet()
    ): TheftEligibility {
        val normalizedPackage = candidate.packageName.trim()
        return when {
            normalizedPackage.isEmpty() -> TheftEligibility(false, "missing_package")
            !candidate.hasLauncherEntry -> TheftEligibility(false, "not_launchable")
            candidate.isCriticalSystemFunction -> TheftEligibility(false, "critical_system_function")
            candidate.protectedByUser -> TheftEligibility(false, "protected_by_user")
            normalizedPackage in defaultProtectedPackages ->
                TheftEligibility(false, "default_protected_package")
            normalizedPackage in userProtectedPackages ->
                TheftEligibility(false, "protected_by_user")
            else -> TheftEligibility(true, "eligible")
        }
    }
}
