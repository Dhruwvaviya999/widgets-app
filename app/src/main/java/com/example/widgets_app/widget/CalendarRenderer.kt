package com.example.widgets_app.widget

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import com.example.widgets_app.ui.OpenCalendarActivity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Formatter
import java.util.Locale

/** All of them have to fit into one update of the widget, for every size it can have. */
private const val MAX_EVENTS = 50

/** Below this height the day moves from its own row into the line with the time. */
private const val MIN_HEIGHT_WITH_DAYS = 110f

/** A list of the coming events, grouped by day. */
internal fun RemoteViews.bindCalendar(
    context: Context,
    content: WidgetContent.Calendar,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
) {
    val now = Instant.now()
    val zone = ZoneId.systemDefault()
    val events =
        if (content.isSample) CalendarEvent.samples(now, zone) else readEvents(context, now, zone)

    val message = when {
        events == null -> R.string.calendar_allow
        events.isEmpty() -> R.string.calendar_empty
        else -> null
    }
    bindMessage(context, R.drawable.ic_calendar, message, size.width, size.height, colors)

    val list = R.id.widget_calendar_events
    show(list, message == null)
    val padding = bindRoundedBody(R.id.widget_calendar_body, config, size)
    val vertical = padding.coerceAtMost(0.15f * size.height)
    setPadding(context, list, padding, vertical, padding, vertical)

    val scale = (size.width / 240f).coerceIn(0.85f, 1.15f)
    val today = now.atZone(zone).toLocalDate()
    val hasDayRows = size.height >= MIN_HEIGHT_WITH_DAYS
    // Two kinds of rows, even if there are none now: a list can't get more kinds later.
    val rows = RemoteViews.RemoteCollectionItems.Builder().setViewTypeCount(2)
    var previousDay: LocalDate? = null
    var rowId = 0L
    for (event in events.orEmpty().take(MAX_EVENTS)) {
        val day = maxOf(event.firstDay(zone), today)
        val dayLabel = dayLabel(context, day, today)
        if (hasDayRows && day != previousDay) {
            val row = RemoteViews(context.packageName, R.layout.widget_calendar_day)
            row.setText(R.id.widget_event_day, dayLabel, 13f * scale, colors.contentVariant)
            rows.addItem(rowId++, row)
        }
        previousDay = day

        val row = RemoteViews(context.packageName, R.layout.widget_calendar_event)
        row.setInt(R.id.widget_event_color, "setColorFilter", event.color)
        row.setText(
            R.id.widget_event_title,
            event.title.ifBlank { context.getString(R.string.event_no_title) }.take(MAX_TITLE_LENGTH),
            15f * scale,
            colors.content,
        )
        val time = timeLabel(context, event, zone)
        row.setText(
            R.id.widget_event_time,
            if (hasDayRows) time else "$dayLabel · $time",
            12f * scale,
            colors.contentVariant,
        )
        row.setOnClickFillInIntent(R.id.widget_event_row, OpenCalendarActivity.eventExtras(event))
        rows.addItem(rowId++, row)
    }
    setRemoteAdapter(list, rows.build())
}

private const val MAX_TITLE_LENGTH = 100

private fun dayLabel(context: Context, day: LocalDate, today: LocalDate): String = when (day) {
    today -> context.getString(R.string.day_today)
    today.plusDays(1) -> context.getString(R.string.day_tomorrow)
    else -> {
        val locale = Locale.getDefault()
        val pattern = DateFormat.getBestDateTimePattern(locale, "EEEMMMd")
        DateTimeFormatter.ofPattern(pattern, locale).format(day)
    }
}

private fun timeLabel(context: Context, event: CalendarEvent, zone: ZoneId): String {
    val isOneDay = event.firstDay(zone) == event.lastDay(zone)
    if (event.isAllDay && isOneDay) return context.getString(R.string.event_all_day)
    val what = if (event.isAllDay) DateUtils.FORMAT_SHOW_DATE else DateUtils.FORMAT_SHOW_TIME
    return DateUtils.formatDateRange(
        context,
        Formatter(Locale.getDefault()),
        event.begin.toEpochMilli(),
        event.end.toEpochMilli(),
        what or DateUtils.FORMAT_ABBREV_ALL,
        (if (event.isAllDay) ZoneOffset.UTC else zone).id.let { if (it == "Z") "UTC" else it },
    ).toString()
}
