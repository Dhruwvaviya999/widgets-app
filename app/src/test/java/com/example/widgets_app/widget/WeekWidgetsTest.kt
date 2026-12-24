package com.example.widgets_app.widget

import android.app.Application
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RemoteViews
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.widgets_app.R
import com.example.widgets_app.ui.WidgetConfigActivity
import com.example.widgets_app.ui.takeBytes
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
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

/** App dock, timetable, habit and QR code. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31, 37], qualifiers = "w400dp-h800dp-xhdpi")
class WeekWidgetsTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val manager = AppWidgetManager.getInstance(context)
    private val defaultLocale = Locale.getDefault()

    @Before
    fun useOneLanguage() = Locale.setDefault(Locale.US)

    @After
    fun reset() = Locale.setDefault(defaultLocale)

    private fun view(kind: WidgetKind, config: WidgetConfig, size: SizeF = kind.defaultSize): View =
        render(context, kind, config, size).apply(context, AppWidgetHostView(context))
            .also { layout(it, size) }

    private fun view(kind: WidgetKind, content: WidgetContent, size: SizeF = kind.defaultSize) =
        view(kind, kind.defaultConfig.copy(content = content), size)

    private fun place(kind: WidgetKind, content: WidgetContent) {
        val info = AppWidgetProviderInfo().also { it.provider = kind.component(context) }
        shadowOf(manager).addBoundWidget(7, info)
        WidgetConfigStore(context).save(7, kind.defaultConfig.copy(content = content))
        updateWidget(context, manager, kind, 7)
    }

    private fun tap(id: Int = android.R.id.background) {
        shadowOf(manager).getViewFor(7).findViewById<View>(id).performClick()
        ShadowLooper.idleMainLooper()
    }

    // Dock

    @Test
    fun theDockUsesTheSpaceForLargeIcons() {
        fun columns(count: Int, width: Float, height: Float) = DockGrid(count, width, height).columns
        assertEquals(4, columns(4, 320f, 70f))
        assertEquals(1, columns(4, 70f, 320f))
        assertEquals(2, columns(4, 160f, 160f))
        assertEquals(4, columns(8, 320f, 160f))
        assertEquals(3, columns(5, 300f, 200f))
        // The two icons in the second row of 3 + 2 are centered.
        val grid = DockGrid(5, 300f, 200f)
        assertEquals(0.5f * grid.cell to grid.cell, grid.position(3))
    }

    @Test
    fun everyDockIconStaysInsideAndNoneOverlap() {
        val app = AppShortcut.SAMPLE
        for (count in 1..8) for (size in listOf(SizeF(56f, 300f), SizeF(320f, 70f), SizeF(170f, 180f))) {
            val dock = view(WidgetKind.DOCK, WidgetContent.Dock(List(count) { app }), size)
            val apps = dock.findViewById<ViewGroup>(R.id.widget_dock_apps)
            val shown = DOCK_IDS.map { dock.findViewById<View>(it) }.filter { it.visibility == View.VISIBLE }
            assertEquals(count, shown.size)
            assertTrue("$count $size", apps.left >= 0 && apps.top >= 0)
            assertTrue("$count $size", apps.right <= dock.width && apps.bottom <= dock.height)
            for (a in shown) {
                assertTrue("$count $size", a.right <= apps.width && a.bottom <= apps.height)
                for (b in shown) if (a !== b) {
                    val overlaps = a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom
                    assertFalse("$count $size", overlaps)
                }
            }
        }
    }

    @Test
    fun aTapOpensTheAppAndARemovedAppOpensTheEditor() {
        val activity = ComponentName(context, "com.example.widgets_app.MainActivity")
        place(
            WidgetKind.DOCK,
            WidgetContent.Dock(listOf(activity.flattenToString(), "gone.app/gone.app.Main")),
        )
        tap(R.id.widget_dock_app1)
        val opened = shadowOf(context).nextStartedActivity
        assertEquals(activity, opened.component)
        assertEquals(Intent.ACTION_MAIN, opened.action)
        tap(R.id.widget_dock_app2)
        assertEquals(
            WidgetConfigActivity::class.java.name, shadowOf(context).nextStartedActivity.component!!.className,
        )
    }

    @Test
    fun anEmptyDockOpensTheEditor() {
        place(WidgetKind.DOCK, WidgetContent.Dock())
        assertEquals(listOf("Choose your apps"), visibleTexts(shadowOf(manager).getViewFor(7)))
        tap()
        assertEquals(
            WidgetConfigActivity::class.java.name, shadowOf(context).nextStartedActivity.component!!.className,
        )
    }

    // Timetable

    private fun entry(title: String, start: Int, end: Int, vararg days: DayOfWeek) =
        TimetableEntry(title, days.toSet(), LocalTime.of(start, 0), LocalTime.of(end, 0))

    private val timetable = WidgetContent.Timetable(
        listOf(
            entry("Physics", 11, 12, DayOfWeek.THURSDAY),
            entry("Maths", 9, 10, DayOfWeek.THURSDAY, DayOfWeek.SATURDAY),
        ),
    )

    @Test
    fun theTimetableShowsWhatIsLeftOfTodayAndThenTheNextDay() {
        fun next(day: Int, hour: Int, content: WidgetContent.Timetable = timetable) =
            content.next(LocalDateTime.of(2026, 12, day, hour, 0))
                ?.let { "${it.day} ${it.entries.joinToString { entry -> entry.title }}" }
        // December 24, 2026 is a Thursday.
        assertEquals("THURSDAY Maths, Physics", next(24, 8))
        assertEquals("THURSDAY Maths, Physics", next(24, 9))
        assertEquals("THURSDAY Physics", next(24, 10))
        assertEquals("SATURDAY Maths", next(24, 12))
        assertEquals("SATURDAY Maths", next(25, 12))
        assertEquals("THURSDAY Maths, Physics", next(26, 10))
        // Only once a week, and just over: the same day of the next week.
        val weekly = WidgetContent.Timetable(listOf(entry("Art", 9, 10, DayOfWeek.THURSDAY)))
        assertEquals("THURSDAY Art", next(24, 20, weekly))
        assertNull(next(24, 8, WidgetContent.Timetable()))
    }

    @Test
    fun onlyTheCurrentEntryIsMarked() {
        fun marks(hour: Int): List<Int> {
            val size = SizeF(200f, 300f)
            val config = WidgetKind.TIMETABLE.defaultConfig
            val views = RemoteViews(context.packageName, R.layout.widget_timetable)
            views.bindTimetable(
                context, timetable, config, config.palette.colors(config.mode), size,
                LocalDateTime.of(2026, 12, 24, hour, 30),
            )
            val view = views.apply(context, AppWidgetHostView(context)).also { layout(it, size) }
            val list = view.findViewById<ViewGroup>(R.id.widget_timetable_entries)
            return (0 until list.childCount).map {
                list.getChildAt(it).findViewById<ImageView>(R.id.widget_timetable_mark).imageAlpha
            }
        }
        assertEquals(listOf(0x50, 0x50), marks(8))
        assertEquals(listOf(0xFF, 0x50), marks(9))
        assertEquals(listOf(0x50), marks(10))
        assertEquals(listOf(0xFF), marks(11))
        // Saturday at the same time as now must not look like now.
        assertEquals(listOf(0x50), marks(20))
    }

    @Test
    fun anEmptyTimetableAsksForClasses() {
        val texts = visibleTexts(view(WidgetKind.TIMETABLE, WidgetContent.Timetable()))
        assertEquals(listOf("Tap to add your classes"), texts)
    }

    // Habit

    private val today = LocalDate.of(2026, 12, 24)

    private fun habit(vararg daysAgo: Long) =
        WidgetContent.Habit("Run", daysAgo.mapTo(mutableSetOf()) { today.minusDays(it) })

    @Test
    fun aStreakSurvivesUntilTheEndOfTheNextDay() {
        assertEquals(0, habit().streak(today))
        assertEquals(1, habit(0).streak(today))
        assertEquals(3, habit(0, 1, 2, 4).streak(today))
        assertEquals(2, habit(1, 2).streak(today))
        assertEquals(0, habit(2, 3).streak(today))
    }

    @Test
    fun aLongStreakIsKept() {
        val days = (1L..WidgetContent.Habit.MAX_DAYS + 5L).toList().toLongArray()
        val toggled = habit(*days).toggled(today)
        assertEquals(WidgetContent.Habit.MAX_DAYS, toggled.done.size)
        assertEquals(WidgetContent.Habit.MAX_DAYS, toggled.streak(today))
    }

    @Test
    fun theWeekStartsLikeInTheCountry() {
        assertEquals(LocalDate.of(2026, 12, 20), weekOf(today).first()) // A Sunday
        Locale.setDefault(Locale.GERMANY)
        assertEquals(LocalDate.of(2026, 12, 21), weekOf(today).first())
        assertEquals(LocalDate.of(2026, 12, 21), weekOf(LocalDate.of(2026, 12, 27)).first())
    }

    @Test
    fun aTapTicksOffTodayAndTheNextOneTakesItBack() {
        fun done() =
            (WidgetConfigStore(context).load(WidgetKind.HABIT, 7).content as WidgetContent.Habit).done
        val yesterday = LocalDate.now().minusDays(1)
        place(WidgetKind.HABIT, WidgetContent.Habit("Run", setOf(yesterday)))
        assertTrue("1 day in a row" in visibleTexts(shadowOf(manager).getViewFor(7)))
        tap()
        assertEquals(setOf(yesterday, LocalDate.now()), done())
        assertTrue("2 days in a row" in visibleTexts(shadowOf(manager).getViewFor(7)))
        tap()
        assertEquals(setOf(yesterday), done())
    }

    // QR code

    private fun upi(id: String, name: String = "") =
        WidgetContent.Qr(QrType.UPI, upiId = id, upiName = name).code

    private fun wifi(name: String, password: String) =
        WidgetContent.Qr(QrType.WIFI, network = name, password = password).code

    @Test
    fun codesFollowTheFormatsThatScannersKnow() {
        assertEquals("https://a.b/c", WidgetContent.Qr(text = " https://a.b/c\n").code)
        assertNull(WidgetContent.Qr(text = "  ").code)
        assertEquals("upi://pay?pa=dev.1-a@okbank&cu=INR", upi(" dev.1-a@okbank "))
        assertEquals("upi://pay?pa=a1@upi&pn=A%20%26%20B&cu=INR", upi("a1@upi", "A & B "))
        for (wrong in listOf("", "name", "name@", "@bank", "my name@bank", "a1@upi&am=5", "a1@b@c")) {
            assertNull(wrong, upi(wrong))
        }
        assertEquals("WIFI:T:WPA;S:Home;P:12345678;;", wifi("Home", "12345678"))
        assertEquals("""WIFI:T:WPA;S:a\;b\:c;P:\\\"\,;;""", wifi("a;b:c", "\\\","))
        assertEquals("WIFI:T:nopass;S:Cafe;;", wifi("Cafe", ""))
        assertNull(wifi("", "12345678"))
    }

    /** Reads the code from a picture of the whole widget, like a camera would. */
    private fun scan(config: WidgetConfig, size: SizeF): String {
        val view = view(WidgetKind.QR, config, size)
        val picture: Bitmap = createBitmap(view.width, view.height)
        // A dark wallpaper, which is the harder one for the edges of the code.
        picture.eraseColor(Color.BLACK)
        view.draw(Canvas(picture))
        val pixels = IntArray(picture.width * picture.height)
        picture.getPixels(pixels, 0, picture.width, 0, 0, picture.width, picture.height)
        val source = RGBLuminanceSource(picture.width, picture.height, pixels)
        return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
    }

    @Test
    fun theCodeCanBeScannedInEveryColor() {
        val content = WidgetContent.Qr(QrType.UPI, "Pay me", upiId = "someone@bank", upiName = "Some One")
        for (palette in WidgetPalette.entries) for (mode in ColorMode.entries) for (opacity in listOf(0, 100)) {
            val config = WidgetKind.QR.defaultConfig.copy(
                palette = palette, mode = mode, backgroundOpacity = opacity, content = content,
            )
            assertEquals("$palette $mode $opacity", content.code, scan(config, SizeF(160f, 160f)))
        }
    }

    @Test
    fun theCodeCanBeScannedInEverySize() {
        val contents = listOf(
            WidgetContent.Qr(text = "https://example.com/" + "a".repeat(80), label = "A long label for it"),
            WidgetContent.Qr(QrType.WIFI, network = "घर का Wi-Fi", password = "päss;wörd"),
        )
        val sizes = listOf(SizeF(120f, 120f), SizeF(320f, 130f), SizeF(130f, 300f), SizeF(360f, 400f))
        for (content in contents) for (size in sizes) for (radius in listOf(0, 96)) {
            val config = WidgetKind.QR.defaultConfig.copy(cornerRadiusDp = radius, content = content)
            assertEquals("$size $radius", content.code, scan(config, size))
        }
    }

    @Test
    fun theLongestTextCanStillBeScanned() {
        val hindi = "क".repeat(200).takeBytes(WidgetContent.Qr.MAX_LENGTH)
        assertEquals(100, hindi.length)
        assertEquals("a😀", "a😀😀".takeBytes(8))
        for (text in listOf(hindi, "a".repeat(WidgetContent.Qr.MAX_LENGTH))) {
            val config = WidgetKind.QR.defaultConfig.copy(content = WidgetContent.Qr(text = text))
            assertEquals(text, scan(config, WidgetKind.QR.defaultSize))
        }
    }
}
