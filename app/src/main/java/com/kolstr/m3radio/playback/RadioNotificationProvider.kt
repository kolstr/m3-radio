package com.kolstr.m3radio.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import com.kolstr.m3radio.R

@OptIn(UnstableApi::class)
class RadioNotificationProvider(context: Context) : DefaultMediaNotificationProvider(
    context,
    DefaultMediaNotificationProvider.NotificationIdProvider { NOTIFICATION_ID },
    CHANNEL_ID,
    R.string.notification_channel_name,
) {
    init {
        setSmallIcon(R.drawable.ic_stat_radio)
    }

    // The station name is the primary line; the (often long) ICY now-playing title is the
    // smaller secondary line so it has more room.
    override fun getNotificationContentTitle(metadata: MediaMetadata): CharSequence? =
        metadata.artist ?: metadata.title ?: metadata.subtitle

    override fun getNotificationContentText(metadata: MediaMetadata): CharSequence? {
        val stationName = metadata.artist?.toString()
        val nowPlaying = metadata.title?.takeIf { it.toString() != stationName }
        return nowPlaying ?: metadata.subtitle
    }

    companion object {
        const val CHANNEL_ID = "radio_playback"
        private const val NOTIFICATION_ID = 1001
    }
}
