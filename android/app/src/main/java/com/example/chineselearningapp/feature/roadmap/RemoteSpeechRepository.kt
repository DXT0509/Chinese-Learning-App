package com.example.chineselearningapp.feature.roadmap

import com.example.chineselearningapp.core.network.SpeechApi
import com.example.chineselearningapp.feature.auth.data.RemoteSessionRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteSpeechRepository @Inject constructor(
    private val api: SpeechApi,
    private val session: RemoteSessionRepository,
) {
    suspend fun recognize(wavBytes: ByteArray, hint: String? = null): List<String> {
        val audioBody = wavBytes.toRequestBody("audio/wav".toMediaType())
        val audioPart = MultipartBody.Part.createFormData("audio", "speech.wav", audioBody)
        val hintBody = hint?.trim()?.takeIf { it.isNotEmpty() }
            ?.toRequestBody("text/plain".toMediaType())
        val response = session.authorized { auth ->
            api.recognize(auth = auth, audio = audioPart, hint = hintBody)
        }
        return response.candidates.ifEmpty {
            listOfNotNull(response.text.takeIf { it.isNotBlank() })
        }
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SpeechRepositoryEntryPoint {
    fun speechRepository(): RemoteSpeechRepository
}
