package com.kolstr.m3radio.data

import kotlinx.coroutines.CancellationException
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

enum class SearchField(val label: String, val param: String) {
    NAME("Name", "name"),
    TAG("Genre", "tag"),
    COUNTRY("Country", "country"),
}

@Serializable
private data class RadioBrowserCountry(
    val name: String = "",
    @SerialName("stationcount") val stationCount: Int = 0,
)

class RadioBrowserApi(
    private val client: OkHttpClient,
    private val baseUrls: List<String> = DEFAULT_HOSTS,
) {
    suspend fun popularStations(limit: Int = 40): List<Station> = stations(
        path = "/json/stations/search",
        params = mapOf(
            "limit" to limit.toString(),
            "hidebroken" to "true",
            "order" to "clickcount",
            "reverse" to "true",
            "countrycode" to "DE",
        ),
    )

    suspend fun searchStations(query: String, field: SearchField, limit: Int = 50): List<Station> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        // Radio Browser stores tags in lowercase and matches them case-sensitively.
        val value = if (field == SearchField.TAG) trimmed.lowercase() else trimmed
        return stations(
            path = "/json/stations/search",
            params = mapOf(
                field.param to value,
                "limit" to limit.toString(),
                "hidebroken" to "true",
                "order" to "clickcount",
                "reverse" to "true",
            ),
        )
    }

    suspend fun countries(limit: Int = 40): List<String> = get(
        path = "/json/countries",
        params = mapOf(
            "hidebroken" to "true",
            "order" to "stationcount",
            "reverse" to "true",
        ),
    ) { body ->
        StationCodec.json.decodeFromString<List<RadioBrowserCountry>>(body)
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(limit)
    }

    private suspend fun stations(path: String, params: Map<String, String>): List<Station> =
        get(path, params) { body ->
            StationCodec.json.decodeFromString<List<Station>>(body)
                .filter { it.isPlayable && it.lastCheckOk != 0 }
                .distinctBy { it.uuid.ifBlank { it.streamUrl } }
        }

    private suspend fun <T> get(
        path: String,
        params: Map<String, String>,
        parse: (String) -> T,
    ): T = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        for (base in baseUrls) {
            val url = buildUrl(base, path, params) ?: continue
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                    return@withContext parse(response.body.string())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw IOException("Radio Browser API is unavailable", lastError)
    }

    private fun buildUrl(base: String, path: String, params: Map<String, String>): HttpUrl? =
        runCatching {
            base.toHttpUrl().newBuilder()
                .encodedPath(path)
                .apply { params.forEach { (key, value) -> addQueryParameter(key, value) } }
                .build()
        }.getOrNull()

    companion object {
        const val USER_AGENT = "M3Radio/1.0 (Android)"

        val DEFAULT_HOSTS = listOf(
            "https://all.api.radio-browser.info",
            "https://de1.api.radio-browser.info",
            "https://de2.api.radio-browser.info",
            "https://at1.api.radio-browser.info",
            "https://nl1.api.radio-browser.info",
        )
    }
}
