package com.spiderlauncher.gameplay

data class GameProfile(
    val experience: Int = 0,
    val coins: Int = 0,
    val successfulHunts: Int = 0,
    val failedHunts: Int = 0,
    val consecutiveSuccessfulHunts: Int = 0,
    val consecutiveFailedHunts: Int = 0,
    val ignoredEncounters: Int = 0,
    val lastEncounterAtEpochMillis: Long = 0L,
    val lastTheftAtEpochMillis: Long = 0L,
    val mischiefPaused: Boolean = false,
    val chaosPreference: Int = 3
) {
    init {
        require(experience >= 0)
        require(coins >= 0)
        require(successfulHunts >= 0)
        require(failedHunts >= 0)
        require(consecutiveSuccessfulHunts >= 0)
        require(consecutiveFailedHunts >= 0)
        require(ignoredEncounters >= 0)
        require(lastEncounterAtEpochMillis >= 0)
        require(lastTheftAtEpochMillis >= 0)
        require(chaosPreference in 1..5)
    }

    val level: Int get() = Progression.levelForExperience(experience)
    val evolution: String get() = Progression.evolutionForLevel(level)
}

data class GameState(
    val profile: GameProfile = GameProfile(),
    val hiddenApps: List<HiddenAppRecord> = emptyList(),
    val protectedPackages: Set<String> = TheftPolicy.defaultProtectedPackages,
    val activeHuntTargetId: String? = null,
    val huntChoiceIds: List<String> = emptyList(),
    val clueRevealed: Boolean = false,
    val lastMessage: String = "Your spider is resting."
) {
    val activeHiddenApps: List<HiddenAppRecord>
        get() = hiddenApps.filterNot { it.isRecovered }
}
