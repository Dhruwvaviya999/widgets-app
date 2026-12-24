package com.example.widgets_app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.widgets_app.ui.theme.WidgetsappTheme
import com.example.widgets_app.widget.AlbumInterval
import com.example.widgets_app.widget.PhotoStore
import com.example.widgets_app.widget.WidgetContent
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
class AlbumEditorTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun photosCanBeRemovedAndTheIntervalChanged() {
        var content by mutableStateOf(WidgetContent.Album(listOf(PhotoStore.SAMPLE, "gone.webp")))
        compose.setContent { WidgetsappTheme { Column { AlbumEditor(content) { content = it } } } }
        compose.onNodeWithText("Photos: 2 of 12").assertExists()
        compose.onNodeWithContentDescription("Remove photo 2").performClick()
        assertEquals(listOf(PhotoStore.SAMPLE), content.photos)
        compose.onNodeWithText("Daily").performClick()
        assertEquals(AlbumInterval.DAY, content.interval)
        compose.onNodeWithText("Add photos").assertIsEnabled()

        content = WidgetContent.Album(List(12) { "$it.webp" })
        compose.waitForIdle()
        compose.onNodeWithText("Add photos").assertIsNotEnabled()
    }

    @Test
    fun aPhotoWidgetNeedsAPhotoFirst() {
        var kind by mutableStateOf(WidgetKind.ALBUM)
        var config by mutableStateOf(kind.defaultConfig)
        compose.setContent {
            WidgetsappTheme {
                EditorScreen(kind, config, kind.defaultSize, "Add it", { config = it }, {}, {})
            }
        }
        for (next in listOf(WidgetKind.ALBUM, WidgetKind.PHOTO_CLOCK)) {
            kind = next
            config = next.defaultConfig
            compose.waitForIdle()
            compose.onNodeWithText("Add it").assertIsNotEnabled()
            config = next.previewConfig
            compose.waitForIdle()
            compose.onNodeWithText("Add it").assertIsEnabled()
        }
    }
}
