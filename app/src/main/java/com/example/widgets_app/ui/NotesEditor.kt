package com.example.widgets_app.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.widgets_app.R
import com.example.widgets_app.widget.NoteItem
import com.example.widgets_app.widget.WidgetContent
import com.example.widgets_app.widget.WidgetContent.Notes.Companion.MAX_ITEMS
import com.example.widgets_app.widget.WidgetContent.Notes.Companion.MAX_TEXT_LENGTH

@Composable
fun NotesEditor(content: WidgetContent.Notes, onChange: (WidgetContent.Notes) -> Unit) {
    // The note that was just added, which gets the keyboard.
    var added by remember { mutableStateOf<Int?>(null) }

    fun change(items: List<NoteItem>) = onChange(content.copy(items = items))

    fun addAt(index: Int) {
        if (content.items.size >= MAX_ITEMS) return
        change(content.items.take(index) + NoteItem("") + content.items.drop(index))
        added = index
    }

    OutlinedTextField(
        value = content.title,
        onValueChange = { onChange(content.copy(title = it.take(MAX_TEXT_LENGTH))) },
        label = { Text(stringResource(R.string.notes_title_label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
    SwitchRow(stringResource(R.string.option_checklist), content.isChecklist) {
        onChange(content.copy(isChecklist = it))
    }

    SectionTitle(stringResource(R.string.section_notes))
    content.items.forEachIndexed { index, item ->
        fun changeItem(changed: NoteItem) =
            change(content.items.mapIndexed { i, old -> if (i == index) changed else old })

        val focus = remember { FocusRequester() }
        LaunchedEffect(added) {
            if (added == index) {
                focus.requestFocus()
                added = null
            }
        }
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (content.isChecklist) {
                Checkbox(item.isChecked, onCheckedChange = { changeItem(item.copy(isChecked = it)) })
            }
            OutlinedTextField(
                value = item.text,
                onValueChange = { changeItem(item.copy(text = it.take(MAX_TEXT_LENGTH))) },
                placeholder = { Text(stringResource(R.string.notes_item_label, index + 1)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(onNext = { addAt(index + 1) }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focus),
            )
            IconButton(onClick = { change(content.items.filterIndexed { i, _ -> i != index }) }) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.notes_remove),
                )
            }
        }
    }
    TextButton(
        onClick = { addAt(content.items.size) },
        enabled = content.items.size < MAX_ITEMS,
        modifier = Modifier.padding(horizontal = 8.dp),
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null)
        Text(stringResource(R.string.notes_add), Modifier.padding(start = 8.dp))
    }
}
