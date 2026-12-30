package com.example.widgets_app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN
import android.content.Context
import android.os.Build
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.core.content.edit
import com.example.widgets_app.R

/**
 * Gives the widget picker real renders instead of the static previewLayout, on Android 15 and
 * newer. The system limits how often this may be called, so it only happens once per installed
 * version of the app. A widget that was refused is tried again the next time.
 */
@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
fun publishWidgetPreviews(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    val prefs = context.getSharedPreferences("widget_previews", Context.MODE_PRIVATE)
    val installed = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
    val providers = manager.getInstalledProvidersForPackage(context.packageName, null)

    for (kind in WidgetKind.entries) {
        val component = kind.component(context)
        val info = providers.firstOrNull { it.provider == component } ?: continue
        val isCurrent = info.generatedPreviewCategories and WIDGET_CATEGORY_HOME_SCREEN != 0 &&
            prefs.getLong(kind.name, 0) == installed
        if (isCurrent) continue

        val views = renderPreview(context, kind, info.targetCellWidth, info.targetCellHeight)
        if (manager.setWidgetPreview(component, WIDGET_CATEGORY_HOME_SCREEN, views)) {
            prefs.edit { putLong(kind.name, installed) }
        }
    }
}

/**
 * The picker lays a preview out as large as the cells it will take on the home screen, and only then
 * scales it down. A widget that was drawn for another size would have its background there, but not its
 * content. So this has one for each of the common sizes, of which the launcher takes the largest that
 * fits, and what is left over stays empty around it.
 */
internal fun renderPreview(context: Context, kind: WidgetKind, columns: Int, rows: Int): RemoteViews {
    // The picker's own background can have any color, so a see-through widget needs one here.
    val config = kind.previewConfig.run { copy(backgroundOpacity = maxOf(backgroundOpacity, 60)) }
    return RemoteViews(
        previewSizes(columns, rows).associateWith { size ->
            RemoteViews(context.packageName, R.layout.widget_preview_frame).apply {
                val box = R.id.widget_preview_box
                setViewLayoutWidth(box, size.width, COMPLEX_UNIT_DIP)
                setViewLayoutHeight(box, size.height, COMPLEX_UNIT_DIP)
                // The launcher first applies one size and then another one onto the same views.
                removeAllViews(box)
                addView(box, render(context, kind, config, size))
            }
        },
    )
}

/** The sizes in dp of a widget with this many cells, from launchers with small to large cells. */
internal fun previewSizes(columns: Int, rows: Int): List<SizeF> = CELL_WIDTHS.flatMap { width ->
    CELL_HEIGHTS.map { height -> SizeF(columns * width - CELL_GAP, rows * height - CELL_GAP) }
}

/** With the gap to the next cell: five narrow or four wide columns on a phone. */
private val CELL_WIDTHS = listOf(73f, 88f, 103f)
private val CELL_HEIGHTS = listOf(86f, 102f, 118f)
private const val CELL_GAP = 16f
