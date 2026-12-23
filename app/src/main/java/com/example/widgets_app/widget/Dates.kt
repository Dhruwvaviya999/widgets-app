package com.example.widgets_app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.text.format.DateFormat
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.min

/** Days from [today] until the date, negative if it is over. Null without a date. */
internal fun WidgetContent.Countdown.daysLeft(today: LocalDate): Int? {
    val first = date ?: return null
    val next = if (repeatsYearly) {
        // Counted from the first date, so that February 29 comes back in leap years.
        generateSequence((today.year - first.year).coerceAtLeast(0).toLong()) { it + 1 }
            .map(first::plusYears).first { it >= today }
    } else {
        first
    }
    return ChronoUnit.DAYS.between(today, next).toInt()
}

internal fun RemoteViews.bindCountdown(
    context: Context,
    content: WidgetContent.Countdown,
    colors: PaletteColors,
    size: SizeF,
    area: ContentArea,
    today: LocalDate = LocalDate.now(),
) {
    val days = content.daysLeft(today)
    bindMessage(
        context,
        R.drawable.ic_calendar,
        if (days == null) R.string.countdown_choose else null,
        min(area.width, size.width),
        area.height,
        colors,
    )
    show(R.id.widget_countdown_texts, days != null)
    if (days == null) return

    val count = kotlin.math.abs(days)
    val number = if (days == 0) context.getString(R.string.countdown_today)
    else "%d".format(Locale.getDefault(), count)
    val numberSize = min(0.46f * area.height, 0.86f * area.width / textWidthEm(number))
    setText(R.id.widget_countdown_days, number, numberSize, colors.content)

    // The texts above and below the center have less room in a round shape.
    val width = area.width * if (area.isRound) 0.7f else 0.88f
    val textSize = (0.14f * area.height).coerceIn(10f, 24f)
    val title = content.title.trim()
    show(R.id.widget_countdown_title, title.isNotEmpty())
    setText(
        R.id.widget_countdown_title,
        title,
        min(textSize, width / textWidthEm(title)).coerceAtLeast(9f),
        colors.highlight,
    )
    setInt(R.id.widget_countdown_title, "setMaxWidth", px(context, width))

    val label = context.resources.getQuantityString(
        if (days > 0) R.plurals.countdown_left else R.plurals.countdown_ago, count,
    )
    show(R.id.widget_countdown_label, days != 0)
    setText(
        R.id.widget_countdown_label,
        label,
        min(0.9f * textSize, width / textWidthEm(label)),
        colors.contentVariant,
    )
}

private const val MIN_HEIGHT_WITH_YEAR = 76f

/** A dot for each day: strong if it is over, large if it is today, pale if it is still to come. */
internal fun RemoteViews.bindYear(
    context: Context,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
    today: LocalDate = LocalDate.now(),
) {
    val padding = maxOf(10f, 0.4f * cornerRadius(config, size))
    setPadding(context, R.id.widget_year_body, padding, 0.8f * padding, padding, 0.8f * padding)

    val width = size.width - 2 * padding
    val headerHeight = if (size.height < MIN_HEIGHT_WITH_YEAR) 0f
    else min(0.2f * size.height, 0.16f * size.width).coerceIn(20f, 40f)
    show(R.id.widget_year_header, headerHeight > 0)
    setViewLayoutHeight(R.id.widget_year_header, headerHeight, COMPLEX_UNIT_DIP)
    val textSize = 0.62f * headerHeight
    val locale = Locale.getDefault()
    setText(R.id.widget_year_title, "%d".format(locale, today.year), textSize, colors.content)
    val percent = today.dayOfYear * 100 / today.lengthOfYear()
    setText(
        R.id.widget_year_percent,
        context.getString(R.string.battery_percent, percent),
        textSize,
        colors.highlight,
    )

    val dots = R.id.widget_year_dots
    val height = size.height - 1.6f * padding - headerHeight
    setImageViewBitmap(dots, Masks.dots(today.lengthOfYear(), today.dayOfYear, width / height.coerceAtLeast(1f)))
    setColorStateList(dots, "setImageTintList", colors.highlight)
}

/** The next alarm of any clock app. */
class NextAlarm(val time: ZonedDateTime, /** Shows the alarm in the app that set it. */ val open: PendingIntent?) {
    companion object {
        fun read(context: Context): NextAlarm? =
            context.getSystemService(AlarmManager::class.java).nextAlarmClock?.let {
                NextAlarm(Instant.ofEpochMilli(it.triggerTime).atZone(ZoneId.systemDefault()), it.showIntent)
            }

        /** Tomorrow morning, for the gallery. */
        fun sample() = NextAlarm(
            LocalDate.now().plusDays(1).atTime(LocalTime.of(6, 30)).atZone(ZoneId.systemDefault()), null,
        )
    }
}

internal fun RemoteViews.bindAlarm(
    context: Context,
    content: WidgetContent.Alarm,
    colors: PaletteColors,
    size: SizeF,
) {
    val alarm = if (content.isSample) NextAlarm.sample() else NextAlarm.read(context)
    val locale = Locale.getDefault()
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
    bindBadge(
        context,
        colors,
        BadgeMetrics(size),
        R.drawable.ic_alarm,
        title = alarm?.let { DateTimeFormatter.ofPattern(pattern, locale).format(it.time) }
            ?: context.getString(R.string.alarm_none),
        // A weekday rather than "tomorrow", which would be wrong after midnight.
        subtitle = alarm?.time?.dayOfWeek?.getDisplayName(TextStyle.FULL_STANDALONE, locale),
        isBadgeImportant = false,
    )
}
