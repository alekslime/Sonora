package com.sonora.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import com.sonora.theme.rememberMotionEnabled

/**
 * Shared-element plumbing for album covers. The app shell provides the
 * shared transition scope and the navigation AnimatedContent scope, so a
 * cover anywhere (a grid tile, a list thumb) can fly into the album
 * page's hero and back without threading scopes through every screen.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** The navigation transition's scope for the page being composed. */
val LocalNavScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Off while a predictive back commits: the page was already shrunk under
 * the thumb by a graphics layer the shared element can't see, so a cover
 * flight would jump. That pop just fades instead.
 */
val LocalSharedArtEnabled = compositionLocalOf { true }

/** Critically damped, a touch slower than a page: the cover lands, it doesn't snap. */
@OptIn(ExperimentalSharedTransitionApi::class)
private val CoverBounds = BoundsTransform { _, _ ->
    spring(dampingRatio = 0.92f, stiffness = 340f, visibilityThreshold = Rect.VisibilityThreshold)
}

/**
 * Marks this as [albumId]'s cover for the tile → album page flight.
 * [shape] is this side's clip, kept while the cover is in flight. Each
 * album should be tagged at most once per screen.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedAlbumArt(albumId: String, shape: Shape): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val nav = LocalNavScope.current ?: return this
    if (!LocalSharedArtEnabled.current || !rememberMotionEnabled()) return this
    return with(shared) {
        this@sharedAlbumArt.sharedElement(
            rememberSharedContentState(key = "album-art-$albumId"),
            animatedVisibilityScope = nav,
            boundsTransform = CoverBounds,
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}
