package com.brisatv.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.SuccessResult
import com.brisatv.app.player.PlaybackStatus
import org.junit.Test
import org.robolectric.annotation.Config

@OptIn(DelicateCoilApi::class)
class ScreenshotTest : AppTest() {
    @Test
    fun home() {
        launch()
        shoot("home")
    }

    @Test
    fun homeMenu() {
        launch()
        press(Key.DirectionLeft, Key.DirectionLeft)
        shoot("home_menu")
    }

    @Test
    fun homePreviewError() {
        engine.status = PlaybackStatus.UNREACHABLE
        launch()
        press(Key.DirectionLeft)
        shoot("home_preview_error")
    }

    @Test
    fun homeEmpty() {
        launch(FakeStore(emptyList()))
        shoot("home_empty")
    }

    @Test
    fun homeLoading() {
        launch(playlists = NEVER_LOADS)
        shoot("home_loading")
    }

    @Test
    @Config(qualifiers = "es-w960dp-h540dp-land-television-xhdpi")
    fun liveInSpanish() {
        launch()
        press(Key.DirectionLeft, Key.DirectionLeft)
        moveTo("TV en vivo", Key.DirectionUp)
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        assertFocused("Agregar a Favoritos")
        rule.mainClock.advanceTimeBy(500)
        shoot("live_es")
        press(Key.DirectionCenter)
        assertFocused("Quitar de Favoritos")
    }

    @Test
    @Config(qualifiers = "es-w960dp-h540dp-land-television-xhdpi")
    fun homeSpanish() {
        launch()
        shoot("home_es")
    }

    @Test
    fun homeWithLogos() {
        SingletonImageLoader.setUnsafe { context ->
            ImageLoader.Builder(context).components {
                add(
                    Interceptor { chain ->
                        val name = chain.request.data.toString().substringAfterLast('/')
                        SuccessResult(logo(name).asImage(), chain.request, DataSource.MEMORY)
                    },
                )
            }.build()
        }
        val playlist = Regex("tvg-id=\"([^\"]+)\"").replace(SampleData.playlist) {
            val name = it.groupValues[1]
            if (name.length % 3 == 0) it.value else "${it.value} tvg-logo=\"https://logos.example/${name.replace(' ', '_')}\""
        }
        launch(playlists = mapOf("main" to playlist))
        shoot("home_logos")
        SingletonImageLoader.reset()
    }

    private fun logo(name: String): Bitmap {
        val bitmap = Bitmap.createBitmap(300, 140, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE4572E.toInt() }
        val canvas = Canvas(bitmap)
        canvas.drawCircle(70f, 70f, 60f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        paint.textSize = 84f
        canvas.drawText(name.take(4).uppercase(), 100f, 100f, paint)
        return bitmap
    }

    @Test
    fun brand() {
        rule.setContent {
            Row(Modifier.background(Color.DarkGray).padding(40.dp), Arrangement.spacedBy(40.dp)) {
                Image(painterResource(R.drawable.banner), null)
                Image(painterResource(R.drawable.ic_launcher), null)
            }
        }
        shoot("brand")
    }

    private fun open(entry: String) {
        launch()
        press(Key.DirectionLeft, Key.DirectionLeft)
        moveTo("Live TV", Key.DirectionUp)
        moveTo(entry, Key.DirectionDown)
        press(Key.DirectionCenter)
    }

    @Test
    fun featured() {
        open("Featured")
        shoot("featured")
        press(Key.DirectionDown, Key.DirectionRight)
        rule.mainClock.advanceTimeBy(1_000)
        shoot("featured_row")
        press(Key.DirectionDown, Key.DirectionDown, Key.DirectionDown)
        rule.mainClock.advanceTimeBy(1_000)
        shoot("featured_posters")
    }

    @Test
    fun live() {
        open("Live TV")
        press(Key.DirectionDown, Key.DirectionDown)
        shoot("live")
        press(Key.DirectionLeft)
        shoot("live_categories")
        press(Key.DirectionLeft)
        shoot("live_menu_open")
    }

    @Test
    fun movies() {
        open("Movies")
        press(Key.DirectionRight)
        shoot("movies")
    }

    @Test
    fun series() {
        open("Series")
        shoot("series")
        press(Key.DirectionCenter)
        press(Key.DirectionDown)
        shoot("series_detail")
    }

    @Test
    fun explore() {
        open("Explore")
        shoot("explore")
        press(Key.DirectionCenter)
        rule.onNode(hasSetTextAction()).performTextInput("har")
        waitFor(hasContentDescription("Harbour Lane"))
        shoot("explore_results")
    }

    @Test
    fun guide() {
        launch()
        press(Key.DirectionLeft, Key.DirectionUp)
        moveTo("Guide", Key.DirectionRight)
        press(Key.DirectionCenter)
        press(Key.DirectionDown, Key.DirectionDown, Key.DirectionRight)
        shoot("guide")
    }

    @Test
    fun sources() {
        launch()
        press(Key.DirectionLeft, Key.DirectionUp)
        moveTo("Sources", Key.DirectionRight)
        press(Key.DirectionCenter)
        shoot("sources")
    }

    @Test
    fun player() {
        launch()
        press(Key.DirectionCenter)
        shoot("player_live")
        press(Key.DirectionLeft)
        shoot("player_quick_list")
        back()
        press(Key.One, Key.Two)
        shoot("player_number")
    }

    @Test
    fun playerMovie() {
        engine.durationMillis = 5_530_000
        engine.positionMillis = 2_100_000
        open("Movies")
        moveTo("Salt and Paper", Key.DirectionRight)
        press(Key.DirectionCenter)
        waitFor(hasText("Salt and Paper"))
        engine.pause()
        shoot("player_movie")
    }
}
