package com.kolstr.m3radio.playback

import androidx.annotation.OptIn
import androidx.media3.cast.DefaultMediaItemConverter
import androidx.media3.cast.MediaItemConverter
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import com.google.android.gms.cast.MediaQueueItem

/**
 * Adds an audio MIME type when casting, because the Cast receiver needs a content type and many
 * radio stream URLs have no file extension to infer it from.
 */
@OptIn(UnstableApi::class)
class StationMediaItemConverter : MediaItemConverter {
    private val delegate = DefaultMediaItemConverter()

    override fun toMediaQueueItem(mediaItem: MediaItem): MediaQueueItem {
        val withMimeType = if (mediaItem.localConfiguration?.mimeType == null) {
            mediaItem.buildUpon().setMimeType(inferMimeType(mediaItem)).build()
        } else {
            mediaItem
        }
        return delegate.toMediaQueueItem(withMimeType)
    }

    override fun toMediaItem(mediaQueueItem: MediaQueueItem): MediaItem =
        delegate.toMediaItem(mediaQueueItem)

    internal fun inferMimeType(mediaItem: MediaItem): String {
        val station = mediaItem.stationOrNull()
        return inferMimeType(codec = station?.codec, hls = station?.hls ?: 0)
    }

    internal fun inferMimeType(codec: String?, hls: Int): String {
        val normalized = codec?.lowercase().orEmpty()
        return when {
            hls == 1 || "hls" in normalized -> MimeTypes.APPLICATION_M3U8
            "aac" in normalized -> MimeTypes.AUDIO_AAC
            "ogg" in normalized || "vorbis" in normalized -> MimeTypes.AUDIO_OGG
            "opus" in normalized -> MimeTypes.AUDIO_OPUS
            "flac" in normalized -> MimeTypes.AUDIO_FLAC
            else -> MimeTypes.AUDIO_MPEG
        }
    }
}
