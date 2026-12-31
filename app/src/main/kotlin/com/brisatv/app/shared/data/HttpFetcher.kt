package com.brisatv.app.shared.data

import com.brisatv.core.domain.HomeLab
import com.brisatv.core.domain.NetworkPolicy
import java.io.BufferedInputStream
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Downloads playlists and guides over HTTPS. [unencryptedUrl] is the single exception; it never follows
 * redirects, which could lead somewhere else without encryption.
 */
class HttpFetcher(cacheDirectory: File, private val unencryptedUrl: String = HomeLab.PLAYLIST_URL) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(2, TimeUnit.MINUTES)
        .followSslRedirects(false)
        .build()
    private val cachingClient = client.newBuilder().cache(Cache(cacheDirectory, CACHE_BYTES)).build()
    private val unencryptedClient = cachingClient.newBuilder().followRedirects(false).build()

    /** Streams the current body to [read], unpacking gzip files and failing once it exceeds [maxBytes]. */
    suspend fun <T> fetch(url: String, maxBytes: Long, read: (InputStream) -> T): T =
        call(url, client, CacheControl.Builder().noStore().build()) { it.content(maxBytes, read) }

    /** The copy kept from the last download, without using the network; null when there is none. */
    suspend fun <T : Any> cached(url: String, maxBytes: Long, read: (InputStream) -> T): T? =
        call(url, cachingClientFor(url), CacheControl.FORCE_CACHE) { response ->
            if (response.cacheResponse == null) null else response.content(maxBytes, read)
        }

    /** Asks the server for changes and keeps the answer; null when the cached copy is still current. */
    suspend fun <T : Any> refresh(url: String, maxBytes: Long, read: (InputStream) -> T): T? =
        call(url, cachingClientFor(url), CacheControl.Builder().maxAge(0, TimeUnit.SECONDS).build()) { response ->
            if (response.networkResponse?.code == 304) null else response.content(maxBytes, read)
        }

    private fun cachingClientFor(url: String) = if (url == unencryptedUrl) unencryptedClient else cachingClient

    private suspend fun <T> call(url: String, client: OkHttpClient, cache: CacheControl, use: (Response) -> T): T {
        if (!NetworkPolicy.isHttps(url) && url != unencryptedUrl) throw IOException("Unencrypted address")
        return runInterruptible(Dispatchers.IO) {
            client.newCall(Request.Builder().url(url).cacheControl(cache).build()).execute().use(use)
        }
    }

    private fun <T> Response.content(maxBytes: Long, read: (InputStream) -> T): T {
        if (!isSuccessful) throw IOException("HTTP $code")
        return read(LimitedInputStream(body.byteStream().unzipped(), maxBytes))
    }

    private fun InputStream.unzipped(): InputStream {
        val input = BufferedInputStream(this)
        input.mark(2)
        val isGzip = input.read() == 0x1f && input.read() == 0x8b
        input.reset()
        return if (isGzip) GZIPInputStream(input) else input
    }

    private companion object {
        const val CACHE_BYTES = 64L * 1024 * 1024
    }
}

/** For artwork, which is only loaded over HTTPS. */
fun encryptedOnlyClient(): OkHttpClient = OkHttpClient.Builder()
    .followSslRedirects(false)
    .addInterceptor { chain ->
        if (!chain.request().url.isHttps) throw IOException("Unencrypted address")
        chain.proceed(chain.request())
    }
    .build()

private class LimitedInputStream(input: InputStream, private var remaining: Long) : FilterInputStream(input) {
    override fun read(): Int = super.read().also { if (it >= 0) consume(1) }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        super.read(buffer, offset, length).also { if (it > 0) consume(it) }

    private fun consume(count: Int) {
        remaining -= count
        if (remaining < 0) throw IOException("Response is too large")
    }
}
