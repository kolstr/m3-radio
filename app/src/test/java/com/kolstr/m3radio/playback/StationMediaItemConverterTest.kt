package com.kolstr.m3radio.playback

import androidx.media3.common.MimeTypes
import org.junit.Assert.assertEquals
import org.junit.Test

class StationMediaItemConverterTest {
    private val converter = StationMediaItemConverter()

    @Test
    fun infersMimeTypeFromStationCodec() {
        assertEquals(MimeTypes.AUDIO_MPEG, converter.inferMimeType(codec = "MP3", hls = 0))
        assertEquals(MimeTypes.AUDIO_AAC, converter.inferMimeType(codec = "AAC+", hls = 0))
        assertEquals(MimeTypes.AUDIO_OGG, converter.inferMimeType(codec = "OGG", hls = 0))
        assertEquals(MimeTypes.AUDIO_OPUS, converter.inferMimeType(codec = "OPUS", hls = 0))
        assertEquals(MimeTypes.AUDIO_FLAC, converter.inferMimeType(codec = "FLAC", hls = 0))
        assertEquals(MimeTypes.APPLICATION_M3U8, converter.inferMimeType(codec = "AAC", hls = 1))
        assertEquals(MimeTypes.AUDIO_MPEG, converter.inferMimeType(codec = null, hls = 0))
    }
}
