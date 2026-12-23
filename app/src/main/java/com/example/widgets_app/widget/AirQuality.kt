package com.example.widgets_app.widget

import android.content.Context
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.example.widgets_app.R
import java.io.IOException
import java.time.Duration
import java.time.Instant

/** The US air quality index, from 0 (clean) to about 500. */
data class AirReport(val fetchedAt: Instant, val index: Int) {
    fun isOlderThan(age: Duration, now: Instant): Boolean =
        fetchedAt.plus(age) < now || fetchedAt > now.plusSeconds(60)
}

/** The last air quality of each city, like [WeatherStore]. */
class AirStore(context: Context) {
    private val prefs = context.getSharedPreferences("air_quality", Context.MODE_PRIVATE)

    fun load(city: City): AirReport? {
        if (city == City.SAMPLE) return AirReport(Instant.now(), 53)
        val (time, index) = prefs.getString(key(city), null)?.split(' ')?.takeIf { it.size == 2 }
            ?: return null
        return AirReport(
            Instant.ofEpochMilli(time.toLongOrNull() ?: return null), index.toIntOrNull() ?: return null,
        )
    }

    /** Blocks. Throws [IOException] and keeps the old value if there is no valid new one. */
    fun fetch(city: City) = save(city, WeatherApi.fetchAirQuality(city), Instant.now())

    internal fun save(city: City, index: Int, now: Instant) =
        prefs.edit { putString(key(city), "${now.toEpochMilli()} $index") }

    /** Forgets cities that are not in [used], except recent ones. */
    fun prune(used: Collection<City>, now: Instant = Instant.now()) {
        val keep = used.map(::key).toSet()
        prefs.edit {
            for ((key, value) in prefs.all) {
                val time = (value as? String)?.substringBefore(' ')?.toLongOrNull() ?: 0
                val isOld = AirReport(Instant.ofEpochMilli(time), 0).isOlderThan(MAX_WEATHER_AGE, now)
                if (key !in keep && isOld) remove(key)
            }
        }
    }

    private fun key(city: City) = "${city.latitude},${city.longitude}"
}

/** Something measured on a scale, for widget_level. */
internal class Level(val value: Int, @get:StringRes val label: Int, val fraction: Float)

/** The names are the official ones of the WHO's UV index. */
internal fun uvLevel(value: Int) = Level(
    value,
    when {
        value <= 2 -> R.string.level_low
        value <= 5 -> R.string.level_moderate
        value <= 7 -> R.string.level_high
        value <= 10 -> R.string.level_very_high
        else -> R.string.level_extreme
    },
    fraction = value / 11f,
)

/** The names are the official ones of the US air quality index. */
internal fun airLevel(value: Int) = Level(
    value,
    when {
        value <= 50 -> R.string.air_good
        value <= 100 -> R.string.level_moderate
        value <= 150 -> R.string.air_sensitive
        value <= 200 -> R.string.air_unhealthy
        value <= 300 -> R.string.air_very_unhealthy
        else -> R.string.air_hazardous
    },
    fraction = value / 200f,
)
