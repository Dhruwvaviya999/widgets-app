package com.example.widgets_app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.widgets_app.ui.theme.WidgetsappTheme
import com.example.widgets_app.widget.QrType
import com.example.widgets_app.widget.TimetableEntry
import com.example.widgets_app.widget.WidgetConfig
import com.example.widgets_app.widget.WidgetContent
import com.example.widgets_app.widget.WidgetKind
import com.example.widgets_app.widget.label
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31], qualifiers = "w400dp-h800dp-xhdpi")
class WeekEditorsTest {
    @get:Rule
    val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun name(day: DayOfWeek) = day.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())

    private val week = DayOfWeek.entries

    @Test
    fun aNewClassFollowsTheLastOne() {
        val thursday = LocalDate.of(2026, 12, 24)
        val first = WidgetContent.Timetable().newEntry(thursday)
        assertEquals(
            TimetableEntry("", setOf(DayOfWeek.THURSDAY), LocalTime.of(9, 0), LocalTime.of(10, 0)), first,
        )
        val days = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)
        val second = WidgetContent.Timetable(listOf(first.copy(days = days))).newEntry(thursday)
        assertEquals(TimetableEntry("", days, LocalTime.of(10, 0), LocalTime.of(11, 0)), second)
        val late = WidgetContent.Timetable(listOf(first.copy(end = LocalTime.of(23, 30))))
        assertEquals(LocalTime.of(9, 0), late.newEntry(thursday).start)
    }

    // The dialog around the form isn't tested: a text field in a dialog never gets idle here.
    @Test
    fun aClassNeedsANameADayAndAnEndAfterItsStart() {
        var entry by mutableStateOf(WidgetContent.Timetable().newEntry(LocalDate.of(2026, 12, 24)))
        compose.setContent { WidgetsappTheme { Column { EntryForm(entry, week) { entry = it } } } }
        assertFalse(entry.isComplete)
        compose.onNodeWithText("Name, such as maths").performTextInput("Art")
        compose.waitForIdle()
        assertTrue(entry.isComplete)
        compose.onNodeWithContentDescription(name(DayOfWeek.THURSDAY)).performClick()
        compose.waitForIdle()
        assertFalse(entry.isComplete)
        compose.onNodeWithContentDescription(name(DayOfWeek.FRIDAY)).performClick()
        compose.waitForIdle()
        assertEquals(setOf(DayOfWeek.FRIDAY), entry.days)
        assertTrue(entry.isComplete)
        entry = entry.copy(end = entry.start)
        compose.onNodeWithText("It has to end after it starts").assertExists()
        assertFalse(entry.isComplete)
    }

    @Test
    fun theStartCanBeChosenAndTheEndMovesAlong() {
        var entry by mutableStateOf(WidgetContent.Timetable().newEntry(LocalDate.of(2026, 12, 24)))
        compose.setContent { WidgetsappTheme { Column { EntryForm(entry, week) { entry = it } } } }
        compose.onNodeWithText(LocalTime.of(9, 0).label(context)).performClick()
        compose.onNodeWithContentDescription("7 o'clock").performClick()
        compose.onNodeWithText("OK").performClick()
        compose.waitForIdle()
        assertEquals(LocalTime.of(7, 0) to LocalTime.of(8, 0), entry.start to entry.end)
    }

    @Test
    fun aClassCanBeRemoved() {
        fun entry(title: String) = TimetableEntry(title, week.toSet(), LocalTime.of(9, 0), LocalTime.NOON)
        var content by mutableStateOf(WidgetContent.Timetable(listOf(entry("Maths"), entry("Art"))))
        compose.setContent {
            WidgetsappTheme { Column { TimetableEditor(content) { content = it } } }
        }
        compose.onNodeWithContentDescription("Remove Maths").performClick()
        compose.waitForIdle()
        assertEquals(listOf(entry("Art")), content.entries)
    }

    @Test
    fun todayCanBeTickedOffInTheHabitEditor() {
        var content by mutableStateOf(WidgetContent.Habit("Run"))
        compose.setContent { WidgetsappTheme { Column { HabitEditor(content) { content = it } } } }
        compose.onNodeWithContentDescription(name(LocalDate.now().dayOfWeek)).performClick()
        assertEquals(setOf(LocalDate.now()), content.done)
    }

    @Test
    fun aWrongUpiIdCanNotBeSaved() {
        val kind = WidgetKind.QR
        var config: WidgetConfig by mutableStateOf(
            kind.defaultConfig.copy(content = WidgetContent.Qr(QrType.UPI)),
        )
        compose.setContent {
            WidgetsappTheme {
                EditorScreen(kind, config, kind.defaultSize, "Save it", { config = it }, {}, {})
            }
        }
        compose.onNodeWithText("Save it").assertIsNotEnabled()
        compose.onNodeWithText("UPI ID, such as name@bank").performTextInput("someone")
        compose.onNodeWithText("Save it").assertIsNotEnabled()
        compose.onNodeWithText("someone").performTextInput("@bank")
        compose.waitForIdle()
        compose.onNodeWithText("Save it").assertIsEnabled()
    }

    @Test
    fun theAppsOfADockCanBeReordered() {
        var components by mutableStateOf(listOf("a.a/.A", "b.b/.B", "c.c/.C"))
        compose.setContent { WidgetsappTheme { Column { DockEditor(components) { components = it } } } }
        compose.onAllNodes(
            hasContentDescription("Move App not installed forward"),
        )[2].performClick()
        assertEquals(listOf("a.a/.A", "c.c/.C", "b.b/.B"), components)
    }
}
