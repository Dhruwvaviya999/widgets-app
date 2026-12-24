package com.example.widgets_app.widget

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateUtils
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import kotlin.math.min

/**
 * A moment on both clocks of the phone, in milliseconds. [uptime] never jumps, but starts again
 * with every [boot], so it can only be compared within the same one.
 */
data class StopwatchMoment(val wall: Long, val uptime: Long, val boot: Int) {
    companion object {
        fun now(context: Context) = StopwatchMoment(
            wall = System.currentTimeMillis(),
            uptime = SystemClock.elapsedRealtime(),
            boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0),
        )
    }
}

internal fun WidgetContent.Stopwatch.elapsedAt(now: StopwatchMoment): Long {
    val start = start ?: return elapsed
    val run = if (start.boot == now.boot && now.uptime >= start.uptime) now.uptime - start.uptime
    else now.wall - start.wall
    return elapsed + run.coerceAtLeast(0)
}

/** Starts, pauses or continues. */
internal fun WidgetContent.Stopwatch.toggled(now: StopwatchMoment): WidgetContent.Stopwatch =
    if (start == null) copy(start = now)
    else WidgetContent.Stopwatch(elapsed = elapsedAt(now))

/** The buttons below the time, and the ones next to it in a low widget. */
internal val STOPWATCH_TOGGLES = listOf(R.id.widget_stopwatch_toggle, R.id.widget_stopwatch_toggle_side)
internal val STOPWATCH_RESETS = listOf(R.id.widget_stopwatch_reset, R.id.widget_stopwatch_reset_side)

/** The launcher counts by itself while the stopwatch runs, so the app doesn't have to. */
internal fun RemoteViews.bindStopwatch(
    context: Context,
    content: WidgetContent.Stopwatch,
    colors: PaletteColors,
    size: SizeF,
    area: ContentArea,
) {
    val now = StopwatchMoment.now(context)
    val elapsed = content.elapsedAt(now)
    val isRunning = content.start != null
    val hasReset = isRunning || elapsed > 0

    val isSide = !area.isRound && size.width > 1.9f * size.height
    // Too small for buttons that can be hit. A tap on the widget still starts and pauses it.
    val hasButtons = if (isSide) size.width >= 150f else area.height >= 80f
    val buttonSize = when {
        !hasButtons -> 0f
        isSide -> min(0.6f * area.height, 0.17f * area.width).coerceIn(32f, 64f)
        else -> (0.3f * area.height).coerceIn(32f, 64f)
    }
    val timeWidth = if (isSide && hasButtons) area.width - 2 * buttonSize - 40f
    else area.width * if (area.isRound) 0.86f else 0.9f
    val timeHeight = when {
        isSide || !hasButtons -> 0.8f * area.height
        else -> min(area.height - buttonSize - 14f, 0.5f * area.height)
    }

    // Both texts choose the largest size that fits, also when the hours appear. A paused time is no
    // Chronometer, which would show how long ago it began when the launcher draws it again.
    val running = R.id.widget_stopwatch_running
    val paused = R.id.widget_stopwatch_paused
    for (id in listOf(running, paused)) {
        setViewLayoutWidth(id, timeWidth, COMPLEX_UNIT_DIP)
        setViewLayoutHeight(id, timeHeight, COMPLEX_UNIT_DIP)
    }
    show(running, isRunning)
    show(paused, !isRunning)
    setChronometer(running, now.uptime - elapsed, null, isRunning)
    setTextViewText(paused, DateUtils.formatElapsedTime(elapsed / 1000))
    setColor(running, "setTextColor", colors.highlight)
    setColor(paused, "setTextColor", colors.content)

    show(R.id.widget_stopwatch_buttons, hasButtons && !isSide)
    show(R.id.widget_stopwatch_buttons_side, hasButtons && isSide)
    val toggle = Masks.badge(context, if (isRunning) R.drawable.ic_pause else R.drawable.ic_play)
    val toggleLabel = context.getString(
        when {
            isRunning -> R.string.stopwatch_pause
            elapsed > 0 -> R.string.stopwatch_continue
            else -> R.string.stopwatch_start
        },
    )
    for (id in STOPWATCH_TOGGLES) {
        bindButton(id, buttonSize, colors.highlight)
        setImageViewBitmap(id, toggle)
        setContentDescription(id, toggleLabel)
    }
    val reset = Masks.badge(context, R.drawable.ic_replay)
    for (id in STOPWATCH_RESETS) {
        show(id, hasReset)
        bindButton(id, buttonSize, colors.muted)
        setImageViewBitmap(id, reset)
    }
}

private fun RemoteViews.bindButton(id: Int, size: Float, color: Int) {
    setViewLayoutWidth(id, size, COMPLEX_UNIT_DIP)
    setViewLayoutHeight(id, size, COMPLEX_UNIT_DIP)
    setColorStateList(id, "setImageTintList", color)
}
