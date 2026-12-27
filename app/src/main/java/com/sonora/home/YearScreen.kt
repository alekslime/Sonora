package com.sonora.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonora.components.CoverArt
import com.sonora.components.GlassCircleButton
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.rememberAlbumArtwork
import com.sonora.nowplaying.ListeningStats
import com.sonora.nowplaying.StatsData
import com.sonora.nowplaying.YearRecap
import com.sonora.nowplaying.YearRecapBuilder
import com.sonora.theme.LocalSonoraTypography
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.R

private val Night = Color(0xFF141414)
private val Raised = Color(0xFF1F1C1A)
private val Ink = Color(0xFFF2ECE2)
private val InkDim = Color(0xFFADA598)
private val Orange = Color(0xFFE4572E)

/** The current year's recap from the live counters, or null before any listening. */
fun currentRecap(albums: List<Album>): YearRecap? {
    val year = java.time.LocalDate.now().year
    val lifetime = StatsData(
        ListeningStats.totalPlays, ListeningStats.totalMs,
        ListeningStats.artistPlays, ListeningStats.trackPlays, ListeningStats.dayPlays,
    )
    return YearRecapBuilder.build(year, ListeningStats.years[year], lifetime, albums)
}

/** "Your 2026": the year in music, always dark like a record sleeve. */
@Composable
fun YearScreen(recap: YearRecap, onClose: () -> Unit, onShare: (() -> Unit)? = null) {
    BackHandler(onBack = onClose)
    val type = LocalSonoraTypography.current
    Box(Modifier.fillMaxSize().background(Night)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Spacer(Modifier.height(48.dp))
            Label(if (recap.soFar) tr(R.string.year_so_far, recap.year) else tr(R.string.year_title, recap.year))
            Spacer(Modifier.height(10.dp))
            val hours = recap.ms / 3_600_000L
            Text(
                if (hours >= 1) "$hours" else "${recap.ms / 60_000L}",
                style = type.display.copy(fontSize = 88.sp, lineHeight = 88.sp),
                color = Ink,
            )
            Text(
                (if (hours >= 1) trCount(R.plurals.hours_of_music, hours.toInt()) else trCount(R.plurals.minutes_of_music, (recap.ms / 60_000L).toInt())),
                style = type.headline,
                color = Ink,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                tr(R.string.plays_on_days, trCount(R.plurals.plays, recap.plays), trCount(R.plurals.days, recap.daysListened)),
                style = type.body,
                color = InkDim,
            )

            recap.topArtists.firstOrNull()?.let { top ->
                Section(tr(R.string.most_played_artist))
                Text(top.name, style = type.display.copy(fontSize = 40.sp, lineHeight = 44.sp), color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(trCount(R.plurals.plays, top.plays), style = type.body, color = InkDim)
                if (recap.topArtists.size > 1) {
                    Spacer(Modifier.height(12.dp))
                    recap.topArtists.drop(1).forEachIndexed { i, a -> Ranked(i + 2, a.name, "${a.plays}") }
                }
            }

            if (recap.topSongs.isNotEmpty()) {
                Section(tr(R.string.top_songs))
                recap.topSongs.forEachIndexed { i, song ->
                    val track = song.entry.album.tracks[song.entry.trackIndex]
                    CoverRow(i + 1, song.entry.album, track.title, track.artist ?: song.entry.album.artist, "${song.plays}")
                }
            }

            recap.topAlbum?.let { (album, plays) ->
                Section(tr(R.string.album_of_the_year))
                val art = rememberAlbumArtwork(album, ArtSize.CARD)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CoverArt(art = art, fallbackLetter = "", modifier = Modifier.size(112.dp).clip(RoundedCornerShape(10.dp)))
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(album.title, style = type.headline, color = Ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text(album.artist, style = type.body, color = InkDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(trCount(R.plurals.plays, plays), style = type.caption, color = InkDim)
                    }
                }
            }

            Section(tr(R.string.habits))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(Modifier.weight(1f), "${recap.longestStreak}", trCount(R.plurals.days_in_a_row, recap.longestStreak))
                recap.busiestDay?.let { (day, plays) ->
                    Tile(Modifier.weight(1f), "$plays", tr(R.string.plays_on_date, day.format(DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault()))))
                }
            }
            Spacer(Modifier.height(28.dp))
            Text(tr(R.string.year_footer), style = type.caption, color = InkDim)
            Spacer(Modifier.height(24.dp))
        }
        Row(
            Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (onShare != null) {
                GlassCircleButton(onClick = onShare, description = tr(R.string.share_your_year), size = 44.dp) {
                    Icon(Icons.Filled.Share, contentDescription = null, tint = Ink, modifier = Modifier.size(20.dp))
                }
            }
            GlassCircleButton(onClick = onClose, description = tr(R.string.close), size = 44.dp) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = Ink, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    val type = LocalSonoraTypography.current
    Text(text.uppercase(), style = type.labelCaps.copy(fontSize = 13.sp), color = Orange)
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(36.dp))
    Label(title)
    Spacer(Modifier.height(4.dp))
    Box(Modifier.fillMaxWidth().height(1.dp).background(Orange.copy(alpha = 0.35f)))
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun Ranked(rank: Int, name: String, count: String) {
    val type = LocalSonoraTypography.current
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("$rank", style = type.figures.copy(fontWeight = FontWeight.Bold), color = Orange, modifier = Modifier.width(28.dp))
        Text(name, style = type.body, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(count, style = type.figures, color = InkDim)
    }
}

@Composable
private fun CoverRow(rank: Int, album: Album, title: String, artist: String, count: String) {
    val type = LocalSonoraTypography.current
    val art = rememberAlbumArtwork(album, ArtSize.THUMB)
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("$rank", style = type.figures.copy(fontWeight = FontWeight.Bold), color = Orange, modifier = Modifier.width(28.dp))
        CoverArt(art = art, fallbackLetter = "", modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = type.body.copy(fontWeight = FontWeight.SemiBold), color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(artist, style = type.caption, color = InkDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(count, style = type.figures, color = InkDim)
    }
}

@Composable
private fun Tile(modifier: Modifier, big: String, small: String) {
    val type = LocalSonoraTypography.current
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Raised).padding(16.dp)) {
        Text(big, style = type.display, color = Ink)
        Text(small, style = type.caption, color = InkDim, maxLines = 2)
    }
}
