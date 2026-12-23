package com.kolstr.m3radio.util

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * Extracts StreamTitle from a raw ICY metadata block. Raw bytes are preferred over Media3's
 * IcyInfo.title because ICY does not define an encoding and many stations use Windows-1252.
 */
internal fun parseIcyStreamTitle(rawMetadata: ByteArray): String? {
    if (rawMetadata.isEmpty()) return null
    val text = decodeIcyMetadata(rawMetadata).replace("\u0000", "").trim()
    if (text.isEmpty()) return null
    return findStreamTitle(text)
        ?.let(::unescapeQuotes)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
}

private fun findStreamTitle(text: String): String? {
    var index = 0
    while (index < text.length) {
        while (index < text.length && (text[index].isWhitespace() || text[index] == ';')) index++
        if (index >= text.length) break

        val keyStart = index
        while (index < text.length && text[index] != '=' && text[index] != ';') index++
        if (index >= text.length) break
        if (text[index] == ';') {
            index++
            continue
        }
        val key = text.substring(keyStart, index).trim()
        index++ // '='
        while (index < text.length && text[index].isWhitespace()) index++
        if (index >= text.length) break

        val quote = text[index]
        val value: String
        if (quote == '\'' || quote == '"') {
            val valueStart = index + 1
            val valueEnd = findClosingQuote(text, valueStart, quote)
            value = text.substring(valueStart, valueEnd)
            index = if (valueEnd < text.length && text[valueEnd] == quote) valueEnd + 1 else valueEnd
        } else {
            val valueStart = index
            while (index < text.length && text[index] != ';') index++
            value = text.substring(valueStart, index).trim()
        }

        if (key.equals(STREAM_TITLE_KEY, ignoreCase = true)) return value
        while (index < text.length && text[index] != ';') index++
        if (index < text.length) index++
    }
    return null
}

private fun findClosingQuote(text: String, start: Int, quote: Char): Int {
    var index = start
    while (index < text.length) {
        when {
            text[index] == '\\' && index + 1 < text.length -> index += 2
            text[index] == quote -> {
                var next = index + 1
                while (next < text.length && text[next].isWhitespace()) next++
                if (next >= text.length || text[next] == ';') return index
                index++
            }
            else -> index++
        }
    }
    val fallback = text.indexOf(';', start)
    return if (fallback >= 0) fallback else text.length
}

private fun unescapeQuotes(value: String): String {
    if ('\\' !in value) return value
    val result = StringBuilder(value.length)
    var index = 0
    while (index < value.length) {
        val next = index + 1
        if (value[index] == '\\' && next < value.length &&
            (value[next] == '\'' || value[next] == '"' || value[next] == '\\')
        ) {
            result.append(value[next])
            index += 2
        } else {
            result.append(value[index])
            index++
        }
    }
    return result.toString()
}

private fun decodeIcyMetadata(bytes: ByteArray): String {
    val decoder = StandardCharsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    return try {
        decoder.decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: CharacterCodingException) {
        decodeWindows1252(bytes)
    }
}

private fun decodeWindows1252(bytes: ByteArray): String {
    val result = StringBuilder(bytes.size)
    for (byte in bytes) {
        result.append(WINDOWS_1252[byte.toInt() and 0xFF])
    }
    return result.toString()
}

private const val STREAM_TITLE_KEY = "StreamTitle"

private val WINDOWS_1252 = CharArray(256) { it.toChar() }.apply {
    this[0x80] = '\u20AC'
    this[0x82] = '\u201A'
    this[0x83] = '\u0192'
    this[0x84] = '\u201E'
    this[0x85] = '\u2026'
    this[0x86] = '\u2020'
    this[0x87] = '\u2021'
    this[0x88] = '\u02C6'
    this[0x89] = '\u2030'
    this[0x8A] = '\u0160'
    this[0x8B] = '\u2039'
    this[0x8C] = '\u0152'
    this[0x8E] = '\u017D'
    this[0x91] = '\u2018'
    this[0x92] = '\u2019'
    this[0x93] = '\u201C'
    this[0x94] = '\u201D'
    this[0x95] = '\u2022'
    this[0x96] = '\u2013'
    this[0x97] = '\u2014'
    this[0x98] = '\u02DC'
    this[0x99] = '\u2122'
    this[0x9A] = '\u0161'
    this[0x9B] = '\u203A'
    this[0x9C] = '\u0153'
    this[0x9E] = '\u017E'
    this[0x9F] = '\u0178'
}
