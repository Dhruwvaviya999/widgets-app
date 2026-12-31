package com.example.widgets_app.widget

import android.content.Context
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import com.example.widgets_app.R

/** The thickness of the straight line, in dp. */
private const val REST = 3.4f

/**
 * The past of a track as a wavy line, a dot where it is, and a straight line for the rest. The line is
 * [length] dp long, begins at [x], and its middle is at [y]. With [secondsLeft] the dot goes on until the
 * end by itself. The clock of the phone is [now], in milliseconds.
 *
 * The wave that isn't reached yet is hidden behind the color of the widget. If that is see-through, the
 * line must not be [isWavy].
 */
internal fun Stage.waveBar(
    context: Context,
    x: Float,
    y: Float,
    length: Float,
    share: Float,
    secondsLeft: Double?,
    colors: PaletteColors,
    isWavy: Boolean = true,
    now: Long = System.currentTimeMillis(),
) {
    val density = context.resources.displayMetrics.density
    // In whole pixels, since the dot on the hand of the clock is drawn from the first one on.
    val dot = context.getDrawable(R.drawable.progress_dot)!!
    val dotWidth = dot.intrinsicWidth / density
    val high = dot.intrinsicHeight / density
    val edge = dotWidth / 2
    val box = Box(x - edge, y - high / 2, length + 2 * edge, high)
    val place = share.coerceIn(0f, 1f) * length
    val hand = secondsLeft?.let { ProgressHand.of(edge + place, edge + length, it, now) }

    add(R.layout.widget_part_wave, box) {
        setViewOutlinePreferredRadius(R.id.widget_part, 0f, COMPLEX_UNIT_DIP)
        show(R.id.widget_wave, isWavy)
        setImageViewBitmap(R.id.widget_wave, Masks.wavyLine(px(context, box.width), dot.intrinsicHeight, density))
        setColorStateList(R.id.widget_wave, "setImageTintList", colors.past)

        val rest = R.id.widget_wave_rest
        setViewLayoutWidth(rest, length, COMPLEX_UNIT_DIP)
        setViewLayoutHeight(rest, REST, COMPLEX_UNIT_DIP)
        setViewLayoutMargin(rest, RemoteViews.MARGIN_LEFT, edge, COMPLEX_UNIT_DIP)
        setViewOutlinePreferredRadius(rest, REST / 2, COMPLEX_UNIT_DIP)

        // Under the rest, which hides what isn't reached yet.
        still(R.id.widget_wave_past_line, !isWavy, 0f, length + REST, colors.past)
        still(R.id.widget_wave_cover, isWavy && hand == null, edge + place, length + edge - place, colors.container)
        // Longer than needed, for the round end of the space around it.
        still(R.id.widget_wave_rest_line, hand == null, place, length - place + REST, colors.contentVariant)
        still(R.id.widget_wave_dot, hand == null, place, dotWidth, colors.muted)

        setHand(
            context, R.id.widget_wave_cover_clock, hand.takeIf { isWavy }, box.width, high,
            R.drawable.progress_hand_rest, colors.container,
        )
        setHand(
            context, R.id.widget_wave_rest_clock, hand?.moved(-edge), length, REST,
            R.drawable.progress_hand_rest, colors.contentVariant,
        )
        // The dot is drawn in the first pixels of the view, so the view is as narrow as the dot.
        setHand(
            context, R.id.widget_wave_dot_clock, hand, box.width, high,
            R.drawable.progress_dot_hand, colors.muted, side = dotWidth / 2,
        )
    }
}

/** A part of the bar that stays where it is, for a track that doesn't play. */
internal fun RemoteViews.still(id: Int, isVisible: Boolean, x: Float, width: Float, @ColorRes color: Int) {
    show(id, isVisible)
    setViewLayoutMargin(id, RemoteViews.MARGIN_LEFT, x, COMPLEX_UNIT_DIP)
    setViewLayoutWidth(id, width, COMPLEX_UNIT_DIP)
    setColorStateList(id, "setImageTintList", color)
}

/** A radio station has no end, so there is only the wave. */
internal fun Stage.endlessWave(context: Context, x: Float, y: Float, length: Float, @ColorRes color: Int) {
    val density = context.resources.displayMetrics.density
    val dot = context.getDrawable(R.drawable.progress_dot)!!
    val edge = dot.intrinsicWidth / density / 2
    val high = dot.intrinsicHeight / density
    val box = Box(x - edge, y - high / 2, length + 2 * edge, high)
    mask(box, Masks.wavyLine(px(context, box.width), dot.intrinsicHeight, density), color)
}
