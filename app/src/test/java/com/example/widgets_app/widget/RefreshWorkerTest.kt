package com.example.widgets_app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.PowerManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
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

    @Test
    fun nothingIsDownloadedWhileTheBatterySaverIsOn() {
        val store = WidgetConfigStore(context)
        val city = City("Pune", 18.52, 73.86)
        val stock = Instrument("NSE_EQ|INE002A01018", "RELIANCE", "Reliance Industries", StockMarket.NSE)
        place(1, WidgetKind.WEATHER)
        store.save(1, WidgetConfig(content = WidgetContent.Weather(city)))
        place(2, WidgetKind.AIR)
        store.save(2, WidgetConfig(content = WidgetContent.Weather(city)))
        place(3, WidgetKind.STOCK)
        store.save(3, WidgetConfig(content = WidgetContent.Stock(stock)))
        val power = shadowOf(context.getSystemService(PowerManager::class.java))

        power.setIsPowerSaveMode(true)
        assertEquals(emptySet<String>(), hostsRequestedByARun())
        power.setIsPowerSaveMode(false)
        assertEquals(
            setOf("api.open-meteo.com", "air-quality-api.open-meteo.com", "api.upstox.com"),
            hostsRequestedByARun(),
        )
    }

    /** Runs the job without letting any request leave this computer. */
    private fun hostsRequestedByARun(): Set<String> {
        val hosts = CopyOnWriteArrayList<String>()
        val default = ProxySelector.getDefault()
        ProxySelector.setDefault(object : ProxySelector() {
            override fun select(uri: URI): List<Proxy> {
                hosts += uri.host
                // Nothing listens there.
                return listOf(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", 1)))
            }

            override fun connectFailed(uri: URI, address: SocketAddress, e: IOException) = Unit
        })
        try {
            val worker = TestListenableWorkerBuilder<RefreshWorker>(context).build()
            assertEquals(ListenableWorker.Result.success(), runBlocking { worker.doWork() })
        } finally {
            ProxySelector.setDefault(default)
        }
        return hosts.toSet()
    }

    private fun <T : Any> assertNotNullAnd(value: T?): T {
        assertNotNull(value)
        return value!!
    }
}
