package com.kolstr.m3radio.playback

import com.kolstr.m3radio.data.Station
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StationMediaItemTest {
    @Test
    fun mediaSessionTitleIsTheStationName() {
        val station = Station(
            uuid = "u1",
            name = "Jazz FM",
            url = "http://example.com/stream",
            codec = "MP3",
        )

        val metadata = station.toMediaItem().mediaMetadata

        // The system media notification (Android 13+) shows the session title as its main line.
        assertEquals("Jazz FM", metadata.title?.toString())
        assertNull(metadata.artist)
    }
}
