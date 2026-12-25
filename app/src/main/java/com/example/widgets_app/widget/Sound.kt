package com.example.widgets_app.widget

import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.app.NotificationManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.widgets_app.R
import java.time.Duration
import kotlin.math.roundToInt

internal fun hasWidgets(context: Context, kind: WidgetKind): Boolean =
    AppWidgetManager.getInstance(context).getAppWidgetIds(kind.component(context)).isNotEmpty()

/**
 * One short buzz, to feel that vibrate is on. Asked for as an alarm: Android drops other vibrations of
 * an app that isn't on the screen.
 */
internal fun buzz(context: Context) {
    val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return
    if (!vibrator.hasVibrator()) return
    val effect = VibrationEffect.createOneShot(BUZZ_MS, VibrationEffect.DEFAULT_AMPLITUDE)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
    }
}

private const val BUZZ_MS = 250L

/** What the phone does when somebody calls. */
enum class SoundMode(val ringer: Int, @get:StringRes val label: Int, @get:DrawableRes val icon: Int) {
    SILENT(AudioManager.RINGER_MODE_SILENT, R.string.sound_silent, R.drawable.ic_volume_off),
    VIBRATE(AudioManager.RINGER_MODE_VIBRATE, R.string.sound_vibrate, R.drawable.ic_vibrate),
    RING(AudioManager.RINGER_MODE_NORMAL, R.string.sound_ring, R.drawable.ic_volume_up);

    /** Android only lets apps with this access silence the phone, or end that. */
    fun needsAccess(context: Context): Boolean =
        (this == SILENT || read(context) == SILENT) && !hasSilentAccess(context)

    /** Changes nothing if it isn't allowed. */
    fun set(context: Context) {
        try {
            context.getSystemService(AudioManager::class.java).ringerMode = ringer
        } catch (_: SecurityException) {
            // Do not disturb was turned on in between.
        }
    }

    companion object {
        fun read(context: Context): SoundMode {
            val ringer = context.getSystemService(AudioManager::class.java).ringerMode
            return entries.firstOrNull { it.ringer == ringer } ?: RING
        }
    }
}

fun hasSilentAccess(context: Context): Boolean =
    context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

/** Of music and videos. */
object Volume {
    fun percent(context: Context): Int {
        val audio = context.getSystemService(AudioManager::class.java)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return (100f * audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max).roundToInt()
    }

    fun change(context: Context, isLouder: Boolean) =
        context.getSystemService(AudioManager::class.java).adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (isLouder) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
            0,
        )
}

/**
 * Redraws the sound widgets when the sound was changed somewhere else, such as with the keys of the
 * phone. The system starts it like [CalendarWorker], so nothing runs while nothing changes.
 */
class SoundWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!isNeeded(applicationContext)) return Result.success()
        enqueue(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
        KINDS.forEach { updateWidgets(applicationContext, it) }
        return Result.success()
    }

    companion object {
        internal const val NAME = "sound_changes"
        val KINDS = listOf(WidgetKind.SOUND_MODES, WidgetKind.SOUND_SWITCH, WidgetKind.VOLUME)

        /** Not public, so a phone may not have all of them. Then it takes until the next refresh. */
        private val VOLUMES = listOf("speaker", "headset", "headphone", "bt_a2dp", "ble_headset")

        /** Not for onUpdate. */
        fun sync(context: Context) {
            if (isNeeded(context)) enqueue(context, ExistingWorkPolicy.KEEP)
            else WorkManager.getInstance(context).cancelUniqueWork(NAME)
        }

        private fun isNeeded(context: Context) = KINDS.any { hasWidgets(context, it) }

        private fun enqueue(context: Context, policy: ExistingWorkPolicy) {
            val constraints = Constraints.Builder()
                .addContentUriTrigger(Settings.Global.getUriFor(Settings.Global.MODE_RINGER), false)
                .apply {
                    for (output in VOLUMES) {
                        addContentUriTrigger(Settings.System.getUriFor("volume_music_$output"), false)
                    }
                }
                .setTriggerContentUpdateDelay(Duration.ofMillis(500))
                .setTriggerContentMaxDelay(Duration.ofSeconds(3))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                NAME, policy, OneTimeWorkRequestBuilder<SoundWorker>().setConstraints(constraints).build(),
            )
        }
    }
}
