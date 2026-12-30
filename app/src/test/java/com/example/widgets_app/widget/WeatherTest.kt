package com.example.widgets_app.widget

import android.content.Context
import android.graphics.Color
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.widgets_app.R
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [31, 37])
class WeatherTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = WeatherStore(context)
    private val london = City("London", 51.50853, -0.12574)

    /** As sent by the service for a city 9 hours ahead of UTC, at 2026-12-22 18:15 local time. */
    private val answer = """{"utc_offset_seconds":32400,
        "current":{"time":1797930900,"temperature_2m":5.6,"is_day":1,"weather_code":3},
        "hourly":{"time":[1797930000,1797933600,1797937200],"temperature_2m":[5.4,6.0,-6.8],
        "weather_code":[3,1,61],"is_day":[1,1,0]},
        "daily":{"time":[1797865200,1797951600,1798038000],"weather_code":[61,51,3],
        "temperature_2m_max":[8.7,11.5,12.8],"temperature_2m_min":[4.8,5.1,8.8]}}"""
    private val answeredAt = Instant.ofEpochSecond(1797930900)

    @Test
    fun readsForecastsInTheTimeZoneOfTheCity() {
        val report = WeatherApi.parseReport(answer, answeredAt)
        assertEquals(5.6, report.temperature, 0.0)
        assertEquals(WeatherCondition.CLOUDY, report.condition)
        assertEquals(LocalDate.of(2026, 12, 22), report.today(answeredAt)?.date)
        assertEquals(listOf(23, 24), report.daysAfter(answeredAt).map { it.date.dayOfMonth })

        assertEquals(3, report.hoursFrom(answeredAt).size)
        val anHourLater = report.hoursFrom(answeredAt.plusSeconds(3600))
        assertEquals(19, anHourLater.first().time.atOffset(report.offset).hour)
        assertFalse(anHourLater.last().isDay)
    }

    @Test
    fun anOldReportShowsItsForecastForThisHour() {
        val report = WeatherApi.parseReport(answer, answeredAt)
        assertEquals(5.6, report.asOf(answeredAt.plusSeconds(1800)).temperature, 0.0)
        val twoHoursLater = report.asOf(answeredAt.plusSeconds(7200))
        assertEquals(-6.8, twoHoursLater.temperature, 0.0)
        assertEquals(WeatherCondition.RAIN, twoHoursLater.condition)
        assertFalse(twoHoursLater.isDay)
        // It still counts as old, and there is nothing better after the last hour.
        assertEquals(answeredAt, twoHoursLater.fetchedAt)
        assertEquals(report, report.asOf(answeredAt.plusSeconds(86_400)))
    }

    @Test
    fun readsCities() {
        val matches = WeatherApi.parseCities(
            """{"results":[{"name":"London","latitude":51.50853,"longitude":-0.12574,
            "country":"United Kingdom","admin1":"England"},
            {"name":"Singapore","latitude":1.28967,"longitude":103.85007,"country":"Singapore"}]}""",
        )
        assertEquals(CityMatch(london, "England, United Kingdom"), matches[0])
        assertEquals("Singapore", matches[1].region)
        assertTrue(WeatherApi.parseCities("""{"generationtime_ms":0.1}""").isEmpty())
    }

    @Test
    fun convertsTemperatures() {
        assertEquals("6°", TemperatureUnit.CELSIUS.format(5.6))
        assertEquals("42°", TemperatureUnit.FAHRENHEIT.format(5.6))
        assertEquals("0°", TemperatureUnit.CELSIUS.format(-0.4))
    }

    @Test
    fun aBrokenAnswerKeepsTheLastReport() {
        store.save(london, answer, answeredAt)
        for (broken in listOf("", "<html>", "{}", answer.replace("32400", "999999"))) {
            assertThrows(IOException::class.java) { store.save(london, broken, Instant.now()) }
        }
        assertEquals(WeatherApi.parseReport(answer, answeredAt), store.load(london))
    }

    @Test
    fun oldReportsAreKeptOnlyForCitiesInUse() {
        val now = answeredAt.plus(Duration.ofHours(5))
        val old = City("Old", 1.0, 1.0)
        val recent = City("Recent", 2.0, 2.0)
        store.save(london, answer, answeredAt)
        store.save(old, answer, answeredAt)
        store.save(recent, answer, now.minusSeconds(60))
        store.prune(listOf(london), now)
        assertNotNull(store.load(london))
        assertNull(store.load(old))
        assertNotNull(store.load(recent))
    }

    @Test
    fun everyWeatherWidgetShowsWhatIsKnown() {
        val content = WidgetContent.Weather(london, TemperatureUnit.CELSIUS)
        for (kind in listOf(WidgetKind.WEATHER, WidgetKind.FORECAST, WidgetKind.GLANCE)) {
            assertTrue("Choose a city" in texts(kind, content.copy(city = null)))
            val nothing = if (kind == WidgetKind.WEATHER) "–°" else "No weather yet"
            assertTrue(nothing in texts(kind, content))
        }
        store.save(london, answer, Instant.now())
        assertEquals(listOf("6°"), texts(WidgetKind.WEATHER, content))
        assertTrue("6° · Cloudy" in texts(WidgetKind.GLANCE, content))
        assertTrue(texts(WidgetKind.FORECAST, content).containsAll(listOf("London", "6°")))
    }

    @Test
    fun theWeatherIsReadOutWithItsCondition() {
        val kind = WidgetKind.WEATHER
        store.save(london, answer, Instant.now())
        val config = kind.defaultConfig.copy(content = WidgetContent.Weather(london, TemperatureUnit.CELSIUS))
        val view = render(context, kind, config, kind.defaultSize).apply(context, FrameLayout(context))
        val stage = view.findViewById<ViewGroup>(R.id.widget_stage)
        assertEquals("6°, Cloudy", stage.getChildAt(1).contentDescription)
    }

    @Test
    fun everyConditionHasAPictureOfItsOwn() {
        val pictures = WeatherCondition.entries.map { it.picture(isDay = true) } +
            listOf(
                WeatherCondition.CLEAR, WeatherCondition.MOSTLY_CLEAR, WeatherCondition.PARTLY_CLOUDY,
                WeatherCondition.SHOWERS,
            ).map { it.picture(isDay = false) }
        assertEquals(pictures.size, pictures.toSet().size)
        for (picture in pictures) assertNotNull(context.getDrawable(picture))
    }

    @Test
    fun everyCodeOfTheServiceHasItsCondition() {
        val codes = listOf(
            0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99,
        )
        assertEquals(WeatherCondition.entries.toSet(), codes.map(WeatherCondition::of).toSet())
        assertEquals(listOf(3), codes.filter { WeatherCondition.of(it) == WeatherCondition.CLOUDY })
    }

    @Test
    fun aClearSkyChangesDuringTheDay() {
        val sunrise = Instant.parse("2026-12-30T01:50:00Z")
        val sunset = Instant.parse("2026-12-30T12:35:00Z")
        val sample = WeatherReport.sample(Instant.parse("2026-12-30T06:00:00Z"))
        val report = sample.copy(
            condition = WeatherCondition.CLEAR,
            days = listOf(sample.days[0].copy(sunrise = sunrise, sunset = sunset)),
        )
        fun WeatherReport.at(time: Instant, minutes: Long) = picture(time.plusSeconds(60 * minutes))
        assertEquals(R.drawable.weather_color_clear_night, report.at(sunrise, -60))
        assertEquals(R.drawable.weather_color_sunrise, report.at(sunrise, -10))
        assertEquals(R.drawable.weather_color_sunrise, report.at(sunrise, 30))
        assertEquals(R.drawable.weather_color_clear_day, report.at(sunrise, 60))
        assertEquals(R.drawable.weather_color_sunset, report.at(sunset, -30))
        assertEquals(R.drawable.weather_color_sunset, report.at(sunset, 30))
        // The report still says that it is day.
        assertEquals(R.drawable.weather_color_clear_night, report.at(sunset, 60))
        // Clouds hide the sun.
        val rain = report.copy(condition = WeatherCondition.RAIN)
        assertEquals(R.drawable.weather_color_rain, rain.at(sunset, 0))
        // Without the times there is only day and night.
        val old = report.copy(days = emptyList(), isDay = false)
        assertEquals(R.drawable.weather_color_clear_night, old.at(sunrise, 120))
    }

    @Test
    fun theForecastSaysWhenItIsOld() {
        store.save(london, answer, Instant.now().minus(Duration.ofHours(5)))
        val texts = texts(WidgetKind.FORECAST, WidgetContent.Weather(london))
        assertTrue("$texts", texts.any { it.startsWith("Updated ") })
    }

    @Test
    fun aTallerForecastShowsMore() {
        fun parts(height: Float): Pair<Int, Int> {
            val kind = WidgetKind.FORECAST
            val view = render(context, kind, kind.previewConfig, SizeF(320f, height))
                .apply(context, FrameLayout(context))
            fun count(id: Int) = view.findViewById<ViewGroup>(id)
                .run { if (visibility == View.VISIBLE) childCount else 0 }
            return count(R.id.widget_hourly) to count(R.id.widget_daily)
        }
        assertEquals(0 to 0, parts(80f))
        val (hours, noDays) = parts(170f)
        assertTrue(hours >= 5)
        assertEquals(0, noDays)
        assertEquals(hours to 6, parts(400f))
    }

    @Test
    fun atAGlanceIsLightTextOnNothingByDefault() {
        val kind = WidgetKind.GLANCE
        val view = render(context, kind, kind.previewConfig, SizeF(280f, 90f))
            .apply(context, FrameLayout(context))
        assertEquals(0, view.findViewById<ImageView>(R.id.widget_shape).imageAlpha)
        // From the theme, and light enough for a wallpaper.
        val color = view.findViewById<TextView>(R.id.widget_date).currentTextColor
        assertEquals(context.getColor(android.R.color.system_neutral1_50), color)
        assertTrue(Color.luminance(color) > 0.8f)
    }

    private fun texts(kind: WidgetKind, content: WidgetContent): List<String> {
        val view = render(context, kind, kind.defaultConfig.copy(content = content), kind.defaultSize)
            .apply(context, FrameLayout(context))
        return visibleTexts(view)
    }
}

internal fun visibleTexts(view: View): List<String> = when {
    view.visibility != View.VISIBLE -> emptyList()
    view is TextView -> listOf(view.text.toString())
    view is ViewGroup -> (0 until view.childCount).flatMap { visibleTexts(view.getChildAt(it)) }
    else -> emptyList()
}

/** Lists only create their rows once they are laid out. */
internal fun layout(view: View, size: SizeF) {
    val density = view.resources.displayMetrics.density
    val width = (size.width * density).toInt()
    val height = (size.height * density).toInt()
    view.measure(
        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
    )
    view.layout(0, 0, width, height)
}
