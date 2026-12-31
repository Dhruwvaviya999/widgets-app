package com.example.widgets_app.ui

import android.app.ActivityOptions
import android.app.PendingIntent
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.core.view.WindowCompat
import com.example.widgets_app.widget.Music
import com.example.widgets_app.widget.SEEK_IDS
import com.example.widgets_app.widget.Track
import com.example.widgets_app.widget.WidgetKind
import kotlin.math.abs

/**
 * A tap on the bar of a music widget: the track jumps there, and [SeekActivity] takes over from the widget.
 *
 * The widget doesn't start the activity itself, since the home screen lets everything that a widget starts
 * grow out of it. That would show that there is something else in front of the widget now.
 */
class SeekReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val track = Music.read(context)?.takeIf { it.canSeek } ?: return
        val place = intent.getIntExtra(SeekActivity.EXTRA_PLACE, 0)
        val before = track.positionAt(SystemClock.elapsedRealtime()) / track.duration.toFloat()
        // A tap on the handle or right next to it wants to grab it, not to jump.
        val isJump = abs(place - (before * SEEK_IDS.size).toInt().coerceAtMost(SEEK_IDS.lastIndex)) > 1
        // The middle of the part, but the first one is the start of the track.
        val share = if (place == 0) 0f else (place + 0.5f) / SEEK_IDS.size
        val activity = Intent(context, SeekActivity::class.java)
            .putExtras(intent)
            .putExtra(SeekActivity.EXTRA_BEFORE, before)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        if (isJump) activity.putExtra(SeekActivity.EXTRA_JUMP, share)
        activity.sourceBounds = intent.sourceBounds
        context.startActivity(activity, ActivityOptions.makeCustomAnimation(context, 0, 0).toBundle())
        if (isJump) Music.seek(context, share)
    }

    companion object {
        /** For the part with the index [place] in [SEEK_IDS]. */
        fun pendingIntent(context: Context, kind: WidgetKind, appWidgetId: Int, place: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                place,
                Intent(context, SeekReceiver::class.java)
                    .setIdentifier("$appWidgetId")
                    .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                    .putExtra(SeekActivity.EXTRA_KIND, kind.name)
                    .putExtra(SeekActivity.EXTRA_WIDGET, appWidgetId)
                    .putExtra(SeekActivity.EXTRA_PLACE, place),
                // The launcher adds where the part is on the screen.
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
    }
}

/**
 * Lets a finger drag the bar of a music widget. The widget itself can't do that: the home screen takes every
 * sideways movement on it for turning the page. So for a moment there is a copy of the widget in the same
 * place, see [SeekLayout], and nothing else. It comes and goes without any animation.
 */
class SeekActivity : ComponentActivity() {
    private var layout: SeekLayout? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val kind = WidgetKind.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_KIND) }
        val read = Music.read(this)?.takeIf { it.canSeek }
        val part = intent.sourceBounds
        if (read == null || kind == null || part == null) {
            finish()
            return
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        // The icons at the top stay as they are on the home screen.
        val hints = WallpaperManager.getInstance(this)
            .getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.colorHints ?: 0
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars =
            hints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0

        val jump = intent.getFloatExtra(EXTRA_JUMP, -1f)
        val isJump = jump >= 0 && savedInstanceState == null
        val place = intent.getIntExtra(EXTRA_PLACE, 0)
        val layout = SeekLayout(this, kind, intent.getIntExtra(EXTRA_WIDGET, 0), place, part, onClose = ::close)
        layout.start(
            track = if (isJump) read.movedTo(jump) else read,
            before = if (isJump) intent.getFloatExtra(EXTRA_BEFORE, jump) else null,
        )
        this.layout = layout
        setContentView(layout)
        onBackPressedDispatcher.addCallback { layout.close() }
    }

    private fun close() {
        finish()
        @Suppress("DEPRECATION") // The new one needs Android 14, and this one still works.
        overridePendingTransition(0, 0)
    }

    /** Another app is in front, so nobody waits for this one anymore. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) finish()
    }

    companion object {
        internal const val EXTRA_KIND = "kind"
        internal const val EXTRA_WIDGET = "widget"
        internal const val EXTRA_PLACE = "place"
        internal const val EXTRA_BEFORE = "before"
        internal const val EXTRA_JUMP = "jump"
    }
}
