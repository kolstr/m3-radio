package com.kolstr.m3radio.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.cast.CastPlayer
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.kolstr.m3radio.data.ArtworkRepository
import com.kolstr.m3radio.util.parseNowPlaying
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Keeps the artwork of the current media item in sync with the stream's ICY "now playing" title:
 * looks up album art and updates the item's artwork URI without interrupting playback. The media
 * session exposes the updated artwork to the notification, the lock screen and the UI.
 */
@OptIn(UnstableApi::class)
internal class NowPlayingArtworkUpdater(
    private val player: ExoPlayer,
    private val castPlayer: CastPlayer?,
    private val artworkRepository: ArtworkRepository,
    private val scope: CoroutineScope,
) : Player.Listener {
    private var currentKey: String? = null
    private var lookupJob: Job? = null

    fun start() {
        player.addListener(this)
        updateFromMetadata(player.mediaMetadata)
    }

    fun release() {
        player.removeListener(this)
        lookupJob?.cancel()
    }

    override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
        updateFromMetadata(mediaMetadata)
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        updateFromMetadata(player.mediaMetadata)
    }

    private fun updateFromMetadata(metadata: MediaMetadata) {
        val item = player.currentMediaItem ?: return
        val station = item.stationOrNull() ?: return
        val rawTitle = metadata.title?.toString()?.trim()?.takeIf { title ->
            title.isNotEmpty() && title != station.displayName
        }
        val key = "${station.uuid}|${rawTitle.orEmpty()}"
        if (key == currentKey) return
        currentKey = key
        lookupJob?.cancel()

        val fallbackArtwork = station.favicon.takeIf { it.isNotBlank() }?.let(Uri::parse)
        // Reset to the station logo immediately so the previous track's cover is never shown.
        applyArtwork(item.mediaId, fallbackArtwork)
        val nowPlaying = parseNowPlaying(rawTitle)
        val artist = nowPlaying?.artist
        if (nowPlaying == null || artist == null) {
            // Not a track in "Artist - Title" form; the station logo stays.
            return
        }
        val term = "$artist ${nowPlaying.title}"
        lookupJob = scope.launch {
            val albumArtUrl = withContext(Dispatchers.IO) {
                artworkRepository.findAlbumArt(term)
            }
            if (currentKey != key) return@launch
            applyArtwork(item.mediaId, albumArtUrl?.let(Uri::parse) ?: fallbackArtwork)
        }
    }

    private fun applyArtwork(mediaId: String, artworkUri: Uri?) {
        if (castPlayer?.deviceInfo?.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) return
        val current = player.currentMediaItem ?: return
        if (current.mediaId != mediaId) return
        if (current.mediaMetadata.artworkUri == artworkUri) return
        val metadata = current.mediaMetadata.buildUpon()
            .setArtworkUri(artworkUri)
            .build()
        // ExoPlayer keeps the existing MediaSource when only the metadata changes, so the stream
        // is not reconnected (see ExoPlayer.replaceMediaItem).
        player.replaceMediaItem(
            player.currentMediaItemIndex,
            current.buildUpon().setMediaMetadata(metadata).build(),
        )
    }
}
