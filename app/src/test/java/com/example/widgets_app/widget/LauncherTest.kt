package com.example.widgets_app.widget

import android.app.Application
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.BatteryManager
import android.provider.Settings
import android.util.SizeF
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextClock
import android.widget.TextView
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.widgets_app.R
import java.time.Instant
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Widgets in a restricted context, as in a launcher. It doesn't load fonts of the app, for example, so a
 * widget can look different there than in the editor.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31, 37], qualifiers = "w400dp-h800dp-xhdpi")
class LauncherTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val launcher: Context =
        context.createPackageContext(context.packageName, Context.CONTEXT_RESTRICTED)
    private val sizes = listOf(SizeF(110f, 110f), SizeF(191f, 237f), SizeF(180f, 360f), SizeF(320f, 90f), SizeF(400f, 400f))

    private fun view(kind: WidgetKind, size: SizeF, shape: WidgetShape = kind.defaultConfig.shape): View {
        val config = kind.defaultConfig.copy(shape = shape)
        return render(context, kind, config, size).apply(launcher, AppWidgetHostView(launcher)).place(size)
    }

    private fun View.place(size: SizeF) = apply {
        // As if it had been added to a window.
        showTime()
        val width = px(context, size.width)
        val height = px(context, size.height)
        measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        layout(0, 0, width, height)
    }

    private fun View.showTime() {
        if (this is TextClock) refreshTime()
        if (this is ViewGroup) for (index in 0 until childCount) getChildAt(index).showTime()
    }

    private fun assertIsWhole(label: String, text: TextView) {
        assertTrue(label, text.text.isNotEmpty())
        assertEquals("$label ${text.text}", 1, text.layout.lineCount)
        assertEquals(label, 0, text.layout.getEllipsisCount(0))
        assertTrue(label, text.layout.getLineWidth(0) <= text.width + 1)
        assertTrue("$label is high", text.layout.height <= text.height + 1)
    }

    /** The smallest rectangle around everything that is drawn in [area]. */
    private fun Bitmap.inkIn(area: Rect): Rect {
        val ink = Rect()
        for (y in area.top until area.bottom) for (x in area.left until area.right) {
            if (Color.alpha(getPixel(x, y)) > 0x80) ink.union(Rect(x, y, x + 1, y + 1))
        }
        return ink
    }

    /** Where [this] is inside of [root]. */
    private fun View.bounds(root: View) =
        Rect(0, 0, width, height).also { (root as ViewGroup).offsetDescendantRectToMyCoords(this, it) }

    @Test
    fun allDigitsOfTheTallClockCanBeSeen() {
        for (size in sizes) for (shape in listOf(WidgetShape.ROUNDED_RECTANGLE, WidgetShape.COOKIE_9)) {
            val view = view(WidgetKind.TALL_CLOCK, size, shape)
            val time = view.findViewById<TextView>(R.id.widget_tall_time)
            assertIsWhole("$size $shape", time)
            assertTrue("$size", time.bounds(view).let { it.left >= 0 && it.right <= view.width && it.top >= 0 })
            // It should use the space it has.
            if (size.height > size.width) assertTrue("$size", time.width > 0.55f * view.width)
            val date = view.findViewById<TextView>(R.id.widget_tall_date)
            if (date.visibility == View.VISIBLE) {
                assertIsWhole("date $size $shape", date)
                assertTrue("$size", date.bounds(view).bottom <= view.height)
            }
        }
    }

    @Test
    fun everyDigitOfTheShapeClockIsOnItsShape() {
        val rows = listOf(
            R.id.widget_shape_hours to listOf(
                R.id.widget_shape_tile1, R.id.widget_shape_tile2, R.id.widget_shape_tile3, R.id.widget_shape_tile4,
            ),
            R.id.widget_shape_minutes to listOf(R.id.widget_shape_minute_tile1, R.id.widget_shape_minute_tile2),
        )
        for (size in sizes) for (shape in listOf(WidgetShape.ROUNDED_RECTANGLE, WidgetShape.COOKIE_9)) {
            val view = view(WidgetKind.SHAPE_CLOCK, size, shape)
            for ((clockId, tileIds) in rows) {
                val clock = view.findViewById<TextView>(clockId)
                if ((clock.parent as View).visibility == View.GONE) continue
                val label = "$size $shape ${clock.text}"
                assertIsWhole(label, clock)
                val tiles = tileIds.map { view.findViewById<View>(it) }.filter { it.visibility == View.VISIBLE }
                assertEquals(label, clock.text.length, tiles.size)
                val digits = createBitmap(view.width, view.height)
                val start = clock.bounds(view)
                Canvas(digits).run {
                    translate(start.left.toFloat(), start.top.toFloat())
                    clock.draw(this)
                }
                for (tile in tiles) {
                    val bounds = tile.bounds(view)
                    assertTrue(label, bounds.left >= 0 && bounds.right <= view.width && bounds.bottom <= view.height)
                    val ink = digits.inkIn(bounds)
                    val message = "$label: $ink in $bounds"
                    assertTrue(message, abs(ink.exactCenterX() - bounds.exactCenterX()) < 0.08f * tile.width)
                    assertTrue(message, abs(ink.exactCenterY() - bounds.exactCenterY()) < 0.08f * tile.height)
                    assertTrue(message, ink.height() > 0.35f * tile.height)
                }
            }
        }
    }

    @Test
    fun theWeatherStaysInsideOfEveryShape() {
        val kind = WidgetKind.WEATHER
        val city = City("Leh", 34.2, 77.6)
        for (temperature in listOf(-12, 8, 104)) {
            WeatherStore(context).save(
                city,
                """{"utc_offset_seconds":0,"current":{"temperature_2m":$temperature,"weather_code":2,"is_day":1},
                "hourly":{"time":[],"temperature_2m":[],"weather_code":[],"is_day":[]},
                "daily":{"time":[],"weather_code":[],"temperature_2m_max":[],"temperature_2m_min":[]}}""",
                Instant.now(),
            )
            val contents =
                listOf(WidgetContent.Weather(city, TemperatureUnit.CELSIUS), WidgetContent.Weather())
            for (shape in WidgetShape.entries) for (content in contents) {
                val size = SizeF(110f, 140f)
                val label = "$shape $temperature ${content.city}"
                val view = render(context, kind, kind.defaultConfig.copy(shape = shape, content = content), size)
                    .apply(launcher, AppWidgetHostView(launcher)).place(size)
                val stage = view.findViewById<ViewGroup>(R.id.widget_stage)
                assertEquals(label, 2, stage.childCount)
                val picture = stage.getChildAt(0)
                val text = stage.getChildAt(1) as TextView
                if (content.city == null) {
                    assertEquals(label, "Choose a city", text.text.toString())
                    assertEquals(label, 2, text.layout.lineCount)
                } else {
                    assertEquals(label, "$temperature°", text.text.toString())
                    assertIsWhole(label, text)
                }

                val ink = createBitmap(view.width, view.height).also { Canvas(it).run(stage::draw) }
                val outline = shape.bitmap(view.width) ?: createBitmap(view.width, view.width).apply {
                    eraseColor(Color.BLACK)
                }
                val top = (view.height - view.width) / 2
                for (y in 0 until view.height step 2) for (x in 0 until view.width step 2) {
                    if (Color.alpha(ink.getPixel(x, y)) <= 0x80) continue
                    val isInside = y - top in 0 until view.width && Color.alpha(outline.getPixel(x, y - top)) > 0x80
                    assertTrue("$label $x $y", isInside)
                }
                // They lie on a diagonal, without touching each other.
                val textInk = createBitmap(view.width, view.height).also {
                    Canvas(it).run {
                        translate(text.left.toFloat(), text.top.toFloat())
                        text.draw(this)
                    }
                }.inkIn(Rect(0, 0, view.width, view.height))
                assertTrue("$label: $textInk", textInk.bottom < picture.top)
                assertTrue("$label: $textInk", textInk.exactCenterX() > picture.left + picture.width / 2)
            }
        }
    }

    @Test
    fun clocksAreWholeInTheWidgetPicker() {
        for ((layout, id) in listOf(
            R.layout.widget_tall_clock to R.id.widget_tall_time, R.layout.widget_shape_clock to R.id.widget_shape_hours,
        )) {
            val view = LayoutInflater.from(launcher).inflate(layout, null).place(SizeF(150f, 185f))
            assertIsWhole("preview", view.findViewById(id))
        }
    }

    @Test
    fun theNameOfThePhoneIsNeverCut() {
        @Suppress("DEPRECATION")
        context.sendStickyBroadcast(
            Intent(Intent.ACTION_BATTERY_CHANGED)
                .putExtra(BatteryManager.EXTRA_LEVEL, 71)
                .putExtra(BatteryManager.EXTRA_SCALE, 100)
                .putExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_DISCHARGING),
        )
        fun name(name: String, size: SizeF): String {
            Settings.Global.putString(context.contentResolver, Settings.Global.DEVICE_NAME, name)
            val text = view(WidgetKind.BATTERY, size).findViewById<TextView>(R.id.widget_battery_name)
            val last = text.layout.lineCount - 1
            assertTrue("$name $size", last < text.maxLines && text.layout.getEllipsisCount(last) == 0)
            // Words stay in one piece.
            for (line in 0 until last) assertEquals("$name $size", ' ', text.text[text.layout.getLineEnd(line) - 1])
            return text.text.toString()
        }
        assertEquals("motorola edge 70 pro", name("motorola edge 70 pro", SizeF(191f, 114f)))
        assertEquals("motorola edge 70 pro", name("motorola edge 70 pro", SizeF(320f, 114f)))
        assertEquals("Phone", name("A very long name for a small telephone", SizeF(191f, 114f)))
        assertEquals("Phone", name("motorola edge 70 pro", SizeF(120f, 56f)))
    }

    @Test
    fun namesAreOnlyWrappedBetweenWords() {
        assertEquals(1, linesNeeded("a b", 10f))
        assertEquals(2, linesNeeded("motorola edge", textWidthEm("motorola") + 0.1f))
        assertEquals(Int.MAX_VALUE, linesNeeded("motorola", 1f))
    }
}
