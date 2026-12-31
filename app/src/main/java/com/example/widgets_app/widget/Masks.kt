package com.example.widgets_app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.core.graphics.createBitmap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Drawings made of a [WidgetShape], to be tinted by the launcher. They only have an alpha channel,
 * and the same bitmap is used for every size of a widget: RemoteViews stores it only once.
 */
internal object Masks {
    private const val SIDE = 480
    /** Of the ring around the battery level, compared with the whole shape. */
    const val RING_HOLE = 0.62f
    private const val TRACK_ALPHA = 0x40
    private const val MOON_NIGHT_ALPHA = 0x30
    private const val CRATER_ALPHA = 0x2C
    private const val DOT_CELL = 28
    private const val DAY_PX = 144
    private const val QR_BORDER = 4
    private const val GAUGE_PX = 240
    private const val WAVE_PX = 36
    private const val WAVES = 12
    /** Where the craters are and how large, compared with the radius of the moon. */
    private val CRATERS = listOf(
        Triple(-0.35f, -0.4f, 0.22f), Triple(0.3f, -0.55f, 0.12f), Triple(0.45f, 0.05f, 0.18f),
        Triple(-0.1f, 0.15f, 0.13f), Triple(-0.55f, 0.25f, 0.14f), Triple(0.12f, 0.6f, 0.2f),
    )
    private val cache = LruCache<String, Bitmap>(24)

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

    /** An arc that is open at the bottom, filled up to [percent] from the left. */
    fun gauge(percent: Int): Bitmap = mask("gauge $percent", GAUGE_PX, GAUGE_PX) { canvas, paint ->
        val stroke = 0.1f * GAUGE_PX
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.strokeCap = Paint.Cap.ROUND
        val edge = stroke / 2 + 1
        // A little is always visible, as the round end of the line.
        canvas.drawArc(
            RectF(edge, edge, GAUGE_PX - edge, GAUGE_PX - edge), 140f, 2.6f * percent.coerceAtLeast(1), false, paint,
        )
    }

    /** A wavy line from the top to the bottom. */
    fun wave(): Bitmap = mask("wave", WAVE_PX, SIDE) { canvas, paint ->
        val path = Path().apply {
            moveTo(WAVE_PX / 2f, 6f)
            val step = (SIDE - 12f) / WAVES
            for (index in 0 until WAVES) {
                rQuadTo(if (index % 2 == 0) 0.8f * WAVE_PX else -0.8f * WAVE_PX, step / 2, 0f, step)
            }
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.18f * WAVE_PX
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawPath(path, paint)
    }

    /** A wavy line from the left to the right, in pixels. It leaves half of [height] free at both ends. */
    fun wavyLine(width: Int, height: Int, density: Float): Bitmap =
        mask("wavy $width $height", width, height) { canvas, paint ->
            val start = height / 2f
            val path = Path().apply {
                moveTo(start, start)
                for (x in 1..(width - height)) {
                    lineTo(start + x, start - 3f * density * sin(2 * PI.toFloat() * x / (22.8f * density)))
                }
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.5f * density
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            canvas.drawPath(path, paint)
        }

    /** The lower half of a circle, twice as wide as high. */
    fun smile(): Bitmap = mask("smile", DAY_PX, DAY_PX / 2) { canvas, paint ->
        val stroke = 0.14f * DAY_PX
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.strokeCap = Paint.Cap.ROUND
        val edge = stroke / 2 + 1
        canvas.drawArc(RectF(edge, edge - DAY_PX / 2f, DAY_PX - edge, DAY_PX / 2f - edge), 15f, 150f, false, paint)
    }

    /** A sun with two pale halos. */
    fun sun(): Bitmap = mask("sun") { canvas, paint ->
        for ((scale, alpha) in listOf(1f to 0x48, 0.8f to 0x60, 0.58f to 0xFF)) {
            paint.alpha = alpha
            canvas.drawPath(WidgetShape.COOKIE_12.path(SIDE, scale), paint)
        }
    }

    /** The lit part of the moon is opaque and the rest pale. */
    fun moon(phase: MoonPhase): Bitmap {
        // Steps too small to see, to draw it only a few times a day.
        val degrees = (phase.degrees / 2).toInt() * 2
        return mask("moon $degrees") { canvas, paint ->
            val center = SIDE / 2f
            val radius = 0.98f * center
            val disc = RectF(center - radius, center - radius, center + radius, center + radius)
            paint.alpha = MOON_NIGHT_ALPHA
            canvas.drawOval(disc, paint)

            // From the top along the bright edge to the bottom, and back along the border of the
            // night: half an ellipse, which bulges to the bright side before the half moon.
            val across = radius * cos(Math.toRadians(degrees.toDouble())).toFloat()
            val border = RectF(center - abs(across), disc.top, center + abs(across), disc.bottom)
            val lit = Path().apply {
                arcTo(disc, -90f, 180f)
                arcTo(border, 90f, if (across > 0) -180f else 180f)
                close()
            }
            // The other side is lit while the moon is waning.
            if (degrees > 180) lit.transform(Matrix().apply { setScale(-1f, 1f, center, center) })
            paint.alpha = 0xFF
            canvas.drawPath(lit, paint)

            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            paint.alpha = CRATER_ALPHA
            for ((x, y, size) in CRATERS) {
                canvas.drawCircle(center + x * radius, center + y * radius, size * radius, paint)
            }
        }
    }

    /**
     * [count] dots in rows, filling a space [aspect] times as wide as high. Those before [current]
     * are opaque and the later ones pale, and [current] itself is larger.
     */
    fun dots(count: Int, current: Int, aspect: Float): Bitmap {
        fun rows(columns: Int) = (count + columns - 1) / columns
        val columns = (7..60).maxBy { min(aspect / it, 1f / rows(it)) }
        val key = "dots $count $current $columns"
        return mask(key, columns * DOT_CELL, rows(columns) * DOT_CELL) { canvas, paint ->
            for (index in 0 until count) {
                paint.alpha = if (index < current) 0xFF else TRACK_ALPHA
                canvas.drawCircle(
                    (index % columns + 0.5f) * DOT_CELL,
                    (index / columns + 0.5f) * DOT_CELL,
                    DOT_CELL * if (index == current - 1) 0.5f else 0.33f,
                    paint,
                )
            }
        }
    }

    /** [icon] as a hole in a shape. The size of the icon already includes a margin around it. */
    fun badge(icon: Bitmap): Bitmap =
        createBitmap(BADGE_PX, BADGE_PX, Bitmap.Config.ALPHA_8).also {
            Canvas(it).run {
                drawPath(WidgetShape.COOKIE_12.path(BADGE_PX), Paint(Paint.ANTI_ALIAS_FLAG))
                val margin = 0.07f * BADGE_PX
                val inside = RectF(margin, margin, BADGE_PX - margin, BADGE_PX - margin)
                drawBitmap(icon, null, inside, holePaint().apply { isFilterBitmap = true })
            }
        }

    /** The same for one of the icons of this app. */
    fun badge(context: Context, @DrawableRes icon: Int): Bitmap {
        val key = "badge $icon"
        return cache[key] ?: run {
            val bitmap = createBitmap(BADGE_PX, BADGE_PX, Bitmap.Config.ALPHA_8)
            context.getDrawable(icon)!!.run {
                val margin = BADGE_PX / 4
                setBounds(margin, margin, BADGE_PX - margin, BADGE_PX - margin)
                draw(Canvas(bitmap))
            }
            badge(bitmap).also { cache.put(key, it) }
        }
    }

    /** A day of a habit: with a check mark, or as an outline while it can still be ticked off. */
    fun day(state: HabitDay): Bitmap = mask("day $state", DAY_PX, DAY_PX) { canvas, paint ->
        val shape = WidgetShape.COOKIE_9
        when (state) {
            HabitDay.DONE -> {
                canvas.drawPath(shape.path(DAY_PX), paint)
                val check = Path().apply {
                    moveTo(0.3f * DAY_PX, 0.52f * DAY_PX)
                    lineTo(0.44f * DAY_PX, 0.66f * DAY_PX)
                    lineTo(0.71f * DAY_PX, 0.37f * DAY_PX)
                }
                canvas.drawPath(
                    check,
                    holePaint().apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 0.1f * DAY_PX
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    },
                )
            }
            HabitDay.OPEN -> canvas.drawPath(
                shape.path(DAY_PX).apply { op(shape.path(DAY_PX, 0.82f), Path.Op.DIFFERENCE) }, paint,
            )
            HabitDay.OTHER -> {
                paint.alpha = TRACK_ALPHA
                canvas.drawPath(shape.path(DAY_PX), paint)
            }
        }
    }

    /** The dark squares of a QR code, inside of the empty border that scanners need. */
    fun qr(text: String): Bitmap = cache["qr $text"] ?: run {
        val code = encodeQr(text)
        val cells = code.width + 2 * QR_BORDER
        val cell = (SIDE / cells).coerceAtLeast(2)
        mask("qr $text", cell * cells, cell * cells) { canvas, paint ->
            // Neighbors would have a thin line between them.
            paint.isAntiAlias = false
            for (y in 0 until code.height) for (x in 0 until code.width) {
                if (code[x, y].toInt() != 1) continue
                val left = ((x + QR_BORDER) * cell).toFloat()
                val top = ((y + QR_BORDER) * cell).toFloat()
                canvas.drawRect(left, top, left + cell, top + cell, paint)
            }
        }
    }

    private fun holePaint() = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    }

    private fun ring(shape: WidgetShape): Path =
        shape.path(SIDE).apply { op(shape.path(SIDE, RING_HOLE), Path.Op.DIFFERENCE) }

    /** In the middle of a square of [side], [scale] times as large. */
    private fun WidgetShape.path(side: Int, scale: Float = 1f): Path = outline(side).apply {
        transform(Matrix().apply { setScale(scale, scale, side / 2f, side / 2f) })
    }

    private inline fun mask(
        key: String, width: Int = SIDE, height: Int = SIDE, draw: (Canvas, Paint) -> Unit,
    ): Bitmap =
        cache[key] ?: createBitmap(width, height, Bitmap.Config.ALPHA_8).also {
            draw(Canvas(it), Paint(Paint.ANTI_ALIAS_FLAG))
            cache.put(key, it)
        }
}
