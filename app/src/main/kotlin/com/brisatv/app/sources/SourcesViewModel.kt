package com.brisatv.app.sources

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.brisatv.app.AppContainer
import com.brisatv.app.shared.SourceStatus
import com.brisatv.app.shared.screenState
import com.brisatv.core.usecase.AddSourceResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@Immutable
data class SourcesState(
    val loading: Boolean = true,
    val sources: List<SourceStatus> = emptyList(),
    val lastResult: AddSourceResult? = null,
    val hideUnavailable: Boolean = false,
) {
    val unsupportedCount get() = sources.sumOf { it.unsupportedCount }
}

class SourceForm {
    val name = TextFieldState()
    val playlistUrl = TextFieldState()
    val epgUrl = TextFieldState()

    fun clear() = listOf(name, playlistUrl, epgUrl).forEach { it.clearText() }
}

class SourcesViewModel(private val container: AppContainer) : ViewModel() {
    private val manage = container.manageSources
    private val lastResult = MutableStateFlow<AddSourceResult?>(null)

    val form = SourceForm()

    val state = screenState(
        combine(
            container.sources.sources,
            container.catalog.state,
            lastResult,
            container.viewing.hideUnavailable,
        ) { sources, catalog, result, hide ->
            SourcesState(
                loading = catalog.loading,
                sources = sources.map { source ->
                    catalog.sources.find { it.source.id == source.id }?.copy(source = source) ?: SourceStatus(source)
                },
                lastResult = result,
                hideUnavailable = hide,
            )
        },
        SourcesState(),
    )

    fun add() {
        viewModelScope.launch {
            val result = manage.add(
                name = form.name.text.toString(),
                playlistUrl = form.playlistUrl.text.toString(),
                epgUrl = form.epgUrl.text.toString(),
            )
            if (result == AddSourceResult.ADDED) form.clear()
            lastResult.value = result
        }
    }

    fun setEnabled(sourceId: String, enabled: Boolean) {
        viewModelScope.launch { manage.setEnabled(sourceId, enabled) }
    }

    fun remove(sourceId: String) {
        viewModelScope.launch { manage.remove(sourceId) }
    }

    fun setHideUnavailable(hide: Boolean) {
        viewModelScope.launch { container.viewing.setHideUnavailable(hide) }
    }

    fun refresh() = container.catalog.refresh()
}
