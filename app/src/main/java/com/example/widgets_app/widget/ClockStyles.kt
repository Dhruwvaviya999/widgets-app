package com.example.widgets_app.widget

import android.content.Context
import android.text.format.DateFormat
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import com.example.widgets_app.R
import kotlin.math.min

/** The hands of an analog clock. They are vectors far larger than any widget, see clock_hand_hour. */
internal enum class Hands(@get:DrawableRes val hour: Int, @get:DrawableRes val minute: Int) {
    NORMAL(R.drawable.clock_hand_hour, R.drawable.clock_hand_minute),
    BOLD(R.drawable.clock_hand_hour_bold, R.drawable.clock_hand_minute_bold),
    LONG(R.drawable.clock_hand_hour_long, R.drawable.clock_hand_minute_long),

    /** A short thick hour hand and a long thin minute hand, like the clock of Google's green theme. */
    GARDEN(R.drawable.clock_hand_hour_thick, R.drawable.clock_hand_minute_thin),
}

/** The analog and the digital clock widget: one clock that fills the content area. */
internal fun RemoteViews.bindClock(
    context: Context,
    content: WidgetContent.Clock,
    colors: PaletteColors,
    size: SizeF,
    area: ContentArea,
) = Stage(context, this, size).run {
    val box = if (content.style.isAnalog) Box.square(width / 2, height / 2, area.diameter)
    else Box((width - area.width) / 2, (height - area.height) / 2, area.width, area.height)
    clockPart(context, box, content, colors)
}

/** The time in the style of [content], inside [box]. A clock with hands uses the largest square in it. */
internal fun Stage.clockPart(
    context: Context,
    box: Box,
    content: WidgetContent.Clock,
    colors: PaletteColors,
) {
    val face = Box.square(box.centerX, box.centerY, min(box.width, box.height))
    val side = face.width
    when (content.style) {
        ClockStyle.HANDS -> hands(context, face, content, colors)
        ClockStyle.NUMERALS -> {
            val reach = 0.4f * side
            val textBox = { x: Float, y: Float -> Box(x - 0.15f * side, y - 0.1f * side, 0.3f * side, 0.2f * side) }
            val numerals = listOf(
                "12" to textBox(face.centerX, face.centerY - reach),
                "3" to textBox(face.centerX + reach, face.centerY),
                "6" to textBox(face.centerX, face.centerY + reach),
                "9" to textBox(face.centerX - reach, face.centerY),
            )
            for ((numeral, place) in numerals) text(place, numeral, 0.15f * side, colors.highlight)
            hands(context, face, content, colors)
        }
        ClockStyle.MINIMAL -> {
            clock(
                Box(face.x + 0.2f * side, face.y + 0.03f * side, 0.6f * side, 0.11f * side), "EEE d", "EEE d",
                widestWeekdayEm("EEE '00'"), 0.085f * side, colors.contentVariant,
            )
            shape(Box.square(face.centerX, face.y + 0.84f * side, 0.09f * side), WidgetShape.CIRCLE, colors.highlight)
            hands(
                context, face, content, colors, Hands.BOLD, hourColor = colors.content, hasMarkers = false,
            )
        }
        ClockStyle.FADED -> {
            // Large pale digits, dots for the hours, and dark hands: a short thick one and a long thin one.
            val digits = 0.4f * side
            hours(
                Box(face.x, face.centerY - 1.02f * digits, side, 1.2f * digits), content.hourFormat, digits,
                colors.highlight, alpha = FADED_ALPHA,
            )
            minutes(
                Box(face.x, face.centerY - 0.18f * digits, side, 1.2f * digits), digits, colors.highlight,
                alpha = FADED_ALPHA,
            )
            hands(
                context, face, content, colors, Hands.GARDEN, hourColor = colors.content,
                minuteColor = colors.contentVariant, secondColor = colors.accent, hasMarkers = true,
            )
        }
        ClockStyle.CENTER -> {
            hands(context, face, content, colors, Hands.LONG, hourColor = colors.highlight)
            val disc = 0.5f * side
            shape(Box.square(face.centerX, face.centerY, disc), WidgetShape.CIRCLE, colors.highlight)
            hours(
                Box(face.centerX - disc / 2, face.centerY - 0.5f * disc, disc, 0.5f * disc), content.hourFormat,
                0.4f * disc, colors.container,
            )
            minutes(Box(face.centerX - disc / 2, face.centerY, disc, 0.5f * disc), 0.4f * disc, colors.container)
        }
        ClockStyle.STACK -> {
            val digits = min(box.width / textWidthEm("00"), box.height / 2.05f)
            hours(
                Box(box.x, box.centerY - 1.1f * digits, box.width, 1.2f * digits), content.hourFormat, digits,
                colors.content,
            )
            minutes(Box(box.x, box.centerY - 0.1f * digits, box.width, 1.2f * digits), digits, colors.highlight)
        }
        ClockStyle.TILES -> {
            // Next to each other, or above each other if that gives larger tiles.
            val beside = min(box.height, box.width / 2.1f)
            val above = min(box.width, box.height / 2.1f)
            val tile = maxOf(beside, above)
            val step = 0.55f * tile
            val hour = if (beside >= above) Box.square(box.centerX - step, box.centerY, tile)
            else Box.square(box.centerX, box.centerY - step, tile)
            val minute = if (beside >= above) Box.square(box.centerX + step, box.centerY, tile)
            else Box.square(box.centerX, box.centerY + step, tile)
            shape(hour, WidgetShape.COOKIE_9, colors.highlight)
            shape(minute, WidgetShape.COOKIE_4, colors.accent)
            hours(Box.square(hour.centerX, hour.centerY, 0.8f * tile), content.hourFormat, 0.42f * tile, colors.container)
            minutes(Box.square(minute.centerX, minute.centerY, 0.8f * tile), 0.42f * tile, colors.container)
        }
        ClockStyle.TALL -> {
            val hoursBox = Box(box.x, box.y, 0.58f * box.width, box.height)
            hours(hoursBox, content.hourFormat, box.height, colors.highlight, ClockFont.THIN)
            val right = box.x + 0.62f * box.width
            minutes(
                Box(right, box.y + 0.04f * box.height, 0.38f * box.width, 0.5f * box.height), 0.42f * box.height,
                colors.content, ClockFont.THIN,
            )
            if (content.hourFormat.is12Hours(context)) {
                val pill = Box(right + 0.01f * box.width, box.y + 0.62f * box.height, 0.34f * box.width, 0.28f * box.height)
                fill(pill, pill.height, colors.highlight)
                clock(pill, "a", "a", "AM", 0.6f * pill.height, colors.container)
            }
        }
        ClockStyle.BOLD -> {
            val hasDate = box.height >= 60f
            if (hasDate) {
                clock(
                    Box(box.x, box.y + 0.06f * box.height, box.width, 0.2f * box.height), "EEE, d MMM", "EEE, d MMM",
                    widestWeekdayEm("EEE, '00' MMM"), 0.14f * box.height, colors.contentVariant,
                )
            }
            val top = if (hasDate) 0.26f else 0.05f
            oneLine(
                Box(box.x, box.y + top * box.height, box.width, (1 - top - 0.04f) * box.height), content.hourFormat,
                colors.highlight, ClockFont.BLACK,
            )
        }
        ClockStyle.SERIF -> oneLine(
            Box(box.x, box.y + 0.1f * box.height, box.width, 0.8f * box.height), content.hourFormat, colors.content,
            ClockFont.SERIF,
        )
        ClockStyle.SCRIPT -> oneLine(
            Box(box.x, box.y + 0.05f * box.height, box.width, 0.9f * box.height), content.hourFormat,
            colors.highlight, ClockFont.SCRIPT,
        )
    }
}

private const val FADED_ALPHA = 0.45f

private fun Stage.hands(
    context: Context,
    face: Box,
    content: WidgetContent.Clock,
    colors: PaletteColors,
    hands: Hands = Hands.NORMAL,
    @ColorRes hourColor: Int = colors.muted,
    @ColorRes minuteColor: Int = colors.highlight,
    @ColorRes secondColor: Int = colors.accent,
    hasMarkers: Boolean = content.showHourMarkers,
) = add(R.layout.widget_part_analog, face, R.id.widget_analog_clock) {
    bindAnalogClock(context, content, colors, hands, hourColor, minuteColor, secondColor, hasMarkers)
}

/** Hours and minutes with a colon between them. */
private fun Stage.oneLine(box: Box, hourFormat: HourFormat, @ColorRes color: Int, font: ClockFont) {
    val (format12, format24) = when (hourFormat) {
        HourFormat.SYSTEM -> "h:mm" to "HH:mm"
        HourFormat.H12 -> "h:mm" to "h:mm"
        HourFormat.H24 -> "HH:mm" to "HH:mm"
    }
    clock(box, format12, format24, "00:00", box.height, color, font = font)
}

/** Whether a clock in this format shows AM or PM. */
internal fun HourFormat.is12Hours(context: Context) = when (this) {
    HourFormat.SYSTEM -> !DateFormat.is24HourFormat(context)
    HourFormat.H12 -> true
    HourFormat.H24 -> false
}
