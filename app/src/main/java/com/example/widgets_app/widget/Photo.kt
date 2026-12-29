package com.example.widgets_app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.net.Uri
import android.util.LruCache
import androidx.core.graphics.createBitmap
import com.example.widgets_app.R
import java.io.File
import java.io.IOException
import java.time.Duration
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Small copies of the chosen photos in the app's own storage. A config stores the file name. */
object PhotoStore {
    /** A picture that comes with the app, for the gallery and the widget picker. */
    const val SAMPLE = "sample"

    private const val MAX_SIDE = 800

    /** Long enough for a photo that was chosen in an editor that is still open. */
    private val MAX_UNUSED_AGE = Duration.ofDays(1)

    // Returning the same instance matters too: RemoteViews stores a shared bitmap only once.
    private val bitmaps = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private fun folder(context: Context) = File(context.filesDir, "photos")

    /** Copies the picture and returns the name for [load]. Not for the main thread. */
    @Throws(IOException::class)
    fun add(context: Context, uri: Uri): String {
        // Also turns the picture the right way up.
        val photo = try {
            ImageDecoder.decodeBitmap(
                ImageDecoder.createSource(context.contentResolver, uri),
            ) { decoder, info, _ ->
                val (width, height) = info.size.run { width to height }
                val scale = min(1f, MAX_SIDE / max(width, height).toFloat())
                decoder.setTargetSize(
                    (width * scale).roundToInt().coerceAtLeast(1),
                    (height * scale).roundToInt().coerceAtLeast(1),
                )
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } catch (e: RuntimeException) {
            // Such as a SecurityException if the photo app doesn't let us read it any more.
            throw IOException(e)
        }
        val file = File(folder(context).apply { mkdirs() }, "${UUID.randomUUID()}.webp")
        val isSaved = file.outputStream().use {
            photo.compress(Bitmap.CompressFormat.WEBP_LOSSY, 90, it)
        }
        if (!isSaved) {
            file.delete()
            throw IOException("Couldn't save the photo")
        }
        return file.name
    }

    /** Null if the file is gone. */
    fun load(context: Context, name: String): Bitmap? = bitmaps[name] ?: run {
        val bitmap = if (name == SAMPLE) {
            val drawable = context.getDrawable(R.drawable.photo_sample) ?: return null
            createBitmap(400, 400).also {
                drawable.setBounds(0, 0, it.width, it.height)
                drawable.draw(Canvas(it))
            }
        } else {
            BitmapFactory.decodeFile(File(folder(context), name).path)
        }
        bitmap?.also { bitmaps.put(name, it) }
    }

    /** The middle of the photo, cut out in [shape]. */
    fun loadInShape(context: Context, name: String, shape: WidgetShape, sidePx: Int): Bitmap? {
        val key = "$name $shape $sidePx"
        bitmaps[key]?.let { return it }
        val photo = load(context, name) ?: return null
        val mask = shape.bitmap(sidePx) ?: return null
        val side = min(photo.width, photo.height)
        val left = (photo.width - side) / 2
        val top = (photo.height - side) / 2
        val result = createBitmap(sidePx, sidePx)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        Canvas(result).run {
            // Without a target the mask would be scaled if it was drawn before the display size changed.
            val target = Rect(0, 0, sidePx, sidePx)
            drawBitmap(mask, null, target, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            drawBitmap(photo, Rect(left, top, left + side, top + side), target, paint)
        }
        bitmaps.put(key, result)
        return result
    }

    /** Deletes the photos in [names] that no widget uses any more. */
    fun deleteUnused(context: Context, names: Collection<String>) {
        val used = WidgetConfigStore(context).photos()
        names.filter { it !in used }.forEach { File(folder(context), it).delete() }
    }

    /** Deletes what is left of editors that were closed without saving. */
    fun deleteAbandoned(context: Context) {
        val limit = System.currentTimeMillis() - MAX_UNUSED_AGE.toMillis()
        val files = folder(context).listFiles().orEmpty().filter { it.lastModified() < limit }
        deleteUnused(context, files.map { it.name })
    }
}
