package com.brisatv.app

import android.net.Uri
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.brisatv.app.explore.ExploreRoute
import com.brisatv.app.explore.ExploreViewModel
import com.brisatv.app.featured.FeaturedRoute
import com.brisatv.app.featured.FeaturedViewModel
import com.brisatv.app.guide.GuideRoute
import com.brisatv.app.guide.GuideViewModel
import com.brisatv.app.home.HomeRoute
import com.brisatv.app.home.HomeViewModel
import com.brisatv.app.live.LiveRoute
import com.brisatv.app.live.LiveViewModel
import com.brisatv.app.player.PlaybackSession
import com.brisatv.app.player.PlaybackStage
import com.brisatv.app.player.PlayerRoute
import com.brisatv.app.player.PreviewSlot
import com.brisatv.app.player.VideoPlacement
import com.brisatv.app.shared.AppActions
import com.brisatv.app.shared.Destination
import com.brisatv.app.shared.LocalActions
import com.brisatv.app.shared.LocalMenu
import com.brisatv.app.shared.LocalNow
import com.brisatv.app.shared.rememberNow
import com.brisatv.app.sources.SourcesRoute
import com.brisatv.app.sources.SourcesViewModel
import com.brisatv.app.vod.MoviesRoute
import com.brisatv.app.vod.SeriesDetailRoute
import com.brisatv.app.vod.SeriesRoute
import com.brisatv.app.vod.VodViewModel
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.LibraryItem
import com.brisatv.core.domain.Series
import com.brisatv.core.domain.startChannel
import kotlinx.coroutines.delay

private const val HOME = "home"
private const val PLAYER = "player"
private const val SAVE_PROGRESS_MILLIS = 15_000L

@Composable
fun AppRoot(container: AppContainer) {
    val viewModel = viewModel { AppViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val session = remember { PlaybackSession(container.createEngine(), viewModel::saveProgress) }
    DisposableEffect(session) { onDispose { session.engine.release() } }

    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val placement = when (entry?.destination?.route) {
        HOME -> VideoPlacement.PREVIEW
        PLAYER -> VideoPlacement.FULLSCREEN
        else -> VideoPlacement.HIDDEN
    }
    val videoVisible = placement != VideoPlacement.HIDDEN

    LifecycleStartEffect(videoVisible) {
        if (videoVisible) session.activate()
        onStopOrDispose { session.deactivate() }
    }
    LaunchedEffect(videoVisible) {
        while (videoVisible) {
            delay(SAVE_PROGRESS_MILLIS)
            session.saveProgress()
        }
    }
    LaunchedEffect(state, placement) {
        if (state.ready && placement == VideoPlacement.PREVIEW) session.tuneForHome(state)
    }

    val latest by rememberUpdatedState(state)
    fun tune(channel: Channel) {
        session.tune(channel, latest.resume.find { it.channelId == channel.id }?.positionMillis ?: 0)
        viewModel.remember(channel)
    }

    fun open(item: LibraryItem) {
        when (item) {
            is Series -> navController.navigate("series/${Uri.encode(item.id)}")
            is Channel -> {
                tune(item)
                navController.navigate(PLAYER) { launchSingleTop = true }
            }
        }
    }

    val actions = remember(navController) {
        AppActions(navigate = navController::goTo, open = ::open, toggleFavorite = viewModel::toggleFavorite)
    }
    val slot = remember { PreviewSlot() }

    CompositionLocalProvider(
        LocalMenu provides state.menu,
        LocalActions provides actions,
        LocalNow provides rememberNow(container.now),
    ) {
        PlaybackStage(session.engine, if (session.current == null) VideoPlacement.HIDDEN else placement, slot) {
            NavHost(
                navController = navController,
                startDestination = HOME,
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
            ) {
                composable(HOME) {
                    HomeRoute(viewModel { HomeViewModel(container.catalog, container.favorites, container.online) }, session, slot, ::tune)
                }
                composable("live?group={group}") { screen ->
                    LiveRoute(
                        viewModel { LiveViewModel(container) },
                        screen.arguments?.getString("group"),
                    )
                }
                composable("featured") { FeaturedRoute(viewModel { FeaturedViewModel(container) }) }
                composable("movies") { MoviesRoute(viewModel { VodViewModel(container) }) }
                composable("series") { SeriesRoute(viewModel { VodViewModel(container) }) }
                composable("series/{id}") { screen ->
                    SeriesDetailRoute(viewModel { VodViewModel(container) }, screen.arguments?.getString("id").orEmpty())
                }
                composable("explore") { ExploreRoute(viewModel { ExploreViewModel(container) }) }
                composable("guide") { GuideRoute(viewModel { GuideViewModel(container.catalog) }) }
                composable("sources") { SourcesRoute(viewModel { SourcesViewModel(container) }) }
                composable(PLAYER) {
                    PlayerRoute(
                        session,
                        container.catalog,
                        container.favorites,
                        onTune = ::tune,
                        onClose = { navController.popBackStack(PLAYER, true) },
                    )
                }
            }
        }
    }
}

/** Keeps what is playing when it can stay on Home; otherwise picks the channel to start with. */
private fun PlaybackSession.tuneForHome(state: AppState) {
    val library = state.library
    val stays = current?.let { library.channel(it.id) != null && (it.isLive || library.live.isEmpty()) } ?: false
    if (stays) return
    // Better to wait for the source of the last channel than to start on another one and jump.
    val lastMayStillLoad = state.loading && state.lastChannelId?.let { library.channel(it) == null } == true
    if (lastMayStillLoad) return
    val start = library.startChannel(state.lastChannelId)
    if (start != null) tune(start) else clear()
}

/** Every section sits directly on top of Home, so Back always leads there. */
private fun NavHostController.goTo(destination: Destination) {
    val route = when (destination) {
        Destination.Home -> {
            popBackStack(HOME, inclusive = false)
            return
        }
        is Destination.Live -> "live" + destination.group?.let { "?group=${Uri.encode(it)}" }.orEmpty()
        Destination.Featured -> "featured"
        Destination.Movies -> "movies"
        Destination.Series -> "series"
        Destination.Explore -> "explore"
        Destination.Guide -> "guide"
        Destination.Sources -> "sources"
    }
    navigate(route) { popUpTo(HOME) }
}
