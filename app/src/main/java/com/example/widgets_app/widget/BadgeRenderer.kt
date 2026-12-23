package com.example.widgets_app.widget

import android.content.Context
import android.graphics.Bitmap
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import com.example.widgets_app.R
import java.time.Instant
import kotlin.math.min

/** Sizes in dp of the parts of layout/widget_badge: a round badge, and texts next to it. */
internal class BadgeMetrics(size: SizeF) {
    val padding = 0.15f * min(size.height, 90f)
    val badge = min(min(size.height - 2 * padding, 0.35f * size.width), 84f)
    val textWidth = size.width - 3.2f * padding - badge
    val maxText = min(0.4f * size.height, 34f)
    /** There is no room for both the badge and a readable text. */
    val isNarrow = size.width < 130f
    /** To the left of a badge without texts. */
    val centeredStart = (size.width - badge) / 2
    /** For a text without a badge. */
    val fullWidth = size.width - 2 * padding
}

internal const val BADGE_PX = 240

internal fun RemoteViews.bindBadge(
    context: Context,
    colors: PaletteColors,
    metrics: BadgeMetrics,
    @DrawableRes icon: Int?,
    title: String?,
    subtitle: String? = null,
    end: String? = null,
    /** What stays in a narrow widget: the badge or the texts. */
    isBadgeImportant: Boolean = true,
) {
    val padding = metrics.padding
    val hasBadge = !metrics.isNarrow || isBadgeImportant
    val hasTexts = !metrics.isNarrow || !isBadgeImportant
    show(R.id.widget_badge, hasBadge)
    show(R.id.widget_badge_texts, hasTexts)
    val start = if (hasTexts) padding else metrics.centeredStart
    setPadding(context, R.id.widget_badge_body, start, 0f, padding, 0f)
    for (id in listOf(R.id.widget_badge, R.id.widget_badge_shape)) {
        setViewLayoutWidth(id, metrics.badge, COMPLEX_UNIT_DIP)
        setViewLayoutHeight(id, metrics.badge, COMPLEX_UNIT_DIP)
    }
    setImageViewBitmap(R.id.widget_badge_shape, WidgetShape.COOKIE_12.bitmap(BADGE_PX))
    setColorStateList(R.id.widget_badge_shape, "setImageTintList", colors.highlight)
    show(R.id.widget_badge_shape, true)

    show(R.id.widget_badge_icon, icon != null)
    if (icon != null) {
        setImageViewResource(R.id.widget_badge_icon, icon)
        setBadgeIconSize(0.54f * metrics.badge)
        setColorStateList(R.id.widget_badge_icon, "setImageTintList", colors.container)
    }
    show(R.id.widget_badge_day, false)
    show(R.id.widget_badge_weekday, false)

    setViewLayoutMargin(
        R.id.widget_badge_texts,
        RemoteViews.MARGIN_START,
        if (hasBadge) 0.7f * padding else 0f,
        COMPLEX_UNIT_DIP,
    )
    // The text at the end only gets space that the other texts don't need.
    val endSize = 0.5f * metrics.maxText
    val endWidth = if (end == null) 0f else textWidthEm(end) * endSize + padding
    val hasEnd = end != null && !metrics.isNarrow && metrics.textWidth - endWidth >= 70f
    show(R.id.widget_badge_end, hasEnd)
    if (hasEnd) setText(R.id.widget_badge_end, end.orEmpty(), endSize, colors.content)

    val available = if (hasBadge) metrics.textWidth else metrics.fullWidth
    val width = available - if (hasEnd) endWidth else 0f
    fun fit(text: String, size: Float) = min(size, width / textWidthEm(text)).coerceAtLeast(11f)
    show(R.id.widget_badge_title, title != null)
    val titleSize = if (subtitle == null) 0.85f * metrics.maxText else 0.8f * metrics.maxText
    if (title != null) {
        setText(R.id.widget_badge_title, title, fit(title, titleSize), colors.content)
    }
    show(R.id.widget_badge_subtitle, subtitle != null)
    if (subtitle != null) {
        val subtitleSize = (0.5f * metrics.maxText).coerceAtMost(15f)
        setText(
            R.id.widget_badge_subtitle, subtitle, fit(subtitle, subtitleSize), colors.contentVariant,
        )
    }
}

private fun RemoteViews.setBadgeIconSize(size: Float) {
    setViewLayoutWidth(R.id.widget_badge_icon, size, COMPLEX_UNIT_DIP)
    setViewLayoutHeight(R.id.widget_badge_icon, size, COMPLEX_UNIT_DIP)
}

/** The day of the month on the badge and the weekday next to it. TextClock keeps both current. */
internal fun RemoteViews.bindDatePill(
    context: Context,
    content: WidgetContent.Date,
    colors: PaletteColors,
    size: SizeF,
) {
    val metrics = BadgeMetrics(size)
    bindBadge(context, colors, metrics, icon = null, title = null)
    show(R.id.widget_badge_day, true)
    show(R.id.widget_badge_weekday, true)
    setTextViewTextSize(R.id.widget_badge_day, COMPLEX_UNIT_DIP, 0.48f * metrics.badge)
    setColor(R.id.widget_badge_day, "setTextColor", colors.container)

    val format = content.weekdayStyle.format
    setCharSequence(R.id.widget_badge_weekday, "setFormat12Hour", format)
    setCharSequence(R.id.widget_badge_weekday, "setFormat24Hour", format)
    setTextViewTextSize(
        R.id.widget_badge_weekday,
        COMPLEX_UNIT_DIP,
        min(0.85f * metrics.maxText, metrics.textWidth / widestWeekdayEm(format)),
    )
    setColor(R.id.widget_badge_weekday, "setTextColor", colors.content)
}

internal fun RemoteViews.bindWeatherPill(
    context: Context,
    content: WidgetContent.Weather,
    colors: PaletteColors,
    size: SizeF,
) {
    val report = content.city?.let { WeatherStore(context).load(it) }?.asOf(Instant.now())
    val icon = (report?.condition ?: WeatherCondition.PARTLY_CLOUDY).icon(report?.isDay ?: true)
    bindBadge(
        context,
        colors,
        BadgeMetrics(size),
        icon,
        title = when {
            content.city == null -> context.getString(R.string.city_choose)
            report == null -> context.getString(R.string.weather_none)
            else -> content.unit.format(report.temperature)
        },
        subtitle = content.city?.name,
        end = report?.let { context.getString(it.condition.label) },
        isBadgeImportant = false,
    )
}

internal fun RemoteViews.bindDevice(
    context: Context,
    content: WidgetContent.Device,
    colors: PaletteColors,
    size: SizeF,
) = bindBadge(
    context,
    colors,
    BadgeMetrics(size),
    content.info.icon,
    title = content.info.read(context),
    subtitle = context.getString(content.info.label),
    isBadgeImportant = false,
)

internal fun RemoteViews.bindContact(
    context: Context,
    content: WidgetContent.Contact,
    colors: PaletteColors,
    size: SizeF,
) = bindBadge(
    context,
    colors,
    BadgeMetrics(size),
    R.drawable.ic_call,
    title = content.name.ifBlank { content.number }
        .ifBlank { context.getString(R.string.contact_choose) },
)

internal fun RemoteViews.bindApp(
    context: Context,
    content: WidgetContent.App,
    colors: PaletteColors,
    size: SizeF,
) {
    val metrics = BadgeMetrics(size)
    val app = content.component?.let { AppShortcut.load(context, it) }
    val title = app?.label ?: context.getString(
        if (content.component == null) R.string.app_choose else R.string.app_removed,
    )
    bindBadge(context, colors, metrics, R.drawable.ic_apps, title)
    if (app == null) return

    val icon: Bitmap = app.icon
    setImageViewBitmap(R.id.widget_badge_icon, icon)
    if (app.isThemed) {
        setBadgeIconSize(0.86f * metrics.badge)
    } else {
        // An icon with its own colors and shape replaces the badge.
        show(R.id.widget_badge_shape, false)
        setBadgeIconSize(metrics.badge)
        setColorStateList(R.id.widget_badge_icon, "setImageTintList", null)
    }
}
