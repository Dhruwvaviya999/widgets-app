package com.example.widgets_app.widget

import android.content.Context
import android.icu.text.TimeZoneNames
import android.icu.util.TimeZone
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import java.util.Locale
import kotlin.math.min

/** A time zone with the city it is named after. */
class ZoneCity(val id: String, val city: String, val country: String) {
    companion object {
        fun cityName(id: String): String =
            TimeZoneNames.getInstance(Locale.getDefault()).getExemplarLocationName(id)
                ?: id.substringAfterLast('/').replace('_', ' ')

        /** Every city that the phone knows the time of, by name. */
        fun all(): List<ZoneCity> =
            TimeZone.getAvailableIDs(TimeZone.SystemTimeZoneType.CANONICAL_LOCATION, null, null)
                .map { id ->
                    val country = Locale.Builder().setRegion(TimeZone.getRegion(id)).build()
                    ZoneCity(id, cityName(id), country.displayCountry)
                }
                .sortedBy { it.city.lowercase() }
    }
}

private const val MIN_ROW_HEIGHT = 30f
private const val MAX_ROW_HEIGHT = 76f

/** A row for each city, as long as there is room. TextClock keeps the times and days current. */
internal fun RemoteViews.bindWorldClock(
    context: Context,
    content: WidgetContent.WorldClock,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
) {
    val horizontal = maxOf(12f, 0.45f * cornerRadius(config, size))
    val height = 0.9f * size.height
    val count = content.zones.size.coerceAtMost((height / MIN_ROW_HEIGHT).toInt()).coerceAtLeast(1)
    val rowHeight = min(height / count, MAX_ROW_HEIGHT)
    val width = size.width - 2 * horizontal

    val rows = R.id.widget_world_rows
    setPadding(context, rows, horizontal, 0f, horizontal, 0f)
    removeAllViews(rows)

    val timeSize = min(0.5f * rowHeight, 0.46f * width / textWidthEm("00:00 a"))
    // The day is what makes a time on the other side of the world clear.
    val hasDay = rowHeight >= 40f
    val citySize = min(0.7f * timeSize, 0.3f * rowHeight)
    for (zone in content.zones.take(count)) {
        val row = RemoteViews(context.packageName, R.layout.widget_world_row)
        row.setViewLayoutHeight(R.id.widget_world_row, rowHeight, COMPLEX_UNIT_DIP)
        val city = ZoneCity.cityName(zone)
        row.setText(
            R.id.widget_world_city,
            city,
            min(citySize, 0.5f * width / textWidthEm(city)).coerceAtLeast(10f),
            colors.highlight,
        )

        val day = R.id.widget_world_day
        row.show(day, hasDay)
        row.setString(day, "setTimeZone", zone)
        row.setTextViewTextSize(day, COMPLEX_UNIT_DIP, 0.75f * citySize)
        row.setColor(day, "setTextColor", colors.contentVariant)

        val time = R.id.widget_world_time
        row.setString(time, "setTimeZone", zone)
        val format = content.hourFormat
        row.setCharSequence(time, "setFormat12Hour", if (format == HourFormat.H24) "HH:mm" else halfDayFormat())
        row.setCharSequence(time, "setFormat24Hour", if (format == HourFormat.H12) halfDayFormat() else "HH:mm")
        row.setTextViewTextSize(time, COMPLEX_UNIT_DIP, timeSize)
        row.setColor(time, "setTextColor", colors.content)
        addView(rows, row)
    }
}

/** With a smaller AM or PM. */
private fun halfDayFormat(): CharSequence = SpannableString("h:mm a").apply {
    setSpan(RelativeSizeSpan(0.6f), length - 1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
}
