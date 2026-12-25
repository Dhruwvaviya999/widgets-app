package com.example.widgets_app.ui

import android.content.Context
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
import com.example.widgets_app.widget.BLUETOOTH_PERMISSION
import com.example.widgets_app.widget.Music
import com.example.widgets_app.widget.MusicListenerService
import com.example.widgets_app.widget.SoundWorker
import com.example.widgets_app.widget.WidgetKind
import com.example.widgets_app.widget.hasBluetoothPermission
import com.example.widgets_app.widget.LockService
import com.example.widgets_app.widget.hasSilentAccess
import com.example.widgets_app.widget.updateWidgets

/** For the title and the picture of the music. The user has to turn this on in the system settings. */
@Composable
fun MusicAccess() {
    val context = LocalContext.current
    Access(
        read = Music::hasAccess,
        onAllowed = {
            MusicListenerService.sync(context)
            Music.KINDS.forEach { updateWidgets(context, it) }
        },
        hint = { if (it) R.string.music_access_given else R.string.music_access_needed },
        button = R.string.music_access_button,
        onAsk = {
            context.open(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    Music.listener(context).flattenToString(),
                ),
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
            )
        },
    )
}

/** To silence the phone. The user has to turn this on in the system settings, too. */
@Composable
fun SilentAccess() {
    val context = LocalContext.current
    Access(
        read = ::hasSilentAccess,
        onAllowed = { SoundWorker.KINDS.forEach { updateWidgets(context, it) } },
        hint = { if (it) R.string.sound_access_given else R.string.sound_access_needed },
        button = R.string.music_access_button,
        onAsk = { context.open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) },
    )
}

/** To lock the phone. The user has to turn the service on in the system settings. */
@Composable
fun LockAccess() {
    val context = LocalContext.current
    Access(
        read = LockService::isOn,
        onAllowed = { updateWidgets(context, WidgetKind.LOCK) },
        hint = { if (it) R.string.lock_access_given else R.string.lock_access_needed },
        button = R.string.music_access_button,
        onAsk = { context.open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
    )
}

/** For the battery of earphones. */
@Composable
fun EarbudsAccess() {
    val context = LocalContext.current
    var isDenied by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(RequestPermission()) { isDenied = !it }
    Access(
        read = ::hasBluetoothPermission,
        onAllowed = { updateWidgets(context, WidgetKind.EARBUDS) },
        hint = { if (isDenied && !it) R.string.bluetooth_denied else R.string.earbuds_hint },
        button = if (isDenied) R.string.open_settings else R.string.earbuds_allow,
        onAsk = {
            // Android doesn't show the dialog again after it was denied twice.
            if (isDenied) {
                context.open(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            } else {
                permission.launch(BLUETOOTH_PERMISSION)
            }
        },
    )
}

/** An explanation, and a button as long as the access is missing. */
@Composable
private fun Access(
    read: (Context) -> Boolean,
    onAllowed: () -> Unit,
    hint: (Boolean) -> Int,
    button: Int,
    onAsk: () -> Unit,
) {
    val context = LocalContext.current
    var isAllowed by remember { mutableStateOf(read(context)) }
    // Runs after the permission dialog and after a visit to the system settings.
    LifecycleResumeEffect(Unit) {
        isAllowed = read(context)
        onPauseOrDispose {}
    }
    LaunchedEffect(isAllowed) { if (isAllowed) onAllowed() }

    Text(
        text = stringResource(hint(isAllowed)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
    )
    if (!isAllowed) {
        Button(onClick = onAsk, modifier = Modifier.padding(start = 16.dp, top = 8.dp)) {
            Text(stringResource(button))
        }
    }
}

/** Opens the first of [intents] that this phone has a screen for. */
private fun Context.open(vararg intents: Intent) {
    for (intent in intents) {
        if (runCatching { startActivity(intent) }.isSuccess) return
    }
}
