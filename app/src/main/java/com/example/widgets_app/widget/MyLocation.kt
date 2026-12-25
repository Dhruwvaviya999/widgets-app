package com.example.widgets_app.widget

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import com.example.widgets_app.R
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The approximate location. The app doesn't ask for the location in the background, so Android only
 * gives it while the app is open or one of its widgets is visible. At other times [read] finds
 * nothing and widgets keep the last place.
 */
object MyLocation {
    const val PERMISSION = Manifest.permission.ACCESS_COARSE_LOCATION
    private const val TIMEOUT_MILLIS = 15_000L
    private const val MOVED_METERS = 3_000f

    /** Null without permission, or if the phone's location is off or can't be found. */
    suspend fun read(context: Context): City? {
        if (context.checkSelfPermission(PERMISSION) != PackageManager.PERMISSION_GRANTED) return null
        val manager = context.getSystemService(LocationManager::class.java)
        val provider = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .firstOrNull { manager.hasProvider(it) && manager.isProviderEnabled(it) } ?: return null
        val location = withTimeoutOrNull(TIMEOUT_MILLIS) {
            suspendCancellableCoroutine<Location?> { continuation ->
                val signal = CancellationSignal()
                continuation.invokeOnCancellation { signal.cancel() }
                manager.getCurrentLocation(provider, signal, context.mainExecutor) {
                    if (continuation.isActive) continuation.resume(it)
                }
            }
        } ?: manager.getLastKnownLocation(provider) ?: return null
        return City(
            name = context.getString(R.string.my_location),
            // About a kilometer, which is enough for the weather.
            latitude = (location.latitude * 100).roundToInt() / 100.0,
            longitude = (location.longitude * 100).roundToInt() / 100.0,
            isMyLocation = true,
        )
    }

    /**
     * Moves the widgets that use "my location" to where the phone is now. They stay at the old place
     * until there is a report for the new one.
     */
    suspend fun updatePlacedWidgets(context: Context) {
        val widgets = placedWidgets(context).filter { it.city?.isMyLocation == true }
        if (widgets.isEmpty()) return
        val here = read(context) ?: return
        val moved = widgets.filter { distance(it.city!!, here) > MOVED_METERS }
        if (moved.isEmpty()) return

        if (moved.any { it.kind != WidgetKind.AIR }) refreshOldWeather(context, listOf(here))
        if (moved.any { it.kind == WidgetKind.AIR }) refreshOldAirQuality(context, listOf(here))
        val store = WidgetConfigStore(context)
        for (widget in moved) {
            val hasReport =
                if (widget.kind == WidgetKind.AIR) AirStore(context).load(here) != null
                else WeatherStore(context).load(here) != null
            if (!hasReport) continue
            // Read again: the widget can have been changed during the download.
            val config = store.load(widget.kind, widget.appWidgetId)
            val content = config.content as WidgetContent.Weather
            if (content.city?.isMyLocation != true) continue
            store.save(widget.appWidgetId, config.copy(content = content.copy(city = here)))
            updateWidget(
                context, AppWidgetManager.getInstance(context), widget.kind, widget.appWidgetId,
            )
        }
    }

    private fun distance(a: City, b: City): Float {
        val result = FloatArray(1)
        Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, result)
        return result[0]
    }
}
