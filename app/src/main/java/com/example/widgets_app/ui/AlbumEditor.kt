package com.example.widgets_app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.widgets_app.R
import com.example.widgets_app.widget.AlbumInterval
import com.example.widgets_app.widget.PhotoStore
import com.example.widgets_app.widget.WidgetContent
import com.example.widgets_app.widget.WidgetContent.Album.Companion.MAX_PHOTOS
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Chooses the photos with the system's picker, which needs no permission, and copies them. */
@Composable
fun AlbumEditor(content: WidgetContent.Album, onChange: (WidgetContent.Album) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Other settings can change while the photos are copied.
    val current by rememberUpdatedState(content)
    val currentOnChange by rememberUpdatedState(onChange)
    var message by remember { mutableStateOf<Int?>(null) }
    val picker = rememberLauncherForActivityResult(PickMultipleVisualMedia(MAX_PHOTOS)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        message = R.string.photo_loading
        scope.launch {
            val room = MAX_PHOTOS - current.photos.size
            val added = withContext(Dispatchers.IO) {
                uris.take(room).map {
                    try {
                        PhotoStore.add(context, it)
                    } catch (_: IOException) {
                        null
                    }
                }
            }
            currentOnChange(current.copy(photos = (current.photos + added.filterNotNull()).take(MAX_PHOTOS)))
            message = when {
                null in added -> R.string.album_some_failed
                uris.size > room -> R.string.album_full
                else -> null
            }
        }
    }

    val isFull = content.photos.size >= MAX_PHOTOS
    SectionTitle(stringResource(R.string.section_photos, content.photos.size, MAX_PHOTOS))
    PhotoRow(content.photos) { photo -> onChange(content.copy(photos = content.photos - photo)) }
    Button(
        onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
        enabled = !isFull && message != R.string.photo_loading,
        modifier = Modifier.padding(horizontal = 16.dp),
    ) { Text(stringResource(R.string.album_add)) }
    message?.let {
        Text(
            // Only one of the messages has a number in it.
            text = stringResource(it, MAX_PHOTOS),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
    SectionTitle(stringResource(R.string.section_interval))
    Choices(AlbumInterval.entries, content.interval, { it.label }) { onChange(content.copy(interval = it)) }
}

@Composable
internal fun PhotoRow(photos: List<String>, onRemove: (String) -> Unit) {
    val context = LocalContext.current
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(bottom = if (photos.isEmpty()) 0.dp else 8.dp),
    ) {
        itemsIndexed(photos, key = { _, photo -> photo }) { index, photo ->
            val picture by produceState<ImageBitmap?>(null, photo) {
                value = withContext(Dispatchers.IO) { PhotoStore.load(context, photo)?.asImageBitmap() }
            }
            Box(
                Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                picture?.let {
                    Image(it, contentDescription = null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                }
                IconButton(
                    onClick = { onRemove(photo) },
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.album_remove, index + 1),
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surface, CircleShape)
                            .padding(4.dp)
                            .size(16.dp),
                    )
                }
            }
        }
    }
}

private val AlbumInterval.label
    get() = when (this) {
        AlbumInterval.TAP -> R.string.interval_tap
        AlbumInterval.QUARTER -> R.string.interval_quarter
        AlbumInterval.HOUR -> R.string.interval_hour
        AlbumInterval.DAY -> R.string.interval_day
    }
