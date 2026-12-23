package com.example.widgets_app.widget

import android.content.Context
import android.icu.util.LocaleData
import android.icu.util.ULocale
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import java.time.Instant
import kotlin.math.min
import kotlin.math.roundToInt

private const val RAIN_HOURS = 12

/** The highest chance of rain in the coming hours, above the wind right now. */
internal fun RemoteViews.bindRain(
    context: Context, content: WidgetContent.Weather, config: WidgetConfig, colors: PaletteColors, size: SizeF,
) {
    val hours = content.city?.let { WeatherStore(context).load(it) }?.hoursFrom(Instant.now())
        // An old forecast that is over says nothing.
        ?.takeIf { it.isNotEmpty() }
    bindRoundedBody(R.id.widget_rain_body, config, size)
    bindMessage(
        context,
        R.drawable.ic_drop,
        when {
            content.city == null -> R.string.city_choose
            hours == null -> R.string.weather_none
            else -> null
        },
        size.width,
        size.height,
        colors,
    )
    show(R.id.widget_rain_halves, hours != null)
    if (hours == null) return

    val chance = hours.take(RAIN_HOURS).mapNotNull { it.rainChance }.maxOrNull()
    val wind = hours.first()
    setColorStateList(R.id.widget_rain_background, "setImageTintList", colors.highlight)
    bindHalf(
        context, config, size,
        R.id.widget_rain_row, R.id.widget_rain_icon, R.id.widget_rain_value, R.id.widget_rain_label,
        chance?.let { context.getString(R.string.battery_percent, it) } ?: "–",
        context.getString(R.string.rain_label),
        colors.container, colors.container, colors.container,
    )
    bindHalf(
        context, config, size,
        R.id.widget_wind_row, R.id.widget_wind_icon, R.id.widget_wind_value, R.id.widget_wind_label,
        wind.windSpeed?.let { formatWind(context, it) } ?: "–",
        context.getString(R.string.wind_label),
        colors.content, colors.contentVariant, colors.highlight,
    )
    // Forecasts say where the wind comes from, but an arrow has to point to where it goes.
    setFloat(R.id.widget_wind_icon, "setRotation", ((wind.windDirection ?: 180) + 180) % 360f)
}

private fun RemoteViews.bindHalf(
    context: Context, config: WidgetConfig, size: SizeF,
    row: Int, icon: Int, valueId: Int, labelId: Int,
    value: String, label: String,
    valueColor: Int, labelColor: Int, iconColor: Int,
) {
    val half = size.height / 2
    val padding = maxOf(10f, 0.45f * cornerRadius(config, size))
    setPadding(context, row, padding, 0f, 0.6f * padding, 0f)
    val iconSize = min(0.5f * half, 0.2f * size.width).coerceAtMost(56f)
    setViewLayoutWidth(icon, iconSize, COMPLEX_UNIT_DIP)
    setViewLayoutHeight(icon, iconSize, COMPLEX_UNIT_DIP)
    setColorStateList(icon, "setImageTintList", iconColor)

    val width = size.width - 1.6f * padding - iconSize - 10f
    val hasLabel = half >= 44f
    val valueSize = min((if (hasLabel) 0.36f else 0.5f) * half, width / textWidthEm(value)).coerceAtMost(40f)
    setText(valueId, value, valueSize, valueColor)
    show(labelId, hasLabel)
    setText(labelId, label, min(0.18f * half, width / textWidthEm(label)).coerceIn(9f, 18f), labelColor)
}

/** [speed] is in km/h. */
internal fun formatWind(context: Context, speed: Double): String {
    val system = LocaleData.getMeasurementSystem(ULocale.getDefault(ULocale.Category.FORMAT))
    // Both the US and the UK use miles for wind.
    return if (system == LocaleData.MeasurementSystem.SI) context.getString(R.string.wind_kmh, speed.roundToInt())
    else context.getString(R.string.wind_mph, (speed / 1.609344).roundToInt())
}
