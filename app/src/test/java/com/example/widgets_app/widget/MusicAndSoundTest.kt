package com.example.widgets_app.widget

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
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.util.SizeF
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextClock
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.widgets_app.R
import com.example.widgets_app.ui.WidgetConfigActivity
import java.time.LocalDate
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.AudioDeviceInfoBuilder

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
    fun reset() = Locale.setDefault(defaultLocale)

    private fun place(kind: WidgetKind) {
        val info = AppWidgetProviderInfo().also { it.provider = kind.component(context) }
        shadowOf(manager).addBoundWidget(7, info)
        updateWidget(context, manager, kind, 7)
    }

    private fun placed(): View = shadowOf(manager).getViewFor(7)

    private fun tap(id: Int) {
        placed().findViewById<View>(id).performClick()
        shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    private fun play(isPlaying: Boolean) {
        shadowOf(context.getSystemService(NotificationManager::class.java))
            .setNotificationListenerAccessGranted(Music.listener(context), true)
        val controller = MediaController(context, MediaSession(context, "test").sessionToken)
        shadowOf(controller).run {
            setMetadata(
                MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, "Kesariya")
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, "Arijit Singh")
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, 268_000)
                    .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, Bitmap.createBitmap(600, 400, Bitmap.Config.ARGB_8888))
                    .build(),
            )
            setPlaybackState(
                PlaybackState.Builder().setState(
                    if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    60_000, 1f, SystemClock.elapsedRealtime(),
                ).build(),
            )
        }
        shadowOf(context.getSystemService(MediaSessionManager::class.java)).addController(controller)
    }

    @Test
    fun theMusicButtonsWorkWithoutAnyAccess() {
        for (kind in Music.KINDS) {
            place(kind)
            assertNull(Music.read(context))
            val codes = if (kind == WidgetKind.MUSIC_DISC) listOf(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_NEXT)
            else MusicKey.entries.map { it.code }
            for ((id, code) in TAPS.zip(codes)) {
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
        place(WidgetKind.MUSIC_CARD)
        val texts = visibleTexts(placed())
        assertTrue("$texts", texts.containsAll(listOf("Kesariya", "Arijit Singh")))
        assertTrue("$texts", texts.any { it.endsWith("/ 04:28") })
        assertEquals("Pause", placed().findViewById<View>(R.id.widget_tap2).contentDescription)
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
            tap(android.R.id.background)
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
