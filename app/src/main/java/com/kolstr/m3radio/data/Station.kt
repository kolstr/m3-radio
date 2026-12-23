package com.kolstr.m3radio.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class Station(
    @SerialName("stationuuid") val uuid: String = "",
    val name: String = "",
    val url: String = "",
    @SerialName("url_resolved") val urlResolved: String = "",
    val homepage: String = "",
    val favicon: String = "",
    val customArtwork: String = "",
    val tags: String = "",
    val country: String = "",
    @SerialName("countrycode") val countryCode: String = "",
    val state: String = "",
    val language: String = "",
    val codec: String = "",
    val bitrate: Int = 0,
    val hls: Int = 0,
    val votes: Int = 0,
    val clickcount: Int = 0,
    @SerialName("lastcheckok") val lastCheckOk: Int = 1,
) {
    val streamUrl: String get() = urlResolved.ifBlank { url }

    val displayName: String
        get() = name.trim().replace(WHITESPACE, " ")

    val tagList: List<String>
        get() = tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }

    val subtitle: String
        get() = buildList {
            if (country.isNotBlank()) add(country)
            tagList.take(2).takeIf { it.isNotEmpty() }?.let { add(it.joinToString(", ")) }
            val audio = listOfNotNull(
                codec.ifBlank { null },
                bitrate.takeIf { it > 0 }?.let { "$it kbps" },
            ).joinToString(" ")
            if (audio.isNotBlank()) add(audio)
        }.joinToString(" • ")

    val initials: String
        get() = displayName.split(' ')
            .filter { it.isNotBlank() }
            .take(2)
            .map { it.first().uppercase() }
            .joinToString("")
            .ifEmpty { "R" }

    val isPlayable: Boolean get() = streamUrl.isNotBlank()
}

private val WHITESPACE = Regex("\\s+")

object StationCodec {
    val json: Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    fun encode(station: Station): String = json.encodeToString(station)

    fun decode(raw: String?): Station? =
        raw?.let { runCatching { json.decodeFromString<Station>(it) }.getOrNull() }
}
