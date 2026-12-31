package com.brisatv.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.brisatv.app.shared.design.BrisaTheme
import com.brisatv.core.port.ChannelSource
import com.github.takahirom.roborazzi.captureRoboImage
import java.util.TimeZone
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Runs the real app, with fake data and player, on a 1920 x 1080 television driven by a remote control. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi", application = android.app.Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class AppTest {
    @get:Rule
    val rule: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity> = createAndroidComposeRule()

    val engine = FakeEngine()
    lateinit var container: AppContainer

    @Before
    fun fixedTimeZone() = TimeZone.setDefault(TimeZone.getTimeZone("UTC"))

    fun launch(
        store: FakeStore = SampleData.store(),
        playlists: Map<String, String> = SampleData.playlists,
        channels: ChannelSource? = null,
    ) {
        container = if (channels == null) {
            testContainer(store, engine, playlists, SampleData.guide)
        } else {
            testContainer(store, engine, playlists, SampleData.guide, channels)
        }
        rule.setContent {
            val inputMode = LocalInputModeManager.current
            LaunchedEffect(Unit) { inputMode.requestInputMode(InputMode.Keyboard) }
            BrisaTheme { AppRoot(container) }
        }
        waitFor(isFocused())
    }

    fun waitFor(matcher: SemanticsMatcher) {
        rule.waitUntil(10_000) { rule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        rule.waitForIdle()
    }

    fun press(first: Key, second: Key? = null, third: Key? = null, fourth: Key? = null) =
        listOfNotNull(first, second, third, fourth).forEach { key ->
            rule.onRoot().performKeyInput { pressKey(key) }
            rule.waitForIdle()
        }

    fun hold(key: Key, millis: Long) {
        rule.onRoot().performKeyInput {
            keyDown(key)
            advanceEventTime(millis)
            keyUp(key)
        }
        rule.waitForIdle()
    }

    fun back() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    fun assertFocused(label: String) {
        rule.waitUntil("focus on $label, but it is on ${focusedLabel()}", 5_000) {
            rule.onAllNodes(hasContentDescription(label).and(isFocused())).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNode(hasContentDescription(label).and(isFocused())).assertIsFocused()
    }

    fun isFocusedOn(label: String): Boolean =
        rule.onAllNodes((hasContentDescription(label) or hasText(label)).and(isFocused())).fetchSemanticsNodes().isNotEmpty()

    fun focusedLabel(): String = rule.onAllNodes(isFocused()).fetchSemanticsNodes().joinToString { it.config.toString() }

    /** Presses [key] until [label] has focus, failing when it takes more than [limit] presses. */
    fun moveTo(label: String, key: Key, limit: Int = 12) {
        repeat(limit) {
            if (rule.onAllNodes(hasContentDescription(label).and(isFocused())).fetchSemanticsNodes().isNotEmpty()) return
            press(key)
        }
        assertFocused(label)
    }

    fun shoot(name: String) {
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screenshots/$name.png")
    }
}
