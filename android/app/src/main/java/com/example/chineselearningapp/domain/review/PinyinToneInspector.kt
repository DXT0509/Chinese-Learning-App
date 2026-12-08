package com.example.chineselearningapp.domain.review

/**
 * Pure Kotlin utility to inspect pinyin syllables and tone marks (1..4) without Android/Compose dependencies.
 */
object PinyinToneInspector {

    private val TONE_CHAR_TO_NUMBER = mapOf(
        'ā' to 1, 'ē' to 1, 'ī' to 1, 'ō' to 1, 'ū' to 1, 'ǖ' to 1,
        'Ā' to 1, 'Ē' to 1, 'Ī' to 1, 'Ō' to 1, 'Ū' to 1, 'Ǖ' to 1,
        'á' to 2, 'é' to 2, 'í' to 2, 'ó' to 2, 'ú' to 2, 'ǘ' to 2,
        'Á' to 2, 'É' to 2, 'Í' to 2, 'Ó' to 2, 'Ú' to 2, 'Ǘ' to 2,
        'ǎ' to 3, 'ě' to 3, 'ǐ' to 3, 'ǒ' to 3, 'ǔ' to 3, 'ǚ' to 3,
        'Ǎ' to 3, 'Ě' to 3, 'Ǐ' to 3, 'Ǒ' to 3, 'Ǔ' to 3, 'Ǚ' to 3,
        'à' to 4, 'è' to 4, 'ì' to 4, 'ò' to 4, 'ù' to 4, 'ǜ' to 4,
        'À' to 4, 'È' to 4, 'Ì' to 4, 'Ò' to 4, 'Ù' to 4, 'Ǜ' to 4
    )

    private val SPLIT_REGEX = Regex("[\\s'·-]+")

    /**
     * Returns tone 1..4 if [simplified] and [pinyin] represent a single syllable with tone 1..4.
     * Returns null for multi-syllable words or neutral tone (tone 5 / unmarked).
     */
    fun extractSingleSyllableTone(simplified: String, pinyin: String): Int? {
        val cleanHanzi = simplified.trim()
        if (cleanHanzi.length != 1) return null

        val tokens = pinyin.trim()
            .split(SPLIT_REGEX)
            .filter { it.isNotBlank() }
        if (tokens.size != 1) return null

        val syllable = tokens.first()
        val tonesInSyllable = syllable.mapNotNull { TONE_CHAR_TO_NUMBER[it] }
        if (tonesInSyllable.size == 1) {
            return tonesInSyllable.first()
        }
        if (tonesInSyllable.size > 1) {
            return null
        }

        // Also support trailing numeric tone 1..4 if unmarked
        val lastChar = syllable.lastOrNull()
        if (lastChar != null && lastChar in '1'..'4') {
            return lastChar.digitToInt()
        }
        return null
    }
}
