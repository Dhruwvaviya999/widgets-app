@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.widgets_app.ui

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.widgets_app.R
import com.example.widgets_app.widget.TimetableEntry
import com.example.widgets_app.widget.WidgetContent
import com.example.widgets_app.widget.WidgetContent.Timetable.Companion.MAX_ENTRIES
import com.example.widgets_app.widget.label
import com.example.widgets_app.widget.toggled
import com.example.widgets_app.widget.weekOf
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle

@Composable
fun HabitEditor(content: WidgetContent.Habit, onChange: (WidgetContent.Habit) -> Unit) {
    val today = LocalDate.now()
    val week = weekOf(today)
    NameField(content.title, R.string.habit_name, { onChange(content.copy(title = it)) })
    SectionTitle(stringResource(R.string.section_habit))
    DayRow(
        days = week.map { it.dayOfWeek },
        selected = week.filter { it in content.done }.mapTo(mutableSetOf()) { it.dayOfWeek },
        onToggle = { day -> onChange(content.toggled(week.first { it.dayOfWeek == day })) },
        isEnabled = { day -> week.first { it.dayOfWeek == day } <= today },
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

/** Seven round buttons with the first letters of the weekdays. */
@Composable
private fun DayRow(
    days: List<DayOfWeek>,
    selected: Set<DayOfWeek>,
    onToggle: (DayOfWeek) -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: (DayOfWeek) -> Boolean = { true },
) {
    val colors = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    Row(modifier.widthIn(max = 400.dp), Arrangement.spacedBy(4.dp)) {
        for (day in days) {
            val isSelected = day in selected
            val name = day.getDisplayName(TextStyle.FULL_STANDALONE, locale)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .alpha(if (isEnabled(day)) 1f else 0.38f)
                    .clip(CircleShape)
                    .background(if (isSelected) colors.primary else colors.surfaceContainerHighest)
                    .border(1.dp, if (isSelected) colors.primary else colors.outlineVariant, CircleShape)
                    .toggleable(isSelected, enabled = isEnabled(day), role = Role.Checkbox) {
                        onToggle(day)
                    }
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = day.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) colors.onPrimary else colors.onSurface,
                )
            }
        }
    }
}

@Composable
fun TimetableEditor(content: WidgetContent.Timetable, onChange: (WidgetContent.Timetable) -> Unit) {
    // The index of the entry in the dialog. One past the last is a new entry.
    var edited by remember { mutableStateOf<Int?>(null) }
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val entries = content.entries
    SectionTitle(stringResource(R.string.section_timetable))
    val week = weekOf(LocalDate.now()).map { it.dayOfWeek }
    entries.forEachIndexed { index, entry ->
        val days = week.filter { it in entry.days }
            .joinToString { it.getDisplayName(TextStyle.SHORT_STANDALONE, locale) }
        val time = stringResource(
            R.string.timetable_time, entry.start.label(context), entry.end.label(context),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { edited = index }
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
            ) {
                Text(entry.title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "$days · $time",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { onChange(content.copy(entries = entries - entry)) }) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.world_remove, entry.title),
                )
            }
        }
    }
    TextButton(
        onClick = { edited = entries.size },
        enabled = entries.size < MAX_ENTRIES,
        modifier = Modifier.padding(horizontal = 8.dp),
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null)
        Text(stringResource(R.string.timetable_add), Modifier.padding(start = 8.dp))
    }

    val index = edited ?: return
    EntryDialog(
        initial = entries.getOrNull(index) ?: content.newEntry(LocalDate.now()),
        week = week,
        onSave = { entry ->
            edited = null
            val changed = entries.toMutableList()
            if (index < entries.size) changed[index] = entry else changed += entry
            onChange(content.copy(entries = changed.sortedWith(compareBy({ it.start }, { it.end }))))
        },
        onDismiss = { edited = null },
    )
}

/** Starts when the last one ends, on the same days. */
internal fun WidgetContent.Timetable.newEntry(today: LocalDate): TimetableEntry {
    val last = entries.lastOrNull()
    val start = last?.end?.takeIf { it < LocalTime.of(22, 0) } ?: LocalTime.of(9, 0)
    return TimetableEntry("", last?.days ?: setOf(today.dayOfWeek), start, start.plusHours(1))
}

internal val TimetableEntry.isComplete get() = title.isNotBlank() && days.isNotEmpty() && end > start

@Composable
private fun EntryDialog(
    initial: TimetableEntry,
    week: List<DayOfWeek>,
    onSave: (TimetableEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    var entry by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.timetable_entry)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                EntryForm(entry, week) { entry = it }
            }
        },
        confirmButton = {
            TextButton(
                enabled = entry.isComplete,
                onClick = { onSave(entry) },
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
internal fun EntryForm(
    entry: TimetableEntry, week: List<DayOfWeek>, onChange: (TimetableEntry) -> Unit,
) {
    NameField(
        entry.title,
        R.string.timetable_name,
        { onChange(entry.copy(title = it)) },
        modifier = Modifier.fillMaxWidth(),
    )
    DayRow(
        days = week,
        selected = entry.days,
        onToggle = {
            onChange(entry.copy(days = if (it in entry.days) entry.days - it else entry.days + it))
        },
    )
    TimeButton(R.string.timetable_start, entry.start) { start ->
        // Keeps the length, unless that would go past midnight.
        val end = start.plus(Duration.between(entry.start, entry.end))
        onChange(entry.copy(start = start, end = if (end > start) end else LocalTime.of(23, 59)))
    }
    TimeButton(R.string.timetable_end, entry.end) { onChange(entry.copy(end = it)) }
    if (entry.end <= entry.start) {
        Text(
            stringResource(R.string.timetable_order),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun TimeButton(label: Int, time: LocalTime, onChange: (LocalTime) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f))
        OutlinedButton(onClick = { isOpen = true }) { Text(time.label(context)) }
    }
    if (!isOpen) return

    val state = rememberTimePickerState(time.hour, time.minute, DateFormat.is24HourFormat(context))
    TimePickerDialog(
        onDismissRequest = { isOpen = false },
        title = { Text(stringResource(label)) },
        confirmButton = {
            TextButton(
                onClick = {
                    isOpen = false
                    onChange(LocalTime.of(state.hour, state.minute))
                },
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = {
            TextButton(onClick = { isOpen = false }) { Text(stringResource(R.string.action_cancel)) }
        },
    ) { TimePicker(state) }
}
