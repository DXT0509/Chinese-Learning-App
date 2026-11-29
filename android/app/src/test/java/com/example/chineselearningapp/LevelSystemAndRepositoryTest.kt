package com.example.chineselearningapp

import com.example.chineselearningapp.domain.model.LevelConfig
import com.example.chineselearningapp.domain.model.LevelState
import com.example.chineselearningapp.domain.model.LevelSystem
import com.example.chineselearningapp.domain.model.LevelUpResult
import com.example.chineselearningapp.feature.home.data.RemoteLevelRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelSystemAndRepositoryTest {

    @Test
    fun zeroXpIsLevelOneWithZeroIntoLevel() {
        assertEquals(
            LevelState(level = 1, xpIntoLevel = 0, xpNeeded = 200),
            LevelSystem.levelFromTotalXp(0),
        )
        assertNull(LevelSystem.levelTitle(1))
    }

    @Test
    fun exactTwoHundredXpReachesLevelTwoWithZeroRemainder() {
        assertEquals(200, LevelConfig.xpToNext(1))
        assertEquals(250, LevelConfig.xpToNext(2))
        assertEquals(
            LevelState(level = 2, xpIntoLevel = 0, xpNeeded = 250, totalXp = 200),
            LevelSystem.levelFromTotalXp(200),
        )
    }

    @Test
    fun addXpSendsAuthenticatedRequestAndUpdatesObservedLevel() = runTest {
        MockWebServer().use { server ->
            val (api, session, store) = createRemoteHomeTestEnv(server)
            val repo = RemoteLevelRepository(api, session, store)

            server.enqueue(
                MockResponse().setBody(
                    """{"old_level":1,"new_level":3,"leveled_up":true,"level_state":{"level":3,"xp_into_level":50,"xp_needed":300,"total_xp":500}}"""
                )
            )
            val result = repo.addXp(500, sessionId = "big-lesson")
            val req = server.takeRequest()
            assertEquals("POST", req.method)
            assertEquals("/api/v1/me/level/xp", req.path)
            assertEquals("Bearer access-token", req.getHeader("Authorization"))
            assertTrue(result.leveledUp)
            assertEquals(LevelUpResult(oldLevel = 1, newLevel = 3, leveledUp = true), result)
            assertEquals(LevelState(level = 3, xpIntoLevel = 50, xpNeeded = 300, totalXp = 500), repo.observeLevel().first())

            server.enqueue(
                MockResponse().setBody(
                    """{"old_level":3,"new_level":3,"leveled_up":false,"level_state":{"level":3,"xp_into_level":50,"xp_needed":300,"total_xp":500}}"""
                )
            )
            val dup = repo.addXp(500, sessionId = "big-lesson")
            assertFalse(dup.leveledUp)
        }
    }
}
