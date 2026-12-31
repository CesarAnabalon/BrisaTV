package com.brisatv.app.shared

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.brisatv.app.shared.design.Palette
import com.brisatv.app.shared.design.Shapes
import com.brisatv.app.shared.design.Space
import com.brisatv.app.shared.design.Type
import com.brisatv.core.domain.NowNext
import com.brisatv.core.domain.Programme
import com.brisatv.core.domain.nowNext
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/** Current time as state: read it while drawing or inside derived state so that a tick redraws only what changed. */
val LocalNow = staticCompositionLocalOf<State<Long>> { error("No clock provided") }

@Composable
fun rememberNow(clock: () -> Long): State<Long> = produceState(clock()) {
    while (true) {
        delay(5_000)
        value = clock()
    }
}

@Composable
fun rememberNowNext(programmes: List<Programme>?): NowNext {
    val now = LocalNow.current
    val nowNext by remember(programmes, now) { derivedStateOf { programmes.orEmpty().nowNext(now.value) } }
    return nowNext
}

@Composable
fun timeOfDay(): (Long) -> String {
    val context = LocalContext.current
    return remember(context) {
        val format = DateFormat.getTimeFormat(context);
        { millis -> format.format(Date(millis)) }
    }
}

@Composable
fun Clock(modifier: Modifier = Modifier) {
    val now = LocalNow.current
    val format = timeOfDay()
    val text by remember(now, format) { derivedStateOf { format(now.value) } }
    Text(text, modifier, style = Type.Title)
}

/** The clock for screens where artwork or video lies behind it; goes in the top right corner. */
@Composable
fun ClockPill(modifier: Modifier = Modifier) = Clock(
    modifier
        .padding(top = Space.ScreenV, end = Space.ScreenH)
        .background(Palette.Ink.copy(alpha = 0.6f), Shapes.Pill)
        .padding(horizontal = 14.dp, vertical = 6.dp),
)

/** `1:02:03` or `4:05`. */
fun formatDuration(millis: Long): String {
    val seconds = millis / 1000
    return if (seconds >= 3600) {
        String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
    } else {
        String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
    }
}
