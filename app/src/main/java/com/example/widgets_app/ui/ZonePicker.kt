package com.example.widgets_app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.widgets_app.R
import com.example.widgets_app.widget.WidgetContent.WorldClock.Companion.MAX_ZONES
import com.example.widgets_app.widget.ZoneCity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The cities of the world clock. The last one can't be removed. */
@Composable
fun ZonePicker(zones: List<String>, onChange: (List<String>) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    for (zone in zones) {
        val city = ZoneCity.cityName(zone)
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(city, Modifier.weight(1f))
            IconButton(onClick = { onChange(zones - zone) }, enabled = zones.size > 1) {
                Icon(
                    painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.world_remove, city),
                )
            }
        }
    }
    TextButton(
        onClick = { isOpen = true },
        enabled = zones.size < MAX_ZONES,
        modifier = Modifier.padding(horizontal = 8.dp),
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null)
        Text(stringResource(R.string.world_add), Modifier.padding(start = 8.dp))
    }
    if (isOpen) {
        ZoneDialog(
            onSelect = {
                isOpen = false
                if (it !in zones) onChange(zones + it)
            },
            onDismiss = { isOpen = false },
        )
    }
}

@Composable
private fun ZoneDialog(onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val all by produceState(emptyList<ZoneCity>()) {
        value = withContext(Dispatchers.Default) { ZoneCity.all() }
    }
    val name = query.trim()
    val matches = all.filter {
        it.city.contains(name, ignoreCase = true) || it.country.contains(name, ignoreCase = true)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.world_add)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.world_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                // Always equally high, so that the dialog doesn't jump while typing.
                LazyColumn(Modifier.height(320.dp).padding(top = 8.dp)) {
                    items(matches, key = { it.id }) { zone ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(zone.id) }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(
                                text = zone.city,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(zone.country, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
