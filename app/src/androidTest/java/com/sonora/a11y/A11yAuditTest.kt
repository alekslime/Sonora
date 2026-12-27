package com.sonora.a11y

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sonora.data.MockLibrary
import com.sonora.home.HomeScreen
import com.sonora.home.YearScreen
import com.sonora.nowplaying.ArtistCount
import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.RecapSong
import com.sonora.nowplaying.SleepSheet
import com.sonora.nowplaying.SpeedSheet
import com.sonora.nowplaying.YearRecap
import com.sonora.theme.SonoraTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * What TalkBack users need from every screen: anything that can be tapped
 * says what it is. Each screen is checked at normal size and at the
 * largest font setting (2x), where nothing tappable may be pushed off.
 */
@RunWith(AndroidJUnit4::class)
class A11yAuditTest {
    @get:Rule val rule = createComposeRule()

    private val albums = MockLibrary.albums
    private val recap = YearRecap(
        year = 2026, plays = 120, ms = 30L * 3_600_000L, daysListened = 40,
        topArtists = listOf(ArtistCount(albums[0].artist, 50), ArtistCount(albums[1].artist, 20)),
        topSongs = listOf(RecapSong(LikedEntry(albums[0], 0), 12)),
        topAlbum = albums[0] to 30, busiestDay = LocalDate.of(2026, 5, 1) to 9, longestStreak = 6, soFar = true,
    )

    private val screens: List<Pair<String, @Composable () -> Unit>> = listOf(
        "home" to {
            HomeScreen(
                albums = albums, session = null, snapshot = null, demo = true, onExitDemo = {},
                onResumeSnapshot = { _, _, _, _ -> }, onPlayQueue = { _, _, _ -> }, onOpenLiked = {}, onOpenLibrary = {},
            )
        },
        "year" to { YearScreen(recap = recap, onClose = {}, onShare = {}) },
        "speed" to { SpeedSheet() },
        "sleep" to { SleepSheet(onDone = {}) },
    )

    private fun labelOf(node: SemanticsNode): String {
        val c = node.config
        val words = c.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            c.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            listOfNotNull(c.getOrNull(SemanticsProperties.EditableText)?.text)
        return words.joinToString(" ").trim()
    }

    @Test fun everyTapTargetIsNamed() {
        // One composition (the rule allows one setContent); state picks the
        // screen and the font scale.
        var current by mutableStateOf(0)
        var scale by mutableStateOf(1f)
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, scale)) {
                SonoraTheme { key(current, scale) { screens[current].second() } }
            }
        }
        val problems = mutableListOf<String>()
        for (fontScale in listOf(1f, 2f)) {
            for (index in screens.indices) {
                rule.runOnIdle { current = index; scale = fontScale }
                rule.waitForIdle()
                val name = screens[index].first
                val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
                val clickable = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))
                    .fetchSemanticsNodes()
                for (node in clickable) {
                    val label = labelOf(node)
                    if (label.isEmpty()) problems += "$name @${fontScale}x: unnamed tap target at ${node.boundsInRoot}"
                    val b = node.boundsInRoot
                    if (b.width > 0f && (b.right > root.right + 1f || b.left < root.left - 1f)) {
                        problems += "$name @${fontScale}x: '$label' runs off the side"
                    }
                }
            }
        }
        problems.forEach { println("A11Y $it") }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
