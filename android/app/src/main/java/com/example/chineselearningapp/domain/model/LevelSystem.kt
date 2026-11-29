package com.example.chineselearningapp.domain.model

object LevelConfig {
    const val INITIAL_LEVEL = 1
    const val BASE_XP_TO_NEXT = 200
    const val XP_INCREMENT_PER_LEVEL = 50

    /** XP required to advance from [level] to [level] + 1: 200, 250, 300, 350... */
    fun xpToNext(level: Int): Int {
        require(level >= INITIAL_LEVEL) { "Level must be >= $INITIAL_LEVEL, got $level" }
        return BASE_XP_TO_NEXT + XP_INCREMENT_PER_LEVEL * (level - INITIAL_LEVEL)
    }
}

data class LevelState(
    val level: Int,
    val xpIntoLevel: Int,
    val xpNeeded: Int,
    val totalXp: Int = 0,
)

data class LevelUpResult(
    val oldLevel: Int,
    val newLevel: Int,
    val leveledUp: Boolean = newLevel > oldLevel,
)

object LevelSystem {
    fun levelFromTotalXp(totalXp: Int): LevelState {
        val clampedTotal = totalXp.coerceAtLeast(0)
        var remaining = clampedTotal
        var level = LevelConfig.INITIAL_LEVEL
        while (true) {
            val needed = LevelConfig.xpToNext(level)
            if (remaining < needed) {
                return LevelState(
                    level = level,
                    xpIntoLevel = remaining,
                    xpNeeded = needed,
                    totalXp = clampedTotal,
                )
            }
            remaining -= needed
            level++
        }
    }

    /** Extension point for level titles to be added later. */
    fun levelTitle(level: Int): String? = null
}
