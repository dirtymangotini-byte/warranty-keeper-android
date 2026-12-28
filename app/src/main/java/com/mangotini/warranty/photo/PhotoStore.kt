package com.mangotini.warranty.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** App-private photo files. No storage permission is needed. */
class PhotoStore(private val context: Context) {
    val photosDir: File
        get() = File(context.filesDir, "photos").apply { mkdirs() }

    fun file(name: String): File = File(photosDir, name)

    fun exists(name: String): Boolean = file(name).isFile

    fun delete(name: String) {
        file(name).delete()
    }

    fun listNames(): Set<String> =
        photosDir.listFiles()?.filter { it.isFile }?.map { it.name }?.toSet() ?: emptySet()

    fun keepOnly(names: Set<String>) {
        photosDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in names) file.delete()
        }
    }

    fun deleteAll() {
        photosDir.listFiles()?.forEach { it.delete() }
    }

    /** Reads a picked or captured image, applies its rotation and saves a smaller JPEG. */
    suspend fun importFromUri(uri: Uri): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) error("The image could not be read.")

        var sample = 1
        while (maxOf(width, height) / sample > MAX_EDGE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("The image could not be read.")

        val orientation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val rotated = rotate(decoded, orientation)
        if (rotated !== decoded) decoded.recycle()

        val name = "${UUID.randomUUID()}.jpg"
        FileOutputStream(file(name)).use { output ->
            if (!rotated.compress(Bitmap.CompressFormat.JPEG, 85, output)) {
                rotated.recycle()
                file(name).delete()
                error("The image could not be saved.")
            }
        }
        rotated.recycle()
        name
    }

    /** Writes a small sample image. Used only by the emulator UI journey. */
    fun saveSample(): String {
        val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.rgb(37, 107, 91))
        val paint = android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
            textSize = 28f
            isAntiAlias = true
        }
        canvas.drawText("WK", 23f, 57f, paint)
        val name = "fake-${UUID.randomUUID()}.jpg"
        FileOutputStream(file(name)).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bitmap.recycle()
        return name
    }

    private fun rotate(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private companion object {
        const val MAX_EDGE = 2048
    }
}
