package com.sonora.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonora.R
import com.sonora.components.CoverArt
import com.sonora.components.EmptyState
import com.sonora.components.GlassCircleButton
import com.sonora.components.LocalChromeInset
import com.sonora.data.Album
import com.sonora.data.ArtSize
import com.sonora.data.LibraryLists
import com.sonora.data.rememberAlbumArtwork
import com.sonora.detail.ArtPageActions
import com.sonora.detail.ArtPageBackButton
import com.sonora.detail.ArtPageScene
import com.sonora.detail.ArtPageTopBar
import com.sonora.detail.ArtTrackRow
import com.sonora.detail.PageInk
import com.sonora.i18n.tr
import com.sonora.i18n.trCount
import com.sonora.nowplaying.LikedEntry
import com.sonora.nowplaying.LikedStore
import com.sonora.nowplaying.NowPlayingState
import com.sonora.nowplaying.SmartFacts
import com.sonora.nowplaying.SmartField
import com.sonora.nowplaying.SmartOp
import com.sonora.nowplaying.SmartPlaylist
import com.sonora.nowplaying.SmartPlaylistsStore
import com.sonora.nowplaying.SmartRule
import com.sonora.nowplaying.SmartRules
import com.sonora.nowplaying.SmartSort
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.SonoraShapes
import com.sonora.theme.field
import com.sonora.theme.content

fun SmartField.label(): String = tr(
    when (this) {
        SmartField.ARTIST -> R.string.smart_f_artist
        SmartField.ALBUM -> R.string.smart_f_album
        SmartField.TITLE -> R.string.smart_f_title
        SmartField.FOLDER -> R.string.smart_f_folder
        SmartField.YEAR -> R.string.smart_f_year
        SmartField.PLAYS -> R.string.smart_f_plays
        SmartField.MINUTES_HEARD -> R.string.smart_f_minutes
        SmartField.LENGTH_MINUTES -> R.string.smart_f_length
        SmartField.ADDED_DAYS -> R.string.smart_f_added
        SmartField.LAST_PLAYED_DAYS -> R.string.smart_f_last
        SmartField.LIKED -> R.string.smart_f_liked
    },
)

fun SmartOp.label(): String = tr(
    when (this) {
        SmartOp.CONTAINS -> R.string.smart_o_contains
        SmartOp.IS -> R.string.smart_o_is
        SmartOp.NOT_CONTAINS -> R.string.smart_o_not
        SmartOp.AT_LEAST -> R.string.smart_o_atleast
        SmartOp.AT_MOST -> R.string.smart_o_atmost
        SmartOp.YES -> R.string.smart_o_yes
        SmartOp.NO -> R.string.smart_o_no
    },
)

fun SmartSort.label(): String = tr(
    when (this) {
        SmartSort.RANDOM -> R.string.smart_s_random
        SmartSort.MOST_PLAYED -> R.string.smart_s_most
        SmartSort.LEAST_PLAYED -> R.string.smart_s_least
        SmartSort.MOST_HEARD -> R.string.smart_s_heard
        SmartSort.NEWEST_ADDED -> R.string.smart_s_newest
        SmartSort.LONGEST_UNPLAYED -> R.string.smart_s_unplayed
        SmartSort.TITLE -> R.string.smart_s_title
        SmartSort.ARTIST -> R.string.smart_s_artist
        SmartSort.YEAR -> R.string.smart_s_year
    },
)

/** "Plays at least 3 · Liked yes" */
fun SmartPlaylist.summary(): String = rules.filter { SmartRules.valid(it) }.joinToString(if (matchAll) " · " else " / ") { r ->
    listOf(r.field.label(), r.op.label(), r.value.takeIf { r.field.kind != SmartField.Kind.FLAG }).filterNotNull().joinToString(" ")
}

/** Songs a smart playlist holds right now (random order is steady for the day). */
fun smartSongs(playlist: SmartPlaylist, albums: List<Album>): List<LikedEntry> =
    SmartRules.songs(
        playlist,
        LibraryLists.allSongs(albums),
        SmartFacts.current(),
        seed = playlist.id.hashCode().toLong() + java.time.LocalDate.now().toEpochDay(),
    )

private val LIMITS = listOf(0, 25, 50, 100, 250)

/** Create or edit a smart playlist, with a live count of what matches. */
@Composable
fun SmartPlaylistEditor(initial: SmartPlaylist?, albums: List<Album>, onDone: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    var draft by remember {
        mutableStateOf(
            initial ?: SmartPlaylist(
                SmartPlaylistsStore.newId(),
                "",
                listOf(SmartRule(SmartField.ARTIST, SmartOp.CONTAINS, "")),
            ),
        )
    }
    val count = remember(draft, albums) { smartSongs(draft, albums).size }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
    ) {
        Text(
            tr(if (initial == null) R.string.new_smart_playlist else R.string.edit_smart_playlist),
            style = type.title.copy(fontWeight = FontWeight.Bold),
            color = colors.ivory,
        )
        Spacer(Modifier.height(14.dp))
        if (initial == null) {
            Text(tr(R.string.smart_starters), style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.ivoryFaint)
            Spacer(Modifier.height(6.dp))
            val starters = remember {
                SmartPlaylistsStore.starters(
                    SmartPlaylistsStore.Starters(
                        tr(R.string.smart_most_played),
                        tr(R.string.smart_never_played),
                        tr(R.string.smart_recently_added),
                        tr(R.string.smart_forgotten),
                    ),
                )
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                starters.forEach { s -> Chip(s.name, selected = draft.name == s.name) { draft = s.copy(id = draft.id) } }
            }
            Spacer(Modifier.height(16.dp))
        }
        Field(draft.name, tr(R.string.smart_name)) { draft = draft.copy(name = it.take(60)) }
        Spacer(Modifier.height(16.dp))
        Text(tr(R.string.smart_match), style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.ivoryFaint)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(tr(R.string.smart_match_all), draft.matchAll) { draft = draft.copy(matchAll = true) }
            Chip(tr(R.string.smart_match_any), !draft.matchAll) { draft = draft.copy(matchAll = false) }
        }
        Spacer(Modifier.height(12.dp))
        draft.rules.forEachIndexed { i, rule ->
            RuleRow(
                rule = rule,
                onChange = { new -> draft = draft.copy(rules = draft.rules.toMutableList().also { it[i] = new }) },
                onRemove = { draft = draft.copy(rules = draft.rules.toMutableList().also { it.removeAt(i) }) },
            )
            Spacer(Modifier.height(8.dp))
        }
        Row(
            Modifier
                .clip(CircleShape)
                .clickable(role = Role.Button) {
                    draft = draft.copy(rules = draft.rules + SmartRule(SmartField.PLAYS, SmartOp.AT_LEAST, "1"))
                }
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(tr(R.string.smart_add_rule), style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.accent)
        }
        Spacer(Modifier.height(12.dp))
        Text(tr(R.string.smart_sort), style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.ivoryFaint)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmartSort.entries.forEach { sort -> Chip(sort.label(), draft.sort == sort) { draft = draft.copy(sort = sort) } }
        }
        Spacer(Modifier.height(14.dp))
        Text(tr(R.string.smart_limit), style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.ivoryFaint)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LIMITS.forEach { n ->
                Chip(if (n == 0) tr(R.string.smart_no_limit) else trCount(R.plurals.songs, n), draft.limit == n) { draft = draft.copy(limit = n) }
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(trCount(R.plurals.smart_matches, count), style = type.caption, color = colors.ivoryDim, modifier = Modifier.weight(1f))
            TextButton(onClick = onDone) { Text(tr(R.string.cancel), color = colors.ivoryDim) }
            TextButton(
                enabled = draft.name.isNotBlank(),
                onClick = {
                    SmartPlaylistsStore.save(draft.copy(name = draft.name.trim(), rules = draft.rules.filter { SmartRules.valid(it) }))
                    onDone()
                },
            ) { Text(tr(R.string.save), style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.accent) }
        }
    }
}

@Composable
private fun RuleRow(rule: SmartRule, onChange: (SmartRule) -> Unit, onRemove: () -> Unit) {
    val colors = LocalSonoraColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.content.copy(alpha = if (colors.isLight) 0.05f else 0.06f))
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Picker(rule.field.label(), SmartField.entries, { it.label() }, Modifier.weight(1f)) { field ->
                val op = if (field.kind == rule.field.kind) rule.op else SmartOp.forField(field).first()
                val value = when {
                    field.kind == rule.field.kind -> rule.value
                    field.kind == SmartField.Kind.NUMBER -> "1"
                    else -> ""
                }
                onChange(SmartRule(field, op, value))
            }
            Picker(rule.op.label(), SmartOp.forField(rule.field), { it.label() }) { onChange(rule.copy(op = it)) }
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Close, contentDescription = tr(R.string.smart_remove_rule), tint = colors.ivoryDim)
            }
        }
        if (rule.field.kind != SmartField.Kind.FLAG) {
            Box(Modifier.padding(end = 8.dp)) {
                Field(
                    rule.value,
                    tr(R.string.smart_value),
                    number = rule.field.kind == SmartField.Kind.NUMBER,
                ) { onChange(rule.copy(value = if (rule.field.kind == SmartField.Kind.NUMBER) it.filter(Char::isDigit).take(6) else it.take(60))) }
            }
        }
    }
}

@Composable
private fun <T> Picker(current: String, options: List<T>, label: (T) -> String, modifier: Modifier = Modifier, onPick: (T) -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Text(
            "$current ▾",
            style = type.body.copy(fontWeight = FontWeight.SemiBold),
            color = colors.ivory,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(role = Role.DropdownList) { open = true }
                .padding(horizontal = 8.dp, vertical = 10.dp),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = colors.charcoal) {
            options.forEach { o ->
                DropdownMenuItem(text = { Text(label(o), color = colors.ivory) }, onClick = { open = false; onPick(o) })
            }
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Text(
        text,
        style = type.caption.copy(fontWeight = FontWeight.SemiBold),
        color = if (selected) Color.White else colors.ivoryDim,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.accent else colors.content.copy(alpha = 0.08f))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun Field(value: String, placeholder: String, number: Boolean = false, onChange: (String) -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    TextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(placeholder, style = type.body) },
        singleLine = true,
        shape = SonoraShapes.small,
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
        modifier = Modifier.fillMaxWidth(),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.field,
            unfocusedContainerColor = colors.field,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedTextColor = colors.ivory,
            unfocusedTextColor = colors.ivory,
            cursorColor = colors.ivory,
        ),
    )
}

/** A smart playlist in the Library list: its covers, name and rules. */
@Composable
fun SmartPlaylistRow(playlist: SmartPlaylist, albums: List<Album>, onOpen: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val first = remember(playlist, albums) { smartSongs(playlist.copy(limit = 1), albums).firstOrNull() }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClickLabel = tr(R.string.open_x, playlist.name), onClick = onOpen)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(colors.field), contentAlignment = Alignment.Center) {
            if (first != null) {
                CoverArt(rememberAlbumArtwork(first.album, ArtSize.THUMB), "", Modifier.fillMaxSize())
            }
            Box(Modifier.size(22.dp).clip(CircleShape).background(colors.accent), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(playlist.name, style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.ivory, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                playlist.summary().ifBlank { tr(R.string.smart_hint) },
                style = type.caption,
                color = colors.ivoryDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A smart playlist's page: what it holds now, play or shuffle it, edit its rules or delete it. */
@Composable
fun SmartPlaylistScreen(
    playlist: SmartPlaylist,
    albums: List<Album>,
    onBack: () -> Unit,
    onPlay: (entry: LikedEntry, songs: List<LikedEntry>, shuffle: Boolean) -> Unit,
    onMore: (LikedEntry) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    session: NowPlayingState? = null,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val songs = remember(playlist, albums) { smartSongs(playlist, albums) }
    val sessionKey = session?.let { LikedStore.keyFor(it.album, it.trackIndex) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val coverAlbum = songs.firstOrNull()?.album
    ArtPageScene(album = coverAlbum, accent = null) {
        val listState = rememberLazyListState()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = 24.dp + LocalChromeInset.current),
        ) {
            item(key = "hero") {
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 64.dp)) {
                    Mosaic(songs = songs, shape = RectangleShape, modifier = Modifier.padding(start = 24.dp).size(180.dp))
                    Spacer(Modifier.height(18.dp))
                    Text(
                        playlist.name.uppercase(),
                        style = type.display.copy(fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = 0.5.sp),
                        color = PageInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    Text(
                        tr(R.string.smart_playlist) + " · " + trCount(R.plurals.songs, songs.size),
                        style = type.caption,
                        color = PageInk.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
                    )
                    val summary = playlist.summary()
                    if (summary.isNotBlank()) {
                        Text(summary, style = type.caption, color = PageInk.copy(alpha = 0.75f), modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
                    }
                }
            }
            if (songs.isNotEmpty()) {
                item(key = "actions") {
                    ArtPageActions(
                        onPlay = { onPlay(songs.first(), songs, false) },
                        leadingIcon = Icons.Filled.Shuffle,
                        leadingDescription = tr(R.string.shuffle),
                        onLeading = { onPlay(songs.random(), songs, true) },
                        trailingIcon = Icons.Filled.Edit,
                        trailingDescription = tr(R.string.edit_smart_playlist),
                        onTrailing = onEdit,
                        horizontalArrangement = Arrangement.Start,
                        gap = 12.dp,
                        modifier = Modifier.padding(start = 24.dp, top = 18.dp, bottom = 6.dp),
                    )
                }
            } else {
                item(key = "empty") {
                    EmptyState(
                        icon = Icons.Filled.AutoAwesome,
                        title = tr(R.string.smart_empty),
                        message = tr(R.string.smart_empty_hint),
                        actionLabel = tr(R.string.edit_smart_playlist),
                        onAction = onEdit,
                    )
                }
            }
            itemsIndexed(songs, key = { _, s -> LikedStore.keyFor(s.album, s.trackIndex) }) { index, song ->
                val key = LikedStore.keyFor(song.album, song.trackIndex)
                val track = song.album.tracks[song.trackIndex]
                ArtTrackRow(
                    title = track.title,
                    subtitle = listOf(track.artist ?: song.album.artist, song.album.title).joinToString(" · "),
                    nowPlaying = key == sessionKey,
                    onPlay = { onPlay(song, songs, false) },
                    onMore = { onMore(song) },
                    divider = index < songs.lastIndex,
                    leading = {
                        CoverArt(rememberAlbumArtwork(song.album, ArtSize.THUMB), "", Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)))
                    },
                )
            }
        }
        ArtPageTopBar(listState, playlist.name, null)
        ArtPageBackButton(onBack)
        GlassCircleButton(
            onClick = { confirmDelete = true },
            description = tr(R.string.smart_delete),
            size = 44.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = 16.dp, top = 8.dp),
        ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = PageInk, modifier = Modifier.size(22.dp))
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = colors.charcoal,
            title = { Text(tr(R.string.smart_delete_q, playlist.name), style = type.title, color = colors.ivory) },
            text = { Text(tr(R.string.smart_delete_body), style = type.body, color = colors.ivoryDim) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text(tr(R.string.delete), style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.coral)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(tr(R.string.cancel), style = type.body, color = colors.ivoryDim) }
            },
        )
    }
}
