@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.widgets_app.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.widgets_app.R
import com.example.widgets_app.widget.QuoteFont
import com.example.widgets_app.widget.WidgetContent
import com.example.widgets_app.widget.countOn
import com.example.widgets_app.widget.withCount
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val MAX_NAME_LENGTH = 40

@Composable
internal fun NameField(
    value: String,
    label: Int,
    onChange: (String) -> Unit,
    maxLength: Int = MAX_NAME_LENGTH,
    isSingleLine: Boolean = true,
    keyboard: KeyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 8.dp),
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(maxLength)) },
        label = { Text(stringResource(label)) },
        singleLine = isSingleLine,
        maxLines = if (isSingleLine) 1 else 5,
        keyboardOptions = keyboard,
        modifier = modifier,
    )
}

@Composable
fun CountdownEditor(content: WidgetContent.Countdown, onChange: (WidgetContent.Countdown) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    NameField(content.title, R.string.countdown_name, { onChange(content.copy(title = it)) })
    Button(onClick = { isOpen = true }, modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(
            content.date?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))
                ?: stringResource(R.string.countdown_choose),
        )
    }
    SwitchRow(stringResource(R.string.countdown_yearly), content.repeatsYearly) {
        onChange(content.copy(repeatsYearly = it))
    }
    if (!isOpen) return

    // The picker counts in whole days of UTC.
    val state = rememberDatePickerState(
        (content.date ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = { isOpen = false },
        confirmButton = {
            TextButton(
                enabled = state.selectedDateMillis != null,
                onClick = {
                    isOpen = false
                    state.selectedDateMillis?.let {
                        val date = Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate()
                        onChange(content.copy(date = date))
                    }
                },
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = {
            TextButton(onClick = { isOpen = false }) { Text(stringResource(R.string.action_cancel)) }
        },
    ) { DatePicker(state) }
}

@Composable
fun CounterEditor(content: WidgetContent.Counter, onChange: (WidgetContent.Counter) -> Unit) {
    val today = LocalDate.now()
    val count = content.countOn(today)
    NameField(content.title, R.string.counter_name, { onChange(content.copy(title = it)) })
    Row(
        modifier = Modifier.padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.counter_now, count), Modifier.weight(1f))
        IconButton(onClick = { onChange(content.withCount(count - 1, today)) }, enabled = count > 0) {
            Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.counter_less))
        }
        IconButton(onClick = { onChange(content.withCount(count + 1, today)) }) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.counter_more))
        }
    }
    SwitchRow(stringResource(R.string.counter_daily), content.resetsDaily) {
        // Keeps the count that is shown now.
        onChange(content.withCount(count, today).copy(resetsDaily = it))
    }
    SectionTitle(stringResource(R.string.counter_goal_value, content.goal))
    IntSlider(content.goal, WidgetContent.Counter.MAX_GOAL, min = 1) {
        onChange(content.copy(goal = it))
    }
}

@Composable
fun QuoteEditor(content: WidgetContent.Quote, onChange: (WidgetContent.Quote) -> Unit) {
    NameField(
        content.text,
        R.string.quote_label,
        { onChange(content.copy(text = it)) },
        maxLength = WidgetContent.Quote.MAX_LENGTH,
        isSingleLine = false,
    )
    NameField(content.author, R.string.quote_author, { onChange(content.copy(author = it)) })
    SectionTitle(stringResource(R.string.section_font))
    Choices(QuoteFont.entries, content.font, { it.label }) { onChange(content.copy(font = it)) }
}

private val QuoteFont.label
    get() = when (this) {
        QuoteFont.PLAIN -> R.string.font_plain
        QuoteFont.SERIF -> R.string.font_serif
        QuoteFont.SCRIPT -> R.string.font_script
    }
