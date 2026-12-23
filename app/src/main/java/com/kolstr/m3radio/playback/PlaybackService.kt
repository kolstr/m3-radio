package com.kolstr.m3radio.playback

import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.RemoteCastPlayer
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.kolstr.m3radio.AppContainer
import com.kolstr.m3radio.M3RadioApp
import com.kolstr.m3radio.MainActivity
import com.kolstr.m3radio.data.RadioBrowserApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var artworkUpdater: NowPlayingArtworkUpdater? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        val container = (application as M3RadioApp).container
        val localPlayer = buildExoPlayer(container)
        val cast = buildCastPlayerOrNull(localPlayer)
        val player: Player = cast ?: localPlayer

        setMediaNotificationProvider(RadioNotificationProvider(this))

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()

        artworkUpdater = NowPlayingArtworkUpdater(
            player = localPlayer,
            castPlayer = cast,
            artworkRepository = container.artworkRepository,
            scope = serviceScope,
        ).also { it.start() }

        serviceScope.launch {
            container.favoritesRepository.favorites.collect { favorites ->
                artworkUpdater?.setCustomArtwork(
                    favorites.associate { it.uuid to it.customArtwork }
                )
            }
        }
    }

    private fun buildExoPlayer(container: AppContainer): ExoPlayer {
        val okHttpDataSourceFactory = OkHttpDataSource.Factory(container.okHttpClient)
            .setUserAgent(RadioBrowserApi.USER_AGENT)
        val dataSourceFactory = IcyMetadataDataSource.Factory(okHttpDataSourceFactory) { uri, metadata ->
            serviceScope.launch {
                artworkUpdater?.onIcyMetadata(uri, metadata)
            }
        }
        return ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus= */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
    }

    private fun buildCastPlayerOrNull(localPlayer: ExoPlayer): CastPlayer? =
        runCatching {
            val remotePlayer = RemoteCastPlayer.Builder(this)
                .setMediaItemConverter(StationMediaItemConverter())
                .build()
            CastPlayer.Builder(this)
                .setLocalPlayer(localPlayer)
                .setRemotePlayer(remotePlayer)
                .build()
        }
            .onFailure { Log.w(TAG, "Cast playback is unavailable, using local playback only", it) }
            .getOrNull()

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player ?: return
        if (!player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        artworkUpdater?.release()
        artworkUpdater = null
        serviceScope.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    private companion object {
        const val TAG = "PlaybackService"
    }
}
