package com.kolstr.m3radio.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

private val Context.favoritesDataStore by preferencesDataStore(name = "favorites")

class FavoritesRepository(private val context: Context) {
    private val key = stringPreferencesKey("stations_json")

    val favorites: Flow<List<Station>> = context.favoritesDataStore.data.map { prefs ->
        decode(prefs[key])
    }

    suspend fun toggle(station: Station) {
        context.favoritesDataStore.edit { prefs ->
            val current = decode(prefs[key])
            val updated = if (current.any { it.uuid == station.uuid }) {
                current.filterNot { it.uuid == station.uuid }
            } else {
                listOf(station) + current
            }
            prefs[key] = encode(updated)
        }
    }

    suspend fun setCustomArtwork(stationUuid: String, artworkUri: String) {
        context.favoritesDataStore.edit { prefs ->
            val current = decode(prefs[key])
            if (current.none { it.uuid == stationUuid }) return@edit
            val updated = current.map { station ->
                if (station.uuid == stationUuid) {
                    station.copy(customArtwork = artworkUri)
                } else {
                    station
                }
            }
            prefs[key] = encode(updated)
        }
    }

    suspend fun move(stationUuid: String, delta: Int) {
        if (delta == 0) return
        context.favoritesDataStore.edit { prefs ->
            val current = decode(prefs[key])
            val updated = move(current, stationUuid, delta)
            if (updated !== current) prefs[key] = encode(updated)
        }
    }

    companion object {
        internal fun encode(stations: List<Station>): String =
            StationCodec.json.encodeToString(stations)

        internal fun decode(raw: String?): List<Station> =
            raw?.let { runCatching { StationCodec.json.decodeFromString<List<Station>>(it) }.getOrNull() }
                ?: emptyList()

        internal fun move(stations: List<Station>, stationUuid: String, delta: Int): List<Station> {
            val index = stations.indexOfFirst { it.uuid == stationUuid }
            if (index < 0) return stations
            val target = index + delta
            if (target !in stations.indices) return stations
            val result = stations.toMutableList()
            val moved = result.removeAt(index)
            result.add(target, moved)
            return result
        }
    }
}
