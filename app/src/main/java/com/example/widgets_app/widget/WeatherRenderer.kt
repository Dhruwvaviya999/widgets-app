package com.example.widgets_app.widget

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import com.example.widgets_app.R
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min

private const val NO_TEMPERATURE = "–°"

/**
 * The current temperature at the top right and the condition at the bottom left, along the diagonal of
 * the pill. The places are those of Google's widget.
 */
internal fun RemoteViews.bindWeather(
    context: Context,
    content: WidgetContent.Weather,
    shape: WidgetShape,
    colors: PaletteColors,
    size: SizeF,
) {
    val now = Instant.now()
    val report = content.city?.let { WeatherStore(context).load(it) }?.asOf(now)
    // Both also fit in a circle, and so in the other shapes.
    val fill = if (shape == WidgetShape.PILL) 1f else shape.innerDiameter
    val side = fill * min(size.width, size.height)
    val left = (size.width - side) / 2
    val top = (size.height - side) / 2
    val stage = Stage(context, this, size)

    val condition = report?.condition ?: WeatherCondition.PARTLY_CLOUDY
    stage.picture(
        Box.square(left + 0.325f * side, top + 0.69f * side, 0.33f * side),
        // The one in the gallery is there to show what the widget looks like, also in the evening.
        if (report == null || content.city == City.SAMPLE) condition.picture(isDay = true) else report.picture(now),
    )
    val textBox = Box(left + 0.29f * side, top + 0.14f * side, 0.6f * side, 0.4f * side)
    if (content.city == null) {
        stage.text(textBox, context.getString(R.string.city_choose), 0.13f * side, colors.highlight, lines = 2)
        return
    }
    val temperature = report?.let { content.unit.format(it.temperature) } ?: NO_TEMPERATURE
    stage.text(
        textBox,
        temperature,
        0.325f * side,
        colors.highlight,
        // Without a report the picture is only decoration.
        label = report?.let { "$temperature, ${context.getString(condition.label)}" },
    )
}

/** Current conditions, the next hours if there is room, and the next days if there is more. */
internal fun RemoteViews.bindForecast(
    context: Context,
    content: WidgetContent.Weather,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
) {
    val now = Instant.now()
    val report = content.city?.let { WeatherStore(context).load(it) }?.asOf(now)

    // Large corners cut into the content, so they need more padding.
    val padding = 10f + 0.15f * config.cornerRadiusDp
    val body = R.id.widget_forecast_body
    for (side in listOf(
        RemoteViews.MARGIN_START, RemoteViews.MARGIN_TOP, RemoteViews.MARGIN_END, RemoteViews.MARGIN_BOTTOM,
    )) {
        setViewLayoutMargin(body, side, padding, COMPLEX_UNIT_DIP)
    }
    val width = size.width - 2 * padding
    val height = size.height - 2 * padding
    val scale = min(width / 300f, height / HEADER_HEIGHT).coerceIn(0.7f, 1.25f)

    bindIcon(context, report, 42f * scale, colors.highlight)
    setText(
        R.id.widget_temperature,
        report?.let { content.unit.format(it.temperature) } ?: NO_TEMPERATURE,
        36f * scale,
        colors.content,
    )
    setText(R.id.widget_city, content.city?.name.orEmpty(), 16f * scale, colors.content)
    setText(
        R.id.widget_condition,
        report?.let { describe(context, it, content.unit, now) }
            ?: context.getString(R.string.weather_none),
        13f * scale,
        colors.contentVariant,
    )
    show(R.id.widget_temperature, content.city != null)
    show(R.id.widget_city, content.city != null)
    show(R.id.widget_condition, content.city != null)
    bindCityPrompt(context, content.city, 18f * scale, colors.content)

    val afterHeader = height - HEADER_HEIGHT * scale
    val hours = report?.hoursFrom(now).orEmpty()
        .take((width / (44f * scale)).toInt().coerceIn(3, 8))
    val showHours = hours.isNotEmpty() && afterHeader >= HOURS_HEIGHT * scale
    show(R.id.widget_hourly, showHours)
    removeAllViews(R.id.widget_hourly)
    if (showHours) {
        val pattern = if (DateFormat.is24HourFormat(context)) "HH" else "h a"
        val formatter = DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
        hours.forEachIndexed { index, hour ->
            val label = if (index == 0) context.getString(R.string.weather_now)
            else formatter.format(hour.time.atOffset(report!!.offset))
            val item = RemoteViews(context.packageName, R.layout.widget_forecast_hour)
            item.setText(R.id.widget_hour, label, 11f * scale, colors.contentVariant)
            item.setIcon(context, R.id.widget_hour_icon, hour.condition, hour.isDay, 24f * scale, colors.highlight)
            item.setText(
                R.id.widget_hour_temperature, content.unit.format(hour.temperature), 14f * scale, colors.content,
            )
            addView(R.id.widget_hourly, item)
        }
    }

    val afterHours = afterHeader - HOURS_HEIGHT * scale
    val days = report?.daysAfter(now).orEmpty()
        .take((afterHours / (DAY_HEIGHT * scale)).toInt().coerceAtLeast(0))
    // A single day isn't worth the space.
    val showDays = showHours && days.size >= 2
    show(R.id.widget_daily, showDays)
    removeAllViews(R.id.widget_daily)
    if (showDays) {
        val formatter = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
        val rowHeight = min(afterHours / days.size, 1.4f * DAY_HEIGHT * scale)
        for (day in days) {
            val item = RemoteViews(context.packageName, R.layout.widget_forecast_day)
            item.setViewLayoutHeight(R.id.widget_day_row, rowHeight, COMPLEX_UNIT_DIP)
            item.setText(R.id.widget_weekday, formatter.format(day.date), 14f * scale, colors.content)
            item.setIcon(context, R.id.widget_day_icon, day.condition, true, 22f * scale, colors.highlight)
            item.setText(R.id.widget_high_low, content.unit.range(day), 14f * scale, colors.content)
            addView(R.id.widget_daily, item)
        }
    }
}

// Heights in dp at scale 1, including the space between the parts.
private const val HEADER_HEIGHT = 50f
private const val HOURS_HEIGHT = 78f
private const val DAY_HEIGHT = 27f

/** The date, and the weather below it. */
internal fun RemoteViews.bindGlance(
    context: Context,
    content: WidgetContent.Weather,
    colors: PaletteColors,
    size: SizeF,
) {
    val report = content.city?.let { WeatherStore(context).load(it) }?.asOf(Instant.now())
    val dateSize = min(0.32f * size.height, size.width / 8f).coerceAtMost(40f)
    val weatherSize = 0.72f * dateSize

    val format = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEMMMd")
    setCharSequence(R.id.widget_date, "setFormat12Hour", format)
    setCharSequence(R.id.widget_date, "setFormat24Hour", format)
    setTextViewTextSize(R.id.widget_date, COMPLEX_UNIT_DIP, dateSize)
    setColor(R.id.widget_date, "setTextColor", colors.content)

    bindIcon(context, report, 1.3f * weatherSize, colors.content)
    setText(
        R.id.widget_temperature,
        report?.let {
            "${content.unit.format(it.temperature)} · ${context.getString(it.condition.label)}"
        } ?: context.getString(R.string.weather_none),
        weatherSize,
        colors.content,
    )
    show(R.id.widget_temperature, content.city != null)
    bindCityPrompt(context, content.city, weatherSize, colors.content)
}

internal fun describe(
    context: Context,
    report: WeatherReport,
    unit: TemperatureUnit,
    now: Instant,
): String {
    // Offline for a while: say how old this is instead of presenting it as the current weather.
    if (report.isOlderThan(Duration.ofHours(2), now)) {
        val time = DateUtils.formatSameDayTime(
            report.fetchedAt.toEpochMilli(),
            now.toEpochMilli(),
            java.text.DateFormat.SHORT,
            java.text.DateFormat.SHORT,
        )
        return context.getString(R.string.weather_updated, time)
    }
    return listOfNotNull(
        context.getString(report.condition.label), report.today(now)?.let(unit::range),
    ).joinToString(" · ")
}

private fun TemperatureUnit.range(day: DayForecast) = "${format(day.high)} / ${format(day.low)}"

internal fun RemoteViews.bindIcon(
    context: Context,
    report: WeatherReport?,
    size: Float,
    @ColorRes color: Int,
) {
    val id = R.id.widget_weather_icon
    setIcon(
        context, id, report?.condition ?: WeatherCondition.PARTLY_CLOUDY, report?.isDay ?: true, size, color,
    )
    // Without a report the icon is only decoration.
    if (report == null) setContentDescription(id, null)
}

private fun RemoteViews.bindCityPrompt(context: Context, city: City?, size: Float, @ColorRes color: Int) {
    setText(R.id.widget_city_prompt, context.getString(R.string.city_choose), size, color)
    show(R.id.widget_city_prompt, city == null)
}

private fun RemoteViews.setIcon(
    context: Context,
    id: Int,
    condition: WeatherCondition,
    isDay: Boolean,
    size: Float,
    @ColorRes color: Int,
) {
    setImageViewResource(id, condition.icon(isDay))
    setContentDescription(id, context.getString(condition.label))
    setViewLayoutWidth(id, size, COMPLEX_UNIT_DIP)
    setViewLayoutHeight(id, size, COMPLEX_UNIT_DIP)
    setColorStateList(id, "setImageTintList", color)
}
