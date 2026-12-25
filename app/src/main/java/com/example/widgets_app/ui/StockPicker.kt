package com.example.widgets_app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.widgets_app.R
import com.example.widgets_app.widget.Instrument
import com.example.widgets_app.widget.InstrumentList
import com.example.widgets_app.widget.StockRange
import com.example.widgets_app.widget.StockRefresh
import com.example.widgets_app.widget.WidgetContent
import com.example.widgets_app.widget.search
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Prices are loaded before something is selected, so that the preview can show them right away. */
@Composable
fun StockPicker(content: WidgetContent.Stock, onChange: (WidgetContent.Stock) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Other settings can change while the prices are loading.
    val currentOnChange by rememberUpdatedState(onChange)
    var isOpen by rememberSaveable { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
    var selection by remember { mutableStateOf<Job?>(null) }

    /** Only the last choice counts if there are several in a row. */
    fun select(next: WidgetContent.Stock) {
        val query = next.query ?: return currentOnChange(next)
        selection?.cancel()
        selection = scope.launch {
            message = R.string.stock_price_loading
            val isLoaded = withContext(Dispatchers.IO) { StockRefresh.fetch(context, query) }
            message = if (isLoaded) null else R.string.stock_price_failed
            currentOnChange(next)
        }
    }

    SectionTitle(stringResource(R.string.section_stock))
    content.instrument?.let { InstrumentTexts(it, Modifier.padding(horizontal = 16.dp)) }
    Button(onClick = { isOpen = true }, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(if (content.instrument == null) R.string.stock_choose else R.string.stock_change))
    }
    Text(
        text = stringResource(message ?: R.string.stock_credit),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    SectionTitle(stringResource(R.string.section_range))
    Choices(StockRange.entries, content.range, { it.label }) { select(content.copy(range = it)) }

    if (isOpen) {
        StockDialog(
            onSelect = {
                isOpen = false
                select(content.copy(instrument = it))
            },
            onDismiss = { isOpen = false },
        )
    }
}

@Composable
private fun InstrumentTexts(instrument: Instrument, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            text = instrument.symbol,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "${stringResource(instrument.market.label)} · ${instrument.name}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StockDialog(onSelect: (Instrument) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var all by remember { mutableStateOf<List<Instrument>?>(null) }
    var hasFailed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        hasFailed = false
        try {
            all = withContext(Dispatchers.IO) { InstrumentList(context).load() }
        } catch (_: IOException) {
            hasFailed = true
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.stock_choose)) },
        text = { StockSearch(all, hasFailed, onSelect) },
        confirmButton = {
            if (hasFailed) {
                TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.stock_retry)) }
            }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** [all] is null as long as the list is loading. */
@Composable
internal fun StockSearch(all: List<Instrument>?, hasFailed: Boolean, onSelect: (Instrument) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var matches by remember { mutableStateOf<List<Instrument>?>(null) }
    LaunchedEffect(all, query) {
        matches = all?.let { withContext(Dispatchers.Default) { it.search(query) } }
    }
    Column {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text(stringResource(R.string.stock_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val message = when {
            hasFailed -> R.string.stock_list_failed
            all == null -> R.string.stock_list_loading
            matches?.isEmpty() == true -> R.string.stock_not_found
            else -> null
        }
        // Always equally high, so that the dialog doesn't jump while typing.
        LazyColumn(Modifier.height(320.dp).padding(top = 8.dp)) {
            if (message != null) item { Text(stringResource(message), Modifier.padding(vertical = 10.dp)) }
            items(matches.orEmpty(), key = { it.key }) { instrument ->
                InstrumentTexts(
                    instrument,
                    Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(instrument) }
                        .padding(vertical = 10.dp),
                )
            }
        }
    }
}
