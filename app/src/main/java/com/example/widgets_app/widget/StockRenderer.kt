package com.example.widgets_app.widget

import android.content.Context
import android.graphics.PointF
import android.icu.text.NumberFormat
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.util.TypedValue.COMPLEX_UNIT_PX
import android.view.ViewGroup.LayoutParams
import android.widget.RemoteViews
import com.example.widgets_app.R
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

/** Even a low line says more than none. */
private const val MIN_GRAPH = 18f

/** In a lower graph the line of the last price would only be in the way. */
private const val MIN_GRAPH_WITH_BASELINE = 60f

/** From this height on there is room for more than the price. */
private const val TALL = 280f

/** The colors of a price that went up or down. */
private class TrendColors(val background: Int, val text: Int)

private fun trendColors(mode: ColorMode, isUp: Boolean) = when (mode) {
    ColorMode.AUTO ->
        if (isUp) TrendColors(R.color.widget_gain, R.color.widget_on_gain)
        else TrendColors(R.color.widget_loss, R.color.widget_on_loss)
    ColorMode.LIGHT ->
        if (isUp) TrendColors(R.color.widget_gain_light, R.color.widget_on_gain_light)
        else TrendColors(R.color.widget_loss_light, R.color.widget_on_loss_light)
    ColorMode.DARK ->
        if (isUp) TrendColors(R.color.widget_gain_dark, R.color.widget_on_gain_dark)
        else TrendColors(R.color.widget_loss_dark, R.color.widget_on_loss_dark)
}

/** Grouped as usual in India, such as 1,25,682. */
internal fun formatPrice(price: Double): String =
    NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN")).run {
        // Gold is only traded in whole rupees.
        val digits = if (price >= 1000 && price % 1 == 0.0) 0 else 2
        minimumFractionDigits = digits
        maximumFractionDigits = digits
        format(price)
    }

internal fun formatPercent(percent: Double): String =
    // The arrow says whether it went up or down, so that it doesn't only depend on the color.
    "${if (percent < 0) "▼" else "▲"} ${"%.2f".format(Locale.getDefault(), abs(percent))}%"

/**
 * The price and how it changed, above a graph that reaches the edges. The rest is small and only there if
 * it has room, so that the price is what is seen first. The button in the corner asks for a new price.
 */
internal fun RemoteViews.bindStock(
    context: Context,
    content: WidgetContent.Stock,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
) {
    val query = content.query
    val report = query?.let { StockStore(context).load(it) }
    bindMessage(
        context, R.drawable.ic_trend, if (query == null) R.string.stock_choose else null,
        size.width, size.height, colors,
    )
    show(R.id.widget_stock_body, query != null)
    if (query == null) return

    val body = R.id.widget_stock_body
    val radius = cornerRadius(config, size)
    // The graph reaches the edges, and must not stick out of the corners.
    setViewOutlinePreferredRadius(body, radius, COMPLEX_UNIT_DIP)
    val scale = min(size.width / 330f, size.height / 190f).coerceIn(0.75f, 1.25f)
    val padding = maxOf(18f * scale, 0.45f * radius)
    val top = 0.65f * padding
    setPadding(context, body, 0f, top, 0f, 0f)
    val width = size.width - 2 * padding
    var left = size.height - top
    val instrument = query.instrument
    val isTall = size.height >= TALL
    val trend = trendColors(config.mode, isUp = (report?.change ?: 0.0) >= 0)
    val small = 12.5f * scale

    val price = report?.let { (if (instrument.hasRupees) "₹" else "") + formatPrice(it.price) } ?: "–"
    val percent = report?.let { formatPercent(it.changePercent) }.orEmpty()
    val time = report?.let { priceTime(context, it) }.orEmpty()
    // A change means nothing without its range.
    val period = report?.let { periodText(context, it, query.range) }.orEmpty()
    val message = when {
        StockRefresh.hasFailed(query) && report != null -> context.getString(R.string.stock_failed, time)
        StockRefresh.hasFailed(query) -> context.getString(R.string.stock_none)
        report == null -> context.getString(R.string.stock_waiting)
        else -> null
    }

    // Header
    val headerHeight = maxOf(32f, 34f * scale)
    left -= headerHeight
    setPadding(context, R.id.widget_stock_header, padding, 0f, padding, 0f)
    setViewLayoutHeight(R.id.widget_stock_header, headerHeight, COMPLEX_UNIT_DIP)
    val isLoading = StockRefresh.isLoading(query)
    for (id in listOf(R.id.widget_stock_refresh, R.id.widget_stock_loading)) {
        setViewLayoutWidth(id, headerHeight, COMPLEX_UNIT_DIP)
        setViewLayoutHeight(id, headerHeight, COMPLEX_UNIT_DIP)
        // The picture ends where the price does, but what can be tapped is larger.
        val above = (headerHeight - 18f * scale) / 2
        setPadding(context, id, 2 * above, above, 0f, above)
    }
    show(R.id.widget_stock_refresh, !isLoading)
    show(R.id.widget_stock_loading, isLoading)
    setColorStateList(R.id.widget_stock_refresh, "setImageTintList", colors.contentVariant)
    setColorStateList(R.id.widget_stock_loading, "setIndeterminateTintList", colors.contentVariant)

    val symbolSize = 16f * scale
    val periodWidth = small * textWidthEm(period) + 8f
    val timeWidth = small * textWidthEm(time) + 8f
    val headerRoom = width - headerHeight
    val symbolWidth = symbolSize * textWidthEm(instrument.symbol)
    val isPeriodShown = period.isNotEmpty() && 0.5f * headerRoom >= periodWidth
    val symbolRoom = headerRoom - if (isPeriodShown) periodWidth else 0f
    val isTimeInHeader = message == null && time.isNotEmpty() && symbolWidth + timeWidth + 8f <= symbolRoom
    setText(R.id.widget_stock_symbol, instrument.symbol, symbolSize, colors.content)
    if (symbolWidth <= symbolRoom) {
        setViewLayoutWidth(R.id.widget_stock_symbol, LayoutParams.WRAP_CONTENT.toFloat(), COMPLEX_UNIT_PX)
    } else {
        setViewLayoutWidth(R.id.widget_stock_symbol, symbolRoom, COMPLEX_UNIT_DIP)
    }
    show(R.id.widget_stock_period, isPeriodShown)
    setText(R.id.widget_stock_period, period, small, colors.contentVariant)
    show(R.id.widget_stock_time, isTimeInHeader)
    setText(R.id.widget_stock_time, time, small, colors.contentVariant)

    // The full name, which is often nearly the same as the symbol
    val name = listOf(instrument.name, context.getString(instrument.market.label))
        .filter { it != instrument.symbol }.joinToString(" · ")
    val nameHeight = 1.4f * small
    show(R.id.widget_stock_name, isTall)
    setText(R.id.widget_stock_name, name, small, colors.contentVariant)
    setPadding(context, R.id.widget_stock_name, padding, 0f, padding, 0f)
    setViewLayoutHeight(R.id.widget_stock_name, nameHeight, COMPLEX_UNIT_DIP)
    if (isTall) left -= nameHeight

    // Price, with the change at the other end or below it
    val changeSize = 13.5f * scale
    val percentWidth = changeSize * textWidthEm(percent) + 22f
    val priceEm = textWidthEm(price)
    val usualSize = 36f * scale
    val sizeInRow = min(usualSize, (width - percentWidth - 12f) / priceEm)
    val isNarrow = sizeInRow < 0.8f * usualSize
    val priceSize = if (isNarrow) min(usualSize, width / priceEm) else sizeInRow
    val priceHeight = 1.25f * priceSize
    left -= priceHeight
    setText(R.id.widget_stock_price, price, priceSize, colors.content)
    setPadding(context, R.id.widget_stock_price_row, padding, 0f, padding, 0f)
    setViewLayoutHeight(R.id.widget_stock_price_row, priceHeight, COMPLEX_UNIT_DIP)

    val changeHeight = 2.3f * changeSize
    val hasChangeRow = isNarrow && report != null && left >= changeHeight
    if (hasChangeRow) left -= changeHeight
    show(R.id.widget_stock_change_row, hasChangeRow)
    setPadding(context, R.id.widget_stock_change_row, padding, 0f, padding, 0f)
    setViewLayoutHeight(R.id.widget_stock_change_row, changeHeight, COMPLEX_UNIT_DIP)
    for ((id, isShown) in listOf(
        R.id.widget_stock_percent to (report != null && !isNarrow),
        R.id.widget_stock_percent_below to hasChangeRow,
    )) {
        show(id, isShown)
        setText(id, percent, changeSize, trend.text)
        setColorStateList(id, "setBackgroundTintList", trend.background)
    }
    val isTimeBelow = message == null && !isTimeInHeader && percentWidth + timeWidth <= width
    setText(R.id.widget_stock_time_below, if (isTimeBelow) time else "", small, colors.contentVariant)

    // What went wrong, or more about the price if there is room for it
    val details = report?.takeIf { isTall }?.let {
        val change = "${if (it.change < 0) "−" else "+"}${formatPrice(abs(it.change))}"
        val bounds = context.getString(R.string.stock_bounds, formatPrice(it.low), formatPrice(it.high))
        listOf("$change · $bounds", bounds, change).firstOrNull { text -> small * textWidthEm(text) <= width }
    }
    val status = message ?: details
    val statusHeight = 1.7f * small
    val hasStatus = status != null && left >= statusHeight
    if (hasStatus) left -= statusHeight
    show(R.id.widget_stock_status, hasStatus)
    setPadding(context, R.id.widget_stock_status, padding, 0f, padding, 0f)
    setViewLayoutHeight(R.id.widget_stock_status, statusHeight, COMPLEX_UNIT_DIP)
    setText(R.id.widget_stock_status, status.orEmpty(), small, colors.contentVariant)

    // Graph
    val graph = R.id.widget_stock_graph
    val space = min(10f * scale, 0.15f * left)
    val graphHeight = left - space
    val hasGraph = report != null && graphHeight >= MIN_GRAPH
    show(graph, hasGraph)
    if (report == null || !hasGraph) return
    setViewLayoutMargin(graph, RemoteViews.MARGIN_TOP, space, COMPLEX_UNIT_DIP)
    setViewLayoutHeight(graph, graphHeight, COMPLEX_UNIT_DIP)
    val points = stockPoints(report, query)
    setImageViewBitmap(
        graph,
        graphBitmap(
            context, size.width, graphHeight, points.line, dot = points.line.lastIndex,
            baseline = points.baseline.takeIf { graphHeight >= MIN_GRAPH_WITH_BASELINE },
            endDp = padding, bottomDp = min(0.7f * padding, 0.25f * graphHeight),
        ),
    )
    setColorStateList(graph, "setImageTintList", trend.background)
    setContentDescription(graph, context.getString(R.string.stock_graph, instrument.name))
}

/** When the prices were loaded, or the day they are from if that is over. */
internal fun priceTime(context: Context, report: StockReport, now: Instant = Instant.now()): String {
    val zone = ZoneId.systemDefault()
    val isToday = report.times.last().atZone(zone).toLocalDate() == now.atZone(zone).toLocalDate()
    if (isToday || Duration.between(report.times.last(), report.fetchedAt) < Duration.ofHours(1) &&
        Duration.between(report.fetchedAt, now) < Duration.ofHours(1)
    ) {
        return DateFormat.getTimeFormat(context).format(Date.from(report.fetchedAt))
    }
    return DateUtils.formatDateTime(
        context, report.times.last().toEpochMilli(), DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR,
    )
}

/** What the change is about. A new share or contract has no prices for all of a long range. */
internal fun periodText(context: Context, report: StockReport, range: StockRange): String {
    val start = report.times.first()
    val isShorter = range >= StockRange.MONTH &&
        Duration.between(start, report.fetchedAt) < Duration.ofDays(range.days * 9 / 10 - 5)
    if (!isShorter) return context.getString(range.label)
    val date = DateUtils.formatDateTime(
        context, start.toEpochMilli(),
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_NO_YEAR,
    )
    return context.getString(R.string.stock_since, date)
}

internal class StockPoints(val line: List<PointF>, /** Null if it isn't worth a line of its own. */ val baseline: Float?)

/** During the day the line ends where the day has got to. Longer ranges skip nights and holidays. */
internal fun stockPoints(report: StockReport, query: StockQuery): StockPoints {
    val isDay = query.range == StockRange.DAY
    val low = if (isDay) minOf(report.prices.min(), report.base) else report.prices.min()
    val high = if (isDay) maxOf(report.prices.max(), report.base) else report.prices.max()
    val span = high - low
    fun y(price: Double) = if (span <= 0) 0.5f else ((price - low) / span).toFloat()

    val start = report.times.first().epochSecond
    val close = query.instrument.market.close
    val end = if (close == null) report.times.last().epochSecond else maxOf(
        report.times.last().epochSecond,
        report.times.last().atZone(ZoneId.of("Asia/Kolkata")).with(close).toEpochSecond(),
    )
    val line = report.prices.mapIndexed { index, price ->
        val x = if (isDay && end > start) (report.times[index].epochSecond - start).toFloat() / (end - start)
        else index.toFloat() / report.prices.lastIndex.coerceAtLeast(1)
        PointF(x, y(price))
    }
    return StockPoints(line, if (isDay) y(report.base) else null)
}
