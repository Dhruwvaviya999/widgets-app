package com.example.widgets_app.widget

import android.content.Context
import android.graphics.drawable.Icon
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import com.example.widgets_app.R
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.tan

/**
 * The end of a progress bar that moves by itself. A widget can only move by itself what is a clock, so
 * this is the hand of an AnalogClock whose middle lies so far below the bar that only a short piece of
 * the hand passes through it, almost upright. The time zone turns the hand to the right place.
 *
 * All lengths are in dp, and the bar starts at 0.
 */
internal class ProgressHand(
    val isHourHand: Boolean,
    /** For the clock, such as +05:17. */
    val zone: String,
    /** The middle of the clock. */
    val x: Float,
    /** How far the middle of the clock is below the middle of the bar. */
    val radius: Float,
) {
    /** For a bar that begins somewhere else. */
    fun moved(by: Float) = ProgressHand(isHourHand, zone, x + by, radius)

    companion object {
        /** The hand in drawable/progress_hand is a bit longer. */
        const val MAX_RADIUS = 60_000.0
        /**
         * Later the hand would lean too much, and its end would be too low. Until then there is a new one,
         * see [MusicListenerService].
         */
        const val MAX_SECONDS = 240.0

        /**
         * For a bar that is filled up to [start] at the time [now], in milliseconds, and up to [end] after
         * [seconds]. Null if it is over so soon that no hand is fast enough.
         */
        fun of(start: Float, end: Float, seconds: Double, now: Long): ProgressHand? {
            if (seconds < 1 || end <= start) return null
            val speed = (end - start) / seconds
            // The hour hand is the slower one, so it is longer and stands more upright.
            val hours = listOf(12, 1).firstOrNull { speed * it * 3_600 / (2 * PI) <= MAX_RADIUS } ?: return null
            val radians = 2 * PI / (hours * 3_600)
            val until = min(seconds, MAX_SECONDS)
            // Time zones only have whole minutes, so that is when the hand can point straight up.
            val minute = ((now / 1_000.0 + until / 2) / 60).roundToLong()
            val turn = Math.floorMod(-minute, hours * 60L).let { if (it > hours * 30L) it - hours * 60L else it }
            fun slope(second: Double) = tan(radians * (now / 1_000.0 + second - 60 * minute))
            val radius = speed * until / (slope(until) - slope(0.0))
            return ProgressHand(
                isHourHand = hours == 12,
                zone = ZoneOffset.ofTotalSeconds(60 * turn.toInt()).id,
                x = (start - radius * slope(0.0)).toFloat(),
                radius = radius.toFloat(),
            )
        }
    }
}

/**
 * A bar that is filled up to [share], between 0 and 1. With [secondsLeft] it goes on until it is full.
 * The clock of the phone is [now], in milliseconds.
 */
internal fun Stage.progressBar(
    context: Context,
    box: Box,
    share: Float,
    secondsLeft: Double?,
    @ColorRes color: Int,
    @ColorRes trackColor: Int,
    now: Long = System.currentTimeMillis(),
) = add(R.layout.widget_part_progress, box) {
    setViewOutlinePreferredRadius(R.id.widget_part, box.height / 2, COMPLEX_UNIT_DIP)
    setColorStateList(R.id.widget_progress_track, "setImageTintList", trackColor)
    setInt(R.id.widget_progress_track, "setImageAlpha", PALE)

    val end = share.coerceIn(0f, 1f) * box.width
    val hand = secondsLeft?.let { ProgressHand.of(end, box.width, it, now) }
    val past = R.id.widget_progress_past
    show(past, hand == null)
    setViewLayoutWidth(past, end, COMPLEX_UNIT_DIP)
    setColorStateList(past, "setImageTintList", color)
    setHand(
        context, R.id.widget_progress_clock, hand, box.width, box.height, R.drawable.progress_hand, color,
    )
}

/**
 * Shows [hand] in the clock with the [id], or hides it. The clock is in a bar of [width] and [height].
 * [side] is the space on both sides of the middle of the clock, by default as much as the bar needs.
 */
internal fun RemoteViews.setHand(
    context: Context,
    id: Int,
    hand: ProgressHand?,
    width: Float,
    height: Float,
    @DrawableRes drawable: Int,
    @ColorRes color: Int,
    side: Float = if (hand == null) 0f else max(hand.x, width - hand.x),
) {
    show(id, hand != null)
    if (hand == null) return
    setViewLayoutWidth(id, 2 * side, COMPLEX_UNIT_DIP)
    setViewLayoutHeight(id, 2 * hand.radius + height, COMPLEX_UNIT_DIP)
    setViewLayoutMargin(id, RemoteViews.MARGIN_LEFT, hand.x - side, COMPLEX_UNIT_DIP)
    setString(id, "setTimeZone", hand.zone)
    val name = if (hand.isHourHand) "HourHand" else "MinuteHand"
    // The tint first: the clock only redraws itself when a drawable is set.
    setColorStateList(id, "set${name}TintList", color)
    setIcon(id, "set$name", Icon.createWithResource(context, drawable))
}
