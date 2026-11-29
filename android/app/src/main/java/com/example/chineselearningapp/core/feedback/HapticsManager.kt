package com.example.chineselearningapp.core.feedback

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import com.example.chineselearningapp.core.datastore.AppPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Centralized haptic feedback wrapper that respects the user's haptics preference.
 * All haptic triggers across the app should go through this manager.
 */
@Singleton
class HapticsManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val appPreferences: AppPreferences,
) {
    @Volatile
    internal var enabled: Boolean = true

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    suspend fun syncFromPreferences() {
        enabled = appPreferences.hapticsEnabled.first()
    }

    fun perform(hapticFeedback: HapticFeedback, type: HapticFeedbackType) {
        if (!enabled) return
        hapticFeedback.performHapticFeedback(type)
    }

    @SuppressLint("MissingPermission")
    fun vibrateWaveform(timings: LongArray, amplitudes: IntArray) {
        if (!enabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(timings, -1)
        }
    }

    @SuppressLint("MissingPermission")
    fun vibrateOneShot(milliseconds: Long) {
        if (!enabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(milliseconds, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(milliseconds)
        }
    }
}

@Composable
fun rememberHapticsManager(): HapticsManager {
    val context = LocalContext.current.applicationContext
    val appPreferences = remember(context) { AppPreferences(context) }
    val manager = remember(context) { HapticsManager(context, appPreferences) }
    var isEnabled by remember { mutableStateOf(true) }
    LaunchedEffect(appPreferences) {
        appPreferences.hapticsEnabled.collect { value ->
            isEnabled = value
            manager.enabled = value
        }
    }
    // Keep reference reactive in case caller inspects it
    manager.enabled = isEnabled
    return manager
}
