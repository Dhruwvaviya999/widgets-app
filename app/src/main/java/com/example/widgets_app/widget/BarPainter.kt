package com.example.widgets_app.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.annotation.ColorRes
import androidx.core.graphics.withSave
import com.example.widgets_app.R
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Draws the bar of a music widget the same as [waveSlider], [waveBar] and [progressBar], but can also make
 * the wave straight, which a widget can't. Everything is in pixels. The bar is [length] long and begins at 0,
 * and its middle is at 0 too. [high] is only for the one of [WidgetKind.MUSIC_CARD].
 */
internal class BarPainter(
    context: Context,
    private val kind: WidgetKind,
    colors: PaletteColors,
    private val length: Float,
    private val high: Float,
    /** See [waveBar]. */
    private val isWavy: Boolean = true,
) {
    private val dp = context.resources.displayMetrics.density
    private val isSlider = kind == WidgetKind.MUSIC_WAVE
    private val isPhoto = kind == WidgetKind.MUSIC_PHOTO

    private fun paint(context: Context, @ColorRes color: Int, opacity: Float = 1f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = context.getColor(color)
        alpha = (255 * opacity).roundToInt()
    }

    private val past = paint(context, if (isPhoto) colors.past else colors.highlight)
    private val line = Paint(past).apply {
        style = Paint.Style.STROKE
        strokeWidth = (if (!isPhoto) 4f else if (isWavy) 2.5f else 3.4f) * dp
        strokeJoin = Paint.Join.ROUND
        if (isPhoto) strokeCap = Paint.Cap.ROUND
    }
    private val rest = when (kind) {
        WidgetKind.MUSIC_WAVE -> paint(context, colors.content, 0.35f)
        WidgetKind.MUSIC_CARD -> paint(context, colors.contentVariant, PALE / 255f)
        else -> paint(context, colors.contentVariant)
    }
    private val handle = context.getDrawable(if (isPhoto) R.drawable.progress_dot else R.drawable.progress_handle)!!
        .mutate().apply { setTint(context.getColor(if (isPhoto) colors.muted else colors.highlight)) }
    private val path = Path()
    private val box = RectF()

    /** [grip] is 0 as in the widget and 1 for a bar that is held: then its line is straight. */
    fun draw(canvas: Canvas, share: Float, grip: Float) {
        val place = share.coerceIn(0f, 1f) * length
        when {
            isSlider -> {
                val gap = 6 * dp
                rest(canvas, 4 * dp, place + gap)
                // It ends at the handle, and always at the same height.
                val end = place - gap
                canvas.withSave {
                    clip(4 * dp, 18 * dp, end)
                    wave(this, end, 2.8f * (1 - grip), 26f) { it - end }
                }
            }
            isPhoto -> {
                rest(canvas, 3.4f * dp, place)
                if (place > 1) wave(canvas, place, if (isWavy) 3f * (1 - grip) else 0f, 22.8f) { -it }
            }
            else -> {
                rest(canvas, high, 0f)
                canvas.withSave {
                    clip(high, high, place)
                    box.set(0f, -high / 2, length, high / 2)
                    drawRect(box, past)
                }
            }
        }
        // The bar without a handle only gets one in the hand.
        val size = if (kind == WidgetKind.MUSIC_CARD) grip else 1f
        if (size <= 0) return
        val halfWidth = handle.intrinsicWidth / 2
        val halfHeight = handle.intrinsicHeight / 2
        canvas.withSave {
            translate(place, 0f)
            scale(size, size)
            handle.setBounds(-halfWidth, -halfHeight, halfWidth, halfHeight)
            handle.draw(this)
        }
    }

    /** What isn't over yet, from [start] on. */
    private fun rest(canvas: Canvas, height: Float, start: Float) = canvas.withSave {
        // In whole pixels, like the view in the widget.
        val high = height.roundToInt().toFloat()
        translate(0f, floor(-high / 2) + high / 2)
        clip(high, high, length)
        box.set(start, -high / 2, max(start, length), high / 2)
        drawRect(box, rest)
    }

    /** Only the bar up to [end], with ends as round as a line of [thickness] has. */
    private fun Canvas.clip(thickness: Float, height: Float, end: Float) {
        path.rewind()
        path.addRoundRect(0f, -height / 2, length, height / 2, thickness / 2, thickness / 2, Path.Direction.CW)
        clipPath(path)
        clipRect(0f, -height / 2, max(0f, end), height / 2)
    }

    /** A line up to [end] with waves of a [height] and [period] in dp. The [phase] is in pixels. */
    private fun wave(canvas: Canvas, end: Float, height: Float, period: Float, phase: (Float) -> Float) {
        path.rewind()
        fun y(x: Float) = height * dp * sin(2 * PI.toFloat() * phase(x) / (period * dp))
        // The slider is cut off at both ends, so the line goes on there.
        val more = if (isSlider) line.strokeWidth else 0f
        var x = -more
        path.moveTo(x, y(x))
        while (x < end + more) {
            x = min(end + more, x + dp)
            path.lineTo(x, y(x))
        }
        canvas.drawPath(path, line)
    }
}
