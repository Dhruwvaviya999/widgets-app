package com.example.widgets_app.widget

import android.content.Context
import android.text.format.DateFormat
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.min

internal val DAY_IDS = intArrayOf(
    R.id.widget_month_day1, R.id.widget_month_day2, R.id.widget_month_day3, R.id.widget_month_day4,
    R.id.widget_month_day5, R.id.widget_month_day6, R.id.widget_month_day7,
)

/** Below this height the title is left out, to keep the days readable. */
private const val MIN_HEIGHT_WITH_TITLE = 130f

/** The days of this month, with today marked. */
internal fun RemoteViews.bindMonth(
    context: Context,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
    today: LocalDate = LocalDate.now(),
) {
    val locale = Locale.getDefault()
    val firstDay = today.withDayOfMonth(1)
    val firstWeekday = WeekFields.of(locale).firstDayOfWeek
    val start = firstDay.minusDays((firstDay.dayOfWeek.value - firstWeekday.value + 7L) % 7)
    val weeks = (ChronoUnit.DAYS.between(start, firstDay.plusMonths(1)).toInt() + 6) / 7

    val horizontal = maxOf(8f, 0.35f * cornerRadius(config, size))
    val vertical = min(horizontal, 0.08f * size.height)
    val titleHeight = if (size.height >= MIN_HEIGHT_WITH_TITLE) 0.16f * size.height else 0f
    val cellWidth = (size.width - 2 * horizontal) / 7
    val rowHeight = (size.height - 2 * vertical - titleHeight) / (weeks + 1)
    val textSize = min(0.62f * rowHeight, 0.46f * cellWidth).coerceAtMost(20f)

    setPadding(context, R.id.widget_month_body, horizontal, vertical, horizontal, vertical)
    show(R.id.widget_month_title, titleHeight > 0)
    if (titleHeight > 0) {
        val pattern = DateFormat.getBestDateTimePattern(locale, "LLLLyyyy")
        val title = DateTimeFormatter.ofPattern(pattern, locale).format(today)
            .replaceFirstChar { it.titlecase(locale) }
        val titleSize = min(0.62f * titleHeight, 0.8f * size.width / textWidthEm(title))
        setText(R.id.widget_month_title, title, titleSize.coerceAtMost(24f), colors.highlight)
        setViewLayoutHeight(R.id.widget_month_title, titleHeight, COMPLEX_UNIT_DIP)
        // In line with the first column, whose text is centered in its cell.
        setPadding(context, R.id.widget_month_title, 0.3f * cellWidth, 0f, 0f, 0f)
    }

    fun row(cell: (Int) -> Pair<String, Int>) =
        RemoteViews(context.packageName, R.layout.widget_month_row).apply {
            setViewLayoutHeight(R.id.widget_month_row, rowHeight, COMPLEX_UNIT_DIP)
            DAY_IDS.forEachIndexed { column, id ->
                val (text, color) = cell(column)
                setText(id, text, textSize, color)
            }
        }
    removeAllViews(R.id.widget_month_rows)
    addView(
        R.id.widget_month_rows,
        row {
            firstWeekday.plus(it.toLong()).getDisplayName(TextStyle.NARROW_STANDALONE, locale) to
                colors.contentVariant
        },
    )
    for (week in 0 until weeks) {
        addView(
            R.id.widget_month_rows,
            row {
                val day = start.plusDays(week * 7L + it)
                when {
                    day.month != today.month -> "" to colors.content
                    day == today -> "%d".format(locale, day.dayOfMonth) to colors.container
                    else -> "%d".format(locale, day.dayOfMonth) to colors.content
                }
            },
        )
    }

    val index = ChronoUnit.DAYS.between(start, today).toInt()
    val mark = min(1.05f * rowHeight, cellWidth)
    val id = R.id.widget_month_today
    setViewLayoutWidth(id, mark, COMPLEX_UNIT_DIP)
    setViewLayoutHeight(id, mark, COMPLEX_UNIT_DIP)
    setViewLayoutMargin(
        id,
        RemoteViews.MARGIN_START,
        horizontal + (index % 7 + 0.5f) * cellWidth - mark / 2,
        COMPLEX_UNIT_DIP,
    )
    setViewLayoutMargin(
        id,
        RemoteViews.MARGIN_TOP,
        vertical + titleHeight + (index / 7 + 1.5f) * rowHeight - mark / 2,
        COMPLEX_UNIT_DIP,
    )
    setColorStateList(id, "setImageTintList", colors.highlight)
}
