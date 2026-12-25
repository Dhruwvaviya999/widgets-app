package com.example.widgets_app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.widgets_app.ui.theme.WidgetsappTheme
import com.example.widgets_app.widget.Instrument
import com.example.widgets_app.widget.StockMarket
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
class StockSearchTest {
    @get:Rule
    val compose = createComposeRule()
    private val reliance = Instrument("NSE_EQ|1", "RELIANCE", "Reliance Industries", StockMarket.NSE)
    private val gold = Instrument("FUTURE|GOLD", "GOLD", "Gold", StockMarket.MCX)

    // The dialog around it isn't tested: a text field in a dialog never gets idle here.
    @Test
    fun aStockCanBeFoundAndChosen() {
        var all by mutableStateOf<List<Instrument>?>(null)
        var hasFailed by mutableStateOf(false)
        var chosen: Instrument? = null
        compose.setContent { WidgetsappTheme { StockSearch(all, hasFailed) { chosen = it } } }
        compose.onNodeWithText("Loading the list", substring = true).assertExists()
        hasFailed = true
        compose.waitForIdle()
        compose.onNodeWithText("The list couldn't be loaded", substring = true).assertExists()

        hasFailed = false
        all = listOf(reliance, gold)
        compose.waitUntil(5_000) { runCatching { compose.onNodeWithText("GOLD").assertExists() }.isSuccess }
        compose.onNodeWithText("RELIANCE").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performTextInput("relia")
        compose.waitUntil(5_000) { runCatching { compose.onNodeWithText("RELIANCE").assertExists() }.isSuccess }
        compose.onNodeWithText("NSE · Reliance Industries").performClick()
        assertEquals(reliance, chosen)
        compose.onNode(hasSetTextAction()).performTextInput("zzz")
        compose.waitUntil(5_000) { runCatching { compose.onNodeWithText("Nothing found").assertExists() }.isSuccess }
    }

    @Test
    fun theWidgetNeedsAStockFirst() {
        val kind = WidgetKind.STOCK
        var config by mutableStateOf(kind.defaultConfig)
        compose.setContent {
            WidgetsappTheme { EditorScreen(kind, config, kind.defaultSize, "Add it", { config = it }, {}, {}) }
        }
        compose.onNodeWithText("Add it").assertIsNotEnabled()
        config = config.copy(content = WidgetContent.Stock(gold))
        compose.waitForIdle()
        compose.onNodeWithText("Add it").assertIsEnabled()
        compose.onNodeWithText("MCX · Gold").assertExists()
    }
}
