package com.spiderlauncher.gameplay

/**
 * Runtime facts used to decide whether an encounter may start.
 *
 * Durations are measured by the coordinator while the launcher is visible;
 * this scheduler does not create timers or run in the background.
 */
data class EncounterContext(
    val launcherVisible: Boolean,
    val mischiefPaused: Boolean,
    val userBusy: Boolean,
    val minutesSinceLastEncounter: Int,
    val minutesSinceLastTheft: Int,
    val consecutiveSuccessfulHunts: Int = 0,
    val consecutiveFailedHunts: Int = 0,
    val ignoredEncounters: Int = 0,
    val recentThefts: Int = 0,
    val chaosPreference: Int = 3
) {
    init {
        require(minutesSinceLastEncounter >= 0)
        require(minutesSinceLastTheft >= 0)
        require(consecutiveSuccessfulHunts >= 0)
        require(consecutiveFailedHunts >= 0)
        require(ignoredEncounters >= 0)
        require(recentThefts >= 0)
        require(chaosPreference in 1..5)
    }
}

data class EncounterDecision(
    val eligible: Boolean,
    val probability: Double,
    val reason: String
)

/**
 * Adaptive, local-only encounter gate. Probability values are initial tuning
 * parameters, not quotas; tune them with device testing and user feedback.
 */
object EncounterScheduler {
    private const val MIN_ENCOUNTER_COOLDOWN_MINUTES = 7
    private const val MIN_THEFT_COOLDOWN_MINUTES = 18
    private const val BASE_PROBABILITY = 0.07
    private const val MIN_PROBABILITY = 0.02
    private const val MAX_PROBABILITY = 0.18

    fun evaluate(context: EncounterContext, randomRoll: Double): EncounterDecision {
        require(randomRoll in 0.0..1.0) { "randomRoll must be between 0 and 1" }

        val probability = calculateProbability(context)
        val ineligibleReason = when {
            !context.launcherVisible -> "launcher_not_visible"
            context.mischiefPaused -> "mischief_paused"
            context.userBusy -> "user_interacting"
            context.minutesSinceLastEncounter < MIN_ENCOUNTER_COOLDOWN_MINUTES -> "encounter_cooldown"
            context.minutesSinceLastTheft < MIN_THEFT_COOLDOWN_MINUTES -> "theft_cooldown"
            else -> null
        }

        if (ineligibleReason != null) {
            return EncounterDecision(false, probability, ineligibleReason)
        }

        return if (randomRoll < probability) {
            EncounterDecision(true, probability, "encounter_selected")
        } else {
            EncounterDecision(false, probability, "probability_not_met")
        }
    }

    fun calculateProbability(context: EncounterContext): Double {
        val successAdjustment = context.consecutiveSuccessfulHunts.coerceAtMost(3) * 0.008
        val failureAdjustment = context.consecutiveFailedHunts.coerceAtMost(3) * 0.012
        val ignoredAdjustment = context.ignoredEncounters.coerceAtMost(4) * 0.006
        val recentTheftAdjustment = context.recentThefts.coerceAtMost(4) * 0.012
        val preferenceAdjustment = (context.chaosPreference - 3) * 0.01

        return (BASE_PROBABILITY + successAdjustment - failureAdjustment -
            ignoredAdjustment - recentTheftAdjustment + preferenceAdjustment)
            .coerceIn(MIN_PROBABILITY, MAX_PROBABILITY)
    }
}
