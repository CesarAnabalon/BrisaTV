package com.brisatv.app.shared

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import com.brisatv.app.R
import com.brisatv.app.shared.data.DemoSource
import com.brisatv.app.shared.design.Artwork
import com.brisatv.app.shared.design.FocusSurface
import com.brisatv.app.shared.design.Icon
import com.brisatv.app.shared.design.Icons
import com.brisatv.app.shared.design.Palette
import com.brisatv.app.shared.design.Shapes
import com.brisatv.app.shared.design.Space
import com.brisatv.app.shared.design.Type
import com.brisatv.core.domain.Channel
import com.brisatv.core.domain.Facet
import com.brisatv.core.domain.Library
import com.brisatv.core.domain.LibraryItem
import com.brisatv.core.domain.MediaKind
import com.brisatv.core.domain.PlaylistSource
import com.brisatv.core.domain.Series
import com.brisatv.core.domain.countryName
import java.util.Locale

@Composable
fun sourceName(source: PlaylistSource): String =
    if (source.id == DemoSource.id) stringResource(R.string.demo_source_name) else source.name

@Composable
fun ProgressBar(progress: () -> Float?, modifier: Modifier = Modifier, color: Color = Palette.Seafoam, height: Dp = 4.dp) {
    Box(
        modifier.fillMaxWidth().height(height).drawBehind {
            val fraction = progress() ?: return@drawBehind
            val radius = CornerRadius(size.height / 2)
            drawRoundRect(Color.White.copy(alpha = 0.22f), cornerRadius = radius)
            if (fraction > 0f) {
                drawRoundRect(color, size = Size(maxOf(size.width * fraction, size.height), size.height), cornerRadius = radius)
            }
        },
    )
}

@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.live_badge),
        modifier = modifier.background(Palette.Seafoam, Shapes.Small).padding(horizontal = 8.dp, vertical = 2.dp),
        style = Type.LabelStrong,
        color = Palette.Ink,
    )
}

@Composable
fun ActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Palette.Raised,
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = label },
        shape = Shapes.Pill,
        color = color,
        focusedColor = Palette.Sand,
        focusedContentColor = Palette.OnSand,
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 20.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, size = 20.dp)
            Text(label, style = Type.BodyStrong, maxLines = 1)
        }
    }
}

@Composable
fun IconButton(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.size(40.dp).semantics { contentDescription = label },
        shape = Shapes.Pill,
        focusedColor = Palette.Sand,
        focusedContentColor = Palette.OnSand,
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, size = 22.dp) }
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = Shapes.Pill,
        color = if (selected) Palette.RaisedHigh else Color.Transparent,
        focusedColor = Palette.Sand,
        contentColor = if (selected) Palette.Sand else Palette.TextMuted,
        focusedContentColor = Palette.OnSand,
    ) {
        Text(label, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = Type.BodyStrong, maxLines = 1)
    }
}

/** One line describing [item]: number and category for channels, length or episode count otherwise. */
@Composable
fun itemDetails(item: LibraryItem): String {
    val parts = when (item) {
        is Series -> listOf(
            pluralStringResource(R.plurals.seasons, item.seasons.size, item.seasons.size),
            pluralStringResource(R.plurals.episodes, item.episodeCount, item.episodeCount),
        )
        is Channel -> when (val kind = item.kind) {
            MediaKind.Live -> listOf(
                stringResource(R.string.channel_number, item.number),
                item.country?.let { countryName(it, LocalConfiguration.current.locales[0]) },
            )
            MediaKind.Movie -> listOf(durationText(item))
            is MediaKind.Episode -> listOf(kind.title, durationText(item))
        }
    }
    return (parts + item.category).filterNot { it.isNullOrEmpty() }.joinToString("  ·  ")
}

/** The one detail that fits under a card. */
@Composable
fun shortDetails(item: LibraryItem): String = when (item) {
    is Series -> pluralStringResource(R.plurals.seasons, item.seasons.size, item.seasons.size)
    is Channel -> (item.kind as? MediaKind.Episode)?.title ?: durationText(item)
}

@Composable
private fun durationText(channel: Channel): String =
    channel.durationSeconds?.let { stringResource(R.string.minutes, (it + 59) / 60) }.orEmpty()

/** Name for a card, where an episode needs its series to make sense. */
@Composable
fun itemTitle(item: LibraryItem): String {
    val episode = (item as? Channel)?.kind as? MediaKind.Episode ?: return item.title
    return "${episode.series} · ${stringResource(R.string.episode_code, episode.season, episode.number)}"
}

private val PosterWidth = 116.dp
private val WideWidth = 164.dp

/** Artwork with its title below: a poster for movies and series, a wide tile for everything else. */
@Composable
fun ItemCard(
    item: LibraryItem,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    poster: Boolean = item is Series || (item as? Channel)?.kind == MediaKind.Movie,
    subtitle: String? = null,
    progress: (() -> Float?)? = null,
) {
    val title = itemTitle(item)
    Column(Modifier.width(if (poster) PosterWidth else WideWidth)) {
        FocusSurface(
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(if (poster) 2f / 3f else 16f / 9f)
                .semantics { contentDescription = title },
        ) {
            Artwork(item, Modifier.fillMaxSize())
            if (item is Channel && !item.isPlayable) {
                Box(
                    Modifier.fillMaxSize().background(Palette.Ink.copy(alpha = 0.55f)).padding(10.dp),
                    contentAlignment = Alignment.BottomStart,
                ) { UnavailableNotice() }
            }
            if (isFavorite) FavoriteMark(Modifier.align(Alignment.TopEnd))
            if (progress != null) ProgressBar(progress, Modifier.align(Alignment.BottomCenter).padding(8.dp))
        }
        Column(Modifier.padding(top = 12.dp).clearAndSetSemantics {}) {
            Text(title, style = Type.LabelStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, style = Type.Label, color = Palette.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Marks a channel that is listed but cannot be played. */
@Composable
fun UnavailableNotice(modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Offline, null, size = 15.dp, tint = Palette.Coral)
        Text(stringResource(R.string.not_supported), style = Type.Label, color = Palette.Coral, maxLines = 1)
    }
}

@Composable
fun facetName(facet: Facet): String = stringResource(
    when (facet) {
        Facet.COLLECTION -> R.string.collections
        Facet.CATEGORY -> R.string.categories
        Facet.COUNTRY -> R.string.countries
    },
)

/** The facets worth offering; categories are always one of them. */
fun Library.usableFacets(): List<Facet> = Facet.entries.filter { it == Facet.CATEGORY || groups(it).isNotEmpty() }

@Composable
private fun FavoriteMark(modifier: Modifier) {
    Box(modifier.padding(6.dp).background(Palette.Ink.copy(alpha = 0.7f), Shapes.Pill).padding(5.dp)) {
        Icon(Icons.HeartFilled, stringResource(R.string.favorites), size = 14.dp, tint = Palette.Sand)
    }
}

/** A centred message for screens with nothing to show, with an optional way forward. */
@Composable
fun BoxScope.EmptyState(title: String, text: String, icon: ImageVector, action: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.align(Alignment.Center).widthIn(max = 460.dp),
        verticalArrangement = Arrangement.spacedBy(Space.M),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(84.dp).background(Palette.Raised, Shapes.Pill), contentAlignment = Alignment.Center) {
            Icon(icon, null, size = 40.dp, tint = Palette.Seafoam)
        }
        Text(title, style = Type.Headline, textAlign = TextAlign.Center)
        Text(text, color = Palette.TextMuted, textAlign = TextAlign.Center)
        if (action != null) Box(Modifier.padding(top = Space.S)) { action() }
    }
}

/**
 * Text field that opens for editing on OK, so moving past it with the D-pad neither opens the keyboard nor
 * traps focus.
 */
@Composable
fun TvTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    leadingIcon: ImageVector? = null,
) {
    var editing by remember { mutableStateOf(false) }
    val field = remember { FocusRequester() }
    val container = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(editing) { if (editing) field.requestFocus() }

    FocusSurface(
        onClick = { editing = true },
        modifier = modifier.focusRequester(container).semantics { contentDescription = label },
        active = editing,
        focusedScale = 1.01f,
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) Icon(leadingIcon, null, size = 20.dp, tint = Palette.TextMuted)
            Box(Modifier.weight(1f)) {
                if (state.text.isEmpty()) Text(label, color = Palette.TextMuted, maxLines = 1)
                BasicTextField(
                    state = state,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(field)
                        .focusProperties { canFocus = editing }
                        .onFocusChanged { if (!it.isFocused) editing = false }
                        .onPreviewKeyEvent { event ->
                            val direction = when (event.key) {
                                Key.DirectionUp -> FocusDirection.Up
                                Key.DirectionDown -> FocusDirection.Down
                                else -> return@onPreviewKeyEvent false
                            }
                            if (event.type == KeyEventType.KeyDown) focusManager.moveFocus(direction)
                            true
                        },
                    textStyle = Type.Body.copy(color = LocalContentColor.current),
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = keyboardType,
                        imeAction = ImeAction.Done,
                    ),
                    onKeyboardAction = {
                        keyboard?.hide()
                        container.requestFocus()
                    },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    cursorBrush = SolidColor(Palette.Sand),
                )
            }
        }
    }
}

fun formatCount(count: Int): String = String.format(Locale.getDefault(), "%,d", count)

/** Room for the largest channel number of a list, so that its columns line up without wasting space. */
fun numberColumnWidth(channels: List<Channel>): Dp = 9.dp * "${channels.lastOrNull()?.number ?: 0}".length + 4.dp

/** Screen title on the left and the clock on the right. */
@Composable
fun ScreenHeader(title: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = Type.Headline, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Clock()
    }
}

/** Placeholder shapes in the layout that is about to load. */
@Composable
fun SkeletonRows(modifier: Modifier = Modifier) {
    val label = stringResource(R.string.loading)
    val pulse = rememberInfiniteTransition(label = "skeleton")
        .animateFloat(0.45f, 0.9f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "alpha")
    Column(
        modifier.graphicsLayer { alpha = pulse.value }.semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        repeat(2) {
            Box(Modifier.size(140.dp, 18.dp).background(Palette.Raised, Shapes.Small))
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                repeat(5) { Box(Modifier.size(WideWidth, 92.dp).background(Palette.Raised, Shapes.Medium)) }
            }
        }
    }
}
