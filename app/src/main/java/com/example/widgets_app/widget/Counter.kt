package com.example.widgets_app.widget

import android.content.Context
import android.util.SizeF
import android.widget.RemoteViews
import com.example.widgets_app.R
import java.time.LocalDate
import java.util.Locale
import kotlin.math.min

/** What to show on [today]: a daily counter starts again at 0. */
internal fun WidgetContent.Counter.countOn(today: LocalDate): Int =
    if (resetsDaily && day != today) 0 else count

internal fun WidgetContent.Counter.withCount(count: Int, today: LocalDate): WidgetContent.Counter =
    copy(count = count.coerceIn(0, WidgetContent.Counter.MAX_COUNT), day = today)

/** The count inside of a ring that is full once the goal is reached. */
internal fun RemoteViews.bindCounter(
    context: Context,
    content: WidgetContent.Counter,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
    today: LocalDate = LocalDate.now(),
) {
    val count = content.countOn(today)
    val hole = bindRing(config, colors, size, percent = min(100, count * 100 / content.goal))

    val number = "%d".format(Locale.getDefault(), count)
    val hasTexts = hole >= 60f
    // Two digits, so that the text only gets smaller at 100.
    val numberWidth = maxOf(textWidthEm("00"), textWidthEm(number))
    val numberSize = min((if (hasTexts) 0.46f else 0.7f) * hole, 0.8f * hole / numberWidth)
    setText(R.id.widget_counter_count, number, numberSize, colors.content)

    val title = content.title.trim()
    show(R.id.widget_counter_title, hasTexts && title.isNotEmpty())
    val textSize = 0.15f * hole
    val textWidth = 0.72f * hole
    setText(
        R.id.widget_counter_title,
        title,
        min(textSize, textWidth / textWidthEm(title)).coerceAtLeast(9f),
        colors.highlight,
    )
    setInt(R.id.widget_counter_title, "setMaxWidth", px(context, textWidth))
    show(R.id.widget_counter_goal, hasTexts)
    setText(
        R.id.widget_counter_goal,
        context.getString(R.string.counter_goal, content.goal),
        textSize,
        colors.contentVariant,
    )
}
