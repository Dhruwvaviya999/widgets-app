package com.example.widgets_app.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.widgets_app.R
import com.example.widgets_app.widget.CALENDAR_PERMISSION
import com.example.widgets_app.widget.RefreshWorker
import com.example.widgets_app.widget.WidgetKind
import com.example.widgets_app.widget.hasCalendarPermission
import com.example.widgets_app.widget.updateWidgets

/** Asks for the calendar once when the editor opens, which is also what a tap on the widget does. */
@Composable
fun CalendarAccess() {
    val context = LocalContext.current
    var isAllowed by remember { mutableStateOf(hasCalendarPermission(context)) }
    var wasAsked by rememberSaveable { mutableStateOf(false) }
    var isDenied by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(RequestPermission()) { isDenied = !it }

    // Runs after the permission dialog and after a visit to the system settings.
    LifecycleResumeEffect(Unit) {
        isAllowed = hasCalendarPermission(context)
        onPauseOrDispose {}
    }
    LaunchedEffect(isAllowed) {
        if (isAllowed) {
            RefreshWorker.sync(context)
            updateWidgets(context, WidgetKind.CALENDAR)
        } else if (!wasAsked) {
            wasAsked = true
            permission.launch(CALENDAR_PERMISSION)
        }
    }

    Text(
        text = stringResource(
            when {
                isAllowed -> R.string.calendar_hint
                isDenied -> R.string.calendar_denied
                else -> R.string.calendar_needed
            },
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
    )
    if (!isAllowed) {
        Button(
            onClick = {
                // Android doesn't show the dialog again after it was denied twice.
                if (isDenied) {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        ),
                    )
                } else {
                    permission.launch(CALENDAR_PERMISSION)
                }
            },
            modifier = Modifier.padding(start = 16.dp, top = 8.dp),
        ) {
            Text(
                stringResource(
                    if (isDenied) R.string.open_settings else R.string.calendar_allow_button,
                ),
            )
        }
    }
}
