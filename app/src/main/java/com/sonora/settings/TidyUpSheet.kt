package com.sonora.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonora.R
import com.sonora.components.GlassSheet
import com.sonora.components.SheetDivider
import com.sonora.components.SheetGroup
import com.sonora.components.SheetRow
import com.sonora.data.Album
import com.sonora.data.ArtistSpellings
import com.sonora.data.DuplicateSong
import com.sonora.data.LibraryCheck
import com.sonora.data.TagEditStore
import com.sonora.data.UntidySong
import com.sonora.data.toMinSec
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class Findings(
    val spellings: List<ArtistSpellings>,
    val untidy: List<UntidySong>,
    val duplicates: List<DuplicateSong>,
)

/**
 * Tidy up the library: artists spelled several ways (merge), video-site
 * titles (clean all) and the same song in several files (listed with
 * their folders). Fixes go through Edit details; files are never changed.
 */
@Composable
fun TidyUpSheet(albums: List<Album>, onDismiss: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val findings by produceState<Findings?>(null, albums) {
        value = withContext(Dispatchers.Default) {
            Findings(LibraryCheck.artistSpellings(albums), LibraryCheck.untidy(albums), LibraryCheck.duplicates(albums))
        }
    }
    GlassSheet(onDismiss = onDismiss, expanded = true) {
        LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            item {
                Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 14.dp)) {
                    Text(tr(R.string.tidy_library), style = type.title.copy(fontWeight = FontWeight.Bold), color = colors.ivory)
                    Text(tr(R.string.tidy_up_hint), style = type.caption, color = colors.ivoryDim)
                }
            }
            val f = findings
            when {
                f == null -> item {
                    Text(tr(R.string.tidy_checking), style = type.body, color = colors.ivoryDim, modifier = Modifier.padding(24.dp))
                }
                f.spellings.isEmpty() && f.untidy.isEmpty() && f.duplicates.isEmpty() -> item {
                    Text(tr(R.string.tidy_all_good), style = type.body, color = colors.ivoryDim, modifier = Modifier.padding(24.dp))
                }
                else -> {
                    if (f.untidy.isNotEmpty()) {
                        item { UntidyGroup(albums, f.untidy) }
                    }
                    if (f.spellings.isNotEmpty()) {
                        item { Spacer(Modifier.height(18.dp)) }
                        item {
                            SheetGroup(title = tr(R.string.tidy_spellings)) {
                                f.spellings.forEachIndexed { i, s ->
                                    if (i > 0) SheetDivider()
                                    SheetRow(
                                        icon = Icons.Filled.People,
                                        title = s.keep,
                                        subtitle = tr(R.string.tidy_spellings_row, s.others.joinToString(", "), s.songs),
                                        trailing = {
                                            TextButton(onClick = {
                                                TagEditStore.setAll(LibraryCheck.mergeEdits(albums, s, TagEditStore.edits))
                                            }) { Text(tr(R.string.tidy_merge), color = colors.accent, fontWeight = FontWeight.SemiBold) }
                                        },
                                    )
                                }
                            }
                        }
                    }
                    if (f.duplicates.isNotEmpty()) {
                        item { Spacer(Modifier.height(18.dp)) }
                        item {
                            Text(
                                trCount(R.plurals.tidy_duplicates, f.duplicates.size).uppercase(),
                                style = type.labelCaps,
                                color = colors.accent,
                                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 4.dp),
                            )
                            Text(
                                tr(R.string.tidy_duplicates_hint),
                                style = type.caption,
                                color = colors.ivoryDim,
                                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                            )
                        }
                        items(f.duplicates) { d -> DuplicateRow(d) }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun UntidyGroup(albums: List<Album>, untidy: List<UntidySong>) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    SheetGroup(title = tr(R.string.tidy_video_titles)) {
        SheetRow(
            icon = Icons.Filled.AutoFixHigh,
            title = trCount(R.plurals.tidy_video_count, untidy.size),
            subtitle = tr(R.string.tidy_video_hint),
            trailing = {
                TextButton(onClick = { TagEditStore.setAll(LibraryCheck.tidyEdits(untidy, TagEditStore.edits)) }) {
                    Text(tr(R.string.tidy_clean_all), color = colors.accent, fontWeight = FontWeight.SemiBold)
                }
            },
        )
        untidy.take(3).forEach { s ->
            val t = s.album.tracks[s.trackIndex]
            val after = listOfNotNull(s.edit.artist ?: (t.artist ?: s.album.artist), s.edit.title ?: t.title).joinToString(" – ")
            Text(
                "${t.title}  →  $after",
                style = type.caption,
                color = colors.ivoryDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 20.dp, end = 16.dp, bottom = 8.dp),
            )
        }
    }
}

@Composable
private fun DuplicateRow(d: DuplicateSong) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(
                Icons.Filled.ContentCopy,
                contentDescription = null,
                tint = colors.ivoryDim,
                modifier = Modifier.padding(end = 10.dp).height(16.dp),
            )
            Text(
                "${d.artist} – ${d.title}",
                style = type.body.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        d.copies.forEach { (album, i) ->
            val t = album.tracks[i]
            Text(
                listOfNotNull(t.folder ?: album.title, t.durationMs.toMinSec()).joinToString(" · "),
                style = type.caption,
                color = colors.ivoryDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 26.dp, top = 2.dp),
            )
        }
    }
}
