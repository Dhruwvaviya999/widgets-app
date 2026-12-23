package com.example.widgets_app.widget

import android.content.Context
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.view.View
import android.widget.RemoteViews
import com.example.widgets_app.R
import kotlin.math.min

/** Same as the padding of widget_battery_rows. */
private const val PADDING = 8f
private const val GAP = 6f
private const val MIN_ROW_HEIGHT = 40f

/** One pill per battery, filled up to its level. Devices that don't fit are left out. */
internal fun RemoteViews.bindBattery(
    context: Context,
    content: WidgetContent.Battery,
    colors: PaletteColors,
    size: SizeF,
) {
    val height = size.height - 2 * PADDING
    val maxRows = ((height + GAP) / (MIN_ROW_HEIGHT + GAP)).toInt().coerceAtLeast(1)
    val batteries = readBatteries(context, content.showBluetooth).take(maxRows)
    val rowHeight = (height - GAP * (batteries.size - 1)) / batteries.size.coerceAtLeast(1)
    val textSize = min(0.36f * rowHeight, size.width / 15f).coerceIn(10f, 22f)
    val iconSize = 1.35f * textSize

    removeAllViews(R.id.widget_battery_rows)
    batteries.forEachIndexed { index, battery ->
        val row = RemoteViews(context.packageName, R.layout.widget_battery_row)
        val root = R.id.widget_battery_row
        row.setViewLayoutHeight(root, rowHeight, COMPLEX_UNIT_DIP)
        row.setViewLayoutMargin(
            root, RemoteViews.MARGIN_TOP, if (index == 0) 0f else GAP, COMPLEX_UNIT_DIP,
        )
        row.setViewOutlinePreferredRadius(root, rowHeight / 2, COMPLEX_UNIT_DIP)

        val bar = R.id.widget_battery_bar
        row.setProgressBar(bar, 100, battery.percent, false)
        row.setColorStateList(bar, "setProgressBackgroundTintList", colors.contentVariant)
        row.setColorStateList(
            bar, "setProgressTintList", if (battery.isLow) colors.accent else colors.contentVariant,
        )

        for (icon in listOf(R.id.widget_battery_icon, R.id.widget_battery_charging)) {
            row.setViewLayoutWidth(icon, iconSize, COMPLEX_UNIT_DIP)
            row.setViewLayoutHeight(icon, iconSize, COMPLEX_UNIT_DIP)
            row.setColorStateList(icon, "setImageTintList", colors.content)
        }
        row.setImageViewResource(R.id.widget_battery_icon, battery.icon)
        row.setViewLayoutMargin(
            R.id.widget_battery_icon, RemoteViews.MARGIN_START, 0.3f * rowHeight, COMPLEX_UNIT_DIP,
        )
        row.setViewVisibility(
            R.id.widget_battery_charging, if (battery.isCharging) View.VISIBLE else View.GONE,
        )

        val percent = context.getString(R.string.battery_percent, battery.percent)
        row.setText(R.id.widget_battery_name, battery.name, textSize, colors.content)
        row.setInt(
            R.id.widget_battery_name, "setMaxLines", if (rowHeight >= 2.6f * textSize) 2 else 1,
        )
        row.setText(R.id.widget_battery_percent, percent, textSize, colors.content)
        row.setViewLayoutMargin(
            R.id.widget_battery_percent, RemoteViews.MARGIN_END, 0.35f * rowHeight, COMPLEX_UNIT_DIP,
        )
        addView(R.id.widget_battery_rows, row)
    }
}
