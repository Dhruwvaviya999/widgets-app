package com.example.widgets_app.widget

import android.content.Context
import android.graphics.PointF
import android.icu.text.NumberFormat
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

/** Even a low line says more than none, but it comes before the last row only if it is higher. */
private const val MIN_GRAPH = 18f
private const val MIN_GRAPH_WITH_FOOTER = 26f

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

/** The price and how it changed, above a graph. The button in the corner asks for a new price. */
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

    val padding = maxOf(14f, 0.45f * cornerRadius(config, size))
    setPadding(context, R.id.widget_stock_body, padding, 0.8f * padding, padding, 0.75f * padding)
    val width = size.width - 2 * padding
    val height = size.height - 1.55f * padding
    val scale = min(width / 250f, height / 130f).coerceIn(0.75f, 1.35f)

    // Header
    val headerHeight = maxOf(32f, 34f * scale)
    val instrument = query.instrument
    setViewLayoutHeight(R.id.widget_stock_header, headerHeight, COMPLEX_UNIT_DIP)
    setText(R.id.widget_stock_symbol, instrument.symbol, 15f * scale, colors.content)
    val isLoading = StockRefresh.isLoading(query)
    for (id in listOf(R.id.widget_stock_refresh, R.id.widget_stock_loading)) {
        setViewLayoutWidth(id, headerHeight, COMPLEX_UNIT_DIP)
        setViewLayoutHeight(id, headerHeight, COMPLEX_UNIT_DIP)
    }
    show(R.id.widget_stock_refresh, !isLoading)
    show(R.id.widget_stock_loading, isLoading)
    setImageViewBitmap(R.id.widget_stock_refresh, Masks.badge(context, R.drawable.ic_refresh))
    setColorStateList(R.id.widget_stock_refresh, "setImageTintList", colors.highlight)
    setColorStateList(R.id.widget_stock_loading, "setIndeterminateTintList", colors.highlight)

    // Price, with the change next to it or below it
    val price = report?.let { (if (instrument.hasRupees) "₹" else "") + formatPrice(it.price) } ?: "–"
    val percent = report?.let { formatPercent(it.changePercent) }.orEmpty()
    val changeSize = 12.5f * scale
    val percentWidth = changeSize * textWidthEm(percent) + 18f
    val priceEm = textWidthEm(price)
    val usualSize = 27f * scale
    val isNarrow = usualSize * priceEm + percentWidth + 14f > width
    // With the change in rupees if there is room for it
    val periodRoom = width - percentWidth - 8f - if (isNarrow) 0f else usualSize * priceEm + 14f
    val period = report?.let {
        val sign = if (it.change < 0) "−" else "+"
        val short = periodText(context, it, query.range)
        listOf("$sign${formatPrice(abs(it.change))} · $short", short)
            .firstOrNull { text -> changeSize * textWidthEm(text) <= periodRoom }
    }.orEmpty()
    val priceSize = min(usualSize, width / priceEm)
    val priceHeight = 1.3f * usualSize
    val changeHeight = 1.75f * changeSize
    setText(R.id.widget_stock_price, price, priceSize, colors.content)
    setViewLayoutHeight(R.id.widget_stock_price_row, priceHeight, COMPLEX_UNIT_DIP)

    var graphHeight = height - headerHeight - priceHeight
    val hasChangeRow = isNarrow && report != null && graphHeight >= changeHeight
    if (hasChangeRow) graphHeight -= changeHeight
    show(R.id.widget_stock_change_row, hasChangeRow)
    setViewLayoutHeight(R.id.widget_stock_change_row, changeHeight, COMPLEX_UNIT_DIP)
    val trend = trendColors(config.mode, isUp = (report?.change ?: 0.0) >= 0)
    for ((id, isShown) in listOf(
        R.id.widget_stock_percent to (report != null && !isNarrow),
        R.id.widget_stock_percent_below to hasChangeRow,
    )) {
        show(id, isShown)
        setText(id, percent, changeSize, trend.text)
        setColorStateList(id, "setBackgroundTintList", trend.background)
    }
    for ((id, isShown) in listOf(
        R.id.widget_stock_period to !isNarrow,
        R.id.widget_stock_period_below to hasChangeRow,
    )) {
        show(id, isShown && period.isNotEmpty())
        setText(id, period, changeSize, colors.contentVariant)
    }

    // A change means nothing without its range, so that goes to the name if there is no room here.
    val isPeriodShown = period.isNotEmpty() && (!isNarrow || hasChangeRow)
    val range = report?.takeIf { !isPeriodShown }?.let { periodText(context, it, query.range) }
    setText(
        R.id.widget_stock_name,
        listOfNotNull(range, instrument.name, context.getString(instrument.market.label))
            .filter { it != instrument.symbol }.joinToString(" · "),
        11.5f * scale,
        colors.contentVariant,
    )

    // Footer
    val footerHeight = 17f * scale
    val hasFooter = graphHeight - footerHeight >= MIN_GRAPH_WITH_FOOTER
    if (hasFooter) graphHeight -= footerHeight
    show(R.id.widget_stock_footer, hasFooter)
    setViewLayoutHeight(R.id.widget_stock_footer, footerHeight, COMPLEX_UNIT_DIP)
    val footerSize = 11f * scale
    val status = when {
        StockRefresh.hasFailed(query) && report != null ->
            context.getString(R.string.stock_failed, priceTime(context, report))
        StockRefresh.hasFailed(query) -> context.getString(R.string.stock_none)
        report == null -> context.getString(R.string.stock_waiting)
        else -> priceTime(context, report)
    }
    val bounds = report?.let {
        context.getString(R.string.stock_bounds, formatPrice(it.low), formatPrice(it.high))
    }.orEmpty()
    val isBoundsShown = footerSize * (textWidthEm(status) + textWidthEm(bounds)) + 12f <= width
    setText(R.id.widget_stock_bounds, if (isBoundsShown) bounds else "", footerSize, colors.contentVariant)
    setText(R.id.widget_stock_time, status, footerSize, colors.contentVariant)

    // Graph
    val graph = R.id.widget_stock_graph
    val hasGraph = report != null && graphHeight >= MIN_GRAPH
    show(graph, hasGraph)
    show(R.id.widget_stock_space, !hasGraph)
    if (report == null || !hasGraph) return
    setViewLayoutHeight(graph, graphHeight, COMPLEX_UNIT_DIP)
    val points = stockPoints(report, query)
    setImageViewBitmap(
        graph,
        graphBitmap(
            context, width, graphHeight, points.line, dot = points.line.lastIndex, baseline = points.baseline,
        ),
    )
    setColorStateList(graph, "setImageTintList", colors.highlight)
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
