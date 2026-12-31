package com.example.widgets_app.widget

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.app.SearchManager
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.provider.MediaStore
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import android.widget.TextClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.widgets_app.R
import com.example.widgets_app.ui.QuickButtonActivity
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowCameraCharacteristics
import org.robolectric.shadows.ShadowLooper

/** World clock, alarm, countdown, year, counter, moon, rain, torch, quote and quick buttons. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31, 37])
class EverydayWidgetsTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val manager = AppWidgetManager.getInstance(context)
    private val defaultLocale = Locale.getDefault()
    private val defaultZone = TimeZone.getDefault()

    @Before
    fun useOneLanguage() = Locale.setDefault(Locale.US)

    @After
    fun reset() {
        Locale.setDefault(defaultLocale)
        TimeZone.setDefault(defaultZone)
        Torch.isOn = false
    }

    private fun view(kind: WidgetKind, content: WidgetContent, size: SizeF = kind.defaultSize): View =
        render(context, kind, kind.defaultConfig.copy(content = content), size)
            .apply(context, AppWidgetHostView(context))

    private fun texts(kind: WidgetKind, content: WidgetContent, size: SizeF = kind.defaultSize) =
        visibleTexts(view(kind, content, size))

    private fun place(kind: WidgetKind, content: WidgetContent) {
        val info = AppWidgetProviderInfo().also { it.provider = kind.component(context) }
        shadowOf(manager).addBoundWidget(7, info)
        WidgetConfigStore(context).save(7, kind.defaultConfig.copy(content = content))
        updateWidget(context, manager, kind, 7)
    }

    private fun tap(id: Int = R.id.widget_root) {
        shadowOf(manager).getViewFor(7).findViewById<View>(id).performClick()
        ShadowLooper.idleMainLooper()
    }

    // World clock

    @Test
    fun worldClockHasARowPerCityAsLongAsThereIsRoom() {
        fun rows(content: WidgetContent.WorldClock, height: Float): List<View> {
            val parent = view(WidgetKind.WORLD_CLOCK, content, SizeF(240f, height))
                .findViewById<ViewGroup>(R.id.widget_world_rows)
            return (0 until parent.childCount).map(parent::getChildAt)
        }
        fun times(rows: List<View>) =
            rows.map { it.findViewById<TextClock>(R.id.widget_world_time) }
        val zones = listOf("Asia/Calcutta", "America/New_York", "Asia/Tokyo")
        val all = rows(WidgetContent.WorldClock(zones, HourFormat.H24), 160f)
        assertEquals(zones, times(all).map { it.timeZone })
        assertEquals(listOf("HH:mm"), times(all).map { it.format12Hour.toString() }.distinct())
        assertEquals(
            listOf("Kolkata", "New York", "Tokyo"),
            all.map { it.findViewById<android.widget.TextView>(R.id.widget_world_city).text },
        )
        assertEquals(1, rows(WidgetContent.WorldClock(zones), 50f).size)
    }

    @Test
    fun citiesCanBeFoundByCountry() {
        val all = ZoneCity.all()
        assertEquals(all.size, all.distinctBy { it.id }.size)
        assertTrue(all.size > 300)
        assertEquals(listOf("Kolkata"), all.filter { it.country == "India" }.map { it.city })
    }

    // Alarm

    @Test
    fun theNextAlarmIsShownAndOpensItsApp() {
        assertEquals(listOf("No alarm"), texts(WidgetKind.ALARM, WidgetContent.Alarm()))

        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
        val open = PendingIntent.getActivity(
            context, 0, Intent("show.alarm"), PendingIntent.FLAG_IMMUTABLE,
        )
        val time = Instant.parse("2100-01-01T01:00:00Z") // A Friday, 6:30 in India
        context.getSystemService(AlarmManager::class.java)
            .setAlarmClock(AlarmManager.AlarmClockInfo(time.toEpochMilli(), open), open)
        val shown = texts(WidgetKind.ALARM, WidgetContent.Alarm())
        assertEquals("Friday", shown[1])
        assertTrue(shown[0], shown[0].startsWith("6:30"))

        place(WidgetKind.ALARM, WidgetContent.Alarm())
        tap()
        assertEquals("show.alarm", shadowOf(context).nextStartedActivity.action)
    }

    // Countdown and year

    @Test
    fun countdownCountsWholeDaysAndCanRepeat() {
        val today = LocalDate.of(2026, 12, 23)
        fun days(date: LocalDate?, yearly: Boolean = false) =
            WidgetContent.Countdown(date = date, repeatsYearly = yearly).daysLeft(today)
        assertNull(days(null))
        assertEquals(9, days(LocalDate.of(2027, 1, 1)))
        assertEquals(-1, days(LocalDate.of(2026, 12, 22)))
        assertEquals(0, days(LocalDate.of(1999, 12, 23), yearly = true))
        assertEquals(364, days(LocalDate.of(1999, 12, 22), yearly = true))
        // A yearly date that starts in the future.
        assertEquals(366 + 9, days(LocalDate.of(2028, 1, 2), yearly = true)!!)
        // Born on February 29: the 28th in 2027, but the 29th again in 2028.
        val leap = WidgetContent.Countdown(date = LocalDate.of(2024, 2, 29), repeatsYearly = true)
        assertEquals(0, leap.daysLeft(LocalDate.of(2027, 2, 28)))
        assertEquals(1, leap.daysLeft(LocalDate.of(2028, 2, 28)))
    }

    @Test
    fun countdownTexts() {
        val today = LocalDate.of(2026, 12, 23)
        fun texts(date: LocalDate?): List<String> {
            val kind = WidgetKind.COUNTDOWN
            val views = RemoteViews(context.packageName, kind.layout)
            val config = kind.defaultConfig
            views.bindCountdown(
                context, WidgetContent.Countdown("Goa", date), config.palette.colors(config.mode),
                kind.defaultSize, ContentArea.of(config.shape, kind.defaultSize), today,
            )
            return visibleTexts(views.apply(context, AppWidgetHostView(context)))
        }
        assertEquals(listOf("Goa", "12", "days left"), texts(today.plusDays(12)))
        assertEquals(listOf("Goa", "1", "day left"), texts(today.plusDays(1)))
        assertEquals(listOf("Goa", "Today"), texts(today))
        assertEquals(listOf("Goa", "2", "days ago"), texts(today.minusDays(2)))
        assertEquals(listOf("Choose a date"), texts(null))
    }

    @Test
    fun theYearIsFullOnItsLastDay() {
        fun texts(today: LocalDate): List<String> {
            val kind = WidgetKind.YEAR
            val views = RemoteViews(context.packageName, kind.layout)
            val config = kind.defaultConfig
            views.bindYear(context, config, config.palette.colors(config.mode), kind.defaultSize, today)
            return visibleTexts(views.apply(context, AppWidgetHostView(context)))
        }
        assertEquals(listOf("2026", "0%"), texts(LocalDate.of(2026, 1, 1)))
        assertEquals(listOf("2028", "100%"), texts(LocalDate.of(2028, 12, 31)))
    }

    @Test
    fun everyDayHasADot() {
        for (aspect in listOf(0.05f, 0.5f, 1f, 1.7f, 4f, 40f)) {
            val bitmap = Masks.dots(366, 366, aspect)
            val columns = bitmap.width / 28
            assertTrue("$aspect", columns * (bitmap.height / 28) >= 366)
            // The last day is in the picture.
            assertEquals(255, alpha(bitmap, (365 % columns + 0.5f) * 28, (365 / columns + 0.5f) * 28))
        }
    }

    private fun alpha(bitmap: Bitmap, x: Float, y: Float) = Color.alpha(bitmap.getPixel(x.toInt(), y.toInt()))

    // Counter

    @Test
    fun tappingTheCounterAddsOneAndANewDayStartsAtZero() {
        fun count() = (WidgetConfigStore(context).load(WidgetKind.COUNTER, 7).config()).count
        val yesterday = LocalDate.now().minusDays(1)
        place(WidgetKind.COUNTER, WidgetContent.Counter("Water", goal = 8, count = 5, day = yesterday))
        assertEquals(listOf("Water", "0", "of 8"), visibleTexts(shadowOf(manager).getViewFor(7)))
        tap()
        assertEquals(1, count())
        tap()
        assertEquals(2, count())
        assertEquals(listOf("Water", "2", "of 8"), visibleTexts(shadowOf(manager).getViewFor(7)))

        place(
            WidgetKind.COUNTER,
            WidgetContent.Counter(count = 5, day = yesterday, resetsDaily = false),
        )
        tap()
        assertEquals(6, count())
    }

    private fun WidgetConfig.config() = content as WidgetContent.Counter

    // Moon

    @Test
    fun theMoonIsRightDuringEclipses() {
        fun at(time: String) = MoonPhase.at(Instant.parse(time))
        for (solar in listOf("2024-04-08T18:21:00Z", "2026-08-12T17:37:00Z")) {
            val degrees = at(solar).degrees
            assertTrue("$solar $degrees", degrees < 2 || degrees > 358)
        }
        for (lunar in listOf("2025-03-14T06:55:00Z", "2026-03-03T11:38:00Z")) {
            assertEquals(lunar, 180.0, at(lunar).degrees, 2.0)
            assertEquals(R.string.moon_full, at(lunar).label)
        }
        // Days after a new and after a full moon.
        assertEquals(R.string.moon_waxing_crescent, at("2026-08-16T12:00:00Z").label)
        assertEquals(R.string.moon_waning_gibbous, at("2026-03-07T12:00:00Z").label)
    }

    @Test
    fun theLitSideOfTheMoonIsDrawn() {
        // At the height of the center, far from the craters.
        fun sides(degrees: Double) = Masks.moon(MoonPhase(degrees)).let {
            listOf(0.05f, 0.35f, 0.65f, 0.95f).map { x -> alpha(it, x * it.width, 0.5f * it.height) > 128 }
        }
        assertEquals(listOf(false, false, false, true), sides(50.0))
        assertEquals(listOf(false, false, true, true), sides(90.0))
        assertEquals(listOf(false, true, true, true), sides(130.0))
        assertEquals(listOf(true, true, true, true), sides(180.0))
        assertEquals(listOf(true, true, true, false), sides(230.0))
        assertEquals(listOf(true, true, false, false), sides(270.0))
        assertEquals(listOf(true, false, false, false), sides(310.0))
        assertEquals(listOf(false, false, false, false), sides(0.0))
    }

    // Rain and wind

    @Test
    fun rainAndWindComeFromTheForecast() {
        val city = City("Paris", 48.85, 2.35)
        val content = WidgetContent.Weather(city)
        assertEquals(listOf("Choose a city"), texts(WidgetKind.RAIN, WidgetContent.Weather()))
        assertEquals(listOf("No weather yet"), texts(WidgetKind.RAIN, content))

        val hour = Instant.now().epochSecond / 3600 * 3600
        fun report(extra: String) = """
            {"utc_offset_seconds":0,"current":{"temperature_2m":5,"weather_code":3,"is_day":1},
            "hourly":{"time":[${hour - 3600},$hour,${hour + 3600}],"temperature_2m":[5,6,7],
            "weather_code":[3,3,3],"is_day":[1,1,1]$extra},
            "daily":{"time":[],"weather_code":[],"temperature_2m_max":[],"temperature_2m_min":[]}}"""
        WeatherStore(context).save(city, report(""), Instant.now())
        assertEquals(
            listOf("–", "Rain, next 12 h", "–", "Wind"), texts(WidgetKind.RAIN, content),
        )
        val values = ""","precipitation_probability":[90,20,55],"wind_speed_10m":[50,16.1,9],
            "wind_direction_10m":[0,270,0]"""
        WeatherStore(context).save(city, report(values), Instant.now())
        // The hour that is over doesn't count. The US uses miles.
        assertEquals(
            listOf("55%", "Rain, next 12 h", "10 mph", "Wind"), texts(WidgetKind.RAIN, content),
        )
        Locale.setDefault(Locale.GERMANY)
        assertEquals("16 km/h", formatWind(context, 16.1))
        // From the west, so the arrow points east.
        assertEquals(
            90f, view(WidgetKind.RAIN, content).findViewById<View>(R.id.widget_wind_icon).rotation, 0f,
        )
    }

    // Torch

    private val cameras = context.getSystemService(CameraManager::class.java)

    private fun addCamera(hasFlash: Boolean) {
        val characteristics = ShadowCameraCharacteristics.newCameraCharacteristics()
        shadowOf(characteristics).set(CameraCharacteristics.FLASH_INFO_AVAILABLE, hasFlash)
        shadowOf(cameras).addCamera("0", characteristics)
    }

    @Test
    fun aPhoneWithoutAFlashHasNoTorch() {
        assertNull(Torch.camera(context))
        addCamera(hasFlash = false)
        assertNull(Torch.camera(context))
        assertEquals(listOf("No torch"), texts(WidgetKind.TORCH, WidgetContent.Plain))
    }

    @Test
    fun theTorchServiceRunsOnlyWhileTheTorchIsOn() {
        addCamera(hasFlash = true)
        place(WidgetKind.TORCH, WidgetContent.Plain)
        assertEquals(listOf("Off"), visibleTexts(shadowOf(manager).getViewFor(7)))
        tap()
        assertEquals(TorchService::class.java.name, shadowOf(context).nextStartedService.component?.className)

        val service = Robolectric.buildService(TorchService::class.java).create().startCommand(0, 1)
        // A phone reports the current state to a new listener by itself, which starts the switch.
        cameras.setTorchMode("0", false)
        ShadowLooper.idleMainLooper()
        assertTrue(shadowOf(cameras).getTorchMode("0"))
        assertTrue(Torch.isOn)
        assertNotNull(shadowOf(service.get()).lastForegroundNotification)
        assertFalse(shadowOf(service.get()).isStoppedBySelf)
        assertEquals(listOf("On"), visibleTexts(shadowOf(manager).getViewFor(7)))

        service.startCommand(0, 2)
        ShadowLooper.idleMainLooper()
        assertFalse(shadowOf(cameras).getTorchMode("0"))
        assertFalse(Torch.isOn)
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
        assertEquals(listOf("Off"), visibleTexts(shadowOf(manager).getViewFor(7)))
        service.destroy()
    }

    // Quote

    @Test
    fun theQuoteShowsItsTextAndAuthor() {
        val kind = WidgetKind.QUOTE
        assertEquals(listOf("Write your quote"), texts(kind, WidgetContent.Quote("  ")))
        assertEquals(listOf("Be kind."), texts(kind, WidgetContent.Quote("Be kind. ")))
        assertEquals(
            listOf("Be kind.", "– Me"),
            texts(kind, WidgetContent.Quote("Be kind.", "Me", QuoteFont.SERIF)),
        )
    }

    // Quick buttons

    @Test
    fun eachButtonOpensItsApp() {
        place(WidgetKind.BUTTONS, WidgetContent.Plain)
        for (button in QuickButton.entries) {
            tap(button.id)
            val started = shadowOf(context).nextStartedActivity
            assertEquals(QuickButtonActivity::class.java.name, started.component?.className)
            val activity = Robolectric.buildActivity(QuickButtonActivity::class.java, started).create()
            assertTrue(activity.get().isFinishing)
            val opened = shadowOf(activity.get()).nextStartedActivity
            val expected = when (button) {
                QuickButton.CAMERA -> MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA
                QuickButton.CALCULATOR -> Intent.ACTION_MAIN
                QuickButton.SEARCH -> SearchManager.INTENT_ACTION_GLOBAL_SEARCH
            }
            assertEquals(expected, opened.action)

            // With such an app the widget opens it itself, so that the app is closed into the widget.
            installApp(context, ComponentName("my.app", button.name)) {
                addAction(expected)
                if (button == QuickButton.CALCULATOR) addCategory(Intent.CATEGORY_APP_CALCULATOR)
            }
            place(WidgetKind.BUTTONS, WidgetContent.Plain)
            tap(button.id)
            assertEquals(expected, shadowOf(context).nextStartedActivity.action)
        }
    }
}
