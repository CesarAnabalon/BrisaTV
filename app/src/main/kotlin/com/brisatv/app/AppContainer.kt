package com.brisatv.app

import android.content.Context
import com.brisatv.app.live.LivePosition
import com.brisatv.app.player.ExoPlaybackEngine
import com.brisatv.app.player.PlaybackEngine
import com.brisatv.app.shared.Catalog
import com.brisatv.app.shared.data.HttpFetcher
import com.brisatv.app.shared.data.M3uChannelSource
import com.brisatv.app.shared.data.PreferencesFavoritesRepository
import com.brisatv.app.shared.data.PreferencesResumeRepository
import com.brisatv.app.shared.data.PreferencesSourceRepository
import com.brisatv.app.shared.data.PreferencesViewingRepository
import com.brisatv.app.shared.data.XmltvEpgSource
import com.brisatv.app.shared.data.networkStatus
import com.brisatv.app.shared.data.settings
import com.brisatv.core.port.ChannelSource
import com.brisatv.core.port.EpgSource
import com.brisatv.core.port.FavoritesRepository
import com.brisatv.core.port.ResumeRepository
import com.brisatv.core.port.SourceRepository
import com.brisatv.core.port.ViewingRepository
import com.brisatv.core.usecase.LoadChannels
import com.brisatv.core.usecase.LoadGuide
import com.brisatv.core.usecase.ManageSources
import com.brisatv.core.usecase.ToggleFavorite
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow

class AppContainer(
    val sources: SourceRepository,
    val favorites: FavoritesRepository,
    val resume: ResumeRepository,
    val viewing: ViewingRepository,
    channelSource: ChannelSource,
    epgSource: EpgSource,
    val online: Flow<Boolean>,
    val now: () -> Long,
    val createEngine: () -> PlaybackEngine,
) {
    /** Outlives screens, for writes that must finish after one closes. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val manageSources = ManageSources(sources)
    val toggleFavorite = ToggleFavorite(favorites)
    val catalog = Catalog(sources, LoadChannels(channelSource), LoadGuide(epgSource), viewing.hideUnavailable, now, scope)

    /** Where the viewer left the Live TV screen; kept while the app runs. */
    val livePosition = LivePosition()

    companion object {
        fun create(context: Context): AppContainer {
            val fetcher = HttpFetcher(File(context.cacheDir, "playlists"))
            val store = context.settings
            return AppContainer(
                sources = PreferencesSourceRepository(store),
                favorites = PreferencesFavoritesRepository(store),
                resume = PreferencesResumeRepository(store),
                viewing = PreferencesViewingRepository(store),
                channelSource = M3uChannelSource(fetcher, context.assets),
                epgSource = XmltvEpgSource(fetcher),
                online = networkStatus(context),
                now = System::currentTimeMillis,
                createEngine = { ExoPlaybackEngine(context) },
            )
        }
    }
}
