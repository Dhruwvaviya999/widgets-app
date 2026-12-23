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
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun onlyWidgetsThatUseMyLocationMove() {
        val manager = AppWidgetManager.getInstance(context)
        val london = City("London", 51.51, -0.13)
        val store = WidgetConfigStore(context)
        fun place(id: Int, city: City) {
            val kind = WidgetKind.WEATHER
            shadowOf(manager).addBoundWidget(
                id, AppWidgetProviderInfo().also { it.provider = kind.component(context) },
            )
            store.save(id, kind.defaultConfig.copy(content = WidgetContent.Weather(city)))
        }
        fun cityOf(id: Int) =
            (store.load(WidgetKind.WEATHER, id).content as WidgetContent.Weather).city
        place(1, london)
        place(2, london.copy(isMyLocation = true))
        // A recent report, so that nothing has to be downloaded.
        WeatherStore(context).save(paris, MINIMAL_ANSWER, Instant.now())
        beInParis()
        await { MyLocation.updatePlacedWidgets(context) }
        assertEquals(london, cityOf(1))
        assertEquals(paris, cityOf(2))
    }

    private companion object {
        const val MINIMAL_ANSWER = """{"utc_offset_seconds":0,
            "current":{"temperature_2m":5.6,"is_day":1,"weather_code":3},
            "hourly":{"time":[]},"daily":{"time":[]}}"""
    }
}
