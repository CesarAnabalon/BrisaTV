package com.brisatv.app.guide

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import com.brisatv.app.shared.Catalog
import com.brisatv.app.shared.screenState
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.Programme
import kotlinx.coroutines.flow.map

@Immutable
data class GuideRow(val channel: Channel, val programmes: List<Programme>)

@Immutable
data class GuideState(val loading: Boolean = true, val rows: List<GuideRow> = emptyList())

class GuideViewModel(catalog: Catalog) : ViewModel() {
    val state = screenState(
        catalog.state.map { current ->
            GuideState(
                loading = current.loading && current.library.isEmpty,
                rows = current.library.live.mapNotNull { channel ->
                    current.programmes[channel.id]?.let { GuideRow(channel, it) }
                },
            )
        },
        GuideState(),
    )
}
