package com.example.chineselearningapp.domain.model

enum class MascotCharacter(val isUnlocked: Boolean = true) {
    TIGER(isUnlocked = true),
    CROCODILE(isUnlocked = true),
    PANDA(isUnlocked = true),
    RABBIT(isUnlocked = true);

    companion object {
        fun fromWire(value: String?): MascotCharacter =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: TIGER
    }
}

enum class MascotExpression {
    IDLE,
    HAPPY,
    SAD,
    CELEBRATE,
    ENCOURAGE,
}
