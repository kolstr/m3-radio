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

    companion object {
        internal fun encode(stations: List<Station>): String =
            StationCodec.json.encodeToString(stations)

        internal fun decode(raw: String?): List<Station> =
            raw?.let { runCatching { StationCodec.json.decodeFromString<List<Station>>(it) }.getOrNull() }
                ?: emptyList()
    }
}
