package com.example.chineselearningapp.core.network

import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

data class LevelStateDto(
    val level: Int,
    @SerializedName("xp_into_level") val xpIntoLevel: Int,
    @SerializedName("xp_needed") val xpNeeded: Int,
    @SerializedName("total_xp") val totalXp: Int,
)

data class AddXpRequestDto(
    val amount: Int,
    @SerializedName("session_id") val sessionId: String,
)

data class LevelUpResultDto(
    @SerializedName("old_level") val oldLevel: Int,
    @SerializedName("new_level") val newLevel: Int,
    @SerializedName("leveled_up") val leveledUp: Boolean,
    @SerializedName("level_state") val levelState: LevelStateDto,
)

data class StreakDisplayDto(
    val count: Int,
    @SerializedName("is_active_today") val isActiveToday: Boolean,
    @SerializedName("current_streak") val currentStreak: Int,
    @SerializedName("longest_streak") val longestStreak: Int,
    @SerializedName("last_active_date") val lastActiveDate: String?,
    @SerializedName("active_days_count") val activeDaysCount: Int = 0,
)

data class StreakRecordDto(
    @SerializedName("old_streak") val oldStreak: Int,
    @SerializedName("new_streak") val newStreak: Int,
    val incremented: Boolean,
    val display: StreakDisplayDto,
)

data class GoldBalanceDto(
    val balance: Int,
)

data class GoldTransactionDto(
    val id: String,
    val amount: Int,
    val reason: String,
    @SerializedName("created_at") val createdAt: String,
)

data class GoldMutationRequestDto(
    val amount: Int,
    val reason: String,
)

data class GoldSpendDto(
    val success: Boolean,
    val balance: Int,
)

data class CheckInDayDto(
    val date: String,
    val state: String,
)

data class CheckInMonthDto(
    val year: Int,
    val month: Int,
    val today: String,
    @SerializedName("account_created_date") val accountCreatedDate: String,
    @SerializedName("checked_dates") val checkedDates: List<String>,
    @SerializedName("gold_received") val goldReceived: Int,
)

data class CheckInResultDto(
    val status: String,
    val date: String,
    @SerializedName("gold_awarded") val goldAwarded: Int,
    @SerializedName("latest_check_in") val latestCheckIn: String?,
    val balance: Int,
    val week: List<CheckInDayDto>,
)

data class HomeStateDto(
    val level: LevelStateDto,
    val streak: StreakDisplayDto,
    @SerializedName("gold_balance") val goldBalance: Int,
    @SerializedName("check_in_week") val checkInWeek: List<CheckInDayDto>,
    @SerializedName("completed_lessons_count") val completedLessonsCount: Int = 0,
)

interface HomeSystemsApi {
    @GET("api/v1/me/home")
    suspend fun homeState(
        @Header("Authorization") bearer: String,
        @Query("tz_offset_minutes") tzOffsetMinutes: Int,
    ): HomeStateDto

    @GET("api/v1/me/level")
    suspend fun level(
        @Header("Authorization") bearer: String,
    ): LevelStateDto

    @POST("api/v1/me/level/xp")
    suspend fun addXp(
        @Header("Authorization") bearer: String,
        @Body body: AddXpRequestDto,
    ): LevelUpResultDto

    @GET("api/v1/me/streak")
    suspend fun streak(
        @Header("Authorization") bearer: String,
        @Query("tz_offset_minutes") tzOffsetMinutes: Int,
    ): StreakDisplayDto

    @POST("api/v1/me/streak/activity")
    suspend fun recordStreakActivity(
        @Header("Authorization") bearer: String,
        @Query("tz_offset_minutes") tzOffsetMinutes: Int,
    ): StreakRecordDto

    @GET("api/v1/me/gold")
    suspend fun goldBalance(
        @Header("Authorization") bearer: String,
    ): GoldBalanceDto

    @GET("api/v1/me/gold/transactions")
    suspend fun goldTransactions(
        @Header("Authorization") bearer: String,
    ): List<GoldTransactionDto>

    @POST("api/v1/me/gold/add")
    suspend fun addGold(
        @Header("Authorization") bearer: String,
        @Body body: GoldMutationRequestDto,
    ): GoldBalanceDto

    @POST("api/v1/me/gold/spend")
    suspend fun spendGold(
        @Header("Authorization") bearer: String,
        @Body body: GoldMutationRequestDto,
    ): GoldSpendDto

    @GET("api/v1/me/check-in/week")
    suspend fun checkInWeek(
        @Header("Authorization") bearer: String,
        @Query("tz_offset_minutes") tzOffsetMinutes: Int,
    ): List<CheckInDayDto>

    @GET("api/v1/me/check-in/month")
    suspend fun checkInMonth(
        @Header("Authorization") bearer: String,
        @Query("year") year: Int,
        @Query("month") month: Int,
        @Query("tz_offset_minutes") tzOffsetMinutes: Int,
    ): CheckInMonthDto

    @POST("api/v1/me/check-in")
    suspend fun checkInToday(
        @Header("Authorization") bearer: String,
        @Query("tz_offset_minutes") tzOffsetMinutes: Int,
    ): CheckInResultDto
}
