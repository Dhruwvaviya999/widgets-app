package com.example.widgets_app.widget

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.text.format.DateFormat
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.widgets_app.R
import java.time.Instant
import java.util.Calendar
import java.util.GregorianCalendar
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Builds a widget for one [size] in dp. Home screen widgets and the previews in the app both use
 * this.
 *
 * Launchers can reapply the result onto the existing views, so every property that depends on the
 * config has to be set every time, including back to its default.
 */
fun render(context: Context, kind: WidgetKind, config: WidgetConfig, size: SizeF): RemoteViews {
    // The cells of many launchers are higher than wide. What is left over stays see-through.
    val inside = when {
        kind.isSquare -> {
            val side = min(size.width, size.height)
            if (maxOf(size.width, size.height) <= ALMOST_SQUARE * side) SizeF(side, side) else size
        }
        kind == WidgetKind.SEARCH_BAR -> searchBarSize(size)
        else -> return renderFilling(context, kind, config, size)
    }
    return renderFilling(context, kind, config, inside).apply {
        val horizontal = (size.width - inside.width) / 2
        val vertical = (size.height - inside.height) / 2
        setPadding(context, R.id.widget_root, horizontal, vertical, horizontal, vertical)
    }
}

/** Somebody who makes a widget longer than this wants it to be long. */
private const val ALMOST_SQUARE = 1.5f

private fun renderFilling(
    context: Context, kind: WidgetKind, config: WidgetConfig, size: SizeF,
): RemoteViews {
    val views = RemoteViews(context.packageName, kind.layout)
    val colors = config.palette.colors(config.mode)
    views.bindBackground(context, config, colors, size)

    val area = ContentArea.of(config.shape, size)
    when (val content = config.content) {
        is WidgetContent.Clock ->
            if (kind == WidgetKind.CLOCK_CALENDAR) views.bindClockCalendar(context, content, colors, size)
            else views.bindClock(context, content, colors, size, area)
        is WidgetContent.DigitalClock -> when (kind) {
            WidgetKind.TALL_CLOCK -> views.bindTallClock(content, colors, area)
            WidgetKind.SHAPE_CLOCK -> views.bindShapeClock(content, colors, area)
            WidgetKind.DAY_CLOCK -> views.bindDayClock(context, content, colors, size)
            WidgetKind.FACE_CLOCK -> views.bindFaceClock(context, content, colors, size, area)
            else -> views.bindTimePill(context, content, colors, size)
        }
        is WidgetContent.Date ->
            if (kind == WidgetKind.DATE_PILL) views.bindDatePill(context, content, colors, size)
            else views.bindDate(content, colors, area)
        is WidgetContent.Battery -> views.bindBattery(context, content, colors, size)
        is WidgetContent.Weather -> when (kind) {
            WidgetKind.FORECAST -> views.bindForecast(context, content, config, colors, size)
            WidgetKind.GLANCE -> views.bindGlance(context, content, colors, size)
            WidgetKind.WEATHER_PILL -> views.bindWeatherPill(context, content, colors, size)
            WidgetKind.SUN -> views.bindSun(context, content, config, colors, size)
            WidgetKind.UV -> views.bindUv(context, content, config, colors, size)
            WidgetKind.AIR -> views.bindAir(context, content, config, colors, size)
            WidgetKind.RAIN -> views.bindRain(context, content, config, colors, size)
            WidgetKind.WEATHER_GRAPH ->
                views.bindWeatherGraph(context, content, config, colors, size)
            else -> views.bindWeather(context, content, config.shape, colors, size)
        }
        is WidgetContent.Calendar -> views.bindCalendar(context, content, config, colors, size)
        is WidgetContent.Notes -> views.bindNotes(context, content, config, colors, size)
        is WidgetContent.Photo -> views.bindPhoto(
            context, content.photo, R.string.photo_choose, config, colors, size, area,
        )
        is WidgetContent.Album -> views.bindPhoto(
            context, content.photoAt(Instant.now()), R.string.album_choose, config, colors, size, area,
        )
        is WidgetContent.PhotoClock ->
            views.bindPhotoClock(context, content, config, colors, size, area)
        is WidgetContent.Stopwatch -> views.bindStopwatch(context, content, colors, size, area)
        is WidgetContent.Device -> views.bindDevice(context, content, colors, size)
        is WidgetContent.Contact -> views.bindContact(context, content, colors, size)
        is WidgetContent.App -> views.bindApp(context, content, colors, size)
        is WidgetContent.WorldClock -> views.bindWorldClock(context, content, config, colors, size)
        is WidgetContent.Alarm -> views.bindAlarm(context, content, colors, size)
        is WidgetContent.Countdown -> views.bindCountdown(context, content, colors, size, area)
        is WidgetContent.Counter -> views.bindCounter(context, content, config, colors, size)
        is WidgetContent.Quote -> views.bindQuote(context, content, config, colors, size)
        is WidgetContent.Dock -> views.bindDock(context, content, config, colors, size)
        is WidgetContent.Timetable -> views.bindTimetable(context, content, config, colors, size)
        is WidgetContent.Habit -> views.bindHabit(context, content, config, colors, size)
        is WidgetContent.Qr -> views.bindQr(context, content, config, colors, size)
        is WidgetContent.Stock -> views.bindStock(context, content, config, colors, size)
        is WidgetContent.Music -> views.bindMusic(context, kind, content, config, colors, size)
        is WidgetContent.Earbuds -> views.bindEarbuds(context, content, colors, size)
        is WidgetContent.Dice -> views.bindDice(context, content, colors, size, area)
        is WidgetContent.Plain -> when (kind) {
            WidgetKind.THREE_DAYS -> views.bindThreeDays(context, colors, size)
            WidgetKind.SOUND_MODES -> views.bindSoundModes(context, colors, size)
            WidgetKind.SOUND_SWITCH -> views.bindSoundSwitch(context, colors, size)
            WidgetKind.VOLUME -> views.bindVolume(context, colors, size)
            WidgetKind.GAUGES -> views.bindGauges(context, colors, size)
            WidgetKind.BATTERY_RING -> views.bindBatteryRing(context, config, colors, size)
            WidgetKind.BATTERY_LEVEL -> views.bindBatteryLevel(context, config, colors, size)
            WidgetKind.YEAR -> views.bindYear(context, config, colors, size)
            WidgetKind.MOON -> views.bindMoon(context, colors, area)
            WidgetKind.TORCH -> views.bindTorch(context, colors, size, area)
            WidgetKind.LOCK -> views.bindLock(context, colors, size)
            WidgetKind.BUTTONS -> views.bindButtons(context, colors, size)
            WidgetKind.SEARCH_BAR -> views.bindSearchBar(context, colors, size)
            else -> views.bindMonth(context, config, colors, size)
        }
    }
    return views
}

/**
 * Lets the launcher switch between [sizes] by itself, for example on rotation. [bindClicks] adds
 * what only works on the home screen.
 */
fun renderForSizes(
    context: Context,
    kind: WidgetKind,
    config: WidgetConfig,
    sizes: List<SizeF>,
    bindClicks: RemoteViews.() -> Unit = {},
): RemoteViews = RemoteViews(
    sizes.distinct().take(MAX_SIZES).associateWith { size ->
        render(context, kind, config, size).apply(bindClicks)
    },
)

/** RemoteViews rejects maps with more entries than this. */
private const val MAX_SIZES = 16

/** The space in dp that content can use without leaving the shape. */
internal class ContentArea(val width: Float, val height: Float, val isRound: Boolean) {
    val diameter get() = min(width, height)

    companion object {
        fun of(shape: WidgetShape, size: SizeF): ContentArea {
            if (shape == WidgetShape.ROUNDED_RECTANGLE) {
                val padding = 0.05f * min(size.width, size.height)
                return ContentArea(
                    width = size.width - 2 * padding,
                    height = size.height - 2 * padding,
                    isRound = false,
                )
            }
            val diameter = 0.96f * shape.innerDiameter * min(size.width, size.height)
            return ContentArea(diameter, diameter, isRound = true)
        }
    }
}

internal fun RemoteViews.setText(id: Int, text: String, sizeDp: Float, @ColorRes color: Int) {
    setTextViewText(id, text)
    setTextViewTextSize(id, COMPLEX_UNIT_DIP, sizeDp)
    setColor(id, "setTextColor", color)
}

internal fun RemoteViews.show(id: Int, visible: Boolean) =
    setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)

internal fun px(context: Context, dp: Float): Int =
    (dp * context.resources.displayMetrics.density).roundToInt()

/** RemoteViews only takes pixels here. */
internal fun RemoteViews.setPadding(
    context: Context, id: Int, start: Float, top: Float, end: Float, bottom: Float,
) {
    setViewPadding(id, px(context, start), px(context, top), px(context, end), px(context, bottom))
}

internal fun cornerRadius(config: WidgetConfig, size: SizeF): Float =
    min(config.cornerRadiusDp.toFloat(), min(size.width, size.height) / 2)

/** Two fixed resolutions, so that a widget with many sizes stays far below the bitmap limit. */
internal fun shapeSidePx(context: Context, size: SizeF): Int {
    val sidePx = min(size.width, size.height) * context.resources.displayMetrics.density
    return if (sidePx <= 360) 360 else 720
}

/**
 * Clips a scrolling list to the corners of the widget. Returns the padding in dp that keeps its
 * content out of them.
 */
internal fun RemoteViews.bindRoundedBody(id: Int, config: WidgetConfig, size: SizeF): Float {
    val radius = cornerRadius(config, size)
    setViewOutlinePreferredRadius(id, radius, COMPLEX_UNIT_DIP)
    return maxOf(12f, 0.3f * radius)
}

/** Shows layout/widget_message in [width] x [height] dp, or hides it if [message] is null. */
internal fun RemoteViews.bindMessage(
    context: Context,
    @DrawableRes icon: Int,
    @StringRes message: Int?,
    width: Float,
    height: Float,
    colors: PaletteColors,
) {
    show(R.id.widget_message, message != null)
    if (message == null) return
    val textSize = min(width / 10f, height / 4.5f).coerceIn(9f, 18f)
    setText(R.id.widget_message_text, context.getString(message), textSize, colors.content)
    setViewLayoutWidth(R.id.widget_message_text, 0.9f * width, COMPLEX_UNIT_DIP)

    val iconId = R.id.widget_message_icon
    show(iconId, height >= 5.5f * textSize)
    setImageViewResource(iconId, icon)
    setViewLayoutWidth(iconId, 1.8f * textSize, COMPLEX_UNIT_DIP)
    setViewLayoutHeight(iconId, 1.8f * textSize, COMPLEX_UNIT_DIP)
    setColorStateList(iconId, "setImageTintList", colors.highlight)
}

private fun RemoteViews.bindBackground(
    context: Context,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
) {
    val bitmap = config.shape.bitmap(shapeSidePx(context, size))
    if (bitmap != null) {
        setImageViewBitmap(R.id.widget_shape, bitmap)
        setViewOutlinePreferredRadius(R.id.widget_shape, 0f, COMPLEX_UNIT_DIP)
    } else {
        setImageViewResource(R.id.widget_shape, R.drawable.widget_solid)
        setViewOutlinePreferredRadius(R.id.widget_shape, cornerRadius(config, size), COMPLEX_UNIT_DIP)
    }
    setColorStateList(R.id.widget_shape, "setImageTintList", colors.container)
    val alpha = config.backgroundOpacity * 255 / 100
    setInt(R.id.widget_shape, "setImageAlpha", alpha)

    // What the launcher shows of the widget while an app opens from it or closes into it, see
    // layout/widget_box. Inside of a shape it is a circle that the shape hides at the end. The pill is
    // much longer than such a circle, and both would be seen at once, so it has a box of its own.
    val box = android.R.id.background
    val isPill = config.shape == WidgetShape.PILL && alpha == 255
    val side = min(size.width, size.height) * if (isPill) PILL_BOX else 0.98f * config.shape.innerDiameter
    val horizontal = if (bitmap == null) 0f else (size.width - side) / 2
    val vertical = if (bitmap == null) 0f else (size.height - side) / 2
    setViewLayoutMargin(box, RemoteViews.MARGIN_LEFT, horizontal, COMPLEX_UNIT_DIP)
    setViewLayoutMargin(box, RemoteViews.MARGIN_RIGHT, horizontal, COMPLEX_UNIT_DIP)
    setViewLayoutMargin(box, RemoteViews.MARGIN_TOP, vertical, COMPLEX_UNIT_DIP)
    setViewLayoutMargin(box, RemoteViews.MARGIN_BOTTOM, vertical, COMPLEX_UNIT_DIP)
    val radius = when {
        isPill -> 0f // The drawable has the corners.
        bitmap == null -> cornerRadius(config, size)
        else -> side / 2
    }
    setViewOutlinePreferredRadius(box, radius, COMPLEX_UNIT_DIP)
    if (isPill) {
        val drawable = when {
            side <= 150 -> R.drawable.widget_box_pill_small
            side <= 220 -> R.drawable.widget_box_pill_medium
            else -> R.drawable.widget_box_pill_large
        }
        setInt(box, "setBackgroundResource", drawable)
    } else {
        // The tint replaces the white, but not how opaque it is.
        setInt(box, "setBackgroundColor", Color.argb(alpha, 255, 255, 255))
    }
    setBoxColor(colors.container)
}

/** The side of the largest box with the corners of drawable/widget_box_pill_medium inside of the pill. */
private const val PILL_BOX = 0.95f

/** The color of the widget behind everything else. */
internal fun RemoteViews.setBoxColor(@ColorRes color: Int) =
    setColorStateList(android.R.id.background, "setBackgroundTintList", color)

/** The AnalogClock in layout/widget_part_analog, which the launcher keeps running. */
internal fun RemoteViews.bindAnalogClock(
    context: Context,
    content: WidgetContent.Clock,
    colors: PaletteColors,
    hands: Hands,
    @ColorRes hourColor: Int,
    @ColorRes minuteColor: Int,
    @ColorRes secondColor: Int,
    hasMarkers: Boolean,
) {
    val id = R.id.widget_analog_clock

    fun icon(drawable: Int) = Icon.createWithResource(context, drawable)

    // Tints first: the clock only redraws itself when a drawable is set.
    setColorStateList(id, "setDialTintList", colors.contentVariant)
    setColorStateList(id, "setHourHandTintList", hourColor)
    setColorStateList(id, "setMinuteHandTintList", minuteColor)
    setColorStateList(id, "setSecondHandTintList", secondColor)
    setIcon(id, "setDial", icon(if (hasMarkers) R.drawable.clock_dial_dots else R.drawable.clock_dial_empty))
    setIcon(id, "setHourHand", icon(hands.hour))
    setIcon(id, "setMinuteHand", icon(hands.minute))
    // Null rather than an invisible hand: without one the view only wakes up once a minute.
    setIcon(
        id,
        "setSecondHand",
        if (content.showSecondHand) icon(R.drawable.clock_hand_second) else null,
    )
}

/**
 * TextClock picks one of its two formats from the system setting, so to force a format both have
 * to be the same.
 */
private fun RemoteViews.setHourFormat(id: Int, format: HourFormat, suffix: String = "") {
    setCharSequence(id, "setFormat12Hour", (if (format == HourFormat.H24) "HH" else "hh") + suffix)
    setCharSequence(id, "setFormat24Hour", (if (format == HourFormat.H12) "hh" else "HH") + suffix)
}

/**
 * All four digits, made narrow by textScaleX, and the date below them. The font can only be one of the
 * phone: launchers don't load the fonts of an app into its widgets.
 */
private fun RemoteViews.bindTallClock(
    content: WidgetContent.DigitalClock,
    colors: PaletteColors,
    area: ContentArea,
) {
    val fill = if (area.isRound) 0.9f else 0.98f
    // In a low widget the date would be too small to read.
    val hasDate = area.height >= 80f
    val timeWidth = TALL_SCALE_X * textWidthEm("0000")
    val lineHeight = lineHeightEm()
    val textSize = fill * min(
        area.width / timeWidth, area.height / (lineHeight + if (hasDate) 0.18f - TALL_DATE_OVERLAP else 0f),
    )
    val time = R.id.widget_tall_time
    setTextViewTextSize(time, COMPLEX_UNIT_DIP, textSize)
    setHourFormat(time, content.hourFormat, suffix = "mm")
    setColor(time, "setTextColor", colors.highlight)

    val date = R.id.widget_tall_date
    show(date, hasDate)
    val dateWidth = 0.9f * textSize * timeWidth
    val dateSize = min(0.12f * textSize, dateWidth / (widestWeekdayEm("d EEEE") + 1.6f))
    setTextViewTextSize(date, COMPLEX_UNIT_DIP, dateSize)
    // Below the digits there is room for the lower parts of letters, which digits don't have.
    setViewLayoutMargin(date, RemoteViews.MARGIN_TOP, -TALL_DATE_OVERLAP * textSize, COMPLEX_UNIT_DIP)
    setColor(date, "setTextColor", colors.container)
    setColorStateList(date, "setBackgroundTintList", colors.highlight)
}

/** The textScaleX in widget_tall_clock. */
private const val TALL_SCALE_X = 0.5f
private const val TALL_DATE_OVERLAP = 0.1f

/** Behind the digits: two for the hours, and two for the minutes in the same row or the next one. */
private val DIGIT_TILES = listOf(
    R.id.widget_shape_tile1 to WidgetShape.COOKIE_9,
    R.id.widget_shape_tile2 to WidgetShape.CIRCLE,
    R.id.widget_shape_tile3 to WidgetShape.SQUARE,
    R.id.widget_shape_tile4 to WidgetShape.CLOVER_4,
    R.id.widget_shape_minute_tile1 to WidgetShape.SQUARE,
    R.id.widget_shape_minute_tile2 to WidgetShape.CLOVER_4,
)
private const val TILE_PX = 240

/**
 * Hours above minutes, or all in one line if the widget is wide. The shapes always stay the same, and a
 * TextClock in front of them has just enough space between its digits to put each one on a shape.
 */
private fun RemoteViews.bindShapeClock(
    content: WidgetContent.DigitalClock,
    colors: PaletteColors,
    area: ContentArea,
) {
    val isOneLine = !area.isRound && area.width > 1.9f * area.height
    val columns = if (isOneLine) 4 else 2
    val rows = if (isOneLine) 1 else 2
    // The corners of the shapes stick out farther than text does.
    val fill = if (area.isRound) 0.88f else 0.98f
    val gapShare = 0.06f
    val side = fill * min(
        area.width / (columns + (columns - 1) * gapShare), area.height / (rows + (rows - 1) * gapShare),
    )
    val gap = gapShare * side
    val textSize = 0.7f * side
    val spacing = (side + gap) / textSize - digitWidthEm()

    show(R.id.widget_shape_minutes_row, !isOneLine)
    setViewLayoutMargin(R.id.widget_shape_minutes_row, RemoteViews.MARGIN_TOP, gap, COMPLEX_UNIT_DIP)
    DIGIT_TILES.forEachIndexed { index, (id, shape) ->
        show(id, isOneLine || index !in 2..3)
        setImageViewBitmap(id, shape.bitmap(TILE_PX))
        setViewLayoutWidth(id, side, COMPLEX_UNIT_DIP)
        setViewLayoutHeight(id, side, COMPLEX_UNIT_DIP)
        setViewLayoutMargin(
            id, RemoteViews.MARGIN_START, if (index % 2 == 0 && index != 2) 0f else gap, COMPLEX_UNIT_DIP,
        )
        val isStrong = index == 0 || index == 3 || index == 5
        setColorStateList(id, "setImageTintList", if (isStrong) colors.highlight else colors.accent)
    }
    for (id in listOf(R.id.widget_shape_hours, R.id.widget_shape_minutes)) {
        setTextViewTextSize(id, COMPLEX_UNIT_DIP, textSize)
        setFloat(id, "setLetterSpacing", spacing)
        setColor(id, "setTextColor", colors.container)
    }
    setHourFormat(R.id.widget_shape_hours, content.hourFormat, if (isOneLine) "mm" else "")
}

private fun RemoteViews.bindDate(
    content: WidgetContent.Date,
    colors: PaletteColors,
    area: ContentArea,
) {
    val format = content.weekdayStyle.format
    val daySize = min(area.width / 1.5f, area.height / 1.6f)
    // The weekday sits above the center, where a round shape is already narrower.
    val weekdayWidth = area.width * if (area.isRound) 0.74f else 0.92f
    val weekdaySize = min(0.36f * daySize, weekdayWidth / widestWeekdayEm(format))

    setTextViewTextSize(R.id.widget_weekday, COMPLEX_UNIT_DIP, weekdaySize)
    setTextViewTextSize(R.id.widget_day, COMPLEX_UNIT_DIP, daySize)
    setViewLayoutMargin(
        R.id.widget_day, RemoteViews.MARGIN_TOP, -0.2f * daySize, COMPLEX_UNIT_DIP,
    )
    setCharSequence(R.id.widget_weekday, "setFormat12Hour", format)
    setCharSequence(R.id.widget_weekday, "setFormat24Hour", format)
    setColor(R.id.widget_weekday, "setTextColor", colors.highlight)
    setColor(R.id.widget_day, "setTextColor", colors.content)
}

/** Width of the longest weekday in the current language, so the text size is the same every day. */
internal fun widestWeekdayEm(format: String): Float {
    val day = GregorianCalendar()
    return (0 until 7).maxOf {
        day.add(Calendar.DAY_OF_YEAR, 1)
        textWidthEm(DateFormat.format(format, day).toString())
    }
}

/** The same for a date that has the name of the month in it. */
internal fun widestDateEm(format: String): Float {
    val day = GregorianCalendar(2028, Calendar.JANUARY, 28)
    return (0 until 12).maxOf {
        day.set(Calendar.MONTH, it)
        textWidthEm(DateFormat.format(format, day).toString())
    }
}

internal fun textPaint() = Paint().apply {
    textSize = 100f
    typeface = Typeface.create(Typeface.DEFAULT, 600, false)
}

/** All digits are equally wide because of the font feature "tnum". */
private fun digitWidthEm(): Float =
    textPaint().apply { fontFeatureSettings = "tnum" }.measureText("0") / 100f

/** Height of a line without the font padding, at a text size of 1. */
private fun lineHeightEm(): Float = textPaint().fontMetrics.run { descent - ascent } / 100f

/** Width of a single line of [text] in the style WidgetText, at a text size of 1. */
internal fun textWidthEm(text: String): Float {
    // Some phones have a wider font of their own in widgets.
    return (1.04f * textPaint().measureText(text) / 100f).coerceAtLeast(0.1f)
}
