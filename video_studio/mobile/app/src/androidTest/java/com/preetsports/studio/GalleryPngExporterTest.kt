package com.preetsports.studio

import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class GalleryPngExporterTest {
    @Test
    fun exportsPngIntoPicturesPreetSportsAndCanReadItBack() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = File(context.cacheDir, "gallery-export-test.png")
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        source.outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        }
        bitmap.recycle()

        var exportedUri: android.net.Uri? = null
        try {
            exportedUri = GalleryPngExporter.export(context, source, "preet-gallery-smoke-test.png")
            val projection = arrayOf(
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.RELATIVE_PATH,
                MediaStore.Images.Media.MIME_TYPE
            )
            context.contentResolver.query(exportedUri, projection, null, null, null)?.use { cursor ->
                assertEquals(true, cursor.moveToFirst())
                val name = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME))
                val path = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH))
                val mime = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE))
                assertEquals("preet-gallery-smoke-test.png", name)
                assertNotNull(path)
                assertEquals("image/png", mime)
                assertEquals(true, path.contains("Preet Sports"))
            } ?: error("MediaStore query returned no cursor")
            context.contentResolver.openInputStream(exportedUri)?.use { input ->
                assertEquals(0x89, input.read())
                assertEquals(0x50, input.read())
            } ?: error("Exported Gallery file could not be opened")
        } finally {
            exportedUri?.let { context.contentResolver.delete(it, null, null) }
            source.delete()
        }
    }
}
