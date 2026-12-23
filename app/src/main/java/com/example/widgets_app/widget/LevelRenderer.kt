package com.example.widgets_app.widget

import android.content.Context
import android.text.format.DateFormat
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

private val MAX_AIR_AGE: Duration = Duration.ofHours(12)

internal fun RemoteViews.bindUv(
    context: Context, content: WidgetContent.Weather, config: WidgetConfig, colors: PaletteColors, size: SizeF,
) {
    val report = content.city?.let { WeatherStore(context).load(it) }
    val now = Instant.now()
    val value = report?.hoursFrom(now)?.firstOrNull()?.takeIf { it.time <= now }?.uvIndex
    bindLevel(
        context, content.city, R.string.widget_uv, value?.let { uvLevel(it.roundToInt()) }, config, colors, size,
    )
}

internal fun RemoteViews.bindAir(
    context: Context, content: WidgetContent.Weather, config: WidgetConfig, colors: PaletteColors, size: SizeF,
) {
    val report = content.city?.let { AirStore(context).load(it) }
        ?.takeIf { !it.isOlderThan(MAX_AIR_AGE, Instant.now()) }
    bindLevel(
        context, content.city, R.string.widget_air, report?.let { airLevel(it.index) }, config, colors, size,
    )
}

/** A card that fills up more the higher the level is, with the texts on the filled part. */
private fun RemoteViews.bindLevel(
    context: Context,
    city: City?,
    title: Int,
    level: Level?,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
) {
    bindRoundedBody(R.id.widget_level_body, config, size)
    bindMessage(
        context,
        R.drawable.weather_partly_cloudy_day,
        if (city == null) R.string.city_choose else null,
        size.width,
        size.height,
        colors,
    )
    show(R.id.widget_level_fill, city != null)
    show(R.id.widget_level_texts, city != null)
    if (city == null) return

    val small = min(0.1f * size.height, 0.1f * size.width).coerceIn(10f, 20f)
    val big = min(0.3f * size.height, 0.36f * size.width).coerceAtMost(72f)
    val padding = maxOf(0.35f * cornerRadius(config, size), 0.07f * size.height)
    setPadding(context, R.id.widget_level_texts, padding + 2, 0f, padding + 2, 0.8f * padding)
    setText(R.id.widget_level_title, context.getString(title), small, colors.container)
    setText(
        R.id.widget_level_label,
        context.getString(level?.label ?: R.string.level_none),
        1.15f * small,
        colors.container,
    )
    setText(R.id.widget_level_value, level?.value?.toString() ?: "–", big, colors.container)

    // Never lower than the texts, which need its color behind them.
    val texts = 1.3f * 2.15f * small + 1.2f * big + 0.8f * padding + 4f
    val lowest = maxOf(texts / size.height, 0.5f)
    val fraction = lowest + (0.95f - lowest).coerceAtLeast(0f) * (level?.fraction ?: 0f).coerceIn(0f, 1f)
    setViewLayoutHeight(
        R.id.widget_level_fill, min(fraction, 1f) * size.height, COMPLEX_UNIT_DIP,
    )
    setColorStateList(R.id.widget_level_fill, "setImageTintList", colors.highlight)
}

/** Sunrise on the upper half and sunset on the lower one, in the time of the city. */
internal fun RemoteViews.bindSun(
    context: Context, content: WidgetContent.Weather, config: WidgetConfig, colors: PaletteColors, size: SizeF,
) {
    val now = Instant.now()
    val report = content.city?.let { WeatherStore(context).load(it) }
    val today = report?.today(now)
    bindRoundedBody(R.id.widget_sun_body, config, size)
    bindMessage(
        context,
        R.drawable.weather_clear_day,
        when {
            content.city == null -> R.string.city_choose
            today == null -> R.string.weather_none
            else -> null
        },
        size.width,
        size.height,
        colors,
    )
    show(R.id.widget_sun_halves, today != null)
    if (today == null) return

    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
    val formatter = DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
    fun format(time: Instant?) = time?.let { formatter.format(it.atOffset(report.offset)) } ?: "–"

    val half = size.height / 2
    val textSize = min(0.32f * half, 0.115f * size.width).coerceIn(11f, 34f)
    val padding = maxOf(0.4f * cornerRadius(config, size), 10f)
    // The time is above the sun if there is room, and next to it otherwise.
    val isAbove = half >= 60f
    val sun = if (isAbove) min(1.1f * half, 0.6f * size.width) else min(1.1f * half, 0.28f * size.width)
    val sunBitmap = Masks.sun()

    setColorStateList(R.id.widget_sunrise_background, "setImageTintList", colors.highlight)
    setText(R.id.widget_sunrise_time, format(today.sunrise), textSize, colors.container)
    setText(R.id.widget_sunset_time, format(today.sunset), textSize, colors.content)
    for ((text, arrow, disc) in listOf(
        Triple(R.id.widget_sunrise_time, R.id.widget_sunrise_arrow, R.id.widget_sunrise_sun),
        Triple(R.id.widget_sunset_time, R.id.widget_sunset_arrow, R.id.widget_sunset_sun),
    )) {
        val isSunrise = text == R.id.widget_sunrise_time
        val row = if (isSunrise) R.id.widget_sunrise_row else R.id.widget_sunset_row
        setPadding(context, row, 0f, 0f, 0f, if (isAbove) 0.42f * half else 0f)
        setViewLayoutMargin(arrow, RemoteViews.MARGIN_START, padding, COMPLEX_UNIT_DIP)
        setViewLayoutWidth(arrow, 1.1f * textSize, COMPLEX_UNIT_DIP)
        setViewLayoutHeight(arrow, 1.1f * textSize, COMPLEX_UNIT_DIP)
        setColorStateList(arrow, "setImageTintList", if (isSunrise) colors.container else colors.highlight)
        setImageViewBitmap(disc, sunBitmap)
        setViewLayoutWidth(disc, sun, COMPLEX_UNIT_DIP)
        setViewLayoutHeight(disc, sun, COMPLEX_UNIT_DIP)
        // Half of it is below the horizon.
        setViewLayoutMargin(disc, RemoteViews.MARGIN_BOTTOM, -0.5f * sun, COMPLEX_UNIT_DIP)
        setViewLayoutMargin(disc, RemoteViews.MARGIN_END, 0.4f * padding, COMPLEX_UNIT_DIP)
        setColorStateList(disc, "setImageTintList", if (isSunrise) colors.container else colors.highlight)
    }
}
