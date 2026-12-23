package com.example.widgets_app.widget

import android.content.Context
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import com.example.widgets_app.R
import kotlin.math.min

private const val FULL = 100

/** A ring in the shape of the widget. Returns the diameter in dp of the space inside of it. */
internal fun RemoteViews.bindRing(
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
    percent: Int,
    @ColorRes color: Int = colors.highlight,
): Float {
    val shape = config.shape.takeIf { it != WidgetShape.ROUNDED_RECTANGLE } ?: WidgetShape.CIRCLE
    setImageViewBitmap(R.id.widget_ring_track, Masks.ringTrack(shape))
    setColorStateList(R.id.widget_ring_track, "setImageTintList", colors.contentVariant)
    setImageViewBitmap(R.id.widget_ring_level, Masks.ringLevel(shape, percent))
    setColorStateList(R.id.widget_ring_level, "setImageTintList", color)
    return Masks.RING_HOLE * shape.innerDiameter * min(size.width, size.height)
}

/** A ring around the level of the phone. */
internal fun RemoteViews.bindBatteryRing(
    context: Context,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
) {
    val battery = readBatteries(context, includeBluetooth = false).firstOrNull()
    val percent = battery?.percent ?: 0
    val hole = bindRing(
        config, colors, size, percent, if (battery?.isLow == true) colors.accent else colors.highlight,
    )
    val text = battery?.let { context.getString(R.string.battery_percent, it.percent) } ?: "–"
    setText(
        R.id.widget_ring_text, text, 0.86f * hole / textWidthEm("100%"), colors.content,
    )
    show(R.id.widget_ring_charging, battery?.isCharging == true)
    setViewLayoutWidth(R.id.widget_ring_charging, 0.26f * hole, COMPLEX_UNIT_DIP)
    setViewLayoutHeight(R.id.widget_ring_charging, 0.26f * hole, COMPLEX_UNIT_DIP)
    setColorStateList(R.id.widget_ring_charging, "setImageTintList", colors.highlight)
}

/** The level as a text and as a shape that is filled that far. */
internal fun RemoteViews.bindBatteryLevel(
    context: Context,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
) {
    val battery = readBatteries(context, includeBluetooth = false).firstOrNull()
    val percent = battery?.percent ?: 0
    val padding = maxOf(0.4f * cornerRadius(config, size), 0.07f * min(size.width, size.height))
    val isWide = size.width >= 1.5f * size.height

    val big = min(0.2f * min(size.width, 1.5f * size.height), 0.36f * size.height).coerceAtMost(44f)
    val small = (0.48f * big).coerceIn(9f, 18f)
    setPadding(context, R.id.widget_level_texts, padding, padding, padding, padding)
    setText(
        R.id.widget_level_value,
        battery?.let { context.getString(R.string.battery_percent, percent) } ?: "–",
        big,
        colors.content,
    )
    val isLow = battery?.isLow == true
    val side = if (isWide) {
        min(size.height - 1.2f * padding, 0.42f * size.width)
    } else {
        min(size.width - 1.2f * padding, size.height - 1.7f * padding - 1.25f * (big + small))
    }.coerceAtLeast(0f)
    val label = when {
        battery == null -> R.string.level_none
        battery.isCharging -> R.string.battery_charging
        percent == FULL -> R.string.battery_full
        else -> R.string.battery_in_use
    }
    val labelText = context.getString(label)
    val labelWidth = size.width - 2 * padding - if (isWide) side else 0f
    val labelSize = min(small, labelWidth / textWidthEm(labelText))
    setText(R.id.widget_level_label, labelText, labelSize, colors.contentVariant)
    show(R.id.widget_level_label, labelSize >= 8f)

    val fill = R.id.widget_level_fill
    setImageViewBitmap(fill, Masks.filled(WidgetShape.COOKIE_9, percent))
    setColorStateList(
        fill, "setImageTintList", if (isLow) colors.accent else colors.highlight,
    )
    for (id in listOf(fill, R.id.widget_level_shape)) {
        setViewLayoutWidth(id, side, COMPLEX_UNIT_DIP)
        setViewLayoutHeight(id, side, COMPLEX_UNIT_DIP)
    }
    for (margin in listOf(RemoteViews.MARGIN_BOTTOM, RemoteViews.MARGIN_END)) {
        setViewLayoutMargin(R.id.widget_level_shape, margin, 0.6f * padding, COMPLEX_UNIT_DIP)
    }
    val bolt = R.id.widget_level_charging
    // The part of the shape behind it is only filled above this level.
    show(bolt, battery?.isCharging == true)
    // It is in the middle, so its color depends on whether the shape is filled that far.
    setColorStateList(
        bolt, "setImageTintList", if (percent >= 60) colors.container else colors.content,
    )
    setViewLayoutWidth(bolt, 0.34f * side, COMPLEX_UNIT_DIP)
    setViewLayoutHeight(bolt, 0.34f * side, COMPLEX_UNIT_DIP)
}
