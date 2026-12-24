package com.example.widgets_app.widget

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import android.util.LruCache
import androidx.core.graphics.createBitmap

/** An app that can be opened, with its icon. */
class AppShortcut(
    val component: ComponentName,
    val label: String,
    val icon: Bitmap,
    /** True for a one-color icon that takes the color of the widget. */
    val isThemed: Boolean,
) {
    /** A one-color icon as a hole in a [WidgetShape], or the icon itself if it has its own colors. */
    val badge: Bitmap by lazy { if (isThemed) Masks.badge(icon) else icon }

    companion object {
        /** Stands for any app in the gallery. Shows this app. */
        const val SAMPLE = "sample"
        private const val ICON_PX = 192
        private val cache = LruCache<String, AppShortcut>(24)

        /** Null if the app was removed. */
        fun load(context: Context, name: String): AppShortcut? {
            val packages = context.packageManager
            val component = if (name == SAMPLE) {
                packages.getLaunchIntentForPackage(context.packageName)?.component
            } else {
                ComponentName.unflattenFromString(name)
            } ?: return null
            return try {
                val installed = packages.getPackageInfo(component.packageName, 0).lastUpdateTime
                val key = "$component $installed ${context.resources.configuration.locales}"
                cache[key] ?: read(packages, component).also { cache.put(key, it) }
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }

        private fun read(packages: PackageManager, component: ComponentName): AppShortcut {
            val activity = packages.getActivityInfo(component, 0)
            val drawable = activity.loadIcon(packages)
            val themed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                (drawable as? AdaptiveIconDrawable)?.monochrome
            } else {
                null
            }
            val icon = if (themed != null) {
                createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ALPHA_8)
            } else {
                createBitmap(ICON_PX, ICON_PX)
            }
            // The layers of an adaptive icon are larger than what is visible of them.
            val margin = if (themed != null) ICON_PX / 4 else 0
            (themed ?: drawable).run {
                setBounds(-margin, -margin, ICON_PX + margin, ICON_PX + margin)
                draw(Canvas(icon))
            }
            return AppShortcut(
                component, activity.loadLabel(packages).toString(), icon, isThemed = themed != null,
            )
        }

        /** Every app in the launcher, by name: its component and its label. */
        fun all(context: Context): List<Pair<String, String>> {
            val packages = context.packageManager
            return packages.queryIntentActivities(launcherIntent(), 0)
                .map {
                    ComponentName(it.activityInfo.packageName, it.activityInfo.name)
                        .flattenToString() to it.loadLabel(packages).toString()
                }
                .distinctBy { it.first }
                .sortedBy { it.second.lowercase() }
        }

        private fun launcherIntent() =
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        fun openIntent(name: String): Intent = launcherIntent()
            .setComponent(ComponentName.unflattenFromString(name))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
    }
}
