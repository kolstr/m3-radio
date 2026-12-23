package com.kolstr.m3radio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class FavoritesOrderTest {
    private val a = Station(uuid = "a", name = "A", urlResolved = "http://a")
    private val b = Station(uuid = "b", name = "B", urlResolved = "http://b")
    private val c = Station(uuid = "c", name = "C", urlResolved = "http://c")
    private val list = listOf(a, b, c)

    @Test
    fun movesStationDown() {
        assertEquals(listOf(b, a, c), FavoritesRepository.move(list, "a", 1))
        assertEquals(listOf(a, c, b), FavoritesRepository.move(list, "b", 1))
    }

    @Test
    fun movesStationUp() {
        assertEquals(listOf(b, a, c), FavoritesRepository.move(list, "b", -1))
        assertEquals(listOf(a, c, b), FavoritesRepository.move(list, "c", -1))
    }

    @Test
    fun ignoresOutOfBoundsMoves() {
        assertSame(list, FavoritesRepository.move(list, "a", -1))
        assertSame(list, FavoritesRepository.move(list, "c", 1))
        assertSame(list, FavoritesRepository.move(list, "missing", 1))
    }
}
