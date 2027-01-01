package com.sonora

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.sonora.theme.SonoraMotion

internal sealed interface Destination {
    data object Home : Destination
    data object Browse : Destination
    data object Liked : Destination
    data class Detail(val albumId: String) : Destination
    data class ArtistPage(val name: String) : Destination
    data class PlaylistPage(val id: String) : Destination
    data object FavoriteParts : Destination
    data class SmartPage(val id: String) : Destination
    data class NowPlaying(val albumId: String, val startTrackIndex: Int) : Destination
}

private val DestinationSaver = Saver<Destination, String>(
    save = {
        when (it) {
            Destination.Home -> "home"
            Destination.Browse -> "browse"
            Destination.Liked -> "liked"
            is Destination.Detail -> "detail:${it.albumId}"
            is Destination.ArtistPage -> "artist:${it.name}"
            is Destination.PlaylistPage -> "playlist:${it.id}"
            Destination.FavoriteParts -> "parts"
            is Destination.SmartPage -> "smart:${it.id}"
            is Destination.NowPlaying -> "nowplaying:${it.albumId}:${it.startTrackIndex}"
        }
    },
    restore = { route ->
        when {
            route == "home" -> Destination.Home
            route == "browse" || route == "shelf" -> Destination.Browse
            route == "liked" -> Destination.Liked
            route == "parts" -> Destination.FavoriteParts
            route.startsWith("smart:") -> Destination.SmartPage(route.removePrefix("smart:"))
            route.startsWith("detail:") -> Destination.Detail(route.removePrefix("detail:"))
            route.startsWith("artist:") -> Destination.ArtistPage(route.removePrefix("artist:"))
            route.startsWith("playlist:") -> Destination.PlaylistPage(route.removePrefix("playlist:"))
            route.startsWith("nowplaying:") -> {
                val parts = route.removePrefix("nowplaying:").split(":")
                Destination.NowPlaying(parts[0], parts.getOrNull(1)?.toIntOrNull() ?: 0)
            }
            else -> Destination.Home
        }
    },
)

internal val Destination.isTab: Boolean
    get() = this == Destination.Home || this == Destination.Browse || this == Destination.Liked

/** Saver scope for turning a destination into its route key outside rememberSaveable. */
private object SaverScopeStub : androidx.compose.runtime.saveable.SaverScope {
    override fun canBeSaved(value: Any): Boolean = true
}

/** Stable string key for a destination (its saved route). */
internal fun routeOf(d: Destination): String = with(DestinationSaver) { SaverScopeStub.save(d) }!!

/** Left-to-right order of the root tabs, for directional tab slides. */
private val Destination.tabOrder: Int
    get() = when (this) {
        Destination.Home -> 0
        Destination.Browse -> 1
        Destination.Liked -> 2
        else -> -1
    }

/**
 * Directional, spring-driven transitions. Pushes glide in from the right
 * while the page beneath recedes; pops reverse it with the leaving page on
 * top. Tabs slide a little toward the tab you picked. Now Playing rises
 * from below. Slides run on [SonoraMotion.pageSpring], so a transition
 * interrupted mid-flight (a quick back after a push) continues from where
 * it is rather than jumping. [predictive] means the leaving page already
 * shrank under the back gesture: it just lets go, and the page behind
 * comes forward.
 */
internal fun navTransition(
    from: Destination,
    to: Destination,
    forward: Boolean,
    predictive: Boolean,
): ContentTransform {
    val page = SonoraMotion.pageSpring()
    val fadeInPage = fadeIn(tween(SonoraMotion.PUSH_MILLIS, delayMillis = 30))
    val fadeOutPage = fadeOut(tween(SonoraMotion.PUSH_MILLIS))
    val recede = scaleOut(tween(SonoraMotion.PUSH_MILLIS + 60), targetScale = 0.96f)
    val comeForward = scaleIn(SonoraMotion.pageSpringOf(), initialScale = 0.96f)
    return when {
        predictive -> ContentTransform(
            targetContentEnter = fadeIn(tween(SonoraMotion.PUSH_MILLIS)) + comeForward,
            initialContentExit = fadeOut(tween(SonoraMotion.TAB_MILLIS + 40)),
            targetContentZIndex = -1f,
        )
        to is Destination.NowPlaying -> ContentTransform(
            targetContentEnter = slideInVertically(page) { it / 6 } + fadeInPage,
            initialContentExit = fadeOutPage + recede,
        )
        from is Destination.NowPlaying -> ContentTransform(
            targetContentEnter = fadeIn(tween(SonoraMotion.PUSH_MILLIS)) + comeForward,
            initialContentExit = slideOutVertically(page) { it / 6 } + fadeOutPage,
            targetContentZIndex = -1f,
        )
        from.isTab && to.isTab -> {
            val dir = if (to.tabOrder >= from.tabOrder) 1 else -1
            ContentTransform(
                targetContentEnter = slideInHorizontally(page) { dir * it / 14 } +
                    fadeIn(tween(SonoraMotion.TAB_MILLIS + 40, delayMillis = 20)),
                initialContentExit = slideOutHorizontally(page) { -dir * it / 20 } +
                    fadeOut(tween(SonoraMotion.TAB_MILLIS)),
            )
        }
        forward -> ContentTransform(
            targetContentEnter = slideInHorizontally(page) { it / 5 } + fadeInPage,
            initialContentExit = slideOutHorizontally(page) { -it / 10 } + fadeOutPage + recede,
        )
        else -> ContentTransform(
            targetContentEnter = slideInHorizontally(page) { -it / 10 } + fadeInPage + comeForward,
            initialContentExit = slideOutHorizontally(page) { it / 5 } + fadeOutPage,
            targetContentZIndex = -1f,
        )
    }
}

internal val StackSaver = Saver<List<Destination>, ArrayList<String>>(
    save = { stack -> ArrayList(stack.map { with(DestinationSaver) { save(it)!! } }) },
    restore = { routes -> routes.map { DestinationSaver.restore(it)!! } },
)

/**
 * Fades the content to transparent over the top [height]: an alpha mask,
 * not a colour, so whatever sits behind (the backdrop) shows through.
 */
internal fun Modifier.topFade(height: androidx.compose.ui.unit.Dp): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val h = height.toPx().coerceAtMost(size.height)
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent,
                1f to Color.Black,
                startY = 0f,
                endY = h,
            ),
            size = androidx.compose.ui.geometry.Size(size.width, h),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }
