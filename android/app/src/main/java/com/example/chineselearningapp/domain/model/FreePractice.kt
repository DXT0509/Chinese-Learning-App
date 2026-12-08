package com.example.chineselearningapp.domain.model

import com.example.chineselearningapp.domain.vocabulary.LearnedWord

enum class FreePracticeCountOption(val limit: Int?, val label: String) {
    TEN(10, "10"),
    TWENTY(20, "20"),
    ALL(null, "Tất cả")
}

enum class FreePracticeWordFilter(val label: String) {
    ALL("Tất cả"),
    WEAK("Từ yếu (mức 0–2)"),
    SAVED("Từ đã lưu"),
    RECENT("Học gần đây (7 ngày)")
}

enum class FreePracticeMode(val label: String) {
    MIXED("Tổng hợp"),
    LISTENING("Nghe"),
    WRITING("Viết"),
    SPEAKING("Nói")
}

data class FreePracticeFilter(
    val countOption: FreePracticeCountOption = FreePracticeCountOption.TEN,
    val wordFilter: FreePracticeWordFilter = FreePracticeWordFilter.ALL,
    val mode: FreePracticeMode = FreePracticeMode.MIXED
)

enum class FreePracticeEmptyReason {
    NONE,
    ALL_DUE,
    NO_MATCH,
    NO_WORDS
}

data class FreePracticePoolResult(
    val words: List<LearnedWord>,
    val excludedDueCount: Int,
    val emptyReason: FreePracticeEmptyReason
)

typealias PoolResult = FreePracticePoolResult

enum class FreePracticeStep {
    LISTENING,
    WRITING,
    SPEAKING
}

data class FreePracticeLog(
    val dateMillis: Long,
    val wordCount: Int,
    val correctCount: Int
)
