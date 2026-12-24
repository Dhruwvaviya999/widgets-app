package com.example.widgets_app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.widgets_app.R
import com.example.widgets_app.widget.AppShortcut
import com.example.widgets_app.widget.WidgetContent.Dock.Companion.MAX_APPS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Chooses one of the apps in the launcher. */
@Composable
fun AppPicker(selected: String?, onSelect: (String) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    Button(
        onClick = { isOpen = true },
        modifier = Modifier.padding(start = 16.dp, top = 16.dp),
    ) { Text(stringResource(if (selected == null) R.string.app_choose else R.string.app_change)) }
    if (isOpen) {
        AppDialog(
            onSelect = {
                isOpen = false
                onSelect(it)
            },
            onDismiss = { isOpen = false },
        )
    }
}

/** The apps of a dock, in the order in which they are shown. */
@Composable
fun DockEditor(components: List<String>, onChange: (List<String>) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    SectionTitle(stringResource(R.string.section_apps, components.size, MAX_APPS))
    components.forEachIndexed { index, component ->
        val app = remember(component) { AppShortcut.load(context, component) }
        val label = app?.label ?: stringResource(R.string.app_removed)
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, Modifier.weight(1f))
            IconButton(
                onClick = {
                    onChange((components - component).toMutableList().apply { add(index - 1, component) })
                },
                enabled = index > 0,
            ) {
                Icon(
                    painterResource(R.drawable.ic_arrow_up),
                    contentDescription = stringResource(R.string.dock_forward, label),
                )
            }
            IconButton(onClick = { onChange(components - component) }) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.world_remove, label),
                )
            }
        }
    }
    TextButton(
        onClick = { isOpen = true },
        enabled = components.size < MAX_APPS,
        modifier = Modifier.padding(horizontal = 8.dp),
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null)
        Text(stringResource(R.string.dock_add), Modifier.padding(start = 8.dp))
    }
    if (isOpen) {
        AppDialog(
            onSelect = {
                isOpen = false
                if (it !in components) onChange(components + it)
            },
            onDismiss = { isOpen = false },
        )
    }
}

@Composable
private fun AppDialog(onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val apps by produceState<List<Pair<String, String>>?>(null) {
        value = withContext(Dispatchers.IO) { AppShortcut.all(context) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_choose)) },
        text = {
            val all = apps
            if (all == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(all, key = { it.first }) { (component, label) ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(component) }
                                .padding(vertical = 14.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
