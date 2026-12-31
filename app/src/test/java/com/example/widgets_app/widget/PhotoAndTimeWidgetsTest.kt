package com.example.widgets_app.widget

import android.app.Application
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.SystemClock
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.createBitmap
import androidx.core.view.children
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.widgets_app.R
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** Photo album, photo clock, stopwatch and weather graph. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31, 37], qualifiers = "w400dp-h800dp-xhdpi")
class PhotoAndTimeWidgetsTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val manager = AppWidgetManager.getInstance(context)
    private val store = WidgetConfigStore(context)
    private val defaultLocale = Locale.getDefault()

    @Before
    fun useOneLanguage() = Locale.setDefault(Locale.US)

    @After
    fun reset() = Locale.setDefault(defaultLocale)

    private fun View.layOut(size: SizeF): View {
        val width = px(context, size.width)
        val height = px(context, size.height)
        measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        layout(0, 0, width, height)
        return this
    }

    private fun view(kind: WidgetKind, config: WidgetConfig, size: SizeF = kind.defaultSize): View =
        render(context, kind, config, size).apply(context, AppWidgetHostView(context)).layOut(size)

    private fun place(appWidgetId: Int, kind: WidgetKind, content: WidgetContent) {
        shadowOf(manager).addBoundWidget(
            appWidgetId, AppWidgetProviderInfo().also { it.provider = kind.component(context) },
        )
        store.save(appWidgetId, kind.defaultConfig.copy(content = content))
        updateWidget(context, manager, kind, appWidgetId)
    }

    private fun tap(id: Int) {
        assertTrue(shadowOf(manager).getViewFor(1).findViewById<View>(id).performClick())
        ShadowLooper.idleMainLooper()
    }

    private fun picture(color: Int): String {
        val file = File.createTempFile("picture", ".png", context.cacheDir)
        file.outputStream().use {
            createBitmap(400, 300).apply { eraseColor(color) }.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        return PhotoStore.add(context, Uri.fromFile(file))
    }

    // Album

    @Test
    fun anAlbumGoesOnWithTimeAndWithTaps() {
        val album = WidgetContent.Album(listOf("a", "b", "c"), AlbumInterval.QUARTER)
        val start = Instant.parse("2026-12-24T00:00:00Z")
        fun WidgetContent.Album.after(minutes: Long, zone: ZoneId = ZoneOffset.UTC) =
            photos.indexOf(photoAt(start.plusSeconds(60 * minutes), zone))
        val first = album.after(0)
        assertEquals(first, album.after(14))
        assertEquals((first + 1) % 3, album.after(15))
        assertEquals((first + 1) % 3, album.copy(taps = 1).after(0))
        assertEquals(first, album.after(45))

        val hourly = album.copy(interval = AlbumInterval.HOUR)
        assertEquals(hourly.after(0), hourly.after(59))
        assertEquals((hourly.after(0) + 1) % 3, hourly.after(60))

        // A new day starts at midnight where the phone is.
        val daily = album.copy(interval = AlbumInterval.DAY)
        val india = ZoneId.of("Asia/Kolkata")
        assertEquals(daily.after(0, india), daily.after(18 * 60 + 29, india))
        assertEquals((daily.after(0, india) + 1) % 3, daily.after(18 * 60 + 30, india))

        val onTap = album.copy(interval = AlbumInterval.TAP)
        assertEquals(0, onTap.after(100_000))
        assertNull(WidgetContent.Album().photoAt(start))
    }

    @Test
    fun aTapShowsTheNextPhoto() {
        val photos = listOf(picture(Color.RED), picture(Color.GREEN))
        place(1, WidgetKind.ALBUM, WidgetContent.Album(photos, AlbumInterval.TAP))
        fun shown(): Int {
            val view = shadowOf(manager).getViewFor(1).layOut(SizeF(200f, 160f))
            return createBitmap(view.width, view.height)
                .also { view.draw(Canvas(it)) }.getPixel(view.width / 2, view.height / 2)
        }
        assertTrue(Color.red(shown()) > 200)
        tap(R.id.widget_root)
        assertTrue(Color.green(shown()) > 200)
        tap(R.id.widget_root)
        assertTrue(Color.red(shown()) > 200)
        assertEquals(0, (store.load(WidgetKind.ALBUM, 1).content as WidgetContent.Album).taps)
    }

    @Test
    fun removingAnAlbumDeletesItsPhotosUnlessTheyAreUsed() {
        val (a, b, c) = listOf(picture(1), picture(2), picture(3))
        store.save(1, WidgetConfig(content = WidgetContent.Album(listOf(a, b))))
        store.save(2, WidgetConfig(content = WidgetContent.PhotoClock(b)))
        store.save(3, WidgetConfig(content = WidgetContent.Photo(c)))
        assertEquals(setOf(a, b, c), store.photos())
        fun files() = File(context.filesDir, "photos").list().orEmpty().toSet()
        AlbumWidgetProvider().onDeleted(context, intArrayOf(1))
        assertEquals(setOf(b, c), files())
        PhotoClockWidgetProvider().onDeleted(context, intArrayOf(2))
        assertEquals(setOf(c), files())
    }

    // Photo clock

    @Test
    fun theTimeCanBeReadOnAWhitePhoto() {
        val white = picture(Color.WHITE)
        for (shape in listOf(WidgetShape.ROUNDED_RECTANGLE, WidgetShape.CIRCLE)) {
            val config = WidgetKind.PHOTO_CLOCK.defaultConfig
                .copy(shape = shape, content = WidgetContent.PhotoClock(white))
            val view = view(WidgetKind.PHOTO_CLOCK, config, SizeF(200f, 200f))
            val time = view.findViewById<View>(R.id.widget_photo_time)
            val texts = view.findViewById<View>(R.id.widget_photo_texts)
            val middle = time.top + time.height / 2
            texts.visibility = View.INVISIBLE
            val bitmap = createBitmap(view.width, view.height).also { view.draw(Canvas(it)) }
            val brightness = Color.red(bitmap.getPixel(time.left + time.width / 2, middle))
            assertTrue("$shape: $brightness", brightness in 60..135)
            // The photo itself stays bright above the text.
            if (shape == WidgetShape.ROUNDED_RECTANGLE) {
                assertTrue(Color.red(bitmap.getPixel(view.width / 2, view.height / 10)) > 215)
            }
        }
        val dark = createBitmap(10, 10).apply { eraseColor(Color.BLACK) }
        assertEquals(0.15f, photoDim(dark, 0f, 1f), 0f)
    }

    @Test
    fun theTextsOfThePhotoClockFit() {
        for (shape in listOf(WidgetShape.ROUNDED_RECTANGLE, WidgetShape.COOKIE_9)) {
            val sizes = listOf(SizeF(110f, 110f), SizeF(320f, 70f), SizeF(90f, 300f), SizeF(360f, 400f))
            for (size in sizes) for (radius in listOf(0, 96)) {
                val config = WidgetKind.PHOTO_CLOCK.previewConfig.copy(shape = shape, cornerRadiusDp = radius)
                val view = view(WidgetKind.PHOTO_CLOCK, config, size)
                val texts = view.findViewById<ViewGroup>(R.id.widget_photo_texts)
                for (index in 0 until texts.childCount) {
                    val text = texts.getChildAt(index) as TextView
                    if (text.visibility != View.VISIBLE) continue
                    val label = "$shape $size $radius ${text.text}"
                    assertTrue(label, text.layout.getLineWidth(0) <= text.width + 1)
                    assertTrue(label, text.top >= 0 && text.bottom <= texts.height)
                }
            }
        }
    }

    // Stopwatch

    private val start = StopwatchMoment(wall = 1_000_000, uptime = 50_000, boot = 7)

    @Test
    fun theStopwatchAddsUpItsRuns() {
        val running = WidgetContent.Stopwatch().toggled(start)
        assertEquals(0, running.elapsedAt(start))
        val later = StopwatchMoment(1_010_000, 60_000, 7)
        assertEquals(10_000, running.elapsedAt(later))
        val paused = running.toggled(later)
        assertNull(paused.start)
        val muchLater = StopwatchMoment(9_000_000, 9_000_000, 7)
        assertEquals(10_000, paused.elapsedAt(muchLater))
        val again = paused.toggled(muchLater)
        assertEquals(15_000, again.elapsedAt(StopwatchMoment(0, 9_005_000, 7)))
    }

    @Test
    fun theStopwatchSurvivesARestartAndAChangedClock() {
        val running = WidgetContent.Stopwatch(elapsed = 1_000, start = start)
        // The clock was set back an hour, which doesn't matter.
        assertEquals(6_000, running.elapsedAt(StopwatchMoment(-2_600_000, 55_000, 7)))
        // After a restart only the time of the day is left to compare.
        assertEquals(121_000, running.elapsedAt(StopwatchMoment(1_120_000, 3_000, 8)))
        assertEquals(1_000, running.elapsedAt(StopwatchMoment(900_000, 3_000, 8)))
    }

    @Test
    fun theButtonsStartPauseAndResetTheStopwatch() {
        place(1, WidgetKind.STOPWATCH, WidgetContent.Stopwatch())
        fun content() = store.load(WidgetKind.STOPWATCH, 1).content as WidgetContent.Stopwatch
        fun find(id: Int) = shadowOf(manager).getViewFor(1).findViewById<View>(id)
        assertEquals(View.GONE, find(R.id.widget_stopwatch_reset).visibility)
        assertEquals("Start", find(R.id.widget_stopwatch_toggle).contentDescription)

        tap(R.id.widget_stopwatch_toggle)
        assertEquals("Pause", find(R.id.widget_stopwatch_toggle).contentDescription)
        assertEquals(View.VISIBLE, find(R.id.widget_stopwatch_running).visibility)
        SystemClock.setCurrentTimeMillis(SystemClock.uptimeMillis() + 65_000)
        tap(R.id.widget_stopwatch_toggle)
        assertTrue("${content()}", content().elapsed in 65_000..66_000)
        val paused = find(R.id.widget_stopwatch_paused) as TextView
        assertEquals(View.VISIBLE, paused.visibility)
        assertEquals("01:05", paused.text.toString())
        assertEquals("Continue", find(R.id.widget_stopwatch_toggle).contentDescription)

        tap(R.id.widget_stopwatch_reset)
        assertEquals(WidgetContent.Stopwatch(), content())
    }

    /** The hours appear while only the launcher is running, so it has to fit by itself. */
    @Test
    fun theTimeStillFitsWhenTheHoursAppear() {
        for (shape in listOf(WidgetShape.COOKIE_12, WidgetShape.ROUNDED_RECTANGLE)) {
            for (size in listOf(SizeF(110f, 110f), SizeF(160f, 160f), SizeF(320f, 80f), SizeF(360f, 360f))) {
                val content = WidgetContent.Stopwatch(0, StopwatchMoment.now(context))
                val config = WidgetKind.STOPWATCH.defaultConfig.copy(shape = shape, content = content)
                val view = view(WidgetKind.STOPWATCH, config, size)
                val time = view.findViewById<Chronometer>(R.id.widget_stopwatch_running)
                assertEquals("00:00", time.text.toString())
                val before = time.textSize
                time.base = SystemClock.elapsedRealtime() - 45_296_000
                view.layOut(size)
                val label = "$shape $size"
                assertEquals(label, "12:34:56", time.text.toString())
                assertTrue(label, time.textSize < before)
                assertEquals(label, 1, time.layout.lineCount)
                assertTrue(label, time.layout.getLineWidth(0) <= time.width)
                assertTrue(label, time.layout.height <= time.height)
                time.stop()
            }
        }
    }

    @Test
    fun theStopwatchFitsIntoItsWidget() {
        for (shape in listOf(WidgetShape.COOKIE_12, WidgetShape.ROUNDED_RECTANGLE)) {
            for (size in listOf(SizeF(90f, 90f), SizeF(320f, 80f), SizeF(160f, 90f), SizeF(100f, 300f))) {
                val config = WidgetKind.STOPWATCH.previewConfig.copy(shape = shape)
                val view = view(WidgetKind.STOPWATCH, config, size) as ViewGroup
                val content = view.children.single { it is LinearLayout } as ViewGroup
                val parts = (0 until content.childCount).map(content::getChildAt)
                    .filter { it.visibility == View.VISIBLE }
                assertTrue("$shape $size", parts.first().left >= 0 && parts.last().right <= view.width)
                assertTrue("$shape $size", parts.all { it.top >= 0 && it.bottom <= view.height })
            }
        }
    }

    // Weather graph

    @Test
    fun theGraphReachesAboutADay() {
        fun columns(width: Float, hours: Int) = GraphColumns.of(width, 1f, hours)?.run { count to step }
        assertEquals(8 to 3, columns(310f, 48))
        assertEquals(6 to 4, columns(230f, 48))
        assertEquals(4 to 6, columns(120f, 48))
        // What is left of an old forecast.
        assertEquals(3 to 3, columns(310f, 9))
        assertEquals(2 to 3, columns(310f, 4))
        assertNull(columns(310f, 3))
        assertNull(columns(310f, 0))
    }

    @Test
    fun theLinePassesTheMiddleOfEachColumn() {
        val temperatures = List(48) { it.toDouble() }
        val points = graphPoints(temperatures, GraphColumns(8, 3))
        assertEquals(1f / 16, points.first().x, 0.001f)
        assertEquals(3f / 16, points[3].x, 0.001f)
        assertEquals(1f, points.last().x, 0.02f)
        assertEquals(0f, points.first().y, 0.001f)
        assertEquals(1f, points.last().y, 0.001f)
        // A calm day is a line in the middle, and not a dramatic one.
        val calm = graphPoints(List(48) { 20.0 + it % 2 }, GraphColumns(8, 3))
        assertTrue(calm.all { it.y in 0.39f..0.61f })
    }

    @Test
    fun theGraphHasOneLabelForEachColumnInEverySize() {
        val kind = WidgetKind.WEATHER_GRAPH
        for (size in listOf(SizeF(110f, 110f), SizeF(250f, 80f), SizeF(320f, 170f), SizeF(400f, 400f), SizeF(60f, 60f))) {
            for (radius in listOf(0, 96)) {
                val label = "$size $radius"
                val view = view(kind, kind.previewConfig.copy(cornerRadiusDp = radius), size)
                val body = view.findViewById<ViewGroup>(R.id.widget_graph_body)
                val counts = listOf(R.id.widget_graph_temperatures, R.id.widget_graph_hours)
                    .map { view.findViewById<ViewGroup>(it).childCount }
                assertTrue(label, counts[0] in 4..8 && counts[0] == counts[1])
                val line = view.findViewById<ImageView>(R.id.widget_graph_line)
                assertTrue(label, line.height > 0)
                if (minOf(size.width, size.height) < 80) continue
                val last = (0 until body.childCount).map(body::getChildAt).last { it.visibility == View.VISIBLE }
                assertTrue("$label ${last.bottom} ${body.height}", last.bottom <= body.height)
                val hours = view.findViewById<ViewGroup>(R.id.widget_graph_hours)
                for (index in 0 until hours.childCount) {
                    val text = hours.getChildAt(index).findViewById<TextView>(R.id.widget_graph_text)
                    assertTrue("$label ${text.text}", text.layout.getLineWidth(0) <= text.width + 1)
                }
            }
        }
    }

    @Test
    fun withoutACityOrAForecastTheGraphSaysSo() {
        val kind = WidgetKind.WEATHER_GRAPH
        fun message(content: WidgetContent.Weather): String {
            val view = view(kind, kind.defaultConfig.copy(content = content))
            assertEquals(View.GONE, view.findViewById<View>(R.id.widget_graph_body).visibility)
            return view.findViewById<TextView>(R.id.widget_message_text).text.toString()
        }
        assertEquals(context.getString(R.string.city_choose), message(WidgetContent.Weather()))
        assertEquals(
            context.getString(R.string.weather_none), message(WidgetContent.Weather(City("Pune", 18.5, 73.8))),
        )
        assertFalse(WidgetKind.STOPWATCH.needsRefresh)
    }
}
