package com.example.widgets_app.ui

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.text.format.DateUtils
import android.util.SizeF
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.PathInterpolator
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.doOnPreDraw
import com.example.widgets_app.R
import com.example.widgets_app.widget.BarPainter
import com.example.widgets_app.widget.Music
import com.example.widgets_app.widget.SEEK_IDS
import com.example.widgets_app.widget.Track
import com.example.widgets_app.widget.WidgetConfigStore
import com.example.widgets_app.widget.WidgetKind
import com.example.widgets_app.widget.copyOfWidget
import com.example.widgets_app.widget.px
import com.example.widgets_app.widget.widgetSizes
import kotlin.math.abs

/** How long the bar waits for a finger, in milliseconds. After it was dragged, that is shorter. */
private const val WAIT = 2_500
private const val WAIT_AFTER = 1_300

/** Players take a moment until they tell the new place. */
private const val SETTLE = 1_500L
private const val TICK = 200L

/** How long the wave takes to get straight, and to become a wave again. */
private const val GRIP = 220L
private const val GLIDE = 260L
private const val CATCH_UP = 160L

/** Until the title takes the place of the time again. */
private const val READ = 600L

/** So far from its middle, a finger still means the handle, in dp. */
private const val GRAB = 26f

/**
 * A copy of the music widget with the id [appWidgetId], exactly in front of it. Its [part] with the index
 * [place] in [SEEK_IDS] was tapped, which is there in pixels on the screen. All buttons of the copy work, and
 * its bar can be dragged: then the wave gets straight, and the time is where the title or the time was.
 */
@SuppressLint("ViewConstructor") // Never in a layout file.
internal class SeekLayout(
    context: Context,
    private val kind: WidgetKind,
    private val appWidgetId: Int,
    private val place: Int,
    private val part: Rect,
    private val read: () -> Track? = { Music.read(context)?.takeIf { it.canSeek } },
    private val onSeek: (Float) -> Unit = { Music.seek(context, it) },
    private val onClose: () -> Unit,
) : FrameLayout(context) {
    private val copy: View
    private val size: SizeF
    private val bar = BarView(context)
    private lateinit var track: Track
    private var seekAt = Long.MIN_VALUE / 2
    private var isClosing = false
    private val inside = Rect()
    private val here = IntArray(2)

    /** Shows the time while the finger is down: the clock of the widget, or else its title. */
    private var label: TextView? = null
    private var title: CharSequence = ""

    private val tick = object : Runnable {
        override fun run() {
            follow()
            postDelayed(this, TICK)
        }
    }
    private val leave = Runnable(::close)

    init {
        clipChildren = false
        val manager = AppWidgetManager.getInstance(context)
        // The launcher shows one of them, and that is where the tapped part has the same size.
        val (view, best) = widgetSizes(kind, manager.getAppWidgetOptions(appWidgetId)).distinct()
            .map { size -> copyOfWidget(context, kind, appWidgetId, size).apply(context, this) to size }
            .minBy { (view, size) ->
                view.layOut(size)
                val found = view.findViewById<View>(SEEK_IDS[place]) ?: return@minBy Int.MAX_VALUE
                abs(found.width - part.width()) + abs(found.height - part.height())
            }
        copy = view
        size = best
        addView(copy, LayoutParams(px(context, size.width), px(context, size.height)))
        addView(bar)
    }

    private fun View.layOut(size: SizeF) {
        fun exactly(dp: Float) = MeasureSpec.makeMeasureSpec(px(context, dp), MeasureSpec.EXACTLY)
        measure(exactly(size.width), exactly(size.height))
        layout(0, 0, measuredWidth, measuredHeight)
    }

    /** With [before], the handle glides from there to where the [track] has jumped to. */
    fun start(track: Track, before: Float?) {
        this.track = track
        if (before != null) seekAt = SystemClock.elapsedRealtime()
        bar.share = before ?: track.shareNow()
        prepare()
        if (before != null) hideTime()
        // Not before it can be seen, or the handle would already be there.
        doOnPreDraw {
            if (before != null) postOnAnimation { if (!bar.isHeld) bar.glide() }
            postDelayed(tick, TICK)
        }
        leaveAfter(WAIT)
    }

    /** Finds what the copy consists of, which is new after each change. */
    private fun prepare() {
        val clock = copy.all().filterIsInstance<Chronometer>().firstOrNull()
        label = clock ?: copy.all().filterIsInstance<TextView>().firstOrNull { it.text.toString() == track.title }
        title = label?.text ?: ""
        val ids = listOf(R.id.widget_slider_past, R.id.widget_wave, R.id.widget_progress_track)
        // Instead of this one there is the one that can be dragged.
        (ids.firstNotNullOfOrNull { copy.findViewById<View>(it) }?.parent as? View)?.let {
            it.visibility = INVISIBLE
            bar.high = it.height
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        val seek = copy.findViewById<View>(SEEK_IDS[place]) ?: return
        val line = seek.parent as View
        inside.set(0, 0, seek.width, seek.height)
        (copy as ViewGroup).offsetDescendantRectToMyCoords(seek, inside)
        getLocationOnScreen(here)
        val x = part.left - here[0] - inside.left
        val y = part.top - here[1] - inside.top
        copy.layout(x, y, x + copy.measuredWidth, y + copy.measuredHeight)
        bar.place(x + inside.left - seek.left, y + inside.centerY(), line.width, line.height)
    }

    private fun Track.shareNow() = (positionAt(SystemClock.elapsedRealtime()) / duration.toFloat()).coerceIn(0f, 1f)

    /** What the player does in the meantime. */
    private fun follow() {
        if (bar.isHeld || isClosing) return
        if (SystemClock.elapsedRealtime() - seekAt > SETTLE) {
            val now = read()
            if (now == null) {
                close()
                return
            }
            val isOther = now.differsFrom(track)
            track = now
            if (isOther) {
                copyOfWidget(context, kind, appWidgetId, size).reapply(context, copy)
                copy.layOut(size)
                prepare()
                requestLayout()
            }
        }
        bar.follow(track.shareNow())
    }

    private fun showTime(share: Float) {
        removeCallbacks(showTitle)
        val seconds = (share * track.duration).toLong() / 1_000
        val clock = label as? Chronometer
        if (clock != null) {
            clock.stop()
            clock.text = (clock.format ?: "%s").format(DateUtils.formatElapsedTime(seconds))
        } else {
            label?.text = context.getString(R.string.seek_time, time(seconds), time(track.duration / 1_000))
        }
    }

    private val showTitle = Runnable { label?.text = title }

    /** The clock goes on from the new place, or the title comes back. */
    private fun hideTime() {
        val clock = label as? Chronometer
        if (clock == null) {
            postDelayed(showTitle, READ)
            return
        }
        val now = SystemClock.elapsedRealtime()
        clock.base = now - track.positionAt(now)
        if (track.isPlaying) clock.start()
    }

    private fun seek(share: Float) {
        onSeek(share)
        track = track.movedTo(share)
        seekAt = SystemClock.elapsedRealtime()
    }

    private fun leaveAfter(milliseconds: Int) {
        removeCallbacks(leave)
        val recommended = context.getSystemService(AccessibilityManager::class.java)
            .getRecommendedTimeoutMillis(milliseconds, AccessibilityManager.FLAG_CONTENT_CONTROLS)
        postDelayed(leave, recommended.toLong())
    }

    /** The widget behind it looks the same by now. */
    fun close() {
        if (isClosing) return
        isClosing = true
        removeCallbacks(tick)
        removeCallbacks(leave)
        // Gone before the window is, so that no animation of the phone can move it away.
        alpha = 0f
        postOnAnimation { postOnAnimation(onClose) }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        for (task in listOf(tick, leave, showTitle)) removeCallbacks(task)
    }

    /** A tap next to the widget. */
    @SuppressLint("ClickableViewAccessibility") // Screen readers go back instead.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) close()
        return true
    }

    /** The bar and some space for the finger around it. */
    internal inner class BarView(context: Context) : View(context) {
        private val dp = resources.displayMetrics.density
        private val beside = px(context, 20f)
        private var painter: BarPainter? = null
        private var middle = 0
        private var length = 1f
        private val glide = ValueAnimator()
        private val hold = ValueAnimator()
        private val catchUp = ValueAnimator()
        private var finger = 0f
        /** Between the finger and the handle. */
        private var offset = 0f
        private var before = 0f
        private var hasMoved = false

        /** The height of the bar in the widget. */
        var high = 0
        var isHeld = false
            private set
        /** See [BarPainter.draw]. */
        var grip = 0f
            private set
        var share = 0f
            set(value) {
                field = value
                invalidate()
            }

        init {
            contentDescription = context.getString(R.string.seek_label)
            val ease = PathInterpolator(0.2f, 0f, 0f, 1f)
            glide.interpolator = ease
            glide.addUpdateListener { share = it.animatedValue as Float }
            catchUp.interpolator = ease
            catchUp.addUpdateListener {
                offset = it.animatedValue as Float
                drag()
            }
            hold.interpolator = ease
            hold.addUpdateListener {
                grip = it.animatedValue as Float
                invalidate()
            }
        }

        /** The line begins at [x] and is [length] long, and what can be tapped of it is [height] high. */
        fun place(x: Int, y: Int, length: Int, height: Int) {
            if (painter == null || this.length != length.toFloat()) {
                val config = WidgetConfigStore(context).load(kind, appWidgetId)
                painter = BarPainter(
                    context, kind, config.palette.colors(config.mode), length.toFloat(), high.toFloat(),
                    isWavy = config.backgroundOpacity == 100 || kind == WidgetKind.MUSIC_WAVE,
                )
            }
            this.length = length.toFloat()
            // There can be buttons right below it.
            middle = maxOf(px(context, 26f), height / 2)
            layout(x - beside, y - middle, x + length + beside, y + height / 2 + px(context, 2f))
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) = setMeasuredDimension(width, height)

        override fun onDraw(canvas: Canvas) {
            canvas.translate(beside.toFloat(), middle.toFloat())
            painter?.draw(canvas, share, grip)
        }

        /** To where the track is now. */
        fun glide() {
            glide.cancel()
            glide.duration = GLIDE
            glide.setFloatValues(share, track.shareNow())
            glide.start()
        }

        fun follow(share: Float) {
            if (!glide.isRunning) this.share = share
        }

        private fun hold(isHeld: Boolean) {
            this.isHeld = isHeld
            hold.cancel()
            hold.duration = GRIP
            hold.setFloatValues(grip, if (isHeld) 1f else 0f)
            hold.start()
        }

        @SuppressLint("ClickableViewAccessibility") // See performAccessibilityAction.
        override fun onTouchEvent(event: MotionEvent): Boolean {
            finger = event.x - beside
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (isClosing) return false
                    removeCallbacks(leave)
                    glide.cancel()
                    before = share
                    hasMoved = false
                    offset = finger - share * length
                    hold(true)
                    // The handle stays under the finger as it was grabbed, and otherwise comes to it.
                    if (abs(offset) > GRAB * dp) {
                        hasMoved = true
                        catchUp.duration = CATCH_UP
                        catchUp.setFloatValues(offset, 0f)
                        catchUp.start()
                    }
                }
                MotionEvent.ACTION_MOVE -> drag()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (catchUp.isRunning) {
                        catchUp.cancel()
                        offset = 0f
                    }
                    if (hasMoved) {
                        seek(place())
                        glide()
                        hideTime()
                    }
                    hold(false)
                    leaveAfter(if (hasMoved) WAIT_AFTER else WAIT)
                }
            }
            return true
        }

        private fun place() = ((finger - offset) / length).coerceIn(0f, 1f)

        private fun drag() {
            val to = place()
            // A finger that rests on it trembles.
            if (!hasMoved && abs(to - before) * length < 2 * dp) return
            hasMoved = true
            share = to
            showTime(to)
        }

        override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(info)
            info.className = SeekBar::class.java.name
            info.rangeInfo = AccessibilityNodeInfo.RangeInfo(
                AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_PERCENT, 0f, 100f, 100 * share,
            )
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS)
        }

        override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
            if (action != android.R.id.accessibilityActionSetProgress) {
                return super.performAccessibilityAction(action, arguments)
            }
            val value = arguments?.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE) ?: return false
            seek((value / 100).coerceIn(0f, 1f))
            share = track.shareNow()
            hideTime()
            leaveAfter(WAIT)
            return true
        }
    }
}

private fun View.all(): Sequence<View> =
    sequenceOf(this) + ((this as? ViewGroup)?.children?.flatMap { it.all() } ?: emptySequence())

/** Such as "2:05". */
private fun time(seconds: Long): String =
    DateUtils.formatElapsedTime(seconds).run { if (seconds < 600) drop(1) else this }
