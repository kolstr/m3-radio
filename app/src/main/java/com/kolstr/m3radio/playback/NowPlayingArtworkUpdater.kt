package com.kolstr.m3radio.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.cast.CastPlayer
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.extractor.metadata.icy.IcyInfo
import com.kolstr.m3radio.data.ArtworkRepository
import com.kolstr.m3radio.util.parseIcyStreamTitle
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
    private data class Artwork(val uri: Uri? = null)

    private var currentKey: String? = null
    private var lookupJob: Job? = null
    private var customArtworks: Map<String, String> = emptyMap()

    fun start() {
        player.addListener(this)
        updateFromMetadata(player.mediaMetadata)
    }

    fun setCustomArtwork(artworks: Map<String, String>) {
        if (artworks == customArtworks) return
        customArtworks = artworks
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

    override fun onMetadata(metadata: Metadata) {
        val icy = metadata.getFirstEntryOfType(IcyInfo::class.java) ?: return
        val title = parseIcyStreamTitle(icy.rawMetadata)
            ?: icy.title?.trim()?.takeIf { it.isNotEmpty() }
            ?: return
        applyNowPlayingTitle(title)
    }

    fun onIcyMetadata(uri: Uri, rawMetadata: ByteArray) {
        val current = player.currentMediaItem ?: return
        if (current.localConfiguration?.uri != uri) return
        val title = parseIcyStreamTitle(rawMetadata) ?: return
        applyNowPlayingTitle(title)
    }

    private fun applyNowPlayingTitle(rawTitle: String) {
        if (castPlayer?.deviceInfo?.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) return
        val current = player.currentMediaItem ?: return
        val station = current.stationOrNull() ?: return
        val title = rawTitle.trim().takeIf { it.isNotEmpty() } ?: return
        // A station name sent as the stream title does not represent a now-playing track.
        val displayTitle = title.takeIf { it != station.displayName }
        if (current.mediaMetadata.title?.toString() == displayTitle) return
        val metadata = current.mediaMetadata.buildUpon()
            .setTitle(displayTitle)
            .build()
        player.replaceMediaItem(
            player.currentMediaItemIndex,
            current.buildUpon().setMediaMetadata(metadata).build(),
        )
    }

    private fun updateFromMetadata(metadata: MediaMetadata) {
        val item = player.currentMediaItem ?: return
        val station = item.stationOrNull() ?: return
        val rawTitle = metadata.title?.toString()?.trim()?.takeIf { title ->
            title.isNotEmpty() && title != station.displayName
        }
        val customArtwork = (customArtworks[station.uuid] ?: station.customArtwork)
            .takeIf { it.isNotBlank() }
        val key = "${station.uuid}|${rawTitle.orEmpty()}|${customArtwork.orEmpty()}"
        if (key == currentKey) return
        currentKey = key
        lookupJob?.cancel()

        val faviconUri = station.favicon.takeIf { it.isNotBlank() }?.let(Uri::parse)
        val fallbackArtwork = when {
            customArtwork != null -> Artwork(uri = Uri.parse(customArtwork))
            faviconUri != null -> Artwork(uri = faviconUri)
            // No station icon: leave the artwork empty so the system draws its default
            // notification background (which follows the current system palette).
            else -> Artwork()
        }
        // Reset to the station artwork immediately so the previous track's cover is never shown.
        applyArtwork(item.mediaId, fallbackArtwork)
        val nowPlaying = parseNowPlaying(rawTitle)
        val artist = nowPlaying?.artist
        if (nowPlaying == null || artist == null) {
            // Not a track in "Artist - Title" form; the station artwork stays.
            return
        }
        val term = "$artist ${nowPlaying.title}"
        lookupJob = scope.launch {
            val albumArtUrl = withContext(Dispatchers.IO) {
                artworkRepository.findAlbumArt(term)
            }
            if (currentKey != key) return@launch
            val albumArtUri = albumArtUrl?.let(Uri::parse)
            applyArtwork(item.mediaId, if (albumArtUri != null) Artwork(uri = albumArtUri) else fallbackArtwork)
        }
    }

    private fun applyArtwork(mediaId: String, artwork: Artwork) {
        if (castPlayer?.deviceInfo?.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE) return
        val current = player.currentMediaItem ?: return
        if (current.mediaId != mediaId) return
        val metadata = current.mediaMetadata
        if (metadata.artworkUri == artwork.uri && metadata.artworkData == null) return
        val newMetadata = metadata.buildUpon()
            .setArtworkUri(artwork.uri)
            .setArtworkData(null, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            .build()
        // ExoPlayer keeps the existing MediaSource when only the metadata changes, so the stream
        // is not reconnected (see ExoPlayer.replaceMediaItem).
        player.replaceMediaItem(
            player.currentMediaItemIndex,
            current.buildUpon().setMediaMetadata(newMetadata).build(),
        )
    }
}
