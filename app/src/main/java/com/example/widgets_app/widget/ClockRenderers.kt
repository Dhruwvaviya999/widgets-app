package com.example.widgets_app.widget

import android.content.Context
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.min

/** A clock next to the days of this month, or above them. */
internal fun RemoteViews.bindClockCalendar(
    context: Context,
    content: WidgetContent.Clock,
    colors: PaletteColors,
    size: SizeF,
    today: LocalDate = LocalDate.now(),
) = Stage(context, this, size).run {
    val padding = 0.075f * min(width, height)
    if (width < 250f && height < 220f) {
        // The days would be too small to read, so there is only today.
        val clock = min(width, height) - 2 * padding
        val face = Box.square(width / 2, height / 2, clock)
        clockFace(context, face, content, colors)
        tap(face, context.getString(R.string.widget_analog_clock))
        val badge = Box.square(face.x + 0.86f * clock, face.y + 0.86f * clock, 0.34f * clock)
        shape(badge, WidgetShape.COOKIE_9, colors.accent)
        clock(Box.square(badge.centerX, badge.centerY, 0.8f * badge.width), "d", "d", "00", 0.5f * badge.width, colors.container)
    } else if (width >= 1.2f * height || height < 220f) {
        val clock = min(height - 2 * padding, 0.42f * width)
        val face = Box(padding, (height - clock) / 2, clock, clock)
        clockFace(context, face, content, colors)
        tap(face, context.getString(R.string.widget_analog_clock))
        val wave = min(0.07f * height, 12f)
        val x = 1.6f * padding + clock
        mask(Box(x, padding, wave, height - 2 * padding), Masks.wave(), colors.contentVariant, 0x80)
        val start = x + wave + 0.6f * padding
        month(Box(start, 0.7f * padding, width - start - padding, height - 1.4f * padding), colors, today)
    } else {
        val clock = min(0.45f * height, width - 2 * padding)
        val face = Box((width - clock) / 2, padding, clock, clock)
        clockFace(context, face, content, colors)
        tap(face, context.getString(R.string.widget_analog_clock))
        val top = 1.6f * padding + clock
        month(Box(padding, top, width - 2 * padding, height - top - padding), colors, today)
    }
}

/** Hands get a pale cookie behind them; digits stand on their own. */
private fun Stage.clockFace(
    context: Context, box: Box, content: WidgetContent.Clock, colors: PaletteColors,
) {
    if (!content.style.isAnalog) return clockPart(context, box, content, colors)
    shape(box, WidgetShape.COOKIE_12, colors.contentVariant, PALE)
    clockPart(context, Box.square(box.centerX, box.centerY, 0.9f * box.width), content, colors)
}

private fun Stage.month(space: Box, colors: PaletteColors, today: LocalDate) {
    val locale = Locale.getDefault()
    val firstDay = today.withDayOfMonth(1)
    val firstWeekday = WeekFields.of(locale).firstDayOfWeek
    val start = firstDay.minusDays((firstDay.dayOfWeek.value - firstWeekday.value + 7L) % 7)
    val weeks = (ChronoUnit.DAYS.between(start, firstDay.plusMonths(1)).toInt() + 6) / 7
    val cell = space.width / 7
    val rowHeight = min(space.height / (weeks + 2.2f), 1.1f * cell)
    val box = Box(space.x, space.centerY - (weeks + 2.2f) * rowHeight / 2, space.width, (weeks + 2.2f) * rowHeight)
    val textSize = min(0.66f * rowHeight, 0.5f * cell)
    val month = today.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
        .replaceFirstChar { it.titlecase(locale) }
    text(
        Box(box.x + 0.25f * cell, box.y, box.width - 0.25f * cell, 1.2f * rowHeight), "$month ${today.year}",
        0.85f * rowHeight, colors.highlight, isCentered = false,
    )
    val index = ChronoUnit.DAYS.between(start, today).toInt()
    val mark = min(1.12f * rowHeight, cell)
    shape(
        Box.square(
            box.x + (index % 7 + 0.5f) * cell, box.y + (index / 7 + 2.7f) * rowHeight, mark,
        ),
        WidgetShape.COOKIE_9, colors.accent,
    )
    for (row in 0..weeks) {
        val line = Box(box.x, box.y + (row + 1.2f) * rowHeight, box.width, rowHeight)
        add(R.layout.widget_month_row, line, R.id.widget_month_row) {
            DAY_IDS.forEachIndexed { column, id ->
                val day = start.plusDays((row - 1) * 7L + column)
                when {
                    row == 0 -> setText(
                        id, firstWeekday.plus(column.toLong()).getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                        textSize, colors.contentVariant,
                    )
                    day.month != today.month -> setText(id, "", textSize, colors.content)
                    else -> setText(
                        id, "%d".format(locale, day.dayOfMonth), textSize,
                        if (day == today) colors.container else colors.content,
                    )
                }
            }
        }
    }
}

/** Yesterday, today and tomorrow. */
internal fun RemoteViews.bindThreeDays(
    context: Context, colors: PaletteColors, size: SizeF, today: LocalDate = LocalDate.now(),
) = Stage(context, this, size).run {
    val locale = Locale.getDefault()
    val padding = 0.08f * min(width, height)
    // A low widget only has room for the days.
    val hasMonth = height >= 100f
    if (hasMonth) {
        text(
            Box(padding, 1.1f * padding, width - 2 * padding, 0.14f * height), "%d".format(locale, today.year),
            0.1f * height, colors.contentVariant,
        )
        text(
            Box(padding, 1.1f * padding + 0.13f * height, width - 2 * padding, 0.2f * height),
            today.month.getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) },
            0.15f * height, colors.highlight,
        )
    }
    val top = if (hasMonth) 0.46f * height else padding
    val row = Box(padding, top, width - 2 * padding, height - top - padding)
    val cell = row.width / 3
    val side = min(row.height, 1.12f * cell)
    for (offset in 0..2) {
        val day = today.plusDays(offset - 1L)
        val isToday = offset == 1
        val x = row.x + (offset + 0.5f) * cell
        if (isToday) shape(Box.square(x, row.centerY, side), WidgetShape.COOKIE_9, colors.accent)
        val color = if (isToday) colors.container else colors.content
        val textWidth = 0.72f * side
        text(
            Box(x - textWidth / 2, row.centerY - 0.3f * side, textWidth, 0.26f * side),
            day.dayOfWeek.getDisplayName(TextStyle.SHORT_STANDALONE, locale), 0.2f * side,
            if (isToday) color else colors.contentVariant,
        )
        text(
            Box(x - textWidth / 2, row.centerY - 0.06f * side, textWidth, 0.38f * side),
            "%d".format(locale, day.dayOfMonth), 0.3f * side, color,
        )
    }
}

/** Hours above minutes on a pill, next to a card with the weekday. */
internal fun RemoteViews.bindDayClock(
    context: Context, content: WidgetContent.DigitalClock, colors: PaletteColors, size: SizeF,
) = Stage(context, this, size).run {
    val padding = 0.075f * min(width, height)
    val inside = height - 2 * padding
    val pill = Box(padding, padding, min(0.62f * inside, 0.38f * width), inside)
    fill(pill, pill.width, colors.highlight)
    val digits = min(0.6f * pill.width, 0.36f * inside)
    val line = 1.2f * digits
    hours(Box(pill.x, pill.centerY - 0.9f * line, pill.width, line), content.hourFormat, digits, colors.container)
    minutes(Box(pill.x, pill.centerY - 0.1f * line, pill.width, line), digits, colors.container)

    val x = pill.x + pill.width + 0.7f * padding
    val card = Box(x, padding, width - x - padding, inside)
    fill(card, 0.2f * inside, colors.contentVariant, PALE)
    val text = 0.88f * card.width
    val textX = card.centerX - text / 2
    clock(
        Box(textX, card.y + 0.08f * inside, text, 0.2f * inside), "d MMMM", "d MMMM", widestDateEm("d MMMM"),
        0.13f * inside, colors.contentVariant,
    )
    clock(
        Box(textX, card.y + 0.27f * inside, text, 0.44f * inside), "EEE", "EEE", widestWeekdayEm("EEE"),
        0.36f * inside, colors.content,
    )
    val battery = readBatteries(context, includeBluetooth = false).firstOrNull()?.percent
    if (battery != null) {
        text(
            Box(textX, card.y + 0.72f * inside, text, 0.2f * inside),
            context.getString(R.string.battery_percent, battery), 0.13f * inside, colors.highlight,
        )
    }
}

/** A friendly face that holds the time. */
internal fun RemoteViews.bindFaceClock(
    context: Context,
    content: WidgetContent.DigitalClock,
    colors: PaletteColors,
    size: SizeF,
    area: ContentArea,
    today: LocalDate = LocalDate.now(),
) = Stage(context, this, size).run {
    val side = area.diameter
    val middle = width / 2
    val top = (height - side) / 2
    for (direction in listOf(-1, 1)) {
        val x = middle + direction * 0.2f * side
        shape(Box.square(x, top + 0.2f * side, 0.15f * side), WidgetShape.CIRCLE, colors.highlight)
        shape(
            Box.square(x + direction * 0.12f * side, top + 0.33f * side, 0.12f * side), WidgetShape.CIRCLE,
            colors.accent, 0x55,
        )
    }
    val mouth = 0.17f * side
    mask(Box(middle - mouth / 2, top + 0.27f * side, mouth, mouth / 2), Masks.smile(), colors.highlight)

    val pill = Box(middle - 0.36f * side, top + 0.46f * side, 0.72f * side, 0.24f * side)
    fill(pill, pill.height, colors.highlight)
    val hour = when (content.hourFormat) {
        HourFormat.SYSTEM -> "h:mm" to "HH:mm"
        HourFormat.H12 -> "h:mm" to "h:mm"
        HourFormat.H24 -> "HH:mm" to "HH:mm"
    }
    clock(pill, hour.first, hour.second, "00:00", 0.7f * pill.height, colors.container)

    val locale = Locale.getDefault()
    val cell = 0.26f * side
    for (offset in -1..1) {
        text(
            Box(middle + (offset - 0.5f) * cell, top + 0.76f * side, cell, 0.14f * side),
            today.plusDays(offset.toLong()).dayOfWeek.getDisplayName(TextStyle.SHORT_STANDALONE, locale),
            0.095f * side, if (offset == 0) colors.content else colors.contentVariant,
        )
    }
}

/** The weekday and the month next to the time on two shapes. */
internal fun RemoteViews.bindTimePill(
    context: Context, content: WidgetContent.DigitalClock, colors: PaletteColors, size: SizeF,
) = Stage(context, this, size).run {
    val high = min(height, 110f)
    val badge = min(0.68f * high, 0.3f * width)
    val end = 0.16f * high
    val hasDate = width >= 240f
    val right = if (hasDate) width - end - badge / 2 else width / 2 + 0.52f * badge
    val left = right - 1.04f * badge
    shape(Box.square(left, height / 2, badge), WidgetShape.COOKIE_9, colors.highlight)
    shape(Box.square(right, height / 2, badge), WidgetShape.COOKIE_4, colors.accent)
    hours(Box.square(left, height / 2, 0.8f * badge), content.hourFormat, 0.42f * badge, colors.container)
    minutes(Box.square(right, height / 2, 0.8f * badge), 0.42f * badge, colors.container)
    if (!hasDate) return@run
    val x = 0.26f * high
    val space = left - badge / 2 - 0.12f * high - x
    clock(
        Box(x, height / 2 - 0.34f * high, space, 0.38f * high), "EEEE d", "EEEE d", widestWeekdayEm("EEEE '00'"),
        0.28f * high, colors.content, isCentered = false,
    )
    clock(
        Box(x, height / 2 + 0.04f * high, space, 0.28f * high), "MMMM yyyy", "MMMM yyyy",
        widestDateEm("MMMM yyyy"), 0.18f * high, colors.highlight, isCentered = false,
    )
}
