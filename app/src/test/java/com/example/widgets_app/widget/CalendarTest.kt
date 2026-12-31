package com.example.widgets_app.widget

import android.app.Application
import android.app.PendingIntent
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Looper
import android.provider.CalendarContract
import android.provider.CalendarContract.Instances
import android.util.SizeF
import android.view.View
import android.widget.ListView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.widgets_app.R
import com.example.widgets_app.ui.OpenCalendarActivity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [31, 37])
class CalendarTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = context.applicationContext as Application
    private val manager = AppWidgetManager.getInstance(context)
    private val zone = ZoneId.of("America/New_York")
    private val today = LocalDate.of(2026, 3, 10)
    private val now = at(today, 12)

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        shadowOf(app).grantPermissions(CALENDAR_PERMISSION)
        FakeCalendar.rows = emptyList()
        Robolectric.buildContentProvider(FakeCalendar::class.java)
            .create(ProviderInfo().apply { authority = CalendarContract.AUTHORITY })
    }

    private fun at(day: LocalDate, hour: Int): Instant =
        day.atTime(hour, 0).atZone(zone).toInstant()

    private fun row(
        title: String?, begin: Instant, end: Instant, allDay: Int = 0, attendee: Int = 0, status: Int? = null,
    ) = arrayOf<Any?>(
        1L, title, begin.toEpochMilli(), end.toEpochMilli(), allDay, 0x112233, attendee, status,
    )

    private fun allDay(title: String, first: LocalDate, days: Long = 1) = row(
        title,
        first.atStartOfDay(ZoneId.of("UTC")).toInstant(),
        first.plusDays(days).atStartOfDay(ZoneId.of("UTC")).toInstant(),
        allDay = 1,
    )

    private fun titles() = readEvents(context, now, zone)!!.map { it.title }

    @Test
    fun showsWhatIsLeftOfTodayAndTheNextSixDays() {
        FakeCalendar.rows = listOf(
            row("over", at(today, 9), at(today, 10)),
            row("next week", at(today.plusDays(7), 9), at(today.plusDays(7), 10)),
            row("last day", at(today.plusDays(6), 23), at(today.plusDays(7), 1)),
            row("later today", at(today, 15), at(today, 16)),
            row("running", at(today, 11), at(today, 13)),
            row("since yesterday", at(today.minusDays(1), 20), at(today, 14)),
            row("declined", at(today, 15), at(today, 16), attendee = 2),
            row("canceled", at(today, 15), at(today, 16), status = 2),
        )
        assertEquals(listOf("since yesterday", "running", "later today", "last day"), titles())
    }

    /** In New York, midnight in UTC is still the evening before. */
    @Test
    fun allDayEventsStayOnTheirDay() {
        FakeCalendar.rows = listOf(
            row("noon tomorrow", at(today.plusDays(1), 12), at(today.plusDays(1), 13)),
            allDay("yesterday", today.minusDays(1)),
            allDay("today", today),
            allDay("tomorrow", today.plusDays(1)),
            allDay("trip", today.minusDays(3), days = 5),
            allDay("day 7", today.plusDays(6)),
            allDay("day 8", today.plusDays(7)),
        )
        assertEquals(listOf("trip", "today", "tomorrow", "noon tomorrow", "day 7"), titles())
        val trip = readEvents(context, now, zone)!!.first()
        assertEquals(today.plusDays(1), trip.lastDay(zone))
    }

    @Test
    fun asksForPermissionAndSaysWhenThereIsNothing() {
        assertEquals(listOf(context.getString(R.string.calendar_empty)), texts())
        shadowOf(app).denyPermissions(CALENDAR_PERMISSION)
        assertNull(readEvents(context, now, zone))
        assertEquals(listOf(context.getString(R.string.calendar_allow)), texts())
    }

    @Test
    fun aBrokenCalendarIsAnEmptyOne() {
        FakeCalendar.rows = null
        assertEquals(emptyList<CalendarEvent>(), readEvents(context, now, zone))
    }

    @Test
    fun listsEventsWithColorTitleAndTime() {
        val day = LocalDate.now().plusDays(2)
        val begin = day.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant()
        FakeCalendar.rows = listOf(row(null, begin, begin.plusSeconds(3600)))
        val view = inflate(SizeF(240f, 200f))
        val list = view.findViewById<ListView>(R.id.widget_calendar_events)
        assertEquals(2, list.adapter.count) // The day and the event.
        val texts = visibleTexts(view)
        assertEquals(context.getString(R.string.event_no_title), texts[1])
        assertTrue(texts.toString(), texts[2].contains("9") && texts[2].contains("10"))

        // The day doesn't get its own row in a low widget.
        assertEquals(1, inflate(SizeF(240f, 60f)).findViewById<ListView>(R.id.widget_calendar_events).adapter.count)
    }

    /** What [intent] opens, after [row] has been added to it. */
    private fun opened(intent: PendingIntent, row: Intent? = null): Intent {
        intent.send(context, 0, row)
        shadowOf(Looper.getMainLooper()).idle()
        return shadowOf(app).nextStartedActivity
    }

    @Test
    fun theCalendarAppIsOpenedDirectly() {
        val begin = Instant.ofEpochMilli(1_800_000_000_000)
        val event = CalendarEvent(5, "a", begin, begin.plusSeconds(60), false, 0)
        val row = OpenCalendarActivity.eventExtras(event)
        fun check(intent: Intent) {
            assertEquals("content://com.android.calendar/events/5", intent.dataString)
            assertEquals("vnd.android.cursor.item/event", intent.type)
            assertEquals(begin.toEpochMilli(), intent.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0))
        }

        // Without such an app somebody has to say so.
        val own = OpenCalendarActivity::class.java
        assertEquals(own.name, opened(OpenCalendarActivity.pendingIntent(context)).component?.className)
        val tap = opened(OpenCalendarActivity.eventTemplate(context), row)
        assertEquals(own.name, tap.component?.className)
        val activity = Robolectric.buildActivity(own, tap).create().get()
        assertTrue(activity.isFinishing)
        check(shadowOf(activity).nextStartedActivity)

        installApp(context, ComponentName("my.calendar", "Day")) {
            addAction(Intent.ACTION_VIEW)
            addDataType("time/epoch")
        }
        installApp(context, ComponentName("my.calendar", "Main")) {
            addAction(Intent.ACTION_MAIN)
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        assertEquals("my.calendar", opened(OpenCalendarActivity.pendingIntent(context)).component?.packageName)
        // It can't show an event yet.
        assertEquals(own.name, opened(OpenCalendarActivity.eventTemplate(context), row).component?.className)
        installApp(context, ComponentName("my.calendar", "Event")) {
            addAction(Intent.ACTION_VIEW)
            addDataType("vnd.android.cursor.item/event")
        }
        val direct = opened(OpenCalendarActivity.eventTemplate(context), row)
        assertEquals("my.calendar", direct.`package`)
        check(direct)
    }

    private fun inflate(size: SizeF): View {
        val kind = WidgetKind.CALENDAR
        val view = render(context, kind, kind.defaultConfig, size).apply(context, AppWidgetHostView(context))
        layout(view, size)
        return view
    }

    private fun texts() = visibleTexts(inflate(SizeF(240f, 200f)))

    private fun work(): List<WorkInfo> = WorkManager.getInstance(context)
        .getWorkInfosForUniqueWork(CalendarWorker.NAME).get().filter { !it.state.isFinished }

    private fun place(appWidgetId: Int, kind: WidgetKind) = shadowOf(manager).addBoundWidget(
        appWidgetId, AppWidgetProviderInfo().also { it.provider = kind.component(context) },
    )

    @Test
    fun watchesTheCalendarOnlyWithAWidgetAndPermission() {
        RefreshWorker.sync(context)
        assertEquals(0, work().size)

        place(1, WidgetKind.CALENDAR)
        shadowOf(app).denyPermissions(CALENDAR_PERMISSION)
        RefreshWorker.sync(context)
        assertEquals(0, work().size)

        shadowOf(app).grantPermissions(CALENDAR_PERMISSION)
        CalendarWidgetProvider().onEnabled(context)
        val trigger = work().single().constraints.contentUriTriggers.single()
        assertEquals(CalendarContract.CONTENT_URI, trigger.uri)
        assertEquals(true, trigger.isTriggeredForDescendants)

        val id = work().single().id
        RefreshWorker.sync(context)
        assertEquals(id, work().single().id)

        shadowOf(app).denyPermissions(CALENDAR_PERMISSION)
        RefreshWorker.sync(context)
        assertEquals(0, work().size)
    }

    @Test
    fun registersTheTriggerAgainAfterEachChange() {
        place(1, WidgetKind.CALENDAR)
        CalendarWorker.sync(context)
        val driver = WorkManagerTestInitHelper.getTestDriver(context)!!
        repeat(3) {
            val before = work().single().id
            driver.setAllConstraintsMet(before)
            shadowOf(Looper.getMainLooper()).idle()
            // Wait for the worker, which runs on another thread.
            val done = WorkManager.getInstance(context)
            repeat(100) {
                if (done.getWorkInfoById(before).get()?.state?.isFinished != true) Thread.sleep(20)
            }
            assertEquals(WorkInfo.State.SUCCEEDED, done.getWorkInfoById(before).get()?.state)
            assertNotEquals(before, work().single().id)
            assertEquals(WorkInfo.State.ENQUEUED, work().single().state)
        }
    }

    @Test
    fun stopsWithoutPermission() = runBlocking {
        place(1, WidgetKind.CALENDAR)
        shadowOf(app).denyPermissions(CALENDAR_PERMISSION)
        val worker = TestListenableWorkerBuilder<CalendarWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())
        assertEquals(0, work().size)
    }

    @Test
    fun followsTheTimeZone() {
        place(1, WidgetKind.CALENDAR)
        CalendarWidgetProvider().onReceive(context, Intent(Intent.ACTION_TIMEZONE_CHANGED))
        assertEquals(
            context.getString(R.string.calendar_empty),
            visibleTexts(shadowOf(manager).getViewFor(1)).single(),
        )
    }
}

class FakeCalendar : ContentProvider() {
    override fun onCreate() = true

    override fun query(
        uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, order: String?,
    ): Cursor {
        check(uri.toString().startsWith(Instances.CONTENT_URI.toString()))
        return MatrixCursor(projection).apply {
            checkNotNull(rows) { "broken" }.forEach { addRow(it) }
        }
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?) = 0

    companion object {
        /** Null for a provider that fails. */
        var rows: List<Array<Any?>>? = emptyList()
    }
}
