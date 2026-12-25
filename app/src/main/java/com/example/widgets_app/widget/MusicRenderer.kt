package com.example.widgets_app.widget

import android.content.Context
import android.os.SystemClock
import android.text.format.DateUtils
import android.widget.RemoteViews
import android.util.SizeF
import com.example.widgets_app.R
import kotlin.math.min

/** What the widgets show, also when nothing is playing or the app isn't allowed to know it. */
private class MusicView(context: Context, content: WidgetContent.Music) {
    val track = if (content.isSample) Music.sample(context) else Music.read(context)
    private val hasAccess = content.isSample || Music.hasAccess(context)
    val isPlaying = track?.isPlaying ?: (!hasAccess && Music.isActive(context))
    val title: String = track?.title ?: context.getString(
        if (hasAccess) R.string.music_none else R.string.music_locked,
    )
    val artist: String = track?.artist ?: context.getString(
        if (hasAccess) R.string.music_none_hint else R.string.music_locked_hint,
    )
    val playIcon = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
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
        WidgetKind.MUSIC_CARD -> stage.musicCard(music, colors)
        WidgetKind.MUSIC_DISC -> stage.musicDisc(music, config, colors)
        else -> stage.musicPhoto(music, colors)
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

private fun Stage.previous(box: Box, music: MusicView, colors: PaletteColors) {
    shape(box, WidgetShape.COOKIE_9, colors.contentVariant, PALE)
    icon(Box.square(box.centerX, box.centerY, 0.5f * box.width), R.drawable.ic_skip_previous, colors.content)
    tap(box, music.previousLabel)
}

private fun Stage.next(box: Box, music: MusicView, colors: PaletteColors) {
    shape(box, WidgetShape.COOKIE_9, colors.contentVariant, PALE)
    icon(Box.square(box.centerX, box.centerY, 0.5f * box.width), R.drawable.ic_skip_next, colors.content)
    tap(box, music.nextLabel)
}

/** Round, or longer than high. */
private fun Stage.play(box: Box, music: MusicView, colors: PaletteColors) {
    if (box.width > box.height) fill(box, box.height, colors.highlight)
    else shape(box, WidgetShape.COOKIE_12, colors.highlight)
    icon(Box.square(box.centerX, box.centerY, 0.52f * box.height), music.playIcon, colors.container)
    tap(box, music.playLabel)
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
        text(
            Box(x, middle - 0.32f * high, space, 0.32f * high), music.title, 0.23f * high, colors.content,
            isCentered = false,
        )
        text(
            Box(x, middle + 0.02f * high, space, 0.26f * high), music.artist, 0.17f * high,
            colors.contentVariant, isCentered = false,
        )
    }
    val start = if (hasTexts || !hasArt) end - buttons else (padding + art + end - buttons) / 2
    previous(Box.square(start + button / 2, middle, button), music, colors)
    play(Box.square(start + 1.65f * button + gap, middle, 1.3f * button), music, colors)
    next(Box.square(start + 2.8f * button + 2 * gap, middle, button), music, colors)
}

private fun Stage.musicCard(music: MusicView, colors: PaletteColors) {
    val padding = 0.09f * min(width, height)
    val art = min(0.44f * height, 0.4f * width)
    val x = 2 * padding + art
    val space = width - x - 1.2f * padding
    art(Box(padding, padding, art, art), music, colors, 0.28f * art)
    text(
        Box(x, padding, space, 0.42f * art), music.title, 0.27f * art, colors.content, isCentered = false,
    )
    text(
        Box(x, padding + 0.4f * art, space, 0.28f * art), music.artist, 0.19f * art, colors.contentVariant,
        isCentered = false,
    )
    time(Box(x, padding + 0.7f * art, space, 0.28f * art), music, colors, 0.18f * art)

    val top = 2 * padding + art
    val row = Box(padding, top, width - 2 * padding, height - top - padding)
    val button = min(row.height, 0.24f * row.width)
    previous(Box.square(row.x + button / 2, row.centerY, button), music, colors)
    val between = row.width - 2 * button - 2 * padding
    play(
        Box(row.x + button + padding, row.centerY - button / 2, maxOf(between, button), button), music, colors,
    )
    next(Box.square(row.x + row.width - button / 2, row.centerY, button), music, colors)
}

/** Counts by itself while the music plays, without any update of the widget. */
private fun Stage.time(box: Box, music: MusicView, colors: PaletteColors, textSize: Float) {
    val track = music.track ?: return
    if (textSize < 8f) return
    val total = if (track.duration > 0) DateUtils.formatElapsedTime(track.duration / 1000) else ""
    add(R.layout.widget_part_timer_start, box) {
        val id = R.id.widget_part
        setText(id, "", textSize, colors.highlight)
        // A paused track stays where it is, so its start is counted from now.
        val start = if (track.isPlaying) track.start else SystemClock.elapsedRealtime() - track.position
        val format = if (total.isEmpty()) null else "%s / $total"
        // First, because only a new start makes a paused Chronometer draw its text again.
        setString(id, "setFormat", format)
        setChronometer(id, start, format, track.isPlaying)
    }
}

private fun Stage.musicPhoto(music: MusicView, colors: PaletteColors) {
    val padding = 0.075f * min(width, height)
    val button = min(0.24f * height, (width - 4 * padding) / 3.4f)
    val hasTitle = height >= 140f
    val title = if (hasTitle) 0.13f * height else 0f
    val artHeight = height - 2.8f * padding - button - title
    art(Box(padding, padding, width - 2 * padding, artHeight), music, colors, 0.32f * artHeight)
    if (hasTitle) {
        text(
            Box(1.5f * padding, 1.2f * padding + artHeight, width - 3 * padding, title), music.title,
            0.085f * height, colors.content,
        )
    }
    val y = height - padding - button / 2
    val step = 1.2f * button + padding
    previous(Box.square(width / 2 - step, y, button), music, colors)
    play(Box.square(width / 2, y, 1.15f * button), music, colors)
    next(Box.square(width / 2 + step, y, button), music, colors)
}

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
    shape(right, WidgetShape.COOKIE_4, colors.muted)
    icon(Box.square(right.centerX, right.centerY, 0.5f * right.width), R.drawable.ic_skip_next, colors.container)
    tap(right, music.nextLabel)
}
