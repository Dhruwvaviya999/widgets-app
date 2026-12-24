package com.example.widgets_app.widget

import android.content.Context
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import kotlin.math.min

internal val DOCK_IDS = listOf(
    R.id.widget_dock_app1, R.id.widget_dock_app2, R.id.widget_dock_app3, R.id.widget_dock_app4,
    R.id.widget_dock_app5, R.id.widget_dock_app6, R.id.widget_dock_app7, R.id.widget_dock_app8,
)

private val SAMPLE_ICONS = listOf(
    R.drawable.ic_call, R.drawable.ic_camera, R.drawable.ic_calendar, R.drawable.ic_gallery,
)

/** How [count] equally large icons fill a space of [width] x [height] dp. */
internal class DockGrid(private val count: Int, width: Float, height: Float) {
    private fun rows(columns: Int) = (count + columns - 1) / columns

    /** An icon with the gap next to it. */
    private fun cell(columns: Int, width: Float, height: Float) =
        min(width / columns, height / rows(columns))

    val columns = (1..count).maxBy { cell(it, width, height) }
    val cell = cell(columns, width, height).coerceAtMost(MAX_CELL)
    val icon = 0.84f * cell

    /** Where the icon starts. The last row is centered if it isn't full. */
    fun position(index: Int): Pair<Float, Float> {
        val row = index / columns
        val inRow = min(columns, count - row * columns)
        return (index % columns + (columns - inRow) / 2f) * cell to row * cell
    }

    private companion object {
        const val MAX_CELL = 104f
    }
}

/** Up to eight apps, as large as they fit. */
internal fun RemoteViews.bindDock(
    context: Context,
    content: WidgetContent.Dock,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
) {
    val count = if (content.isSample) SAMPLE_ICONS.size else content.components.size
    bindMessage(
        context,
        R.drawable.ic_apps,
        if (count == 0) R.string.dock_choose else null,
        size.width,
        size.height,
        colors,
    )
    show(R.id.widget_dock_apps, count > 0)
    val padding = 0.09f * min(size.width, size.height).coerceAtMost(160f)
    // Round corners only cut into the ends of a row, where the icons are round as well.
    val corner = 0.15f * cornerRadius(config, size)
    val grid = DockGrid(
        count.coerceAtLeast(1),
        size.width - 2 * maxOf(padding, corner),
        size.height - 2 * padding,
    )
    DOCK_IDS.forEachIndexed { index, id ->
        show(id, index < count)
        if (index >= count) return@forEachIndexed
        val (start, top) = grid.position(index)
        setViewLayoutWidth(id, grid.icon, COMPLEX_UNIT_DIP)
        setViewLayoutHeight(id, grid.icon, COMPLEX_UNIT_DIP)
        setViewLayoutMargin(id, RemoteViews.MARGIN_START, start, COMPLEX_UNIT_DIP)
        setViewLayoutMargin(id, RemoteViews.MARGIN_TOP, top, COMPLEX_UNIT_DIP)
        if (content.isSample) {
            setImageViewBitmap(id, Masks.badge(context, SAMPLE_ICONS[index]))
            setColorStateList(id, "setImageTintList", colors.highlight)
            return@forEachIndexed
        }
        val app = AppShortcut.load(context, content.components[index])
        if (app == null) setImageViewResource(id, R.drawable.ic_apps)
        else setImageViewBitmap(id, app.badge)
        setContentDescription(id, app?.label ?: context.getString(R.string.app_removed))
        // An icon with its own colors keeps them.
        when {
            app == null -> setColorStateList(id, "setImageTintList", colors.contentVariant)
            app.isThemed -> setColorStateList(id, "setImageTintList", colors.highlight)
            else -> setColorStateList(id, "setImageTintList", null)
        }
    }
}
