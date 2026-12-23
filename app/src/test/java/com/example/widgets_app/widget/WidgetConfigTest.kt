package com.example.widgets_app.widget

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetConfigTest {
    @Test
    fun everyFieldSurvivesJson() {
        val weather = WidgetContent.Weather(
            City("São Paulo", -23.5475, -46.63611, isMyLocation = true), TemperatureUnit.FAHRENHEIT,
        )
        val contents = mapOf(
            WidgetKind.ANALOG_CLOCK to WidgetContent.AnalogClock(
                showSecondHand = true, showHourMarkers = true,
            ),
            WidgetKind.DIGITAL_CLOCK to WidgetContent.DigitalClock(HourFormat.H24),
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
            WidgetKind.BUTTONS to WidgetContent.Plain,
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
    fun palettesFromOlderVersionsBecomeTheWallpaperPalette() {
        listOf("PRIMARY", "SECONDARY", "TERTIARY", "VIVID", "NEUTRAL").forEach {
            val config = WidgetConfig.fromJson(WidgetKind.DATE, """{"palette":"$it"}""")
            assertEquals(WidgetPalette.WALLPAPER, config.palette)
        }
    }
}
