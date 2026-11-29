package com.example.chineselearningapp

import com.example.chineselearningapp.domain.model.StreakDisplay
import com.example.chineselearningapp.domain.model.StreakIncrementEvent
import com.example.chineselearningapp.feature.home.data.RemoteStreakRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StreakRepositoryTest {

    @Test
    fun recordActivityUpdatesDisplayAndEmitsIncrementEventOnlyWhenIncremented() = runTest {
        MockWebServer().use { server ->
            val (api, session, store) = createRemoteHomeTestEnv(server)
            val repo = RemoteStreakRepository(api, session, store)
            val events = mutableListOf<StreakIncrementEvent>()
            val job = launch(UnconfinedTestDispatcher(testScheduler)) {
                repo.incrementEvents.collect { events.add(it) }
            }

            server.enqueue(
                MockResponse().setBody(
                    """{"old_streak":1,"new_streak":2,"incremented":true,"display":{"count":2,"is_active_today":true,"current_streak":2,"longest_streak":5,"last_active_date":"2026-11-29"}}"""
                )
            )
            repo.recordActivity()
            val req = server.takeRequest()
            assertEquals("POST", req.method)
            assertEquals("/api/v1/me/streak/activity", req.requestUrl?.encodedPath)
            assertEquals(StreakDisplay(count = 2, isActiveToday = true), repo.observeDisplay().first())

            server.enqueue(
                MockResponse().setBody(
                    """{"old_streak":2,"new_streak":2,"incremented":false,"display":{"count":2,"is_active_today":true,"current_streak":2,"longest_streak":5,"last_active_date":"2026-11-29"}}"""
                )
            )
            repo.recordActivity()

            assertEquals(listOf(StreakIncrementEvent(oldStreak = 1, newStreak = 2)), events)
            job.cancel()
        }
    }

    @Test
    fun switchingAccountClearsAndLoadsNewAccountState() = runTest {
        MockWebServer().use { server ->
            val (api, session, store) = createRemoteHomeTestEnv(server)
            val repo = RemoteStreakRepository(api, session, store)

            server.enqueue(
                MockResponse().setBody(
                    """{"level":{"level":2,"xp_into_level":10,"xp_needed":250,"total_xp":210},"streak":{"count":4,"is_active_today":true,"current_streak":4,"longest_streak":4,"last_active_date":"2026-11-29"},"gold_balance":600,"check_in_week":[]}"""
                )
            )
            store.bindAndRefresh("user-a")
            assertEquals(StreakDisplay(count = 4, isActiveToday = true), repo.observeDisplay().first())

            server.enqueue(
                MockResponse().setBody(
                    """{"level":{"level":1,"xp_into_level":0,"xp_needed":200,"total_xp":0},"streak":{"count":0,"is_active_today":false,"current_streak":0,"longest_streak":0,"last_active_date":null},"gold_balance":0,"check_in_week":[]}"""
                )
            )
            store.bindAndRefresh("user-b")
            assertEquals(StreakDisplay(count = 0, isActiveToday = false), repo.observeDisplay().first())
            assertEquals(0, store.goldBalance.value)
        }
    }
}
