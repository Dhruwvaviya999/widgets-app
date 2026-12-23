package com.example.widgets_app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle

private const val EXTRA_CONFIG = "config"

/** Asks the launcher to add a widget. Returns false if the launcher doesn't support that. */
fun requestPinWidget(context: Context, kind: WidgetKind, config: WidgetConfig): Boolean {
    val manager = AppWidgetManager.getInstance(context)
    if (!manager.isRequestPinAppWidgetSupported) return false

    val callback = PendingIntent.getBroadcast(
        context,
        kind.ordinal,
        Intent(context, WidgetPinnedReceiver::class.java).putExtra(EXTRA_CONFIG, config.toJson()),
        // Mutable because the system adds the new appWidgetId to it.
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    )
    val extras = Bundle().apply {
        putParcelable(
            AppWidgetManager.EXTRA_APPWIDGET_PREVIEW,
            render(context, kind, config, kind.defaultSize),
        )
    }
    return manager.requestPinAppWidget(kind.component(context), extras, callback)
}

/** Runs once a widget from [requestPinWidget] has been placed, and gives it its config. */
class WidgetPinnedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        val kind = WidgetKind.of(context, appWidgetId) ?: return
        val config = WidgetConfig.fromJson(kind, intent.getStringExtra(EXTRA_CONFIG))
        WidgetConfigStore(context).save(appWidgetId, config)
        updateWidget(context, AppWidgetManager.getInstance(context), kind, appWidgetId)
    }
}
