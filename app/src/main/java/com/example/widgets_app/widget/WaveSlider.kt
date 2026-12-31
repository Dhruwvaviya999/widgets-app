package com.example.widgets_app.widget

import android.content.Context
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import com.example.widgets_app.R
import kotlin.math.ceil
import kotlin.math.max

/** The thickness of the straight line, in dp. */
private const val REST = 4f

/** The free space between the handle and the lines, measured from the middle of the handle. */
private const val GAP = 6f

/**
 * The past of a track as a wavy line, a handle where it is, and a straight line for the rest. The slider is
 * [length] dp long, begins at [x], and its middle is at [y]. With [secondsLeft] it goes on until the end by
 * itself. Without a [share] the track has no end, and there is only the wave.
 *
 * Unlike [waveBar] it needs no color behind it that could hide the wave, so it can lie on a picture. The wave
 * is fixed to the handle and moves together with it. The clock of the phone is [now], in milliseconds.
 */
internal fun Stage.waveSlider(
    context: Context,
    x: Float,
    y: Float,
    length: Float,
    share: Float?,
    secondsLeft: Double?,
    colors: PaletteColors,
    now: Long = System.currentTimeMillis(),
) {
    val density = context.resources.displayMetrics.density
    // In whole pixels, since the pictures on the hands of the clocks are drawn from the first one on.
    val handle = context.getDrawable(R.drawable.progress_handle)!!
    val handleWidth = handle.intrinsicWidth / density
    val high = handle.intrinsicHeight / density
    val edge = handleWidth / 2
    val period = context.getDrawable(R.drawable.progress_wave_tile)!!.intrinsicWidth / density
    val place = if (share == null) length + GAP else share.coerceIn(0f, 1f) * length
    val hand = secondsLeft?.let { ProgressHand.of(place, length, it, now) }

    add(R.layout.widget_part_slider, Box(x - edge, y - high / 2, length + 2 * edge, high)) {
        setViewOutlinePreferredRadius(R.id.widget_part, 0f, COMPLEX_UNIT_DIP)
        for ((id, height) in listOf(R.id.widget_slider_past to high, R.id.widget_slider_rest to REST)) {
            setViewLayoutWidth(id, length, COMPLEX_UNIT_DIP)
            setViewLayoutHeight(id, height, COMPLEX_UNIT_DIP)
            setViewLayoutMargin(id, RemoteViews.MARGIN_LEFT, edge, COMPLEX_UNIT_DIP)
            setViewOutlinePreferredRadius(id, REST / 2, COMPLEX_UNIT_DIP)
        }

        /** At least [space], and so much that the wave is always at the same height where it ends. */
        fun waveLength(space: Float) = (ceil(max(0f, space) / period) + 0.25f) * period

        val wave = waveLength(place)
        still(R.id.widget_slider_wave, hand == null, place - GAP - wave, wave, colors.highlight)
        // Longer than needed, for the round end of the space around it.
        still(R.id.widget_slider_rest_line, hand == null, place + GAP, length - place + REST, colors.content)
        still(R.id.widget_slider_handle, hand == null && share != null, place, handleWidth, colors.highlight)

        val pastHand = hand?.moved(-GAP)
        setHand(
            context, R.id.widget_slider_wave_clock, pastHand, length, high, R.drawable.progress_wave_hand,
            colors.highlight, side = pastHand?.let { waveLength(max(it.x, length - it.x)) } ?: 0f,
        )
        setHand(
            context, R.id.widget_slider_rest_clock, hand?.moved(GAP), length, REST,
            R.drawable.progress_hand_rest, colors.content,
        )
        // The handle is drawn in the first pixels of the view, so the view is as narrow as the handle.
        setHand(
            context, R.id.widget_slider_handle_clock, hand?.moved(edge), length + 2 * edge, high,
            R.drawable.progress_handle_hand, colors.highlight, side = edge,
        )
        for (id in listOf(R.id.widget_slider_rest_line, R.id.widget_slider_rest_clock)) {
            setFloat(id, "setAlpha", REST_ALPHA)
        }
    }
}

private const val REST_ALPHA = 0.35f
