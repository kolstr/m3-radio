package com.kolstr.m3radio.playback

import com.kolstr.m3radio.data.Station
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StationMediaItemTest {
    @Test
    fun stationNameIsStoredAsArtistSoIcyCanPopulateTheTitle() {
        val station = Station(
            uuid = "u1",
            name = "Jazz FM",
            url = "http://example.com/stream",
            codec = "MP3",
        )

        val metadata = station.toMediaItem().mediaMetadata

        // The title stays unset so the stream's ICY now-playing title can populate it; the
        // station name lives in the artist field.
        assertNull(metadata.title)
        assertEquals("Jazz FM", metadata.artist?.toString())
    }
}
