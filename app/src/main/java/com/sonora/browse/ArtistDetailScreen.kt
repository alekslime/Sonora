package com.sonora.browse

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.components.CoverArt
import com.sonora.components.GlassCard
import com.sonora.components.GlassScene
import com.sonora.components.HeaderIconButton
import com.sonora.components.PageInset
import com.sonora.components.PillButton
import com.sonora.components.SectionTitle
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.ArtistEntry
import com.sonora.data.LibraryLists
import com.sonora.data.rememberAlbumAccent
import com.sonora.data.rememberAlbumArtwork
import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.NowPlayingState
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography

/**
 * Artist page: round portrait (their first cover), counts, Play /
 * Shuffle, their albums as a shelf when there is more than one, then
 * every song in album order.
 */
@Composable
fun ArtistDetailScreen(
    entry: ArtistEntry,
    onBack: () -> Unit,
    onPlayAll: (songs: List<LikedEntry>) -> Unit,
    onShuffle: (songs: List<LikedEntry>) -> Unit,
    onPlaySong: (entry: LikedEntry, context: List<LikedEntry>) -> Unit,
    modifier: Modifier = Modifier,
    session: NowPlayingState? = null,
    onOpenAlbum: ((Album) -> Unit)? = null,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val songs = remember(entry) { LibraryLists.artistSongs(entry) }
    val sessionKey = session?.let { LikedStore.keyFor(it.album, it.trackIndex) }
    val first = entry.albums.first()
    val art = rememberAlbumArtwork(first, ArtSize.CARD)
    val accent = rememberAlbumAccent(first)
    BackHandler(onBack = onBack)
    GlassScene(album = first, accent = accent, modifier = modifier) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "bar") {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    HeaderIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
                }
            }
            item(key = "hero") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageInset),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CoverArt(
                        art = art,
                        fallbackLetter = "",
                        modifier = Modifier
                            .size(168.dp)
                            .shadow(16.dp, CircleShape)
                            .clip(CircleShape),
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        entry.name,
                        style = type.display,
                        color = colors.ivory,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        (if (entry.songCount == 1) "1 song" else "${entry.songCount} songs") + " · " +
                            if (entry.albums.size == 1) "1 album" else "${entry.albums.size} albums",
                        style = type.caption,
                        color = colors.ivoryDim,
                    )
                }
            }
            item(key = "actions") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PageInset, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PillButton("Play", { onPlayAll(songs) }, Modifier.weight(1f), icon = Icons.Filled.PlayArrow)
                    PillButton("Shuffle", { onShuffle(songs) }, Modifier.weight(1f), icon = Icons.Filled.Shuffle, primary = false)
                }
            }
            if (entry.albums.size > 1 && onOpenAlbum != null) {
                item(key = "albums") {
                    SectionTitle("Albums")
                    Spacer(Modifier.height(8.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = PageInset),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(entry.albums, key = { it.id }) { album ->
                            AlbumTile(album, onOpen = { onOpenAlbum(album) }, modifier = Modifier.width(136.dp))
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    SectionTitle("Songs")
                    Spacer(Modifier.height(4.dp))
                }
            }
            item(key = "songs") {
                GlassCard(Modifier.padding(horizontal = PageInset)) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        songs.forEach { song ->
                            val key = remember(song) { LikedStore.keyFor(song.album, song.trackIndex) }
                            SongRow(
                                entry = song,
                                onPlay = { onPlaySong(song, songs) },
                                liked = LikedStore.isLiked(key),
                                onSwipeLike = { LikedStore.toggle(key) },
                                nowPlaying = key == sessionKey,
                                subtitle = song.album.title,
                            )
                        }
                    }
                }
            }
        }
    }
}
