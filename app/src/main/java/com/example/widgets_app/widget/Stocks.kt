package com.example.widgets_app.widget

import android.content.Context
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.example.widgets_app.R
import java.io.IOException
import java.net.URLEncoder
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private val INDIA: ZoneId = ZoneId.of("Asia/Kolkata")

/**
 * In the order of the search results if everything else is equal.
 *
 * [open] and [close] are in Indian time. Null for prices from all over the world.
 */
enum class StockMarket(@get:StringRes val label: Int, val open: LocalTime?, val close: LocalTime?) {
    MCX(R.string.market_mcx, LocalTime.of(9, 0), LocalTime.of(23, 30)),
    NSE(R.string.market_nse, LocalTime.of(9, 0), LocalTime.of(15, 30)),
    BSE(R.string.market_bse, LocalTime.of(9, 0), LocalTime.of(15, 30)),
    WORLD(R.string.market_world, null, null);

    /**
     * True if there can be a newer price than the one from [fetchedAt]: every few minutes while the
     * market is open, and once after it has closed. Holidays aren't known, but cost little.
     * The prices of the world never rest, so to save battery they are loaded less often at night.
     */
    fun isDue(fetchedAt: Instant, now: Instant): Boolean {
        val age = Duration.between(fetchedAt, now)
        // A time in the future means that the clock was set back.
        if (age < Duration.ofMinutes(-1)) return true
        if (age < MIN_AGE) return false
        val time = now.atZone(INDIA)
        if (open == null || close == null) return when {
            time.dayOfWeek == DayOfWeek.SUNDAY -> age > Duration.ofHours(12)
            time.toLocalTime() < NIGHT_END -> age >= MIN_AGE_AT_NIGHT
            else -> true
        }
        fun end(date: LocalDate) = date.atTime(close).atZone(INDIA).plus(AFTER_CLOSE)
        fun isTradingDay(date: LocalDate) = date.dayOfWeek < DayOfWeek.SATURDAY
        val today = time.toLocalDate()
        val isOpen = isTradingDay(today) && time.toLocalTime() >= open && time < end(today)
        if (isOpen) return true
        val lastEnd = generateSequence(today) { it.minusDays(1) }
            .filter(::isTradingDay).map(::end).first { it <= time }
        return fetchedAt < lastEnd.toInstant()
    }

    private companion object {
        /** Shorter than the time between two runs of [RefreshWorker]. */
        val MIN_AGE: Duration = Duration.ofMinutes(10)
        /** The night starts at midnight. */
        val NIGHT_END: LocalTime = LocalTime.of(7, 0)
        /** A bit less than an hour, so that every fourth run is enough even if it is early. */
        val MIN_AGE_AT_NIGHT: Duration = Duration.ofMinutes(55)
        /** The last trades take a while to arrive. MCX is open longer in winter. */
        val AFTER_CLOSE: Duration = Duration.ofMinutes(29)
    }
}

/** Something with a price. [key] is what the service calls it, see [Instrument.isFuture]. */
data class Instrument(
    val key: String,
    /** Short, such as "RELIANCE". */
    val symbol: String,
    val name: String,
    val market: StockMarket,
) {
    /**
     * A commodity is only traded as contracts that end every month or two. Its [key] is
     * [FUTURE_PREFIX] and the [symbol], and the prices are those of the contract that ends next.
     */
    val isFuture get() = key.startsWith(FUTURE_PREFIX)

    /** An index has points and no currency. */
    val hasRupees get() = market != StockMarket.WORLD && "_INDEX|" !in key

    companion object {
        const val FUTURE_PREFIX = "FUTURE|"

        /** Stands for any stock in the gallery and the widget picker. Never requested online. */
        val SAMPLE = Instrument("sample", "STOCK", "Your stock", StockMarket.NSE)
    }
}

enum class StockRange(@get:StringRes val label: Int, val days: Long) {
    DAY(R.string.range_day, 0),
    WEEK(R.string.range_week, 7),
    MONTH(R.string.range_month, 31),
    HALF_YEAR(R.string.range_half_year, 183),
    YEAR(R.string.range_year, 366),
}

/** What a widget shows: the graph of [instrument] for [range]. */
data class StockQuery(val instrument: Instrument, val range: StockRange)

data class Candle(val time: Instant, val open: Double, val high: Double, val low: Double, val close: Double)

data class StockReport(
    val fetchedAt: Instant,
    /** What the change is compared with: the last price of the day before, or the first of the range. */
    val base: Double,
    val high: Double,
    val low: Double,
    val times: List<Instant>,
    /** At [times], oldest first. Never empty. */
    val prices: List<Double>,
) {
    val price get() = prices.last()
    val change get() = price - base
    val changePercent get() = if (base == 0.0) 0.0 else 100 * change / base

    fun toJson(): String = JSONObject()
        .put("fetchedAt", fetchedAt.toEpochMilli())
        .put("base", base).put("high", high).put("low", low)
        .put("times", JSONArray(times.map { it.epochSecond }))
        .put("prices", JSONArray(prices))
        .toString()

    companion object {
        fun of(candles: List<Candle>, base: Double, fetchedAt: Instant) = StockReport(
            fetchedAt, base, candles.maxOf { it.high }, candles.minOf { it.low },
            candles.map { it.time }, candles.map { it.close },
        )

        /** Null if it can't be read. */
        fun fromJson(json: String): StockReport? = try {
            val root = JSONObject(json)
            val times = root.getJSONArray("times")
            val prices = root.getJSONArray("prices")
            StockReport(
                Instant.ofEpochMilli(root.getLong("fetchedAt")),
                root.getDouble("base"), root.getDouble("high"), root.getDouble("low"),
                List(times.length()) { Instant.ofEpochSecond(times.getLong(it)) },
                List(prices.length(), prices::getDouble),
            ).takeIf { it.prices.isNotEmpty() && it.prices.size == it.times.size }
        } catch (_: JSONException) {
            null
        }

        /** Made up, for the gallery and the widget picker. */
        fun sample(now: Instant): StockReport {
            val steps = listOf(
                0, 4, 3, 7, 12, 10, 9, 14, 13, 18, 16, 12, 10, 13, 17, 22, 21, 25, 24, 20, 23, 28, 31, 29, 34, 33, 38,
            )
            val prices = steps.map { 1480.0 + it }
            val start = now.atZone(INDIA).toLocalDate().atTime(9, 15).atZone(INDIA).toInstant()
            return StockReport(
                now, 1490.0, prices.max() + 3, prices.min() - 2,
                prices.indices.map { start.plusSeconds(it * 750L) }, prices,
            )
        }
    }
}

/** The last prices of each query. Widgets are always drawn from here, like [WeatherStore]. */
class StockStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("stocks", Context.MODE_PRIVATE)

    fun load(query: StockQuery): StockReport? {
        if (query.instrument == Instrument.SAMPLE) return StockReport.sample(Instant.now())
        return prefs.getString(key(query), null)?.let(StockReport::fromJson)
    }

    /** Blocks. Throws [IOException] and keeps the old prices if there are no valid new ones. */
    fun fetch(query: StockQuery) {
        val key = query.instrument.run {
            if (isFuture) InstrumentList(context).contract(symbol, LocalDate.now(INDIA)) else key
        }
        save(query, StockApi.fetch(key, query.instrument.market, query.range, Instant.now()))
    }

    internal fun save(query: StockQuery, report: StockReport) =
        prefs.edit { putString(key(query), report.toJson()) }

    /** Forgets what is not in [used], except recent prices: a widget may be about to use them. */
    fun prune(used: Collection<StockQuery>, now: Instant = Instant.now()) {
        val keep = used.map(::key).toSet()
        val limit = now.minus(Duration.ofHours(1))
        prefs.edit {
            for ((key, value) in prefs.all) {
                if (key in keep) continue
                val report = (value as? String)?.let(StockReport::fromJson)
                if (report == null || report.fetchedAt < limit) remove(key)
            }
        }
    }

    private fun key(query: StockQuery) = "${query.range.name} ${query.instrument.key}"
}

/** Which prices are requested right now, and which ones couldn't be. Only known while the app runs. */
object StockRefresh {
    private val loading = ConcurrentHashMap.newKeySet<StockQuery>()
    private val failed = ConcurrentHashMap.newKeySet<StockQuery>()

    fun isLoading(query: StockQuery) = query in loading
    fun hasFailed(query: StockQuery) = query in failed

    /** False if somebody else is already doing it. */
    internal fun start(query: StockQuery): Boolean = loading.add(query)

    internal fun finish(query: StockQuery, isSuccess: Boolean) {
        loading.remove(query)
        if (isSuccess) failed.remove(query) else failed.add(query)
    }

    /** Blocks. Returns false if there are no new prices. */
    fun fetch(context: Context, query: StockQuery): Boolean {
        var isSuccess = false
        try {
            StockStore(context).fetch(query)
            isSuccess = true
        } catch (_: IOException) {
            // The widget says so.
        } finally {
            finish(query, isSuccess)
        }
        return isSuccess
    }
}

/**
 * The charts of the broker Upstox, which need no account. Its rules allow this for private use, but
 * not in an app that shows prices to other people. All calls block and throw [IOException].
 */
object StockApi {
    private const val URL = "https://api.upstox.com/v3/historical-candle/"

    fun fetch(key: String, market: StockMarket, range: StockRange, now: Instant): StockReport {
        val today = now.atZone(INDIA).toLocalDate()
        if (range == StockRange.DAY && market == StockMarket.WORLD) {
            val all = candles(key, "minutes/5", today.minusDays(7), today).filter { it.day < today } +
                candlesOfToday(key, "minutes/5")
            val session = lastSession(all)
            if (session.isEmpty()) throw IOException("No prices")
            val before = all.lastOrNull { it.time < session.first().time }
            return StockReport.of(session, before?.close ?: session.first().open, now)
        }
        if (range == StockRange.DAY) {
            // Before the market opens, and on holidays, the last day that had prices.
            val candles = candlesOfToday(key, "minutes/5")
                .ifEmpty { lastDay(candles(key, "minutes/5", today.minusDays(7), today)) }
            val day = candles.lastOrNull()?.day ?: throw IOException("No prices")
            val before = candles(key, "days/1", today.minusDays(12), today).lastOrNull { it.day < day }
            return StockReport.of(candles, before?.close ?: candles.first().open, now)
        }
        val unit = if (range == StockRange.WEEK) "minutes/30" else "days/1"
        val older = candles(key, unit, today.minusDays(range.days), today).filter { it.day < today }
        val current = candlesOfToday(key, "minutes/30").filter { it.day == today }
        val candles = older + if (range == StockRange.WEEK) current else listOfNotNull(joined(current))
        if (candles.isEmpty()) throw IOException("No prices")
        return StockReport.of(candles, candles.first().open, now)
    }

    private val Candle.day: LocalDate get() = time.atZone(INDIA).toLocalDate()

    internal fun lastDay(candles: List<Candle>): List<Candle> {
        val day = candles.lastOrNull()?.day
        return candles.filter { it.day == day }
    }

    /**
     * What was traded since the last long break, but not more than a day. In India, America's day of
     * trading goes on after midnight.
     */
    internal fun lastSession(candles: List<Candle>): List<Candle> {
        val sessions = mutableListOf<MutableList<Candle>>()
        for (candle in candles) {
            val last = sessions.lastOrNull()?.last()
            val isNew = last == null || Duration.between(last.time, candle.time) >= Duration.ofHours(3)
            if (isNew) sessions += mutableListOf(candle) else sessions.last() += candle
        }
        // Now and then there is a single price in the middle of the break.
        val session = sessions.lastOrNull { it.size >= 3 } ?: return candles.takeLast(1)
        val start = session.last().time.minus(Duration.ofDays(1))
        return session.filter { it.time > start }
    }

    /** One candle for all of them. */
    internal fun joined(candles: List<Candle>): Candle? = if (candles.isEmpty()) null else Candle(
        candles.last().time, candles.first().open,
        candles.maxOf { it.high }, candles.minOf { it.low }, candles.last().close,
    )

    private fun candlesOfToday(key: String, unit: String) =
        parse(httpGet("${URL}intraday/${encode(key)}/$unit"))

    private fun candles(key: String, unit: String, from: LocalDate, to: LocalDate) =
        parse(httpGet("$URL${encode(key)}/$unit/$to/$from"))

    /** For a part of a path, where a plus is no space. */
    private fun encode(key: String) = URLEncoder.encode(key, "UTF-8").replace("+", "%20")

    /** Sorted from old to new. The service sends the newest first. */
    internal fun parse(json: String): List<Candle> = try {
        val candles = JSONObject(json).getJSONObject("data").getJSONArray("candles")
        List(candles.length(), candles::getJSONArray).map {
            Candle(
                OffsetDateTime.parse(it.getString(0)).toInstant(),
                it.getDouble(1), it.getDouble(2), it.getDouble(3), it.getDouble(4),
            )
        }.sortedBy { it.time }
    } catch (e: JSONException) {
        throw IOException("Unexpected answer with prices", e)
    } catch (e: DateTimeParseException) {
        throw IOException("Unexpected answer with prices", e)
    }
}
