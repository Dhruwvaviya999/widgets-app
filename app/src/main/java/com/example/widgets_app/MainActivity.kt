package com.example.widgets_app

import android.appwidget.AppWidgetManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.widgets_app.ui.MainScreen
import com.example.widgets_app.ui.PlacedWidget
import com.example.widgets_app.ui.WidgetConfigActivity
import com.example.widgets_app.ui.theme.WidgetsappTheme
import com.example.widgets_app.widget.MyLocation
import com.example.widgets_app.widget.PhotoStore
import com.example.widgets_app.widget.RefreshWorker
import com.example.widgets_app.widget.WidgetConfigStore
import com.example.widgets_app.widget.WidgetKind
import com.example.widgets_app.widget.placedWidgets
import com.example.widgets_app.widget.publishWidgetPreviews
import com.example.widgets_app.widget.refreshOldStocks
import com.example.widgets_app.widget.updateWidgets
import com.example.widgets_app.widget.widgetSizes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var placedWidgets by mutableStateOf(emptyList<PlacedWidget>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Also repairs the schedule, for example after the app was force-stopped.
        RefreshWorker.sync(this)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Permissions can have been changed in the system settings, and Android doesn't
                // update the widgets of an app that crashed or was stopped until it is opened.
                withContext(Dispatchers.Default) {
                    WidgetKind.entries.forEach { updateWidgets(applicationContext, it) }
                }
                MyLocation.updatePlacedWidgets(applicationContext)
                loadPlacedWidgets()
                refreshOldStocks(applicationContext, placedWidgets(applicationContext).mapNotNull { it.stock })
                updateWidgets(applicationContext, WidgetKind.STOCK)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            lifecycleScope.launch(Dispatchers.Default) { publishWidgetPreviews(applicationContext) }
        }
        lifecycleScope.launch(Dispatchers.IO) { PhotoStore.deleteAbandoned(applicationContext) }
        setContent {
            WidgetsappTheme {
                MainScreen(
                    placedWidgets = placedWidgets,
                    onCreate = { startActivity(WidgetConfigActivity.createIntent(this, it)) },
                    onEdit = {
                        startActivity(WidgetConfigActivity.editIntent(this, it.appWidgetId))
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadPlacedWidgets()
    }

    private fun loadPlacedWidgets() {
        // Widgets can be added, changed or removed while the app is in the background.
        val manager = AppWidgetManager.getInstance(this)
        val store = WidgetConfigStore(this)
        placedWidgets = WidgetKind.entries.flatMap { kind ->
            manager.getAppWidgetIds(kind.component(this)).map { id ->
                val size = widgetSizes(kind, manager.getAppWidgetOptions(id)).first()
                PlacedWidget(id, kind, store.load(kind, id), size)
            }
        }
    }
}
