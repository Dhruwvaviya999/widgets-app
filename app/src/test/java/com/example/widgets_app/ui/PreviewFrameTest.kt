package com.example.widgets_app.ui

import android.app.Activity
import android.content.Context
import android.util.SizeF
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.widgets_app.widget.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class PreviewFrameTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun tapsNeverReachTheWidget() {
        // The plain frame shows that this tap would otherwise count as a click.
        assertEquals(1, clicksAfterTap(FrameLayout(context).apply { addView(View(context)) }))
        val preview = PreviewFrame(context)
        preview.show(WidgetKind.DATE, WidgetKind.DATE.defaultConfig, SizeF(160f, 160f))
        assertEquals(0, clicksAfterTap(preview))
    }

    private fun clicksAfterTap(frame: FrameLayout): Int {
        var clicks = 0
        frame.getChildAt(0).setOnClickListener { clicks++ }
        // Clicks are only delivered to views in a window.
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.setContentView(frame, ViewGroup.LayoutParams(200, 200))
        ShadowLooper.idleMainLooper()
        assertEquals(200, frame.getChildAt(0).width)
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(0, 10, action, 100f, 100f, 0)
            frame.dispatchTouchEvent(event)
            event.recycle()
        }
        ShadowLooper.idleMainLooper()
        return clicks
    }
}
