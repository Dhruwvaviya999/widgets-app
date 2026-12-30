package com.example.widgets_app.widget

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.edit
import androidx.core.text.util.LocalePreferences
import com.example.widgets_app.R
import java.io.IOException
import java.net.URLEncoder
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt
import org.json.JSONException
import org.json.JSONObject

data class City(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    /** Follows the phone: [MyLocation] updates the coordinates. */
    val isMyLocation: Boolean = false,
) {
    companion object {
        /** Stands for "any city" in the gallery and the widget picker. Never requested online. */
        val SAMPLE = City("Weather", 0.0, 0.0)
    }
}

/** A search result; [region] tells cities with the same name apart. */
data class CityMatch(val city: City, val region: String)

enum class TemperatureUnit {
    SYSTEM, CELSIUS, FAHRENHEIT;

    fun format(celsius: Double): String {
        val fahrenheit = this == FAHRENHEIT || this == SYSTEM &&
            LocalePreferences.getTemperatureUnit() == LocalePreferences.TemperatureUnit.FAHRENHEIT
        return "${(if (fahrenheit) celsius * 9 / 5 + 32 else celsius).roundToInt()}°"
    }
}

enum class WeatherCondition(
    @get:StringRes val label: Int,
    @get:DrawableRes private val dayIcon: Int,
    @get:DrawableRes private val dayPicture: Int,
    @get:DrawableRes private val nightIcon: Int = dayIcon,
    @get:DrawableRes private val nightPicture: Int = dayPicture,
) {
    CLEAR(
        R.string.weather_clear,
        R.drawable.weather_clear_day,
        R.drawable.weather_color_clear_day,
        R.drawable.weather_clear_night,
        R.drawable.weather_color_clear_night,
    ),
    MOSTLY_CLEAR(
        R.string.weather_mostly_clear,
        R.drawable.weather_clear_day,
        R.drawable.weather_color_mostly_clear_day,
        R.drawable.weather_clear_night,
        R.drawable.weather_color_mostly_clear_night,
    ),
    PARTLY_CLOUDY(
        R.string.weather_partly_cloudy,
        R.drawable.weather_partly_cloudy_day,
        R.drawable.weather_color_partly_cloudy_day,
        R.drawable.weather_partly_cloudy_night,
        R.drawable.weather_color_partly_cloudy_night,
    ),
    CLOUDY(R.string.weather_cloudy, R.drawable.weather_cloudy, R.drawable.weather_color_cloudy),
    FOG(R.string.weather_fog, R.drawable.weather_fog, R.drawable.weather_color_fog),
    DRIZZLE(R.string.weather_drizzle, R.drawable.weather_rain, R.drawable.weather_color_drizzle),
    RAIN(R.string.weather_rain, R.drawable.weather_rain, R.drawable.weather_color_rain),
    HEAVY_RAIN(R.string.weather_heavy_rain, R.drawable.weather_rain, R.drawable.weather_color_heavy_rain),
    SHOWERS(
        R.string.weather_showers,
        R.drawable.weather_rain,
        R.drawable.weather_color_showers_day,
        R.drawable.weather_rain,
        R.drawable.weather_color_showers_night,
    ),
    SLEET(R.string.weather_sleet, R.drawable.weather_rain, R.drawable.weather_color_sleet),
    SNOW(R.string.weather_snow, R.drawable.weather_snow, R.drawable.weather_color_snow),
    THUNDER(R.string.weather_thunder, R.drawable.weather_thunder, R.drawable.weather_color_thunder),
    HAIL(R.string.weather_hail, R.drawable.weather_thunder, R.drawable.weather_color_hail);

    /** In a single color, to be tinted. */
    @DrawableRes
    fun icon(isDay: Boolean): Int = if (isDay) dayIcon else nightIcon

    /** In its own colors, which can be seen on light and dark widgets. */
    @DrawableRes
    fun picture(isDay: Boolean): Int = if (isDay) dayPicture else nightPicture

    companion object {
        /** [code] is a WMO weather code. */
        fun of(code: Int): WeatherCondition = when (code) {
            0 -> CLEAR
            1 -> MOSTLY_CLEAR
            2 -> PARTLY_CLOUDY
            45, 48 -> FOG
            51, 53, 55 -> DRIZZLE
            56, 57, 66, 67 -> SLEET
            61, 63 -> RAIN
            65, 82 -> HEAVY_RAIN
            80, 81 -> SHOWERS
            71, 73, 75, 77, 85, 86 -> SNOW
            95 -> THUNDER
            96, 99 -> HAIL
            else -> CLOUDY
        }
    }
}

data class HourForecast(
    val time: Instant,
    val temperature: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    /** This and the rest are null if the report was saved by an older version of the app. */
    val uvIndex: Double? = null,
    /** In percent. */
    val rainChance: Int? = null,
    /** In km/h. */
    val windSpeed: Double? = null,
    /** Where the wind comes from, in degrees clockwise from the north. */
    val windDirection: Int? = null,
)

data class DayForecast(
    val date: LocalDate,
    val high: Double,
    val low: Double,
    val condition: WeatherCondition,
    /** Null on days without one, near the poles. */
    val sunrise: Instant? = null,
    val sunset: Instant? = null,
)

/** Temperatures are always in Celsius here; widgets convert them when they are drawn. */
data class WeatherReport(
    val fetchedAt: Instant,
    /** The city's own time zone. */
    val offset: ZoneOffset,
    val temperature: Double,
    val condition: WeatherCondition,
    val isDay: Boolean,
    val hours: List<HourForecast>,
    val days: List<DayForecast>,
) {
    fun isOlderThan(age: Duration, now: Instant): Boolean =
        // A time in the future means that the clock was set back, so the age is unknown.
        fetchedAt.plus(age) < now || fetchedAt > now.plusSeconds(60)

    fun today(now: Instant): DayForecast? {
        val date = now.atOffset(offset).toLocalDate()
        return days.firstOrNull { it.date == date }
    }

    /**
     * What the sky looks like at [now]. While it is clear, the sun also rises and sets, since the same
     * picture would otherwise be there for days.
     */
    @DrawableRes
    fun picture(now: Instant): Int {
        val sunrise = today(now)?.sunrise
        val sunset = today(now)?.sunset
        // The report can be from before the sun went down.
        if (sunrise == null || sunset == null) return condition.picture(isDay)
        val isClear = condition == WeatherCondition.CLEAR || condition == WeatherCondition.MOSTLY_CLEAR
        return when {
            isClear && now > sunrise - LOW_SUN && now < sunrise + LOW_SUN -> R.drawable.weather_color_sunrise
            isClear && now > sunset - LOW_SUN && now < sunset + LOW_SUN -> R.drawable.weather_color_sunset
            else -> condition.picture(isDay = now >= sunrise && now < sunset)
        }
    }

    /** Starts with the hour that [now] is in. */
    fun hoursFrom(now: Instant): List<HourForecast> =
        hours.filter { it.time > now.minus(1, ChronoUnit.HOURS) }

    /**
     * What to show as the weather at [now]. For an old report that is its forecast for this hour,
     * as long as it reaches that far.
     */
    fun asOf(now: Instant): WeatherReport {
        if (!isOlderThan(MAX_WEATHER_AGE, now)) return this
        val hour = hoursFrom(now).firstOrNull()?.takeIf { it.time <= now } ?: return this
        return copy(temperature = hour.temperature, condition = hour.condition, isDay = hour.isDay)
    }

    fun daysAfter(now: Instant): List<DayForecast> {
        val date = now.atOffset(offset).toLocalDate()
        return days.filter { it.date > date }
    }

    companion object {
        /** How long before and after it crosses the horizon the sun looks like it. */
        private val LOW_SUN: Duration = Duration.ofMinutes(40)

        /** How much warmer or colder than at first it gets in 24 hours. */
        private val SAMPLE_DAY = listOf(
            0.0, 1.2, 2.0, 1.9, 0.9, -0.6, -2.2, -3.6, -4.8, -5.7, -6.4, -6.9,
            -7.3, -7.6, -7.7, -7.3, -6.4, -5.0, -3.5, -2.2, -1.2, -0.5, -0.2, -0.1,
        )
        private val SAMPLE_RAIN = listOf(40, 20, 0, 0, 10, 30, 60, 40)

        /** Made up, for the gallery and the widget picker. */
        fun sample(now: Instant): WeatherReport {
            val conditions = listOf(
                WeatherCondition.PARTLY_CLOUDY, WeatherCondition.CLEAR, WeatherCondition.CLEAR,
                WeatherCondition.CLOUDY, WeatherCondition.RAIN, WeatherCondition.PARTLY_CLOUDY,
            )
            val hour = now.truncatedTo(ChronoUnit.HOURS)
            val today = now.atOffset(ZoneOffset.UTC).toLocalDate()
            return WeatherReport(
                fetchedAt = now,
                offset = ZoneOffset.UTC,
                temperature = 22.0,
                condition = conditions[0],
                isDay = true,
                hours = List(48) {
                    val temperature = 22.0 + SAMPLE_DAY[it % SAMPLE_DAY.size]
                    HourForecast(
                        hour.plus(it.toLong(), ChronoUnit.HOURS), temperature, conditions[it % 6], true, 6.0,
                        rainChance = SAMPLE_RAIN[it / 3 % SAMPLE_RAIN.size], windSpeed = 14.0, windDirection = 225,
                    )
                },
                days = List(7) {
                    DayForecast(
                        today.plusDays(it.toLong()), 24.0 - it % 3, 15.0 - it % 2, conditions[it % 6],
                        sunrise = today.plusDays(it.toLong()).atTime(6, 53).toInstant(ZoneOffset.UTC),
                        sunset = today.plusDays(it.toLong()).atTime(19, 13).toInstant(ZoneOffset.UTC),
                    )
                },
            )
        }
    }
}

/**
 * The last report of each city. Widgets are always drawn from here, so they never wait for the
 * network and keep showing the last result while the phone is offline.
 */
class WeatherStore(context: Context) {
    private val prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE)

    fun load(city: City): WeatherReport? {
        if (city == City.SAMPLE) return WeatherReport.sample(Instant.now())
        return prefs.getString(key(city), null)?.let(::decode)
    }

    /** Blocks. Throws [IOException] and keeps the old report if there is no valid new one. */
    fun fetch(city: City) = save(city, WeatherApi.fetchForecast(city), Instant.now())

    internal fun save(city: City, answer: String, now: Instant) {
        WeatherApi.parseReport(answer, now) // Never replace a good report by a broken one.
        prefs.edit { putString(key(city), "${now.toEpochMilli()} $answer") }
    }

    /** Forgets cities that are not in [used], except recent ones: a widget may be about to use them. */
    fun prune(used: Collection<City>, now: Instant = Instant.now()) {
        val keep = used.map(::key).toSet()
        prefs.edit {
            for ((key, value) in prefs.all) {
                if (key in keep) continue
                val report = (value as? String)?.let(::decode)
                if (report == null || report.isOlderThan(MAX_WEATHER_AGE, now)) remove(key)
            }
        }
    }

    private fun decode(value: String): WeatherReport? = try {
        val fetchedAt = value.substringBefore(' ').toLong()
        WeatherApi.parseReport(value.substringAfter(' '), Instant.ofEpochMilli(fetchedAt))
    } catch (_: NumberFormatException) {
        null
    } catch (_: IOException) {
        null
    }

    private fun key(city: City) = "${city.latitude},${city.longitude}"
}

/** Weather that is older than this is requested again. */
val MAX_WEATHER_AGE: Duration = Duration.ofHours(1)

/** Open-Meteo.com: needs no key or account. All calls block and throw [IOException] on failure. */
object WeatherApi {
    fun searchCities(query: String): List<CityMatch> = parseCities(
        httpGet(
            "https://geocoding-api.open-meteo.com/v1/search?count=5&format=json" +
                "&language=${Locale.getDefault().language}" +
                "&name=${URLEncoder.encode(query, "UTF-8")}",
        ),
    )

    /** The answer as it was sent, to be read by [parseReport]. */
    fun fetchForecast(city: City): String = httpGet(
        "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${city.latitude}&longitude=${city.longitude}" +
            "&current=temperature_2m,weather_code,is_day" +
            "&hourly=temperature_2m,weather_code,is_day,uv_index" +
            ",precipitation_probability,wind_speed_10m,wind_direction_10m" +
            "&daily=temperature_2m_max,temperature_2m_min,weather_code,sunrise,sunset" +
            "&timezone=auto&timeformat=unixtime&forecast_days=7&forecast_hours=48",
    )

    /** The current US air quality index. */
    fun fetchAirQuality(city: City): Int = parseAirQuality(
        httpGet(
            "https://air-quality-api.open-meteo.com/v1/air-quality" +
                "?latitude=${city.latitude}&longitude=${city.longitude}&current=us_aqi",
        ),
    )

    internal fun parseAirQuality(json: String): Int =
        parse(json) { it.getJSONObject("current").getInt("us_aqi") }

    internal fun parseCities(json: String): List<CityMatch> = parse(json) { root ->
        // The service leaves "results" out when nothing matches.
        val results = root.optJSONArray("results") ?: return@parse emptyList()
        List(results.length()) { index ->
            val item = results.getJSONObject(index)
            CityMatch(
                City(item.getString("name"), item.getDouble("latitude"), item.getDouble("longitude")),
                region = listOf(item.optString("admin1"), item.optString("country"))
                    .filter { it.isNotEmpty() }.distinct().joinToString(),
            )
        }
    }

    internal fun parseReport(json: String, fetchedAt: Instant): WeatherReport = parse(json) { root ->
        val offset = ZoneOffset.ofTotalSeconds(root.getInt("utc_offset_seconds"))
        val current = root.getJSONObject("current")
        val hourly = root.getJSONObject("hourly")
        val daily = root.getJSONObject("daily")
        WeatherReport(
            fetchedAt = fetchedAt,
            offset = offset,
            temperature = current.getDouble("temperature_2m"),
            condition = WeatherCondition.of(current.getInt("weather_code")),
            isDay = current.getInt("is_day") == 1,
            hours = List(hourly.getJSONArray("time").length()) {
                HourForecast(
                    time = Instant.ofEpochSecond(hourly.getJSONArray("time").getLong(it)),
                    temperature = hourly.getJSONArray("temperature_2m").getDouble(it),
                    condition = WeatherCondition.of(hourly.getJSONArray("weather_code").getInt(it)),
                    isDay = hourly.getJSONArray("is_day").getInt(it) == 1,
                    uvIndex = hourly.optNumber("uv_index", it),
                    rainChance = hourly.optNumber("precipitation_probability", it)?.roundToInt(),
                    windSpeed = hourly.optNumber("wind_speed_10m", it),
                    windDirection = hourly.optNumber("wind_direction_10m", it)?.roundToInt(),
                )
            },
            days = List(daily.getJSONArray("time").length()) {
                val sunrise = daily.optTime("sunrise", it)
                val sunset = daily.optTime("sunset", it)
                // The service sends the same time for both if the sun stays down all day.
                val hasSun = sunrise != sunset
                DayForecast(
                    date = Instant.ofEpochSecond(daily.getJSONArray("time").getLong(it))
                        .atOffset(offset).toLocalDate(),
                    high = daily.getJSONArray("temperature_2m_max").getDouble(it),
                    low = daily.getJSONArray("temperature_2m_min").getDouble(it),
                    condition = WeatherCondition.of(daily.getJSONArray("weather_code").getInt(it)),
                    sunrise = sunrise.takeIf { hasSun },
                    sunset = sunset.takeIf { hasSun },
                )
            },
        )
    }

    private fun JSONObject.optNumber(name: String, index: Int): Double? =
        optJSONArray(name)?.optDouble(index)?.takeIf(Double::isFinite)

    private fun JSONObject.optTime(name: String, index: Int): Instant? =
        optJSONArray(name)?.optLong(index)?.takeIf { it > 0 }?.let(Instant::ofEpochSecond)

    private inline fun <T> parse(json: String, read: (JSONObject) -> T): T = try {
        read(JSONObject(json))
    } catch (e: JSONException) {
        throw IOException("Unexpected answer from the weather service", e)
    } catch (e: DateTimeException) {
        throw IOException("Unexpected answer from the weather service", e)
    }
}
