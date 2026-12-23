package com.example.widgets_app.ui

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.util.SizeF
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.widgets_app.widget.ColorMode
import com.example.widgets_app.widget.WidgetConfig
import com.example.widgets_app.widget.WidgetKind
import com.example.widgets_app.widget.render

/**
 * The real widget, inflated from the same RemoteViews that the launcher gets. It is laid out at
 * [size] dp and then scaled as a whole to fit, so it keeps its exact look at any preview size.
 */
@Composable
fun WidgetPreview(
    kind: WidgetKind,
    config: WidgetConfig,
    modifier: Modifier = Modifier,
    size: SizeF = kind.defaultSize,
    maxScale: Float = 1f,
) {
    // Stands in for the wallpaper behind a see-through widget, to keep its text readable.
    val hasLightText = when (config.mode) {
        ColorMode.AUTO -> isSystemInDarkTheme()
        ColorMode.LIGHT -> false
        ColorMode.DARK -> true
    }
    val backdrop = when {
        config.backgroundOpacity >= 50 -> Color.Transparent
        hasLightText -> Color(0xFF4A5560)
        else -> Color(0xFFDCE2E8)
    }
    // What the widget shows can change while the app is in the background, or behind a dialog.
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumes++
        onPauseOrDispose {}
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val scale = minOf(maxScale, maxWidth.value / size.width, maxHeight.value / size.height)
        Box(
            Modifier
                .size((size.width * scale).dp, (size.height * scale).dp)
                .background(backdrop, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                factory = ::PreviewFrame,
                modifier = Modifier
                    .requiredSize(size.width.dp, size.height.dp)
                    .graphicsLayer(scaleX = scale, scaleY = scale),
                update = {
                    resumes // Read here, so that a change draws the widget again.
                    it.show(kind, config, size)
                },
            )
        }
    }
}

/**
 * Hosts a widget that can be looked at but not used: touches, keyboard focus and screen readers
 * never reach its views, so its click actions can't run. Touches go to whatever is behind it.
 *
 * It is an AppWidgetHostView because widgets only fill their lists inside of one.
 */
internal class PreviewFrame(context: Context) : AppWidgetHostView(context) {
    private var shownLayout = 0

    init {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean = false

    fun show(kind: WidgetKind, config: WidgetConfig, size: SizeF) {
        val views = render(context, kind, config, size)
        if (shownLayout == views.layoutId) {
            views.reapply(context, getChildAt(0))
        } else {
            removeAllViews()
            addView(views.apply(context, this))
            shownLayout = views.layoutId
        }
    }
}
