package com.example.widgets_app.widget

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import androidx.annotation.ColorInt
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

const val CALENDAR_PERMISSION = Manifest.permission.READ_CALENDAR

fun hasCalendarPermission(context: Context): Boolean =
    context.checkSelfPermission(CALENDAR_PERMISSION) == PackageManager.PERMISSION_GRANTED

/** One occurrence of an event. All-day events begin and end at midnight in UTC. */
data class CalendarEvent(
    val id: Long,
    val title: String,
    val begin: Instant,
    val end: Instant,
    val isAllDay: Boolean,
    @get:ColorInt val color: Int,
) {
    private fun zone(zone: ZoneId) = if (isAllDay) ZoneOffset.UTC else zone

    fun firstDay(zone: ZoneId): LocalDate = begin.atZone(zone(zone)).toLocalDate()

    /** The end is exclusive, so an event until midnight doesn't reach into the next day. */
    fun lastDay(zone: ZoneId): LocalDate =
        maxOf(begin, end.minusMillis(1)).atZone(zone(zone)).toLocalDate()

    companion object {
        /** For the gallery and the widget picker. */
        fun samples(now: Instant, zone: ZoneId): List<CalendarEvent> {
            val today = now.atZone(zone).toLocalDate()
            fun event(title: String, day: Long, hour: Int, minutes: Long, color: Int): CalendarEvent {
                val begin = today.plusDays(day).atTime(hour, 0).atZone(zone).toInstant()
                return CalendarEvent(-1, title, begin, begin + Duration.ofMinutes(minutes), false, color)
            }
            return listOf(
                event("Team meeting", 0, 10, 60, 0xFF4285F4.toInt()),
                event("Lunch with Sam", 0, 13, 60, 0xFF0F9D58.toInt()),
                event("Dentist", 1, 9, 30, 0xFFDB4437.toInt()),
                event("Yoga", 1, 18, 60, 0xFFF4B400.toInt()),
                event("Train home", 3, 16, 90, 0xFF4285F4.toInt()),
            )
        }
    }
}

const val CALENDAR_DAYS = 7L

/**
 * What is left of today and the six days after it, in the order it is shown. Null without
 * permission. Calendars that are hidden in the calendar app and declined invitations are left out.
 */
fun readEvents(context: Context, now: Instant, zone: ZoneId): List<CalendarEvent>? {
    if (!hasCalendarPermission(context)) return null
    val today = now.atZone(zone).toLocalDate()
    // A day more on both sides, because all-day events are stored in UTC.
    val from = today.minusDays(1).atStartOfDay(zone).toInstant()
    val to = today.plusDays(CALENDAR_DAYS + 1).atStartOfDay(zone).toInstant()
    val uri = Instances.CONTENT_URI.buildUpon()
        .also { ContentUris.appendId(it, from.toEpochMilli()) }
        .also { ContentUris.appendId(it, to.toEpochMilli()) }
        .build()
    val columns = arrayOf(
        Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY,
        Instances.CALENDAR_COLOR, Instances.SELF_ATTENDEE_STATUS, Instances.STATUS,
    )
    // The permission can be taken away in between, and calendar providers differ between phones.
    val events = runCatching {
        context.contentResolver.query(uri, columns, "${Instances.VISIBLE} = 1", null, null)?.use {
            buildList {
                while (it.moveToNext()) {
                    val isDeclined = it.getInt(6) == Attendees.ATTENDEE_STATUS_DECLINED
                    val isCanceled = !it.isNull(7) && it.getInt(7) == Events.STATUS_CANCELED
                    if (isDeclined || isCanceled) continue
                    add(
                        CalendarEvent(
                            id = it.getLong(0),
                            title = it.getString(1).orEmpty(),
                            begin = Instant.ofEpochMilli(it.getLong(2)),
                            end = Instant.ofEpochMilli(it.getLong(3)),
                            isAllDay = it.getInt(4) != 0,
                            color = it.getInt(5) or 0xFF000000.toInt(),
                        ),
                    )
                }
            }
        }
    }.getOrNull().orEmpty()

    return events
        .filter {
            val isOver = if (it.isAllDay) it.lastDay(zone) < today else maxOf(it.end, it.begin) <= now
            !isOver && it.firstDay(zone) < today.plusDays(CALENDAR_DAYS)
        }
        .sortedWith(
            compareBy({ maxOf(it.firstDay(zone), today) }, { !it.isAllDay }, { it.begin }, { it.title }),
        )
}
