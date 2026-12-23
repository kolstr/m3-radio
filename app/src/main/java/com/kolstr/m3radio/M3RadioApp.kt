package com.kolstr.m3radio

import android.app.Application
import android.os.Build
import android.util.Log
import androidx.media3.cast.Cast
import androidx.media3.cast.CastParams
import androidx.media3.common.util.UnstableApi
import androidx.mediarouter.media.MediaRouter
import androidx.mediarouter.media.MediaRouterParams
import com.kolstr.m3radio.data.ArtworkRepository
import com.kolstr.m3radio.data.CustomArtworkStorage
import com.kolstr.m3radio.data.FavoritesRepository
import com.kolstr.m3radio.data.RadioBrowserApi
import com.kolstr.m3radio.util.ANDROID_17_SDK
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class M3RadioApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        configureMediaRouter()
        initializeCast()
    }

    private fun configureMediaRouter() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        runCatching {
            val builder = MediaRouterParams.Builder()
                .setMediaTransferReceiverEnabled(true)
                .setTransferToLocalEnabled(true)
            if (Build.VERSION.SDK_INT >= ANDROID_17_SDK) {
                builder.setOutputSwitcherEnabled(true)
            }
            MediaRouter.getInstance(this).setRouterParams(builder.build())
        }.onFailure { Log.w(TAG, "Unable to configure MediaRouter", it) }
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun initializeCast() {
        runCatching { Cast.getSingletonInstance(this).initialize(CastParams.DEFAULT) }
            .onFailure { Log.w(TAG, "Cast is unavailable on this device", it) }
    }

    private companion object {
        const val TAG = "M3RadioApp"
    }
}

class AppContainer(context: Application) {
    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    val radioBrowserApi = RadioBrowserApi(okHttpClient)
    val favoritesRepository = FavoritesRepository(context)
    val artworkRepository = ArtworkRepository(okHttpClient)
    val customArtworkStorage = CustomArtworkStorage(context)
}
