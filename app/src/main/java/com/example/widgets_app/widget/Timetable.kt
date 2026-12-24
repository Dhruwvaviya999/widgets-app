package com.example.widgets_app.widget

import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.min

/** The entries of one day, in the order in which they happen. */
internal class TimetableDay(val day: DayOfWeek, val entries: List<TimetableEntry>)

/** What is left of today, or else the next day with entries. Null for an empty timetable. */
internal fun WidgetContent.Timetable.next(now: LocalDateTime): TimetableDay? =
    (0L..7L).firstNotNullOfOrNull { offset ->
        val day = now.toLocalDate().plusDays(offset).dayOfWeek
        entries.filter { day in it.days && (offset > 0 || it.end > now.toLocalTime()) }
            .sortedWith(compareBy({ it.start }, { it.end }))
            .ifEmpty { null }
            ?.let { TimetableDay(day, it) }
    }

/** In the 12 or 24 hour format of the phone. */
internal fun LocalTime.label(context: Context): String {
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
    return DateTimeFormatter.ofPattern(pattern, Locale.getDefault()).format(this)
}

/** The weekday above a list of what happens on it. */
internal fun RemoteViews.bindTimetable(
    context: Context,
    content: WidgetContent.Timetable,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
    now: LocalDateTime = LocalDateTime.now(),
) {
    val next = content.next(now)
    bindMessage(
        context,
        R.drawable.ic_calendar,
        if (next == null) R.string.timetable_empty else null,
        size.width,
        size.height,
        colors,
    )
    val body = R.id.widget_timetable_body
    show(body, next != null)

    val scale = (size.width / 200f).coerceIn(0.85f, 1.15f)
    val padding = bindRoundedBody(body, config, size)
    val titleHeight = min(40f * scale, 0.36f * size.height)
    val title = R.id.widget_timetable_day
    setText(
        title,
        // Not "today", which would be wrong after midnight until the next refresh.
        next?.day?.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault()).orEmpty(),
        min(17f * scale, 0.5f * titleHeight),
        colors.highlight,
    )
    setViewLayoutHeight(title, titleHeight, COMPLEX_UNIT_DIP)
    setPadding(context, title, padding, 0f, padding, 0f)

    val list = R.id.widget_timetable_entries
    setPadding(context, list, padding, 0f, padding, padding)
    val isToday = next?.day == now.dayOfWeek && next.entries.any { it.end > now.toLocalTime() }
    val rows = RemoteViews.RemoteCollectionItems.Builder().setViewTypeCount(1)
    next?.entries.orEmpty().forEachIndexed { index, entry ->
        val isNow = isToday && now.toLocalTime() in entry.start..entry.end
        val row = RemoteViews(context.packageName, R.layout.widget_timetable_row)
        row.setColorStateList(
            R.id.widget_timetable_mark,
            "setImageTintList",
            if (isNow) colors.highlight else colors.contentVariant,
        )
        // Only the current entry has a full mark.
        row.setInt(R.id.widget_timetable_mark, "setImageAlpha", if (isNow) 0xFF else 0x50)
        row.setText(
            R.id.widget_timetable_title,
            entry.title.trim(),
            15f * scale,
            if (isNow) colors.highlight else colors.content,
        )
        row.setText(
            R.id.widget_timetable_time,
            context.getString(
                R.string.timetable_time, entry.start.label(context), entry.end.label(context),
            ),
            12f * scale,
            colors.contentVariant,
        )
        // Every row opens the editor. Without this a tap on a row does nothing.
        row.setOnClickFillInIntent(R.id.widget_timetable_row, Intent())
        rows.addItem(index.toLong(), row)
    }
    setRemoteAdapter(list, rows.build())
}
