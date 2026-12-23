package com.example.widgets_app.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.SizeF
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import com.example.widgets_app.R

enum class WidgetKind(
    @get:StringRes val title: Int,
    @get:StringRes val description: Int,
    @get:LayoutRes val layout: Int,
    val provider: Class<out BaseWidgetProvider>,
    val defaultConfig: WidgetConfig,
    /** What the gallery and the widget picker show. */
    val previewConfig: WidgetConfig = defaultConfig,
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
        // Directly on the wallpaper, in the light text of the mono palette's dark mode.
        defaultConfig = WidgetConfig(
            palette = WidgetPalette.MONO,
            mode = ColorMode.DARK,
            shape = WidgetShape.ROUNDED_RECTANGLE,
            backgroundOpacity = 0,
            content = WidgetContent.Weather(),
        ),
        previewConfig = WidgetConfig(
            palette = WidgetPalette.MONO,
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
