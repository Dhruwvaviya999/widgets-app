package com.example.widgets_app.ui

import android.util.SizeF
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.widgets_app.R
import com.example.widgets_app.widget.WidgetConfig
import com.example.widgets_app.widget.WidgetGroup
import com.example.widgets_app.widget.WidgetKind

/** A widget on the home screen, with the size in dp that it has there. */
data class PlacedWidget(
    val appWidgetId: Int,
    val kind: WidgetKind,
    val config: WidgetConfig,
    val size: SizeF,
)

/** Every widget that can be added. */
@Composable
fun GalleryScreen(onCreate: (WidgetKind) -> Unit, modifier: Modifier = Modifier) {
    WidgetGrid(modifier) {
        for (group in WidgetGroup.entries) {
            item(key = "group ${group.name}", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(group.title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(start = 4.dp, top = 8.dp)
                        .semantics { heading() },
                )
            }
            items(WidgetKind.entries.filter { it.group == group }, key = { it.name }) { kind ->
                WidgetCard(
                    kind = kind,
                    config = kind.previewConfig,
                    size = kind.defaultSize,
                    description = stringResource(kind.description),
                    onClick = { onCreate(kind) },
                )
            }
        }
    }
}

/** The widgets that are on the home screen now. */
@Composable
fun PlacedScreen(
    widgets: List<PlacedWidget>,
    onEdit: (PlacedWidget) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (widgets.isEmpty()) {
        Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.placed_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    WidgetGrid(modifier) {
        items(widgets, key = { it.appWidgetId }) { widget ->
            WidgetCard(widget.kind, widget.config, widget.size, description = null) { onEdit(widget) }
        }
    }
}

@Composable
private fun WidgetGrid(modifier: Modifier, content: LazyGridScope.() -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun WidgetCard(
    kind: WidgetKind,
    config: WidgetConfig,
    size: SizeF,
    description: String?,
    onClick: () -> Unit,
) {
    Card(onClick = onClick) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WidgetPreview(kind, config, Modifier.fillMaxWidth().height(136.dp), size)
            Text(
                text = stringResource(kind.title),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 12.dp),
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    // Keeps the cards in a row equally high.
                    minLines = 2,
                )
            }
        }
    }
}
