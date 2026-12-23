package com.example.widgets_app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.provider.CalendarContract
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.Duration

/**
 * Redraws the calendar widgets when something in the phone's calendars changes. The system starts
 * it, so nothing runs while nothing changes. [RefreshWorker] takes care of the passing of time.
 */
class CalendarWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!isNeeded(applicationContext)) return Result.success()
        // A trigger only works once. The next one waits until this run is finished, and it would
        // be cancelled if this run failed.
        enqueue(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
        updateWidgets(applicationContext, WidgetKind.CALENDAR)
        return Result.success()
    }

    companion object {
        internal const val NAME = "calendar_changes"

        /** Watches the calendars if there is a widget that may show them. Not for onUpdate. */
        fun sync(context: Context) {
            if (isNeeded(context)) {
                enqueue(context, ExistingWorkPolicy.KEEP)
            } else {
                WorkManager.getInstance(context).cancelUniqueWork(NAME)
            }
        }

        private fun isNeeded(context: Context): Boolean = hasCalendarPermission(context) &&
            AppWidgetManager.getInstance(context)
                .getAppWidgetIds(WidgetKind.CALENDAR.component(context)).isNotEmpty()

        private fun enqueue(context: Context, policy: ExistingWorkPolicy) {
            // A sync changes many events in a row, so wait until it is quiet for a moment.
            val constraints = Constraints.Builder()
                .addContentUriTrigger(CalendarContract.CONTENT_URI, true)
                .setTriggerContentUpdateDelay(Duration.ofSeconds(2))
                .setTriggerContentMaxDelay(Duration.ofSeconds(20))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                NAME,
                policy,
                OneTimeWorkRequestBuilder<CalendarWorker>().setConstraints(constraints).build(),
            )
        }
    }
}
