package com.example.widgets_app.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [31, 37])
class MyLocationTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = context.applicationContext as Application
    private val locations = shadowOf(context.getSystemService(LocationManager::class.java))
    private val paris = City("My location", 48.86, 2.35, isMyLocation = true)

    @Before
    fun setUp() = WorkManagerTestInitHelper.initializeTestWorkManager(context)

    private fun beInParis() {
        shadowOf(app).grantPermissions(MyLocation.PERMISSION)
        locations.setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        locations.simulateLocation(
            Location(LocationManager.NETWORK_PROVIDER).apply {
                latitude = 48.85661
                longitude = 2.35222
                time = System.currentTimeMillis()
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            },
        )
    }

    /** Runs [block] in the background while this thread handles the callbacks of the system. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> await(block: suspend () -> T): T {
        val result = CoroutineScope(Dispatchers.Default).async { block() }
        val end = System.nanoTime() + 10_000_000_000
        while (!result.isCompleted && System.nanoTime() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue(result.isCompleted)
        return result.getCompleted()
    }

    @Test
    fun readsOnlyAnApproximateLocation() {
        beInParis()
        assertEquals(paris, await { MyLocation.read(context) })
    }

    @Test
    fun findsNothingWithoutPermission() {
        beInParis()
        shadowOf(app).denyPermissions(MyLocation.PERMISSION)
        assertNull(await { MyLocation.read(context) })
    }

    private val london = City("London", 51.51, -0.13)
    private val store = WidgetConfigStore(context)

    private fun place(id: Int, city: City) {
        val kind = WidgetKind.WEATHER
        shadowOf(AppWidgetManager.getInstance(context)).addBoundWidget(
            id, AppWidgetProviderInfo().also { it.provider = kind.component(context) },
        )
        store.save(id, kind.defaultConfig.copy(content = WidgetContent.Weather(city)))
    }

    private fun cityOf(id: Int) =
        (store.load(WidgetKind.WEATHER, id).content as WidgetContent.Weather).city

    @Test
    fun onlyWidgetsThatUseMyLocationMove() {
        place(1, london)
        place(2, london.copy(isMyLocation = true))
        // A recent report, so that nothing has to be downloaded.
        WeatherStore(context).save(paris, MINIMAL_ANSWER, Instant.now())
        beInParis()
        await { MyLocation.updatePlacedWidgets(context) }
        assertEquals(london, cityOf(1))
        assertEquals(paris, cityOf(2))
    }

    @Test
    fun thePeriodicJobMovesWidgetsToo() {
        place(1, london)
        place(2, london.copy(isMyLocation = true))
        for (city in listOf(paris, london)) WeatherStore(context).save(city, MINIMAL_ANSWER, Instant.now())
        beInParis()
        val worker = TestListenableWorkerBuilder<RefreshWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), await { worker.doWork() })
        assertEquals(london, cityOf(1))
        assertEquals(paris, cityOf(2))
    }

    @Test
    fun widgetsStayWhileTheWeatherOfTheNewPlaceIsMissing() {
        val before = london.copy(isMyLocation = true)
        place(1, before)
        beInParis()
        val default = ProxySelector.getDefault()
        // Nothing listens there, so that no request leaves this computer.
        ProxySelector.setDefault(object : ProxySelector() {
            override fun select(uri: URI) =
                listOf(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", 1)))

            override fun connectFailed(uri: URI, address: SocketAddress, e: IOException) = Unit
        })
        try {
            await { MyLocation.updatePlacedWidgets(context) }
        } finally {
            ProxySelector.setDefault(default)
        }
        assertEquals(before, cityOf(1))
    }

    private companion object {
        const val MINIMAL_ANSWER = """{"utc_offset_seconds":0,
            "current":{"temperature_2m":5.6,"is_day":1,"weather_code":3},
            "hourly":{"time":[]},"daily":{"time":[]}}"""
    }
}
