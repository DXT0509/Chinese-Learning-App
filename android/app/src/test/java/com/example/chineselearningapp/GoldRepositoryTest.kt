package com.example.chineselearningapp

import com.example.chineselearningapp.domain.model.GoldReason
import com.example.chineselearningapp.feature.home.data.RemoteGoldRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoldRepositoryTest {

    @Test
    fun addAndSpendGoldSyncBalanceWithBackend() = runTest {
        MockWebServer().use { server ->
            val (api, session, store) = createRemoteHomeTestEnv(server)
            val repo = RemoteGoldRepository(api, session, store)

            server.enqueue(MockResponse().setBody("""{"balance":200}"""))
            repo.addGold(200, GoldReason.CHECK_IN)
            assertEquals(200, repo.observeBalance().first())

            server.enqueue(MockResponse().setBody("""{"success":true,"balance":100}"""))
            assertTrue(repo.spendGold(100, GoldReason.OTHER))
            assertEquals(100, repo.observeBalance().first())

            server.enqueue(MockResponse().setBody("""{"success":false,"balance":100}"""))
            assertFalse(repo.spendGold(300, GoldReason.OTHER))
            assertEquals(100, repo.observeBalance().first())
        }
    }
}
