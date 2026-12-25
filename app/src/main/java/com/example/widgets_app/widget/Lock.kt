package com.example.widgets_app.widget

import android.accessibilityservice.AccessibilityService
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.SizeF
import android.view.accessibility.AccessibilityEvent
import android.widget.RemoteViews
import com.example.widgets_app.R
import java.lang.ref.WeakReference
import kotlin.math.min

/**
 * Locks the phone as the power button does, so that the fingerprint still unlocks it. Android lets
 * only an accessibility service do that, which the user has to turn on in the settings. It asks for
 * no events and can't read the screen.
 */
class LockService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Nothing of what happens on the screen.
        serviceInfo = serviceInfo?.apply { eventTypes = 0 }
        running = WeakReference(this)
        updateWidgets(this, WidgetKind.LOCK)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        running = null
        updateWidgets(this, WidgetKind.LOCK)
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    companion object {
        private var running: WeakReference<LockService>? = null

        /** Whether the user has turned the service on. It may still be starting. */
        fun isOn(context: Context): Boolean {
            val name = ComponentName(context, LockService::class.java)
            val enabled = Settings.Secure.getString(
                context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == name }
        }

        /** False if the service isn't running. */
        fun lock(): Boolean = running?.get()?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true
    }
}

class LockWidgetProvider : BaseWidgetProvider(WidgetKind.LOCK) {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_LOCK) LockService.lock()
    }

    companion object {
        private const val ACTION_LOCK = "com.example.widgets_app.action.LOCK"

        fun lockIntent(context: Context): PendingIntent = tapIntent(context, WidgetKind.LOCK, ACTION_LOCK, 0)
    }
}

/** A lock, paler as long as the service is off: then a tap opens the editor, which explains it. */
internal fun RemoteViews.bindLock(context: Context, colors: PaletteColors, size: SizeF) =
    Stage(context, this, size).run {
        val side = 0.5f * min(width, height)
        icon(
            Box.square(width / 2, height / 2, side), R.drawable.ic_lock, colors.highlight,
            if (LockService.isOn(context)) 0xFF else 0x70,
        )
        setContentDescription(android.R.id.background, context.getString(R.string.widget_lock))
    }
