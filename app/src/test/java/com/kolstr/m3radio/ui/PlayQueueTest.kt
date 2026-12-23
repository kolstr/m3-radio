package com.kolstr.m3radio.ui

import com.kolstr.m3radio.data.Station
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayQueueTest {
    private val a = Station(uuid = "a", name = "A", urlResolved = "http://a")
    private val b = Station(uuid = "b", name = "B", urlResolved = "http://b")
    private val c = Station(uuid = "c", name = "C", urlResolved = "http://c")
    private val broken = Station(uuid = "x", name = "Broken", url = "", urlResolved = "")

    @Test
    fun favouriteStationUsesFavouritesOrder() {
        assertEquals(listOf(b, a, c), buildPlayQueue(a, listOf(b, a, c)))
    }

    @Test
    fun nonFavouriteIsPrependedToFavourites() {
        assertEquals(listOf(c, a, b), buildPlayQueue(c, listOf(a, b)))
    }

    @Test
    fun withoutFavouritesQueueContainsOnlyStation() {
        assertEquals(listOf(a), buildPlayQueue(a, emptyList()))
    }

    @Test
    fun unplayableFavouritesAreSkipped() {
        assertEquals(listOf(a, b), buildPlayQueue(a, listOf(broken, a, b)))
    }

    @Test
    fun onlyUnplayableFavouritesFallsBackToStation() {
        assertEquals(listOf(a), buildPlayQueue(a, listOf(broken)))
    }
}
