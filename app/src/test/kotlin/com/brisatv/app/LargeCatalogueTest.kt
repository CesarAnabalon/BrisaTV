package com.brisatv.app

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import com.brisatv.core.SyntheticCatalogue
import com.brisatv.core.domain.HomeLab
import com.brisatv.core.domain.Library
import com.brisatv.core.domain.Playlist
import com.brisatv.core.domain.PlaylistSource
import com.brisatv.core.parser.M3uParser
import com.brisatv.core.port.ChannelSource
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The home server's source with 12,500 invented entries, used with the remote control. */
class LargeCatalogueTest : AppTest() {
    private val brands = listOf("HBO Ejemplo", "ESPN 9", "Cinecanal Norte").joinToString("") {
        "#EXTINF:-1 tvg-id=\"X.cl\" group-title=\"País - Chile\",$it\nhttps://media.example/${it.length}.m3u8\n"
    }
    private val text = SyntheticCatalogue().text + brands
    private val playlists = mapOf(HomeLab.source.id to text)
    private val library = Library(M3uParser().parse(text.reader(), HomeLab.source.id).channels)
    private val store = FakeStore(listOf(HomeLab.source))

    /** Starts the app and waits for the catalogue, as the first focus may land on the menu before that. */
    private fun start(channels: ChannelSource? = null) {
        launch(store, playlists, channels)
        assertFocused(library.live.first().name)
    }

    private fun openLive() {
        start()
        press(Key.DirectionLeft, Key.DirectionLeft)
        moveTo("Live TV", Key.DirectionUp)
        press(Key.DirectionCenter)
        assertFocused(library.live.first().name)
    }

    private fun chooseFacet(name: String) {
        press(Key.DirectionUp)
        repeat(4) { if (!isFocusedOn("Collections")) press(Key.DirectionLeft) }
        repeat(3) { if (!isFocusedOn(name)) press(Key.DirectionRight) }
        assertTrue("on ${focusedLabel()}", isFocusedOn(name))
        press(Key.DirectionCenter)
    }

    @Test
    fun `browse by country, open a channel, come back to it, and find the group where it was left`() {
        openLive()
        chooseFacet("Countries")
        shoot("live_countries")
        press(Key.DirectionDown)
        assertFocused("All channels")
        moveTo("Chile", Key.DirectionDown)
        press(Key.DirectionRight)
        val chile = library.group("country:cl")!!.items
        assertFocused(chile[0].name)
        press(Key.DirectionDown, Key.DirectionDown)
        assertFocused(chile[2].name)

        press(Key.DirectionCenter)
        assertEquals(chile[2].streamUrl, engine.opened.last())
        waitFor(hasText("Channel ${chile[2].number}", substring = true))
        back()
        back()
        assertFocused(chile[2].name)

        press(Key.DirectionLeft)
        assertFocused("Chile")
        press(Key.DirectionDown)
        press(Key.DirectionUp)
        press(Key.DirectionRight)
        assertFocused(chile[2].name)

        // Leaving the screen and coming back through the menu keeps the place too.
        back()
        press(Key.DirectionLeft, Key.DirectionLeft)
        moveTo("Live TV", Key.DirectionUp)
        press(Key.DirectionCenter)
        assertFocused(chile[2].name)
    }

    @Test
    fun `holding down leaps through a long list`() {
        openLive()
        rule.onRoot().performKeyInput {
            keyDown(Key.DirectionDown)
            advanceEventTime(4_000)
        }
        shoot("live_quick_jump")
        rule.onRoot().performKeyInput { keyUp(Key.DirectionDown) }
        rule.waitForIdle()

        val name = library.live.indexOfFirst { isFocusedOn(it.name) }
        assertTrue("reached row $name", name > 90)
        press(Key.DirectionDown)
        assertFocused(library.live[name + 1].name)
    }

    @Test
    fun `search finds channels and groups and Back returns to the result`() {
        start()
        press(Key.DirectionLeft, Key.DirectionLeft)
        moveTo("Explore", Key.DirectionDown)
        press(Key.DirectionCenter)
        shoot("explore_facets")
        press(Key.DirectionCenter)
        rule.onNode(hasSetTextAction()).performTextInput("costa uno")
        val results = library.searchIndex.search("costa uno").live
        waitFor(hasContentDescription(results[0].name))
        press(Key.DirectionDown)
        press(Key.DirectionRight)
        assertFocused(results[1].name)
        shoot("explore_large")
        press(Key.DirectionCenter)
        assertEquals(results[1].streamUrl, engine.opened.last())
        back()
        back()
        assertFocused(results[1].name)
    }

    @Test
    fun `every channel is listed and unencrypted ones play like the rest`() {
        openLive()
        assertEquals(library.live.map { it.id }, container.catalog.state.value.library.live.map { it.id })
        listOf("HBO Ejemplo", "ESPN 9", "Cinecanal Norte").forEach { name ->
            assertTrue(name, container.catalog.state.value.library.live.any { it.name == name && it.isPlayable })
        }
        shoot("live_unavailable")
        press(Key.DirectionCenter)
        press(Key.ChannelUp)
        assertTrue(engine.opened.last().startsWith("http://"))
        assertEquals(library.live[1].streamUrl, engine.opened.last())
    }

    @Test
    fun `other protocols say they are not supported`() {
        val mixed = "#EXTINF:-1,Uno\nhttps://media.example/1.m3u8\n#EXTINF:-1,Dos\nrtmp://media.example/2\n"
        launch(store, mapOf(HomeLab.source.id to mixed))
        waitFor(hasContentDescription("Dos"))
        waitFor(hasText("Not supported"))
        shoot("home_unsupported")
    }

    @Test
    fun `unavailable channels are only hidden when asked for`() {
        start()
        press(Key.DirectionLeft, Key.DirectionUp)
        moveTo("Sources", Key.DirectionRight)
        press(Key.DirectionCenter)
        waitFor(hasText("unsupported", substring = true))
        shoot("sources_homelab")
        press(Key.DirectionRight)
        moveTo("Hide unavailable channels", Key.DirectionDown)
        press(Key.DirectionCenter)
        rule.waitUntil { store.hideFlow.value }
        rule.waitUntil(10_000) { container.catalog.state.value.library.live.size == library.playableLive.size }
    }

    @Test
    fun `the saved catalogue shows at once and a refresh moves neither focus nor playback`() {
        val saved = M3uParser().parse(text.reader(), HomeLab.source.id)
        val answer = CompletableDeferred<Playlist?>()
        start(
            object : ChannelSource {
                override suspend fun cached(source: PlaylistSource) = saved
                override suspend fun refresh(source: PlaylistSource) = answer.await()
            },
        )
        press(Key.DirectionDown, Key.DirectionDown)
        press(Key.DirectionCenter)
        val opened = engine.opened.toList()
        val before = container.catalog.state.value.library

        val extra = "#EXTINF:-1 tvg-id=\"New.cl\" group-title=\"Catalogo - HomeLab Original;País - Chile\",Recién Llegado\nhttps://media.example/new.m3u8\n"
        answer.complete(M3uParser().parse((extra + text).reader(), HomeLab.source.id))
        rule.waitUntil(10_000) { container.catalog.state.value.library !== before && !container.catalog.state.value.loading }
        rule.waitForIdle()

        assertNotEquals(before.live.size, container.catalog.state.value.library.live.size)
        assertFocused(library.live[2].name)
        assertEquals(opened, engine.opened)
        assertEquals(0, engine.stops)
    }

    @Test
    fun `an unchanged catalogue keeps the same library`() {
        val saved = M3uParser().parse(text.reader(), HomeLab.source.id)
        val answer = CompletableDeferred<Playlist?>()
        start(
            object : ChannelSource {
                override suspend fun cached(source: PlaylistSource) = saved
                override suspend fun refresh(source: PlaylistSource) = answer.await()
            },
        )
        val before = container.catalog.state.value.library
        answer.complete(null)
        rule.waitUntil(10_000) { !container.catalog.state.value.loading }
        assertTrue(before === container.catalog.state.value.library)
    }

    @Test
    fun collections() {
        openLive()
        press(Key.DirectionLeft)
        press(Key.DirectionDown, Key.DirectionDown)
        assertFocused("HomeLab Original")
        rule.mainClock.advanceTimeBy(500)
        shoot("live_collections")
    }
}
