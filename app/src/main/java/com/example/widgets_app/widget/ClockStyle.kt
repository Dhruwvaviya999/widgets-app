package com.example.widgets_app.widget

import androidx.annotation.StringRes
import com.example.widgets_app.R

/** How a clock shows the time. The first ones have hands, the others digits. */
enum class ClockStyle(@get:StringRes val label: Int, val isAnalog: Boolean) {
    /** Two hands, and dots for the hours if wanted. */
    HANDS(R.string.clock_style_hands, true),

    /** The hands between 12, 3, 6 and 9. */
    NUMERALS(R.string.clock_style_numerals, true),

    /** Short thick hands, the weekday above them and one dot below. */
    MINIMAL(R.string.clock_style_minimal, true),

    /** Dark hands, a short thick and a long thin one, in front of large pale digits and dots. */
    FADED(R.string.clock_style_faded, true),

    /** The digits on a disc, with the hands coming out from behind it. */
    CENTER(R.string.clock_style_center, true),

    /** The hours above the minutes. */
    STACK(R.string.clock_style_stack, false),

    /** The hours on a cookie and the minutes on a square. */
    TILES(R.string.clock_style_tiles, false),

    /** Thin digits, with AM or PM on a pill. */
    TALL(R.string.clock_style_tall, false),

    /** One heavy line, with the date above it. */
    BOLD(R.string.clock_style_bold, false),

    /** Italic serif digits. */
    SERIF(R.string.clock_style_serif, false),

    /** Handwriting. */
    SCRIPT(R.string.clock_style_script, false);

    companion object {
        val analog = entries.filter { it.isAnalog }
        val digital = entries.filter { !it.isAnalog }
    }
}
