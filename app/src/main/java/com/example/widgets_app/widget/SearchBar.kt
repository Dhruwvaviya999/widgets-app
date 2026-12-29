package com.example.widgets_app.widget

import android.content.Context
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.widgets_app.R
import com.example.widgets_app.ui.AppTarget
import kotlin.math.min

/** What the taps of the search bar open, in the order of the taps. */
internal val SEARCH_TARGETS =
    listOf(AppTarget.SEARCH, AppTarget.GEMINI, AppTarget.INCOGNITO, AppTarget.LENS)

private class SearchButton(
    @get:StringRes val label: Int,
    @get:DrawableRes val icon: Int,
    @get:ColorRes val color: Int,
    val alpha: Int,
    @get:ColorRes val iconColor: Int,
)

/** Only a narrow widget has a row of its own for the buttons. */
private fun isStacked(size: SizeF) = size.width < 260f && size.height > 0.45f * size.width

/** The bar stays slim, however high the cells of the launcher are. */
internal fun searchBarSize(size: SizeF): SizeF {
    val highest = if (isStacked(size)) 0.6f * size.width else (0.19f * size.width).coerceAtLeast(48f)
    return SizeF(size.width, min(size.height, highest))
}

/** A field that opens the search, and round buttons for Gemini, a private tab and Google Lens. */
internal fun RemoteViews.bindSearchBar(context: Context, colors: PaletteColors, size: SizeF) =
    Stage(context, this, size).run {
        val buttons = listOf(
            SearchButton(
                R.string.search_gemini, R.drawable.ic_spark, colors.highlight, TINTED, colors.content,
            ),
            SearchButton(
                R.string.search_incognito, R.drawable.ic_incognito, colors.accent, TINTED, colors.content,
            ),
            SearchButton(
                R.string.search_lens, R.drawable.ic_lens, R.color.widget_lens, 0xFF, R.color.widget_on_lens,
            ),
        )
        val isStacked = isStacked(size)
        val margin = if (isStacked) 0.1f * min(width, height) else 0.16f * height
        val inside = width - 2 * margin
        val side: Float
        val gap: Float
        val field: Box
        val rowY: Float
        if (isStacked) {
            val vertical = 0.6f * margin
            side = min((height - 2 * margin - vertical) / 2, (inside - 2 * vertical) / 3)
            gap = (inside - 3 * side) / 2
            val top = (height - 2 * side - vertical) / 2
            field = Box(margin, top, inside, side)
            rowY = top + 1.5f * side + vertical
        } else {
            side = min(0.58f * height, inside / (3 + 3 * GAP + SHORTEST_FIELD))
            gap = GAP * side
            field = Box(margin, (height - side) / 2, inside - 3 * (side + gap), side)
            rowY = height / 2
        }

        val label = context.getString(R.string.button_search)
        fill(field, side / 2, colors.contentVariant, PALE)
        text(Box(field.x + 0.2f * side, field.y, field.width - 0.4f * side, side), label, 0.38f * side, colors.content)
        tap(if (isStacked) field else Box(0f, 0f, field.x + field.width + gap / 2, height), label)

        buttons.forEachIndexed { index, button ->
            val x = width - margin - side / 2 - (buttons.lastIndex - index) * (side + gap)
            shape(Box.square(x, rowY, side), WidgetShape.CIRCLE, button.color, button.alpha)
            icon(Box.square(x, rowY, 0.46f * side), button.icon, button.iconColor)
            // Next to each other there is nothing above and below them, so all of it can be tapped.
            val area = if (isStacked) Box.square(x, rowY, side)
            else Box(x - (side + gap) / 2, 0f, side + gap, height)
            tap(area, context.getString(button.label))
        }
    }

/** The space between two buttons, compared with their size. */
private const val GAP = 0.3f
/** The width of the search field, compared with its height. */
private const val SHORTEST_FIELD = 1.9f
/** For colors that are only a tint of the background. */
private const val TINTED = 0x73
