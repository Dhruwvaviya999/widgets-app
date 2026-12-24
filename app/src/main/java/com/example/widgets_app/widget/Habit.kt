package com.example.widgets_app.widget

import android.content.Context
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.min

internal enum class HabitDay {
    DONE,
    /** Today, as long as it isn't done. */
    OPEN,
    /** A day that was missed or is still to come. */
    OTHER,
}

internal fun WidgetContent.Habit.toggled(day: LocalDate): WidgetContent.Habit {
    val changed = if (day in done) done - day else done + day
    return copy(done = changed.sortedDescending().take(WidgetContent.Habit.MAX_DAYS).toSet())
}

/** How many days in a row it was done. Today only counts once it is done. */
internal fun WidgetContent.Habit.streak(today: LocalDate): Int {
    val last = if (today in done) today else today.minusDays(1)
    return generateSequence(last) { it.minusDays(1) }.takeWhile { it in done }.count()
}

/** The seven days of the week that [day] is in, starting like the calendars in this country. */
internal fun weekOf(day: LocalDate): List<LocalDate> {
    val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
    val start = day.minusDays((day.dayOfWeek.value - first.value + 7L) % 7)
    return (0L until 7L).map(start::plusDays)
}

/** The days of this week, the ones on which it was done with a check mark. */
internal fun RemoteViews.bindHabit(
    context: Context,
    content: WidgetContent.Habit,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
    today: LocalDate = LocalDate.now(),
) {
    val locale = Locale.getDefault()
    val horizontal = maxOf(12f, 0.45f * cornerRadius(config, size))
    val width = size.width - 2 * horizontal
    val height = 0.84f * size.height
    val cell = min(width / 7, 64f)
    val dot = min(0.82f * cell, 0.42f * height)
    val letterSize = min(0.4f * cell, 0.16f * height).coerceIn(8f, 15f)
    setPadding(context, R.id.widget_habit_body, horizontal, 0f, horizontal, 0f)

    val titleSize = (0.2f * height).coerceIn(12f, 22f)
    val streak = content.streak(today)
    val streakText = context.resources.getQuantityString(R.plurals.habit_streak, streak, streak)
    val streakSize = 0.72f * titleSize
    // Next to the title if both fit, otherwise in a line of its own if there is room for it.
    val streakWidth = textWidthEm(streakText) * streakSize
    val isBeside = streak > 0 && width - streakWidth >= 90f
    val isBelow = streak > 0 && !isBeside && height >= 110f
    setText(
        R.id.widget_habit_title,
        content.title.trim().ifEmpty { context.getString(R.string.widget_habit) },
        titleSize,
        colors.content,
    )
    show(R.id.widget_habit_streak_end, isBeside)
    setText(R.id.widget_habit_streak_end, streakText, streakSize, colors.highlight)
    show(R.id.widget_habit_streak, isBelow)
    setText(R.id.widget_habit_streak, streakText, streakSize, colors.highlight)

    val days = R.id.widget_habit_days
    setViewLayoutMargin(days, RemoteViews.MARGIN_TOP, 0.08f * height, COMPLEX_UNIT_DIP)
    removeAllViews(days)
    for (day in weekOf(today)) {
        val state = when (day) {
            in content.done -> HabitDay.DONE
            today -> HabitDay.OPEN
            else -> HabitDay.OTHER
        }
        val view = RemoteViews(context.packageName, R.layout.widget_habit_day)
        view.setViewLayoutWidth(R.id.widget_habit_day, width / 7, COMPLEX_UNIT_DIP)
        val icon = R.id.widget_habit_day_icon
        view.setViewLayoutWidth(icon, dot, COMPLEX_UNIT_DIP)
        view.setViewLayoutHeight(icon, dot, COMPLEX_UNIT_DIP)
        view.setImageViewBitmap(icon, Masks.day(state))
        view.setColorStateList(
            icon,
            "setImageTintList",
            if (state == HabitDay.OTHER) colors.contentVariant else colors.highlight,
        )
        view.setContentDescription(
            icon,
            context.getString(
                if (state == HabitDay.DONE) R.string.note_done else R.string.note_open,
            ),
        )
        val name = R.id.widget_habit_day_name
        view.setText(
            name,
            day.dayOfWeek.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
            letterSize,
            if (day == today) colors.highlight else colors.contentVariant,
        )
        view.setContentDescription(
            name, day.dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, locale),
        )
        addView(days, view)
    }
}
