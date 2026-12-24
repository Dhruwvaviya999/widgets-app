package com.example.widgets_app.widget

import android.content.Context
import android.graphics.PointF
import android.text.format.DateFormat
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min

/** Below this, small changes of the temperature would look like large ones. */
private const val MIN_RANGE = 5.0
private const val MIN_GRAPH_HEIGHT = 24f

/** The labels of the graph: one every [step] hours. */
internal class GraphColumns(val count: Int, val step: Int) {
    companion object {
        /** About a day in as many columns as [width] in dp has room for. Null if [hours] are too few. */
        fun of(width: Float, scale: Float, hours: Int): GraphColumns? {
            val step = when {
                width >= 8 * 38f * scale -> 3
                width >= 6 * 36f * scale -> 4
                else -> 6
            }
            // An old forecast may end earlier.
            val count = min(24 / step, (hours - 1) / step + 1)
            return if (count >= 2) GraphColumns(count, step) else null
        }
    }
}

/** The temperature of the coming day as a line, with the chance of rain below it. */
internal fun RemoteViews.bindWeatherGraph(
    context: Context,
    content: WidgetContent.Weather,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
) {
    val now = Instant.now()
    val report = content.city?.let { WeatherStore(context).load(it) }?.asOf(now)
    val padding = maxOf(12f, 0.45f * cornerRadius(config, size))
    val width = size.width - 2 * padding
    val height = size.height - 1.7f * padding
    val scale = min(width / 270f, height / 130f).coerceIn(0.8f, 1.3f)
    val hours = report?.hoursFrom(now).orEmpty()
    val columns = GraphColumns.of(width, scale, hours.size)

    bindMessage(
        context,
        R.drawable.weather_partly_cloudy_day,
        when {
            content.city == null -> R.string.city_choose
            columns == null -> R.string.weather_none
            else -> null
        },
        size.width,
        size.height,
        colors,
    )
    show(R.id.widget_graph_body, content.city != null && columns != null)
    // From the last update, which may have had another number of columns.
    val rows = listOf(R.id.widget_graph_temperatures, R.id.widget_graph_hours, R.id.widget_graph_rain)
    rows.forEach(::removeAllViews)
    if (content.city == null || report == null || columns == null) return
    setPadding(context, R.id.widget_graph_body, padding, 0.9f * padding, padding, 0.8f * padding)

    // The least important rows are left out first if the line would get too flat.
    val headerHeight = 42f * scale
    val rowHeight = 17f * scale
    val hasHeader = height - headerHeight - 2 * rowHeight >= MIN_GRAPH_HEIGHT
    var graphHeight = height - 2 * rowHeight - if (hasHeader) headerHeight else 0f
    val rain = List(columns.count) { column ->
        hours.drop(column * columns.step).take(columns.step).mapNotNull { it.rainChance }.maxOrNull()
    }
    val hasRain = rain.any { it != null } && graphHeight - rowHeight >= 1.4f * MIN_GRAPH_HEIGHT
    if (hasRain) graphHeight -= rowHeight
    graphHeight = graphHeight.coerceAtLeast(8f)

    show(R.id.widget_graph_header, hasHeader)
    setViewLayoutHeight(R.id.widget_graph_header, headerHeight, COMPLEX_UNIT_DIP)
    bindIcon(context, report, 36f * scale, colors.highlight)
    setText(
        R.id.widget_temperature, content.unit.format(report.temperature), 32f * scale, colors.content,
    )
    setText(R.id.widget_city, content.city.name, 15f * scale, colors.content)
    setText(
        R.id.widget_condition,
        describe(context, report, content.unit, now),
        12f * scale,
        colors.contentVariant,
    )

    show(R.id.widget_graph_rain, hasRain)
    rows.forEach { setViewLayoutHeight(it, rowHeight, COMPLEX_UNIT_DIP) }
    val pattern = if (DateFormat.is24HourFormat(context)) "HH" else "h a"
    val formatter = DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
    for (column in 0 until columns.count) {
        val hour = hours[column * columns.step]
        fun add(row: Int, text: String, color: Int) {
            val label = RemoteViews(context.packageName, R.layout.widget_graph_label)
            label.setText(R.id.widget_graph_text, text, 12f * scale, color)
            if (row == R.id.widget_graph_rain) {
                val drop = R.id.widget_graph_drop
                label.show(drop, true)
                label.setViewLayoutWidth(drop, 10f * scale, COMPLEX_UNIT_DIP)
                label.setViewLayoutHeight(drop, 10f * scale, COMPLEX_UNIT_DIP)
                label.setColorStateList(drop, "setImageTintList", color)
            }
            addView(row, label)
        }
        add(R.id.widget_graph_temperatures, content.unit.format(hour.temperature), colors.content)
        add(
            R.id.widget_graph_hours,
            if (column == 0) context.getString(R.string.weather_now)
            else formatter.format(hour.time.atOffset(report.offset)),
            colors.contentVariant,
        )
        if (hasRain) {
            val chance = rain[column]?.let { context.getString(R.string.battery_percent, it) } ?: "–"
            // A dry day shouldn't look as important as a wet one.
            add(
                R.id.widget_graph_rain,
                chance,
                if ((rain[column] ?: 0) >= 30) colors.highlight else colors.contentVariant,
            )
        }
    }

    setViewLayoutHeight(R.id.widget_graph_line, graphHeight, COMPLEX_UNIT_DIP)
    setImageViewBitmap(
        R.id.widget_graph_line,
        graphBitmap(context, width, graphHeight, graphPoints(hours.map { it.temperature }, columns)),
    )
    setColorStateList(R.id.widget_graph_line, "setImageTintList", colors.highlight)
    val shown = hours.take(columns.count * columns.step)
    setContentDescription(
        R.id.widget_graph_line,
        context.getString(
            R.string.graph_range,
            content.unit.format(shown.minOf { it.temperature }),
            content.unit.format(shown.maxOf { it.temperature }),
        ),
    )
}

/** Every labeled hour is in the middle of its column, and the line goes on to the right edge. */
internal fun graphPoints(temperatures: List<Double>, columns: GraphColumns): List<PointF> {
    val shown = temperatures.take(columns.count * columns.step - columns.step / 2 + 1)
    val low = shown.min()
    val high = shown.max()
    val range = maxOf(high - low, MIN_RANGE)
    val bottom = (low + high - range) / 2
    return shown.mapIndexed { hour, temperature ->
        PointF(
            ((hour.toFloat() / columns.step + 0.5f) / columns.count).coerceAtMost(1f),
            ((temperature - bottom) / range).toFloat(),
        )
    }
}
