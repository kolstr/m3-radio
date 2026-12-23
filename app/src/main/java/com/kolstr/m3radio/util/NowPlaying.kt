package com.kolstr.m3radio.util

data class NowPlaying(val artist: String?, val title: String) {
    val displayText: String get() = if (artist != null) "$artist — $title" else title
}

fun parseNowPlaying(raw: String?): NowPlaying? {
    val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    for (separator in SEPARATORS) {
        val index = text.indexOf(separator)
        if (index > 0) {
            val artist = text.substring(0, index).trim()
            val title = text.substring(index + separator.length).trim()
            if (artist.isNotEmpty() && title.isNotEmpty()) return NowPlaying(artist, title)
        }
    }
    return NowPlaying(artist = null, title = text)
}

private val SEPARATORS = listOf(" - ", " – ", " — ", " | ")
