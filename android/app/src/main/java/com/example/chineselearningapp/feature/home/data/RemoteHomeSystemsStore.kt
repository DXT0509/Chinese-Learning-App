package com.example.chineselearningapp.feature.home.data

import com.example.chineselearningapp.core.network.AddXpRequestDto
import com.example.chineselearningapp.core.network.CheckInDayDto
import com.example.chineselearningapp.core.network.GoldMutationRequestDto
import com.example.chineselearningapp.core.network.HomeStateDto
import com.example.chineselearningapp.core.network.HomeSystemsApi
import com.example.chineselearningapp.core.network.LevelStateDto
import com.example.chineselearningapp.core.network.StreakDisplayDto
import com.example.chineselearningapp.domain.model.CalendarDay
import com.example.chineselearningapp.domain.model.CheckInDay
import com.example.chineselearningapp.domain.model.CheckInDayState
import com.example.chineselearningapp.domain.model.CheckInResult
import com.example.chineselearningapp.domain.model.GoldReason
import com.example.chineselearningapp.domain.model.GoldTransaction
import com.example.chineselearningapp.domain.model.LevelState
import com.example.chineselearningapp.domain.model.LevelUpResult
import com.example.chineselearningapp.domain.model.LocalDate
import com.example.chineselearningapp.domain.model.LocalDateProvider
import com.example.chineselearningapp.domain.model.StreakDisplay
import com.example.chineselearningapp.domain.model.StreakIncrementEvent
import com.example.chineselearningapp.domain.model.StreakState
import com.example.chineselearningapp.domain.model.YearMonth
import com.example.chineselearningapp.domain.model.buildCalendarDays
import com.example.chineselearningapp.domain.model.yearMonth
import com.example.chineselearningapp.domain.repository.CheckInRepository
import com.example.chineselearningapp.domain.repository.GoldRepository
import com.example.chineselearningapp.domain.repository.LevelRepository
import com.example.chineselearningapp.domain.repository.StreakRepository
import com.example.chineselearningapp.feature.auth.data.RemoteSessionRepository
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

@Singleton
class RemoteHomeSystemsStore @Inject constructor(
    private val api: HomeSystemsApi,
    private val session: RemoteSessionRepository,
) {
    private var boundUserId: String? = null

    val levelState = MutableStateFlow(LevelState(level = 1, xpIntoLevel = 0, xpNeeded = 200))
    val streakDisplay = MutableStateFlow(StreakDisplay(count = 0, isActiveToday = false))
    val streakState = MutableStateFlow(StreakState())
    val goldBalance = MutableStateFlow(0)
    val goldTransactions = MutableStateFlow<List<GoldTransaction>>(emptyList())
    val checkInWeek = MutableStateFlow<List<CheckInDay>>(emptyList())
    val completedLessonsCount = MutableStateFlow(0)
    val earliestMonth = MutableStateFlow<YearMonth?>(null)
    val monthSnapshots = MutableStateFlow<Map<YearMonth, CheckInMonthSnapshot>>(emptyMap())

    data class CheckInMonthSnapshot(
        val days: List<CalendarDay>,
        val goldReceived: Int,
    )

    private val mutableStreakEvents = MutableSharedFlow<StreakIncrementEvent>(extraBufferCapacity = 4)
    val streakIncrementEvents: SharedFlow<StreakIncrementEvent> = mutableStreakEvents.asSharedFlow()

    fun tzOffsetMinutes(): Int =
        (TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60_000).coerceIn(-720, 840)

    fun clear() {
        levelState.value = LevelState(level = 1, xpIntoLevel = 0, xpNeeded = 200)
        streakDisplay.value = StreakDisplay(count = 0, isActiveToday = false)
        streakState.value = StreakState()
        goldBalance.value = 0
        goldTransactions.value = emptyList()
        checkInWeek.value = emptyList()
        completedLessonsCount.value = 0
        earliestMonth.value = null
        monthSnapshots.value = emptyMap()
    }

    suspend fun bindAndRefresh(userId: String?) {
        if (userId == null) {
            boundUserId = null
            clear()
            return
        }
        if (boundUserId != userId) {
            boundUserId = userId
            clear()
        }
        refresh()
    }

    suspend fun refresh() {
        val dto = session.authorized { api.homeState(it, tzOffsetMinutes()) }
        applyHomeState(dto)
    }

    fun applyHomeState(dto: HomeStateDto) {
        levelState.value = dto.level.toDomain()
        applyStreak(dto.streak)
        goldBalance.value = dto.goldBalance
        checkInWeek.value = dto.checkInWeek.map { it.toDomain() }
        completedLessonsCount.value = dto.completedLessonsCount
    }

    fun applyStreak(dto: StreakDisplayDto) {
        streakDisplay.value = StreakDisplay(
            count = dto.count,
            isActiveToday = dto.isActiveToday,
            activeDaysCount = dto.activeDaysCount,
        )
        streakState.value = StreakState(
            currentStreak = dto.currentStreak,
            longestStreak = dto.longestStreak,
            lastActiveDate = dto.lastActiveDate?.let(LocalDate::parse),
        )
    }

    fun emitStreakIncrement(event: StreakIncrementEvent) {
        mutableStreakEvents.tryEmit(event)
    }
}

@Singleton
class RemoteLevelRepository @Inject constructor(
    private val api: HomeSystemsApi,
    private val session: RemoteSessionRepository,
    private val store: RemoteHomeSystemsStore,
) : LevelRepository {
    override fun observeLevel(): Flow<LevelState> = store.levelState.asStateFlow()

    override suspend fun addXp(amount: Int, sessionId: String): LevelUpResult {
        require(sessionId.isNotBlank()) { "sessionId must not be blank" }
        val result = session.authorized { api.addXp(it, AddXpRequestDto(amount, sessionId)) }
        store.levelState.value = result.levelState.toDomain()
        return LevelUpResult(
            oldLevel = result.oldLevel,
            newLevel = result.newLevel,
            leveledUp = result.leveledUp,
        )
    }
}

@Singleton
class RemoteStreakRepository @Inject constructor(
    private val api: HomeSystemsApi,
    private val session: RemoteSessionRepository,
    private val store: RemoteHomeSystemsStore,
) : StreakRepository {
    override val incrementEvents: Flow<StreakIncrementEvent> = store.streakIncrementEvents

    override fun observeDisplay(): Flow<StreakDisplay> = store.streakDisplay.asStateFlow()

    override fun observeState(): Flow<StreakState> = store.streakState.asStateFlow()

    override suspend fun recordActivity() {
        val result = session.authorized { api.recordStreakActivity(it, store.tzOffsetMinutes()) }
        store.applyStreak(result.display)
        if (result.incremented) {
            store.emitStreakIncrement(
                StreakIncrementEvent(oldStreak = result.oldStreak, newStreak = result.newStreak)
            )
        }
    }
}

@Singleton
class RemoteGoldRepository @Inject constructor(
    private val api: HomeSystemsApi,
    private val session: RemoteSessionRepository,
    private val store: RemoteHomeSystemsStore,
) : GoldRepository {
    override fun observeBalance(): Flow<Int> = store.goldBalance.asStateFlow()

    override fun observeTransactions(): Flow<List<GoldTransaction>> = store.goldTransactions.asStateFlow()

    override suspend fun addGold(amount: Int, reason: GoldReason) {
        require(amount > 0) { "addGold amount must be positive, got $amount" }
        val dto = session.authorized {
            api.addGold(it, GoldMutationRequestDto(amount = amount, reason = reason.name))
        }
        store.goldBalance.value = dto.balance
    }

    override suspend fun spendGold(amount: Int, reason: GoldReason): Boolean {
        require(amount > 0) { "spendGold amount must be positive, got $amount" }
        val dto = session.authorized {
            api.spendGold(it, GoldMutationRequestDto(amount = amount, reason = reason.name))
        }
        store.goldBalance.value = dto.balance
        return dto.success
    }

    suspend fun refreshTransactions() {
        val list = session.authorized { api.goldTransactions(it) }
        store.goldTransactions.value = list.mapIndexed { index, dto ->
            GoldTransaction(
                id = index.toLong() + 1L,
                amount = dto.amount,
                reason = GoldReason.valueOf(dto.reason),
                timestamp = parseIsoTimestamp(dto.createdAt),
            )
        }
    }
}

@Singleton
class RemoteCheckInRepository @Inject constructor(
    private val api: HomeSystemsApi,
    private val session: RemoteSessionRepository,
    private val store: RemoteHomeSystemsStore,
    private val localDateProvider: LocalDateProvider = com.example.chineselearningapp.core.time.SystemLocalDateProvider(),
) : CheckInRepository {
    override val earliestMonth: Flow<YearMonth> = store.earliestMonth.filterNotNull()

    override fun observeWeek(): Flow<List<CheckInDay>> = store.checkInWeek.asStateFlow()

    override fun observeMonth(yearMonth: YearMonth): Flow<List<CalendarDay>> =
        store.monthSnapshots.map { snapshots ->
            snapshots[yearMonth]?.days ?: buildCalendarDays(
                yearMonth = yearMonth,
                today = localDateProvider.today(),
                accountCreatedDate = null,
                checkedDates = emptySet(),
            )
        }

    override fun goldReceivedInMonth(yearMonth: YearMonth): Flow<Int> =
        store.monthSnapshots.map { snapshots -> snapshots[yearMonth]?.goldReceived ?: 0 }

    override suspend fun refreshMonth(yearMonth: YearMonth) {
        val dto = session.authorized {
            api.checkInMonth(it, yearMonth.year, yearMonth.month, store.tzOffsetMinutes())
        }
        val accountCreatedDate = LocalDate.parse(dto.accountCreatedDate)
        store.earliestMonth.value = accountCreatedDate.yearMonth
        val today = localDateProvider.today()
        val checkedSet = dto.checkedDates.map(LocalDate::parse).toSet()
        val days = buildCalendarDays(
            yearMonth = yearMonth,
            today = today,
            accountCreatedDate = accountCreatedDate,
            checkedDates = checkedSet,
        )
        store.monthSnapshots.value = store.monthSnapshots.value + (
            yearMonth to RemoteHomeSystemsStore.CheckInMonthSnapshot(
                days = days,
                goldReceived = dto.goldReceived,
            )
        )
    }

    override suspend fun checkInToday(): CheckInResult {
        val dto = session.authorized { api.checkInToday(it, store.tzOffsetMinutes()) }
        store.goldBalance.value = dto.balance
        store.checkInWeek.value = dto.week.map { it.toDomain() }
        val date = LocalDate.parse(dto.date)
        if (dto.status == "CHECKED_IN" || dto.status == "ALREADY_CHECKED_IN") {
            val ym = date.yearMonth
            val existing = store.monthSnapshots.value[ym]
            if (existing != null) {
                val updatedDays = existing.days.map { day ->
                    if (day.date == date) day.copy(state = com.example.chineselearningapp.domain.model.CalendarDayState.TODAY_DONE)
                    else day
                }
                val addedGold = if (dto.status == "CHECKED_IN") dto.goldAwarded else 0
                store.monthSnapshots.value = store.monthSnapshots.value + (
                    ym to existing.copy(
                        days = updatedDays,
                        goldReceived = existing.goldReceived + addedGold,
                    )
                )
            }
        }
        return when (dto.status) {
            "CHECKED_IN" -> CheckInResult.CheckedIn(date = date, goldAwarded = dto.goldAwarded)
            "ALREADY_CHECKED_IN" -> CheckInResult.AlreadyCheckedIn(date = date)
            else -> CheckInResult.RejectedClockRollback(
                today = date,
                latestCheckIn = dto.latestCheckIn?.let(LocalDate::parse) ?: date,
            )
        }
    }
}

private fun LevelStateDto.toDomain() = LevelState(
    level = level,
    xpIntoLevel = xpIntoLevel,
    xpNeeded = xpNeeded,
    totalXp = totalXp,
)

private fun CheckInDayDto.toDomain() = CheckInDay(
    date = LocalDate.parse(date),
    state = CheckInDayState.valueOf(state),
)

private fun parseIsoTimestamp(iso: String): Long = runCatching {
    val normalized = iso.replace(Regex("\\.\\d+"), "").replace("Z", "+00:00")
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT).parse(normalized)?.time ?: 0L
}.getOrDefault(0L)
