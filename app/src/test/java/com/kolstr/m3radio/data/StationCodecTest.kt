package com.kolstr.m3radio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StationCodecTest {
    @Test
    fun favoritesJsonRoundTrips() {
        val station = Station(
            uuid = "u1",
            name = "Jazz FM",
            url = "http://example.com/stream",
            urlResolved = "https://example.com/stream",
            favicon = "https://example.com/fav.png",
            customArtwork = "file:///data/user/0/com.kolstr.m3radio/files/custom_artwork/u1-1.png",
            tags = "jazz,smooth",
            country = "UK",
            codec = "MP3",
            bitrate = 128,
        )

        val encoded = FavoritesRepository.encode(listOf(station))

        assertEquals(listOf(station), FavoritesRepository.decode(encoded))
    }

    @Test
    fun invalidFavoritesDecodeToEmptyList() {
        assertTrue(FavoritesRepository.decode("not json").isEmpty())
        assertTrue(FavoritesRepository.decode(null).isEmpty())
    }

    @Test
    fun ignoresUnknownFieldsAndNullStrings() {
        val station = StationCodec.decode(
            """{"stationuuid":"u2","name":"Radio","url":"http://x","favicon":null,"unknown":{"a":1}}""",
        )

        assertNotNull(station)
        assertEquals("Radio", station!!.name)
        assertEquals("", station.favicon)
        assertEquals("http://x", station.streamUrl)
    }
}
