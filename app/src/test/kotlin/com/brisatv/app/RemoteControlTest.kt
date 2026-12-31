package com.brisatv.app

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isNotSelected
import androidx.compose.ui.test.isSelected
import com.brisatv.app.player.PlaybackStatus
import com.brisatv.core.domain.PlaylistSource
import com.brisatv.core.domain.ResumePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a viewer can do with the D-pad, the channel and number keys, and Back. */
class RemoteControlTest : AppTest() {
    private fun url(name: String) = "https://tv.example/${name.hashCode()}"

    private fun openFromMenu(entry: String) {
        press(Key.DirectionLeft, Key.DirectionLeft)
        moveTo("Live TV", Key.DirectionUp)
        moveTo(entry, Key.DirectionDown)
        press(Key.DirectionCenter)
    }

    @Test
    fun `starts on the last watched channel with focus on it`() {
        launch()

        assertFocused("Horizonte Noticias")
        assertEquals(listOf(url("Horizonte Noticias")), engine.opened)
    }

    @Test
    fun `starts on the first channel when nothing was watched or it is gone`() {
        val store = SampleData.store().apply { lastChannelFlow.value = "main-gone" }
        launch(store)

        assertFocused("Faro Norte")
        assertEquals(listOf(url("Faro Norte")), engine.opened)
        assertEquals("main-gone", store.lastChannelFlow.value)
    }

    @Test
    fun `starts on a movie when there are no live channels`() {
        launch(FakeStore(listOf(SampleData.second)))

        assertFocused("The Paper Harbour")
        assertEquals(listOf("https://cine.example/1"), engine.opened)
    }

    @Test
    fun `moving focus does not tune, first OK tunes, second OK goes full screen without reopening`() {
        val store = SampleData.store()
        launch(store)
        press(Key.DirectionDown)
        assertFocused("Meridiano")
        assertEquals(1, engine.opened.size)

        press(Key.DirectionCenter)
        assertEquals(url("Meridiano"), engine.opened.last())
        rule.waitUntil { store.lastChannelFlow.value == SampleData.id("Meridiano") }
        assertFocused("Meridiano")

        press(Key.DirectionCenter)
        waitFor(hasText("Channel 4  ·  News"))
        assertEquals(2, engine.opened.size)
        assertEquals(0, engine.stops)
    }

    @Test
    fun `back from full screen keeps the same player running on the same channel`() {
        launch()
        press(Key.DirectionCenter)
        waitFor(hasText("Channel 3  ·  News"))

        back()
        back()

        assertFocused("Horizonte Noticias")
        assertEquals(1, engine.opened.size)
        assertEquals(0, engine.stops)
        assertEquals(0, engine.retries)
        assertFalse(engine.released)
    }

    @Test
    fun `zapping in full screen carries over to Home`() {
        launch()
        press(Key.DirectionCenter)
        press(Key.DirectionUp)
        press(Key.ChannelUp)
        assertEquals(url("Puerto Abierto"), engine.opened.last())
        press(Key.ChannelDown)
        assertEquals(url("Meridiano"), engine.opened.last())

        back()
        back()

        assertFocused("Meridiano")
        assertEquals(url("Meridiano"), engine.opened.last())
        assertEquals(4, engine.opened.size)
    }

    @Test
    fun `quick list opens over the video, tunes, and closes with Back before the player does`() {
        launch()
        press(Key.DirectionCenter)
        press(Key.DirectionLeft)
        assertFocused("Horizonte Noticias")
        press(Key.DirectionDown)
        assertFocused("Meridiano")
        assertEquals(1, engine.opened.size)

        press(Key.DirectionCenter)
        assertEquals(url("Meridiano"), engine.opened.last())
        waitFor(hasText("Channels"))

        back()
        waitFor(hasText("Channel 4  ·  News"))
        press(Key.DirectionUp)
        assertEquals(url("Puerto Abierto"), engine.opened.last())
    }

    @Test
    fun `number keys jump to a channel and unknown numbers do nothing`() {
        launch()
        press(Key.DirectionCenter)
        press(Key.One, Key.Two)
        waitFor(hasText("Pista Central"))
        press(Key.DirectionCenter)
        assertEquals(url("Pista Central"), engine.opened.last())

        press(Key.Nine, Key.Nine)
        waitFor(hasText("No such channel"))
        rule.mainClock.advanceTimeBy(3_000)
        assertEquals(2, engine.opened.size)
    }

    @Test
    fun `an error in the preview leaves focus alone and OK retries in full screen`() {
        launch()
        rule.runOnUiThread { engine.status = PlaybackStatus.UNREACHABLE }
        waitFor(hasText("The stream could not be reached."))
        assertFocused("Horizonte Noticias")

        press(Key.DirectionCenter)
        waitFor(hasText("Press OK to try again"))
        press(Key.DirectionCenter)
        assertEquals(1, engine.retries)
    }

    @Test
    fun `leaving Home stops the preview and coming back resumes it`() {
        launch()
        openFromMenu("Featured")
        assertFocused("Watch")
        assertEquals(1, engine.stops)

        back()
        assertEquals(listOf(url("Horizonte Noticias"), url("Horizonte Noticias")), engine.opened)
        assertFocused("Horizonte Noticias")
    }

    @Test
    fun `the menu opens from content, returns to the same item, and navigates`() {
        launch()
        openFromMenu("Movies")
        assertFocused("The Lighthouse Keeper's Map")
        press(Key.DirectionRight, Key.DirectionRight)
        assertFocused("Beyond the Blue Ridge")

        repeat(3) { press(Key.DirectionLeft) }
        assertFocused("Movies")
        press(Key.DirectionRight)
        assertFocused("The Lighthouse Keeper's Map")

        press(Key.DirectionLeft)
        press(Key.DirectionDown)
        assertFocused("Series")
        press(Key.DirectionCenter)
        assertFocused("Harbour Lane")
        back()
        assertEquals(2, engine.opened.size)
        assertTrue(rule.activity.isFinishing.not())
    }

    @Test
    fun `watching a movie resumes it and returns to its card, and Home goes back to live`() {
        engine.durationMillis = 5_530_000
        val store = SampleData.store()
        launch(store)
        openFromMenu("Movies")
        moveTo("Salt and Paper", Key.DirectionRight)
        press(Key.DirectionCenter)
        assertEquals("https://tv.example/film1", engine.opened.last())
        assertEquals(2_100_000L, engine.startPositions.last())

        engine.positionMillis = 2_100_000
        press(Key.DirectionRight, Key.DirectionRight)
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(listOf(2_120_000L), engine.seeks)
        press(Key.DirectionCenter)
        assertFalse(engine.playing)
        press(Key.MediaPlayPause)
        assertTrue(engine.playing)

        back()
        back()
        assertFocused("Salt and Paper")
        rule.waitUntil {
            store.resumeFlow.value.first() == ResumePoint(SampleData.id("Salt and Paper"), 2_120_000, 5_530_000)
        }
        back()
        assertEquals(url("Horizonte Noticias"), engine.opened.last())
    }

    @Test
    fun `a movie that ends closes the player and starts over when chosen again`() {
        engine.durationMillis = 5_100_000
        launch()
        openFromMenu("Movies")
        press(Key.DirectionCenter)
        engine.positionMillis = 5_100_000
        rule.runOnUiThread { engine.status = PlaybackStatus.ENDED }
        rule.waitForIdle()
        assertFocused("The Lighthouse Keeper's Map")

        press(Key.DirectionCenter)
        waitFor(hasText("OK to pause", substring = true))
        assertEquals(listOf(0L, 0L), engine.startPositions.takeLast(2))
        assertEquals("https://tv.example/film0", engine.opened.last())
        assertEquals(3, engine.opened.size)
    }

    @Test
    fun `holding OK toggles a favourite without tuning`() {
        val store = SampleData.store()
        launch(store)
        press(Key.DirectionDown)
        hold(Key.DirectionCenter, 1_000)

        rule.waitUntil { SampleData.id("Meridiano") in store.favoriteFlow.value }
        assertEquals(1, engine.opened.size)
    }

    @Test
    fun `the button beside the channels adds and removes a favourite`() {
        val store = SampleData.store()
        val meridiano = SampleData.id("Meridiano")
        launch(store)
        openFromMenu("Live TV")
        moveTo("Meridiano", Key.DirectionDown)
        press(Key.DirectionRight)
        assertFocused("Add to Favourites")
        press(Key.DirectionCenter)
        rule.waitUntil { meridiano in store.favoriteFlow.value }
        assertFocused("Remove favourite")
        shoot("live_favorite_button")
        press(Key.DirectionDown, Key.DirectionUp)
        assertFocused("Remove favourite")
        press(Key.DirectionCenter)
        rule.waitUntil { meridiano !in store.favoriteFlow.value }

        press(Key.DirectionLeft)
        assertFocused("Meridiano")
        assertEquals(1, engine.opened.size)
    }

    @Test
    fun `the player's button keeps a channel without disturbing it`() {
        val store = SampleData.store()
        val horizonte = SampleData.id("Horizonte Noticias")
        launch(store)
        press(Key.DirectionCenter)
        waitFor(hasText("Add to Favourites") and isNotSelected())
        press(Key.DirectionCenter)
        assertFalse(horizonte in store.favoriteFlow.value)

        press(Key.DirectionRight)
        waitFor(hasText("Add to Favourites") and isSelected())
        press(Key.DirectionCenter)
        rule.waitUntil { horizonte in store.favoriteFlow.value }
        waitFor(hasText("Remove favourite") and isSelected())
        shoot("player_favorite")
        press(Key.DirectionCenter)
        rule.waitUntil { horizonte !in store.favoriteFlow.value }
        assertEquals(1, engine.opened.size)

        // Left goes back to the video first and only then opens the list; changing channel leaves the button too.
        press(Key.DirectionLeft)
        waitFor(hasText("Add to Favourites") and isNotSelected())
        press(Key.DirectionRight, Key.DirectionUp)
        assertEquals(url("Meridiano"), engine.opened.last())
        waitFor(hasText("Add to Favourites") and isNotSelected())
        press(Key.DirectionLeft)
        assertFocused("Meridiano")
    }

    @Test
    fun `a movie is kept with Down and OK, and seeking leaves the button`() {
        engine.durationMillis = 5_100_000
        val store = SampleData.store()
        val movie = SampleData.id("The Lighthouse Keeper's Map")
        launch(store)
        openFromMenu("Movies")
        press(Key.DirectionCenter)
        press(Key.DirectionDown, Key.DirectionCenter)
        rule.waitUntil { movie in store.favoriteFlow.value }
        assertTrue(engine.playing)
        press(Key.DirectionRight, Key.DirectionCenter)
        assertFalse(engine.playing)
        assertTrue(movie in store.favoriteFlow.value)
        shoot("player_movie_favorite")
    }

    @Test
    fun `removing the last favourite with the button leaves focus somewhere useful`() {
        val store = SampleData.store().apply { favoriteFlow.value = setOf(SampleData.id("Costa 24")) }
        launch(store)
        openFromMenu("Live TV")
        press(Key.DirectionLeft)
        moveTo("Favourites", Key.DirectionDown)
        press(Key.DirectionRight)
        assertFocused("Costa 24")
        press(Key.DirectionRight, Key.DirectionCenter)
        rule.waitUntil { store.favoriteFlow.value.isEmpty() }
        assertFocused("Add to Favourites")
        press(Key.DirectionLeft)
        assertFocused("Favourites")
    }

    @Test
    fun `holding OK on a live category pins it to the menu`() {
        val store = SampleData.store()
        launch(store)
        openFromMenu("Live TV")
        press(Key.DirectionLeft)
        assertFocused("All channels")
        moveTo("Kids", Key.DirectionDown)
        hold(Key.DirectionCenter, 1_000)

        rule.waitUntil { store.pinnedFlow.value == listOf("culture", "sports", "kids") }
        press(Key.DirectionLeft)
        moveTo("Kids", Key.DirectionDown)
        press(Key.DirectionCenter)
        assertFocused("Pequeña Ballena")
    }

    @Test
    fun `the guide moves through time and channels and opens the selected one`() {
        launch()
        press(Key.DirectionLeft, Key.DirectionUp)
        moveTo("Guide", Key.DirectionRight)
        press(Key.DirectionCenter)
        press(Key.DirectionDown, Key.DirectionRight, Key.DirectionRight, Key.DirectionRight)
        press(Key.DirectionCenter)
        assertEquals(url("Costa 24"), engine.opened.last())
        back()
        back()
        press(Key.DirectionLeft)
        press(Key.DirectionCenter)
        assertEquals(url("Costa 24"), engine.opened.last())
    }

    @Test
    fun `a new viewer is led to add a source`() {
        launch(FakeStore(emptyList<PlaylistSource>()))
        assertFocused("Add a source")
        press(Key.DirectionCenter)
        assertFocused("M3U playlist address")
        assertTrue(engine.opened.isEmpty())
    }

    @Test
    fun `Back goes from a detail to its section, then Home, then out`() {
        launch()
        openFromMenu("Series")
        press(Key.DirectionCenter)
        assertFocused("Arrival")
        back()
        assertFocused("Harbour Lane")
        back()
        assertFocused("Horizonte Noticias")
        back()
        rule.waitUntil { rule.activity.isFinishing }
    }
}
