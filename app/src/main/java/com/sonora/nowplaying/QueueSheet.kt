package com.sonora.nowplaying

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.components.rememberTapTick
import com.sonora.data.Album
import com.sonora.data.Track
import com.sonora.data.toMinSec
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography

/**
 * Queue sheet: the playing list in order, the current track marked
 * and scrolled into view. Tap any row to jump to it.
 *
 * The earlier version offered drag-to-reorder and swipe-to-remove, but
 * both only shuffled a local copy: playback never changed, row indices
 * drifted so taps played the wrong song, and the drag detector on the
 * whole list blocked scrolling. An honest list beats a broken editor.
 */
@Composable
fun QueueSheet(
    album: Album,
    currentIndex: Int,
    onPlayTrack: (Int) -> Unit,
    modifier: Modifier = Modifier,
    shuffle: Boolean = false,
    /** Canonical artist per index; virtual queues resolve the library. */
    artistFor: (Int) -> String = { album.tracks[it].artist ?: album.artist },
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (currentIndex - 1).coerceAtLeast(0))
    LaunchedEffect(currentIndex) {
        listState.animateScrollToItem((currentIndex - 1).coerceAtLeast(0))
    }
    Column(modifier.fillMaxWidth()) {
        Text(
            "Queue",
            style = type.headline,
            color = colors.ivory,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            buildString {
                append(album.title)
                append(" · ")
                append(if (album.tracks.size == 1) "1 song" else "${album.tracks.size} songs")
                if (shuffle) append(" · shuffling")
            },
            style = type.caption,
            color = colors.ivoryDim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp),
        ) {
            itemsIndexed(album.tracks, key = { index, _ -> index }) { index, track ->
                QueueRow(
                    track = track,
                    artist = remember(index) { artistFor(index) },
                    position = index + 1,
                    current = index == currentIndex,
                    onClick = { tick(); onPlayTrack(index) },
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun QueueRow(
    track: Track,
    artist: String,
    position: Int,
    current: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClickLabel = "Play ${track.title}", onClick = onClick)
            .then(if (current) Modifier.semantics { stateDescription = "Now playing" } else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(36.dp)) {
            if (current) {
                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = colors.accent)
            } else {
                Text(
                    position.toString(),
                    style = type.caption.copy(fontFeatureSettings = "tnum"),
                    color = colors.ivoryFaint,
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = type.body.copy(fontWeight = FontWeight.SemiBold),
                color = if (current) colors.accent else colors.ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                artist,
                style = type.caption,
                color = colors.ivoryDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            track.durationMs.toMinSec(),
            style = type.caption.copy(fontFeatureSettings = "tnum"),
            color = colors.ivoryFaint,
        )
    }
}
