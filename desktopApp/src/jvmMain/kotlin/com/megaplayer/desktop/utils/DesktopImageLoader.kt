@file:OptIn(ExperimentalCoilApi::class)

package com.megaplayer.desktop.utils

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.annotation.ExperimentalCoilApi
import coil3.map.Mapper
import coil3.memory.MemoryCache
import coil3.network.DeDupeConcurrentRequestStrategy
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import com.megaplayer.shared.network.ArtworkResponseSizeLimitInterceptor
import com.megaplayer.shared.network.PublicArtworkDns
import com.megaplayer.shared.network.sharedOkHttpClient
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.storage.ResizableImageDiskCache
import com.megaplayer.shared.ui.utils.FilteredSkiaImageDecoder
import com.megaplayer.shared.utils.ArtworkSizingInterceptor
import com.megaplayer.shared.utils.PortableMode
import com.megaplayer.shared.utils.XdgUtils
import com.megaplayer.shared.utils.evictArtworkCache
import kotlinx.coroutines.Dispatchers
import okio.Path.Companion.toPath
import java.io.File

private const val MEMORY_CACHE_BYTES = 8L * 1024 * 1024
private const val MAX_CONCURRENT_IMAGE_DECODES = 2
private const val MAX_CONCURRENT_IMAGE_FETCHES = 4

object DesktopImageLoader {
    private var imageLoader: ImageLoader? = null

    @Synchronized
    fun create(context: PlatformContext): ImageLoader {
        imageLoader?.let { return it }
        val cacheDir = File(XdgUtils.getXdgCacheHome(), "megaplayer/image_cache").also { check(it.mkdirs() || it.isDirectory) }

        return build(context, cacheDir).also { imageLoader = it }
    }

    internal fun build(
        context: PlatformContext,
        cacheDir: File,
    ): ImageLoader {
        lateinit var loader: ImageLoader
        loader =
            ImageLoader
                .Builder(context)
                .components {
                    // Custom covers keep absolute paths; follow a moved portable directory.
                    add(Mapper<String, String> { data, _ -> PortableMode.rebase(data).takeIf { it != data } })
                    // File.toURI() gives file:/C:/..., which Coil cannot fetch on Windows.
                    add(
                        Mapper<String, String> { data, _ ->
                            if (data.startsWith("file:/") && !data.startsWith("file://")) "file://" + data.removePrefix("file:") else null
                        },
                    )
                    add(ArtworkSizingInterceptor { loader })
                    add(FilteredSkiaImageDecoder.Factory())
                    add(
                        OkHttpNetworkFetcherFactory(
                            concurrentRequestStrategy = { DeDupeConcurrentRequestStrategy() },
                            callFactory = {
                                sharedOkHttpClient
                                    .newBuilder()
                                    .dns(PublicArtworkDns)
                                    .addNetworkInterceptor(ArtworkResponseSizeLimitInterceptor)
                                    .build()
                            },
                        ),
                    )
                }.memoryCache {
                    MemoryCache
                        .Builder()
                        .maxSizeBytes(MEMORY_CACHE_BYTES)
                        .build()
                }.diskCache {
                    ResizableImageDiskCache(cacheDir.absolutePath.toPath(), Settings.shared.maxImageCacheSize * 1024L * 1024L)
                }.memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                // Bound JVM Skia decoding so opening dense artwork grids cannot spike GC pauses and starve audio.
                .decoderCoroutineContext(Dispatchers.IO.limitedParallelism(MAX_CONCURRENT_IMAGE_DECODES))
                .fetcherCoroutineContext(Dispatchers.IO.limitedParallelism(MAX_CONCURRENT_IMAGE_FETCHES))
                .build()
        return loader
    }

    @Synchronized
    fun evictArtwork(url: String?) {
        imageLoader?.evictArtworkCache(url)
    }

    @Synchronized
    fun trimMemory() {
        imageLoader?.memoryCache?.clear()
    }

    @Synchronized
    fun clearCache() {
        imageLoader?.memoryCache?.clear()
        imageLoader?.diskCache?.clear()
    }

    @Synchronized
    fun release() {
        imageLoader?.shutdown()
        imageLoader?.diskCache?.shutdown()
        imageLoader = null
    }
}
