package com.example.widgets_app.widget

import android.app.Application
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.widgets_app.R
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPOutputStream
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31, 37], qualifiers = "w400dp-h800dp-xhdpi")
class StockTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val store = StockStore(context)
    private val india = ZoneId.of("Asia/Kolkata")
    private val defaultLocale = Locale.getDefault()
    private val defaultZone = TimeZone.getDefault()

    private val reliance = Instrument("NSE_EQ|INE002A01018", "RELIANCE", "Reliance Industries", StockMarket.NSE)
    private val gold = Instrument("FUTURE|GOLD", "GOLD", "Gold", StockMarket.MCX)
    private val nifty = Instrument("NSE_INDEX|Nifty 50", "NIFTY", "Nifty 50", StockMarket.NSE)

    @Before
    fun useOneRegion() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone(india))
    }

    @After
    fun reset() {
        Locale.setDefault(defaultLocale)
        TimeZone.setDefault(defaultZone)
    }

    private fun time(text: String): Instant = LocalDateTime.parse(text).atZone(india).toInstant()

    // Prices

    /** As sent by the service, with the newest first. */
    private val answer = """{"status":"success","data":{"candles":[
        ["2026-12-24T09:25:00+05:30",1230.4,1232.0,1229.0,1231.5,1000,0],
        ["2026-12-24T09:20:00+05:30",1235.0,1235.6,1228.0,1230.4,2000,0],
        ["2026-12-23T15:25:00+05:30",1233.0,1236.0,1232.0,1235.0,3000,0]]}}"""

    @Test
    fun readsCandlesFromOldToNew() {
        val candles = StockApi.parse(answer)
        assertEquals(time("2026-12-23T15:25:00"), candles.first().time)
        assertEquals(listOf(1235.0, 1230.4, 1231.5), candles.map { it.close })
        assertEquals(2, StockApi.lastDay(candles).size)
        assertTrue(StockApi.lastDay(emptyList()).isEmpty())
        val joined = StockApi.joined(StockApi.lastDay(candles))
        assertEquals(Candle(time("2026-12-24T09:25:00"), 1235.0, 1235.6, 1228.0, 1231.5), joined)
        assertNull(StockApi.joined(emptyList()))
        assertTrue(StockApi.parse("""{"data":{"candles":[]}}""").isEmpty())
        for (broken in listOf("", "{}", """{"data":{"candles":[["now",1,2,3,4]]}}""", """{"data":{"candles":[[1]]}}""")) {
            assertThrows(IOException::class.java) { StockApi.parse(broken) }
        }
    }

    @Test
    fun aSessionInAmericaGoesOnAfterMidnight() {
        fun candles(start: String, count: Int) = List(count) {
            Candle(time(start).plusSeconds(300L * it), 1.0, 1.0, 1.0, 1.0)
        }
        val monday = candles("2026-12-21T19:00:00", 82)
        val tuesday = candles("2026-12-22T19:00:00", 82)
        val stray = candles("2026-12-23T10:00:00", 1)
        assertEquals(tuesday, StockApi.lastSession(monday + tuesday + stray))
        assertTrue(StockApi.lastSession(emptyList()).isEmpty())
        assertEquals(stray, StockApi.lastSession(stray))
        // Oil is traded nearly without a break.
        assertEquals(288, StockApi.lastSession(candles("2026-12-21T04:30:00", 900)).size)
    }

    private fun report(vararg prices: Double, base: Double, last: String = "2026-12-24T12:15:00") = StockReport(
        time(last), base, prices.max(), prices.min(),
        prices.indices.map { time(last).minusSeconds(300L * (prices.size - 1 - it)) }, prices.toList(),
    )

    @Test
    fun reportsAreKeptAndForgotten() {
        val report = report(100.0, 110.0, base = 88.0)
        assertEquals(22.0, report.change, 0.0)
        assertEquals(25.0, report.changePercent, 0.001)
        assertEquals(report, StockReport.fromJson(report.toJson()))
        assertNull(StockReport.fromJson("{}"))
        assertNull(StockReport.fromJson("""{"fetchedAt":1,"base":1,"high":1,"low":1,"times":[],"prices":[]}"""))

        val day = StockQuery(reliance, StockRange.DAY)
        val year = StockQuery(reliance, StockRange.YEAR)
        store.save(day, report)
        store.save(year, report)
        store.prune(listOf(year), report.fetchedAt.plusSeconds(60))
        assertEquals(report, store.load(day))
        store.prune(listOf(year), report.fetchedAt.plusSeconds(7200))
        assertNull(store.load(day))
        assertEquals(report, store.load(year))
    }

    @Test
    fun pricesAreOnlyLoadedWhileTheyCanChange() {
        fun due(market: StockMarket, fetched: String, now: String) = market.isDue(time(fetched), time(now))
        // A Thursday, while the stock exchange is open.
        assertFalse(due(StockMarket.NSE, "2026-12-24T11:00:00", "2026-12-24T11:09:00"))
        assertTrue(due(StockMarket.NSE, "2026-12-24T11:00:00", "2026-12-24T11:15:00"))
        // Once more after it has closed, and then not before the next morning.
        assertTrue(due(StockMarket.NSE, "2026-12-24T15:50:00", "2026-12-24T16:05:00"))
        assertFalse(due(StockMarket.NSE, "2026-12-24T16:05:00", "2026-12-24T16:20:00"))
        assertFalse(due(StockMarket.NSE, "2026-12-24T16:05:00", "2026-12-25T08:59:00"))
        assertTrue(due(StockMarket.NSE, "2026-12-24T16:05:00", "2026-12-25T09:01:00"))
        // Commodities go on until late in the evening.
        assertTrue(due(StockMarket.MCX, "2026-12-24T21:00:00", "2026-12-24T21:15:00"))
        // On a Sunday only prices from before the end of Friday are old.
        assertFalse(due(StockMarket.NSE, "2026-12-25T16:30:00", "2026-12-27T12:00:00"))
        assertTrue(due(StockMarket.NSE, "2026-12-25T14:00:00", "2026-12-27T12:00:00"))
        // The world goes on all day, but once an hour is enough at night.
        assertTrue(due(StockMarket.WORLD, "2026-12-24T23:30:00", "2026-12-24T23:45:00"))
        assertFalse(due(StockMarket.WORLD, "2026-12-24T23:50:00", "2026-12-25T00:05:00"))
        assertFalse(due(StockMarket.WORLD, "2026-12-24T03:00:00", "2026-12-24T03:45:00"))
        assertTrue(due(StockMarket.WORLD, "2026-12-24T03:00:00", "2026-12-24T04:00:00"))
        assertTrue(due(StockMarket.WORLD, "2026-12-24T06:46:00", "2026-12-24T07:01:00"))
        // The clock was set back.
        assertTrue(due(StockMarket.NSE, "2026-12-27T12:00:00", "2026-12-26T12:00:00"))
    }

    // List

    private val list = """[
        {"segment":"NSE_EQ","name":"RELIANCE  INDUSTRIES LTD","short_name":"Reliance Industries","instrument_type":"EQ",
         "instrument_key":"NSE_EQ|INE002A01018","trading_symbol":"RELIANCE","tick_size":10.0},
        {"segment":"NSE_EQ","name":"SDL RJ 7.49% 2035","instrument_type":"SG","instrument_key":"NSE_EQ|IN2920250163",
         "trading_symbol":"749RJ35"},
        {"segment":"NSE_FO","name":"NIFTY","instrument_type":"CE","instrument_key":"NSE_FO|50978","expiry":1798568999000,
         "trading_symbol":"NIFTY 27000 CE","asset_symbol":"NIFTY"},
        {"segment":"NSE_INDEX","name":"Nifty 50","instrument_type":"INDEX","instrument_key":"NSE_INDEX|Nifty 50",
         "trading_symbol":"NIFTY","cas_eligible":true},
        {"segment":"MCX_FO","name":"GOLD","expiry":1801852199000,"instrument_type":"FUT","asset_symbol":"GOLD",
         "instrument_key":"MCX_FO|559933","trading_symbol":"GOLD FUT 05 FEB 27","other":{"a":[1,null]}},
        {"segment":"MCX_FO","name":"CRUDE OIL","expiry":1801852199000,"instrument_type":"FUT","asset_symbol":"CRUDEOIL",
         "instrument_key":"MCX_FO|580377","trading_symbol":"CRUDEOIL FUT 19 JAN 27"},
        {"segment":"NSE_EQ","name":"NIP IND ETF GOLD BEES","short_name":"Nippon Gold BeES ETF","instrument_type":"EQ",
         "instrument_key":"NSE_EQ|INF204KB17I5","trading_symbol":"GOLDBEES"},
        {"segment":"GLOBAL_INDEX","name":"DOW JONES","instrument_type":"","instrument_key":"GLOBAL_INDEX|^DJI",
         "trading_symbol":"^DJI"}]"""

    @Test
    fun theListLeavesOutBondsAndOptions() {
        val zipped = ByteArrayOutputStream().also { out ->
            GZIPOutputStream(out).use { it.write(list.toByteArray()) }
        }.toByteArray()
        val entries = InstrumentList.parse(zipped.inputStream())
        assertEquals(6, entries.size)
        // The network may already have unzipped it.
        assertEquals(6, InstrumentList.parse(list.byteInputStream()).size)
        val instruments = entries.mapNotNull { it.toInstrument() }
        assertTrue(instruments.containsAll(listOf(reliance, nifty, gold)))
        assertEquals("Crude oil", instruments.single { it.symbol == "CRUDEOIL" }.name)
        assertEquals(StockMarket.WORLD, instruments.last().market)
        assertEquals(LocalDate.of(2027, 2, 5), entries[2].toContract()?.lastDay)
        for (broken in listOf("", "{}", "[{]", "[1]")) {
            assertThrows(IOException::class.java) { InstrumentList.parse(broken.byteInputStream()) }
        }
    }

    @Test
    fun theSearchPutsTheBestMatchFirst() {
        val all = InstrumentList.parse(list.byteInputStream()).mapNotNull { it.toInstrument() }
        assertEquals(listOf("GOLD", "GOLDBEES"), all.search("gold").map { it.symbol })
        assertEquals(listOf("CRUDEOIL"), all.search("crude oil").map { it.symbol })
        assertEquals(listOf("RELIANCE"), all.search(" industries ").map { it.symbol })
        assertEquals(listOf("NIFTY"), all.search("nifty 5").map { it.symbol })
        assertTrue(all.search("xyz").isEmpty())
        // Well-known ones before anything is typed.
        assertEquals(listOf("NIFTY", "GOLD", "CRUDEOIL"), all.search("").map { it.symbol })
    }

    @Test
    fun aCommodityMovesOnToItsNextContract() {
        val folder = File(context.noBackupFilesDir, "instruments").apply { mkdirs() }
        File(folder, "contracts.tsv").writeText(
            "GOLD\t2027-04-05\tMCX_FO|2\nGOLDM\t2027-01-05\tMCX_FO|9\nGOLD\t2027-02-05\tMCX_FO|1",
        )
        val instruments = InstrumentList(context)
        assertEquals("MCX_FO|1", instruments.contract("GOLD", LocalDate.of(2026, 12, 24)))
        assertEquals("MCX_FO|1", instruments.contract("GOLD", LocalDate.of(2027, 2, 5)))
        assertEquals("MCX_FO|2", instruments.contract("GOLD", LocalDate.of(2027, 2, 6)))
    }

    // Widget

    private fun view(content: WidgetContent.Stock, size: SizeF, radius: Int = 28): View {
        val config = WidgetKind.STOCK.defaultConfig.copy(cornerRadiusDp = radius, content = content)
        val view = render(context, WidgetKind.STOCK, config, size).apply(context, AppWidgetHostView(context))
        val width = px(context, size.width)
        val height = px(context, size.height)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, width, height)
        return view
    }

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()

    @Test
    fun pricesAreWrittenAsInIndia() {
        assertEquals("1,25,682", formatPrice(125682.0))
        assertEquals("1,228.80", formatPrice(1228.8))
        assertEquals("92.92", formatPrice(92.915))
        assertEquals("▲ 1.23%", formatPercent(1.234))
        assertEquals("▼ 0.50%", formatPercent(-0.5))
    }

    @Test
    fun theWidgetShowsThePriceAndTheChange() {
        val size = SizeF(320f, 180f)
        store.save(StockQuery(gold, StockRange.DAY), report(125000.0, 125682.0, base = 124272.0))
        val up = view(WidgetContent.Stock(gold), size)
        assertEquals("₹1,25,682", up.text(R.id.widget_stock_price))
        assertEquals("▲ 1.13%", up.text(R.id.widget_stock_percent))
        assertEquals("GOLD", up.text(R.id.widget_stock_symbol))
        // The range and the day of the prices are always there, and more only if there is a lot of room.
        assertEquals("1D", up.text(R.id.widget_stock_period))
        assertEquals("Dec 24", up.text(R.id.widget_stock_time))
        for (id in listOf(R.id.widget_stock_name, R.id.widget_stock_status, R.id.widget_stock_change_row)) {
            assertEquals(View.GONE, up.findViewById<View>(id).visibility)
        }
        val tall = view(WidgetContent.Stock(gold), SizeF(400f, 360f))
        assertEquals("Gold · MCX", tall.text(R.id.widget_stock_name))
        assertEquals("+1,410 · L 1,25,000 · H 1,25,682", tall.text(R.id.widget_stock_status))

        store.save(StockQuery(nifty, StockRange.MONTH), report(25300.5, 25280.4, base = 25400.4)
            .copy(times = listOf(time("2026-11-24T00:00:00"), time("2026-12-24T12:15:00"))))
        val down = view(WidgetContent.Stock(nifty, StockRange.MONTH), size)
        assertEquals("25,280.40", down.text(R.id.widget_stock_price))
        assertEquals("▼ 0.47%", down.text(R.id.widget_stock_percent))
        assertEquals("1M", down.text(R.id.widget_stock_period))
        val small = view(WidgetContent.Stock(nifty, StockRange.MONTH), SizeF(165f, 180f))
        assertEquals("▼ 0.47%", small.text(R.id.widget_stock_percent_below))
        assertEquals(View.GONE, small.findViewById<View>(R.id.widget_stock_percent).visibility)
        assertEquals("1M", small.text(R.id.widget_stock_period))
        // Either in the first row or next to the change
        assertEquals(1, visibleTexts(small).count { it == "Dec 24" })
    }

    @Test
    fun aShortHistoryIsNotCalledAYear() {
        fun text(days: Long, range: StockRange): String {
            val now = time("2026-12-24T12:00:00")
            val report = StockReport(now, 1.0, 1.0, 1.0, listOf(now.minus(Duration.ofDays(days)), now), listOf(1.0, 1.0))
            return periodText(context, report, range)
        }
        assertEquals("1Y", text(364, StockRange.YEAR))
        assertEquals("since Sep 9", text(106, StockRange.YEAR))
        assertEquals("1M", text(28, StockRange.MONTH))
        assertEquals("1D", text(0, StockRange.DAY))
    }

    @Test
    fun theTimeIsHonest() {
        val report = report(1.0, 2.0, base = 1.0)
        val noon = time("2026-12-24T13:00:00")
        assertTrue(priceTime(context, report, noon).startsWith("12:15"))
        // On the next day the date matters more.
        assertEquals("Dec 24", priceTime(context, report, noon.plus(Duration.ofDays(1))))
    }

    @Test
    fun everythingFitsInEverySize() {
        val crore = Instrument("BSE_INDEX|X", "A LONG INDEX NAME", "The long name of an index", StockMarket.BSE)
        store.save(StockQuery(crore, StockRange.DAY), report(1234567.25, 1234000.55, base = 1300000.0))
        store.save(StockQuery(reliance, StockRange.DAY), report(1230.0, 1228.8, base = 1235.0))
        val sizes = listOf(
            SizeF(110f, 110f), SizeF(165f, 180f), SizeF(320f, 100f), SizeF(320f, 180f), SizeF(180f, 400f), SizeF(400f, 400f),
        )
        for (instrument in listOf(crore, reliance)) for (size in sizes) for (radius in listOf(0, 96)) {
            val label = "${instrument.symbol} $size $radius"
            val view = view(WidgetContent.Stock(instrument), size, radius)
            val body = view.findViewById<ViewGroup>(R.id.widget_stock_body)
            val rows = (0 until body.childCount).map(body::getChildAt).filter { it.visibility == View.VISIBLE }
            // With the largest corners there is hardly any room in the smallest widget.
            if (size.width >= 165f || radius == 0) {
                // Every height is rounded to whole pixels.
                assertTrue("$label: ${rows.last().bottom} of ${body.height}", rows.last().bottom <= body.height + 1)
            }
            val price = view.findViewById<TextView>(R.id.widget_stock_price)
            assertTrue(label, price.layout.getLineWidth(0) <= price.width + 1)
            for (id in listOf(
                R.id.widget_stock_percent, R.id.widget_stock_percent_below, R.id.widget_stock_period,
                R.id.widget_stock_time, R.id.widget_stock_time_below, R.id.widget_stock_status,
            )) {
                val text = view.findViewById<TextView>(id)
                if (!text.isShown && text.width == 0) continue
                assertTrue("$label ${text.text}", text.layout == null || text.layout.getLineWidth(0) <= text.width + 1)
            }
            // The button is always there and large enough to be hit.
            val button = view.findViewById<View>(R.id.widget_stock_refresh)
            assertTrue(label, button.width >= px(context, 32f) && button.height >= px(context, 32f))
            val header = view.findViewById<View>(R.id.widget_stock_header)
            assertEquals(label, (header.width - header.paddingEnd).toFloat(), button.right.toFloat(), 1f)
        }
    }

    @Test
    fun theLineOfADayEndsWhereTheDayIs() {
        val halfway = StockReport(
            time("2026-12-24T12:22:30"), 95.0, 110.0, 100.0,
            listOf(time("2026-12-24T09:15:00"), time("2026-12-24T12:22:30")), listOf(100.0, 110.0),
        )
        val day = stockPoints(halfway, StockQuery(reliance, StockRange.DAY))
        assertEquals(0.5f, day.line.last().x, 0.01f)
        assertEquals(0f, day.baseline!!, 0f)
        val week = stockPoints(halfway, StockQuery(reliance, StockRange.WEEK))
        assertEquals(1f, week.line.last().x, 0f)
        assertNull(week.baseline)
        val flat = stockPoints(report(5.0, base = 5.0), StockQuery(reliance, StockRange.YEAR))
        assertEquals(0.5f, flat.line.single().y, 0f)
    }

    @Test
    fun theWidgetSaysWhatIsMissing() {
        val size = SizeF(320f, 180f)
        val empty = view(WidgetContent.Stock(), size)
        assertEquals("Choose a stock", empty.text(R.id.widget_message_text))
        assertEquals(View.GONE, empty.findViewById<View>(R.id.widget_stock_body).visibility)

        val query = StockQuery(reliance, StockRange.WEEK)
        val content = WidgetContent.Stock(reliance, StockRange.WEEK)
        assertEquals("–", view(content, size).text(R.id.widget_stock_price))
        assertTrue(StockRefresh.start(query))
        assertFalse(StockRefresh.start(query))
        val loading = view(content, size)
        assertEquals(View.VISIBLE, loading.findViewById<View>(R.id.widget_stock_loading).visibility)
        assertEquals(View.GONE, loading.findViewById<View>(R.id.widget_stock_refresh).visibility)
        StockRefresh.finish(query, isSuccess = false)
        assertEquals("No prices. Try again later.", view(content, size).text(R.id.widget_stock_status))
        store.save(query, report(1.0, 2.0, base = 1.0))
        assertTrue(view(content, size).text(R.id.widget_stock_status).startsWith("Couldn't refresh · "))
        StockRefresh.finish(query, isSuccess = true)
        assertFalse(StockRefresh.hasFailed(query))
    }

    @Test
    fun theButtonAsksForThePricesOfItsWidget() {
        val manager = AppWidgetManager.getInstance(context)
        shadowOf(manager).addBoundWidget(
            5, AppWidgetProviderInfo().also { it.provider = WidgetKind.STOCK.component(context) },
        )
        // Something that is already loading, so that nothing goes online here.
        val query = StockQuery(reliance, StockRange.DAY)
        assertTrue(StockRefresh.start(query))
        WidgetConfigStore(context).save(5, WidgetConfig(content = WidgetContent.Stock(reliance)))
        val intent = shadowOf(StockWidgetProvider.refreshPricesIntent(context, 5)).savedIntent
        assertEquals(WidgetKind.STOCK.component(context), intent.component)
        assertEquals(5, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0))
        StockWidgetProvider().onReceive(context, intent)
        StockRefresh.finish(query, isSuccess = true)
        assertNotNull(placedWidgets(context).single().stock)
    }
}
