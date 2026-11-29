package com.example.chineselearningapp

import com.example.chineselearningapp.domain.model.CheckInConfig
import com.example.chineselearningapp.domain.model.CheckInDayState
import com.example.chineselearningapp.domain.model.CheckInResult
import com.example.chineselearningapp.domain.model.LocalDate
import com.example.chineselearningapp.feature.home.data.RemoteCheckInRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Test

class CheckInRepositoryTest {

    @Test
    fun checkInTodayUpdatesBalanceAndWeekFromServer() = runTest {
        MockWebServer().use { server ->
            val (api, session, store) = createRemoteHomeTestEnv(server)
            val repo = RemoteCheckInRepository(api, session, store)

            server.enqueue(
                MockResponse().setBody(
                    """{"status":"CHECKED_IN","date":"2026-11-29","gold_awarded":200,"latest_check_in":null,"balance":200,"week":[{"date":"2026-11-23","state":"CHECKED"},{"date":"2026-11-24","state":"MISSED"},{"date":"2026-11-25","state":"MISSED"},{"date":"2026-11-26","state":"MISSED"},{"date":"2026-11-27","state":"MISSED"},{"date":"2026-11-28","state":"MISSED"},{"date":"2026-11-29","state":"TODAY_DONE"}]}"""
                )
            )
            val first = repo.checkInToday()
            assertEquals(
                CheckInResult.CheckedIn(LocalDate(2026, 11, 29), CheckInConfig.CHECK_IN_GOLD),
                first,
            )
            assertEquals(200, store.goldBalance.value)
            assertEquals(CheckInDayState.TODAY_DONE, repo.observeWeek().first().last().state)

            server.enqueue(
                MockResponse().setBody(
                    """{"status":"ALREADY_CHECKED_IN","date":"2026-11-29","gold_awarded":0,"latest_check_in":null,"balance":200,"week":[{"date":"2026-11-23","state":"CHECKED"},{"date":"2026-11-24","state":"MISSED"},{"date":"2026-11-25","state":"MISSED"},{"date":"2026-11-26","state":"MISSED"},{"date":"2026-11-27","state":"MISSED"},{"date":"2026-11-28","state":"MISSED"},{"date":"2026-11-29","state":"TODAY_DONE"}]}"""
                )
            )
            val second = repo.checkInToday()
            assertEquals(CheckInResult.AlreadyCheckedIn(LocalDate(2026, 11, 29)), second)
            assertEquals(200, store.goldBalance.value)
        }
    }
}
