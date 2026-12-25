package com.example.widgets_app.widget

import android.content.Context
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.widgets_app.R
import kotlin.math.min

/**
 * The name of the connected earphones, the two of them drawn as stems with a round head behind each,
 * and how full they are. The places are those of the widget of Google for its own earbuds.
 */
internal fun RemoteViews.bindEarbuds(
    context: Context,
    content: WidgetContent.Earbuds,
    colors: PaletteColors,
    size: SizeF,
) = Stage(context, this, size).run {
    val buds = if (content.isSample) Earbuds(context.getString(R.string.widget_earbuds), 75)
    else Earbuds.read(context)
    val name = buds?.name ?: context.getString(R.string.widget_earbuds)
    val isWide = width >= 1.5f * height
    val alpha = if (buds == null) 0x70 else 0xFF

    // The buds are placed on a square of side k; on a wide widget that square is in the middle.
    val k = if (isWide) 1.25f * height else min(width, height)
    val ox = if (isWide) 0.5f * width - 0.5f * k else 0f
    val oy = if (isWide) -0.126f * height else 0f
    fun at(x: Float, y: Float, w: Float, h: Float) = Box(ox + x * k, oy + y * k, w * k, h * k)
    // One high on the right and one low on the left, as they lie in their case. The pictures are traced from
    // the widget of Google and so are the places: everything keeps the same distance of 0.127 from the edges.
    icon(at(0.873f - BUD_WIDTH, 0.129f, BUD_WIDTH, BUD_HEIGHT), R.drawable.earbud_right, colors.accent, alpha)
    icon(at(0.1265f, 0.873f - BUD_HEIGHT, BUD_WIDTH, BUD_HEIGHT), R.drawable.earbud_left, colors.accent, alpha)

    val padding = 0.127f * min(width, height)
    if (isWide) {
        text(
            Box(padding, 0.15f * height, ox + 0.1265f * k - 1.5f * padding, 0.7f * height), name, 0.17f * height,
            colors.contentVariant, isCentered = false, lines = 2,
        )
    } else {
        // The top of its capitals is as far from the edge as the buds are.
        text(
            at(0.126f, 0.109f, 0.45f, 0.27f), name, 0.0835f * k, colors.contentVariant, lines = 2,
            layout = R.layout.widget_part_text_top,
        )
    }
    val levelX = ox + 0.873f * k + 0.5f * padding
    val level = if (isWide) Box(levelX, 0.25f * height, width - levelX - padding, 0.5f * height)
    else at(0.34f, 0.68f, 0.552f, 0.243f)
    val levelLayout = if (isWide) R.layout.widget_part_text else R.layout.widget_part_text_end
    when {
        buds?.percent != null -> text(
            level, context.getString(R.string.battery_percent, buds.percent), if (isWide) 0.36f * height else 0.168f * k,
            if (buds.percent <= 20) colors.highlight else colors.accent, layout = levelLayout,
        )
        else -> text(
            level, context.getString(if (buds == null) R.string.earbuds_none else R.string.earbuds_connected),
            if (isWide) 0.16f * height else 0.08f * k, colors.contentVariant, lines = 2, layout = levelLayout,
        )
    }
}

/** The size of a bud on a card of side 1: a little larger than in the widget of Google. */
private const val BUD_HEIGHT = 0.455f
private const val BUD_WIDTH = BUD_HEIGHT * 228f / 395f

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
                val color = when {
                    isLow -> colors.content
                    index % 2 == 1 -> colors.accent
                    else -> colors.highlight
                }
                mask(ring, Masks.gauge(gauge.percent), color)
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
