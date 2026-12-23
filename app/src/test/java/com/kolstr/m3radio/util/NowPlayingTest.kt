package com.kolstr.m3radio.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NowPlayingTest {
    @Test
    fun parsesArtistAndTitle() {
        assertEquals(NowPlaying("Daft Punk", "One More Time"), parseNowPlaying("Daft Punk - One More Time"))
        assertEquals(NowPlaying("Adele", "Hello"), parseNowPlaying("  Adele – Hello  "))
        assertEquals(NowPlaying("Artist", "Title"), parseNowPlaying("Artist | Title"))
    }

    @Test
    fun fallsBackToTitleOnly() {
        assertEquals(NowPlaying(null, "Just a title"), parseNowPlaying("Just a title"))
        assertEquals(NowPlaying(null, "- Leading separator"), parseNowPlaying("- Leading separator"))
    }

    @Test
    fun ignoresBlankValue() {
        assertNull(parseNowPlaying(null))
        assertNull(parseNowPlaying("   "))
    }

    @Test
    fun displayTextReadsNaturally() {
        assertEquals("Daft Punk — One More Time", NowPlaying("Daft Punk", "One More Time").displayText)
        assertEquals("Solo Title", NowPlaying(null, "Solo Title").displayText)
    }
}
