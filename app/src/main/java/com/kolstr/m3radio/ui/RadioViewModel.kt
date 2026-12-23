package com.kolstr.m3radio.ui

import android.app.Application
import android.content.ComponentName
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.DeviceInfo
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.kolstr.m3radio.M3RadioApp
import com.kolstr.m3radio.data.SearchField
import com.kolstr.m3radio.data.Station
import com.kolstr.m3radio.playback.PlaybackService
import com.kolstr.m3radio.playback.stationOrNull
import com.kolstr.m3radio.playback.toMediaItem
import com.kolstr.m3radio.util.NowPlaying
import com.kolstr.m3radio.util.parseNowPlaying
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LoadState<out T> {
    data object Idle : LoadState<Nothing>
    data object Loading : LoadState<Nothing>
    data class Data<T>(val value: T) : LoadState<T>
    data class Error(val message: String) : LoadState<Nothing>
}

data class SearchState(
    val query: String = "",
    val mode: SearchField = SearchField.NAME,
    val results: LoadState<List<Station>> = LoadState.Idle,
)

data class PlaybackState(
    val station: Station? = null,
    val nowPlaying: NowPlaying? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isCasting: Boolean = false,
    val error: String? = null,
)

class RadioViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as M3RadioApp).container
    private val api = container.radioBrowserApi
    private val favoritesRepository = container.favoritesRepository
    private val artworkRepository = container.artworkRepository

    val favorites: StateFlow<List<Station>> = favoritesRepository.favorites
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _popular = MutableStateFlow<LoadState<List<Station>>>(LoadState.Loading)
    val popular: StateFlow<LoadState<List<Station>>> = _popular.asStateFlow()

    private val _countries = MutableStateFlow<LoadState<List<String>>>(LoadState.Loading)
    val countries: StateFlow<LoadState<List<String>>> = _countries.asStateFlow()

    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search.asStateFlow()

    private val _playback = MutableStateFlow(PlaybackState())
    val playback: StateFlow<PlaybackState> = _playback.asStateFlow()

    private val _albumArtUrl = MutableStateFlow<String?>(null)
    val albumArtUrl: StateFlow<String?> = _albumArtUrl.asStateFlow()

    private val knownStations = mutableMapOf<String, Station>()
    private var controller: MediaController? = null
    private var pendingStation: Station? = null
    private var searchJob: Job? = null
    private var artworkJob: Job? = null
    private var artworkKey: String? = null
    private val controllerFuture: ListenableFuture<MediaController>

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncPlayback(player)
        }
    }

    init {
        loadPopular()
        loadCountries()
        val appContext = app.applicationContext
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture.addListener(
            {
                runCatching { controllerFuture.get() }
                    .onSuccess { mediaController ->
                        controller = mediaController
                        mediaController.addListener(playerListener)
                        syncPlayback(mediaController)
                        pendingStation?.let { station ->
                            pendingStation = null
                            playStation(station)
                        }
                    }
                    .onFailure { Log.w(TAG, "Unable to connect to the playback service", it) }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    fun loadPopular() {
        _popular.value = LoadState.Loading
        viewModelScope.launch {
            runCatchingCancellable { api.popularStations() }
                .onSuccess { stations ->
                    stations.forEach(::rememberStation)
                    _popular.value = LoadState.Data(stations)
                }
                .onFailure { error ->
                    _popular.value = LoadState.Error(error.message ?: "Couldn't load stations")
                }
        }
    }

    fun loadCountries() {
        _countries.value = LoadState.Loading
        viewModelScope.launch {
            runCatchingCancellable { api.countries() }
                .onSuccess { _countries.value = LoadState.Data(it) }
                .onFailure { error ->
                    _countries.value = LoadState.Error(error.message ?: "Couldn't load countries")
                }
        }
    }

    fun onQueryChange(query: String) {
        _search.update { it.copy(query = query) }
        scheduleSearch()
    }

    fun onModeChange(mode: SearchField) {
        _search.update { if (it.mode == mode) it else it.copy(mode = mode) }
        scheduleSearch()
    }

    fun selectTag(tag: String) {
        _search.update { it.copy(query = tag, mode = SearchField.TAG) }
        scheduleSearch(debounceMs = 0)
    }

    fun selectCountry(country: String) {
        _search.update { it.copy(query = country, mode = SearchField.COUNTRY) }
        scheduleSearch(debounceMs = 0)
    }

    fun toggleFavorite(station: Station) {
        rememberStation(station)
        viewModelScope.launch { favoritesRepository.toggle(station) }
    }

    fun playStation(station: Station) {
        if (!station.isPlayable) return
        rememberStation(station)
        val mediaController = controller
        if (mediaController == null) {
            pendingStation = station
            return
        }
        mediaController.setMediaItem(station.toMediaItem())
        mediaController.prepare()
        mediaController.play()
    }

    fun togglePlayPause() {
        val mediaController = controller ?: return
        if (mediaController.isPlaying) {
            mediaController.pause()
        } else {
            if (mediaController.playbackState == Player.STATE_IDLE ||
                mediaController.playbackState == Player.STATE_ENDED
            ) {
                mediaController.prepare()
            }
            mediaController.play()
        }
    }

    fun retry() {
        val mediaController = controller ?: return
        mediaController.prepare()
        mediaController.play()
    }

    fun stop() {
        val mediaController = controller ?: return
        mediaController.stop()
        mediaController.clearMediaItems()
    }

    private fun scheduleSearch(debounceMs: Long = SEARCH_DEBOUNCE_MS) {
        searchJob?.cancel()
        val state = _search.value
        if (state.query.isBlank()) {
            _search.update { it.copy(results = LoadState.Idle) }
            return
        }
        searchJob = viewModelScope.launch {
            if (debounceMs > 0) delay(debounceMs)
            val query = _search.value.query.trim()
            val field = _search.value.mode
            _search.update { it.copy(results = LoadState.Loading) }
            runCatchingCancellable { searchStations(query, field) }
                .onSuccess { stations ->
                    stations.forEach(::rememberStation)
                    val current = _search.value
                    if (current.query.trim() == query && current.mode == field) {
                        _search.update { it.copy(results = LoadState.Data(stations)) }
                    }
                }
                .onFailure { error ->
                    val current = _search.value
                    if (current.query.trim() == query && current.mode == field) {
                        _search.update {
                            it.copy(results = LoadState.Error(error.message ?: "Search failed"))
                        }
                    }
                }
        }
    }

    private suspend fun searchStations(query: String, field: SearchField): List<Station> {
        val stations = api.searchStations(query, field)
        if (field != SearchField.COUNTRY || stations.isNotEmpty()) return stations
        // Radio Browser matches country names case-sensitively; map free text to a known name.
        val known = (_countries.value as? LoadState.Data)?.value.orEmpty()
        val match = known.firstOrNull { it.equals(query, ignoreCase = true) }
            ?: known.firstOrNull { it.contains(query, ignoreCase = true) }
            ?: return stations
        return api.searchStations(match, field)
    }

    private fun syncPlayback(player: Player) {
        val mediaItem = player.currentMediaItem
        val station = mediaItem?.stationOrNull()
            ?: mediaItem?.mediaId?.let { id -> knownStations[id] ?: favorites.value.firstOrNull { it.uuid == id } }

        val rawTrack = player.mediaMetadata.title?.toString()?.trim()?.takeIf { title ->
            title.isNotEmpty() && title != station?.displayName
        }
        val isCasting = player.deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE

        _playback.value = PlaybackState(
            station = station,
            nowPlaying = parseNowPlaying(rawTrack),
            isPlaying = player.isPlaying,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            isCasting = isCasting,
            error = player.playerError?.takeIf { player.playbackState != Player.STATE_READY }?.let(::describeError),
        )
        updateArtwork(station, rawTrack, isCasting)
    }

    private fun updateArtwork(station: Station?, rawTrack: String?, isCasting: Boolean) {
        val query = if (isCasting) null else rawTrack
        val key = "${station?.uuid}|$query"
        if (key == artworkKey) return
        artworkKey = key
        artworkJob?.cancel()
        _albumArtUrl.value = null
        if (station == null || query == null) return
        val nowPlaying = parseNowPlaying(query) ?: return
        // Only search when the stream reports a track as "Artist - Title"; otherwise the album
        // art would likely be unrelated (e.g. a show name or station slogan).
        val artist = nowPlaying.artist ?: return
        val term = "$artist ${nowPlaying.title}"
        artworkJob = viewModelScope.launch {
            delay(ARTWORK_DEBOUNCE_MS)
            val url = artworkRepository.findAlbumArt(term)
            if (artworkKey == key) _albumArtUrl.value = url
        }
    }

    private fun rememberStation(station: Station) {
        if (station.uuid.isNotBlank()) knownStations[station.uuid] = station
    }

    private fun describeError(error: PlaybackException): String = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        -> "Network error — check your connection"
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        -> "This station's stream is unavailable"
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        -> "This stream format isn't supported"
        else -> "Couldn't play this station"
    }

    private suspend fun <T> runCatchingCancellable(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    override fun onCleared() {
        controller?.removeListener(playerListener)
        controller = null
        MediaController.releaseFuture(controllerFuture)
    }

    private companion object {
        const val TAG = "RadioViewModel"
        const val SEARCH_DEBOUNCE_MS = 350L
        const val ARTWORK_DEBOUNCE_MS = 600L
    }
}
