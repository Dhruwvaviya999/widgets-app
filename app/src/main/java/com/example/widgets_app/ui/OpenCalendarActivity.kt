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
 * Opens the tapped event in the calendar app, or today if it was not an event. Only for phones where the
 * widget can't do that itself, because they have no calendar app or several to choose from.
 */
class OpenCalendarActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val event = intent.data
        val view = if (event != null) {
            Intent(Intent.ACTION_VIEW).setDataAndType(event, EVENT_TYPE).putExtras(intent)
        } else {
            today()
        }
        try {
            startActivity(view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.calendar_no_app, Toast.LENGTH_LONG).show()
        }
        finish()
    }

    companion object {
        private const val EVENT_TYPE = "vnd.android.cursor.item/event"

        private fun today(): Intent {
            val time = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
            return Intent(Intent.ACTION_VIEW)
                .setDataAndType(ContentUris.appendId(time, System.currentTimeMillis()).build(), "time/epoch")
        }

        /** The calendar app of the phone. Null if there is none, or if the user would have to choose one. */
        private fun app(context: Context): Intent? = today().resolveActivity(context.packageManager)
            ?.let { context.packageManager.getLaunchIntentForPackage(it.packageName) }

        /**
         * Opens the calendar app like its icon does. Not with the day, which could be yesterday when the
         * widget hasn't been drawn since midnight.
         */
        fun pendingIntent(context: Context): PendingIntent = appPendingIntent(
            context, listOfNotNull(app(context)), otherwise = Intent(context, OpenCalendarActivity::class.java),
        )

        /** For a list of events, whose rows add [eventExtras] to it. */
        fun eventTemplate(context: Context): PendingIntent {
            val view = Intent(Intent.ACTION_VIEW).setPackage(app(context)?.`package`)
            val isDirect = view.`package` != null &&
                Intent(view).setDataAndType(eventUri(0), EVENT_TYPE).canBeOpened(context)
            return PendingIntent.getActivity(
                context,
                0,
                (if (isDirect) view else Intent(context, OpenCalendarActivity::class.java))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                // Mutable because of the rows. Android only allows that if it is clear which app gets it.
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
        }

        private fun eventUri(id: Long) = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id)

        /** What the row of [event] adds to [eventTemplate]. */
        fun eventExtras(event: CalendarEvent): Intent = Intent()
            .setDataAndType(eventUri(event.id), EVENT_TYPE)
            // The calendar app needs these to know which occurrence of the event it is.
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin.toEpochMilli())
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end.toEpochMilli())
    }
}
