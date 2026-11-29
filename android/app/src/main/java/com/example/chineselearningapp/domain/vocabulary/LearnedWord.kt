package com.example.chineselearningapp.domain.vocabulary

import com.example.chineselearningapp.domain.model.VocabularyEntry

enum class LearnedWordSource {
    SAVED,
    ROADMAP
}

/**
 * Unified learned word combining saved vocabulary and roadmap-learned words.
 * Each distinct word appears once with merged sources and the highest mastery level (0..5).
 */
data class LearnedWord(
    val word: VocabularyEntry,
    val level: Int,
    val isDue: Boolean,
    val sources: Set<LearnedWordSource>,
    val learnedAt: Long
) {
    val wordId: String get() = word.id
    val simplified: String get() = word.simplified
    val pinyin: String get() = word.pinyin
    val meaning: String get() = word.vietnameseMeaning
}

/**
 * Merges and deduplicates learned words from multiple sources (e.g. SAVED and ROADMAP).
 * Words sharing the same wordId or simplified Hanzi are collapsed into a single entry,
 * keeping the highest mastery level, union of sources, combined due flag, and latest learnedAt.
 */
fun mergeLearnedWords(vararg lists: List<LearnedWord>): List<LearnedWord> {
    val byId = LinkedHashMap<String, LearnedWord>()
    val idByHanzi = HashMap<String, String>()

    for (list in lists) {
        for (incoming in list) {
            val normalizedLevel = incoming.level.coerceIn(0, 5)
            val candidate = incoming.copy(level = normalizedLevel)
            val existingKey = when {
                byId.containsKey(candidate.wordId) -> candidate.wordId
                candidate.simplified.isNotBlank() && idByHanzi.containsKey(candidate.simplified) ->
                    idByHanzi.getValue(candidate.simplified)
                else -> null
            }

            if (existingKey == null) {
                byId[candidate.wordId] = candidate
                if (candidate.simplified.isNotBlank()) {
                    idByHanzi[candidate.simplified] = candidate.wordId
                }
            } else {
                val existing = byId.getValue(existingKey)
                val mergedWord = VocabularyEntry(
                    id = existing.word.id.ifBlank { candidate.word.id },
                    simplified = existing.word.simplified.ifBlank { candidate.word.simplified },
                    pinyin = existing.word.pinyin.ifBlank { candidate.word.pinyin },
                    vietnameseMeaning = existing.word.vietnameseMeaning.ifBlank { candidate.word.vietnameseMeaning }
                )
                byId[existingKey] = LearnedWord(
                    word = mergedWord,
                    level = maxOf(existing.level, candidate.level).coerceIn(0, 5),
                    isDue = existing.isDue || candidate.isDue,
                    sources = existing.sources + candidate.sources,
                    learnedAt = maxOf(existing.learnedAt, candidate.learnedAt)
                )
            }
        }
    }

    return byId.values.toList()
}
