package com.example.widgets_app.widget

import android.content.Context
import android.graphics.Typeface
import android.os.SystemClock
import android.text.format.DateUtils
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.annotation.LayoutRes
import com.example.widgets_app.R
import kotlin.math.min

/** What the widgets show, also when nothing is playing or the app isn't allowed to know it. */
private class MusicView(context: Context, content: WidgetContent.Music) {
    val track = if (content.isSample) Music.sample(context) else Music.read(context)
    private val hasAccess = content.isSample || Music.hasAccess(context)
    val isPlaying = track?.isPlaying ?: (!content.isSample && Music.isPlaying(context))
    val title: String = track?.title ?: context.getString(
        if (hasAccess) R.string.music_none else R.string.music_locked,
    )
    val artist: String = track?.artist ?: context.getString(
        if (hasAccess) R.string.music_none_hint else R.string.music_locked_hint,
    )
    val previousLabel = context.getString(R.string.music_previous)
    val playLabel = context.getString(if (isPlaying) R.string.music_pause else R.string.music_play)
    val nextLabel = context.getString(R.string.music_next)
}

internal fun RemoteViews.bindMusic(
    context: Context,
    kind: WidgetKind,
    content: WidgetContent.Music,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
) {
    val stage = Stage(context, this, size)
    val music = MusicView(context, content)
    when (kind) {
        WidgetKind.MUSIC_PILL -> stage.musicPill(music, colors)
        WidgetKind.MUSIC_CARD -> stage.musicCard(context, music, colors)
        WidgetKind.MUSIC_DISC -> stage.musicDisc(music, config, colors)
        WidgetKind.MUSIC_WAVE -> stage.musicWave(context, music, cornerRadius(config, size), colors)
        else -> {
            stage.musicPhoto(context, music, config, colors)
            // There is no text with it.
            setContentDescription(R.id.widget_root, music.track?.run { "$title, $artist" })
        }
    }
}

/** The picture of the album, or a note if there is none. */
private fun Stage.art(box: Box, music: MusicView, colors: PaletteColors, radius: Float) {
    val art = music.track?.art
    if (art != null) {
        photo(box, art, radius)
    } else {
        fill(box, radius, colors.contentVariant, PALE)
        val side = 0.5f * min(box.width, box.height)
        icon(Box.square(box.centerX, box.centerY, side), R.drawable.ic_music, colors.highlight)
    }
}

private fun Stage.previous(box: Box, music: MusicView, colors: PaletteColors) =
    skip(box, R.drawable.ic_skip_previous, music.previousLabel, colors)

private fun Stage.next(box: Box, music: MusicView, colors: PaletteColors) =
    skip(box, R.drawable.ic_skip_next, music.nextLabel, colors)

private fun Stage.skip(box: Box, @DrawableRes icon: Int, label: String, colors: PaletteColors) {
    shape(box, WidgetShape.CIRCLE, colors.contentVariant, PALE)
    icon(Box.square(box.centerX, box.centerY, 0.5f * box.width), icon, colors.content)
    tap(box, label)
}

/** Round, or longer than high. Its icon changes smoothly, see layout/widget_part_play. */
private fun Stage.play(
    box: Box,
    music: MusicView,
    colors: PaletteColors,
    @LayoutRes layout: Int = R.layout.widget_part_play,
) {
    if (box.width > box.height) fill(box, box.height, colors.highlight)
    else shape(box, WidgetShape.COOKIE_12, colors.highlight)
    add(layout, box, R.id.widget_music_play_area, stableId = PLAY_ID) {
        val id = R.id.widget_music_play
        setViewLayoutWidth(id, min(box.width, box.height), COMPLEX_UNIT_DIP)
        setCompoundButtonChecked(id, music.isPlaying)
        setColorStateList(id, "setBackgroundTintList", colors.onHighlight)
        setContentDescription(id, music.playLabel)
    }
}

/**
 * Round while it waits, and less round while it plays. The [box] is one and a half times as wide as high, as
 * the pictures in layout/widget_part_play_wide are.
 */
private fun Stage.widePlay(box: Box, music: MusicView, colors: PaletteColors) =
    add(R.layout.widget_part_play_wide, box, R.id.widget_music_play_area, stableId = PLAY_ID) {
        val id = R.id.widget_music_play
        setCompoundButtonChecked(id, music.isPlaying)
        setColorStateList(id, "setBackgroundTintList", colors.highlight)
        setColorStateList(id, "setForegroundTintList", colors.onHighlight)
        setContentDescription(id, music.playLabel)
    }

private const val PLAY_ID = 1

/** The bar between the time that has passed and the length, all of it in one line. */
private fun Stage.progress(context: Context, box: Box, music: MusicView, colors: PaletteColors, textSize: Float) {
    val track = music.track
    val now = SystemClock.elapsedRealtime()
    val position = track?.positionAt(now) ?: 0
    val duration = track?.duration ?: 0
    // Radio stations have no end.
    val isEndless = track != null && duration == 0L
    val total = DateUtils.formatElapsedTime(duration / 1000)
    // As wide as the longer one, so that the bar stays where it is.
    val widest = if (isEndless) "0:00:00" else total.replace(Regex("[0-9]"), "0")
    val hasTimes = track != null && textSize >= MIN_TIME
    val timeWidth = if (hasTimes) 1.05f * textWidthEm(widest) * textSize else 0f
    val gap = if (hasTimes) 0.7f * textSize else 0f
    if (hasTimes) {
        time(Box(box.x, box.y, timeWidth, box.height), track, position, now, colors, textSize)
    }
    if (hasTimes && !isEndless) {
        add(
            R.layout.widget_part_timer_end,
            Box(box.x + box.width - timeWidth, box.y, timeWidth, box.height),
        ) {
            setText(R.id.widget_part, total, textSize, colors.contentVariant)
        }
    }
    if (isEndless) return
    val high = (0.42f * textSize).coerceIn(4f, 7f)
    val bar = Box(
        box.x + timeWidth + gap, box.centerY - high / 2, box.width - 2 * (timeWidth + gap), high,
    )
    progressBar(
        context, bar,
        share = if (duration > 0) position / duration.toFloat() else 0f,
        secondsLeft = if (track?.isPlaying == true) (duration - position) / 1_000.0 / track.speed else null,
        colors.highlight, colors.contentVariant,
    )
    // Higher than the bar, which is too thin for a finger.
    if (track?.canSeek == true) {
        add(R.layout.widget_part_seek, Box(bar.x, box.y - SEEK_MARGIN, bar.width, box.height + 2 * SEEK_MARGIN)) {}
    }
}

/** The smallest text in dp that can be read. */
private const val MIN_TIME = 8f
private const val SEEK_MARGIN = 5f

/** Counts by itself while the music plays, without any update of the widget. */
private fun Stage.time(
    box: Box, track: Track, position: Long, now: Long, colors: PaletteColors, textSize: Float,
) = add(R.layout.widget_part_timer_start, box) {
    setText(R.id.widget_part, "", textSize, colors.contentVariant)
    setTime(R.id.widget_part, "%s", track, position, now)
}

/** Writes the time into a Chronometer. The [format] has a place for it. */
private fun RemoteViews.setTime(id: Int, format: String, track: Track, position: Long, now: Long) {
    // First, because only a new start makes a paused Chronometer draw its text again.
    setString(id, "setFormat", format)
    setChronometer(id, now - position, format, track.isPlaying)
    if (track.isPlaying) return
    // Not left to the Chronometer, which would show how long ago it began when the launcher draws it again.
    setTextViewText(id, format.format(DateUtils.formatElapsedTime(position / 1_000)))
}

private fun Stage.musicPill(music: MusicView, colors: PaletteColors) {
    val high = min(min(height, 100f), 0.27f * width)
    val padding = 0.14f * high
    val art = high - 2 * padding
    val button = 0.5f * high
    val gap = 0.12f * button
    val middle = height / 2
    // A narrow widget keeps the buttons.
    val hasArt = width >= 200f
    val hasTexts = width >= 260f
    val buttons = 3.3f * button + 2 * gap
    val end = if (hasArt) width - 1.3f * padding else (width + buttons) / 2
    if (hasArt) art(Box(padding, middle - art / 2, art, art), music, colors, art)
    if (hasTexts) {
        val x = padding + art + 0.8f * padding
        val space = end - buttons - 0.6f * padding - x
        val title = text(
            Box(x, middle - 0.32f * high, space, 0.32f * high), music.title, 0.23f * high, colors.content,
            isCentered = false,
        )
        text(
            Box(x, middle + 0.02f * high, space, 0.26f * high), music.artist, min(0.17f * high, title),
            colors.contentVariant, isCentered = false,
        )
    }
    val start = if (hasTexts || !hasArt) end - buttons else (padding + art + end - buttons) / 2
    previous(Box.square(start + button / 2, middle, button), music, colors)
    play(Box.square(start + 1.65f * button + gap, middle, 1.3f * button), music, colors)
    next(Box.square(start + 2.8f * button + 2 * gap, middle, button), music, colors)
}

private fun Stage.musicCard(context: Context, music: MusicView, colors: PaletteColors) {
    val padding = 0.09f * min(width, height)
    // A low widget only has room for the bar next to the picture.
    val isLow = height < 150f
    val art = min((if (isLow) 0.46f else 0.36f) * height, 0.4f * width)
    val x = padding + art + 0.9f * padding
    val space = width - x - 1.2f * padding
    val textSize = if (isLow) 0.2f * art else (0.06f * height).coerceIn(10f, 15f)
    art(Box(padding, padding, art, art), music, colors, 0.28f * art)
    val texts = if (isLow) 0.72f * art else art
    val title = text(
        Box(x, padding + 0.08f * texts, space, 0.46f * texts), music.title, 0.32f * texts, colors.content,
        isCentered = false,
    )
    // Never larger than a long title, which is made smaller until it fits.
    text(
        Box(x, padding + 0.54f * texts, space, 0.34f * texts), music.artist, min(0.23f * texts, 0.85f * title),
        colors.contentVariant, isCentered = false,
    )
    val line = 1.3f * textSize
    var top = padding + art
    if (isLow) {
        progress(context, Box(x, top - line, space, line), music, colors, textSize)
        top += padding
    } else {
        progress(context, Box(padding, top + 0.7f * padding, width - 2 * padding, line), music, colors, textSize)
        top += line + 1.4f * padding
    }

    val row = Box(padding, top, width - 2 * padding, height - top - padding)
    val button = min(row.height, 0.24f * row.width)
    previous(Box.square(row.x + button / 2, row.centerY, button), music, colors)
    val between = row.width - 2 * button - 2 * padding
    play(
        Box(row.x + button + padding, row.centerY - button / 2, maxOf(between, button), button), music, colors,
    )
    next(Box.square(row.x + row.width - button / 2, row.centerY, button), music, colors)
}

/** All places are measured from the picture that this widget was made after. */
private fun Stage.musicPhoto(context: Context, music: MusicView, config: WidgetConfig, colors: PaletteColors) {
    val side = min(width, height)
    val margin = 0.062f * side
    val picture = Box(margin, margin, width - 2 * margin, 0.406f * height)
    val large = music.track?.large
    if (large != null) photo(picture, large, picture.height) else art(picture, music, colors, picture.height)

    val row = 0.631f * height
    val play = 0.196f * side
    val step = 0.223f * side
    play(Box.square(width / 2, row, play), music, colors, R.layout.widget_part_play_outline)
    // Larger than the circles, which are small for a finger.
    val space = width / 2 - play / 2 - margin
    val top = row - 0.1f * height
    val skips = listOf(
        Triple(-1, R.drawable.ic_skip_previous_outline, music.previousLabel),
        Triple(1, R.drawable.ic_skip_next_outline, music.nextLabel),
    )
    for ((direction, icon, label) in skips) {
        val x = width / 2 + direction * step
        shape(Box.square(x, row, 0.1525f * side), WidgetShape.CIRCLE, colors.accent)
        icon(Box.square(x, row, 0.077f * side), icon, colors.onAccent)
        tap(Box(if (direction < 0) margin else width - margin - space, top, space, 0.2f * height), label)
    }

    val track = music.track
    val textSize = (0.067f * side).coerceAtLeast(9.5f)
    val line = Box(margin, 0.922f * height - 0.65f * textSize, width - 2 * margin, 1.3f * textSize)
    val length = width - 0.224f * side
    val x = (width - length) / 2
    val y = 0.813f * height
    if (track == null) {
        text(line, music.title, textSize, colors.content)
        return
    }
    val now = SystemClock.elapsedRealtime()
    val position = track.positionAt(now)
    timeAndLength(line, track, position, now, colors, textSize)
    if (track.duration == 0L) {
        endlessWave(context, x, y, length, colors.past)
        return
    }
    val share = position / track.duration.toFloat()
    val secondsLeft = if (track.isPlaying) (track.duration - position) / 1_000.0 / track.speed else null
    waveBar(context, x, y, length, share, secondsLeft, colors, isWavy = config.backgroundOpacity == 100)
    if (track.canSeek) {
        val high = 0.145f * height
        add(R.layout.widget_part_seek, Box(x, y - high / 2, length, high)) {}
    }
}

/** Such as "2:05 / 3:24" in the middle of the [box]. */
private fun Stage.timeAndLength(
    box: Box, track: Track, position: Long, now: Long, colors: PaletteColors, textSize: Float,
) {
    val zero = DateUtils.formatElapsedTime(0).take(1)
    // Both begin with a zero before ten minutes. The app can't see when the time gets there.
    val isShort = track.duration in 1 until 600_000
    val total = DateUtils.formatElapsedTime(track.duration / 1_000).drop(if (isShort) 1 else 0)
    val format = if (track.duration > 0) "%s / $total" else "%s"
    val longest = (if (track.duration > 0) track.duration else position) / 1_000
    val widest = format.format(DateUtils.formatElapsedTime(longest).drop(if (isShort) 1 else 0))
    val paint = textPaint().apply { typeface = Typeface.create(Typeface.SANS_SERIF, 500, false) }
    fun widthOf(text: String) = paint.measureText(text) / paint.textSize * textSize

    // Longer than the text, but only at its end.
    val text = widthOf(widest)
    val start = box.centerX - text / 2
    add(R.layout.widget_part_times, Box(start, box.y, text + textSize, box.height)) {
        setViewOutlinePreferredRadius(R.id.widget_part, 0f, COMPLEX_UNIT_DIP)
        val id = R.id.widget_part_time
        setViewLayoutMargin(id, RemoteViews.MARGIN_LEFT, if (isShort) -widthOf(zero) else 0f, COMPLEX_UNIT_DIP)
        setText(id, "", textSize, colors.content)
        setTime(id, format, track, position, now)
    }
}

/** The picture of the album fills the widget, and gets calm at the bottom, where everything else is. */
private fun Stage.musicWave(context: Context, music: MusicView, radius: Float, colors: PaletteColors) {
    // Next to each other in a wide widget, otherwise below each other.
    val isWide = width > 1.5f * height
    val side = if (isWide) min(1.45f * height, 0.5f * width) else min(width, height)
    val margin = 0.08f * side
    val space = width - 2 * margin
    val track = music.track
    val picture = track?.run { large ?: art }
    if (picture != null) {
        val all = Box(0f, 0f, width, height)
        photo(all, picture, radius)
        fill(all, radius, colors.container, drawable = R.drawable.music_scrim)
    } else if (!isWide) {
        val note = 0.24f * side
        icon(Box(width - margin - note, margin, note, note), R.drawable.ic_music, colors.highlight)
    }

    val button = 0.235f * side
    val gap = 0.035f * side
    val sliderSpace = if (track != null) 0.17f * side else 0f
    val play = 1.5f * button
    val skip = if (isWide) 0.9f * button else (space - play - 2 * gap) / 2
    val end = width - margin
    val row = height - margin - button / 2 - if (isWide) sliderSpace else 0f
    val playBox = Box(end - skip - gap - play, row - button / 2, play, button)
    widePlay(playBox, music, colors)
    val skips = listOf(
        Triple(playBox.x - gap - skip, R.drawable.ic_skip_previous, music.previousLabel),
        Triple(end - skip, R.drawable.ic_skip_next, music.nextLabel),
    )
    for ((x, icon, label) in skips) {
        val box = Box(x, playBox.y, skip, button)
        fill(box, button, colors.content, PALE)
        icon(Box.square(box.centerX, box.centerY, 0.5f * button), icon, colors.content)
        tap(box, label)
    }

    if (track != null) {
        val y = if (isWide) height - margin - 0.3f * sliderSpace else playBox.y - 0.5f * sliderSpace
        val hasEnd = track.duration > 0
        val position = track.positionAt(SystemClock.elapsedRealtime())
        waveSlider(
            context, margin, y, space,
            share = if (hasEnd) position / track.duration.toFloat() else null,
            secondsLeft = if (hasEnd && track.isPlaying) (track.duration - position) / 1_000.0 / track.speed else null,
            colors,
        )
        if (track.canSeek) {
            add(R.layout.widget_part_seek, Box(margin, y - 0.08f * side, space, 0.16f * side)) {}
        }
    }

    val titleSize = (0.092f * side).coerceAtLeast(MIN_TITLE)
    val hintSize = 0.07f * side
    // Only what to do as long as there is no track, and not who sings it.
    val hasHint = track == null && hintSize >= MIN_HINT
    val textSpace = if (isWide) playBox.x - 2 * gap - skip - margin else space
    val title = 1.3f * titleSize
    val hint = if (hasHint) 1.3f * hintSize else 0f
    val bottom = if (isWide) row + (title + hint) / 2
    else playBox.y - if (track != null) sliderSpace else 1.5f * gap
    // A long title is cut off rather than made so small that it doesn't look like one.
    val size = text(
        Box(margin, bottom - hint - title, textSpace, title), music.title, titleSize, colors.content,
        isCentered = false, minSize = 0.85f * titleSize,
    )
    if (hasHint) text(
        Box(margin, bottom - hint, textSpace, hint), music.artist, min(hintSize, 0.9f * size),
        colors.contentVariant, isCentered = false, minSize = 0.85f * hintSize,
    )
}

/** The smallest sizes in dp on a picture. */
private const val MIN_TITLE = 11f
private const val MIN_HINT = 9f

private fun Stage.musicDisc(music: MusicView, config: WidgetConfig, colors: PaletteColors) {
    val shape = config.shape.takeIf { it != WidgetShape.ROUNDED_RECTANGLE } ?: WidgetShape.CIRCLE
    val side = min(width, height)
    val disc = Box.square(width / 2, height / 2, 0.9f * side)
    val art = music.track?.art
    if (art != null) {
        mask(disc, Music.shaped(art, shape))
    } else {
        // Like the grooves of a record.
        for (scale in listOf(1f, 0.78f, 0.56f)) {
            shape(Box.square(disc.centerX, disc.centerY, scale * disc.width), shape, colors.contentVariant, PALE)
        }
        icon(Box.square(disc.centerX, disc.centerY, 0.24f * side), R.drawable.ic_music, colors.highlight)
    }
    val button = 0.3f * side
    val left = Box.square(width / 2 - 0.35f * side, height / 2 + 0.35f * side, button)
    play(left, music, colors)
    val right = Box.square(width / 2 + 0.35f * side, height / 2 - 0.35f * side, 0.85f * button)
    shape(right, WidgetShape.CIRCLE, colors.muted)
    icon(Box.square(right.centerX, right.centerY, 0.5f * right.width), R.drawable.ic_skip_next, colors.container)
    tap(right, music.nextLabel)
}
