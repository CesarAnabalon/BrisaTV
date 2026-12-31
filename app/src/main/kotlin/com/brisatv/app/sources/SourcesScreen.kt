package com.brisatv.app.sources

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.brisatv.app.R
import com.brisatv.app.shared.ActionButton
import com.brisatv.app.shared.ContentStart
import com.brisatv.app.shared.Destination
import com.brisatv.app.shared.IconButton
import com.brisatv.app.shared.MenuScreen
import com.brisatv.app.shared.ScreenHeader
import com.brisatv.app.shared.SourceStatus
import com.brisatv.app.shared.TvTextField
import com.brisatv.app.shared.data.DemoSource
import com.brisatv.app.shared.design.FocusMemory
import com.brisatv.app.shared.design.FocusSurface
import com.brisatv.app.shared.design.Icons
import com.brisatv.app.shared.design.MarginScroll
import com.brisatv.app.shared.design.Palette
import com.brisatv.app.shared.design.Shapes
import com.brisatv.app.shared.design.Space
import com.brisatv.app.shared.design.Type
import com.brisatv.app.shared.design.rememberFocusMemory
import com.brisatv.app.shared.design.remembersFocus
import com.brisatv.app.shared.sourceName
import com.brisatv.core.usecase.AddSourceResult
import java.net.URI

@Composable
fun SourcesRoute(viewModel: SourcesViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SourcesScreen(
        state,
        viewModel.form,
        viewModel::add,
        viewModel::setEnabled,
        viewModel::remove,
        viewModel::setHideUnavailable,
        viewModel::refresh,
    )
}

@Composable
fun SourcesScreen(
    state: SourcesState,
    form: SourceForm,
    onAdd: () -> Unit,
    onSetEnabled: (String, Boolean) -> Unit,
    onRemove: (String) -> Unit,
    onHideUnavailable: (Boolean) -> Unit,
    onRefresh: () -> Unit,
) {
    val memory = rememberFocusMemory()
    val margin = with(LocalDensity.current) { 64.dp.toPx() }
    MenuScreen(Destination.Sources, memory, defaultFocus = "url", ready = true) {
        Column(Modifier.fillMaxSize().padding(start = ContentStart, end = Space.ScreenH, top = Space.ScreenV)) {
            ScreenHeader(stringResource(R.string.sources))
            Row(Modifier.fillMaxSize().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                AddForm(form, state.lastResult, memory, onAdd, Modifier.width(350.dp))
                CompositionLocalProvider(LocalBringIntoViewSpec provides remember(margin) { MarginScroll(margin, margin) }) {
                    LazyColumn(
                        Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(state.sources, key = { it.source.id }) { status ->
                            SourceCard(
                                status = status,
                                loading = state.loading,
                                memory = memory,
                                onToggle = { onSetEnabled(status.source.id, !status.source.enabled) },
                                onRemove = { onRemove(status.source.id) },
                            )
                        }
                        item(key = "unavailable") {
                            UnavailableCard(state, memory) { onHideUnavailable(!state.hideUnavailable) }
                        }
                        item(key = "refresh") {
                            ActionButton(stringResource(R.string.refresh), Icons.Refresh, onRefresh, Modifier.remembersFocus(memory, "refresh"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddForm(
    form: SourceForm,
    lastResult: AddSourceResult?,
    memory: FocusMemory,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.add_source), style = Type.Title)
        TvTextField(
            form.playlistUrl,
            stringResource(R.string.playlist_url),
            Modifier.remembersFocus(memory, "url"),
            KeyboardType.Uri,
        )
        TvTextField(form.epgUrl, stringResource(R.string.epg_url), Modifier.remembersFocus(memory, "epg"), KeyboardType.Uri)
        TvTextField(form.name, stringResource(R.string.source_name), Modifier.remembersFocus(memory, "name"))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            ActionButton(
                stringResource(R.string.add),
                Icons.Plus,
                onAdd,
                Modifier.remembersFocus(memory, "add"),
                color = Palette.RaisedHigh,
            )
            if (lastResult != null) {
                Text(
                    stringResource(message(lastResult)),
                    style = Type.Label,
                    color = if (lastResult == AddSourceResult.ADDED) Palette.Seafoam else Palette.Coral,
                )
            }
        }
        Text(
            stringResource(R.string.rights_notice),
            Modifier.padding(top = 6.dp).background(Palette.Raised.copy(alpha = 0.6f), Shapes.Medium).padding(14.dp),
            style = Type.Label,
            color = Palette.TextMuted,
        )
    }
}

private fun message(result: AddSourceResult): Int = when (result) {
    AddSourceResult.ADDED -> R.string.add_ok
    AddSourceResult.INVALID_PLAYLIST_URL -> R.string.add_invalid_playlist
    AddSourceResult.INVALID_EPG_URL -> R.string.add_invalid_epg
    AddSourceResult.HTTPS_REQUIRED -> R.string.add_https_required
    AddSourceResult.DUPLICATE -> R.string.add_duplicate
}

@Composable
private fun SourceCard(
    status: SourceStatus,
    loading: Boolean,
    memory: FocusMemory,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    val source = status.source
    val name = sourceName(source)
    val isDemo = source.id == DemoSource.id
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        FocusSurface(
            onClick = onToggle,
            modifier = Modifier.weight(1f).heightIn(min = 92.dp).remembersFocus(memory, "source:${source.id}").semantics {
                contentDescription = name
                toggleableState = ToggleableState(source.enabled)
            },
            shape = Shapes.Large,
            focusedScale = 1.02f,
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(name, style = Type.BodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (isDemo) stringResource(R.string.demo_source_text) else URI(source.playlistUrl).host.orEmpty(),
                        style = Type.Label,
                        color = Palette.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    StatusLine(status, loading)
                    NotPlayable(status)
                }
                Toggle(source.enabled)
            }
        }
        if (!isDemo) {
            IconButton(
                stringResource(R.string.remove_source, name),
                Icons.Trash,
                onRemove,
                Modifier.remembersFocus(memory, "remove:${source.id}"),
            )
        }
    }
}

@Composable
private fun StatusLine(status: SourceStatus, loading: Boolean) {
    val (color, text) = when {
        !status.source.enabled -> Palette.TextMuted to stringResource(R.string.status_disabled)
        status.channelsFailed && !status.isEmpty -> Palette.Sand to stringResource(R.string.status_saved_copy, counts(status))
        status.channelsFailed -> Palette.Coral to stringResource(R.string.status_failed)
        status.isEmpty && loading -> Palette.TextMuted to stringResource(R.string.loading)
        status.guideFailed -> Palette.Coral to stringResource(R.string.status_guide_failed)
        else -> Palette.Seafoam to counts(status)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, Shapes.Pill))
        Text(text, style = Type.Label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** What the playlist has that the app cannot play. */
@Composable
private fun NotPlayable(status: SourceStatus) {
    if (status.source.enabled && status.unsupportedCount > 0) {
        Text(stringResource(R.string.count_unsupported, status.unsupportedCount), style = Type.Label, color = Palette.TextMuted)
    }
}

@Composable
private fun UnavailableCard(state: SourcesState, memory: FocusMemory, onToggle: () -> Unit) {
    val title = stringResource(R.string.hide_unavailable)
    FocusSurface(
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth().remembersFocus(memory, "unavailable").semantics {
            contentDescription = title
            toggleableState = ToggleableState(state.hideUnavailable)
        },
        shape = Shapes.Large,
        focusedScale = 1.02f,
    ) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = Type.BodyStrong)
                Text(
                    stringResource(R.string.hide_unavailable_text, state.unsupportedCount),
                    style = Type.Label,
                    color = Palette.TextMuted,
                )
            }
            Toggle(state.hideUnavailable)
        }
    }
}

@Composable
private fun counts(status: SourceStatus): String {
    val live = pluralStringResource(R.plurals.channels, status.liveCount, status.liveCount)
    if (status.onDemandCount == 0) return live
    return "$live  ·  ${pluralStringResource(R.plurals.on_demand, status.onDemandCount, status.onDemandCount)}"
}

@Composable
private fun Toggle(on: Boolean) {
    Box(
        Modifier.size(44.dp, 24.dp).background(if (on) Palette.Seafoam else Color.White.copy(alpha = 0.18f), Shapes.Pill).padding(3.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
    ) { Box(Modifier.size(18.dp).background(if (on) Palette.Ink else Palette.TextMuted, Shapes.Pill)) }
}
