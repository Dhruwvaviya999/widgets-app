package com.example.widgets_app.widget

import android.content.Context
import android.graphics.Bitmap
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.LayoutRes
import com.example.widgets_app.R
import kotlin.math.min

/** What can be tapped apart from the widget itself, in layout/widget_stage. */
internal val TAPS = listOf(R.id.widget_tap1, R.id.widget_tap2, R.id.widget_tap3, R.id.widget_tap4)

/** For the pale background of something inside of a widget. */
internal const val PALE = 0x2E

/**
 * A font of the phone for the digits of a clock: launchers don't load the fonts of an app. [widthFactor]
 * says how wide its digits are compared with the default font.
 */
internal enum class ClockFont(
    @get:LayoutRes val layout: Int,
    @get:LayoutRes val startLayout: Int = layout,
    val widthFactor: Float = 1f,
) {
    DEFAULT(R.layout.widget_part_clock, R.layout.widget_part_clock_start),
    THIN(R.layout.widget_part_clock_thin, widthFactor = 0.95f),
    BLACK(R.layout.widget_part_clock_black, widthFactor = 1.15f),
    SERIF(R.layout.widget_part_clock_serif, widthFactor = 1.1f),
    SCRIPT(R.layout.widget_part_clock_script, widthFactor = 1.05f),
}

/** A rectangle in dp. */
internal class Box(val x: Float, val y: Float, val width: Float, val height: Float) {
    val centerX get() = x + width / 2
    val centerY get() = y + height / 2

    companion object {
        fun square(centerX: Float, centerY: Float, side: Float) =
            Box(centerX - side / 2, centerY - side / 2, side, side)
    }
}

/** Puts a widget with the layout widget_stage together from parts at fixed places. */
internal class Stage(
    private val context: Context,
    private val views: RemoteViews,
    size: SizeF,
) {
    val width = size.width
    val height = size.height
    private var taps = 0

    init {
        views.removeAllViews(R.id.widget_stage)
        TAPS.forEach { views.show(it, false) }
    }

    /**
     * The launcher makes the parts again with every update of the widget. One with a [stableId] stays the
     * same view instead, so that it can move from one state to the next.
     */
    fun add(
        @LayoutRes layout: Int,
        box: Box,
        id: Int = R.id.widget_part,
        stableId: Int? = null,
        bind: RemoteViews.() -> Unit,
    ) {
        // Nothing can be drawn there, and a negative size has another meaning.
        if (box.width < 1f || box.height < 1f) return
        val part = RemoteViews(context.packageName, layout)
        part.place(id, box)
        part.bind()
        if (stableId == null) views.addView(R.id.widget_stage, part)
        else views.addStableView(R.id.widget_stage, part, stableId)
    }

    private fun RemoteViews.place(id: Int, box: Box) {
        setViewLayoutWidth(id, box.width, COMPLEX_UNIT_DIP)
        setViewLayoutHeight(id, box.height, COMPLEX_UNIT_DIP)
        setViewLayoutMargin(id, RemoteViews.MARGIN_LEFT, box.x, COMPLEX_UNIT_DIP)
        setViewLayoutMargin(id, RemoteViews.MARGIN_TOP, box.y, COMPLEX_UNIT_DIP)
    }

    fun mask(box: Box, bitmap: Bitmap?, @ColorRes color: Int, alpha: Int = 0xFF) =
        add(R.layout.widget_part_image, box) {
            setImageViewBitmap(R.id.widget_part, bitmap)
            setColorStateList(R.id.widget_part, "setImageTintList", color)
            setInt(R.id.widget_part, "setImageAlpha", alpha)
        }

    /** A picture that keeps its own colors. */
    fun mask(box: Box, picture: Bitmap) = add(R.layout.widget_part_image, box) {
        setImageViewBitmap(R.id.widget_part, picture)
    }

    fun picture(box: Box, @DrawableRes picture: Int) = add(R.layout.widget_part_image, box) {
        setImageViewResource(R.id.widget_part, picture)
    }

    fun shape(box: Box, shape: WidgetShape, @ColorRes color: Int, alpha: Int = 0xFF) =
        mask(box, shape.bitmap(BADGE_PX), color, alpha)

    /** An ellipse that fills the box. */
    fun oval(box: Box, @ColorRes color: Int, alpha: Int = 0xFF) = add(R.layout.widget_part_image_fill, box) {
        setImageViewBitmap(R.id.widget_part, WidgetShape.CIRCLE.bitmap(BADGE_PX))
        setColorStateList(R.id.widget_part, "setImageTintList", color)
        setInt(R.id.widget_part, "setImageAlpha", alpha)
    }

    fun icon(box: Box, @DrawableRes icon: Int, @ColorRes color: Int, alpha: Int = 0xFF) =
        add(R.layout.widget_part_image, box) {
            setImageViewResource(R.id.widget_part, icon)
            setColorStateList(R.id.widget_part, "setImageTintList", color)
            setInt(R.id.widget_part, "setImageAlpha", alpha)
        }

    /** A rectangle with round corners. Its [drawable] can be see-through in some places. */
    fun fill(
        box: Box,
        radius: Float,
        @ColorRes color: Int,
        alpha: Int = 0xFF,
        @DrawableRes drawable: Int = R.drawable.widget_solid,
    ) =
        add(R.layout.widget_part_photo, box) {
            setImageViewResource(R.id.widget_part, drawable)
            setViewOutlinePreferredRadius(
                R.id.widget_part, min(radius, min(box.width, box.height) / 2), COMPLEX_UNIT_DIP,
            )
            setColorStateList(R.id.widget_part, "setImageTintList", color)
            setInt(R.id.widget_part, "setImageAlpha", alpha)
        }

    fun photo(box: Box, photo: Bitmap, radius: Float = 0f) = add(R.layout.widget_part_photo, box) {
        setImageViewBitmap(R.id.widget_part, photo)
        setViewOutlinePreferredRadius(
            R.id.widget_part, min(radius, min(box.width, box.height) / 2), COMPLEX_UNIT_DIP,
        )
    }

    /** As large as fits, up to [maxSize]. It ends with dots if [minSize] is still too large. Returns the size. */
    fun text(
        box: Box,
        text: String,
        maxSize: Float,
        @ColorRes color: Int,
        isCentered: Boolean = true,
        lines: Int = 1,
        @LayoutRes layout: Int = if (isCentered) R.layout.widget_part_text else R.layout.widget_part_text_start,
        /** What a screen reader says instead of the text. */
        label: String? = null,
        minSize: Float = MIN_TEXT,
    ): Float {
        val most = min(maxSize, box.height / (LINE * lines))
        val size = generateSequence(most) { 0.93f * it }.takeWhile { it >= minSize }
            .firstOrNull { linesNeeded(text, box.width / it) <= lines } ?: min(most, minSize)
        add(layout, box) {
            setText(R.id.widget_part, text, size, color)
            setInt(R.id.widget_part, "setMaxLines", lines)
            if (label != null) setContentDescription(R.id.widget_part, label)
        }
        return size
    }

    /** The current time or date, which the launcher keeps current. [widest] is the longest text. */
    fun clock(
        box: Box,
        format12: String,
        format24: String = format12,
        widest: String,
        maxSize: Float,
        @ColorRes color: Int,
        isCentered: Boolean = true,
        font: ClockFont = ClockFont.DEFAULT,
        alpha: Float = 1f,
    ) = clock(box, format12, format24, textWidthEm(widest), maxSize, color, isCentered, font, alpha)

    fun clock(
        box: Box,
        format12: String,
        format24: String,
        widthEm: Float,
        maxSize: Float,
        @ColorRes color: Int,
        isCentered: Boolean = true,
        font: ClockFont = ClockFont.DEFAULT,
        alpha: Float = 1f,
    ) {
        val layout = if (isCentered) font.layout else font.startLayout
        val size = minOf(maxSize, box.height / LINE, box.width / (widthEm * font.widthFactor))
        add(layout, box) {
            setTextViewTextSize(R.id.widget_part, COMPLEX_UNIT_DIP, size)
            setColor(R.id.widget_part, "setTextColor", color)
            setCharSequence(R.id.widget_part, "setFormat12Hour", format12)
            setCharSequence(R.id.widget_part, "setFormat24Hour", format24)
            setFloat(R.id.widget_part, "setAlpha", alpha)
        }
    }

    /** Hours or minutes in the format of [hourFormat]. */
    fun hours(
        box: Box,
        hourFormat: HourFormat,
        maxSize: Float,
        @ColorRes color: Int,
        font: ClockFont = ClockFont.DEFAULT,
        alpha: Float = 1f,
    ) = clock(
        box,
        if (hourFormat == HourFormat.H24) "HH" else "hh",
        if (hourFormat == HourFormat.H12) "hh" else "HH",
        "00", maxSize, color, font = font, alpha = alpha,
    )

    fun minutes(
        box: Box, maxSize: Float, @ColorRes color: Int, font: ClockFont = ClockFont.DEFAULT, alpha: Float = 1f,
    ) = clock(box, "mm", "mm", "00", maxSize, color, font = font, alpha = alpha)

    /** The next place that can be tapped. The updater decides what happens then, see [TAPS]. */
    fun tap(box: Box, label: String) {
        val id = TAPS[taps++]
        views.show(id, true)
        views.place(id, box)
        views.setContentDescription(id, label)
    }

    private companion object {
        /** The height of a line, compared with the size of its text. */
        const val LINE = 1.2f
        const val MIN_TEXT = 9f
    }
}
