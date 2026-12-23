package com.example.widgets_app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.widgets_app.R
import com.example.widgets_app.widget.AppShortcut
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
    if (!isOpen) return

    val context = LocalContext.current
    val apps by produceState<List<Pair<String, String>>?>(null) {
        value = withContext(Dispatchers.IO) { AppShortcut.all(context) }
    }
    AlertDialog(
        onDismissRequest = { isOpen = false },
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
                                .clickable {
                                    isOpen = false
                                    onSelect(component)
                                }
                                .padding(vertical = 14.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { isOpen = false }) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
