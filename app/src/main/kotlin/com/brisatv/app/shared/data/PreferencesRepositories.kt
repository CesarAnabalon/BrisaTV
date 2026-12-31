package com.brisatv.app.shared.data

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.brisatv.core.domain.HomeLab
import com.brisatv.core.domain.PlaylistSource
import com.brisatv.core.domain.ResumePoint
import com.brisatv.core.port.FavoritesRepository
import com.brisatv.core.port.ResumeRepository
import com.brisatv.core.port.SourceRepository
import com.brisatv.core.port.ViewingRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

val Context.settings: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
    produceMigrations = { listOf(AddHomeLabSource) },
)

private fun <T> DataStore<Preferences>.observe(read: (Preferences) -> T): Flow<T> =
    data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { read(it) }
        .distinctUntilChanged()

class PreferencesFavoritesRepository(private val store: DataStore<Preferences>) : FavoritesRepository {
    private val key = stringSetPreferencesKey("favorites")

    override val favorites: Flow<Set<String>> = store.observe { it[key].orEmpty() }

    override suspend fun update(transform: (Set<String>) -> Set<String>) {
        store.edit { it[key] = transform(it[key].orEmpty()) }
    }
}

class PreferencesSourceRepository(private val store: DataStore<Preferences>) : SourceRepository {
    override val sources: Flow<List<PlaylistSource>> = store.observe(StoredSources::read)

    override suspend fun update(transform: (List<PlaylistSource>) -> List<PlaylistSource>) {
        store.edit { StoredSources.write(it, transform(StoredSources.read(it))) }
    }
}

/** Offers the home server once, to new and existing installations. Removing or disabling it is final. */
object AddHomeLabSource : DataMigration<Preferences> {
    private val done = booleanPreferencesKey("homelab_source_added")

    override suspend fun shouldMigrate(currentData: Preferences) = currentData[done] != true

    override suspend fun migrate(currentData: Preferences): Preferences =
        currentData.toMutablePreferences().also { preferences ->
            val sources = StoredSources.read(preferences)
            if (sources.none { it.id == HomeLab.source.id }) StoredSources.write(preferences, sources + HomeLab.source)
            preferences[done] = true
        }

    override suspend fun cleanUp() = Unit
}

private object StoredSources {
    private val key = stringPreferencesKey("sources")

    fun write(preferences: MutablePreferences, sources: List<PlaylistSource>) {
        preferences[key] = encode(sources)
    }

    /** Nothing stored means first run, which starts with the demo source. */
    fun read(preferences: Preferences): List<PlaylistSource> {
        val array = JSONArray(preferences[key] ?: return listOf(DemoSource))
        return List(array.length()) { index ->
            val json = array.getJSONObject(index)
            PlaylistSource(
                id = json.getString("id"),
                name = json.getString("name"),
                playlistUrl = json.getString("playlistUrl"),
                epgUrl = json.optString("epgUrl").ifEmpty { null },
                enabled = json.getBoolean("enabled"),
            )
        }
    }

    private fun encode(sources: List<PlaylistSource>): String =
        JSONArray(
            sources.map {
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("playlistUrl", it.playlistUrl)
                    .put("epgUrl", it.epgUrl)
                    .put("enabled", it.enabled)
            },
        ).toString()
}

class PreferencesResumeRepository(private val store: DataStore<Preferences>) : ResumeRepository {
    private val key = stringPreferencesKey("resume")

    override val points: Flow<List<ResumePoint>> = store.observe(::decode)

    override suspend fun update(transform: (List<ResumePoint>) -> List<ResumePoint>) {
        store.edit { it[key] = encode(transform(decode(it))) }
    }

    private fun decode(preferences: Preferences): List<ResumePoint> {
        val array = JSONArray(preferences[key] ?: return emptyList())
        return List(array.length()) { index ->
            val json = array.getJSONObject(index)
            ResumePoint(json.getString("id"), json.getLong("position"), json.getLong("duration"))
        }
    }

    private fun encode(points: List<ResumePoint>): String =
        JSONArray(
            points.map {
                JSONObject().put("id", it.channelId).put("position", it.positionMillis).put("duration", it.durationMillis)
            },
        ).toString()
}

class PreferencesViewingRepository(private val store: DataStore<Preferences>) : ViewingRepository {
    private val lastChannelKey = stringPreferencesKey("last_channel")
    private val pinnedKey = stringPreferencesKey("pinned_categories")
    private val hideUnavailableKey = booleanPreferencesKey("hide_unavailable")

    override val lastChannelId: Flow<String?> = store.observe { it[lastChannelKey] }

    override suspend fun setLastChannel(channelId: String) {
        store.edit { it[lastChannelKey] = channelId }
    }

    override val hideUnavailable: Flow<Boolean> = store.observe { it[hideUnavailableKey] ?: false }

    override suspend fun setHideUnavailable(hide: Boolean) {
        store.edit { it[hideUnavailableKey] = hide }
    }

    override val pinnedCategories: Flow<List<String>?> = store.observe(::decodePinned)

    override suspend fun updatePinned(transform: (List<String>?) -> List<String>) {
        store.edit { it[pinnedKey] = JSONArray(transform(decodePinned(it))).toString() }
    }

    private fun decodePinned(preferences: Preferences): List<String>? {
        val array = JSONArray(preferences[pinnedKey] ?: return null)
        return List(array.length(), array::getString)
    }
}
