package com.example.widgets_app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.util.SizeF
import android.util.TypedValue.COMPLEX_UNIT_DIP
import android.widget.RemoteViews
import com.example.widgets_app.R
import kotlin.math.min

/** A title above a list of notes, which can be ticked off in checklist mode. */
internal fun RemoteViews.bindNotes(
    context: Context,
    content: WidgetContent.Notes,
    config: WidgetConfig,
    colors: PaletteColors,
    size: SizeF,
) {
    val scale = (size.width / 200f).coerceIn(0.85f, 1.15f)
    val padding = bindRoundedBody(R.id.widget_notes_body, config, size)
    val titleHeight = min(44f * scale, 0.4f * size.height)

    val title = R.id.widget_notes_title
    setText(
        title,
        content.title.ifBlank { context.getString(R.string.widget_notes) },
        min(18f * scale, 0.5f * titleHeight),
        colors.content,
    )
    setViewLayoutHeight(title, titleHeight, COMPLEX_UNIT_DIP)
    setPadding(context, title, padding, 0f, padding, 0f)

    // The index in the config, because empty notes are not shown while the widget is edited.
    val items = content.items.withIndex().filter { it.value.text.isNotBlank() }
    bindMessage(
        context,
        R.drawable.ic_edit,
        if (items.isEmpty()) R.string.notes_empty else null,
        size.width,
        size.height - titleHeight,
        colors,
    )

    val list = R.id.widget_notes_items
    show(list, items.isNotEmpty())
    setPadding(context, list, padding, 0f, padding, padding)
    val textSize = 15f * scale
    val rows = RemoteViews.RemoteCollectionItems.Builder().setViewTypeCount(1)
    for ((index, item) in items) {
        val isDone = content.isChecklist && item.isChecked
        val row = RemoteViews(context.packageName, R.layout.widget_notes_item)
        val icon = R.id.widget_note_icon
        row.setImageViewResource(
            icon,
            when {
                !content.isChecklist -> R.drawable.ic_bullet
                isDone -> R.drawable.ic_checked
                else -> R.drawable.ic_unchecked
            },
        )
        row.setContentDescription(
            icon,
            if (content.isChecklist) {
                context.getString(if (isDone) R.string.note_done else R.string.note_open)
            } else {
                null
            },
        )
        row.setViewLayoutWidth(icon, 1.4f * textSize, COMPLEX_UNIT_DIP)
        row.setViewLayoutHeight(icon, 1.4f * textSize, COMPLEX_UNIT_DIP)
        row.setColorStateList(icon, "setImageTintList", colors.contentVariant)

        val text = R.id.widget_note_text
        // Keyboards add spaces after words, which would be crossed out too.
        row.setText(text, item.text.trim(), textSize, if (isDone) colors.contentVariant else colors.content)
        row.setInt(
            text,
            "setPaintFlags",
            Paint.ANTI_ALIAS_FLAG or if (isDone) Paint.STRIKE_THRU_TEXT_FLAG else 0,
        )
        row.setOnClickFillInIntent(
            R.id.widget_note_row, Intent().putExtra(NotesWidgetProvider.EXTRA_ITEM, index),
        )
        rows.addItem(index.toLong(), row)
    }
    setRemoteAdapter(list, rows.build())
}
