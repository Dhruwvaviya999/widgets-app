package com.example.widgets_app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.text.format.DateFormat
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.view.Gravity
import android.widget.RemoteViews
import androidx.annotation.StringRes
import com.example.widgets_app.R
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The photo to show at [now]: each [WidgetContent.Album.interval] and each tap goes on by one.
 * Null if the album is empty.
 */
internal fun WidgetContent.Album.photoAt(now: Instant, zone: ZoneId = ZoneId.systemDefault()): String? {
    if (photos.isEmpty()) return null
    val step = when (interval) {
        AlbumInterval.TAP -> 0
        AlbumInterval.QUARTER -> now.epochSecond / 900
        AlbumInterval.HOUR -> now.epochSecond / 3600
        AlbumInterval.DAY -> now.atZone(zone).toLocalDate().toEpochDay()
    }
    return photos[(step + taps).mod(photos.size)]
}

/** The photo cut out in the selected shape, which it replaces. Returns it, if there is one. */
internal fun RemoteViews.bindPhoto(
    context: Context,
    name: String?,
    @StringRes prompt: Int,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
    area: ContentArea,
): Bitmap? {
    // A rounded rectangle has the proportions of the widget, so there the launcher crops.
    val isRectangle = config.shape == WidgetShape.ROUNDED_RECTANGLE
    val photo = name?.let {
        if (isRectangle) PhotoStore.load(context, it)
        else PhotoStore.loadInShape(context, it, config.shape, shapeSidePx(context, size))
    }
    show(R.id.widget_shape, photo == null)
    show(R.id.widget_photo_shape, photo != null && !isRectangle)
    show(R.id.widget_photo_rectangle, photo != null && isRectangle)
    if (photo != null) {
        val id = if (isRectangle) R.id.widget_photo_rectangle else R.id.widget_photo_shape
        setImageViewBitmap(id, photo)
        setInt(id, "setImageAlpha", config.backgroundOpacity * 255 / 100)
        setViewOutlinePreferredRadius(
            R.id.widget_photo_rectangle, cornerRadius(config, size), COMPLEX_UNIT_DIP,
        )
    }
    bindMessage(
        context,
        R.drawable.ic_photo,
        if (photo == null) prompt else null,
        area.width * if (area.isRound) 0.9f else 1f,
        area.height,
        colors,
    )
    return photo
}

/** The time on a photo, which is only made as dark as the text needs it. */
internal fun RemoteViews.bindPhotoClock(
    context: Context,
    content: WidgetContent.PhotoClock,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
    area: ContentArea,
) {
    val photo = bindPhoto(context, content.photo, R.string.photo_choose, config, colors, size, area)
    val scrim = R.id.widget_photo_scrim
    val texts = R.id.widget_photo_texts
    show(texts, photo != null)
    show(scrim, photo != null && !area.isRound)
    if (photo == null) return

    val opacity = config.backgroundOpacity / 100f
    if (area.isRound) {
        val dim = photoDim(photo, 0.35f, 0.65f)
        setInt(R.id.widget_photo_shape, "setColorFilter", Color.argb(dim, 0f, 0f, 0f))
    } else {
        // Gets darker from the middle to the bottom, where the text is.
        val alpha = (photoDim(photo, 0.45f, 0.95f) / SCRIM_BEHIND_TEXT).coerceAtMost(1f)
        setInt(scrim, "setImageAlpha", (alpha * opacity * 255).roundToInt())
        setViewOutlinePreferredRadius(scrim, cornerRadius(config, size), COMPLEX_UNIT_DIP)
    }

    val padding = if (area.isRound) 0f else maxOf(12f, 0.45f * cornerRadius(config, size))
    setPadding(context, texts, padding, padding, padding, 0.8f * padding)
    setInt(texts, "setGravity", if (area.isRound) Gravity.CENTER else Gravity.BOTTOM or Gravity.START)

    val width = if (area.isRound) 0.94f * area.width else size.width - 2 * padding
    val height = if (area.isRound) area.height else size.height - 1.8f * padding
    val hasDate = height >= 56f
    val timeSize = min(
        width / textWidthEm("00:00"), height * if (hasDate) 0.45f else 0.8f,
    ).coerceAtMost(84f)
    // On a photo the light text of the dark mode is the readable one.
    val light = config.palette.colors(ColorMode.DARK)
    val time = R.id.widget_photo_time
    setTextViewTextSize(time, COMPLEX_UNIT_DIP, timeSize)
    setCharSequence(time, "setFormat12Hour", if (content.hourFormat == HourFormat.H24) "HH:mm" else "h:mm")
    setCharSequence(time, "setFormat24Hour", if (content.hourFormat == HourFormat.H12) "h:mm" else "HH:mm")
    setColor(time, "setTextColor", light.content)

    val date = R.id.widget_photo_date
    show(date, hasDate)
    val format = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEMMMd")
    setCharSequence(date, "setFormat12Hour", format)
    setCharSequence(date, "setFormat24Hour", format)
    setTextViewTextSize(date, COMPLEX_UNIT_DIP, (0.32f * timeSize).coerceIn(10f, 20f))
    setColor(date, "setTextColor", light.highlight)
}

/** How strong drawable/widget_photo_scrim is around the middle of the text. */
private const val SCRIM_BEHIND_TEXT = 0.75f

/** Dark enough for light text, on a scale up to 255. */
private const val MAX_BRIGHTNESS = 100f

/** How much black it takes to make light text readable between two heights of the photo. */
internal fun photoDim(photo: Bitmap, top: Float, bottom: Float): Float {
    val steps = 12
    var sum = 0f
    var count = 0
    for (row in 0 until steps) for (column in 0 until steps) {
        val y = ((top + (bottom - top) * row / steps) * photo.height).toInt()
        val x = ((column + 0.5f) / steps * photo.width).toInt()
        val color = photo.getPixel(x.coerceIn(0, photo.width - 1), y.coerceIn(0, photo.height - 1))
        if (Color.alpha(color) < 0x80) continue // Outside of the shape.
        sum += 0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color)
        count++
    }
    if (count == 0) return 0f
    return (1 - MAX_BRIGHTNESS / (sum / count).coerceAtLeast(1f)).coerceAtLeast(0.15f)
}
