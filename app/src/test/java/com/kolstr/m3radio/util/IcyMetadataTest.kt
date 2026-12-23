package com.kolstr.m3radio.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.charset.Charset

class IcyMetadataTest {
    @Test
    fun parsesStandardStreamTitle() {
        assertEquals("Daft Punk - One More Time", parseIcyStreamTitle("StreamTitle='Daft Punk - One More Time';".toByteArray()))
    }

    @Test
    fun acceptsStreamTitleWithoutTrailingSemicolon() {
        assertEquals("Adele - Hello", parseIcyStreamTitle("StreamTitle='Adele - Hello'".toByteArray()))
    }

    @Test
    fun acceptsOtherFieldsAndDoubleQuotes() {
        val raw = "StreamUrl='http://example.com';StreamTitle=\"Jazz | Night\";".toByteArray()
        assertEquals("Jazz | Night", parseIcyStreamTitle(raw))
    }

    @Test
    fun keepsApostrophesInsideTheTitle() {
        assertEquals("Don't Stop", parseIcyStreamTitle("StreamTitle='Don't Stop';".toByteArray()))
        assertEquals("Guns N' Roses - November Rain", parseIcyStreamTitle("StreamTitle='Guns N\\' Roses - November Rain';".toByteArray()))
    }

    @Test
    fun decodesUtf8AndWindows1252() {
        assertEquals("Bäckerei — Café", parseIcyStreamTitle("StreamTitle='Bäckerei — Café';".toByteArray(Charsets.UTF_8)))
        assertEquals(
            "Bäckerei — 5€",
            parseIcyStreamTitle("StreamTitle='Bäckerei — 5€';".toByteArray(Charset.forName("windows-1252"))),
        )
    }

    @Test
    fun stripsNulPaddingAndReturnsNullForEmptyValues() {
        val padded = "StreamTitle='Artist - Title';\u0000\u0000".toByteArray()
        assertEquals("Artist - Title", parseIcyStreamTitle(padded))
        assertNull(parseIcyStreamTitle("StreamTitle='';".toByteArray()))
        assertNull(parseIcyStreamTitle("StreamTitle='   ';".toByteArray()))
        assertNull(parseIcyStreamTitle("StreamUrl='http://example.com';".toByteArray()))
        assertNull(parseIcyStreamTitle(ByteArray(0)))
    }
}
