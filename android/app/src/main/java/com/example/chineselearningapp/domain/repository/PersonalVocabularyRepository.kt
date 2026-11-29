package com.example.chineselearningapp.domain.repository

data class SavedWord(val id: String, val entryId: String, val simplified: String,
    val pinyin: String, val vietnamese: String?, val english: String?,
    val active: Boolean,
    val savedAt: String? = null,
    val masteryLevel: Int = 0,
    val nextReviewAt: String? = null,
    val lastReviewedAt: String? = null)
data class WordbookPage(val items: List<SavedWord>, val total: Int, val nextCursor: String?)
interface PersonalVocabularyRepository {
    suspend fun status(entryId: String): String?
    suspend fun save(entryId: String): SavedWord
    suspend fun list(query: String, cursor: String? = null): WordbookPage
    suspend fun remove(savedId: String)
}
