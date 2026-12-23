package com.kolstr.m3radio.data

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkRepositoryTest {
    @Test
    fun upscalesITunesArtworkUrl() {
        assertEquals(
            "https://is1-ssl.mzstatic.com/image/thumb/600x600bb.jpg",
            ArtworkRepository.upscaleArtworkUrl("https://is1-ssl.mzstatic.com/image/thumb/100x100bb.jpg"),
        )
        assertEquals(
            "https://example.com/cover.png",
            ArtworkRepository.upscaleArtworkUrl("https://example.com/cover.png"),
        )
    }

    @Test
    fun searchesITunesAndCachesResult() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse().setBody(
                    """{"resultCount":1,"results":[{"artworkUrl100":"https://is1-ssl.mzstatic.com/image/100x100bb.jpg","unexpected":42}]}""",
                ),
            )
            val repository = ArtworkRepository(OkHttpClient(), server.url("/"))

            val first = repository.findAlbumArt("Daft Punk One More Time")
            val second = repository.findAlbumArt("daft punk one more time")

            assertEquals("https://is1-ssl.mzstatic.com/image/600x600bb.jpg", first)
            assertEquals(first, second)
            assertEquals(1, server.requestCount)

            val request = server.takeRequest()
            val path = request.path.orEmpty()
            assertTrue(path.startsWith("/search"))
            assertTrue(path.contains("entity=song"))
            assertTrue(path.contains("media=music"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun returnsNullWhenNothingFound() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setBody("""{"resultCount":0,"results":[]}"""))
            val repository = ArtworkRepository(OkHttpClient(), server.url("/"))

            assertNull(repository.findAlbumArt("Unknown Artist Unknown Track"))
        } finally {
            server.shutdown()
        }
    }
}
