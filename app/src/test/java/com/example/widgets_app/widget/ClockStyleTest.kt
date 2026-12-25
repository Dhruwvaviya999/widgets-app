package com.example.widgets_app.widget

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.AnalogClock
import android.widget.TextClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every style of the three clock widgets that can change their style. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31, 37])
class ClockStyleTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val kinds = listOf(WidgetKind.ANALOG_CLOCK, WidgetKind.DIGITAL_CLOCK, WidgetKind.CLOCK_CALENDAR)

    @Test
    fun everyStyleShowsTheTimeTheLauncherKeepsRunning() {
        for (kind in kinds) for (style in kind.clockStyles) {
            val content = WidgetContent.Clock(style, HourFormat.H24, showSecondHand = true, showHourMarkers = true)
            for (size in listOf(SizeF(110f, 110f), SizeF(191f, 237f), SizeF(320f, 160f), SizeF(320f, 84f))) {
                val view = render(context, kind, kind.defaultConfig.copy(content = content), size)
                    .apply(context, AppWidgetHostView(context))
                val views = view.all()
                val name = "$kind $style $size"
                if (style.isAnalog) {
                    assertEquals(name, 1, views.count { it is AnalogClock })
                } else {
                    val clocks = views.filterIsInstance<TextClock>().filter { it.format12Hour?.contains("H") == true }
                    assertTrue(name, clocks.isNotEmpty())
                    assertTrue(name, clocks.none { it.format12Hour!!.contains("h") })
                    assertTrue(name, clocks.all { it.format12Hour == it.format24Hour })
                }
            }
        }
    }

    @Test
    fun eachKindOffersItsOwnStyles() {
        assertTrue(WidgetKind.ANALOG_CLOCK.clockStyles.all { it.isAnalog })
        assertTrue(WidgetKind.DIGITAL_CLOCK.clockStyles.none { it.isAnalog })
        assertEquals(ClockStyle.entries, WidgetKind.CLOCK_CALENDAR.clockStyles)
        assertTrue(WidgetKind.DATE.clockStyles.isEmpty())
    }

    private fun View.all(): List<View> =
        listOf(this) + if (this is ViewGroup) (0 until childCount).flatMap { getChildAt(it).all() } else emptyList()
}
