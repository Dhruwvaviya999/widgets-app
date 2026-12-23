package com.example.widgets_app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class RefreshWorkerTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val manager = AppWidgetManager.getInstance(context)

    @Before
    fun setUp() = WorkManagerTestInitHelper.initializeTestWorkManager(context)

    private fun place(appWidgetId: Int, kind: WidgetKind) = shadowOf(manager).addBoundWidget(
        appWidgetId, AppWidgetProviderInfo().also { it.provider = kind.component(context) },
    )

    private fun activeWork(): List<WorkInfo> = WorkManager.getInstance(context)
        .getWorkInfosForUniqueWork(RefreshWorker.NAME).get().filter { !it.state.isFinished }

    @Test
    fun thereIsOnePeriodicJobWhileItIsNeeded() {
        place(1, WidgetKind.DATE)
        DateWidgetProvider().onEnabled(context)
        RefreshWorker.sync(context)
        assertEquals(0, activeWork().size)

        place(2, WidgetKind.BATTERY)
        BatteryWidgetProvider().onEnabled(context)
        val work = activeWork().single()
        assertEquals(
            TimeUnit.MINUTES.toMillis(15), assertNotNullAnd(work.periodicityInfo).repeatIntervalMillis,
        )
        place(3, WidgetKind.GLANCE)
        GlanceWidgetProvider().onEnabled(context)
        assertEquals(work.id, activeWork().single().id)
    }

    @Test
    fun updatesNeverStartWork() {
        WidgetKind.entries.forEachIndexed { index, kind -> place(index + 1, kind) }
        for (kind in WidgetKind.entries) {
            val provider = kind.provider.getDeclaredConstructor().newInstance()
            provider.onUpdate(context, manager, manager.getAppWidgetIds(kind.component(context)))
        }
        assertEquals(0, activeWork().size)
    }

    private fun <T : Any> assertNotNullAnd(value: T?): T {
        assertNotNull(value)
        return value!!
    }
}
