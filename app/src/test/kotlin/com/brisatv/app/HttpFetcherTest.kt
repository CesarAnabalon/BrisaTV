package com.brisatv.app

import android.os.Looper
import com.brisatv.app.player.ExoPlaybackEngine
import com.brisatv.app.player.PlaybackStatus
import com.brisatv.app.shared.data.HttpFetcher
import com.brisatv.app.shared.data.encryptedOnlyClient
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class HttpFetcherTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val server = MockWebServer()
    private lateinit var allowed: String
    private lateinit var fetcher: HttpFetcher
    private val read = { input: InputStream -> input.reader().readText() }

    @Before
    fun start() {
        server.start()
        allowed = server.url("/iptv/channels.m3u").toString()
        fetcher = HttpFetcher(folder.root, unencryptedUrl = allowed)
    }

    @After
    fun stop() = server.close()

    private fun answer(body: String, code: Int = 200, vararg headers: Pair<String, String>) = server.enqueue(
        MockResponse.Builder().code(code).body(body).apply { headers.forEach { addHeader(it.first, it.second) } }.build(),
    )

    private fun refused(url: String) {
        assertThrows(url, IOException::class.java) { runBlocking { fetcher.refresh(url, 100, read) } }
        assertThrows(url, IOException::class.java) { runBlocking { fetcher.cached(url, 100, read) } }
        assertThrows(url, IOException::class.java) { runBlocking { fetcher.fetch(url, 100, read) } }
    }

    @Test
    fun `only the exact address may be fetched without encryption`() {
        val port = server.port
        listOf(
            allowed.replace("channels", "other"),
            "$allowed?x=1",
            allowed.replace("http://", "HTTP://"),
            allowed.replace("http://", "http://user@"),
            allowed.replace(":$port", ":${port + 1}"),
            allowed.replace(":$port", ".example.com:$port"),
        ).forEach(::refused)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `the saved copy is revalidated and outlives the server`() = runBlocking<Unit> {
        assertNull(fetcher.cached(allowed, 100, read))
        answer("one", 200, "ETag" to "\"v1\"")
        assertEquals("one", fetcher.refresh(allowed, 100, read))
        assertEquals("one", fetcher.cached(allowed, 100, read))

        answer("", 304)
        assertNull(fetcher.refresh(allowed, 100, read))
        server.takeRequest()
        assertEquals("\"v1\"", server.takeRequest().headers["If-None-Match"])

        answer("two", 200, "ETag" to "\"v2\"")
        assertEquals("two", fetcher.refresh(allowed, 100, read))

        server.close()
        assertThrows(IOException::class.java) { runBlocking { fetcher.refresh(allowed, 100, read) } }
        assertEquals("two", HttpFetcher(folder.root, allowed).let { runBlocking { fetcher.cached(allowed, 100, read) } })
    }

    @Test
    fun `redirects from the home server are not followed`() {
        answer("", 302, "Location" to server.url("/elsewhere").toString())
        answer("stolen")

        assertThrows(IOException::class.java) { runBlocking { fetcher.refresh(allowed, 100, read) } }
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `oversized answers are refused, also from the saved copy`() {
        answer("x".repeat(200))

        assertThrows(IOException::class.java) { runBlocking { fetcher.refresh(allowed, 100, read) } }
        assertThrows(IOException::class.java) { runBlocking { fetcher.cached(allowed, 100, read) } }
    }

    @Test
    fun `artwork is never requested without encryption`() {
        val request = Request.Builder().url(allowed).build()

        assertThrows(IOException::class.java) { encryptedOnlyClient().newCall(request).execute() }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `the platform allows plain HTTP, which streams need`() {
        val parser = RuntimeEnvironment.getApplication().resources.getXml(R.xml.network_security_config)
        val found = mutableListOf<String>()
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG) {
                found += parser.name + (parser.getAttributeValue(null, "cleartextTrafficPermitted")?.let { "=$it" } ?: "")
            }
        }

        assertEquals(listOf("network-security-config", "base-config=true"), found)
    }

    @Test
    fun `the player requests unencrypted streams and refuses other protocols`() {
        val engine = ExoPlaybackEngine(RuntimeEnvironment.getApplication())
        try {
            engine.open("rtmp://a.test/live", 0, loop = true)
            assertEquals(PlaybackStatus.UNSUPPORTED, engine.status)

            answer("", 404)
            engine.open(server.url("/live.m3u8").toString(), 0, loop = true)
            var request: RecordedRequest? = null
            repeat(100) {
                shadowOf(Looper.getMainLooper()).idle()
                request = request ?: server.takeRequest(50, TimeUnit.MILLISECONDS)
            }
            assertEquals("/live.m3u8", request?.url?.encodedPath)
        } finally {
            engine.release()
        }
    }
}
