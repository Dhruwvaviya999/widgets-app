package com.example.widgets_app.widget

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.util.LruCache
import android.view.KeyEvent
import androidx.core.graphics.createBitmap
import com.example.widgets_app.R
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** What a music app is playing, or was playing before it was paused. */
class Track(
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val isPlaying: Boolean,
    /** In milliseconds, or 0 if it isn't known, as for a radio station. */
    val duration: Long,
    /** At [readAt], in milliseconds. */
    val position: Long,
    /** In the time of [SystemClock.elapsedRealtime]. */
    val readAt: Long = SystemClock.elapsedRealtime(),
    val open: PendingIntent? = null,
    /** 1 for music, often more for podcasts. */
    val speed: Float = 1f,
    /** If the app can jump to another place in the track. */
    val canSeek: Boolean = false,
    /** The same as [art], for widgets that are mostly picture. */
    val large: Bitmap? = null,
) {
    /** Stays the same while the track plays on, and moves when it is paused or skipped. */
    val start get() = readAt - position

    /** At a [time] of [SystemClock.elapsedRealtime], in milliseconds. */
    fun positionAt(time: Long): Long {
        val passed = if (isPlaying) (speed * (time - readAt)).toLong() else 0
        return (position + passed).coerceIn(0, if (duration > 0) duration else Long.MAX_VALUE)
    }

    /** The same track right after a jump to a [share] of it, between 0 and 1. */
    fun movedTo(share: Float) = Track(
        title, artist, art, isPlaying, duration, (share * duration).toLong(),
        open = open, speed = speed, canSeek = canSeek, large = large,
    )

    /** If a widget with [other] would look different. */
    fun differsFrom(other: Track?): Boolean = other == null || title != other.title ||
        artist != other.artist || (art == null) != (other.art == null) ||
        isPlaying != other.isPlaying || duration != other.duration ||
        speed != other.speed || canSeek != other.canSeek ||
        abs(if (isPlaying) start - other.start else position - other.position) > 1_000
}

/**
 * The buttons of the music widgets work without any permission. Title and picture need the access to
 * notifications: Android only tells such apps what is playing. The app doesn't read notifications.
 */
object Music {
    val KINDS get() = WidgetKind.entries.filter { it.defaultConfig.content is WidgetContent.Music }
    private const val ART_PX = 320
    private const val LARGE_PX = 540
    private val arts = LruCache<String, Bitmap>(6)
    private val shaped = LruCache<String, Bitmap>(3)

    fun hasAccess(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(listener(context))

    fun listener(context: Context) = ComponentName(context, MusicListenerService::class.java)

    /** Null without access or if no app has something to play. */
    fun read(context: Context): Track? = current(context)?.second

    private fun current(context: Context): Pair<MediaController, Track>? {
        if (!hasAccess(context)) return null
        val controllers = try {
            context.getSystemService(MediaSessionManager::class.java).getActiveSessions(listener(context))
        } catch (_: SecurityException) {
            return null // Taken away in between.
        }
        return controllers.sortedByDescending { it.isPlaying }
            .firstNotNullOfOrNull { controller -> read(controller)?.let { controller to it } }
    }

    /** Jumps to a [share] of the track that the widgets show, between 0 and 1. */
    fun seek(context: Context, share: Float) {
        val (controller, track) = current(context) ?: return
        if (track.canSeek) controller.transportControls.seekTo((share * track.duration).toLong())
    }

    private fun read(controller: MediaController): Track? {
        val data = controller.metadata ?: return null
        fun text(vararg keys: String) =
            keys.firstNotNullOfOrNull { key -> data.getText(key)?.toString()?.ifBlank { null } }
        val title = text(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_TITLE)
            ?: return null
        val artist = text(
            MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST,
            MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE,
        ).orEmpty()
        val now = SystemClock.elapsedRealtime()
        val state = controller.playbackState
        val duration = data.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0)
        // Some apps don't tell it.
        val speed = state?.playbackSpeed?.takeIf { it > 0 } ?: 1f
        val passed = if (state?.state != PlaybackState.STATE_PLAYING) 0
        else ((now - state.lastPositionUpdateTime) * speed).toLong()
        val position = ((state?.position ?: 0) + passed).coerceAtLeast(0)
        val art = listOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON,
        ).firstNotNullOfOrNull(data::getBitmap)
        return Track(
            title = title.take(MAX_TEXT),
            artist = artist.take(MAX_TEXT),
            art = art?.let { small("$title\n$artist", it, ART_PX) },
            isPlaying = controller.isPlaying,
            duration = duration,
            position = if (duration > 0) position.coerceAtMost(duration) else position,
            readAt = now,
            open = controller.sessionActivity,
            speed = speed,
            canSeek = duration > 0 && state != null && state.actions and PlaybackState.ACTION_SEEK_TO != 0L,
            large = art?.let { small("$title\n$artist", it, LARGE_PX) },
        )
    }

    private val MediaController.isPlaying
        get() = playbackState?.state in setOf(PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING)

    /** The middle of [art] in a small size. Always the same instance for a track. */
    private fun small(track: String, art: Bitmap, side: Int): Bitmap? {
        val key = "$track ${art.width} ${art.height} $side"
        arts[key]?.let { return it }
        // A bitmap of the graphics card can't be drawn here.
        val source = (if (art.config == Bitmap.Config.HARDWARE) art.copy(Bitmap.Config.ARGB_8888, false) else art)
            ?: return null
        return square(source, side).also { arts.put(key, it) }
    }

    private fun square(source: Bitmap, side: Int): Bitmap = createBitmap(side, side).also {
        val scale = max(side / source.width.toFloat(), side / source.height.toFloat())
        Canvas(it).apply {
            translate((side - scale * source.width) / 2, (side - scale * source.height) / 2)
            scale(scale, scale)
            drawBitmap(source, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        }
    }

    /** [art] cut out in the form of [shape]. */
    fun shaped(art: Bitmap, shape: WidgetShape): Bitmap {
        val key = "${art.generationId} $shape"
        return shaped[key] ?: createBitmap(ART_PX, ART_PX).also {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            Canvas(it).drawPath(shape.outline(ART_PX), paint)
            shaped.put(key, it)
        }
    }

    /** For the gallery. */
    fun sample(context: Context) = Track(
        context.getString(R.string.music_sample_title), context.getString(R.string.music_sample_artist),
        landscape(context, ART_PX), isPlaying = false, duration = 204_000, position = 125_000,
    )

    /** For widgets that are mostly picture, as long as there is no cover. */
    fun landscape(context: Context, side: Int = LARGE_PX): Bitmap {
        val key = "$SAMPLE $side"
        return arts[key] ?: createBitmap(side, side).also {
            context.getDrawable(R.drawable.photo_sample)!!.run {
                setBounds(0, 0, side, side)
                draw(Canvas(it))
            }
            arts.put(key, it)
        }
    }

    /** Without access it is only known if there is any sound at all. */
    fun isPlaying(context: Context): Boolean =
        if (hasAccess(context)) read(context)?.isPlaying == true
        else context.getSystemService(AudioManager::class.java).isMusicActive

    /** The same as a button on earphones: Android gives it to the app that played last. */
    fun press(context: Context, keyCode: Int) {
        val audio = context.getSystemService(AudioManager::class.java)
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            audio.dispatchMediaKeyEvent(KeyEvent(action, keyCode))
        }
    }

    private const val SAMPLE = "sample"
    private const val MAX_TEXT = 200
}

/**
 * Redraws the music widgets when a track starts or stops. Android runs it for as long as there are such
 * widgets and the user allows it. It does nothing with notifications, and the manifest asks for none.
 */
class MusicListenerService : NotificationListenerService() {
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sessions by lazy { getSystemService(MediaSessionManager::class.java) }
    private var controllers = emptyList<MediaController>()
    private var isWaiting = false
    private var last: Track? = null
    private val catchUp = Runnable { redrawSoon() }
    /** Even if nothing has changed. */
    private val renew = Runnable {
        synchronized(this) { last = null }
        redrawSoon()
    }

    private val sessionsChanged =
        MediaSessionManager.OnActiveSessionsChangedListener { watch(it.orEmpty()) }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = redrawSoon()
        override fun onMetadataChanged(metadata: MediaMetadata?) = redrawSoon()
    }

    override fun onListenerConnected() {
        if (!isNeeded(this)) {
            requestUnbind()
            return
        }
        running = this
        try {
            sessions.addOnActiveSessionsChangedListener(sessionsChanged, Music.listener(this), handler)
            watch(sessions.getActiveSessions(Music.listener(this)))
        } catch (_: SecurityException) {
            // Taken away in between.
        }
    }

    override fun onListenerDisconnected() = stop()

    override fun onDestroy() {
        stop()
        scope.cancel()
        super.onDestroy()
    }

    private fun stop() {
        if (running === this) running = null
        handler.removeCallbacks(catchUp)
        handler.removeCallbacks(renew)
        sessions.removeOnActiveSessionsChangedListener(sessionsChanged)
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = emptyList()
    }

    private fun watch(now: List<MediaController>) {
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = now
        controllers.forEach { it.registerCallback(callback, handler) }
        redrawSoon()
    }

    /** Apps report a new track in several steps, and some their position every second. */
    private fun redrawSoon() {
        if (isWaiting) return
        isWaiting = true
        handler.postDelayed({
            isWaiting = false
            scope.launch { redraw() }
        }, DELAY)
    }

    @Synchronized
    private fun redraw() {
        val track = Music.read(this)
        // The time in a widget can only run at the normal speed.
        handler.removeCallbacks(catchUp)
        if (running === this && track?.isPlaying == true && track.speed != 1f) {
            handler.postDelayed(catchUp, CATCH_UP)
        }
        if (track == null && last == null || track?.differsFrom(last) == false) return
        last = track
        // The hand that moves the bar is only good for a while.
        handler.removeCallbacks(renew)
        if (running === this && track?.isPlaying == true && track.duration - track.position > RENEW) {
            handler.postDelayed(renew, RENEW)
        }
        Music.KINDS.forEach { updateWidgets(this, it) }
    }

    companion object {
        private const val DELAY = 300L
        private const val CATCH_UP = 10_000L
        private const val RENEW = (1_000 * ProgressHand.MAX_SECONDS).toLong() - 10_000
        private var running: MusicListenerService? = null

        private fun isNeeded(context: Context) = Music.KINDS.any { hasWidgets(context, it) }

        /** Starts or stops it, depending on whether there are widgets for it. */
        fun sync(context: Context) {
            if (!isNeeded(context)) running?.requestUnbind()
            else if (running == null && Music.hasAccess(context)) requestRebind(Music.listener(context))
        }
    }
}
