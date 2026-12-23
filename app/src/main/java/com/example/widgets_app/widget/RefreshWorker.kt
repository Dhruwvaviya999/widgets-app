package com.example.widgets_app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Redraws the widgets that show the battery, the weather, events or the date every 15 minutes. The other widgets
 * never need it. Changes in the calendar are shown sooner by [CalendarWorker].
 *
 * There is only this one periodic job. Don't enqueue one-time work from onUpdate: when WorkManager
 * runs out of work it disables a component, which makes the system send another onUpdate.
 */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val (airWidgets, widgets) =
            placedWidgets(applicationContext).partition { it.kind == WidgetKind.AIR }
        val cities = widgets.mapNotNull { it.city }
        refreshOldWeather(applicationContext, cities)
        WeatherStore(applicationContext).prune(cities)
        val airCities = airWidgets.mapNotNull { it.city }
        refreshOldAirQuality(applicationContext, airCities)
        AirStore(applicationContext).prune(airCities)

        // Watches again if the permission was given in the system settings.
        CalendarWorker.sync(applicationContext)

        val manager = AppWidgetManager.getInstance(applicationContext)
        // Read again: widgets can have been changed or removed during the download.
        for (widget in placedWidgets(applicationContext)) {
            updateWidget(applicationContext, manager, widget.kind, widget.appWidgetId)
        }
        return Result.success()
    }

    companion object {
        internal const val NAME = "refresh_widgets"

        /** Starts the job if there are widgets that need it, and stops it if there are none. */
        fun sync(context: Context) {
            CalendarWorker.sync(context)
            val workManager = WorkManager.getInstance(context)
            if (placedWidgets(context).isNotEmpty()) {
                workManager.enqueueUniquePeriodicWork(
                    NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES).build(),
                )
            } else {
                workManager.cancelUniqueWork(NAME)
                WeatherStore(context).prune(emptyList())
                AirStore(context).prune(emptyList())
            }
        }
    }
}

/** A widget on the home screen that shows something that has to be refreshed. */
internal class RefreshedWidget(val kind: WidgetKind, val appWidgetId: Int, val config: WidgetConfig) {
    val city get() = (config.content as? WidgetContent.Weather)?.city
}

internal fun placedWidgets(context: Context): List<RefreshedWidget> {
    val manager = AppWidgetManager.getInstance(context)
    val store = WidgetConfigStore(context)
    return WidgetKind.entries.filter { it.needsRefresh }.flatMap { kind ->
        manager.getAppWidgetIds(kind.component(context))
            .map { RefreshedWidget(kind, it, store.load(kind, it)) }
    }
}

/** Downloads the weather for [cities] whose last report is too old. Failures keep the old report. */
internal suspend fun refreshOldWeather(context: Context, cities: List<City>) {
    val store = WeatherStore(context)
    val now = Instant.now()
    refreshOld(cities, { store.load(it)?.isOlderThan(MAX_WEATHER_AGE, now) != false }, store::fetch)
}

/** The same for the air quality, which comes from another service. */
internal suspend fun refreshOldAirQuality(context: Context, cities: List<City>) {
    val store = AirStore(context)
    val now = Instant.now()
    refreshOld(cities, { store.load(it)?.isOlderThan(MAX_WEATHER_AGE, now) != false }, store::fetch)
}

private suspend fun refreshOld(
    cities: List<City>,
    isOld: (City) -> Boolean,
    fetch: (City) -> Unit,
) = withContext(Dispatchers.IO) {
    for (city in cities.distinctBy { it.latitude to it.longitude }) {
        ensureActive()
        if (!isOld(city)) continue
        try {
            fetch(city)
        } catch (_: IOException) {
            // Tried again by the next run.
        }
    }
}
