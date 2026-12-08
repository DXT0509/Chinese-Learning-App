package com.example.chineselearningapp.feature.roadmap

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.chineselearningapp.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

internal data class WordSpeech(
    val ready: Boolean,
    val unavailable: Boolean,
    val isSpeaking: Boolean = false,
    val speak: () -> Unit,
    val speakWithRate: (Float) -> Unit = {},
    val stop: () -> Unit = {},
)

private fun hanziAudioSlug(text: String): String =
    text.trim().codePoints().toArray().joinToString("_") { cp -> Integer.toHexString(cp) }

private suspend fun fetchOrCachedOgg(cacheDir: File, hanzi: String): File? = withContext(Dispatchers.IO) {
    val trimmed = hanzi.trim()
    if (trimmed.isEmpty()) return@withContext null
    val dir = File(cacheDir, "word_audio").apply { mkdirs() }
    val target = File(dir, "${hanziAudioSlug(trimmed)}.ogg")
    if (target.exists() && target.length() > 64L) return@withContext target

    val base = BuildConfig.API_BASE_URL.trimEnd('/')
    val encoded = URLEncoder.encode(trimmed, "UTF-8")
    val url = URL("$base/api/v1/audio/word?text=$encoded")
    val conn = (url.openConnection() as? HttpURLConnection) ?: return@withContext null
    try {
        conn.connectTimeout = 2500
        conn.readTimeout = 3500
        conn.requestMethod = "GET"
        if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
        val bytes = conn.inputStream.use { it.readBytes() }
        if (bytes.size <= 64) return@withContext null
        val tmp = File(dir, "${target.name}.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.writeBytes(bytes)
            tmp.delete()
        }
        target
    } catch (_: Exception) {
        null
    } finally {
        conn.disconnect()
    }
}

@Composable
internal fun rememberWordSpeech(hanzi: String, volume: Float = 1.0f): WordSpeech {
    val context = LocalContext.current.applicationContext
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val currentHanzi by rememberUpdatedState(hanzi)
    val currentVolume by rememberUpdatedState(volume)

    var engine by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }
    var unavailable by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var cachedAudioFile by remember(hanzi) { mutableStateOf<File?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var playJob by remember { mutableStateOf<Job?>(null) }

    fun releaseMediaPlayer() {
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    // Prefetch real human .ogg recording if available on backend
    LaunchedEffect(hanzi) {
        cachedAudioFile = null
        val file = fetchOrCachedOgg(context.cacheDir, hanzi)
        if (currentHanzi == hanzi) {
            cachedAudioFile = file
        }
    }

    DisposableEffect(context, owner) {
        var disposed = false
        val handler = Handler(Looper.getMainLooper())
        ttsReady = false
        unavailable = false
        isSpeaking = false
        val speech = TextToSpeech(context) { status ->
            handler.post {
                if (!disposed) {
                    val language = if (status == TextToSpeech.SUCCESS) engine?.setLanguage(Locale.SIMPLIFIED_CHINESE) else null
                    ttsReady = language != null && language >= TextToSpeech.LANG_AVAILABLE
                    unavailable = !ttsReady && cachedAudioFile == null
                }
            }
        }
        engine = speech
        speech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                handler.post { if (!disposed) isSpeaking = true }
            }
            override fun onDone(utteranceId: String?) {
                handler.post { if (!disposed) isSpeaking = false }
            }
            @Deprecated("Required by the platform listener")
            override fun onError(utteranceId: String?) {
                handler.post {
                    if (!disposed) {
                        isSpeaking = false
                        unavailable = cachedAudioFile == null
                    }
                }
            }
        })
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                playJob?.cancel()
                releaseMediaPlayer()
                speech.stop()
                isSpeaking = false
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            disposed = true
            owner.lifecycle.removeObserver(observer)
            handler.removeCallbacksAndMessages(null)
            playJob?.cancel()
            releaseMediaPlayer()
            speech.stop()
            speech.shutdown()
            engine = null
        }
    }

    fun speakWithTts(rate: Float) {
        if (ttsReady && owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, currentVolume.coerceIn(0f, 1f))
            }
            engine?.setSpeechRate(rate)
            val utteranceId = "word-speech-${System.currentTimeMillis()}"
            val res = engine?.speak(currentHanzi, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
            if (res == TextToSpeech.SUCCESS) {
                isSpeaking = true
                unavailable = false
            } else {
                unavailable = true
                isSpeaking = false
            }
        }
    }

    fun playOggFile(file: File, rate: Float): Boolean {
        return try {
            releaseMediaPlayer()
            engine?.stop()
            val vol = currentVolume.coerceIn(0f, 1f)
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setVolume(vol, vol)
                prepare()
                runCatching {
                    playbackParams = PlaybackParams().setSpeed(rate.coerceIn(0.5f, 2.0f))
                }
                setOnCompletionListener {
                    isSpeaking = false
                    releaseMediaPlayer()
                }
                setOnErrorListener { _, _, _ ->
                    isSpeaking = false
                    releaseMediaPlayer()
                    speakWithTts(rate)
                    true
                }
                start()
            }
            mediaPlayer = mp
            isSpeaking = true
            unavailable = false
            true
        } catch (_: Exception) {
            releaseMediaPlayer()
            false
        }
    }

    val speakWithRate: (Float) -> Unit = { rate ->
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            val readyFile = cachedAudioFile
            if (readyFile != null && readyFile.exists()) {
                if (!playOggFile(readyFile, rate)) {
                    speakWithTts(rate)
                }
            } else {
                playJob?.cancel()
                playJob = scope.launch {
                    try {
                        val fetched = fetchOrCachedOgg(context.cacheDir, currentHanzi)
                        if (fetched != null) {
                            cachedAudioFile = fetched
                            if (!playOggFile(fetched, rate)) {
                                speakWithTts(rate)
                            }
                        } else {
                            speakWithTts(rate)
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    }
                }
            }
        }
    }

    return WordSpeech(
        ready = ttsReady || cachedAudioFile != null,
        unavailable = unavailable && cachedAudioFile == null,
        isSpeaking = isSpeaking,
        speak = { speakWithRate(1.0f) },
        speakWithRate = speakWithRate,
        stop = {
            playJob?.cancel()
            releaseMediaPlayer()
            engine?.stop()
            isSpeaking = false
        }
    )
}
