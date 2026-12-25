package com.example.widgets_app.widget

import android.content.Context
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.widgets_app.R
import kotlin.math.min

/** The name of the connected earphones and how full they are. */
internal fun RemoteViews.bindEarbuds(
    context: Context,
    content: WidgetContent.Earbuds,
    colors: PaletteColors,
    size: SizeF,
) = Stage(context, this, size).run {
    val buds = if (content.isSample) Earbuds(context.getString(R.string.widget_earbuds), 75)
    else Earbuds.read(context)
    val side = min(width, height)
    val padding = 0.1f * side
    val name = buds?.name ?: context.getString(R.string.widget_earbuds)
    val isWide = width >= 1.5f * height

    val picture = if (isWide) 0.72f * height else 0.42f * side
    val pictureX = if (isWide) width - padding - 1.05f * picture else padding
    val pictureY = if (isWide) (height - picture) / 2 else height - padding - picture
    val alpha = if (buds == null) 0x60 else 0xFF
    val half = 0.62f * picture
    // Each of them in front of a pale spot, one a little lower than the other.
    for ((index, icon) in listOf(R.drawable.ic_bud_left, R.drawable.ic_bud_right).withIndex()) {
        val x = pictureX + index * 0.43f * picture
        val y = pictureY + index * 0.16f * picture
        shape(
            Box(x, y + 0.1f * picture, half, half), WidgetShape.CIRCLE, colors.highlight,
            if (buds == null) PALE / 2 else 0x48,
        )
        icon(Box(x, y, half, 0.84f * picture), icon, colors.highlight, alpha)
    }

    val textWidth = if (isWide) pictureX - 2 * padding else width - 2 * padding
    text(
        Box(padding, 0.8f * padding, textWidth, 0.32f * height), name, min(0.125f * side, 26f), colors.content,
        isCentered = false, lines = 2,
    )
    val level = if (isWide) Box(padding, 0.5f * height, textWidth, 0.38f * height)
    else Box(pictureX + 1.12f * picture, height - 3.2f * padding, width - pictureX - 1.12f * picture - 0.7f * padding, 2.6f * padding)
    when {
        buds?.percent != null -> text(
            level, context.getString(R.string.battery_percent, buds.percent), 0.21f * side,
            if (buds.percent <= 20) colors.accent else colors.highlight, isCentered = !isWide,
        )
        else -> text(
            level, context.getString(if (buds == null) R.string.earbuds_none else R.string.earbuds_connected),
            0.1f * side, colors.contentVariant, isCentered = !isWide, lines = 2,
        )
    }
}

/** Buttons for silent, vibrate and ring. The current one stands out. */
internal fun RemoteViews.bindSoundModes(context: Context, colors: PaletteColors, size: SizeF) =
    Stage(context, this, size).run {
        val current = SoundMode.read(context)
        val padding = 0.09f * min(width, height)
        val gap = 0.8f * padding
        val inside = Box(padding, padding, width - 2 * padding, height - 2 * padding)
        val boxes = if (width >= 1.6f * height) {
            val each = (inside.width - 2 * gap) / 3
            List(3) { Box(inside.x + it * (each + gap), inside.y, each, inside.height) }
        } else {
            val column = (inside.width - gap) / 2
            val half = (inside.height - gap) / 2
            val right = inside.x + column + gap
            listOf(
                Box(inside.x, inside.y, column, inside.height),
                Box(right, inside.y, column, half),
                Box(right, inside.y + half + gap, column, half),
            )
        }
        for ((mode, box) in SoundMode.entries.zip(boxes)) {
            val isCurrent = mode == current
            val short = min(box.width, box.height)
            val radius = if (isCurrent) 0.5f * short else 0.3f * short
            fill(box, radius, if (isCurrent) colors.highlight else colors.contentVariant, if (isCurrent) 0xFF else PALE)
            icon(
                Box.square(box.centerX, box.centerY, min(0.46f * short, 44f)), mode.icon,
                if (isCurrent) colors.container else colors.content,
            )
            tap(box, context.getString(mode.label))
        }
    }

/** A switch with three positions. */
internal fun RemoteViews.bindSoundSwitch(context: Context, colors: PaletteColors, size: SizeF) =
    Stage(context, this, size).run {
        val current = SoundMode.read(context)
        val isTall = height > width
        val long = maxOf(width, height)
        val short = min(width, height)
        val knob = min(0.8f * short, 0.3f * long)
        val margin = 0.1f * short
        for (mode in SoundMode.entries) {
            val along = margin + knob / 2 + mode.ordinal * (long - 2 * margin - knob) / 2
            val x = if (isTall) short / 2 else along
            val y = if (isTall) along else short / 2
            if (mode == current) {
                shape(Box.square(x, y, knob), WidgetShape.COOKIE_12, colors.highlight)
                icon(Box.square(x, y, 0.5f * knob), mode.icon, colors.container)
            } else {
                icon(Box.square(x, y, 0.36f * knob), mode.icon, colors.contentVariant)
            }
            val third = long / 3
            tap(
                if (isTall) Box(0f, mode.ordinal * third, short, third)
                else Box(mode.ordinal * third, 0f, third, short),
                context.getString(mode.label),
            )
        }
    }

/** Louder and quieter, and the current volume between them. */
internal fun RemoteViews.bindVolume(context: Context, colors: PaletteColors, size: SizeF) =
    Stage(context, this, size).run {
        val isTall = height >= width
        val long = maxOf(width, height)
        val short = min(width, height)
        val button = min(0.8f * short, 0.34f * long)
        val margin = 0.1f * short + button / 2
        val quieter = if (isTall) Box.square(width / 2, height - margin, button)
        else Box.square(margin, height / 2, button)
        val louder = if (isTall) Box.square(width / 2, margin, button)
        else Box.square(width - margin, height / 2, button)
        shape(louder, WidgetShape.COOKIE_9, colors.highlight)
        icon(Box.square(louder.centerX, louder.centerY, 0.5f * button), R.drawable.ic_add, colors.container)
        tap(louder, context.getString(R.string.volume_louder))
        shape(quieter, WidgetShape.COOKIE_9, colors.contentVariant, PALE)
        icon(Box.square(quieter.centerX, quieter.centerY, 0.5f * button), R.drawable.ic_remove, colors.content)
        tap(quieter, context.getString(R.string.volume_quieter))

        val space = 0.94f * (long - 2 * (margin + button / 2))
        val label = if (isTall) Box(0.06f * width, (height - space) / 2, 0.88f * width, space)
        else Box((width - space) / 2, 0f, space, height)
        text(label, context.getString(R.string.battery_percent, Volume.percent(context)), 0.3f * short, colors.content)
    }

private class Gauge(@get:DrawableRes val icon: Int, @get:StringRes val label: Int, val percent: Int?)

/** How full the batteries, the storage and the memory are. */
internal fun RemoteViews.bindGauges(context: Context, colors: PaletteColors, size: SizeF) =
    Stage(context, this, size).run {
        val storage = readStorage()
        val memory = readMemory(context)
        fun percent(part: Pair<Long, Long>) = (100 * part.first / part.second.coerceAtLeast(1)).toInt().coerceIn(0, 100)
        val gauges = listOf(
            Gauge(
                R.drawable.ic_phone, R.string.battery_phone,
                readBatteries(context, includeBluetooth = false).firstOrNull()?.percent,
            ),
            Gauge(R.drawable.ic_headphones, R.string.widget_earbuds, Earbuds.read(context)?.percent),
            Gauge(R.drawable.ic_storage, R.string.device_storage, percent(storage)),
            Gauge(R.drawable.ic_memory, R.string.device_memory, percent(memory)),
        )
        val columns = if (width >= 1.6f * height) 4 else 2
        val rows = 4 / columns
        val padding = 0.06f * min(width, height)
        val cellWidth = (width - 2 * padding) / columns
        val cellHeight = (height - 2 * padding) / rows
        val hasLabel = cellHeight >= 84f
        gauges.forEachIndexed { index, gauge ->
            val x = padding + (index % columns) * cellWidth
            val y = padding + (index / columns) * cellHeight
            val side = min(0.82f * cellWidth, cellHeight * if (hasLabel) 0.66f else 0.84f)
            val used = side + if (hasLabel) 0.24f * cellHeight else 0f
            val ring = Box(x + (cellWidth - side) / 2, y + (cellHeight - used) / 2, side, side)
            val isLow = index < 2 && gauge.percent != null && gauge.percent <= 20
            mask(ring, Masks.gauge(100), colors.contentVariant, 0x40)
            if (gauge.percent != null) {
                mask(ring, Masks.gauge(gauge.percent), if (isLow) colors.accent else colors.highlight)
            }
            icon(
                Box.square(ring.centerX, ring.centerY - 0.08f * side, 0.34f * side), gauge.icon, colors.content,
                if (gauge.percent == null) 0x70 else 0xFF,
            )
            text(
                Box(ring.x + 0.14f * side, ring.y + 0.7f * side, 0.72f * side, 0.28f * side),
                gauge.percent?.let { context.getString(R.string.battery_percent, it) } ?: "–",
                0.2f * side, colors.content,
            )
            if (hasLabel) {
                text(
                    Box(x, ring.y + side, cellWidth, 0.24f * cellHeight), context.getString(gauge.label),
                    min(0.13f * cellHeight, 0.2f * side), colors.contentVariant,
                )
            }
        }
    }

/** Where the dots of a die are, for each number. */
private val DOTS = listOf(
    listOf(1 to 1),
    listOf(0 to 0, 2 to 2),
    listOf(0 to 0, 1 to 1, 2 to 2),
    listOf(0 to 0, 2 to 0, 0 to 2, 2 to 2),
    listOf(0 to 0, 2 to 0, 1 to 1, 0 to 2, 2 to 2),
    listOf(0 to 0, 0 to 1, 0 to 2, 2 to 0, 2 to 1, 2 to 2),
)

internal fun RemoteViews.bindDice(
    context: Context,
    content: WidgetContent.Dice,
    colors: PaletteColors,
    size: SizeF,
    area: ContentArea,
) = Stage(context, this, size).run {
    val side = area.diameter * if (area.isRound) 0.68f else 0.72f
    fill(Box.square(width / 2, height / 2, side), 0.24f * side, colors.highlight)
    for ((column, row) in DOTS[content.value - 1]) {
        val dot = Box.square(
            width / 2 + (column - 1) * 0.27f * side, height / 2 + (row - 1) * 0.27f * side, 0.18f * side,
        )
        shape(dot, WidgetShape.CIRCLE, colors.container)
    }
    this@bindDice.setContentDescription(android.R.id.background, context.getString(R.string.dice_value, content.value))
}
