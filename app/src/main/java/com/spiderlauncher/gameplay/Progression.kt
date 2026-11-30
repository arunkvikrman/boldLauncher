package com.spiderlauncher.gameplay

object Progression {
    const val XP_PER_LEVEL = 100

    fun levelForExperience(experience: Int): Int =
        (experience.coerceAtLeast(0) / XP_PER_LEVEL) + 1

    fun evolutionForLevel(level: Int): String = when {
        level >= 12 -> "Shadow Weaver"
        level >= 8 -> "Web Stalker"
        level >= 4 -> "Forest Hunter"
        else -> "Tiny Jumper"
    }

    fun experienceToNextLevel(experience: Int): Int =
        XP_PER_LEVEL - (experience.coerceAtLeast(0) % XP_PER_LEVEL)

    const val HUNT_XP_REWARD = 30
    const val HUNT_COIN_REWARD = 10
}
