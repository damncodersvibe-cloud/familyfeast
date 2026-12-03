package com.example.core

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.WakeLockStatus
import java.util.Locale

private const val COOK_TIMER_CHANNEL_ID = "family_feast_cook_timers"

/**
 * Unwraps the hosting Activity from a Jetpack Compose Context safely.
 */
tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

/**
 * Zero-permission, lifecycle-aware Screen Awake Mode using `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON`.
 * - Automatically releases keep-screen-on when backgrounded (`ON_PAUSE`) and reacquires on `ON_RESUME`.
 * - Reports `WakeLockStatus.UNAVAILABLE` honestly if no Activity window is attached.
 */
@Composable
fun CookScreenAwakeEffect(
    enabled: Boolean,
    onStatusChanged: (WakeLockStatus) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(enabled, context) {
        val activity = context.findHostActivity()
        if (activity == null) {
            onStatusChanged(WakeLockStatus.UNAVAILABLE)
        } else if (enabled) {
            activity.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            onStatusChanged(WakeLockStatus.ACTIVE)
        } else {
            activity.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            onStatusChanged(WakeLockStatus.OFF)
        }
    }

    DisposableEffect(lifecycleOwner, enabled, context) {
        val activity = context.findHostActivity()
        val observer = LifecycleEventObserver { _, event ->
            if (activity == null) {
                onStatusChanged(WakeLockStatus.UNAVAILABLE)
                return@LifecycleEventObserver
            }
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    activity.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    if (enabled) onStatusChanged(WakeLockStatus.PAUSED_BACKGROUND)
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (enabled) {
                        activity.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        onStatusChanged(WakeLockStatus.ACTIVE)
                    } else {
                        activity.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        onStatusChanged(WakeLockStatus.OFF)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            onStatusChanged(WakeLockStatus.OFF)
        }
    }
}

/**
 * Lifecycle-safe Android TextToSpeech wrapper for reading instructions, ingredients, and timer status aloud.
 * Gracefully degrades to silent visual-only operation if TTS engine is unavailable.
 */
class CookSpeechSynthesizer(context: Context) {
    private var tts: TextToSpeech? = null
    @Volatile
    private var ready: Boolean = false
    private var pendingUtterance: String? = null

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    runCatching { tts?.language = Locale.getDefault() }
                    ready = true
                    pendingUtterance?.let { queued ->
                        pendingUtterance = null
                        speak(queued)
                    }
                } else {
                    ready = false
                }
            }
        }
    }

    fun speak(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        if (!ready) {
            pendingUtterance = clean
            return
        }
        runCatching {
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "cook_tts_${System.currentTimeMillis()}")
        }
    }

    fun stop() {
        pendingUtterance = null
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        pendingUtterance = null
        ready = false
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}

/**
 * Honest timer completion alert dispatcher:
 * - Always supports in-app visual alert banner.
 * - Plays a short kitchen chime via ToneGenerator when sound is enabled.
 * - Triggers haptic vibration when available.
 * - Posts a system notification ONLY when `POST_NOTIFICATIONS` is granted (or API < 33),
 *   without falsely promising background delivery when OS Doze or notification settings block alerts.
 */
object CookTimerNotifier {

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasMicPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun notifyTimerCompleted(
        context: Context,
        timerId: String,
        label: String,
        recipeTitle: String,
        soundEnabled: Boolean,
    ): Boolean {
        if (soundEnabled) {
            playChime()
        }
        vibrateBriefly(context)

        if (!hasNotificationPermission(context)) {
            return false
        }

        return runCatching {
            ensureChannel(context)
            val notification = NotificationCompat.Builder(context, COOK_TIMER_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Timer finished: $label")
                .setContentText("Your timer for $recipeTitle is complete.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()
            try {
                NotificationManagerCompat.from(context).notify(timerId.hashCode(), notification)
                true
            } catch (_: SecurityException) {
                // Notification permission can change after the initial check.
                false
            }
        }.getOrDefault(false)
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(COOK_TIMER_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    COOK_TIMER_CHANNEL_ID,
                    "Cooking Timers",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Alerts when active Family Feast cooking timers complete."
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun playChime() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_ALARM, 80)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 450)
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateBriefly(context: Context) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(250L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    vibrator.vibrate(250L)
                }
            }
        }
    }
}
