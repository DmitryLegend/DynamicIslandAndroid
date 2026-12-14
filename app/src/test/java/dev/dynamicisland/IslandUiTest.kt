package dev.dynamicisland

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Renders the real island composition on the JVM. This is the "does it run" check
 * that GitHub Actions can do without a phone or emulator.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class IslandUiTest {
    @get:Rule
    val compose = createComposeRule()

    private class FakeHost : IslandHost {
        var last = ""
        override fun tap() { last = "tap" }
        override fun expand() { last = "expand" }
        override fun collapse() { last = "collapse" }
        override fun playPause() { last = "playPause" }
        override fun next() { last = "next" }
        override fun previous() { last = "previous" }
        override fun seek(fraction: Float) { last = "seek" }
        override fun seekTo(timeMs: Long) { last = "seekTo" }
        override fun switchSource() { last = "switchSource" }
        override fun openPage(page: IslandPage) { last = "openPage" }
        override fun back() { last = "back" }
        override fun startTimer(minutes: Int) { last = "startTimer" }
        override fun toggleTimer() { last = "toggleTimer" }
        override fun stopTimer() { last = "stopTimer" }
        override fun silenceTimer() { last = "silenceTimer" }
        override fun toggleSetting(setting: Setting) { last = "toggleSetting" }
        override fun checkUpdate() { last = "checkUpdate" }
        override fun installUpdate() { last = "installUpdate" }
        override fun openShelfItem(item: ShelfItem) { last = "openShelfItem" }
        override fun shareShelfItem(item: ShelfItem) { last = "shareShelfItem" }
        override fun removeShelfItem(item: ShelfItem) { last = "removeShelfItem" }
        override fun scanQr() { last = "scanQr" }
    }

    @Before
    fun reset() {
        IslandState.settings = SettingsSnapshot(clock = false, bass = false, edge = false)
        IslandState.track = null
        IslandState.timer = null
        IslandState.notice = null
        IslandState.volume = null
        IslandState.page = IslandPage.Compact
    }

    @Test
    fun idlePillRendersAndTapReachesHost() {
        val host = FakeHost()
        compose.setContent { IslandRoot(host) }

        compose.onNodeWithText("Dynamic Island").assertIsDisplayed()
        compose.onNodeWithTag("header").performClick()
        compose.waitForIdle()
        assertEquals("tap", host.last)
    }

    @Test
    fun playerShowsTheTrack() {
        IslandState.track = Track("", "Test song", "Artist", null, false, 0, 180_000, 0)
        IslandState.page = IslandPage.Player
        compose.setContent { IslandRoot(FakeHost()) }

        compose.onAllNodesWithText("Test song").onFirst().assertIsDisplayed()
        compose.onNodeWithText("Artist").assertIsDisplayed()
        compose.onNodeWithText("0:00").assertIsDisplayed()
        compose.onNodeWithText("3:00").assertIsDisplayed()
    }

    @Test
    fun settingsPageShowsSwitches() {
        IslandState.page = IslandPage.Settings
        compose.setContent { IslandRoot(FakeHost()) }

        compose.onNodeWithText("Настройки").assertIsDisplayed()
        compose.onNodeWithText("Текст песен").assertIsDisplayed()
        compose.onNodeWithText("Кот Бас").assertIsDisplayed()
    }
}
