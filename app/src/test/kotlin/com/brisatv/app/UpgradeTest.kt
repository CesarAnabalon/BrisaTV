package com.brisatv.app

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.media3.common.PlaybackException
import com.brisatv.app.player.HlsFallback
import com.brisatv.app.shared.data.AddHomeLabSource
import com.brisatv.app.shared.data.DemoSource
import com.brisatv.app.shared.data.PreferencesFavoritesRepository
import com.brisatv.app.shared.data.PreferencesResumeRepository
import com.brisatv.app.shared.data.PreferencesSourceRepository
import com.brisatv.app.shared.data.PreferencesViewingRepository
import com.brisatv.core.domain.HomeLab
import com.brisatv.core.domain.ResumePoint
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class UpgradeTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** Opens the settings file as a new run of the app would, closing it afterwards. */
    private fun <T> run(migrate: Boolean = true, block: suspend (androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>) -> T): T =
        runBlocking {
            val job = Job()
            val store = PreferenceDataStoreFactory.create(
                migrations = if (migrate) listOf(AddHomeLabSource) else emptyList(),
                scope = CoroutineScope(Dispatchers.IO + job),
            ) { File(folder.root, "settings.preferences_pb") }
            block(store).also { job.cancelAndJoin() }
        }

    @Test
    fun `an update keeps everything and adds the home server once`() {
        val mine = """[{"id":"demo","name":"Demo","playlistUrl":"asset:demo.m3u","enabled":false},""" +
            """{"id":"abc","name":"Mine","playlistUrl":"https:\/\/a.test\/l.m3u","epgUrl":"https:\/\/a.test\/g.xml","enabled":true}]"""
        run(migrate = false) { store ->
            store.edit {
                it[stringPreferencesKey("sources")] = mine
                it[stringSetPreferencesKey("favorites")] = setOf("abc-1", "abc-2")
                it[stringPreferencesKey("resume")] = """[{"id":"abc-3","position":60000,"duration":600000}]"""
                it[stringPreferencesKey("last_channel")] = "abc-1"
                it[stringPreferencesKey("pinned_categories")] = """["news"]"""
            }
        }

        run { store ->
            val sources = PreferencesSourceRepository(store).sources.first()
            assertEquals(listOf("demo", "abc", HomeLab.source.id), sources.map { it.id })
            assertEquals(listOf(false, true, true), sources.map { it.enabled })
            assertEquals("https://a.test/g.xml", sources[1].epgUrl)
            assertEquals("http://192.168.1.50:8080/iptv/channels.m3u", sources[2].playlistUrl)
            assertEquals(setOf("abc-1", "abc-2"), PreferencesFavoritesRepository(store).favorites.first())
            assertEquals(listOf(ResumePoint("abc-3", 60_000, 600_000)), PreferencesResumeRepository(store).points.first())
            val viewing = PreferencesViewingRepository(store)
            assertEquals("abc-1", viewing.lastChannelId.first())
            assertEquals(listOf("news"), viewing.pinnedCategories.first())
            assertFalse(viewing.hideUnavailable.first())
        }
        run { assertEquals(3, PreferencesSourceRepository(it).sources.first().size) }
    }

    @Test
    fun `removing or disabling the home server is final`() {
        run { store ->
            PreferencesSourceRepository(store).update { all -> all.map { if (it.id == HomeLab.source.id) it.copy(enabled = false) else it } }
        }
        run { store ->
            val repository = PreferencesSourceRepository(store)
            assertEquals(false, repository.sources.first().single { it.id == HomeLab.source.id }.enabled)
            repository.update { all -> all.filterNot { it.id == HomeLab.source.id } }
        }
        run { assertEquals(listOf(DemoSource), PreferencesSourceRepository(it).sources.first()) }
    }

    @Test
    fun `a new installation starts with the demo and the home server`() {
        run { assertEquals(listOf(DemoSource, HomeLab.source), PreferencesSourceRepository(it).sources.first()) }
    }

    @Test
    fun `an unreadable stream of unknown format is tried as HLS exactly once`() {
        val fallback = HlsFallback()
        val unreadable = PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED

        fallback.reset("https://a.test/live")
        assertNull(fallback.next(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS))
        assertEquals("https://a.test/live", fallback.next(unreadable))
        assertNull(fallback.next(unreadable))
        fallback.reset("https://a.test/live.mp4")
        assertNull(fallback.next(unreadable))
    }
}
