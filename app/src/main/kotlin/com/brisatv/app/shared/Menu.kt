package com.brisatv.app.shared

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import com.brisatv.app.R
import com.brisatv.app.live.LiveGroups
import com.brisatv.app.shared.design.FocusMemory
import com.brisatv.app.shared.design.FocusMemoryScope
import com.brisatv.app.shared.design.FocusSurface
import com.brisatv.app.shared.design.Icon
import com.brisatv.app.shared.design.Icons
import com.brisatv.app.shared.design.Motion
import com.brisatv.app.shared.design.Palette
import com.brisatv.app.shared.design.Shapes
import com.brisatv.app.shared.design.Space
import com.brisatv.app.shared.design.Type

/** Left edge of the content on screens where the menu is collapsed. */
val ContentStart = 112.dp
private val MenuStart = 40.dp
private val CollapsedWidth = 44.dp
val MenuWidth = 182.dp

/**
 * A screen with the menu. The menu is the same everywhere: always open on Home, where it is the way in, and
 * folded into icons on the other screens until it takes focus, so that they get the room.
 *
 * Once [ready], focus goes to the item last used in the screen, or to [defaultFocus].
 */
@Composable
fun MenuScreen(
    selected: Destination?,
    memory: FocusMemory,
    defaultFocus: String?,
    ready: Boolean,
    alwaysOpen: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val menu = remember { FocusRequester() }
    var menuFocused by remember { mutableStateOf(false) }
    // Android gives focus to the first focusable it finds, which is not a choice the viewer made.
    val used = remember { booleanArrayOf(false) }
    LaunchedEffect(ready) { if (ready && !(used[0] && menuFocused)) memory.restore() }

    Box(
        Modifier.fillMaxSize().onPreviewKeyEvent {
            used[0] = true
            false
        },
    ) {
        FocusMemoryScope(
            memory = memory,
            defaultKey = defaultFocus,
            modifier = Modifier.fillMaxSize(),
            onNothingToFocus = { menu.requestFocus() },
            content = content,
        )
        Menu(
            selected = selected,
            open = alwaysOpen || menuFocused,
            scrim = !alwaysOpen,
            modifier = Modifier
                .focusRequester(menu)
                .onFocusChanged { menuFocused = it.hasFocus }
                .onPreviewKeyEvent { event ->
                    val leave = event.key == Key.DirectionRight && !alwaysOpen
                    if (leave && event.type == KeyEventType.KeyDown) memory.restore()
                    leave
                },
        )
    }
}

/** Without an [icon] the item shows its initial, which tells pinned categories apart when the menu is folded. */
private class MenuItem(val destination: Destination, val label: String, val icon: ImageVector?)

@Composable
private fun menuItems(): List<MenuItem> {
    val menu = LocalMenu.current
    return buildList {
        add(MenuItem(Destination.Live(), stringResource(R.string.live_tv), Icons.Live))
        add(MenuItem(Destination.Featured, stringResource(R.string.featured), Icons.Featured))
        if (menu.hasMovies) add(MenuItem(Destination.Movies, stringResource(R.string.movies), Icons.Movies))
        if (menu.hasSeries) add(MenuItem(Destination.Series, stringResource(R.string.series), Icons.Series))
        menu.pinned.forEach { add(MenuItem(Destination.Live(LiveGroups.of(it.key)), it.name.orEmpty(), null)) }
        add(MenuItem(Destination.Explore, stringResource(R.string.explore), Icons.Explore))
    }
}

@Composable
private fun Menu(selected: Destination?, open: Boolean, scrim: Boolean, modifier: Modifier = Modifier) {
    val actions = LocalActions.current
    val width by animateDpAsState(if (open) MenuWidth else CollapsedWidth, tween(Motion.FOCUS_MILLIS), label = "menu")
    val scrimAlpha by animateFloatAsState(if (open && scrim) 1f else 0f, tween(Motion.FOCUS_MILLIS), label = "scrim")
    val items = menuItems()
    val entry = remember { FocusRequester() }
    val selectedIndex = items.indexOfFirst { it.destination == selected }

    Box(
        Modifier
            .fillMaxHeight()
            .width(420.dp)
            .drawBehind {
                if (scrimAlpha > 0f) {
                    drawRect(
                        Brush.horizontalGradient(0.55f to Palette.Ink, 1f to Color.Transparent),
                        alpha = scrimAlpha,
                    )
                }
            },
    ) {
        Column(
            modifier = modifier
                .padding(start = MenuStart, top = Space.ScreenV)
                .width(width)
                .focusProperties { onEnter = { if (selectedIndex >= 0) entry.requestFocus() } }
                .focusGroup(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Brand(open, isHome = selected == Destination.Home) { actions.navigate(Destination.Home) }
            items.forEachIndexed { index, item ->
                MenuRow(
                    item = item,
                    open = open,
                    isSelected = index == selectedIndex,
                    onClick = { actions.navigate(item.destination) },
                    modifier = if (index == selectedIndex) Modifier.focusRequester(entry) else Modifier,
                )
            }
        }
    }
}

/** The logo doubles as the way back to Home. */
@Composable
private fun Brand(open: Boolean, isHome: Boolean, onClick: () -> Unit) {
    val label = stringResource(R.string.home)
    val content = @Composable {
        Row(
            Modifier.height(44.dp).padding(start = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Logo, null, tint = Palette.Seafoam)
            if (open) Text(stringResource(R.string.app_name), style = Type.Title, maxLines = 1, softWrap = false)
        }
    }
    Box(Modifier.padding(bottom = Space.L)) {
        if (isHome) {
            content()
        } else {
            FocusSurface(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
                color = Color.Transparent,
                focusedScale = 1f,
            ) { content() }
        }
    }
}

@Composable
private fun MenuRow(
    item: MenuItem,
    open: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(40.dp).semantics {
            contentDescription = item.label
            this.selected = isSelected
        },
        color = if (isSelected) Palette.Raised else Color.Transparent,
        focusedColor = Palette.Sand,
        contentColor = if (isSelected) Palette.Sand else Palette.Text,
        focusedContentColor = Palette.OnSand,
        focusedScale = 1f,
        shape = Shapes.Medium,
        contentAlignment = Alignment.CenterStart,
    ) {
        if (item.icon != null) {
            Icon(item.icon, null, Modifier.padding(start = 10.dp))
        } else {
            Box(
                Modifier.padding(start = 10.dp).size(24.dp).border(1.9.dp, LocalContentColor.current, Shapes.Small),
                contentAlignment = Alignment.Center,
            ) { Text(item.label.take(1).uppercase(), style = Type.LabelStrong) }
        }
        if (open) {
            Text(
                item.label,
                modifier = Modifier.offset(x = 44.dp).padding(end = 52.dp),
                style = Type.BodyStrong,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
