package com.kolstr.m3radio.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** Stores user-picked station icons in the app's private files directory. */
class CustomArtworkStorage(private val context: Context) {
    private val directory: File
        get() = File(context.filesDir, DIRECTORY)

    suspend fun save(stationUuid: String, source: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_SIZE)
            }
            val bitmap = resolver.openInputStream(source)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return@runCatching null

            val dir = directory
            if (!dir.exists() && !dir.mkdirs()) {
                bitmap.recycle()
                return@runCatching null
            }
            val file = File(dir, "${safeName(stationUuid)}-${System.currentTimeMillis()}.png")
            val written = FileOutputStream(file).use { output ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
            }
            bitmap.recycle()
            if (!written) {
                file.delete()
                return@runCatching null
            }
            Uri.fromFile(file).toString()
        }.getOrNull()
    }

    fun delete(artworkUri: String) {
        if (artworkUri.isBlank()) return
        val uri = Uri.parse(artworkUri)
        if (uri.scheme != "file") return
        val path = uri.path ?: return
        val file = File(path)
        if (file.exists()) file.delete()
    }

    private fun safeName(value: String): String =
        value.replace(Regex("[^A-Za-z0-9_-]"), "_").ifEmpty { "station" }

    private fun sampleSize(width: Int, height: Int, maxSize: Int): Int {
        var sample = 1
        while ((width / sample) > maxSize || (height / sample) > maxSize) {
            sample *= 2
        }
        return sample
    }

    private companion object {
        const val DIRECTORY = "custom_artwork"
        const val MAX_SIZE = 512
    }
}
