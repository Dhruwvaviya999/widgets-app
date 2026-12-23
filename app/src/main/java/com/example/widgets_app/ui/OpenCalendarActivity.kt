package com.example.widgets_app.ui

import android.app.Activity
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.CalendarContract
import android.widget.Toast
import com.example.widgets_app.R
import com.example.widgets_app.widget.CalendarEvent

/**
 * Opens the tapped event in the calendar app, or today if it was not an event. The rows of the
 * widget can't open other apps themselves: that needs a changeable PendingIntent, and Android only
 * allows those for the app's own components.
 */
class OpenCalendarActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val eventId = intent.getLongExtra(EXTRA_EVENT, NO_EVENT)
        val view = if (eventId != NO_EVENT) {
            Intent(
                Intent.ACTION_VIEW,
                ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId),
            ).putExtras(intent)
        } else {
            val today = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
            Intent(
                Intent.ACTION_VIEW,
                ContentUris.appendId(today, System.currentTimeMillis()).build(),
            )
        }
        try {
            startActivity(view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.calendar_no_app, Toast.LENGTH_LONG).show()
        }
        finish()
    }

    companion object {
        private const val EXTRA_EVENT = "event"
        private const val NO_EVENT = -1L

        fun pendingIntent(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, OpenCalendarActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            // Mutable because the rows add their event to it.
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )

        /** What the row of [event] adds to [pendingIntent]. */
        fun eventExtras(event: CalendarEvent): Intent = Intent()
            .putExtra(EXTRA_EVENT, event.id)
            // The calendar app needs these to know which occurrence of the event it is.
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin.toEpochMilli())
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end.toEpochMilli())
    }
}
