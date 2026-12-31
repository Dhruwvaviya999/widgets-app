package com.example.widgets_app.ui

import android.app.Activity
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.example.widgets_app.R
import com.example.widgets_app.widget.QuickButton

/** Says that there is no app for the tapped button, unless one has been installed since the widget was drawn. */
class QuickButtonActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val button = QuickButton.entries.firstOrNull { it.name == intent.action }
        if (button != null && button.intents().none(::open)) {
            Toast.makeText(this, R.string.button_no_app, Toast.LENGTH_LONG).show()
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
        fun pendingIntent(context: Context, button: QuickButton): PendingIntent = appPendingIntent(
            context,
            button.intents(),
            otherwise = Intent(context, QuickButtonActivity::class.java).setAction(button.name),
        )
    }
}
