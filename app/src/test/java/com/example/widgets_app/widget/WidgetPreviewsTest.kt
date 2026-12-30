package com.example.widgets_app.widget

import android.app.Application
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Rect
import android.util.SizeF
import android.view.View
import android.view.ViewGroup
import android.widget.ListView
import android.widget.RemoteViews
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.widgets_app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.xmlpull.v1.XmlPullParser

/** What the widget picker of a launcher makes of the generated previews. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w452dp-h985dp-xhdpi")
class WidgetPreviewsTest {
    private val context: Application = ApplicationProvider.getApplicationContext()

    private fun cells(kind: WidgetKind): Pair<Int, Int> {
        val info = context.packageManager
            .getReceiverInfo(kind.component(context), PackageManager.GET_META_DATA)
            .metaData.getInt("android.appwidget.provider")
        val xml = context.resources.getXml(info)
        while (xml.next() != XmlPullParser.START_TAG) Unit
        fun value(name: String) =
            xml.getAttributeIntValue("http://schemas.android.com/apk/res/android", name, 0)
        return value("targetCellWidth") to value("targetCellHeight")
    }

    /** Like the real updateAppWidget, which Robolectric replaces with one that ignores sizes. */
    private fun inPicker(preview: RemoteViews, size: SizeF): ViewGroup {
        val toApply = RemoteViews::class.java
            .getMethod("getRemoteViewsToApply", Context::class.java, SizeF::class.java)
        fun of(size: SizeF?) = toApply.invoke(preview, context, size) as RemoteViews
        val host = AppWidgetHostView(context)
        // It doesn't know its size until it has been laid out, and then changes the same views.
        val view = of(null).apply(context, host)
        host.addView(view)
        of(size).reapply(context, view)
        return host.apply { layOut(size) }
    }

    private fun View.layOut(size: SizeF) {
        fun exactly(dp: Float) = View.MeasureSpec.makeMeasureSpec(px(context, dp), View.MeasureSpec.EXACTLY)
        measure(exactly(size.width), exactly(size.height))
        layout(0, 0, measuredWidth, measuredHeight)
    }

    /** Where everything in this view is. */
    private fun View.places(root: ViewGroup = this as ViewGroup): List<String> {
        val children = (this as? ViewGroup)?.let { group -> List(group.childCount, group::getChildAt) }.orEmpty()
        return listOf("${javaClass.simpleName} $id $visibility ${bounds(root)}") + children.flatMap { it.places(root) }
    }

    private fun View.bounds(root: ViewGroup) =
        Rect(0, 0, width, height).also { root.offsetDescendantRectToMyCoords(this, it) }

    @Test
    fun everyPreviewLooksLikeTheWidgetInEveryLauncher() {
        // The width and height of a cell with its gap: a Pixel, high and wide cells, and small ones.
        for ((cellWidth, cellHeight) in listOf(73f to 118f, 103.5f to 123f, 76f to 90f)) {
            for (kind in WidgetKind.entries) {
                val (columns, rows) = cells(kind)
                assertTrue("$kind", columns > 0 && rows > 0)
                val cell = SizeF(columns * cellWidth - 16, rows * cellHeight - 9)
                val label = "$kind in $cell"
                val host = inPicker(renderPreview(context, kind, columns, rows), cell)

                val box = host.findViewById<ViewGroup>(R.id.widget_preview_box)
                val bounds = box.bounds(host)
                assertTrue(label, bounds.left >= 0 && bounds.top >= 0)
                assertTrue(label, bounds.right <= host.width && bounds.bottom <= host.height)
                assertTrue(label, bounds.width() > 0.8f * host.width && bounds.height() > 0.8f * host.height)
                assertEquals(label, host.width / 2f, bounds.exactCenterX(), 1f)
                assertEquals(label, host.height / 2f, bounds.exactCenterY(), 1f)

                // Only the size that fits is there, and looks like the widget itself in that size.
                assertEquals(label, 1, box.childCount)
                val density = context.resources.displayMetrics.density
                val size = SizeF(bounds.width() / density, bounds.height() / density)
                val widget = AppWidgetHostView(context)
                widget.addView(render(context, kind, kind.previewConfig, size).apply(context, widget))
                widget.layOut(size)
                assertEquals(label, widget.getChildAt(0).places(), box.getChildAt(0).places())
                LISTS[kind]?.let { list ->
                    assertTrue(label, host.findViewById<ListView>(list).childCount > 0)
                }
            }
        }
    }

    /** The system rejects more than 1.5 screens of 4 bytes per pixel. */
    @Test
    @Config(sdk = [37], qualifiers = "w360dp-h640dp-xhdpi")
    fun previewsStayBelowTheBitmapLimit() {
        val metrics = context.resources.displayMetrics
        val limit = 6L * metrics.widthPixels * metrics.heightPixels
        val estimate = RemoteViews::class.java.getMethod("estimateMemoryUsage")
        for (kind in WidgetKind.entries) {
            val (columns, rows) = cells(kind)
            val size = (estimate.invoke(renderPreview(context, kind, columns, rows)) as Number).toLong()
            assertTrue("$kind: $size of $limit", size <= limit * 2 / 3)
        }
    }

    private companion object {
        val LISTS = mapOf(
            WidgetKind.CALENDAR to R.id.widget_calendar_events,
            WidgetKind.NOTES to R.id.widget_notes_items,
            WidgetKind.TIMETABLE to R.id.widget_timetable_entries,
        )
    }
}
