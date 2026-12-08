package com.example.chineselearningapp.feature.roadmap

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

internal data class RecordedAudio(
    val wavBytes: ByteArray,
    val durationMs: Int,
    val peakRms: Float,
)

/** Records 16kHz mono 16-bit PCM audio via AudioRecord and packages it as WAV. */
internal class PcmAudioRecorder(
    private val scope: CoroutineScope,
    private val onRms: (Float) -> Unit,
    private val onMaxDuration: () -> Unit,
) {
    private var recorder: AudioRecord? = null
    private var captureJob: Job? = null
    private val pcmBuffer = ByteArrayOutputStream()
    private var startTimeMs: Long = 0L
    @Volatile
    private var peakRms: Float = 0f

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(source: Int, sampleRate: Int, bufferSize: Int): AudioRecord? {
        val record = try {
            AudioRecord(
                source,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize,
            )
        } catch (_: Exception) {
            return null
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return null
        }
        return record
    }

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        release()
        val sampleRate = SAMPLE_RATE_HZ
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) return false
        val bufferSize = maxOf(minBuf * 2, sampleRate / 5 * 2)
        val audioRecord = createAudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, sampleRate, bufferSize)
            ?: createAudioRecord(MediaRecorder.AudioSource.MIC, sampleRate, bufferSize)
            ?: return false
        return try {
            audioRecord.startRecording()
            recorder = audioRecord
            synchronized(pcmBuffer) { pcmBuffer.reset() }
            peakRms = 0f
            startTimeMs = SystemClock.elapsedRealtime()
            captureJob = scope.launch(Dispatchers.IO) {
                val readBuf = ShortArray(bufferSize / 2)
                var hitMaxDuration = false
                try {
                    while (isActive) {
                        val read = audioRecord.read(readBuf, 0, readBuf.size)
                        if (read > 0) {
                            val bytes = ByteArray(read * 2)
                            var sumSq = 0.0
                            for (i in 0 until read) {
                                val sample = readBuf[i]
                                sumSq += sample.toDouble() * sample.toDouble()
                                bytes[i * 2] = (sample.toInt() and 0xFF).toByte()
                                bytes[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
                            }
                            synchronized(pcmBuffer) { pcmBuffer.write(bytes) }
                            val rms = (sqrt(sumSq / read) / 12000.0).toFloat().coerceIn(0f, 1f)
                            if (rms > peakRms) peakRms = rms
                            withContext(Dispatchers.Main.immediate) { onRms(rms) }
                        }
                        if (SystemClock.elapsedRealtime() - startTimeMs >= MAX_RECORDING_MS) {
                            hitMaxDuration = true
                            break
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Stop loop cleanly; partial audio is still preserved if any.
                }
                if (hitMaxDuration) {
                    withContext(Dispatchers.Main.immediate) { onMaxDuration() }
                }
            }
            true
        } catch (_: Exception) {
            audioRecord.release()
            recorder = null
            false
        }
    }

    suspend fun stopAndBuildWav(): RecordedAudio? {
        val job = captureJob
        captureJob = null
        val rec = recorder
        recorder = null
        val durationMs = if (startTimeMs > 0L) {
            (SystemClock.elapsedRealtime() - startTimeMs).coerceIn(0L, MAX_RECORDING_MS).toInt()
        } else {
            0
        }
        job?.cancel()
        withContext(Dispatchers.IO) {
            try {
                rec?.stop()
            } catch (_: Exception) {
            }
            try {
                rec?.release()
            } catch (_: Exception) {
            }
        }
        val pcm = synchronized(pcmBuffer) {
            pcmBuffer.toByteArray().also { pcmBuffer.reset() }
        }
        if (pcm.isEmpty()) return null
        return RecordedAudio(
            wavBytes = encodePcm16MonoWav(pcm, SAMPLE_RATE_HZ),
            durationMs = durationMs,
            peakRms = peakRms,
        )
    }

    fun release() {
        captureJob?.cancel()
        captureJob = null
        val rec = recorder
        recorder = null
        try {
            rec?.stop()
        } catch (_: Exception) {
        }
        try {
            rec?.release()
        } catch (_: Exception) {
        }
        synchronized(pcmBuffer) { pcmBuffer.reset() }
        startTimeMs = 0L
        peakRms = 0f
    }

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val MAX_RECORDING_MS = 15_000L
    }
}

internal fun encodePcm16MonoWav(pcmBytes: ByteArray, sampleRate: Int = 16_000): ByteArray {
    val byteRate = sampleRate * 2
    val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("RIFF".toByteArray(Charsets.US_ASCII))
        putInt(36 + pcmBytes.size)
        put("WAVE".toByteArray(Charsets.US_ASCII))
        put("fmt ".toByteArray(Charsets.US_ASCII))
        putInt(16) // PCM chunk size
        putShort(1) // AudioFormat = PCM
        putShort(1) // Channels = Mono
        putInt(sampleRate)
        putInt(byteRate)
        putShort(2) // BlockAlign
        putShort(16) // BitsPerSample
        put("data".toByteArray(Charsets.US_ASCII))
        putInt(pcmBytes.size)
    }.array()
    return header + pcmBytes
}
