package com.sonora.browse

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.components.CoverArt
import com.sonora.components.GlassSheet
import com.sonora.components.SheetDivider
import com.sonora.components.SheetGroup
import com.sonora.components.SheetRow
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.artistOf
import com.sonora.data.rememberAlbumArtwork
import android.widget.Toast
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.ui.platform.LocalContext
import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.LocalNowPlaying
import com.sonora.nowplaying.queueTrack
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.PlusSheet
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.R

/**
 * The ⋯ menu behind every song row: the song on top, Play next and Add
 * to queue while something is playing, then Go to album
 * and Go to artist, any screen-specific actions in [extra], and the
 * save panel (like, playlists, new playlist). Pass null for a
 * navigation callback to hide that row, e.g. Go to album on the
 * album's own page.
 */
@Composable
fun SongMenuSheet(
    entry: LikedEntry,
    onDismiss: () -> Unit,
    onOpenAlbum: ((Album) -> Unit)?,
    onOpenArtist: ((String) -> Unit)?,
    extra: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val key = LikedStore.keyFor(entry.album, entry.trackIndex)
    val albumArtist = entry.album.artist
    GlassSheet(onDismiss = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            SongMenuHeader(entry)
            Spacer(Modifier.height(12.dp))
            // Queue actions join whatever is playing. Real files and demo
            // songs never mix: each plays through a different engine.
            val live = LocalNowPlaying.current
            if (live != null && live.album.isReal == entry.album.isReal) {
                val context = LocalContext.current
                SheetGroup {
                    SheetRow(
                        icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                        title = tr(R.string.play_next),
                        subtitle = tr(R.string.after_current_song),
                        onClick = {
                            live.playNext(queueTrack(entry.album, entry.trackIndex))
                            Toast.makeText(context, tr(R.string.playing_next), Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                    )
                    SheetDivider()
                    SheetRow(
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        title = tr(R.string.add_to_queue),
                        subtitle = if (live.upNext > 0) tr(R.string.after_n_queued, live.upNext) else tr(R.string.after_current_song),
                        onClick = {
                            live.addToQueue(queueTrack(entry.album, entry.trackIndex))
                            Toast.makeText(context, tr(R.string.added_to_queue), Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
            if (onOpenAlbum != null || onOpenArtist != null) {
                SheetGroup {
                    if (onOpenAlbum != null) {
                        SheetRow(
                            icon = Icons.Filled.Album,
                            title = tr(R.string.go_to_album),
                            subtitle = entry.album.title,
                            onClick = {
                                onDismiss()
                                onOpenAlbum(entry.album)
                            },
                        )
                    }
                    if (onOpenAlbum != null && onOpenArtist != null) SheetDivider()
                    if (onOpenArtist != null) {
                        // Artist pages group by album artist, so that is the
                        // page that always exists for this song.
                        SheetRow(
                            icon = Icons.Filled.Person,
                            title = tr(R.string.go_to_artist),
                            subtitle = albumArtist,
                            onClick = {
                                onDismiss()
                                onOpenArtist(albumArtist)
                            },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (extra != null) {
                extra()
                Spacer(Modifier.height(12.dp))
            }
            if (entry.album.isReal && entry.album.tracks[entry.trackIndex].uri != null) {
                var editing by rememberSaveable { mutableStateOf(false) }
                SheetGroup {
                    SheetRow(
                        icon = Icons.Filled.Edit,
                        title = tr(R.string.edit_details),
                        subtitle = tr(R.string.edit_details_hint),
                        onClick = { editing = true },
                    )
                }
                Spacer(Modifier.height(12.dp))
                if (editing) {
                    TagEditDialog(entry, onDismiss = { editing = false; onDismiss() })
                }
            }
            PlusSheet(
                trackKey = key,
                isLiked = LikedStore.isLiked(key),
                onToggleLike = { LikedStore.toggle(key) },
            )
        }
    }
}

@Composable
private fun SongMenuHeader(entry: LikedEntry) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val art = rememberAlbumArtwork(entry.album, ArtSize.THUMB)
    val track = entry.album.tracks[entry.trackIndex]
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(
            art = art,
            fallbackLetter = "",
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = type.title,
                color = colors.ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${artistOf(entry)} · ${entry.album.title}",
                style = type.caption.copy(fontWeight = FontWeight.Medium),
                color = colors.ivoryDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // How much this song has really been heard ([ListenTracker]).
            val key = com.sonora.nowplaying.LikedStore.keyFor(entry.album, entry.trackIndex)
            val plays = com.sonora.nowplaying.ListeningStats.trackPlays[key] ?: 0
            val heard = com.sonora.nowplaying.ListeningStats.trackMs[key] ?: 0L
            if (plays > 0 || heard > 0L) {
                Text(
                    listOfNotNull(
                        trCount(R.plurals.plays, plays).takeIf { plays > 0 },
                        com.sonora.nowplaying.ListeningStats.formatListen(heard).takeIf { heard > 0L },
                    ).joinToString(" · "),
                    style = type.caption,
                    color = colors.ivoryFaint,
                    maxLines = 1,
                )
            }
        }
    }
}
