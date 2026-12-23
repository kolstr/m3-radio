package com.kolstr.m3radio.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import com.kolstr.m3radio.data.Station
import com.kolstr.m3radio.data.StationCodec

const val KEY_STATION_JSON = "com.kolstr.m3radio.STATION_JSON"

fun Station.toMediaItem(): MediaItem {
    val builder = MediaItem.Builder()
        .setMediaId(uuid)
        .setUri(streamUrl)
        .setMediaMetadata(
            MediaMetadata.Builder()
                // The station name is stored as the artist so that ICY titles shared by the
                // stream ("Artist - Song") can populate the title field dynamically.
                .setArtist(displayName)
                .setSubtitle(subtitle.takeIf { it.isNotBlank() })
                .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                .setArtworkUri(
                    (customArtwork.takeIf { it.isNotBlank() } ?: favicon.takeIf { it.isNotBlank() })
                        ?.let(Uri::parse)
                )
                .setExtras(
                    Bundle().apply {
                        putString(KEY_STATION_JSON, StationCodec.encode(this@toMediaItem))
                    }
                )
                .build()
        )
    if (hls == 1) builder.setMimeType(MimeTypes.APPLICATION_M3U8)
    return builder.build()
}

fun MediaItem.stationOrNull(): Station? =
    mediaMetadata.extras?.getString(KEY_STATION_JSON)?.let(StationCodec::decode)
