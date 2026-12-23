package com.example.widgets_app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.edit

/**
 * Gives the widget picker real renders instead of the static previewLayout, on Android 15 and
 * newer. The system limits how often this may be called, so it only happens once per installed
 * version of the app. A widget that was refused is tried again the next time.
 */
@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
fun publishWidgetPreviews(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    val prefs = context.getSharedPreferences("widget_previews", Context.MODE_PRIVATE)
    val installed = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
    val providers = manager.getInstalledProvidersForPackage(context.packageName, null)

    for (kind in WidgetKind.entries) {
        val component = kind.component(context)
        val categories =
            providers.firstOrNull { it.provider == component }?.generatedPreviewCategories ?: continue
        val isCurrent = categories and WIDGET_CATEGORY_HOME_SCREEN != 0 &&
            prefs.getLong(kind.name, 0) == installed
        if (isCurrent) continue

        // The picker's own background can have any color, so a see-through widget needs one here.
        val config = kind.previewConfig.run { copy(backgroundOpacity = maxOf(backgroundOpacity, 60)) }
        val views = render(context, kind, config, kind.defaultSize)
        if (manager.setWidgetPreview(component, WIDGET_CATEGORY_HOME_SCREEN, views)) {
            prefs.edit { putLong(kind.name, installed) }
        }
    }
}
