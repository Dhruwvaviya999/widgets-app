package com.example.widgets_app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.widgets_app.ui.WidgetConfigActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class WidgetOwnershipTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val ours = WidgetKind.DATE.component(context)
    // The same class name in another app must not be mistaken for ours.
    private val foreign = ComponentName("com.other.app", ours.className)

    private fun place(appWidgetId: Int, provider: ComponentName) {
        val shadow = shadowOf(AppWidgetManager.getInstance(context))
        shadow.setAllowedToBindAppWidgets(true)
        shadow.addBoundWidget(appWidgetId, AppWidgetProviderInfo().also { it.provider = provider })
    }

    private fun openEditor(appWidgetId: Int): Activity {
        val intent = Intent(context, WidgetConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        return Robolectric.buildActivity(WidgetConfigActivity::class.java, intent).create().get()
    }

    @Test
    fun onlyOurOwnWidgetsHaveAKind() {
        place(1, ours)
        place(2, foreign)
        assertEquals(WidgetKind.DATE, WidgetKind.of(context, 1))
        assertNull(WidgetKind.of(context, 2))
        assertNull(WidgetKind.of(context, 3))
    }

    @Test
    fun theEditorRefusesIdsOfOtherApps() {
        place(1, ours)
        place(2, foreign)
        assertFalse(openEditor(1).isFinishing)
        for (id in listOf(2, 3)) {
            val activity = openEditor(id)
            assertTrue(activity.isFinishing)
            assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
        }
    }

    @Test
    fun theChosenStyleIsSavedForThePinnedWidgetOnly() {
        place(1, ours)
        place(2, foreign)
        val chosen = WidgetKind.DATE.defaultConfig.copy(palette = WidgetPalette.AMBER)
        for (id in listOf(1, 2)) {
            WidgetPinnedReceiver().onReceive(
                context,
                Intent().putExtra("config", chosen.toJson())
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
            )
        }
        val store = WidgetConfigStore(context)
        assertEquals(chosen, store.load(WidgetKind.DATE, 1))
        assertEquals(WidgetKind.DATE.defaultConfig, store.load(WidgetKind.DATE, 2))
    }
}
