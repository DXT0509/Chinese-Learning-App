package com.example.chineselearningapp

import com.example.chineselearningapp.feature.roadmap.encodePcm16MonoWav
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SpeechRecognitionTest {
    @Test
    fun encodePcm16MonoWavWritesValidHeaderAndPayloadSize() {
        val pcm = ByteArray(3200) { (it % 127).toByte() }
        val wav = encodePcm16MonoWav(pcm, sampleRate = 16_000)

        assertEquals(44 + pcm.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))

        val buf = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(36 + pcm.size, buf.getInt(4))
        assertEquals(1.toShort(), buf.getShort(20)) // PCM
        assertEquals(1.toShort(), buf.getShort(22)) // Mono
        assertEquals(16_000, buf.getInt(24)) // Sample rate
        assertEquals(16.toShort(), buf.getShort(34)) // Bits per sample
        assertEquals(pcm.size, buf.getInt(40))
    }
}
