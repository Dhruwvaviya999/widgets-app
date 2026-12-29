package com.example.widgets_app.ui

import android.app.Activity
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.widget.Toast
import androidx.annotation.StringRes
import com.example.widgets_app.R
import com.example.widgets_app.widget.QuickButton

/** An app of the phone that a tap on a widget opens. */
enum class AppTarget(
    /** What to say if nothing could be opened. */
    @get:StringRes val failure: Int = R.string.button_no_app,
) {
    WEATHER, CLOCK, STOPWATCH, SEARCH, GEMINI, INCOGNITO(R.string.search_incognito_failed), LENS;

    /** What to open. The later ones are for phones without an app for the earlier ones. */
    fun intents(context: Context): List<Intent> = when (this) {
        WEATHER -> buildList {
            add(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_WEATHER))
            // Few weather apps say that they are one, so their names have to do.
            addAll(launchers(context).filter { "weather" in it.`package`.orEmpty() })
            add(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=weather")))
        }
        CLOCK -> listOf(Intent(AlarmClock.ACTION_SHOW_ALARMS))
        // Only some clock apps can be asked for their stopwatch. The others open where they were left.
        STOPWATCH -> buildList {
            add(Intent("com.android.deskclock.action.SHOW_STOPWATCH"))
            val clock = Intent(AlarmClock.ACTION_SHOW_ALARMS)
                .resolveActivity(context.packageManager)?.packageName
            clock?.let(context.packageManager::getLaunchIntentForPackage)?.let(::add)
            add(Intent(AlarmClock.ACTION_SHOW_ALARMS))
        }
        SEARCH -> QuickButton.SEARCH.intents()
        GEMINI -> listOfNotNull(
            context.packageManager.getLaunchIntentForPackage("com.google.android.apps.bard"),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app")),
        )
        // Chrome turns this on when it has been opened for the first time. Never fall back to a normal
        // tab: nobody would notice that it isn't private.
        INCOGNITO -> Intent("org.chromium.chrome.browser.incognito.OPEN_PRIVATE_TAB").let {
            listOf(Intent(it).setPackage("com.android.chrome"), it)
        }
        LENS -> listOfNotNull(
            // What other launchers use for the camera of Lens in the Google app.
            Intent(Intent.ACTION_VIEW, Uri.parse("google://lens"))
                .setComponent(
                    ComponentName(
                        "com.google.android.googlequicksearchbox",
                        "com.google.android.apps.search.lens.LensExportedActivity",
                    ),
                )
                .putExtra("LensHomescreenShortcut", true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK),
            context.packageManager.getLaunchIntentForPackage("com.google.ar.lens"),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google.com")),
        )
    }

    private fun launchers(context: Context): List<Intent> {
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return context.packageManager.queryIntentActivities(main, 0)
            .map { it.activityInfo.packageName }
            .filter { it != context.packageName }
            .distinct()
            .mapNotNull(context.packageManager::getLaunchIntentForPackage)
    }
}

/**
 * Opens an app like the weather or the clock from a widget. The widget could do that itself, but then nothing
 * would happen on a phone without such an app.
 */
class OpenAppActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val target = AppTarget.entries.firstOrNull { it.name == intent.action }
        if (target != null && target.intents(this).none(::open)) {
            Toast.makeText(this, target.failure, Toast.LENGTH_LONG).show()
        }
        finish()
    }

    private fun open(intent: Intent): Boolean = try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        // The app doesn't let others open this part of it.
        false
    }

    companion object {
        fun pendingIntent(context: Context, target: AppTarget): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, OpenAppActivity::class.java)
                .setAction(target.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
