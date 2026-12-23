package com.kolstr.m3radio.data

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioBrowserApiTest {
    private val stationsJson = """
        [
          {"stationuuid":"a","name":"  Jazz FM \t","url":"http://a/stream","url_resolved":"http://a/resolved","favicon":"http://a/fav.png","tags":"jazz,smooth","country":"UK","codec":"MP3","bitrate":128,"hls":0,"lastcheckok":1},
          {"stationuuid":"b","name":"Broken","url":"http://b","url_resolved":"","lastcheckok":0},
          {"stationuuid":"a","name":"Duplicate","url":"http://dup","url_resolved":"http://dup/stream"}
        ]
    """.trimIndent()

    private fun withServer(block: (MockWebServer) -> Unit) {
        val server = MockWebServer()
        server.start()
        try {
            block(server)
        } finally {
            server.shutdown()
        }
    }

    private fun apiFor(server: MockWebServer, vararg extraBases: String): RadioBrowserApi =
        RadioBrowserApi(
            client = OkHttpClient(),
            baseUrls = listOf(server.url("/").toString().trimEnd('/')) + extraBases,
        )

    @Test
    fun popularStationsParsesFiltersAndDedupes() = withServer { server ->
        server.enqueue(MockResponse().setBody(stationsJson))

        val stations = runBlocking { apiFor(server).popularStations(limit = 10) }

        assertEquals(1, stations.size)
        val station = stations.single()
        assertEquals("Jazz FM", station.displayName)
        assertEquals("http://a/resolved", station.streamUrl)
        assertEquals("UK • jazz, smooth • MP3 128 kbps", station.subtitle)

        val request = server.takeRequest()
        val path = request.path.orEmpty()
        assertTrue(path.startsWith("/json/stations/search"))
        assertTrue(path.contains("limit=10"))
        assertTrue(path.contains("hidebroken=true"))
        assertTrue(path.contains("order=clickcount"))
    }

    @Test
    fun searchUsesSelectedFieldAndLowercasesTags() = withServer { server ->
        server.enqueue(MockResponse().setBody(stationsJson))

        val stations = runBlocking { apiFor(server).searchStations("Hip Hop", SearchField.TAG) }

        assertEquals(1, stations.size)
        val path = server.takeRequest().path.orEmpty()
        assertTrue(path.contains("tag=hip%20hop") || path.contains("tag=hip+hop"))
        assertTrue(path.contains("name=").not())
    }

    @Test
    fun fallsBackToNextHostWhenFirstFails() = withServer { live ->
        withServer { failing ->
            failing.enqueue(MockResponse().setResponseCode(503))
            live.enqueue(MockResponse().setBody(stationsJson))
            val api = RadioBrowserApi(
                client = OkHttpClient(),
                baseUrls = listOf(
                    failing.url("/").toString().trimEnd('/'),
                    live.url("/").toString().trimEnd('/'),
                ),
            )

            val stations = runBlocking { api.popularStations() }

            assertEquals(1, stations.size)
            assertEquals(1, failing.requestCount)
            assertEquals(1, live.requestCount)
        }
    }

    @Test
    fun blankQueryDoesNotHitNetwork() = withServer { server ->
        val stations = runBlocking { apiFor(server).searchStations("   ", SearchField.NAME) }

        assertTrue(stations.isEmpty())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun countriesListsNamesByStationCount() = withServer { server ->
        server.enqueue(
            MockResponse().setBody(
                """[{"name":"Germany","iso_3166_1":"DE","stationcount":6852},{"name":" France ","stationcount":3187},{"name":"","stationcount":10}]""",
            ),
        )

        val countries = runBlocking { apiFor(server).countries(limit = 10) }

        assertEquals(listOf("Germany", "France"), countries)
        val path = server.takeRequest().path.orEmpty()
        assertTrue(path.startsWith("/json/countries"))
        assertTrue(path.contains("order=stationcount"))
        assertTrue(path.contains("reverse=true"))
    }
}
