package com.sonora.detail

import androidx.compose.foundation.lazy.rememberLazyListState
import com.sonora.browse.SongMenuSheet
import com.sonora.nowplaying.LikedEntry
import com.sonora.components.GlassSheet
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.lazy.itemsIndexed
import com.sonora.components.LocalChromeInset
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.components.CoverArt
import com.sonora.components.sharedAlbumArt
import com.sonora.components.GlassCard
import com.sonora.components.GlassScene
import com.sonora.components.PageInset
import com.sonora.components.PillButton
import com.sonora.components.rememberTapTick
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.Track
import com.sonora.data.rememberAlbumAccent
import com.sonora.data.rememberAlbumArtwork
import com.sonora.data.toMinSec
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.NowPlayingState
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.R

/**
 * Album page on its own cover: the art runs edge to edge from the top
 * and melts into its blur, the title block sits on the fade, then a
 * white Play pill between Shuffle and Like-album glass circles and the
 * plain numbered track list, each song with a ⋯ menu (like, playlists).
 */
@Composable
fun AlbumDetailScreen(
    album: Album,
    onBack: () -> Unit,
    onPlayAlbum: (shuffle: Boolean) -> Unit,
    onPlayTrack: (Int) -> Unit,
    modifier: Modifier = Modifier,
    session: NowPlayingState? = null,
    onOpenArtist: ((String) -> Unit)? = null,
    onResume: ((trackIndex: Int, positionMs: Long) -> Unit)? = null,
) {
    val sessionKey = session?.let { LikedStore.keyFor(it.album, it.trackIndex) }
    val accent = rememberAlbumAccent(album)
    val art = rememberAlbumArtwork(album, ArtSize.HERO)
    val type = LocalSonoraTypography.current
    var menuFor by rememberSaveable { mutableStateOf<Int?>(null) }
    val keys = remember(album) { album.tracks.indices.map { LikedStore.keyFor(album, it) } }
    val sides = remember(album) { Sides.of(album.tracks.map { it.disc }) }
    val allLiked = keys.isNotEmpty() && keys.all { LikedStore.isLiked(it) }
    val playingHere = session?.isPlaying == true && sessionKey != null && sessionKey in keys

    ArtPageScene(album = album, accent = accent, modifier = modifier) {
        val listState = rememberLazyListState()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = 24.dp + LocalChromeInset.current),
        ) {
            item(key = "hero") {
                // The sleeve hero: the cover with its record sliding out,
                // like the app icon, then the title in label type.
                val screen = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
                val coverSize = (screen * 0.56f).coerceAtMost(300.dp)
                val corner = coverSize * 0.035f
                Column(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 60.dp)
                        .heroOverlayScroll(listState),
                ) {
                    com.sonora.components.RecordSleeve(
                        art = art,
                        size = coverSize,
                        peek = 0.5f,
                        spinning = playingHere,
                        corner = corner,
                        shadow = true,
                        coverModifier = Modifier.sharedAlbumArt(album.id, RoundedCornerShape(corner)),
                        modifier = Modifier.padding(start = 24.dp),
                    )
                    Spacer(Modifier.height(22.dp))
                    Text(
                        album.title.uppercase(),
                        style = type.display.copy(fontSize = 32.sp, lineHeight = 36.sp, letterSpacing = 0.5.sp),
                        color = PageInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    val canOpenArtist = onOpenArtist != null && album.artist != com.sonora.data.Credits.VARIOUS
                    Text(
                        album.artist,
                        style = type.body.copy(fontSize = 18.sp, fontWeight = FontWeight.Medium),
                        color = PageInk.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(start = 16.dp, top = 2.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .then(
                                if (canOpenArtist) {
                                    Modifier.clickable(role = Role.Button, onClickLabel = tr(R.string.open_x, album.artist)) {
                                        onOpenArtist?.invoke(album.artist)
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                    Text(
                        listOfNotNull(
                            album.year.takeIf { it > 0 }?.toString(),
                            summaryLine(album),
                        ).joinToString(" · "),
                        style = type.caption,
                        color = PageInk.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            }
            val resume = com.sonora.nowplaying.AlbumResume.pointFor(album)
                ?.takeIf { onResume != null && sessionKey !in keys }
            if (resume != null) {
                item(key = "resume") {
                    ResumeChip(
                        text = tr(
                            R.string.resume_from,
                            resume.trackIndex + 1,
                            resume.positionMs.toMinSec(),
                        ),
                        onResume = { onResume?.invoke(resume.trackIndex, resume.positionMs) },
                        onForget = { com.sonora.nowplaying.AlbumResume.forget(album.id) },
                    )
                }
            }
            item(key = "actions") {
                ArtPageActions(
                    onPlay = { onPlayAlbum(false) },
                    leadingIcon = Icons.Filled.Shuffle,
                    leadingDescription = tr(R.string.shuffle_album),
                    onLeading = { onPlayAlbum(true) },
                    trailingIcon = if (allLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    trailingDescription = if (allLiked) tr(R.string.unlike_all) else tr(R.string.like_all),
                    onTrailing = {
                        val target = !allLiked
                        keys.forEach { if (LikedStore.isLiked(it) != target) LikedStore.toggle(it) }
                    },
                    trailingTint = if (allLiked) LocalSonoraColors.current.energy else PageInk,
                    trailingPop = allLiked,
                    horizontalArrangement = Arrangement.Start,
                    gap = 12.dp,
                    modifier = Modifier.padding(start = 24.dp, top = 18.dp, bottom = 6.dp),
                )
            }
            album.tracks.forEachIndexed { index, track ->
                sides.startingAt(index)?.let { side ->
                    item(key = "side$side") { SideHeader(side) }
                }
                item(key = "t$index") {
                    val playing = keys[index] == sessionKey
                    ArtTrackRow(
                        title = track.title,
                        subtitle = track.artist?.takeIf { it != album.artist },
                        number = track.number,
                        code = sides.code(index),
                        nowPlaying = playing,
                        spinning = playing && session?.isPlaying == true,
                        onPlay = { onPlayTrack(index) },
                        onMore = { menuFor = index },
                        divider = index < album.tracks.lastIndex && sides.startingAt(index + 1) == null,
                    )
                }
            }
            item(key = "footer") {
                Text(
                    listOfNotNull(
                        album.label.takeIf { it.isNotBlank() && it != "Local files" },
                        "${trCount(R.plurals.songs, album.tracks.size)}, ${humanDuration(album.totalDurationMs)}",
                    ).joinToString(" · "),
                    style = type.caption,
                    color = PageInk.copy(alpha = 0.55f),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                )
            }
        }
        ArtPageTopBar(listState, album.title, accent)
        ArtPageBackButton(onBack)
        menuFor?.let { index ->
            SongMenuSheet(
                entry = LikedEntry(album, index),
                onDismiss = { menuFor = null },
                // Already on this album's page.
                onOpenAlbum = null,
                onOpenArtist = onOpenArtist,
            )
        }
    }
}

/** "SIDE A" with a rule running to the edge, in label orange. */
@Composable
private fun SideHeader(side: String) {
    val type = LocalSonoraTypography.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(tr(R.string.side_x, side), style = type.labelCaps, color = com.sonora.components.RecordColors.Label)
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier
                .weight(1f)
                .height(1.dp)
                .background(PageInk.copy(alpha = 0.16f)),
        )
    }
}

/** "6 songs · 14 min" / "1 song · 3 min" / "12 songs · 1 hr 5 min". */
internal fun summaryLine(album: Album): String {
    val count = album.tracks.size
    val songs = trCount(R.plurals.songs, count)
    return "$songs · ${humanDuration(album.totalDurationMs)}"
}

internal fun humanDuration(ms: Long): String {
    val minutes = ((ms + 30_000L) / 60_000L).coerceAtLeast(if (ms > 0) 1L else 0L)
    if (minutes < 60) return tr(R.string.duration_min, minutes)
    val h = minutes / 60
    val m = minutes % 60
    return if (m == 0L) tr(R.string.duration_hr, h) else tr(R.string.duration_hr_min, h, m)
}

/** "Carry on from song 5, 12:34": resumes the album where it was left; × forgets the spot. */
@Composable
private fun ResumeChip(text: String, onResume: () -> Unit, onForget: () -> Unit) {
    val type = LocalSonoraTypography.current
    Row(
        Modifier
            .padding(start = 24.dp, end = 24.dp, top = 14.dp)
            .clip(CircleShape)
            .background(PageInk.copy(alpha = 0.12f))
            .clickable(role = Role.Button, onClick = onResume)
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.History, contentDescription = null, tint = PageInk, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = PageInk, maxLines = 1)
        IconButton(onClick = onForget, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Filled.Close, contentDescription = tr(R.string.resume_forget), tint = PageInk.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
        }
    }
}
