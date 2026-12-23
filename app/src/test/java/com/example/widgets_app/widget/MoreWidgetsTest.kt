package com.example.widgets_app.widget

import android.app.Application
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.os.BatteryManager
import android.util.SizeF
import android.view.View
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.widgets_app.R
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The widgets that are pills, rings, levels and the month. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31, 37])
class MoreWidgetsTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val city = City("Paris", 48.85, 2.35)
    private val now = Instant.ofEpochSecond(1_797_933_700)
    private val defaultLocale = Locale.getDefault()

    @After
    fun resetLocale() = Locale.setDefault(defaultLocale)

    private fun view(kind: WidgetKind, content: WidgetContent, size: SizeF = kind.defaultSize): View =
        render(context, kind, kind.defaultConfig.copy(content = content), size)
            .apply(context, AppWidgetHostView(context))

    private fun texts(kind: WidgetKind, content: WidgetContent) = visibleTexts(view(kind, content))

    private fun report(hourly: String = "", daily: String = "") = """
        {"utc_offset_seconds":3600,
        "current":{"temperature_2m":5.4,"weather_code":3,"is_day":1},
        "hourly":{"time":[1797930000,1797933600],"temperature_2m":[5.4,6.0],
        "weather_code":[3,3],"is_day":[1,1]$hourly},
        "daily":{"time":[1797865200,1797951600],"weather_code":[61,51],
        "temperature_2m_max":[7,8],"temperature_2m_min":[1,2]$daily}}"""

    @Test
    fun readsUvAndSunFromTheForecast() {
        val parsed = WeatherApi.parseReport(
            report(""","uv_index":[0.4,null]""", ""","sunrise":[1797925000,1797951600],"sunset":[1797955000,1797951600]"""),
            now,
        )
        assertEquals(listOf(0.4, null), parsed.hours.map { it.uvIndex })
        assertEquals(Instant.ofEpochSecond(1_797_925_000), parsed.days[0].sunrise)
        assertEquals(Instant.ofEpochSecond(1_797_955_000), parsed.days[0].sunset)
        // Near the poles there are days without a sunrise, sent as two equal times.
        assertNull(parsed.days[1].sunrise)
        assertNull(parsed.days[1].sunset)
    }

    @Test
    fun reportsOfOlderVersionsCanStillBeRead() {
        val parsed = WeatherApi.parseReport(report(), now)
        assertNull(parsed.hours[0].uvIndex)
        assertNull(parsed.days[0].sunset)
        assertEquals(5.4, parsed.temperature, 0.0)
    }

    @Test
    fun airQualityIsKeptPerCityUntilItIsOldAndUnused() {
        assertEquals(53, WeatherApi.parseAirQuality("""{"current":{"us_aqi":53}}"""))
        assertThrows(IOException::class.java) { WeatherApi.parseAirQuality("""{"current":{"us_aqi":null}}""") }

        val store = AirStore(context)
        store.save(city, 53, now)
        assertEquals(AirReport(now, 53), store.load(city))
        assertNull(store.load(City("Rome", 41.9, 12.5)))
        store.prune(emptyList(), now.plusSeconds(60))
        assertEquals(53, store.load(city)?.index)
        store.prune(listOf(city), now.plus(Duration.ofHours(3)))
        assertEquals(53, store.load(city)?.index)
        store.prune(emptyList(), now.plus(Duration.ofHours(3)))
        assertNull(store.load(city))
    }

    @Test
    fun levelsHaveTheirOfficialNames() {
        fun uv(value: Int) = context.getString(uvLevel(value).label)
        assertEquals(listOf("Low", "Moderate", "High", "Very high", "Extreme"), listOf(2, 3, 7, 8, 11).map(::uv))
        fun air(value: Int) = context.getString(airLevel(value).label)
        assertEquals(
            listOf("Good", "Moderate", "Bad if sensitive", "Unhealthy", "Very unhealthy", "Hazardous"),
            listOf(50, 51, 150, 151, 300, 301).map(::air),
        )
    }

    @Test
    fun cityWidgetsSayWhatIsMissing() {
        for (kind in listOf(WidgetKind.SUN, WidgetKind.UV, WidgetKind.AIR, WidgetKind.WEATHER_PILL)) {
            assertEquals(kind.name, listOf("Choose a city"), texts(kind, WidgetContent.Weather()))
        }
        val empty = WidgetContent.Weather(city)
        assertEquals(listOf("No weather yet"), texts(WidgetKind.SUN, empty))
        assertTrue("No data yet" in texts(WidgetKind.UV, empty))
        assertTrue("No data yet" in texts(WidgetKind.AIR, empty))
        assertTrue("No weather yet" in texts(WidgetKind.WEATHER_PILL, empty))

        // Air from yesterday says nothing about today.
        AirStore(context).save(city, 53, Instant.now().minus(Duration.ofHours(13)))
        assertTrue("No data yet" in texts(WidgetKind.AIR, empty))
        AirStore(context).save(city, 53, Instant.now().minus(Duration.ofHours(3)))
        assertTrue(texts(WidgetKind.AIR, empty).containsAll(listOf("Moderate", "53")))
    }

    private fun month(today: LocalDate): List<String> {
        val kind = WidgetKind.MONTH
        val views = android.widget.RemoteViews(context.packageName, kind.layout)
        val config = kind.defaultConfig
        views.bindMonth(context, config, config.palette.colors(config.mode), SizeF(200f, 200f), today)
        return visibleTexts(views.apply(context, AppWidgetHostView(context)))
    }

    @Test
    fun monthStartsOnTheFirstWeekdayOfTheCountry() {
        Locale.setDefault(Locale.US) // Sunday
        val february = month(LocalDate.of(2026, 2, 14))
        assertEquals("February 2026", february[0])
        // Exactly four weeks: February 2026 starts on a Sunday.
        assertEquals((1..28).map { "$it" }, february.drop(8))

        Locale.setDefault(Locale.UK) // Monday
        val august = month(LocalDate.of(2026, 8, 31)).drop(8)
        // The 1st is a Saturday, and the 31st needs a sixth week.
        assertEquals(List(5) { "" } + (1..31).map { "$it" } + List(6) { "" }, august)
    }

    @Test
    fun batteryWidgetsShowThePhone() {
        fun charge(level: Int, status: Int) = @Suppress("DEPRECATION") context.sendStickyBroadcast(
            Intent(Intent.ACTION_BATTERY_CHANGED)
                .putExtra(BatteryManager.EXTRA_LEVEL, level)
                .putExtra(BatteryManager.EXTRA_SCALE, 100)
                .putExtra(BatteryManager.EXTRA_STATUS, status),
        )
        charge(68, BatteryManager.BATTERY_STATUS_DISCHARGING)
        assertEquals(listOf("68%"), texts(WidgetKind.BATTERY_RING, WidgetContent.Plain))
        assertEquals(listOf("68%", "Battery in use"), texts(WidgetKind.BATTERY_LEVEL, WidgetContent.Plain))
        charge(100, BatteryManager.BATTERY_STATUS_CHARGING)
        assertEquals(listOf("100%", "Charging"), texts(WidgetKind.BATTERY_LEVEL, WidgetContent.Plain))
        assertEquals(
            View.VISIBLE,
            view(WidgetKind.BATTERY_RING, WidgetContent.Plain)
                .findViewById<View>(R.id.widget_ring_charging).visibility,
        )
    }

    @Test
    fun storageIsRoundedForReading() {
        Locale.setDefault(Locale.US)
        assertEquals(256_000_000_000, soldSize(229_000_000_000))
        assertEquals("175/256 GB", gigabytes(174_900_000_000, 256_000_000_000, 1e9))
        assertEquals("5.6/12 GB", gigabytes(5_600_000_000, 12_000_000_000, 1e9))
        assertEquals("8/8 GB", gigabytes(7_980_000_000, 8_000_000_000, 1e9))
    }

    @Test
    fun narrowPillsKeepWhatMattersMost() {
        val size = SizeF(80f, 70f)
        fun isShown(kind: WidgetKind, id: Int) =
            view(kind, kind.previewConfig.content, size).findViewById<View>(id).visibility == View.VISIBLE
        assertTrue(isShown(WidgetKind.APP, R.id.widget_badge))
        assertFalse(isShown(WidgetKind.APP, R.id.widget_badge_texts))
        assertFalse(isShown(WidgetKind.DEVICE, R.id.widget_badge))
        assertTrue(isShown(WidgetKind.DEVICE, R.id.widget_badge_texts))
    }

    @Test
    fun theWeatherPillShowsTheConditionIfThereIsRoom() {
        val kind = WidgetKind.WEATHER_PILL
        fun texts(width: Float) = visibleTexts(view(kind, kind.previewConfig.content, SizeF(width, 72f)))
        // Phones with a wide font have less room than this test.
        assertTrue("Partly cloudy" in texts(265f))
        assertFalse("Partly cloudy" in texts(180f))
    }

    @Test
    fun removedAppsAreReported() {
        assertEquals(
            listOf("App not installed"),
            texts(WidgetKind.APP, WidgetContent.App("com.gone/com.gone.Main")),
        )
        assertEquals(listOf("Choose an app"), texts(WidgetKind.APP, WidgetContent.App()))
    }

    /** Places a widget, taps it, and returns what is opened. */
    private fun tap(kind: WidgetKind, content: WidgetContent): Intent {
        val manager = AppWidgetManager.getInstance(context)
        val info = AppWidgetProviderInfo().also { it.provider = kind.component(context) }
        shadowOf(manager).addBoundWidget(7, info)
        WidgetConfigStore(context).save(7, kind.defaultConfig.copy(content = content))
        updateWidget(context, manager, kind, 7)
        shadowOf(manager).getViewFor(7).findViewById<View>(android.R.id.background).performClick()
        return shadowOf(context).nextStartedActivity
    }

    @Test
    fun tappingAContactOnlyDials() {
        val intent = tap(WidgetKind.CONTACT, WidgetContent.Contact("Alex", "+91 98 #1"))
        assertEquals(Intent.ACTION_DIAL, intent.action)
        assertEquals("+91 98 #1", intent.data?.schemeSpecificPart)
    }

    @Test
    fun tappingAnEmptyShortcutOpensTheEditor() {
        for ((kind, content) in listOf(
            WidgetKind.CONTACT to WidgetContent.Contact(), WidgetKind.APP to WidgetContent.App(),
        )) {
            assertEquals(
                7, tap(kind, content).getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0),
            )
        }
    }

    @Test
    fun aWideShapeClockIsOneLine() {
        val kind = WidgetKind.SHAPE_CLOCK
        val wide = view(kind, WidgetContent.DigitalClock(HourFormat.H24), SizeF(320f, 90f))
        assertEquals(View.GONE, wide.findViewById<View>(R.id.widget_shape_minutes_row).visibility)
        for (id in listOf(R.id.widget_shape_hours, R.id.widget_shape_hour_dots)) {
            assertEquals("HHmm", wide.findViewById<android.widget.TextClock>(id).format12Hour)
        }
        val square = view(kind, WidgetContent.DigitalClock(HourFormat.H24))
        assertEquals("HH", square.findViewById<android.widget.TextClock>(R.id.widget_shape_hours).format12Hour)
        assertTrue(square.findViewById<TextView>(R.id.widget_shape_hours).textSize > 0)
    }
}
