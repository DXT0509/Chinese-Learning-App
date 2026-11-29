package com.example.chineselearningapp

import com.example.chineselearningapp.core.network.HomeSystemsApi
import com.example.chineselearningapp.core.network.SessionApi
import com.example.chineselearningapp.core.network.SessionTokenStore
import com.example.chineselearningapp.core.network.TokensDto
import com.example.chineselearningapp.feature.auth.data.RemoteSessionRepository
import com.example.chineselearningapp.feature.home.data.RemoteHomeSystemsStore
import okhttp3.mockwebserver.MockWebServer
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

internal class InMemoryTokenStore(
    var tokens: TokensDto? = TokensDto("access-token", "refresh-token"),
) : SessionTokenStore {
    override fun read(): TokensDto? = tokens
    override fun write(tokens: TokensDto) {
        this.tokens = tokens
    }
    override fun clear() {
        tokens = null
    }
}

internal fun createRemoteHomeTestEnv(server: MockWebServer): Triple<HomeSystemsApi, RemoteSessionRepository, RemoteHomeSystemsStore> {
    val retrofit = Retrofit.Builder()
        .baseUrl(server.url("/"))
        .addConverterFactory(GsonConverterFactory.create())
        .build()
    val api = retrofit.create(HomeSystemsApi::class.java)
    val session = RemoteSessionRepository(retrofit.create(SessionApi::class.java), InMemoryTokenStore())
    val store = RemoteHomeSystemsStore(api, session)
    return Triple(api, session, store)
}
