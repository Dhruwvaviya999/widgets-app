package com.example.widgets_app.widget

import android.content.Context
import androidx.core.content.edit

/** Stores one JSON [WidgetConfig] per appWidgetId. */
class WidgetConfigStore(context: Context) {
    private val prefs = context.getSharedPreferences("widget_configs", Context.MODE_PRIVATE)

    fun load(kind: WidgetKind, appWidgetId: Int): WidgetConfig =
        WidgetConfig.fromJson(kind, prefs.getString(key(appWidgetId), null))

    fun save(appWidgetId: Int, config: WidgetConfig) =
        prefs.edit { putString(key(appWidgetId), config.toJson()) }

    fun delete(appWidgetIds: IntArray) =
        prefs.edit { appWidgetIds.forEach { remove(key(it)) } }

    /** Every photo that a widget uses, including widgets that are still being restored. */
    fun photos(): Set<String> =
        prefs.all.values.flatMapTo(mutableSetOf()) { (it as? String)?.let(::photosInJson).orEmpty() }

    /** Moves configs to the new ids that the system assigns after a backup is restored. */
    fun remap(oldIds: IntArray, newIds: IntArray) {
        // Read everything first: an id can be both an old and a new one.
        val configs = oldIds.map { prefs.getString(key(it), null) }
        prefs.edit {
            oldIds.forEach { remove(key(it)) }
            newIds.zip(configs).forEach { (id, json) -> if (json != null) putString(key(id), json) }
        }
    }

    private fun key(appWidgetId: Int) = "widget_$appWidgetId"
}
