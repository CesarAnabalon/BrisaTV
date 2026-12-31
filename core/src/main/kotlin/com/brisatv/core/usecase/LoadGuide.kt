package com.brisatv.core.usecase

import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.PlaylistSource
import com.brisatv.core.domain.Programme
import com.brisatv.core.domain.SourceFailure
import com.brisatv.core.port.EpgSource

/** [programmes] is keyed by channel id. */
data class GuideLoad(val programmes: Map<String, List<Programme>>, val failures: List<SourceFailure>)

class LoadGuide(private val epgSource: EpgSource) {
    suspend operator fun invoke(
        sources: List<PlaylistSource>,
        channels: List<Channel>,
        nowMillis: Long,
    ): GuideLoad {
        val channelsBySource = channels.filter { it.epgId != null }.groupBy { it.sourceId }
        val (loaded, failures) = sources
            .filter { it.enabled && it.epgUrl != null && it.id in channelsBySource }
            .loadEach { source ->
                val sourceChannels = channelsBySource.getValue(source.id)
                val wanted = sourceChannels.mapNotNullTo(HashSet()) { it.epgId }
                val byEpgId = epgSource.load(source.epgUrl!!) {
                    it.epgId in wanted && it.overlaps(nowMillis, nowMillis + WINDOW_MILLIS)
                }.groupBy { it.epgId }
                sourceChannels.mapNotNull { channel -> byEpgId[channel.epgId]?.let { channel.id to it } }
            }
        return GuideLoad(loaded.flatten().toMap(), failures)
    }

    private fun Programme.overlaps(from: Long, until: Long) =
        startMillis < until && (endMillis ?: (startMillis + MAX_OPEN_ENDED_MILLIS)) > from

    private companion object {
        const val HOUR_MILLIS = 3_600_000L
        const val WINDOW_MILLIS = 48 * HOUR_MILLIS
        const val MAX_OPEN_ENDED_MILLIS = 12 * HOUR_MILLIS
    }
}
