package com.brisatv.app.player

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.ResumePoint

/**
 * What the single player of the app is playing. Screens only show it: going from the preview to full screen
 * and back never touches the engine, so playback continues undisturbed.
 */
@Stable
class PlaybackSession(val engine: PlaybackEngine, private val onProgress: (ResumePoint) -> Unit) {
    var current by mutableStateOf<Channel?>(null)
        private set

    private var active = false
    private var startMillis = 0L

    /** Whether the current title played to its end, so that choosing it again starts over. */
    private var ended = false

    /** Plays [channel], or does nothing when it is already the current one, unless that has played to its end. */
    fun tune(channel: Channel, resumeAtMillis: Long = 0) {
        if (active) ended = engine.status == PlaybackStatus.ENDED
        val isCurrent = channel.id == current?.id && channel.streamUrl == current?.streamUrl
        if (isCurrent && !ended) return
        saveProgress()
        current = channel
        startMillis = resumeAtMillis
        ended = false
        if (active) open()
    }

    /** Starts the current channel when a screen that shows the video appears. */
    fun activate() {
        if (active) return
        active = true
        open()
    }

    /** Stops playback while nothing shows the video. */
    fun deactivate() {
        if (!active) return
        saveProgress()
        ended = ended || engine.status == PlaybackStatus.ENDED
        startMillis = if (current?.isLive == false && !ended) engine.positionMillis else 0
        active = false
        engine.stop()
    }

    fun clear() {
        current = null
        engine.stop()
    }

    fun saveProgress() {
        val channel = current ?: return
        if (active && !channel.isLive && engine.durationMillis > 0) {
            onProgress(ResumePoint(channel.id, engine.positionMillis, engine.durationMillis))
        }
    }

    private fun open() {
        current?.let { engine.open(it.streamUrl, startMillis, loop = it.isLive) }
    }
}
