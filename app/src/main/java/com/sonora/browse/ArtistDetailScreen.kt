package com.sonora.browse

import com.sonora.detail.heroSize
import com.sonora.detail.ArtPageTopBar
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import com.sonora.detail.ArtSectionTitle
import com.sonora.detail.ArtTrackRow
import com.sonora.detail.ArtPageBackButton
import com.sonora.detail.ArtPageHero
import com.sonora.detail.ArtPageScene
import com.sonora.nowplaying.PlusSheet
import com.sonora.components.rememberTapTick
import com.sonora.components.GlassCircleButton
import com.sonora.components.GlassSheet
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.clickable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.lazy.itemsIndexed
import com.sonora.components.LocalChromeInset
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
import androidx.compose.ui.unit.sp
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
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.R

/**
 * Artist page in the glass music style: their cover edge to edge with
 * the name large on the fade and a play button beside it, then their
 * songs (cover, title, album · year, ⋯), an albums rail and the records
 * they are a guest on, all on the vivid blur of the same cover. Shuffle
 * floats at the top right.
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
    /** Other artists' albums with a song by or with this one. */
    appearsOn: List<Album> = emptyList(),
) {
    val type = LocalSonoraTypography.current
    val songs = remember(entry) { LibraryLists.artistSongs(entry) }
    val sessionKey = session?.let { LikedStore.keyFor(it.album, it.trackIndex) }
    val first = entry.albums.first()
    val art = rememberAlbumArtwork(first, ArtSize.HERO)
    val accent = rememberAlbumAccent(first)
    val tick = rememberTapTick()
    var menuFor by remember { mutableStateOf<String?>(null) }
    ArtPageScene(album = first, accent = accent, modifier = modifier) {
        val listState = rememberLazyListState()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = 24.dp + LocalChromeInset.current),
        ) {
            item(key = "hero") {
                ArtPageHero(
                    art = art,
                    description = tr(R.string.artwork_for, entry.name),
                    modifier = Modifier.heroSize(0.95f),
                    fadeFrom = 0.6f,
                    listState = listState,
                ) {
                    Row(
                        Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                trCount(R.plurals.songs, entry.songCount) + " · " +
                                    trCount(R.plurals.albums, entry.albums.size),
                                style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                                color = com.sonora.detail.PageInk.copy(alpha = 0.75f),
                            )
                            Text(
                                entry.name.uppercase(),
                                style = type.display.copy(letterSpacing = 0.5.sp),
                                color = com.sonora.detail.PageInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(
                            Modifier
                                .padding(bottom = 4.dp)
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(com.sonora.components.RecordColors.Label)
                                .clickable(role = Role.Button, onClickLabel = tr(R.string.play_x, entry.name)) {
                                    tick()
                                    onPlayAll(songs)
                                }
                                .semantics { contentDescription = tr(R.string.play_x, entry.name) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = com.sonora.components.RecordColors.Ink, modifier = Modifier.size(30.dp))
                        }
                    }
                }
            }
            item(key = "songs-title") {
                Spacer(Modifier.height(10.dp))
                ArtSectionTitle(tr(R.string.songs))
            }
            itemsIndexed(songs, key = { _, song -> LikedStore.keyFor(song.album, song.trackIndex) }) { index, song ->
                Box(Modifier.animateItem()) {
                    val key = LikedStore.keyFor(song.album, song.trackIndex)
                    val thumb = rememberAlbumArtwork(song.album, ArtSize.THUMB)
                    ArtTrackRow(
                        title = song.album.tracks[song.trackIndex].title,
                        subtitle = listOfNotNull(song.album.title, song.album.year.takeIf { it > 0 }?.toString()).joinToString(" · "),
                        nowPlaying = key == sessionKey,
                        onPlay = { onPlaySong(song, songs) },
                        onMore = { menuFor = key },
                        divider = index < songs.lastIndex,
                        leading = {
                            CoverArt(
                                art = thumb,
                                fallbackLetter = "",
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                        },
                    )
                }
            }
            if (onOpenAlbum != null) {
                item(key = "albums") { AlbumRail(tr(R.string.albums), entry.albums, onOpenAlbum) }
                if (appearsOn.isNotEmpty()) {
                    item(key = "appears-on") { AlbumRail(tr(R.string.appears_on), appearsOn, onOpenAlbum) }
                }
            }
        }
        ArtPageTopBar(listState, entry.name, accent)
        ArtPageBackButton(onBack)
        GlassCircleButton(
            onClick = { onShuffle(songs) },
            description = tr(R.string.shuffle_x, entry.name),
            size = 44.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = 16.dp, top = 8.dp),
        ) {
            Icon(Icons.Filled.Shuffle, contentDescription = null, tint = com.sonora.detail.PageInk, modifier = Modifier.size(22.dp))
        }
        menuFor?.let { key ->
            songs.firstOrNull { LikedStore.keyFor(it.album, it.trackIndex) == key }?.let { song ->
                SongMenuSheet(
                    entry = song,
                    onDismiss = { menuFor = null },
                    onOpenAlbum = onOpenAlbum,
                    // Already on this artist's page.
                    onOpenArtist = null,
                )
            }
        }
    }
}

/** A titled row of covers to swipe through. */
@Composable
private fun AlbumRail(title: String, albums: List<Album>, onOpenAlbum: (Album) -> Unit) {
    Spacer(Modifier.height(18.dp))
    ArtSectionTitle(title)
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(albums, key = { it.id }) { album ->
            AlbumTile(album, onOpen = { onOpenAlbum(album) }, modifier = Modifier.width(150.dp))
        }
    }
}
