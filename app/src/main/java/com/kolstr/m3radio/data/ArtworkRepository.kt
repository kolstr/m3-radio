package com.kolstr.m3radio.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.LinkedHashMap

@Serializable
private data class ITunesSearchResponse(
    val results: List<ITunesTrack> = emptyList(),
)

@Serializable
private data class ITunesTrack(
    @SerialName("artworkUrl100") val artworkUrl100: String = "",
)

class ArtworkRepository(
    private val client: OkHttpClient,
    private val baseUrl: HttpUrl = "https://itunes.apple.com".toHttpUrl(),
) {
    private val cache = object : LinkedHashMap<String, String>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }
    private val lock = Any()

    suspend fun findAlbumArt(trackTitle: String): String? = withContext(Dispatchers.IO) {
        val term = trackTitle.trim().takeIf { it.isNotEmpty() } ?: return@withContext null
        val cacheKey = term.lowercase()
        synchronized(lock) { cache[cacheKey] }?.let { return@withContext it.ifEmpty { null } }

        val url = baseUrl.newBuilder()
            .addPathSegment("search")
            .addQueryParameter("term", term.take(MAX_TERM_LENGTH))
            .addQueryParameter("media", "music")
            .addQueryParameter("entity", "song")
            .addQueryParameter("limit", "1")
            .build()
        val request = Request.Builder().url(url).build()
        val artwork = try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) parseArtwork(response.body.string()) else null
            }
        } catch (e: IOException) {
            null
        }
        synchronized(lock) { cache[cacheKey] = artwork.orEmpty() }
        artwork
    }

    internal fun parseArtwork(body: String?): String? {
        if (body.isNullOrBlank()) return null
        val track = runCatching {
            StationCodec.json.decodeFromString<ITunesSearchResponse>(body)
        }.getOrNull()?.results?.firstOrNull() ?: return null
        return track.artworkUrl100.takeIf { it.isNotBlank() }?.let(::upscaleArtworkUrl)
    }

    companion object {
        private const val MAX_CACHE_ENTRIES = 64
        private const val MAX_TERM_LENGTH = 120
        private val ARTWORK_SIZE_REGEX = Regex("/\\d+x\\d+bb\\.(jpg|jpeg|png)")

        fun upscaleArtworkUrl(url: String, size: Int = 600): String =
            url.replace(ARTWORK_SIZE_REGEX, "/${size}x${size}bb.$1")
    }
}
