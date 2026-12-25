@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.widgets_app.ui

import android.util.SizeF
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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

private val WidgetGroup.icon: Int
    get() = when (this) {
        WidgetGroup.CLOCK -> R.drawable.ic_alarm
        WidgetGroup.WEATHER -> R.drawable.ic_drop
        WidgetGroup.MARKET -> R.drawable.ic_trend
        WidgetGroup.MUSIC -> R.drawable.ic_music
        WidgetGroup.PHONE -> R.drawable.ic_bolt
        WidgetGroup.PLANNING -> R.drawable.ic_calendar
        WidgetGroup.SHORTCUTS -> R.drawable.ic_apps
    }

/** Every widget that can be added, or only those of the chosen group. */
@Composable
fun GalleryScreen(onCreate: (WidgetKind) -> Unit, modifier: Modifier = Modifier) {
    var chosen by rememberSaveable { mutableStateOf<WidgetGroup?>(null) }
    Column(modifier.fillMaxSize()) {
        GroupChips(chosen) { chosen = it }
        // Another group starts at its top.
        key(chosen) {
            WidgetGrid(Modifier.weight(1f)) {
                for (group in chosen?.let(::listOf) ?: WidgetGroup.entries) {
                    if (chosen == null) groupTitle(group)
                    widgetCards(WidgetKind.entries.filter { it.group == group }, onCreate)
                }
            }
        }
    }
}

@Composable
private fun GroupChips(chosen: WidgetGroup?, onChoose: (WidgetGroup?) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (group in listOf(null) + WidgetGroup.entries) {
            FilterChip(
                selected = group == chosen,
                onClick = { onChoose(group) },
                label = { Text(stringResource(group?.title ?: R.string.group_all)) },
                leadingIcon = {
                    Icon(
                        painterResource(group?.icon ?: R.drawable.ic_gallery),
                        contentDescription = null,
                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                    )
                },
                shape = CircleShape,
            )
        }
    }
}

private fun LazyGridScope.groupTitle(group: WidgetGroup) {
    item(key = "group ${group.name}", span = { GridItemSpan(maxLineSpan) }) {
        Text(
            text = stringResource(group.title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(top = 12.dp)
                .semantics { heading() },
        )
    }
}

/** Wide widgets get twice the space. They come last, so that they leave no gaps between the others. */
private fun LazyGridScope.widgetCards(kinds: List<WidgetKind>, onCreate: (WidgetKind) -> Unit) {
    val (wide, narrow) = kinds.partition { isWide(it.defaultSize) }
    items(
        items = narrow + wide,
        key = { it.name },
        span = {
            val isAlone = maxLineSpan == 2 && narrow.size % 2 == 1 && it == narrow.last()
            GridItemSpan(if (isAlone || it in wide) minOf(2, maxLineSpan) else 1)
        },
    ) { kind ->
        WidgetCard(
            kind = kind,
            config = kind.previewConfig,
            size = kind.defaultSize,
            description = stringResource(kind.description),
            onClick = { onCreate(kind) },
        )
    }
}

private fun isWide(size: SizeF) = size.width >= 1.6f * size.height && size.width >= 240f

/** The widgets that are on the home screen now. */
@Composable
fun PlacedScreen(
    widgets: List<PlacedWidget>,
    onEdit: (PlacedWidget) -> Unit,
    modifier: Modifier = Modifier,
    onOpenGallery: () -> Unit = {},
) {
    if (widgets.isEmpty()) {
        NothingPlaced(onOpenGallery, modifier)
        return
    }
    WidgetGrid(modifier) {
        items(
            items = widgets,
            key = { it.appWidgetId },
            span = { GridItemSpan(if (isWide(it.size)) minOf(2, maxLineSpan) else 1) },
        ) { widget ->
            WidgetCard(widget.kind, widget.config, widget.size, description = null) { onEdit(widget) }
        }
    }
}

@Composable
private fun NothingPlaced(onOpenGallery: () -> Unit, modifier: Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Cookie9Sided.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_gallery),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(48.dp),
            )
        }
        Text(
            text = stringResource(R.string.placed_empty),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 24.dp),
        )
        Text(
            text = stringResource(R.string.placed_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
        )
        Button(onClick = onOpenGallery) { Text(stringResource(R.string.placed_open_gallery)) }
    }
}

@Composable
private fun WidgetGrid(modifier: Modifier, content: LazyGridScope.() -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        content = content,
    )
}

/** The widget on something like a wallpaper, and its name below that. */
@Composable
private fun WidgetCard(
    kind: WidgetKind,
    config: WidgetConfig,
    size: SizeF,
    description: String?,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.extraLarge
    // Low widgets don't need as much. Cards next to each other stay equally high.
    val height = if (isWide(size)) size.height.coerceIn(88f, 176f).dp else 144.dp
    Column(
        modifier = Modifier
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(colors.primaryContainer, colors.tertiaryContainer)), shape)
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            WidgetPreview(
                kind, config, Modifier.fillMaxWidth().height(height), size,
            )
        }
        Column(Modifier.padding(start = 8.dp, top = 10.dp, end = 8.dp, bottom = 8.dp)) {
            Text(
                text = stringResource(kind.title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}
