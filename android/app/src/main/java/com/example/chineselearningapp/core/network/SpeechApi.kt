package com.example.chineselearningapp.core.network

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

interface SpeechApi {
    @Multipart
    @POST("api/v1/speech/recognize")
    suspend fun recognize(
        @Header("Authorization") auth: String,
        @Part audio: MultipartBody.Part,
        @Part("hint") hint: RequestBody? = null,
    ): SpeechRecognizeDto
}

data class SpeechRecognizeDto(
    val text: String,
    val candidates: List<String> = emptyList(),
    val language: String = "zh",
)
