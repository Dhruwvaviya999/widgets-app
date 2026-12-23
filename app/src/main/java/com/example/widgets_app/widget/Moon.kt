package com.example.widgets_app.widget

import android.content.Context
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import androidx.annotation.StringRes
import com.example.widgets_app.R
import java.time.Instant
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * How far the moon is ahead of the sun, in degrees: 0 is a new moon, 90 the first quarter and 180
 * a full moon.
 */
@JvmInline
value class MoonPhase(val degrees: Double) {
    /** The part of the disc that is lit, from 0 to 1. */
    val lit: Double get() = (1 - cos(Math.toRadians(degrees))) / 2

    @get:StringRes
    val label: Int
        get() = when {
            // The moon moves 12 degrees a day. It has one of these four names for about a day and a half.
            degrees < 9 || degrees > 351 -> R.string.moon_new
            degrees < 81 -> R.string.moon_waxing_crescent
            degrees <= 99 -> R.string.moon_first_quarter
            degrees < 171 -> R.string.moon_waxing_gibbous
            degrees <= 189 -> R.string.moon_full
            degrees < 261 -> R.string.moon_waning_gibbous
            degrees <= 279 -> R.string.moon_last_quarter
            else -> R.string.moon_waning_crescent
        }

    companion object {
        /** From chapters 47 and 48 of "Astronomical Algorithms" by Jean Meeus, to about a degree. */
        fun at(time: Instant): MoonPhase {
            // Centuries since noon on January 1, 2000.
            val t = (time.epochSecond / 86_400.0 - 10_957.5) / 36_525
            fun angle(degrees: Double) = Math.toRadians(degrees.mod(360.0))
            val elongation = angle(297.8501921 + 445_267.1114034 * t)
            val sun = angle(357.5291092 + 35_999.0502909 * t)
            val moon = angle(134.9633964 + 477_198.8675055 * t)
            val degrees = Math.toDegrees(elongation) +
                6.289 * sin(moon) - 2.100 * sin(sun) + 1.274 * sin(2 * elongation - moon) +
                0.658 * sin(2 * elongation) + 0.214 * sin(2 * moon) + 0.110 * sin(elongation)
            return MoonPhase(degrees.mod(360.0))
        }
    }
}

/** The picture is the one of the northern half of the world. */
internal fun RemoteViews.bindMoon(
    context: Context,
    colors: PaletteColors,
    area: ContentArea,
    now: Instant = Instant.now(),
) {
    val phase = MoonPhase.at(now)
    val isWide = !area.isRound && area.width >= 1.7f * area.height
    val hasTexts = isWide || area.height >= 84f
    val picture = when {
        isWide -> min(0.84f * area.height, 0.4f * area.width)
        hasTexts -> 0.58f * min(area.width, area.height)
        else -> 0.9f * min(area.width, area.height)
    }
    val id = R.id.widget_moon_picture
    setImageViewBitmap(id, Masks.moon(phase))
    setColorStateList(id, "setImageTintList", colors.highlight)
    setViewLayoutWidth(id, picture, COMPLEX_UNIT_DIP)
    setViewLayoutHeight(id, picture, COMPLEX_UNIT_DIP)

    val name = context.getString(phase.label)
    val percent = context.getString(R.string.battery_percent, (phase.lit * 100).roundToInt())
    val textWidth = when {
        isWide -> area.width - picture - 28f
        area.isRound -> 0.74f * area.width
        else -> 0.9f * area.width
    }
    val nameSize = min(if (isWide) 0.26f * area.height else 0.12f * area.height, textWidth / textWidthEm(name))
        .coerceIn(9f, 26f)
    show(R.id.widget_moon_name, hasTexts && !isWide)
    show(R.id.widget_moon_percent, hasTexts && !isWide)
    show(R.id.widget_moon_side, isWide)
    for (text in listOf(R.id.widget_moon_name, R.id.widget_moon_side_name)) {
        setText(text, name, nameSize, colors.content)
    }
    for (text in listOf(R.id.widget_moon_percent, R.id.widget_moon_side_percent)) {
        setText(text, percent, (0.85f * nameSize).coerceAtLeast(9f), colors.contentVariant)
    }
}
