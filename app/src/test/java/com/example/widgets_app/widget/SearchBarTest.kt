package com.example.widgets_app.widget

import android.app.Application
import android.app.SearchManager
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.util.SizeF
import android.view.View
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.widgets_app.R
import com.example.widgets_app.ui.AppTarget
import com.example.widgets_app.ui.OpenAppActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31, 37])
class SearchBarTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private val kind = WidgetKind.SEARCH_BAR

    /** What a tap opens in the end. Null if there is no app for it. */
    private fun open(target: AppTarget): Intent? {
        val request = Intent(context, OpenAppActivity::class.java).setAction(target.name)
        val activity = Robolectric.buildActivity(OpenAppActivity::class.java, request).create().get()
        assertTrue(activity.isFinishing)
        return shadowOf(activity).nextStartedActivity
    }

    private fun install(packageName: String, vararg actions: String, category: String = Intent.CATEGORY_DEFAULT) {
        val activity = ComponentName(packageName, "$packageName.Main")
        shadowOf(context.packageManager).run {
            addActivityIfNotPresent(activity)
            addIntentFilterForActivity(
                activity,
                IntentFilter().apply {
                    actions.forEach(::addAction)
                    addCategory(category)
                    addCategory(Intent.CATEGORY_DEFAULT)
                },
            )
        }
    }

    @Test
    fun everyPartOpensItsOwnApp() {
        val manager = AppWidgetManager.getInstance(context)
        shadowOf(manager).addBoundWidget(7, AppWidgetProviderInfo().also { it.provider = kind.component(context) })
        updateWidget(context, manager, kind, 7)
        for ((id, target) in TAPS.zip(SEARCH_TARGETS)) {
            shadowOf(manager).getViewFor(7).findViewById<View>(id).performClick()
            ShadowLooper.idleMainLooper()
            val started = shadowOf(context).nextStartedActivity
            assertEquals(OpenAppActivity::class.java.name, started.component?.className)
            assertEquals(target.name, started.action)
        }
        assertEquals(TAPS.size, SEARCH_TARGETS.size)
    }

    @Test
    fun theAppsAreOpenedIfTheyAreThere() {
        install("com.google.android.apps.bard", Intent.ACTION_MAIN, category = Intent.CATEGORY_LAUNCHER)
        assertEquals(SearchManager.INTENT_ACTION_GLOBAL_SEARCH, open(AppTarget.SEARCH)?.action)
        assertEquals("com.google.android.apps.bard", open(AppTarget.GEMINI)?.component?.packageName)
        assertEquals("com.android.chrome", open(AppTarget.INCOGNITO)?.`package`)
        val lens = open(AppTarget.LENS)
        assertEquals("google://lens", lens?.dataString)
        assertEquals("com.google.android.googlequicksearchbox", lens?.component?.packageName)
    }

    @Test
    fun withoutTheAppsTheirWebsitesAreOpened() {
        shadowOf(context).checkActivities(true)
        val browser = ComponentName("a.browser", "a.browser.Main")
        shadowOf(context.packageManager).run {
            addActivityIfNotPresent(browser)
            addIntentFilterForActivity(
                browser,
                IntentFilter(Intent.ACTION_VIEW).apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                    addDataScheme("https")
                },
            )
        }
        assertEquals("https://www.google.com", open(AppTarget.SEARCH)?.dataString)
        assertEquals("https://gemini.google.com/app", open(AppTarget.GEMINI)?.dataString)
        assertEquals("https://lens.google.com", open(AppTarget.LENS)?.dataString)

        // A normal tab instead of a private one would be worse than nothing.
        assertNull(open(AppTarget.INCOGNITO))
        assertEquals(context.getString(R.string.search_incognito_failed), ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun anotherBrowserCanOpenThePrivateTab() {
        shadowOf(context).checkActivities(true)
        val action = "org.chromium.chrome.browser.incognito.OPEN_PRIVATE_TAB"
        install("another.browser", action)
        val opened = open(AppTarget.INCOGNITO)
        assertEquals(action, opened?.action)
        assertNull(opened?.`package`)
    }

    @Test
    fun theBarStaysSlimInHighCells() {
        // One and two rows of a launcher with high cells.
        for (height in listOf(114f, 237f)) {
            val inside = searchBarSize(SizeF(398f, height))
            assertEquals(398f, inside.width)
            assertEquals(75.6f, inside.height, 0.1f)
            val view = laidOut(SizeF(398f, height))
            val bar = view.findViewById<View>(R.id.widget_shape)
            assertEquals(px(context, inside.height).toFloat(), bar.height.toFloat(), 1f)
            // In the middle of the cell.
            assertEquals(view.height / 2f, (bar.top + bar.bottom) / 2f, 1f)
            val (field, gemini) = TAPS.map { view.findViewById<View>(it) }
            assertTrue("$height", field.width > 3 * gemini.width)
        }
        assertEquals(40f, searchBarSize(SizeF(320f, 40f)).height)
    }

    private fun laidOut(size: SizeF): View {
        val view = render(context, kind, kind.defaultConfig, size).apply(context, AppWidgetHostView(context))
        fun exactly(dp: Float) = View.MeasureSpec.makeMeasureSpec(px(context, dp), View.MeasureSpec.EXACTLY)
        view.measure(exactly(size.width), exactly(size.height))
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        return view
    }

    @Test
    fun thePartsNeverOverlap() {
        for (size in listOf(
            SizeF(170f, 48f), SizeF(191f, 114f), SizeF(191f, 237f), SizeF(320f, 60f), SizeF(390f, 114f), SizeF(530f, 260f),
        )) {
            val view = laidOut(size)
            assertEquals("$size", listOf("Search"), visibleTexts(view))

            val taps = TAPS.map { view.findViewById<View>(it) }.map { Rect(it.left, it.top, it.right, it.bottom) }
            for ((index, tap) in taps.withIndex()) {
                assertTrue("$size $tap", tap.width() >= px(context, 24f) && tap.height() >= px(context, 24f))
                assertTrue("$size $tap", tap.left >= -1 && tap.top >= -1)
                assertTrue("$size $tap", tap.right <= view.width + 1 && tap.bottom <= view.height + 1)
                // Rounding to whole pixels may move an edge by one.
                val inner = Rect(tap).apply { inset(1, 1) }
                for (other in taps.drop(index + 1)) assertFalse("$size $tap $other", Rect.intersects(inner, other))
            }
        }
    }
}
