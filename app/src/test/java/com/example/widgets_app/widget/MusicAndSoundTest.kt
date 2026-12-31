package com.example.widgets_app.widget

import android.app.Activity
import android.app.Application
import android.app.NotificationManager
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.Animatable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.InsetDrawable
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Looper
import android.os.SystemClock
import android.util.SizeF
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextClock
import android.widget.TextView
import androidx.core.graphics.createBitmap
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.widgets_app.R
import com.example.widgets_app.ui.SeekActivity
import com.example.widgets_app.ui.SeekLayout
import com.example.widgets_app.ui.WidgetConfigActivity
import java.lang.reflect.Proxy
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.tan
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.AudioDeviceInfoBuilder
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.util.ReflectionHelpers

/** Music, sound, earbuds, meters, dice and the clocks that Stage puts together. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31, 37], qualifiers = "w400dp-h800dp-xhdpi")
class MusicAndSoundTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val manager = AppWidgetManager.getInstance(context)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val defaultLocale = Locale.getDefault()
    private val kinds = WidgetKind.entries.filter { it.layout == R.layout.widget_stage }

    @Before
    fun useOneLanguage() = Locale.setDefault(Locale.US)

    @After
    fun reset() {
        // Otherwise the next test has a widget without a bar.
        sliders.forEach { it.pause().stop().destroy() }
        Locale.setDefault(defaultLocale)
    }

    private val sliders = mutableListOf<ActivityController<SeekActivity>>()

    private fun place(kind: WidgetKind) {
        val info = AppWidgetProviderInfo().also { it.provider = kind.component(context) }
        shadowOf(manager).addBoundWidget(7, info)
        updateWidget(context, manager, kind, 7)
    }

    private fun placed(): View = shadowOf(manager).getViewFor(7)

    private fun tap(id: Int) {
        placed().findViewById<View>(id).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private var lastSeek: Long? = null

    private fun play(isPlaying: Boolean, canSeek: Boolean = false, duration: Long = 268_000) {
        shadowOf(context.getSystemService(NotificationManager::class.java))
            .setNotificationListenerAccessGranted(Music.listener(context), true)
        val controller = MediaController(context, MediaSession(context, "test").sessionToken)
        shadowOf(controller).run {
            setMetadata(
                MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, "Kesariya")
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, "Arijit Singh")
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, duration)
                    .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888))
                    .build(),
            )
            setPlaybackState(
                PlaybackState.Builder().setState(
                    if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    60_000, 1f, SystemClock.elapsedRealtime(),
                ).setActions(if (canSeek) PlaybackState.ACTION_SEEK_TO else 0).build(),
            )
        }
        // Robolectric has no player that could get the commands.
        val player = Class.forName("android.media.session.ISessionController")
        ReflectionHelpers.setField(
            controller, "mSessionBinder",
            Proxy.newProxyInstance(player.classLoader, arrayOf(player)) { _, method, arguments ->
                if (method.name == "seekTo") lastSeek = arguments[1] as Long
                null
            },
        )
        shadowOf(context.getSystemService(MediaSessionManager::class.java)).run {
            clearControllers()
            addController(controller)
        }
    }

    @Test
    fun theMusicButtonsWorkWithoutAnyAccess() {
        for (kind in Music.KINDS) {
            place(kind)
            assertNull(Music.read(context))
            val play = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            val skips = if (kind == WidgetKind.MUSIC_DISC) listOf(KeyEvent.KEYCODE_MEDIA_NEXT)
            else listOf(KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_MEDIA_NEXT)
            // The second one is what a wide play button has next to its icon.
            val buttons = TAPS.zip(skips) + (R.id.widget_music_play to play) + (R.id.widget_music_play_area to play)
            for ((id, code) in buttons) {
                val before = shadowOf(audio).dispatchedMediaKeyEvents.size
                tap(id)
                val events = shadowOf(audio).dispatchedMediaKeyEvents.drop(before)
                assertEquals("$kind", listOf(code, code), events.map { it.keyCode })
                assertEquals(listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP), events.map { it.action })
            }
        }
    }

    @Test
    fun theTrackIsShownWithAccess() {
        play(isPlaying = true)
        val track = Music.read(context)!!
        assertEquals("Kesariya", track.title)
        assertTrue(track.isPlaying)
        assertEquals(320, track.art!!.width)
        assertEquals(320, track.art!!.height)
        assertEquals(540, track.large!!.width)
        assertEquals(540, track.large!!.height)
        place(WidgetKind.MUSIC_CARD)
        val texts = visibleTexts(placed())
        assertTrue("$texts", texts.containsAll(listOf("Kesariya", "Arijit Singh")))
        assertTrue("$texts", texts.containsAll(listOf("01:00", "04:28")))
        val button = placed().findViewById<CheckBox>(R.id.widget_music_play)
        assertEquals("Pause", button.contentDescription)
        assertTrue(button.isChecked)
    }

    /** Otherwise the icon would jump instead of changing smoothly. */
    @Test
    fun thePlayButtonOutlivesAnUpdateAndIsAnimated() {
        for (kind in Music.KINDS) {
            fun views(isPlaying: Boolean): RemoteViews {
                play(isPlaying)
                return render(context, kind, kind.defaultConfig, kind.defaultSize)
            }
            // Only what is on the screen gets animated.
            val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
            val host = AppWidgetHostView(activity)
            activity.setContentView(host)
            val view = views(isPlaying = false).apply(context, host)
            host.addView(view)
            shadowOf(Looper.getMainLooper()).idle()
            val button = view.findViewById<CheckBox>(R.id.widget_music_play)
            assertFalse(button.isChecked)
            assertFalse("$kind", button.background.current is Animatable)

            views(isPlaying = true).reapply(context, view)
            assertSame("$kind", button, view.findViewById(R.id.widget_music_play))
            assertTrue(button.isChecked)
            assertTrue("$kind", button.background.current is Animatable)
            button.jumpDrawablesToCurrentState()
            // The next track, for example.
            views(isPlaying = true).reapply(context, view)
            assertFalse("$kind", button.background.current is Animatable)
            views(isPlaying = false).reapply(context, view)
            assertTrue("$kind", button.background.current is Animatable)
        }
    }

    /** Without waiting for the app, which only knows a moment later that the music plays. */
    @Test
    fun theFormOfTheButtonChangesTogetherWithItsIcon() {
        val kind = WidgetKind.MUSIC_WAVE
        val size = kind.defaultSize
        for (isPlaying in listOf(false, true)) {
            play(isPlaying)
            val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
            val host = AppWidgetHostView(activity)
            activity.setContentView(host)
            val view = render(context, kind, kind.defaultConfig, size).apply(context, host)
            host.addView(view)
            layout(view, size)
            shadowOf(Looper.getMainLooper()).idle()
            val button = view.findViewById<CheckBox>(R.id.widget_music_play)
            assertEquals(1.5f, button.width / button.height.toFloat(), 0.03f)
            // The whole button can be tapped.
            assertEquals((button.parent as View).width, button.width)
            val icon = (button.foreground as InsetDrawable).drawable!!

            /** How much is missing at a corner, compared with the height. */
            fun corner(): Float {
                val picture = createBitmap(button.width, button.height)
                button.background.run {
                    setBounds(0, 0, picture.width, picture.height)
                    draw(Canvas(picture))
                }
                return (0 until picture.width).first { picture.getPixel(it, 0) ushr 24 > 127 } / picture.height.toFloat()
            }
            val before = corner()
            assertFalse(button.background.current is Animatable || icon.current is Animatable)
            button.performClick()
            assertTrue(button.background.current is Animatable && icon.current is Animatable)
            button.jumpDrawablesToCurrentState()
            val after = corner()
            assertTrue("$before $after", if (isPlaying) after > before + 0.05f else after < before - 0.05f)
        }
    }

    /** The clock hand is where the track is, at any time of the day and until it is over. */
    @Test
    fun theProgressHandFollowsTheTrack() {
        val day = 86_400_000L
        for (duration in listOf(20.0, 30.0, 45.0, 200.0, 268.0, 600.0, 3_000.0, 9_000.0)) {
            for (time in listOf(0L, 59_999L, day / 2 - 30_000, day / 2 + 7, day - 1, 20_452 * day + 47_123_456)) {
                for (start in listOf(0f, 0.3f, 0.9f)) {
                    val width = 160f
                    val left = (1 - start) * duration
                    val hand = ProgressHand.of(start * width, width, left, time)!!
                    val hours = if (hand.isHourHand) 12 else 1
                    assertTrue(hand.radius <= ProgressHand.MAX_RADIUS)
                    val offset = ZoneId.of(hand.zone).rules.getOffset(Instant.EPOCH).totalSeconds
                    // Until there is a new one, or a bit later.
                    for (step in 0..10) {
                        val passed = minOf(left, 1.5 * ProgressHand.MAX_SECONDS) * step / 10
                        val turn = ((time / 1_000.0 + passed + offset) / (hours * 3_600)).let { it - Math.round(it) }
                        val x = hand.x + hand.radius * tan(2 * PI * turn)
                        val expected = width * (start + passed / duration)
                        assertEquals("$duration s, $time, $start, $passed s", expected, x, 1.0)
                        // Almost upright, and the end of the hand stays on the line.
                        assertTrue(abs(turn) < 0.05)
                        val drop = hand.radius * (1 - cos(2 * PI * turn))
                        if (passed <= ProgressHand.MAX_SECONDS) assertTrue("$duration s, $start: $drop", drop < 1.6)
                    }
                }
            }
        }
        assertNull(ProgressHand.of(159f, 160f, 0.2, 0))
        assertNull(ProgressHand.of(160f, 160f, 0.0, 0))
    }

    /** With the clock of Android, which can't be set here: so the bar began earlier or later instead. */
    @Test
    fun theProgressBarMovesByItself() {
        val size = SizeF(200f, 40f)
        val box = Box(20f, 17f, 160f, 6f)
        fun filled(share: Float, secondsLeft: Double?, age: Double): Float {
            val views = RemoteViews(context.packageName, R.layout.widget_stage)
            Stage(context, views, size).progressBar(
                context, box, share, secondsLeft, R.color.widget_gain_light, R.color.widget_loss_light,
                now = System.currentTimeMillis() - (1_000 * age).toLong(),
            )
            val view = views.apply(context, AppWidgetHostView(context))
            layout(view, size)
            val stage = view.findViewById<View>(R.id.widget_stage)
            val picture = createBitmap(stage.width, stage.height).also { stage.draw(Canvas(it)) }
            val color = context.getColor(R.color.widget_gain_light)
            val pixels = (0 until picture.width).map { picture.getPixel(it, px(context, box.centerY)) == color }
            val first = pixels.indexOf(true)
            assertTrue(first == -1 || abs(first - px(context, box.x)) <= 1)
            assertEquals("in one piece", pixels.count { it }, pixels.lastIndexOf(true) - first + if (first == -1) 0 else 1)
            return pixels.count { it } / px(context, box.width).toFloat()
        }
        // One second is one step of the clock.
        assertEquals(0.4f, filled(0.4f, null, 0.0), 0.01f)
        assertEquals(0f, filled(0f, null, 0.0), 0.01f)
        assertEquals(0.4f, filled(0.4f, 120.0, 0.0), 0.02f)
        assertEquals(0.7f, filled(0.4f, 120.0, 60.0), 0.02f)
        assertEquals(1f, filled(0.4f, 120.0, 130.0), 0.01f)
        assertEquals(0.5f, filled(0f, 20.0, 10.0), 0.08f)
        assertEquals(0.35f, filled(0.25f, 5_400.0, 720.0), 0.02f)
    }

    /** Like the bar: the wave on the left of the dot, and the straight line on its right. */
    @Test
    fun theWaveMovesByItself() {
        val size = SizeF(200f, 40f)
        val colors = WidgetPalette.COCOA.colors(ColorMode.DARK)
        fun check(share: Float, secondsLeft: Double?, age: Double, expected: Float, isWavy: Boolean = true) {
            val views = RemoteViews(context.packageName, R.layout.widget_stage)
            Stage(context, views, size).waveBar(
                context, 20f, 20f, 160f, share, secondsLeft, colors, isWavy,
                now = System.currentTimeMillis() - (1_000 * age).toLong(),
            )
            val view = views.apply(context, AppWidgetHostView(context))
            layout(view, size)
            val stage = view.findViewById<View>(R.id.widget_stage)
            val picture = createBitmap(stage.width, stage.height)
            Canvas(picture).run {
                drawColor(context.getColor(colors.container))
                stage.draw(this)
            }
            fun columns(color: Int) = (0 until picture.width).filter { x ->
                (0 until picture.height).any { picture.getPixel(x, it) == context.getColor(color) }
            }
            val name = "$share, $secondsLeft s, after $age s"
            val dot = columns(colors.muted)
            val center = 20f + 160f * expected
            assertEquals(name, px(context, center).toFloat(), (dot.first() + dot.last()) / 2f, 5f)
            assertEquals(name, px(context, 9.8f).toFloat(), dot.size.toFloat(), 3f)
            val past = columns(colors.past)
            val rest = columns(colors.contentVariant)
            // Both are cut off at the end of the bar, but only by a graphics card.
            assertTrue(name, past.all { (it <= dot.last() || it >= px(context, 180f)) && it >= px(context, 18f) })
            assertTrue(name, rest.all { it >= dot.first() })
            if (expected > 0.1f) assertTrue(name, past.size > 0.8f * px(context, 160f * expected - 5f))
            if (expected < 0.9f) assertTrue(name, rest.count { it <= px(context, 180f) } > 0.8f * px(context, 160f * (1 - expected) - 5f))
        }
        check(0f, null, 0.0, 0f)
        check(0.6f, null, 0.0, 0.6f)
        check(1f, null, 0.0, 1f)
        check(0.6f, null, 0.0, 0.6f, isWavy = false)
        check(0.6f, 80.0, 0.0, 0.6f)
        check(0.6f, 80.0, 40.0, 0.8f)
        check(0.2f, 160.0, 100.0, 0.7f, isWavy = false)
        check(0.25f, 2_700.0, 240.0, 0.317f)
        // How much the hands lean depends on the second at which the test runs, so try all of a minute.
        for (age in 70..130 step 5) check(0.2f, 160.0, age.toDouble(), 0.2f + age / 200f)
    }

    /** On a picture nothing can hide the wave, so it has to end at the handle by itself. */
    @Test
    fun theSliderMovesByItself() {
        val size = SizeF(200f, 40f)
        val colors = WidgetPalette.COCOA.colors(ColorMode.DARK)
        fun check(share: Float, secondsLeft: Double?, age: Double, expected: Float) {
            val views = RemoteViews(context.packageName, R.layout.widget_stage)
            Stage(context, views, size).waveSlider(
                context, 20f, 20f, 160f, share, secondsLeft, colors,
                now = System.currentTimeMillis() - (1_000 * age).toLong(),
            )
            val view = views.apply(context, AppWidgetHostView(context))
            layout(view, size)
            val stage = view.findViewById<View>(R.id.widget_stage)
            val picture = createBitmap(stage.width, stage.height)
            Canvas(picture).run {
                drawColor(context.getColor(colors.container))
                stage.draw(this)
            }
            val highlight = context.getColor(colors.highlight)
            fun columns(rows: IntRange, isPart: (Int) -> Boolean) =
                (0 until picture.width).filter { x -> rows.any { isPart(picture.getPixel(x, it)) } }

            val name = "$share, $secondsLeft s, after $age s"
            // Only the handle is that high.
            val top = px(context, 13f)
            val handle = columns(top..top) { it == highlight }
            val center = (handle.first() + handle.last()) / 2f
            assertEquals(name, px(context, 20f + 160f * expected).toFloat(), center, 5f)
            val gap = px(context, 5f)
            val middle = picture.height / 2
            // Without the handle, which is a bit wider here than at its round end.
            val wave = columns(middle - gap..middle + gap) { it == highlight }.filter { abs(it - center) > gap / 2f }
            // It is cut off where the slider begins, but only by a graphics card.
            assertTrue(name, wave.all { it < center })
            if (expected > 0.1f) assertTrue(name, wave.size > 0.8f * px(context, 160f * expected - 7f))
            val rest = columns(middle..middle) { it != highlight && it != context.getColor(colors.container) }
                .filter { it > center + gap / 2 && it <= px(context, 180f) }
            if (expected < 0.9f) assertTrue(name, rest.size > 0.8f * px(context, 160f * (1 - expected) - 7f))
        }
        check(0f, null, 0.0, 0f)
        check(0.6f, null, 0.0, 0.6f)
        check(1f, null, 0.0, 1f)
        check(0.6f, 80.0, 0.0, 0.6f)
        check(0.6f, 80.0, 40.0, 0.8f)
        check(0.2f, 160.0, 100.0, 0.7f)
        check(0.25f, 2_700.0, 240.0, 0.317f)
        // How much the hands lean depends on the second at which the test runs, so try all of a minute.
        for (age in 70..130 step 5) check(0.2f, 160.0, age.toDouble(), 0.2f + age / 200f)
    }

    /** "2:05" and not "02:05", as in music apps. The zero is there, but outside of what can be seen. */
    @Test
    fun theAlbumPictureShowsBothTimesInOneLine() {
        val kind = WidgetKind.MUSIC_PHOTO
        fun time(isPlaying: Boolean, duration: Long): TextView {
            play(isPlaying, duration = duration)
            place(kind)
            layout(placed(), kind.defaultSize)
            return placed().findViewById(R.id.widget_part_time)
        }
        for (isPlaying in listOf(true, false)) {
            val short = time(isPlaying, 268_000)
            assertEquals("01:00 / 4:28", short.text.toString())
            val zero = short.paint.measureText("0")
            assertEquals(-zero, short.left.toFloat(), 1.5f)
            assertTrue(short.width >= short.paint.measureText("01:00 / 4:28"))
            val long = time(isPlaying, 754_000)
            assertEquals("01:00 / 12:34", long.text.toString())
            assertEquals(0, long.left)
        }
    }

    @Test
    fun theLongPictureSaysWhatIsPlaying() {
        play(isPlaying = true)
        place(WidgetKind.MUSIC_PHOTO)
        val root = placed().findViewById<View>(R.id.widget_root)
        assertEquals("Kesariya, Arijit Singh", root.contentDescription)
    }

    @Test
    fun theAlbumWaveShowsTheTrackButNoTime() {
        for (isPlaying in listOf(true, false)) {
            play(isPlaying)
            place(WidgetKind.MUSIC_WAVE)
            assertEquals(listOf("Kesariya"), visibleTexts(placed()).filter { it.isNotEmpty() })
            assertNotNull(placed().findViewById(R.id.widget_slider_handle))
        }
        shadowOf(context.getSystemService(MediaSessionManager::class.java)).clearControllers()
        updateWidgets(context, WidgetKind.MUSIC_WAVE)
        assertEquals(
            listOf(R.string.music_none, R.string.music_none_hint).map(context::getString),
            visibleTexts(placed()).filter { it.isNotEmpty() },
        )
        assertNull(placed().findViewById(R.id.widget_slider_handle))
    }

    @Test
    fun withoutMusicThereIsALandscapeInsteadOfTheCover() {
        val landscape = Music.landscape(context)
        fun hasLandscape(kind: WidgetKind): Boolean {
            place(kind)
            return placed().findViewById<ViewGroup>(R.id.widget_stage).children.filterIsInstance<ImageView>()
                .any { (it.drawable as? BitmapDrawable)?.bitmap?.sameAs(landscape) == true }
        }
        for (kind in listOf(WidgetKind.MUSIC_WAVE, WidgetKind.MUSIC_PHOTO)) {
            shadowOf(context.getSystemService(MediaSessionManager::class.java)).clearControllers()
            assertTrue("$kind", hasLandscape(kind))
            play(isPlaying = true)
            assertFalse("$kind", hasLandscape(kind))
        }
    }

    /** The launcher draws a widget again whenever it likes, for example after a restart. */
    @Test
    fun aPausedTimeStaysWhereItIs() {
        for (kind in listOf(WidgetKind.MUSIC_CARD, WidgetKind.MUSIC_PHOTO)) {
            for (isPlaying in listOf(false, true)) {
                play(isPlaying)
                val views = render(context, kind, kind.defaultConfig, kind.defaultSize)
                SystemClock.setCurrentTimeMillis(SystemClock.uptimeMillis() + 20_000)
                val texts = visibleTexts(views.apply(context, FrameLayout(context)))
                val expected = if (isPlaying) "01:20" else "01:00"
                assertTrue("$kind $texts", texts.any { it.startsWith(expected) })
            }
        }
    }

    @Test
    fun aTapOnTheBarJumpsToThatPlaceAndOpensTheSlider() {
        for (kind in listOf(WidgetKind.MUSIC_CARD, WidgetKind.MUSIC_PHOTO, WidgetKind.MUSIC_WAVE)) {
            play(isPlaying = true, canSeek = false)
            place(kind)
            assertNull(placed().findViewById(SEEK_IDS.first()))
            play(isPlaying = true, canSeek = true)
            updateWidgets(context, kind)
            layout(placed(), kind.defaultSize)
            val places = SEEK_IDS.map { placed().findViewById<View>(it) }
            assertEquals(20, places.map { it.left }.toSet().size)
            assertTrue(places.all { it.hasOnClickListeners() && it.height >= px(context, 18f) })
            // The buttons stay free.
            val seek = places.first().parent as View
            val play = placed().findViewById<View>(R.id.widget_music_play_area)
            assertTrue("$kind", seek.bottom <= play.top || seek.top >= play.bottom)
            for ((place, jump) in listOf(10 to 268_000L * 21 / 40, 0 to 0L)) {
                tap(SEEK_IDS[place])
                assertEquals("$kind", jump, lastSeek)
                assertFalse(openSlider(shadowOf(context).nextStartedActivity).isFinishing)
            }
        }
    }

    /** Opens the slider for a widget at 60, 400 on the screen, and returns the copy of the widget in it. */
    private fun grab(kind: WidgetKind, place: Int): SeekLayout {
        place(kind)
        layout(placed(), kind.defaultSize)
        val part = placed().findViewById<View>(SEEK_IDS[place])
        val bounds = Rect(0, 0, part.width, part.height)
        (placed() as ViewGroup).offsetDescendantRectToMyCoords(part, bounds)
        tap(SEEK_IDS[place])
        val intent = shadowOf(context).nextStartedActivity
        intent.sourceBounds = bounds.apply { offset(60, 400) }
        val content = openSlider(intent).findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as SeekLayout
        shadowOf(Looper.getMainLooper()).idle()
        return content
    }

    private fun View.onScreen() = IntArray(2).also(::getLocationOnScreen).toList()

    private fun View.touch(action: Int, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(now, now, action, x, y, 0)
        dispatchTouchEvent(event)
        event.recycle()
    }

    private fun pass(milliseconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(milliseconds))

    private val barKinds = listOf(WidgetKind.MUSIC_CARD, WidgetKind.MUSIC_PHOTO, WidgetKind.MUSIC_WAVE)

    /** Nobody should see that there is something in front of the widget. */
    @Test
    fun theGrabbedWidgetIsExactlyInFrontOfTheOther() {
        play(isPlaying = false, canSeek = true)
        for (kind in barKinds) for (place in listOf(0, 4, 13, 19)) {
            val slider = grab(kind, place)
            val copy = slider.getChildAt(0)
            assertEquals("$kind $place", listOf(60, 400), copy.onScreen())
            assertEquals(px(context, kind.defaultSize.width), copy.width)
            assertEquals(px(context, kind.defaultSize.height), copy.height)
            // Its buttons do the same.
            val before = shadowOf(audio).dispatchedMediaKeyEvents.size
            copy.findViewById<View>(R.id.widget_music_play_area).performClick()
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(before + 2, shadowOf(audio).dispatchedMediaKeyEvents.size)
        }
    }

    @Test
    fun aFingerDragsTheBarAndMakesItStraight() {
        for (kind in barKinds) {
            play(isPlaying = false, canSeek = true)
            lastSeek = null
            // The track is at 60 of 268 seconds.
            val slider = grab(kind, 4)
            val bar = slider.getChildAt(1) as SeekLayout.BarView
            val texts = visibleTexts(slider)
            val line = slider.findViewById<View>(SEEK_IDS[0]).parent as View
            val start = 60f / 268
            assertEquals("$kind", start, bar.share, 0.002f)
            assertEquals(0f, bar.grip)
            // Not exactly on the handle.
            val x = line.onScreen()[0] + start * line.width + 9
            val y = line.onScreen()[1] + line.height / 2f
            slider.touch(MotionEvent.ACTION_DOWN, x, y)
            pass(400)
            assertEquals(1f, bar.grip)
            assertEquals("the handle stays", start, bar.share, 0.002f)
            for (step in 1..10) slider.touch(MotionEvent.ACTION_MOVE, x + 0.05f * step * line.width, y)
            assertEquals(start + 0.5f, bar.share, 0.002f)
            // The time tells where it would go, but the music only jumps once.
            val time = when (kind) {
                WidgetKind.MUSIC_CARD -> "03:14"
                WidgetKind.MUSIC_PHOTO -> "03:14 / 4:28"
                else -> "3:14 / 4:28"
            }
            assertTrue("$kind ${visibleTexts(slider)}", time in visibleTexts(slider))
            assertNull(lastSeek)
            // It doesn't go away under the finger.
            pass(20_000)
            assertEquals(1f, slider.alpha)
            slider.touch(MotionEvent.ACTION_UP, x + 0.5f * line.width, y)
            assertEquals(194_000f, lastSeek!!.toFloat(), 600f)
            pass(700)
            assertEquals("a wave again", 0f, bar.grip)
            assertEquals(start + 0.5f, bar.share, 0.003f)
            if (kind == WidgetKind.MUSIC_WAVE) assertEquals(texts, visibleTexts(slider))
            else assertTrue("$kind ${visibleTexts(slider)}", time in visibleTexts(slider))
        }
    }

    @Test
    fun theHandleComesToAFingerFarAway() {
        play(isPlaying = false, canSeek = true)
        val slider = grab(WidgetKind.MUSIC_WAVE, 4)
        val bar = slider.getChildAt(1) as SeekLayout.BarView
        val line = slider.findViewById<View>(SEEK_IDS[0]).parent as View
        fun x(share: Float) = line.onScreen()[0] + share * line.width
        val y = line.onScreen()[1] + line.height / 2f
        slider.touch(MotionEvent.ACTION_DOWN, x(0.8f), y)
        assertTrue(bar.share < 0.5f)
        pass(300)
        assertEquals(0.8f, bar.share, 0.003f)
        slider.touch(MotionEvent.ACTION_UP, x(0.8f), y)
        assertEquals(0.8f * 268_000, lastSeek!!.toFloat(), 900f)
        // Too short for the handle to get there.
        slider.touch(MotionEvent.ACTION_DOWN, x(0.1f), y)
        slider.touch(MotionEvent.ACTION_UP, x(0.1f), y)
        assertEquals(0.1f * 268_000, lastSeek!!.toFloat(), 900f)
        pass(400)
        assertEquals(0.1f, bar.share, 0.003f)
        // Only a tap on the handle.
        lastSeek = null
        slider.touch(MotionEvent.ACTION_DOWN, x(0.1f) + 3, y)
        slider.touch(MotionEvent.ACTION_UP, x(0.1f) + 4, y)
        assertNull(lastSeek)
    }

    @Test
    fun theHandleGlidesToThePlaceOfTheTap() {
        play(isPlaying = false, canSeek = true)
        // Otherwise an animation is over at once here.
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(10))
        val bar = grab(WidgetKind.MUSIC_WAVE, 13).getChildAt(1) as SeekLayout.BarView
        val places = mutableListOf(bar.share)
        for (i in 0 until 60) {
            pass(10)
            places += bar.share
        }
        assertEquals("$places", 60f / 268, places.first(), 0.003f)
        assertEquals("$places", 13.5f / 20, places.last(), 0.003f)
        assertEquals("only forwards", places.sorted(), places)
        assertTrue("$places", places.distinct().size > 10)
    }

    /** What is still there when the window goes would move away with it. */
    @Test
    fun theGrabbedWidgetIsGoneBeforeItsWindow() {
        play(isPlaying = true, canSeek = true)
        fun check(isLate: Boolean = false, leave: (SeekLayout) -> Unit) {
            val slider = grab(WidgetKind.MUSIC_WAVE, 4)
            val activity = sliders.last().get()
            assertEquals(1f, slider.alpha)
            leave(slider)
            assertEquals(0f, slider.alpha)
            if (!isLate) assertFalse(activity.isFinishing)
            pass(100)
            assertTrue(activity.isFinishing)
        }
        check { it.touch(MotionEvent.ACTION_DOWN, 5f, 5f) }
        check { sliders.last().get().onBackPressedDispatcher.onBackPressed() }
        // By itself. The last step can already be too long to see it.
        check(isLate = true) { slider ->
            pass(2_300)
            assertEquals(1f, slider.alpha)
            for (i in 0 until 40) if (slider.alpha == 1f) pass(10)
        }
    }

    /** Except for the wave while a finger holds it. */
    @Test
    fun theGrabbedBarLooksLikeTheOneOfTheWidget() {
        val size = SizeF(200f, 40f)
        val colors = WidgetPalette.COCOA.colors(ColorMode.DARK)
        for (kind in barKinds) for (share in listOf(0f, 0.3f, 0.62f, 1f)) {
            val views = RemoteViews(context.packageName, R.layout.widget_stage)
            Stage(context, views, size).run {
                when (kind) {
                    WidgetKind.MUSIC_WAVE -> waveSlider(context, 20f, 20f, 160f, share, null, colors)
                    WidgetKind.MUSIC_PHOTO -> waveBar(context, 20f, 20f, 160f, share, null, colors)
                    else -> progressBar(
                        context, Box(20f, 17f, 160f, 6f), share, null, colors.highlight, colors.contentVariant,
                    )
                }
            }
            val view = views.apply(context, AppWidgetHostView(context))
            layout(view, size)
            val stage = view.findViewById<View>(R.id.widget_stage)
            fun picture(draw: (Canvas) -> Unit) = createBitmap(stage.width, stage.height).also {
                Canvas(it).run {
                    drawColor(context.getColor(colors.container))
                    draw(this)
                }
            }
            val widget = picture { stage.draw(it) }
            val painter = BarPainter(
                context, kind, colors, px(context, 160f).toFloat(), px(context, 6f).toFloat(),
            )
            fun grabbed(grip: Float) = picture {
                it.translate(px(context, 20f).toFloat(), px(context, 20f).toFloat())
                painter.draw(it, share, grip)
            }
            // A bitmap doesn't cut off the parts of the widget at both ends, see above.
            val columns = px(context, 22f)..px(context, 178f)
            fun count(isPart: (Int, Int) -> Boolean) =
                columns.sumOf { x -> (0 until stage.height).count { y -> isPart(x, y) } }
            val loose = grabbed(0f)
            val different = count { x, y ->
                val (a, b) = widget.getPixel(x, y) to loose.getPixel(x, y)
                listOf(16, 8, 0).any { abs((a shr it and 0xFF) - (b shr it and 0xFF)) > 48 }
            }
            val container = context.getColor(colors.container)
            val drawn = count { x, y -> widget.getPixel(x, y) != container }
            assertTrue("$kind $share: $different of $drawn", drawn > 500 && different < 0.08f * drawn)

            val held = grabbed(1f)
            val handle = px(context, 20f + 160f * share)
            val far = columns.filter { abs(it - handle) > px(context, 10f) }
            for (x in far) {
                val rows = (0 until stage.height).filter { held.getPixel(x, it) != container }
                assertTrue("$kind $share at $x: $rows", rows.isEmpty() || rows.last() - rows.first() < px(context, 6.5f))
            }
        }
    }

    private fun openSlider(intent: Intent): SeekActivity =
        Robolectric.buildActivity(SeekActivity::class.java, intent).also { sliders += it }.setup().get()

    @Test
    fun aTapOnTheHandleDoesNotJump() {
        play(isPlaying = false, canSeek = true)
        place(WidgetKind.MUSIC_PHOTO)
        // The track is at 60 of 268 seconds, which is in the fifth of twenty parts.
        for (place in 3..5) {
            tap(SEEK_IDS[place])
            assertFalse(openSlider(shadowOf(context).nextStartedActivity).isFinishing)
            assertNull(lastSeek)
        }
    }

    @Test
    fun withoutATrackThereIsNoSlider() {
        play(isPlaying = true, canSeek = true)
        place(WidgetKind.MUSIC_PHOTO)
        tap(SEEK_IDS[10])
        val intent = shadowOf(context).nextStartedActivity
        shadowOf(context.getSystemService(MediaSessionManager::class.java)).clearControllers()
        assertTrue(openSlider(intent).isFinishing)
        tap(SEEK_IDS[10])
        assertNull(shadowOf(context).nextStartedActivity)
    }

    @Test
    fun aRadioStationHasNoBar() {
        play(isPlaying = true, duration = 0)
        for (kind in listOf(WidgetKind.MUSIC_CARD, WidgetKind.MUSIC_PHOTO, WidgetKind.MUSIC_WAVE)) {
            place(kind)
            assertNull("$kind", placed().findViewById(R.id.widget_progress_track))
            assertNull("$kind", placed().findViewById(R.id.widget_wave_dot))
            // The slider without its handle is only a wave.
            for (id in listOf(R.id.widget_slider_handle, R.id.widget_slider_handle_clock)) {
                assertTrue("$kind", placed().findViewById<View>(id)?.isVisible != true)
            }
            assertEquals("$kind", kind != WidgetKind.MUSIC_WAVE, visibleTexts(placed()).contains("01:00"))
        }
    }

    @Test
    fun aPodcastIsFasterThanTheClock() {
        val track = Track("a", "b", null, true, 100_000, 10_000, readAt = 50_000, speed = 1.5f)
        assertEquals(25_000, track.positionAt(60_000))
        assertEquals(100_000, track.positionAt(900_000))
        val later = Track("a", "b", null, true, 100_000, 25_000, readAt = 60_000, speed = 1.5f)
        assertTrue(later.differsFrom(track))
    }

    @Test
    fun onlyRealChangesOfATrackRedrawTheWidgets() {
        fun track(position: Long, readAt: Long, isPlaying: Boolean = true, title: String = "a") =
            Track(title, "b", null, isPlaying, 100_000, position, readAt)
        val first = track(position = 1_000, readAt = 50_000)
        assertTrue(first.differsFrom(null))
        assertFalse(track(position = 11_000, readAt = 60_000).differsFrom(first))
        assertTrue(track(position = 41_000, readAt = 60_000).differsFrom(first))
        assertTrue(track(position = 11_000, readAt = 60_000, isPlaying = false).differsFrom(first))
        assertTrue(track(position = 11_000, readAt = 60_000, title = "c").differsFrom(first))
        val paused = track(position = 11_000, readAt = 60_000, isPlaying = false)
        assertFalse(track(position = 11_000, readAt = 90_000, isPlaying = false).differsFrom(paused))
    }

    /** The app promises not to read notifications. */
    @Test
    fun theListenerAsksForNoNotifications() {
        val service = context.packageManager.getServiceInfo(
            Music.listener(context), PackageManager.GET_META_DATA,
        )
        assertEquals("android.permission.BIND_NOTIFICATION_LISTENER_SERVICE", service.permission)
        val filtered = service.metaData.getString("android.service.notification.disabled_filter_types")!!
        assertEquals(setOf("conversations", "alerting", "ongoing", "silent"), filtered.split('|').toSet())
    }

    @Test
    fun theSoundModeCanBeChanged() {
        for (kind in listOf(WidgetKind.SOUND_MODES, WidgetKind.SOUND_SWITCH)) {
            audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
            place(kind)
            tap(R.id.widget_tap2)
            assertEquals(AudioManager.RINGER_MODE_VIBRATE, audio.ringerMode)
            tap(R.id.widget_tap3)
            assertEquals(AudioManager.RINGER_MODE_NORMAL, audio.ringerMode)
        }
    }

    @Test
    fun silentNeedsAnAccessThatTheEditorExplains() {
        val notifications = context.getSystemService(NotificationManager::class.java)
        shadowOf(notifications).setNotificationPolicyAccessGranted(false)
        place(WidgetKind.SOUND_MODES)
        tap(R.id.widget_tap1)
        assertEquals(AudioManager.RINGER_MODE_NORMAL, audio.ringerMode)
        assertEquals(
            ComponentName(context, WidgetConfigActivity::class.java), shadowOf(context).nextStartedActivity.component,
        )
        shadowOf(notifications).setNotificationPolicyAccessGranted(true)
        updateWidgets(context, WidgetKind.SOUND_MODES)
        tap(R.id.widget_tap1)
        assertEquals(AudioManager.RINGER_MODE_SILENT, audio.ringerMode)
    }

    @Test
    fun theVolumeCanBeChanged() {
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, 5, 0)
        place(WidgetKind.VOLUME)
        val before = Volume.percent(context)
        tap(R.id.widget_tap1)
        assertTrue(Volume.percent(context) > before)
        assertTrue(visibleTexts(placed()).contains("${Volume.percent(context)}%"))
        tap(R.id.widget_tap2)
        assertEquals(before, Volume.percent(context))
    }

    /** Robolectric can't make up devices for the older version. */
    @Test
    @Config(sdk = [37])
    fun connectedEarbudsAreShownWithoutAPermission() {
        assertNull(Earbuds.read(context))
        place(WidgetKind.EARBUDS)
        assertTrue(visibleTexts(placed()).contains("Not connected"))
        shadowOf(audio).setOutputDevices(
            listOf(AudioDeviceInfoBuilder.newBuilder().setType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP).build()),
        )
        val buds = Earbuds.read(context)
        assertNotNull(buds)
        assertNull(buds!!.percent)
        updateWidgets(context, WidgetKind.EARBUDS)
        assertTrue(visibleTexts(placed()).contains("Connected"))
    }

    /** Bluetooth has a process of its own, and Android only gives its messages to exported receivers. */
    @Test
    fun theMessagesOfBluetoothArrive() {
        for (action in BluetoothReceiver.ACTIONS) {
            val receivers = context.packageManager.queryBroadcastReceivers(Intent(action), 0)
            assertEquals(action, listOf(BluetoothReceiver::class.java.name), receivers.map { it.activityInfo.name })
            assertTrue(action, receivers.single().activityInfo.exported)
        }
    }

    @Test
    fun squareWidgetsStaySquareInAHighCell() {
        for (kind in WidgetKind.entries.filter { it.isSquare }) {
            fun shape(size: SizeF): View {
                val view = render(context, kind, kind.previewConfig, size).apply(context, AppWidgetHostView(context))
                layout(view, size)
                return view.findViewById(R.id.widget_shape)
            }
            // A cell of two by two on the phone this was made for.
            val card = shape(SizeF(191f, 237f))
            assertEquals("$kind", card.width, card.height)
            assertEquals(px(context, 191f), card.width)
            assertEquals(px(context, 23f), card.top)
            assertEquals(px(context, 400f), shape(SizeF(191f, 400f)).height)
        }
    }

    @Test
    fun theDiceIsRolledByATap() {
        place(WidgetKind.DICE)
        val values = (1..60).map {
            tap(R.id.widget_root)
            (WidgetConfigStore(context).load(WidgetKind.DICE, 7).content as WidgetContent.Dice).value
        }
        assertTrue(values.all { it in 1..6 })
        assertTrue("$values", values.toSet().size > 2)
        val stored = WidgetConfig.fromJson(WidgetKind.DICE, """{"content":{"count":99}}""")
        assertEquals(WidgetContent.Dice(6), stored.content)
    }

    @Test
    fun theDaysAreRight() {
        val kind = WidgetKind.THREE_DAYS
        val config = kind.defaultConfig
        fun texts(day: LocalDate) = visibleTexts(
            render(context, kind, config, kind.defaultSize).apply {
                bindThreeDays(context, config.palette.colors(config.mode), kind.defaultSize, day)
            }.apply(context, AppWidgetHostView(context)),
        )
        assertEquals(
            listOf("2027", "January", "Thu", "31", "Fri", "1", "Sat", "2"), texts(LocalDate.of(2027, 1, 1)),
        )
    }

    /** As in a launcher, which doesn't load the resources of the app in the same way. */
    @Test
    fun noTextIsCutOffAndEveryButtonHasAName() {
        val launcher = context.createPackageContext(context.packageName, Context.CONTEXT_RESTRICTED)
        for (kind in kinds) for (scale in listOf(0.8f, 1f, 1.5f)) {
            val size = SizeF(scale * kind.defaultSize.width, scale * kind.defaultSize.height)
            val view = render(context, kind, kind.previewConfig, size).apply(launcher, AppWidgetHostView(launcher))
            view.all().filterIsInstance<TextClock>().forEach { it.refreshTime() }
            fun exactly(dp: Float) = View.MeasureSpec.makeMeasureSpec(px(context, dp), View.MeasureSpec.EXACTLY)
            view.measure(exactly(size.width), exactly(size.height))
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
            for (text in view.all().filterIsInstance<TextView>()) {
                if (text.text.isEmpty()) continue
                val label = "$kind $scale \"${text.text}\""
                val layout = text.layout
                assertEquals(label, 0, layout.getEllipsisCount(layout.lineCount - 1))
                assertTrue(label, layout.getLineWidth(0) <= text.width + 1)
                assertTrue("$label is high", layout.height <= text.height + 2)
            }
            for (id in TAPS.map { view.findViewById<View>(it) }.filter { it.visibility == View.VISIBLE }) {
                assertTrue("$kind", !id.contentDescription.isNullOrEmpty())
                assertTrue("$kind", id.width >= px(context, 24f) && id.height >= px(context, 24f))
                assertTrue("$kind", id.left >= -4 && id.right <= view.width + 4)
            }
        }
    }

    private fun View.all(): List<View> =
        listOf(this) + if (this is ViewGroup) (0 until childCount).flatMap { getChildAt(it).all() } else emptyList()
}
