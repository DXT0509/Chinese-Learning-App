package com.example.chineselearningapp.domain.model

enum class GoldReason {
    CHECK_IN,
    OTHER,
}

data class GoldTransaction(
    val id: Long,
    val amount: Int,
    val reason: GoldReason,
    val timestamp: Long,
)
