package com.example.widgets_app.ui

import android.util.SizeF
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.widgets_app.ui.theme.WidgetsappTheme
import com.example.widgets_app.widget.WidgetGroup
import com.example.widgets_app.widget.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31], qualifiers = "w400dp-h800dp-xhdpi")
class ScreensTest {
    @get:Rule
    val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test
    fun theWholeGalleryCanBeScrolledAndOpened() {
        var opened: WidgetKind? = null
        compose.setContent { WidgetsappTheme { GalleryScreen(onCreate = { opened = it }) } }
        for (group in WidgetGroup.entries) {
            for (kind in WidgetKind.entries.filter { it.group == group }) {
                // The description, because a title can also be a text in a widget.
                val description = context.getString(kind.description)
                compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(description))
                compose.onNodeWithText(description).assertIsDisplayed().performClick()
                assertEquals(kind, opened)
            }
        }
    }

    @Test
    fun aGroupCanBeChosenInTheGallery() {
        compose.setContent { WidgetsappTheme { GalleryScreen(onCreate = {}) } }
        fun description(kind: WidgetKind) = compose.onNodeWithText(context.getString(kind.description))
        description(WidgetKind.ANALOG_CLOCK).assertIsDisplayed()
        compose.onNodeWithText("Stock market").performScrollTo().performClick()
        description(WidgetKind.STOCK).assertIsDisplayed()
        description(WidgetKind.ANALOG_CLOCK).assertDoesNotExist()
        compose.onNodeWithText("All").performScrollTo().performClick()
        description(WidgetKind.ANALOG_CLOCK).assertIsDisplayed()
    }

    @Test
    fun theEmptyHomeScreenLeadsToTheGallery() {
        compose.setContent { WidgetsappTheme { MainScreen(emptyList(), {}, {}) } }
        compose.onNodeWithText("Home screen").performClick()
        compose.onNodeWithText("Nothing here yet").assertIsDisplayed()
        compose.onNodeWithText("Choose a widget").performClick()
        compose.onNodeWithText(context.getString(WidgetKind.ANALOG_CLOCK.description)).assertIsDisplayed()
    }

    @Test
    fun placedWidgetsOfEveryKindCanBeScrolled() {
        // Two of each: they may only differ in their id.
        val widgets = (WidgetKind.entries + WidgetKind.entries).mapIndexed { index, kind ->
            PlacedWidget(index, kind, kind.previewConfig, SizeF(160f, 160f))
        }
        compose.setContent { WidgetsappTheme { PlacedScreen(widgets, onEdit = {}) } }
        for (index in widgets.indices) {
            compose.onNode(hasScrollToNodeAction()).performScrollToIndex(index)
            compose.waitForIdle()
        }
    }

    @Test
    fun everyEditorOpens() {
        var kind by mutableStateOf(WidgetKind.entries.first())
        compose.setContent {
            WidgetsappTheme {
                key(kind) {
                    EditorScreen(
                        kind = kind,
                        config = kind.defaultConfig,
                        previewSize = kind.defaultSize,
                        confirmLabel = "Add it",
                        onChange = {},
                        onConfirm = {},
                        onBack = {},
                    )
                }
            }
        }
        for (next in WidgetKind.entries) {
            kind = next
            compose.waitForIdle()
            compose.onNodeWithText("Add it").assertIsDisplayed()
        }
    }
}
