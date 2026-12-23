package com.example.widgets_app.ui

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.example.widgets_app.R
import com.example.widgets_app.ui.theme.WidgetsappTheme
import com.example.widgets_app.widget.PhotoStore
import com.example.widgets_app.widget.WidgetConfig
import com.example.widgets_app.widget.WidgetConfigStore
import com.example.widgets_app.widget.WidgetKind
import com.example.widgets_app.widget.requestPinWidget
import com.example.widgets_app.widget.updateWidget
import com.example.widgets_app.widget.widgetSizes

/**
 * Edits a widget. Opened by the launcher (and the gallery) with an appWidgetId to change a placed
 * widget, or by the gallery with a [WidgetKind] to design a new one.
 */
class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = AppWidgetManager.getInstance(this)
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        val isPlaced = appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
        // If the user backs out, the launcher must not treat the widget as configured.
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(RESULT_CANCELED, result)

        val kind = if (isPlaced) {
            WidgetKind.of(this, appWidgetId)
        } else {
            WidgetKind.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_KIND) }
        }
        if (kind == null) {
            finish()
            return
        }

        val store = WidgetConfigStore(this)
        val initialConfig = if (isPlaced) store.load(kind, appWidgetId) else kind.defaultConfig
        val previewSize = if (isPlaced) {
            widgetSizes(kind, manager.getAppWidgetOptions(appWidgetId)).first()
        } else {
            kind.defaultSize
        }
        val configSaver = Saver<WidgetConfig, String>(
            save = { it.toJson() },
            restore = { WidgetConfig.fromJson(kind, it) },
        )

        enableEdgeToEdge()
        setContent {
            WidgetsappTheme {
                var config by rememberSaveable(stateSaver = configSaver) {
                    mutableStateOf(initialConfig)
                }
                EditorScreen(
                    kind = kind,
                    config = config,
                    previewSize = previewSize,
                    confirmLabel = stringResource(
                        if (isPlaced) R.string.action_save else R.string.action_add,
                    ),
                    onChange = { config = it },
                    onConfirm = {
                        if (isPlaced) {
                            val oldPhoto = store.load(kind, appWidgetId).photo
                            store.save(appWidgetId, config)
                            PhotoStore.deleteUnused(this, listOfNotNull(oldPhoto))
                            updateWidget(this, manager, kind, appWidgetId)
                            setResult(RESULT_OK, result)
                            finish()
                        } else if (!requestPinWidget(this, kind, config)) {
                            Toast.makeText(this, R.string.pin_unsupported, Toast.LENGTH_LONG).show()
                        }
                    },
                    onBack = ::finish,
                )
            }
        }
    }

    companion object {
        private const val EXTRA_KIND = "kind"

        fun createIntent(context: Context, kind: WidgetKind): Intent =
            Intent(context, WidgetConfigActivity::class.java).putExtra(EXTRA_KIND, kind.name)

        fun editIntent(context: Context, appWidgetId: Int): Intent =
            Intent(context, WidgetConfigActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    }
}
