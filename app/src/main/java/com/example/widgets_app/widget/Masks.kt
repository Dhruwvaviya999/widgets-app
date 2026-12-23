package com.example.widgets_app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.LruCache
import androidx.core.graphics.createBitmap

/**
 * Drawings made of a [WidgetShape], to be tinted by the launcher. They only have an alpha channel,
 * and the same bitmap is used for every size of a widget: RemoteViews stores it only once.
 */
internal object Masks {
    private const val SIDE = 480
    /** Of the ring around the battery level, compared with the whole shape. */
    const val RING_HOLE = 0.62f
    private const val TRACK_ALPHA = 0x40
    private val cache = LruCache<String, Bitmap>(12)

    /** The part of the ring that is filled at [percent], clockwise from the top. */
    fun ringLevel(shape: WidgetShape, percent: Int): Bitmap = mask("ring $shape $percent") { canvas, paint ->
        val path = ring(shape)
        if (percent < 100) {
            val sector = Path().apply {
                moveTo(SIDE / 2f, SIDE / 2f)
                arcTo(RectF(-SIDE / 2f, -SIDE / 2f, SIDE * 1.5f, SIDE * 1.5f), -90f, 3.6f * percent)
                close()
            }
            path.op(sector, Path.Op.INTERSECT)
        }
        canvas.drawPath(path, paint)
    }

    fun ringTrack(shape: WidgetShape): Bitmap = mask("track $shape") { canvas, paint ->
        paint.alpha = TRACK_ALPHA
        canvas.drawPath(ring(shape), paint)
    }

    /** A shape filled from the bottom up to [percent], in front of its pale outline. */
    fun filled(shape: WidgetShape, percent: Int): Bitmap = mask("filled $shape $percent") { canvas, paint ->
        val path = shape.path(SIDE)
        val top = SIDE * (1 - percent / 100f)
        canvas.save()
        canvas.clipRect(0f, 0f, SIDE.toFloat(), top)
        paint.alpha = TRACK_ALPHA
        canvas.drawPath(path, paint)
        canvas.restore()
        canvas.clipRect(0f, top, SIDE.toFloat(), SIDE.toFloat())
        paint.alpha = 0xFF
        canvas.drawPath(path, paint)
    }

    /** A sun with two pale halos. */
    fun sun(): Bitmap = mask("sun") { canvas, paint ->
        for ((scale, alpha) in listOf(1f to 0x48, 0.8f to 0x60, 0.58f to 0xFF)) {
            paint.alpha = alpha
            canvas.drawPath(WidgetShape.COOKIE_12.path(SIDE, scale), paint)
        }
    }

    private fun ring(shape: WidgetShape): Path =
        shape.path(SIDE).apply { op(shape.path(SIDE, RING_HOLE), Path.Op.DIFFERENCE) }

    /** In the middle of a square of [side], [scale] times as large. */
    private fun WidgetShape.path(side: Int, scale: Float = 1f): Path = outline(side).apply {
        transform(Matrix().apply { setScale(scale, scale, side / 2f, side / 2f) })
    }

    private inline fun mask(key: String, draw: (Canvas, Paint) -> Unit): Bitmap =
        cache[key] ?: createBitmap(SIDE, SIDE, Bitmap.Config.ALPHA_8).also {
            draw(Canvas(it), Paint(Paint.ANTI_ALIAS_FLAG))
            cache.put(key, it)
        }
}
