package com.kolstr.m3radio

import android.app.Application
import android.util.Log
import androidx.media3.cast.Cast
import androidx.media3.cast.CastParams
import androidx.media3.common.util.UnstableApi
import com.kolstr.m3radio.data.ArtworkRepository
import com.kolstr.m3radio.data.FavoritesRepository
import com.kolstr.m3radio.data.RadioBrowserApi
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class M3RadioApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        initializeCast()
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun initializeCast() {
        runCatching { Cast.getSingletonInstance(this).initialize(CastParams.DEFAULT) }
            .onFailure { Log.w("M3RadioApp", "Cast is unavailable on this device", it) }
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
}
