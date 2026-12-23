package com.example.widgets_app.widget

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class WidgetConfigStoreTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = WidgetConfigStore(context)
    private val kind = WidgetKind.DATE
    private val rose = kind.defaultConfig.copy(palette = WidgetPalette.ROSE)
    private val ocean = kind.defaultConfig.copy(palette = WidgetPalette.OCEAN)

    @Test
    fun removingAWidgetDeletesOnlyItsConfig() {
        store.save(1, rose)
        store.save(2, ocean)
        DateWidgetProvider().onDeleted(context, intArrayOf(1))
        assertEquals(kind.defaultConfig, store.load(kind, 1))
        assertEquals(ocean, store.load(kind, 2))
    }

    @Test
    fun restoringABackupMovesConfigsEvenWhenIdsOverlap() {
        store.save(1, rose)
        store.save(2, ocean)
        DateWidgetProvider().onRestored(context, intArrayOf(1, 2), intArrayOf(2, 3))
        assertEquals(kind.defaultConfig, store.load(kind, 1))
        assertEquals(rose, store.load(kind, 2))
        assertEquals(ocean, store.load(kind, 3))
    }
}
