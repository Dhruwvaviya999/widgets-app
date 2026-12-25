@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.widgets_app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.util.LruCache
import androidx.annotation.StringRes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.core.graphics.createBitmap
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.example.widgets_app.R
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class WidgetShape(
    @get:StringRes val label: Int,
    /** Null for [ROUNDED_RECTANGLE], which fills the widget instead of being drawn as a bitmap. */
    private val polygonOf: (() -> RoundedPolygon)?,
) {
    ROUNDED_RECTANGLE(R.string.shape_rounded_rectangle, null),
    CIRCLE(R.string.shape_circle, { MaterialShapes.Circle }),
    SQUARE(R.string.shape_square, { MaterialShapes.Square }),
    PILL(R.string.shape_pill, { MaterialShapes.Pill }),
    OVAL(R.string.shape_oval, { MaterialShapes.Oval }),
    COOKIE_4(R.string.shape_cookie4, { MaterialShapes.Cookie4Sided }),
    COOKIE_6(R.string.shape_cookie6, { MaterialShapes.Cookie6Sided }),
    COOKIE_7(R.string.shape_cookie7, { MaterialShapes.Cookie7Sided }),
    COOKIE_9(R.string.shape_cookie9, { MaterialShapes.Cookie9Sided }),
    COOKIE_12(R.string.shape_cookie12, { MaterialShapes.Cookie12Sided }),
    CLOVER_4(R.string.shape_clover4, { MaterialShapes.Clover4Leaf }),
    CLOVER_8(R.string.shape_clover8, { MaterialShapes.Clover8Leaf }),
    SUNNY(R.string.shape_sunny, { MaterialShapes.Sunny }),
    VERY_SUNNY(R.string.shape_very_sunny, { MaterialShapes.VerySunny }),
    FLOWER(R.string.shape_flower, { MaterialShapes.Flower }),
    SOFT_BURST(R.string.shape_soft_burst, { MaterialShapes.SoftBurst }),
    PUFFY(R.string.shape_puffy, { MaterialShapes.Puffy }),
    PENTAGON(R.string.shape_pentagon, { MaterialShapes.Pentagon }),
    GEM(R.string.shape_gem, { MaterialShapes.Gem }),
    ARCH(R.string.shape_arch, { MaterialShapes.Arch }),
    GHOSTISH(R.string.shape_ghostish, { MaterialShapes.Ghostish });

    val polygon: RoundedPolygon? get() = polygonOf?.invoke()

    private val geometry: ShapeGeometry? by lazy { polygon?.let(::ShapeGeometry) }

    /**
     * Diameter of the largest circle around the shape's center that stays inside it, as a fraction
     * of the side of the square the shape is drawn in. Content is sized to fit in it.
     */
    val innerDiameter: Float get() = geometry?.innerDiameter ?: 1f

    /** The outline in a square of [sidePx]. Not for [ROUNDED_RECTANGLE]. */
    fun outline(sidePx: Int): Path = checkNotNull(geometry) { "$this has no outline" }.outline(sidePx)

    /** The shape as the alpha channel of a square, or null for [ROUNDED_RECTANGLE]. */
    fun bitmap(sidePx: Int): Bitmap? {
        val geometry = geometry ?: return null
        val key = this to sidePx
        return bitmaps[key]?.takeUnless { it.isRecycled } ?: geometry.draw(sidePx).also { bitmaps.put(key, it) }
    }

    private companion object {
        // Returning the same instance matters too: RemoteViews stores a shared bitmap only once.
        val bitmaps = object : LruCache<Pair<WidgetShape, Int>, Bitmap>(8 * 1024 * 1024) {
            override fun sizeOf(key: Pair<WidgetShape, Int>, value: Bitmap) = value.byteCount
        }
    }
}

/** Places a polygon with its center (not its bounding box) in the middle of a unit square. */
private class ShapeGeometry(private val polygon: RoundedPolygon) {
    private val cx = polygon.centerX
    private val cy = polygon.centerY
    private val halfExtent: Float
    val innerDiameter: Float

    init {
        val (left, top, right, bottom) = polygon.calculateBounds(approximate = false)
        halfExtent = max(max(cx - left, right - cx), max(cy - top, bottom - cy))

        var innerRadius = Float.MAX_VALUE
        for (c in polygon.cubics) {
            for (i in 0 until SAMPLES) {
                val t = i / SAMPLES.toFloat()
                val x = bezier(t, c.anchor0X, c.control0X, c.control1X, c.anchor1X)
                val y = bezier(t, c.anchor0Y, c.control0Y, c.control1Y, c.anchor1Y)
                innerRadius = min(innerRadius, hypot(x - cx, y - cy))
            }
        }
        innerDiameter = innerRadius / halfExtent
    }

    fun outline(sidePx: Int): Path {
        val scale = sidePx / (2 * halfExtent)
        return polygon.toPath().apply {
            transform(
                Matrix().apply {
                    setTranslate(-cx, -cy)
                    postScale(scale, scale)
                    postTranslate(sidePx / 2f, sidePx / 2f)
                },
            )
        }
    }

    fun draw(sidePx: Int): Bitmap = createBitmap(sidePx, sidePx, Bitmap.Config.ALPHA_8).also {
        Canvas(it).drawPath(outline(sidePx), Paint(Paint.ANTI_ALIAS_FLAG))
    }

    private fun bezier(t: Float, p0: Float, p1: Float, p2: Float, p3: Float): Float {
        val u = 1 - t
        return u * u * u * p0 + 3 * u * u * t * p1 + 3 * u * t * t * p2 + t * t * t * p3
    }

    private companion object {
        const val SAMPLES = 12
    }
}
