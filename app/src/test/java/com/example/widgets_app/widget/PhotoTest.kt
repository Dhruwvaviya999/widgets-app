package com.example.widgets_app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.IOException
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [31, 37])
class PhotoTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = WidgetConfigStore(context)
    private val folder = File(context.filesDir, "photos")

    private fun picture(width: Int, height: Int): Uri {
        val file = File.createTempFile("picture", ".png", context.cacheDir)
        val bitmap = createBitmap(width, height).apply { eraseColor(Color.RED) }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(file)
    }

    private fun save(appWidgetId: Int, photo: String) =
        store.save(appWidgetId, WidgetConfig(content = WidgetContent.Photo(photo)))

    private fun files() = folder.list().orEmpty().toSet()

    @Test
    fun copiesAreScaledDownButNeverUp() {
        val large = PhotoStore.load(context, PhotoStore.add(context, picture(2400, 1200)))!!
        assertEquals(800 to 400, large.width to large.height)
        val small = PhotoStore.load(context, PhotoStore.add(context, picture(60, 90)))!!
        assertEquals(60 to 90, small.width to small.height)
    }

    @Test
    fun theShapeCutsOffTheCorners() {
        val name = PhotoStore.add(context, picture(900, 500))
        val cut = PhotoStore.loadInShape(context, name, WidgetShape.CIRCLE, 360)!!
        assertEquals(360 to 360, cut.width to cut.height)
        assertEquals(0, Color.alpha(cut.getPixel(2, 2)))
        val center = cut.getPixel(180, 180)
        assertTrue(Color.alpha(center) == 255 && Color.red(center) > 240 && Color.blue(center) < 15)
        assertNull(PhotoStore.loadInShape(context, "gone.webp", WidgetShape.CIRCLE, 360))
    }

    @Test
    fun somethingThatIsNotAPictureLeavesNothingBehind() {
        val file = File(context.cacheDir, "text.jpg").apply { writeText("not a picture") }
        assertThrows(IOException::class.java) { PhotoStore.add(context, Uri.fromFile(file)) }
        assertThrows(IOException::class.java) {
            PhotoStore.add(context, Uri.fromFile(File(context.cacheDir, "missing.jpg")))
        }
        assertEquals(emptySet<String>(), files())
    }

    @Test
    fun removingAWidgetDeletesItsPhotoUnlessAnotherOneUsesIt() {
        val shared = PhotoStore.add(context, picture(10, 10))
        val single = PhotoStore.add(context, picture(10, 10))
        save(1, shared)
        save(2, shared)
        save(3, single)
        remove(1, 3)
        assertEquals(setOf(shared), files())
        remove(2)
        assertEquals(emptySet<String>(), files())
    }

    /** The system sends one broadcast for each removed widget. */
    private fun remove(vararg appWidgetIds: Int) = appWidgetIds.forEach {
        PhotoWidgetProvider().onReceive(
            context,
            Intent(AppWidgetManager.ACTION_APPWIDGET_DELETED)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, it),
        )
    }

    @Test
    fun onlyOldUnusedPhotosAreCleanedUp() {
        val used = PhotoStore.add(context, picture(10, 10))
        val old = PhotoStore.add(context, picture(10, 10))
        val new = PhotoStore.add(context, picture(10, 10))
        save(1, used)
        val twoDaysAgo = System.currentTimeMillis() - Duration.ofDays(2).toMillis()
        for (name in listOf(used, old)) assertTrue(File(folder, name).setLastModified(twoDaysAgo))
        PhotoStore.deleteAbandoned(context)
        assertEquals(setOf(used, new), files())
    }

    @Test
    fun thePreviewHasAPicture() {
        assertNotNull(PhotoStore.loadInShape(context, PhotoStore.SAMPLE, WidgetShape.FLOWER, 360))
    }
}
