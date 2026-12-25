package com.example.widgets_app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.SizeF
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import com.example.widgets_app.R
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

enum class WidgetGroup(@get:StringRes val title: Int) {
    CLOCK(R.string.group_clock),
    WEATHER(R.string.group_weather),
    MARKET(R.string.group_market),
    PHONE(R.string.group_phone),
    PLANNING(R.string.group_planning),
    SHORTCUTS(R.string.group_shortcuts),
}

enum class WidgetKind(
    @get:StringRes val title: Int,
    @get:StringRes val description: Int,
    @get:LayoutRes val layout: Int,
    val provider: Class<out BaseWidgetProvider>,
    val defaultConfig: WidgetConfig,
    /** What the gallery and the widget picker show. */
    val previewConfig: WidgetConfig = defaultConfig,
    /** The section of the gallery. */
    val group: WidgetGroup = WidgetGroup.CLOCK,
    /** False if the content fills the widget and only fits in a rounded rectangle. */
    val hasShapes: Boolean = true,
    /** Set for widgets that [RefreshWorker] has to redraw. */
    val needsRefresh: Boolean = false,
    private val defaultWidthDp: Float = 160f,
    private val defaultHeightDp: Float = 160f,
) {
    ANALOG_CLOCK(
        title = R.string.widget_analog_clock,
        description = R.string.widget_analog_clock_description,
        layout = R.layout.widget_analog_clock,
        provider = AnalogClockWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.COOKIE_9,
            content = WidgetContent.AnalogClock(),
        ),
    ),
    DIGITAL_CLOCK(
        title = R.string.widget_digital_clock,
        description = R.string.widget_digital_clock_description,
        layout = R.layout.widget_digital_clock,
        provider = DigitalClockWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.COOKIE_4,
            content = WidgetContent.DigitalClock(),
        ),
    ),
    DATE(
        title = R.string.widget_date,
        description = R.string.widget_date_description,
        layout = R.layout.widget_date,
        provider = DateWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.SUNNY,
            content = WidgetContent.Date(),
        ),
    ),
    BATTERY(
        title = R.string.widget_battery,
        description = R.string.widget_battery_description,
        layout = R.layout.widget_battery,
        provider = BatteryWidgetProvider::class.java,
        group = WidgetGroup.PHONE,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Battery(),
        ),
        hasShapes = false,
        needsRefresh = true,
        defaultWidthDp = 240f,
        defaultHeightDp = 80f,
    ),
    WEATHER(
        title = R.string.widget_weather,
        description = R.string.widget_weather_description,
        layout = R.layout.widget_weather,
        provider = WeatherWidgetProvider::class.java,
        group = WidgetGroup.WEATHER,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.PILL,
            content = WidgetContent.Weather(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.PILL,
            content = WidgetContent.Weather(City.SAMPLE),
        ),
        needsRefresh = true,
    ),
    FORECAST(
        title = R.string.widget_forecast,
        description = R.string.widget_forecast_description,
        layout = R.layout.widget_forecast,
        provider = ForecastWidgetProvider::class.java,
        group = WidgetGroup.WEATHER,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Weather(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Weather(City.SAMPLE),
        ),
        hasShapes = false,
        needsRefresh = true,
        defaultWidthDp = 320f,
        defaultHeightDp = 170f,
    ),
    GLANCE(
        title = R.string.widget_glance,
        description = R.string.widget_glance_description,
        layout = R.layout.widget_glance,
        provider = GlanceWidgetProvider::class.java,
        group = WidgetGroup.WEATHER,
        // Directly on the wallpaper, in the light text of the dark mode.
        defaultConfig = WidgetConfig(
            mode = ColorMode.DARK,
            shape = WidgetShape.ROUNDED_RECTANGLE,
            backgroundOpacity = 0,
            content = WidgetContent.Weather(),
        ),
        previewConfig = WidgetConfig(
            mode = ColorMode.DARK,
            shape = WidgetShape.ROUNDED_RECTANGLE,
            backgroundOpacity = 0,
            content = WidgetContent.Weather(City.SAMPLE),
        ),
        hasShapes = false,
        needsRefresh = true,
        defaultWidthDp = 280f,
        defaultHeightDp = 90f,
    ),
    CALENDAR(
        title = R.string.widget_calendar,
        description = R.string.widget_calendar_description,
        layout = R.layout.widget_calendar,
        provider = CalendarWidgetProvider::class.java,
        group = WidgetGroup.PLANNING,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Calendar(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Calendar(isSample = true),
        ),
        hasShapes = false,
        needsRefresh = true,
        defaultWidthDp = 240f,
        defaultHeightDp = 180f,
    ),
    NOTES(
        title = R.string.widget_notes,
        description = R.string.widget_notes_description,
        layout = R.layout.widget_notes,
        provider = NotesWidgetProvider::class.java,
        group = WidgetGroup.PLANNING,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Notes(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Notes(
                title = "Shopping",
                items = listOf(
                    NoteItem("Coffee", isChecked = true),
                    NoteItem("Bread"),
                    NoteItem("Tomatoes"),
                    NoteItem("Flowers"),
                ),
                isChecklist = true,
            ),
        ),
        hasShapes = false,
        defaultWidthDp = 180f,
        defaultHeightDp = 180f,
    ),
    PHOTO(
        title = R.string.widget_photo,
        description = R.string.widget_photo_description,
        layout = R.layout.widget_photo,
        provider = PhotoWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.CLOVER_4,
            content = WidgetContent.Photo(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.CLOVER_4,
            content = WidgetContent.Photo(PhotoStore.SAMPLE),
        ),
        group = WidgetGroup.SHORTCUTS,
    ),
    TALL_CLOCK(
        title = R.string.widget_tall_clock,
        description = R.string.widget_tall_clock_description,
        layout = R.layout.widget_tall_clock,
        provider = TallClockWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.DigitalClock(),
        ),
        group = WidgetGroup.CLOCK,
    ),
    SHAPE_CLOCK(
        title = R.string.widget_shape_clock,
        description = R.string.widget_shape_clock_description,
        layout = R.layout.widget_shape_clock,
        provider = ShapeClockWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.DigitalClock(),
        ),
        group = WidgetGroup.CLOCK,
        defaultHeightDp = 200f,
    ),
    DATE_PILL(
        title = R.string.widget_date_pill,
        description = R.string.widget_date_pill_description,
        layout = R.layout.widget_badge,
        provider = DatePillWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            cornerRadiusDp = 48,
            content = WidgetContent.Date(WeekdayStyle.FULL),
        ),
        group = WidgetGroup.CLOCK,
        hasShapes = false,
        defaultWidthDp = 180f,
        defaultHeightDp = 72f,
    ),
    BATTERY_RING(
        title = R.string.widget_battery_ring,
        description = R.string.widget_battery_ring_description,
        layout = R.layout.widget_battery_ring,
        provider = BatteryRingWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.COOKIE_12,
            content = WidgetContent.Plain,
        ),
        group = WidgetGroup.PHONE,
        needsRefresh = true,
    ),
    BATTERY_LEVEL(
        title = R.string.widget_battery_level,
        description = R.string.widget_battery_level_description,
        layout = R.layout.widget_battery_level,
        provider = BatteryLevelWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Plain,
        ),
        group = WidgetGroup.PHONE,
        hasShapes = false,
        needsRefresh = true,
    ),
    DEVICE(
        title = R.string.widget_device,
        description = R.string.widget_device_description,
        layout = R.layout.widget_badge,
        provider = DeviceWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            cornerRadiusDp = 48,
            content = WidgetContent.Device(),
        ),
        group = WidgetGroup.PHONE,
        hasShapes = false,
        needsRefresh = true,
        defaultWidthDp = 200f,
        defaultHeightDp = 72f,
    ),
    WEATHER_PILL(
        title = R.string.widget_weather_pill,
        description = R.string.widget_weather_pill_description,
        layout = R.layout.widget_badge,
        provider = WeatherPillWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            cornerRadiusDp = 48,
            content = WidgetContent.Weather(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            cornerRadiusDp = 48,
            content = WidgetContent.Weather(City.SAMPLE),
        ),
        group = WidgetGroup.WEATHER,
        hasShapes = false,
        needsRefresh = true,
        defaultWidthDp = 280f,
        defaultHeightDp = 72f,
    ),
    SUN(
        title = R.string.widget_sun,
        description = R.string.widget_sun_description,
        layout = R.layout.widget_sun,
        provider = SunWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Weather(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Weather(City.SAMPLE),
        ),
        group = WidgetGroup.WEATHER,
        hasShapes = false,
        needsRefresh = true,
    ),
    UV(
        title = R.string.widget_uv,
        description = R.string.widget_uv_description,
        layout = R.layout.widget_level,
        provider = UvWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Weather(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Weather(City.SAMPLE),
        ),
        group = WidgetGroup.WEATHER,
        hasShapes = false,
        needsRefresh = true,
    ),
    AIR(
        title = R.string.widget_air,
        description = R.string.widget_air_description,
        layout = R.layout.widget_level,
        provider = AirWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Weather(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Weather(City.SAMPLE),
        ),
        group = WidgetGroup.WEATHER,
        hasShapes = false,
        needsRefresh = true,
    ),
    MONTH(
        title = R.string.widget_month,
        description = R.string.widget_month_description,
        layout = R.layout.widget_month,
        provider = MonthWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Plain,
        ),
        group = WidgetGroup.PLANNING,
        hasShapes = false,
        needsRefresh = true,
        defaultWidthDp = 200f,
        defaultHeightDp = 200f,
    ),
    CONTACT(
        title = R.string.widget_contact,
        description = R.string.widget_contact_description,
        layout = R.layout.widget_badge,
        provider = ContactWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            cornerRadiusDp = 48,
            content = WidgetContent.Contact(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            cornerRadiusDp = 48,
            content = WidgetContent.Contact("Alex"),
        ),
        group = WidgetGroup.SHORTCUTS,
        hasShapes = false,
        defaultWidthDp = 180f,
        defaultHeightDp = 72f,
    ),
    APP(
        title = R.string.widget_app,
        description = R.string.widget_app_description,
        layout = R.layout.widget_badge,
        provider = AppWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            cornerRadiusDp = 48,
            content = WidgetContent.App(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            cornerRadiusDp = 48,
            content = WidgetContent.App(AppShortcut.SAMPLE),
        ),
        group = WidgetGroup.SHORTCUTS,
        hasShapes = false,
        defaultWidthDp = 180f,
        defaultHeightDp = 72f,
    ),
    WORLD_CLOCK(
        title = R.string.widget_world_clock,
        description = R.string.widget_world_clock_description,
        layout = R.layout.widget_world_clock,
        provider = WorldClockWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.WorldClock(),
        ),
        group = WidgetGroup.CLOCK,
        hasShapes = false,
        defaultWidthDp = 240f,
        defaultHeightDp = 160f,
    ),
    ALARM(
        title = R.string.widget_alarm,
        description = R.string.widget_alarm_description,
        layout = R.layout.widget_badge,
        provider = AlarmWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            cornerRadiusDp = 48,
            content = WidgetContent.Alarm(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            cornerRadiusDp = 48,
            content = WidgetContent.Alarm(isSample = true),
        ),
        group = WidgetGroup.CLOCK,
        hasShapes = false,
        needsRefresh = true,
        defaultWidthDp = 180f,
        defaultHeightDp = 72f,
    ),
    MOON(
        title = R.string.widget_moon,
        description = R.string.widget_moon_description,
        layout = R.layout.widget_moon,
        provider = MoonWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.COOKIE_12,
            content = WidgetContent.Plain,
        ),
        group = WidgetGroup.WEATHER,
        needsRefresh = true,
    ),
    RAIN(
        title = R.string.widget_rain,
        description = R.string.widget_rain_description,
        layout = R.layout.widget_rain,
        provider = RainWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Weather(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Weather(City.SAMPLE),
        ),
        group = WidgetGroup.WEATHER,
        hasShapes = false,
        needsRefresh = true,
    ),
    COUNTDOWN(
        title = R.string.widget_countdown,
        description = R.string.widget_countdown_description,
        layout = R.layout.widget_countdown,
        provider = CountdownWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.CLOVER_8,
            content = WidgetContent.Countdown(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.CLOVER_8,
            content = WidgetContent.Countdown(
                title = "New Year", date = LocalDate.of(2000, 1, 1), repeatsYearly = true,
            ),
        ),
        group = WidgetGroup.PLANNING,
        needsRefresh = true,
    ),
    YEAR(
        title = R.string.widget_year,
        description = R.string.widget_year_description,
        layout = R.layout.widget_year,
        provider = YearWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Plain,
        ),
        group = WidgetGroup.PLANNING,
        hasShapes = false,
        needsRefresh = true,
        defaultWidthDp = 240f,
        defaultHeightDp = 160f,
    ),
    COUNTER(
        title = R.string.widget_counter,
        description = R.string.widget_counter_description,
        layout = R.layout.widget_counter,
        provider = CounterWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.COOKIE_9,
            content = WidgetContent.Counter(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.COOKIE_9,
            content = WidgetContent.Counter(
                title = "Water", count = 5, resetsDaily = false,
            ),
        ),
        group = WidgetGroup.PLANNING,
        needsRefresh = true,
    ),
    QUOTE(
        title = R.string.widget_quote,
        description = R.string.widget_quote_description,
        layout = R.layout.widget_quote,
        provider = QuoteWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Quote(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Quote("Small steps, every day.", font = QuoteFont.SERIF),
        ),
        group = WidgetGroup.PLANNING,
        hasShapes = false,
        defaultWidthDp = 240f,
        defaultHeightDp = 150f,
    ),
    TORCH(
        title = R.string.widget_torch,
        description = R.string.widget_torch_description,
        layout = R.layout.widget_torch,
        provider = TorchWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.SUNNY,
            content = WidgetContent.Plain,
        ),
        group = WidgetGroup.SHORTCUTS,
        defaultWidthDp = 110f,
        defaultHeightDp = 110f,
    ),
    BUTTONS(
        title = R.string.widget_buttons,
        description = R.string.widget_buttons_description,
        layout = R.layout.widget_buttons,
        provider = ButtonsWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            cornerRadiusDp = 48,
            content = WidgetContent.Plain,
        ),
        group = WidgetGroup.SHORTCUTS,
        hasShapes = false,
        defaultWidthDp = 240f,
        defaultHeightDp = 80f,
    ),
    DOCK(
        title = R.string.widget_dock,
        description = R.string.widget_dock_description,
        layout = R.layout.widget_dock,
        provider = DockWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            cornerRadiusDp = 48,
            content = WidgetContent.Dock(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            cornerRadiusDp = 48,
            content = WidgetContent.Dock(isSample = true),
        ),
        group = WidgetGroup.SHORTCUTS,
        hasShapes = false,
        defaultWidthDp = 320f,
        defaultHeightDp = 80f,
    ),
    TIMETABLE(
        title = R.string.widget_timetable,
        description = R.string.widget_timetable_description,
        layout = R.layout.widget_timetable,
        provider = TimetableWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Timetable(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Timetable(
                listOf("Maths" to 9, "Physics" to 11, "Lunch" to 13, "Football" to 17, "Reading" to 21)
                    .map { (title, hour) ->
                        TimetableEntry(
                            title,
                            DayOfWeek.entries.toSet(),
                            LocalTime.of(hour, 0),
                            LocalTime.of(hour + 1, 30),
                        )
                    },
            ),
        ),
        group = WidgetGroup.PLANNING,
        hasShapes = false,
        needsRefresh = true,
        defaultWidthDp = 200f,
        defaultHeightDp = 180f,
    ),
    HABIT(
        title = R.string.widget_habit,
        description = R.string.widget_habit_description,
        layout = R.layout.widget_habit,
        provider = HabitWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Habit(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Habit(
                title = "Exercise",
                // The last days, but not today.
                done = (1L..4L).mapTo(mutableSetOf()) { LocalDate.now().minusDays(it) },
            ),
        ),
        group = WidgetGroup.PLANNING,
        hasShapes = false,
        needsRefresh = true,
        defaultWidthDp = 280f,
        defaultHeightDp = 110f,
    ),
    QR(
        title = R.string.widget_qr,
        description = R.string.widget_qr_description,
        layout = R.layout.widget_qr,
        provider = QrWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Qr(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Qr(label = "My link", text = "https://example.com"),
        ),
        group = WidgetGroup.SHORTCUTS,
        hasShapes = false,
        defaultWidthDp = 170f,
        defaultHeightDp = 180f,
    ),
    ALBUM(
        title = R.string.widget_album,
        description = R.string.widget_album_description,
        layout = R.layout.widget_photo,
        provider = AlbumWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Album(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Album(listOf(PhotoStore.SAMPLE)),
        ),
        group = WidgetGroup.SHORTCUTS,
        needsRefresh = true,
        defaultWidthDp = 200f,
    ),
    PHOTO_CLOCK(
        title = R.string.widget_photo_clock,
        description = R.string.widget_photo_clock_description,
        layout = R.layout.widget_photo_clock,
        provider = PhotoClockWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.PhotoClock(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.PhotoClock(PhotoStore.SAMPLE),
        ),
        group = WidgetGroup.CLOCK,
        defaultWidthDp = 200f,
    ),
    STOPWATCH(
        title = R.string.widget_stopwatch,
        description = R.string.widget_stopwatch_description,
        layout = R.layout.widget_stopwatch,
        provider = StopwatchWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.COOKIE_12,
            content = WidgetContent.Stopwatch(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.COOKIE_12,
            content = WidgetContent.Stopwatch(elapsed = 754_000),
        ),
        group = WidgetGroup.CLOCK,
    ),
    WEATHER_GRAPH(
        title = R.string.widget_weather_graph,
        description = R.string.widget_weather_graph_description,
        layout = R.layout.widget_weather_graph,
        provider = WeatherGraphWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Weather(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Weather(City.SAMPLE),
        ),
        group = WidgetGroup.WEATHER,
        hasShapes = false,
        needsRefresh = true,
        defaultWidthDp = 320f,
        defaultHeightDp = 170f,
    ),
    STOCK(
        title = R.string.widget_stock,
        description = R.string.widget_stock_description,
        layout = R.layout.widget_stock,
        provider = StockWidgetProvider::class.java,
        defaultConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Stock(),
        ),
        previewConfig = WidgetConfig(
            shape = WidgetShape.ROUNDED_RECTANGLE,
            content = WidgetContent.Stock(Instrument.SAMPLE),
        ),
        group = WidgetGroup.MARKET,
        hasShapes = false,
        needsRefresh = true,
        defaultWidthDp = 320f,
        defaultHeightDp = 180f,
    );

    val defaultSize get() = SizeF(defaultWidthDp, defaultHeightDp)

    fun component(context: Context) = ComponentName(context, provider)

    companion object {
        /** Null if [appWidgetId] doesn't exist or belongs to another app. */
        fun of(context: Context, appWidgetId: Int): WidgetKind? {
            val provider =
                AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)?.provider
            return entries.firstOrNull { it.component(context) == provider }
        }
    }
}
