package com.example.widgets_app.widget

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.graphics.Paint
import android.util.SizeF
import android.view.View
import android.widget.ListView
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.widgets_app.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [31, 37])
class NotesTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val manager = AppWidgetManager.getInstance(context)
    private val store = WidgetConfigStore(context)
    private val items = listOf(NoteItem("Milk"), NoteItem("Bread", isChecked = true))

    private fun place(appWidgetId: Int, content: WidgetContent.Notes) {
        shadowOf(manager).addBoundWidget(
            appWidgetId,
            AppWidgetProviderInfo().also { it.provider = WidgetKind.NOTES.component(context) },
        )
        store.save(appWidgetId, WidgetKind.NOTES.defaultConfig.copy(content = content))
    }

    private fun checked(appWidgetId: Int) =
        (store.load(WidgetKind.NOTES, appWidgetId).content as WidgetContent.Notes)
            .items.map { it.isChecked }

    /** The broadcast that a tap on a row sends. */
    private fun tap(appWidgetId: Int, item: Int) {
        val intent = shadowOf(NotesWidgetProvider.toggleIntent(context, appWidgetId)).savedIntent
        NotesWidgetProvider().onReceive(
            context, intent.putExtra(NotesWidgetProvider.EXTRA_ITEM, item),
        )
    }

    @Test
    fun aTapTogglesOnlyThatItemOfThatWidget() {
        place(1, WidgetContent.Notes("A", items, isChecklist = true))
        place(2, WidgetContent.Notes("B", items, isChecklist = true))
        tap(1, 0)
        assertEquals(listOf(true, true), checked(1))
        tap(1, 1)
        assertEquals(listOf(true, false), checked(1))
        assertEquals(listOf(false, true), checked(2))
        // From a widget that shows more than there is now.
        tap(1, 7)
        assertEquals(listOf(true, false), checked(1))
    }

    @Test
    fun plainNotesCantBeTicked() {
        place(1, WidgetContent.Notes("A", items))
        tap(1, 0)
        assertEquals(listOf(false, true), checked(1))
        val text = inflate(WidgetContent.Notes("A", items)).findViewById<ListView>(R.id.widget_notes_items)
            .getChildAt(1).findViewById<TextView>(R.id.widget_note_text)
        assertEquals(0, text.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG)
    }

    @Test
    fun showsItemsAndStrikesOutWhatIsDone() {
        val content = WidgetContent.Notes("Shopping", items + NoteItem(" "), isChecklist = true)
        val view = inflate(content)
        assertEquals(listOf("Shopping", "Milk", "Bread"), visibleTexts(view))
        val list = view.findViewById<ListView>(R.id.widget_notes_items)
        val flags = (0..1).map {
            list.getChildAt(it).findViewById<TextView>(R.id.widget_note_text).paintFlags and
                Paint.STRIKE_THRU_TEXT_FLAG != 0
        }
        assertEquals(listOf(false, true), flags)
    }

    @Test
    fun emptyNotesInviteToAddSome() {
        assertEquals(
            listOf(context.getString(R.string.widget_notes), context.getString(R.string.notes_empty)),
            visibleTexts(inflate(WidgetContent.Notes())),
        )
    }

    private fun inflate(content: WidgetContent.Notes): View {
        val size = SizeF(200f, 300f)
        val config = WidgetKind.NOTES.defaultConfig.copy(content = content)
        val view = render(context, WidgetKind.NOTES, config, size)
            .apply(context, AppWidgetHostView(context))
        layout(view, size)
        return view
    }
}
