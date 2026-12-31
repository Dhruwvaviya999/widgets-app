package com.example.widgets_app.widget

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetConfigTest {
    @Test
    fun everyFieldSurvivesJson() {
        val weather = WidgetContent.Weather(
            City("São Paulo", -23.5475, -46.63611, isMyLocation = true), TemperatureUnit.FAHRENHEIT,
        )
        val contents = mapOf(
            WidgetKind.ANALOG_CLOCK to WidgetContent.Clock(
                ClockStyle.NUMERALS, HourFormat.H24, showSecondHand = true, showHourMarkers = true,
            ),
            WidgetKind.DIGITAL_CLOCK to WidgetContent.Clock(ClockStyle.TALL, HourFormat.H24),
            WidgetKind.DATE to WidgetContent.Date(WeekdayStyle.FULL),
            WidgetKind.BATTERY to WidgetContent.Battery(showBluetooth = true),
            WidgetKind.WEATHER to weather,
            WidgetKind.FORECAST to weather,
            WidgetKind.GLANCE to weather,
            WidgetKind.CALENDAR to WidgetContent.Calendar(),
            WidgetKind.NOTES to WidgetContent.Notes(
                title = "Say \"hi\"",
                items = listOf(NoteItem("Milk\nand eggs", isChecked = true), NoteItem("日本")),
                isChecklist = true,
            ),
            WidgetKind.PHOTO to WidgetContent.Photo("a.webp"),
            WidgetKind.TALL_CLOCK to WidgetContent.DigitalClock(HourFormat.H24),
            WidgetKind.SHAPE_CLOCK to WidgetContent.DigitalClock(HourFormat.H12),
            WidgetKind.DATE_PILL to WidgetContent.Date(WeekdayStyle.SHORT),
            WidgetKind.BATTERY_RING to WidgetContent.Plain,
            WidgetKind.BATTERY_LEVEL to WidgetContent.Plain,
            WidgetKind.DEVICE to WidgetContent.Device(DeviceInfo.ANDROID),
            WidgetKind.WEATHER_PILL to weather,
            WidgetKind.SUN to weather,
            WidgetKind.UV to weather,
            WidgetKind.AIR to weather,
            WidgetKind.MONTH to WidgetContent.Plain,
            WidgetKind.CONTACT to WidgetContent.Contact("Alex", "+91 123"),
            WidgetKind.APP to WidgetContent.App("a.b/a.b.C"),
            WidgetKind.WORLD_CLOCK to WidgetContent.WorldClock(listOf("Asia/Kolkata"), HourFormat.H12),
            WidgetKind.ALARM to WidgetContent.Alarm(),
            WidgetKind.MOON to WidgetContent.Plain,
            WidgetKind.RAIN to weather,
            WidgetKind.COUNTDOWN to WidgetContent.Countdown("Goa", LocalDate.of(2027, 2, 3), true),
            WidgetKind.YEAR to WidgetContent.Plain,
            WidgetKind.COUNTER to WidgetContent.Counter(
                "Water", goal = 5, count = 7, day = LocalDate.of(2026, 12, 23), resetsDaily = false,
            ),
            WidgetKind.QUOTE to WidgetContent.Quote("One\ntwo", "Me", QuoteFont.SCRIPT),
            WidgetKind.TORCH to WidgetContent.Plain,
            WidgetKind.LOCK to WidgetContent.Plain,
            WidgetKind.BUTTONS to WidgetContent.Plain,
            WidgetKind.SEARCH_BAR to WidgetContent.Plain,
            WidgetKind.DOCK to WidgetContent.Dock(listOf("a.b/a.b.C", "d.e/.F")),
            WidgetKind.TIMETABLE to WidgetContent.Timetable(
                listOf(
                    TimetableEntry(
                        "Maths", setOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY),
                        LocalTime.of(9, 0), LocalTime.of(23, 59),
                    ),
                ),
            ),
            WidgetKind.HABIT to WidgetContent.Habit(
                "Run", setOf(LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 22)),
            ),
            WidgetKind.QR to WidgetContent.Qr(
                QrType.WIFI, "Home", "https://a.b", "a@b", "Me", "My \"net\"", " p;w ",
            ),
            WidgetKind.ALBUM to WidgetContent.Album(listOf("a.webp", "b.webp"), AlbumInterval.DAY, taps = 1),
            WidgetKind.PHOTO_CLOCK to WidgetContent.PhotoClock("a.webp", HourFormat.H12),
            WidgetKind.STOPWATCH to WidgetContent.Stopwatch(5_000, StopwatchMoment(1_798_000_000_000, 9_000, 3)),
            WidgetKind.WEATHER_GRAPH to weather,
            WidgetKind.STOCK to WidgetContent.Stock(
                Instrument("FUTURE|GOLD", "GOLD", "Gold", StockMarket.MCX), StockRange.HALF_YEAR,
            ),
            WidgetKind.CLOCK_CALENDAR to WidgetContent.Clock(ClockStyle.SCRIPT, HourFormat.H12, showSecondHand = true),
            WidgetKind.DAY_CLOCK to WidgetContent.DigitalClock(HourFormat.H12),
            WidgetKind.FACE_CLOCK to WidgetContent.DigitalClock(HourFormat.H12),
            WidgetKind.TIME_PILL to WidgetContent.DigitalClock(HourFormat.H12),
            WidgetKind.THREE_DAYS to WidgetContent.Plain,
            WidgetKind.MUSIC_CARD to WidgetContent.Music(),
            WidgetKind.MUSIC_PHOTO to WidgetContent.Music(),
            WidgetKind.MUSIC_WAVE to WidgetContent.Music(),
            WidgetKind.MUSIC_DISC to WidgetContent.Music(),
            WidgetKind.MUSIC_PILL to WidgetContent.Music(),
            WidgetKind.SOUND_MODES to WidgetContent.Plain,
            WidgetKind.VOLUME to WidgetContent.Plain,
            WidgetKind.SOUND_SWITCH to WidgetContent.Plain,
            WidgetKind.GAUGES to WidgetContent.Plain,
            WidgetKind.EARBUDS to WidgetContent.Earbuds(),
            WidgetKind.DICE to WidgetContent.Dice(3),
        )
        assertEquals(WidgetKind.entries.toSet(), contents.keys)
        contents.forEach { (kind, content) ->
            val config = WidgetConfig(
                palette = WidgetPalette.OCEAN,
                mode = ColorMode.DARK,
                shape = WidgetShape.ROUNDED_RECTANGLE,
                cornerRadiusDp = 7,
                backgroundOpacity = 42,
                content = content,
            )
            assertEquals(config, WidgetConfig.fromJson(kind, config.toJson()))
        }
    }

    /** The clock with hands can't be given digits, and the other way round; the one with the calendar can. */
    @Test
    fun aClockOnlyTakesTheStylesOfItsKind() {
        val digits = WidgetConfig.fromJson(WidgetKind.ANALOG_CLOCK, """{"content":{"style":"SCRIPT"}}""")
        assertEquals(ClockStyle.FADED, (digits.content as WidgetContent.Clock).style)
        val hands = WidgetConfig.fromJson(WidgetKind.DIGITAL_CLOCK, """{"content":{"style":"MINIMAL"}}""")
        assertEquals(ClockStyle.STACK, (hands.content as WidgetContent.Clock).style)
        val calendar = WidgetConfig.fromJson(WidgetKind.CLOCK_CALENDAR, """{"content":{"style":"MINIMAL"}}""")
        assertEquals(ClockStyle.MINIMAL, (calendar.content as WidgetContent.Clock).style)
    }

    @Test
    fun missingOrBrokenJsonGivesTheDefaults() {
        WidgetKind.entries.forEach { kind ->
            listOf(null, "", "not json", "{}").forEach {
                assertEquals(kind.defaultConfig, WidgetConfig.fromJson(kind, it))
            }
        }
    }

    @Test
    fun unknownAndOutOfRangeValuesAreRepaired() {
        val json = """{"palette":"GONE","shape":"PILL","cornerRadiusDp":9999,"backgroundOpacity":-5}"""
        val expected = WidgetKind.DATE.defaultConfig.copy(
            shape = WidgetShape.PILL,
            cornerRadiusDp = WidgetConfig.MAX_CORNER_RADIUS_DP,
            backgroundOpacity = 0,
        )
        assertEquals(expected, WidgetConfig.fromJson(WidgetKind.DATE, json))
    }

    @Test
    fun brokenEntriesAndDaysAreLeftOut() {
        val timetable = """{"content":{"entries":[{"title":"A","days":[1,9],"start":"09:00","end":"10:00"},
            {"title":"B","days":[1],"start":"10:00","end":"09:00"},
            {"title":"C","days":[],"start":"09:00","end":"10:00"},
            {"title":"D","days":[1],"start":"nine","end":"10:00"}, 5]}}"""
        val entry = TimetableEntry(
            "A", setOf(DayOfWeek.MONDAY), LocalTime.of(9, 0), LocalTime.of(10, 0),
        )
        assertEquals(
            WidgetContent.Timetable(listOf(entry)),
            WidgetConfig.fromJson(WidgetKind.TIMETABLE, timetable).content,
        )
        val habit = """{"content":{"title":"Run","done":["x",20000,99999999999999]}}"""
        assertEquals(
            WidgetContent.Habit("Run", setOf(LocalDate.ofEpochDay(20000))),
            WidgetConfig.fromJson(WidgetKind.HABIT, habit).content,
        )
    }

    @Test
    fun palettesFromOlderVersionsBecomeTheWallpaperPalette() {
        listOf("PRIMARY", "SECONDARY", "TERTIARY", "VIVID", "NEUTRAL").forEach {
            val config = WidgetConfig.fromJson(WidgetKind.DATE, """{"palette":"$it"}""")
            assertEquals(WidgetPalette.WALLPAPER, config.palette)
        }
    }
}
