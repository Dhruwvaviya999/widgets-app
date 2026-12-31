package com.example.widgets_app.widget

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Parcel
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextClock
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.widgets_app.R
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Runs the real framework view code for the oldest and newest supported Android versions. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31, 37])
class WidgetRenderTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun everyKindShapeAndModeCanBeApplied() {
        for (kind in WidgetKind.entries) {
            // The other kinds can't have another shape: see WidgetConfig.fromJson.
            val shapes = if (kind.hasShapes) WidgetShape.entries else listOf(kind.defaultConfig.shape)
            for (shape in shapes) for (mode in ColorMode.entries) {
                for (config in setOf(kind.defaultConfig, kind.previewConfig)) {
                    for (size in listOf(SizeF(160f, 200f), SizeF(320f, 100f))) {
                        val views = render(context, kind, config.copy(shape = shape, mode = mode), size)
                        // Robolectric is very slow at writing bitmaps to a Parcel, so that is only
                        // done once per kind and size.
                        if (shape == kind.defaultConfig.shape && mode == ColorMode.AUTO) inflate(views)
                        else views.apply(context, AppWidgetHostView(context))
                    }
                }
            }
        }
    }

    /**
     * While an app opens from a widget or closes into it, the launcher draws a copy of the only background
     * that it finds. If that isn't a color, it takes the one of the app instead, often a white box. If it is
     * transparent, the app fades out into nothing on half of its way, which looks too fast.
     */
    @Test
    fun appsCloseIntoTheColorOfTheWidget() {
        for (kind in WidgetKind.entries) {
            val shapes = if (kind.hasShapes) WidgetShape.entries else listOf(kind.defaultConfig.shape)
            for (shape in shapes) for (size in setOf(kind.defaultSize, SizeF(191f, 237f))) {
                val label = "$kind $shape $size"
                val config = kind.defaultConfig.copy(shape = shape)
                val view = render(context, kind, config, size).apply(context, AppWidgetHostView(context))
                layout(view, size)
                val box = view.all().single { it.id == android.R.id.background }
                // Otherwise the launcher rounds the corners of every shape.
                assertTrue(label, box.clipToOutline)
                assertEquals("$label is seen", 0f, box.alpha)
                assertTrue(label, box.width > 0 && box.height > 0)

                fun draw(width: Int, height: Int, draw: (Canvas) -> Unit) =
                    createBitmap(width, height).also { draw(Canvas(it)) }
                val background = box.background
                // It only takes colors and rectangles.
                assertTrue(
                    label,
                    background is ColorDrawable ||
                        (background as GradientDrawable).shape == GradientDrawable.RECTANGLE,
                )
                val copy = draw(box.width, box.height) {
                    background.constantState!!.newDrawable(context.resources).mutate().run {
                        setBounds(0, 0, box.width, box.height)
                        draw(it)
                    }
                }
                val color = copy.getPixel(box.width / 2, box.height / 2)
                val shapeView = view.findViewById<ImageView>(R.id.widget_shape)
                // What the launcher draws has to disappear behind the widget at the end.
                val picture = draw(view.width, view.height) {
                    it.translate(shapeView.left.toFloat(), shapeView.top.toFloat())
                    shapeView.draw(it)
                }
                val inside = view.findViewById<View>(R.id.widget_root)
                assertTrue(label, box.left >= inside.paddingLeft && box.right <= view.width - inside.paddingRight)
                val radius = Outline().also { box.outlineProvider.getOutline(box, it) }.radius
                assertTrue(label, radius <= min(box.width, box.height) / 2f + 1)
                assertEquals(label, shape == WidgetShape.PILL, background is GradientDrawable)
                val isCircle = shape != WidgetShape.ROUNDED_RECTANGLE && background is ColorDrawable
                val points = if (!isCircle) listOf(box.width / 2f to box.height / 2f)
                else (0 until 72).map { step ->
                    val angle = Math.toRadians(5.0 * step)
                    val far = box.width / 2f - 2
                    box.width / 2f + far * cos(angle).toFloat() to box.height / 2f + far * sin(angle).toFloat()
                }
                for ((x, y) in points) {
                    assertEquals(label, color, picture.getPixel(box.left + x.toInt(), box.top + y.toInt()))
                }
                assertEquals(label, config.backgroundOpacity * 255 / 100, Color.alpha(color))
                if (background is GradientDrawable) {
                    // It has corners of its own, and what is left of the widget around it is narrow.
                    val pixels = (0 until box.width).flatMap { x -> (0 until box.height).map { x to it } }
                        .filter { (x, y) -> copy.getPixel(x, y) == color }
                    for ((x, y) in pixels) {
                        // Pixels at the edge of the scaled bitmap can be off by a rounding error.
                        val behind = Color.alpha(picture.getPixel(box.left + x, box.top + y))
                        assertTrue("$label sticks out at $x $y: $behind", behind >= 250)
                    }
                    val all = IntArray(picture.width * picture.height)
                    picture.getPixels(all, 0, picture.width, 0, 0, picture.width, picture.height)
                    val share = pixels.size / all.count { it == color }.toFloat()
                    assertTrue("$label covers only $share", share > 0.9f)
                }
            }
        }
    }

    @Test
    fun everyPaletteHasDifferentDayAndNightColors() {
        val day = nightContext(false)
        val night = nightContext(true)
        for (palette in WidgetPalette.entries) {
            val auto = palette.colors(ColorMode.AUTO).container
            assertEquals(day.getColor(palette.colors(ColorMode.LIGHT).container), day.getColor(auto))
            assertEquals(night.getColor(palette.colors(ColorMode.DARK).container), night.getColor(auto))
            assertNotEquals(palette.name, day.getColor(auto), night.getColor(auto))
        }
    }

    /** WCAG asks for 4.5 for text and 3 for graphics such as the clock hands. */
    @Test
    fun everyPaletteIsReadable() {
        for (palette in WidgetPalette.entries) for (mode in listOf(ColorMode.LIGHT, ColorMode.DARK)) {
            val colors = palette.colors(mode)
            fun check(name: String, color: Int, minimum: Double, behind: Int = colors.container) {
                val contrast = ColorUtils.calculateContrast(context.getColor(color), context.getColor(behind))
                assertTrue("$palette $mode $name: $contrast", contrast >= minimum)
            }
            check("content", colors.content, 4.5)
            check("contentVariant", colors.contentVariant, 4.5)
            check("highlight", colors.highlight, 4.5)
            check("muted", colors.muted, 3.0)
            check("accent", colors.accent, 3.0)
            check("onHighlight", colors.onHighlight, 4.5, behind = colors.highlight)
            check("onAccent", colors.onAccent, 3.0, behind = colors.accent)
            val isLight = mode == ColorMode.LIGHT
            check("gain", if (isLight) R.color.widget_gain_light else R.color.widget_gain_dark, 3.0)
            check("loss", if (isLight) R.color.widget_loss_light else R.color.widget_loss_dark, 3.0)
        }
    }

    @Test
    fun autoModeFollowsTheContextItIsAppliedIn() {
        val kind = WidgetKind.DIGITAL_CLOCK
        val views = render(context, kind, kind.defaultConfig, SizeF(160f, 160f))
        fun tint(applyContext: Context) =
            inflate(views, applyContext).findViewById<ImageView>(R.id.widget_shape)
                .imageTintList!!.defaultColor
        assertNotEquals(tint(nightContext(false)), tint(nightContext(true)))
    }

    @Test
    fun textGrowsWithTheWidget() {
        val kind = WidgetKind.DIGITAL_CLOCK
        fun textSize(side: Float) =
            firstClock(inflate(render(context, kind, kind.defaultConfig, SizeF(side, side)))).textSize
        assertEquals(2f, textSize(240f) / textSize(120f), 0.05f)
    }

    @Test
    fun reapplyingResetsWhatThePreviousConfigChanged() {
        val kind = WidgetKind.DIGITAL_CLOCK
        val size = SizeF(160f, 160f)
        val changed = kind.defaultConfig.copy(
            backgroundOpacity = 10,
            content = WidgetContent.Clock(ClockStyle.STACK, HourFormat.H24),
        )
        val view = inflate(render(context, kind, changed, size))
        assertEquals("HH", firstClock(view).format12Hour)
        render(context, kind, kind.defaultConfig, size).reapply(context, view)
        assertEquals(255, view.findViewById<ImageView>(R.id.widget_shape).imageAlpha)
        assertEquals("hh", firstClock(view).format12Hour)
    }

    /** What a launcher does with every refresh of a widget that is already on the screen. */
    @Test
    fun everyKindCanBeUpdatedInPlace() {
        for (kind in WidgetKind.entries) {
            val config = kind.previewConfig
            val tall = SizeF(320f, 400f)
            val small = SizeF(200f, 170f)
            val view = inflate(render(context, kind, config, tall))
            val before = visibleTexts(view)
            render(context, kind, config, small).reapply(context, view)
            render(context, kind, config, tall).reapply(context, view)
            assertEquals(kind.name, before, visibleTexts(view))

            val sizes = listOf(tall, small)
            val sized = inflate(renderForSizes(context, kind, config, sizes))
            renderForSizes(context, kind, config, sizes).reapply(context, sized)
        }
    }

    /** The system rejects updates with bitmaps larger than 1.5 screens of 4 bytes per pixel. */
    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun manySizesStayBelowTheBitmapLimitOnASmallPhone() {
        val metrics = context.resources.displayMetrics
        val limit = 6 * metrics.widthPixels * metrics.heightPixels
        val sizes = (1..20).map { SizeF(60f + 20 * it, 60f + 20 * it) }
        // What the system compares with the limit. The size of a Parcel is no measure for it here:
        // Robolectric writes bitmaps with only an alpha channel four times too large.
        val estimate = RemoteViews::class.java.getMethod("estimateMemoryUsage")
        for (kind in WidgetKind.entries) for (config in setOf(kind.defaultConfig, kind.previewConfig)) {
            // An Int or a Long, depending on the Android version.
            val size = (estimate.invoke(renderForSizes(context, kind, config, sizes)) as Number).toLong()
            assertTrue("$kind: $size of $limit", size <= limit * 2 / 3)
        }
    }

    /** Sends the views through a Parcel first, as happens on the way to a launcher. */
    private fun firstClock(view: View): TextClock = view.all().filterIsInstance<TextClock>().first()

    private fun View.all(): List<View> =
        listOf(this) + if (this is ViewGroup) (0 until childCount).flatMap { getChildAt(it).all() } else emptyList()

    private fun inflate(views: RemoteViews, applyContext: Context = context): View {
        val parcel = Parcel.obtain()
        views.writeToParcel(parcel, 0)
        parcel.setDataPosition(0)
        val received = RemoteViews.CREATOR.createFromParcel(parcel)
        parcel.recycle()
        // Widgets only fill their lists inside of an AppWidgetHostView.
        return received.apply(applyContext, AppWidgetHostView(applyContext))
    }

    private fun nightContext(night: Boolean): Context {
        val configuration = Configuration(context.resources.configuration)
        configuration.uiMode = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or
            if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        return context.createConfigurationContext(configuration)
    }
}
