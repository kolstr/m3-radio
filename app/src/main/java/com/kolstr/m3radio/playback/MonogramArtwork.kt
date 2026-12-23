package com.kolstr.m3radio.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import com.kolstr.m3radio.data.Station
import com.kolstr.m3radio.ui.theme.isNightMode
import com.kolstr.m3radio.ui.theme.materialColorScheme
import java.io.ByteArrayOutputStream
import java.util.LinkedHashMap

/**
 * Generates a fallback station image (initials on a Material dynamic colour) for the media
 * notification when a station has neither a station icon nor album art. Android 13+ derives the
 * media notification tint from this artwork, so the notification follows the dynamic colour too.
 */
internal object MonogramArtwork {
    private const val SIZE_PX = 384
    private const val MAX_CACHE_ENTRIES = 16

    private val cache = object : LinkedHashMap<String, ByteArray>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, ByteArray>?,
        ): Boolean = size > MAX_CACHE_ENTRIES
    }
    private val lock = Any()

    fun forStation(context: Context, station: Station): ByteArray? {
        val darkTheme = isNightMode(context)
        val initials = station.initials
        val key = "${station.uuid}|$initials|$darkTheme"
        synchronized(lock) { cache[key] }?.let { return it }

        return runCatching {
            val scheme = materialColorScheme(context, darkTheme)
            val size = SIZE_PX
            val bitmap = createBitmap(size, size)
            val canvas = Canvas(bitmap)
            canvas.drawColor(scheme.primaryContainer.toArgb())
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = scheme.onPrimaryContainer.toArgb()
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textSize = size * if (initials.length > 1) 0.36f else 0.44f
            }
            val baseline = size / 2f - (paint.ascent() + paint.descent()) / 2f
            canvas.drawText(initials, size / 2f, baseline, paint)
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
            bitmap.recycle()
            output.toByteArray().also { bytes -> synchronized(lock) { cache[key] = bytes } }
        }.getOrNull()
    }
}
