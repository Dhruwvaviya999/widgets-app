package com.example.widgets_app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt

private const val LINE_DP = 2.5f
private const val DOT_DP = 5f
private const val AREA_ALPHA = 0x60
private const val BASELINE_ALPHA = 0x90

/**
 * A smooth line through [points] above an area that fades out, to be tinted by the launcher. The
 * points go from (0, 0) at the bottom left to (1, 1), ordered by x, and the one at [dot] is marked.
 * [baseline] is the height of a dashed line. The line keeps [endDp] and [bottomDp] free, but its area doesn't.
 */
internal fun graphBitmap(
    context: Context, widthDp: Float, heightDp: Float, points: List<PointF>, dot: Int = 0, baseline: Float? = null,
    endDp: Float = 0f, bottomDp: Float = DOT_DP,
): Bitmap {
    val metrics = context.resources.displayMetrics
    // Sharp on usual widgets, and still small enough for the 16 sizes that a widget can have.
    val maxPixels = metrics.widthPixels * metrics.heightPixels / 5f
    val scale = min(metrics.density, sqrt(maxPixels / (widthDp * heightDp)))
    val width = (widthDp * scale).roundToInt().coerceAtLeast(1)
    val height = (heightDp * scale).roundToInt().coerceAtLeast(1)
    val bitmap = createBitmap(width, height, Bitmap.Config.ALPHA_8)
    if (points.size < 2) return bitmap

    // The dot has to fit in at the top and the bottom.
    val margin = DOT_DP * scale
    val bottom = maxOf(DOT_DP, bottomDp) * scale
    fun y(value: Float) = height - bottom - value * (height - bottom - margin)
    val lineWidth = width - endDp * scale
    val placed = points.map { PointF((it.x * lineWidth).coerceIn(0f, width - maxOf(DOT_DP, endDp) * scale), y(it.y)) }
    val line = smoothPath(placed)
    val area = Path(line).apply {
        lineTo(placed.last().x, height.toFloat())
        lineTo(placed.first().x, height.toFloat())
        close()
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    Canvas(bitmap).run {
        paint.shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(), AREA_ALPHA shl 24, 0, Shader.TileMode.CLAMP,
        )
        drawPath(area, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        if (baseline != null) {
            paint.alpha = BASELINE_ALPHA
            paint.strokeWidth = scale
            paint.pathEffect = DashPathEffect(floatArrayOf(3 * scale, 4 * scale), 0f)
            drawLine(0f, y(baseline), lineWidth, y(baseline), paint)
            paint.pathEffect = null
            paint.alpha = 0xFF
        }
        paint.strokeWidth = LINE_DP * scale
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        drawPath(line, paint)

        // A gap around the dot sets it apart from the line.
        val (x, y) = placed[dot].run { x to y }
        paint.style = Paint.Style.FILL
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        drawCircle(x, y, (DOT_DP + 2) * scale, paint)
        paint.xfermode = null
        drawCircle(x, y, 0.9f * DOT_DP * scale, paint)
    }
    return bitmap
}

/** Never rises above or falls below its neighbors between two points, unlike a usual spline. */
private fun smoothPath(points: List<PointF>): Path {
    val slopes = points.zipWithNext { a, b -> (b.y - a.y) / (b.x - a.x).coerceAtLeast(0.001f) }
    val tangents = points.indices.map { index ->
        val before = slopes.getOrElse(index - 1) { slopes.first() }
        val after = slopes.getOrElse(index) { slopes.last() }
        if (before.sign != after.sign || before == 0f) 0f
        else 2 * before * after / (before + after)
    }
    return Path().apply {
        moveTo(points.first().x, points.first().y)
        for (index in 1 until points.size) {
            val from = points[index - 1]
            val to = points[index]
            val third = abs(to.x - from.x) / 3
            cubicTo(
                from.x + third, from.y + tangents[index - 1] * third,
                to.x - third, to.y - tangents[index] * third,
                to.x, to.y,
            )
        }
    }
}
