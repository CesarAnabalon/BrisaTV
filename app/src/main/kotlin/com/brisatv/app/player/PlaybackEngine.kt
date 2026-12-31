package com.brisatv.app.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.compose.ContentFrame
import com.brisatv.core.domain.hasUnknownFormat
import com.brisatv.core.domain.isWebUrl

enum class PlaybackStatus { BUFFERING, READY, ENDED, UNREACHABLE, UNSUPPORTED }

val PlaybackStatus.isError get() = this >= PlaybackStatus.UNREACHABLE

/** The video player behind the app; [status] and [playing] are observable Compose state. */
@Stable
interface PlaybackEngine {
    val status: PlaybackStatus
    val playing: Boolean
    val positionMillis: Long

    /** Zero while unknown. */
    val durationMillis: Long

    fun open(url: String, startMillis: Long, loop: Boolean)

    fun retry()

    fun play()

    fun pause()

    fun seekTo(positionMillis: Long)

    /** Frees the decoder and the network, keeping the engine reusable; [status] goes back to buffering. */
    fun stop()

    fun release()

    @Composable
    fun Video(modifier: Modifier)
}

@OptIn(UnstableApi::class)
class ExoPlaybackEngine(context: Context) : PlaybackEngine, Player.Listener {
    override var status by mutableStateOf(PlaybackStatus.BUFFERING)
        private set
    override var playing by mutableStateOf(false)
        private set

    private val hlsFallback = HlsFallback()

    /** Streams may redirect between http and https. */
    private val webStreams = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)

    private val player: ExoPlayer = ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(context, webStreams)))
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()
        .also { it.addListener(this) }

    override val positionMillis get() = player.currentPosition
    override val durationMillis get() = player.duration.coerceAtLeast(0)

    override fun open(url: String, startMillis: Long, loop: Boolean) {
        hlsFallback.reset(url)
        if (!isWebUrl(url)) {
            player.stop()
            player.clearMediaItems()
            status = PlaybackStatus.UNSUPPORTED
            return
        }
        player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.setMediaItem(MediaItem.fromUri(url), if (startMillis > 0) startMillis else C.TIME_UNSET)
        start()
    }

    override fun retry() {
        if (player.mediaItemCount > 0) start()
    }

    override fun play() = player.play()

    override fun pause() = player.pause()

    override fun seekTo(positionMillis: Long) = player.seekTo(positionMillis)

    override fun stop() {
        player.stop()
        status = PlaybackStatus.BUFFERING
    }

    override fun release() = player.release()

    @Composable
    override fun Video(modifier: Modifier) = ContentFrame(player, modifier)

    private fun start() {
        status = PlaybackStatus.BUFFERING
        player.prepare()
        player.play()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        when (playbackState) {
            Player.STATE_BUFFERING -> status = PlaybackStatus.BUFFERING
            Player.STATE_READY -> status = PlaybackStatus.READY
            Player.STATE_ENDED -> status = PlaybackStatus.ENDED
        }
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        playing = playWhenReady
    }

    override fun onPlayerError(error: PlaybackException) {
        hlsFallback.next(error.errorCode)?.let { url ->
            player.setMediaItem(MediaItem.Builder().setUri(url).setMimeType(MimeTypes.APPLICATION_M3U8).build())
            start()
            return
        }
        status = when (error.errorCode) {
            // The player was paused for longer than the live window; jump back to the live edge.
            PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> {
                player.seekToDefaultPosition()
                player.prepare()
                PlaybackStatus.BUFFERING
            }
            in IO_ERROR_CODES -> PlaybackStatus.UNREACHABLE
            else -> PlaybackStatus.UNSUPPORTED
        }
    }

    private companion object {
        val IO_ERROR_CODES = 2000..2999
    }
}

/** Gives a stream whose address does not reveal its format one more chance, as HLS. */
class HlsFallback {
    private var candidate: String? = null

    fun reset(url: String) {
        candidate = url.takeIf(::hasUnknownFormat)
    }

    /** The address to try again as HLS after [errorCode], or null to report the error. */
    fun next(errorCode: Int): String? {
        if (errorCode != PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED) return null
        return candidate.also { candidate = null }
    }
}
