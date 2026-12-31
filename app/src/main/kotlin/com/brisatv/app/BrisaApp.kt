package com.brisatv.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowRgb565
import coil3.request.crossfade
import com.brisatv.app.shared.data.encryptedOnlyClient

class BrisaApp : Application(), SingletonImageLoader.Factory {
    val container by lazy { AppContainer.create(this) }

    /** Tuned for TV boxes with little memory. */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { encryptedOnlyClient() })) }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.12).build() }
            .allowRgb565(true)
            .crossfade(true)
            .build()
}
