package com.sonora.browse

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sonora.data.TagCleanup
import com.sonora.data.TagEdit
import com.sonora.data.TagEditStore
import com.sonora.nowplaying.LikedEntry
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.SonoraShapes
import com.sonora.theme.field
import com.sonora.i18n.tr
import com.sonora.R

/**
 * Fix a song's title, artist and album inside Spindle. The file is left
 * alone; the change is laid over every scan and can be undone here.
 */
@Composable
fun TagEditDialog(entry: LikedEntry, onDismiss: () -> Unit) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val album = entry.album
    val track = album.tracks[entry.trackIndex]
    val uri = track.uri ?: return
    val shownArtist = track.artist ?: album.artist
    var title by rememberSaveable { mutableStateOf(track.title) }
    var artist by rememberSaveable { mutableStateOf(shownArtist) }
    var albumName by rememberSaveable { mutableStateOf(album.title) }
    var wholeAlbum by rememberSaveable { mutableStateOf(false) }
    val existing = TagEditStore.edits[uri]
    val tidy = TagCleanup.suggest(title, artist, albumName)

    fun save() {
        val t = title.trim()
        val a = artist.trim()
        val al = albumName.trim()
        fun merged(old: TagEdit?, newTitle: String?) = TagEdit(
            title = newTitle ?: old?.title,
            artist = if (a != shownArtist) a else old?.artist,
            album = if (al != album.title) al else old?.album,
        )
        TagEditStore.set(uri, merged(existing, t.takeIf { it.isNotEmpty() && it != track.title }))
        if (wholeAlbum) {
            album.tracks.forEach { other ->
                val u = other.uri ?: return@forEach
                if (u != uri) TagEditStore.set(u, merged(TagEditStore.edits[u], null))
            }
        }
        onDismiss()
    }

    @Composable
    fun LabeledField(label: String, value: String, onChange: (String) -> Unit) {
        Text(label, style = type.caption.copy(fontWeight = FontWeight.SemiBold), color = colors.ivoryFaint)
        Spacer(Modifier.height(4.dp))
        TextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            shape = SonoraShapes.small,
            textStyle = type.body,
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
        Spacer(Modifier.height(12.dp))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.charcoal,
        title = { Text(tr(R.string.edit_details), style = type.title, color = colors.ivory) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                LabeledField(tr(R.string.title), title) { title = it }
                LabeledField(tr(R.string.artist), artist) { artist = it }
                LabeledField(tr(R.string.album), albumName) { albumName = it }
                if (album.tracks.size > 1) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Checkbox) { wholeAlbum = !wholeAlbum },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = wholeAlbum,
                            onCheckedChange = { wholeAlbum = it },
                            colors = CheckboxDefaults.colors(checkedColor = colors.accent, uncheckedColor = colors.ivoryFaint),
                        )
                        Text(
                            tr(R.string.edit_whole_album, album.tracks.size),
                            style = type.caption,
                            color = colors.ivoryDim,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    tr(R.string.edit_details_note),
                    style = type.caption,
                    color = colors.ivoryFaint,
                )
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (tidy != null) {
                        TextButton(onClick = {
                            tidy.title?.let { title = it }
                            tidy.artist?.let { artist = it }
                        }) { Text(tr(R.string.tidy_up), style = type.body, color = colors.accent) }
                    }
                    if (existing != null) {
                        TextButton(onClick = {
                            TagEditStore.set(uri, TagEdit())
                            onDismiss()
                        }) { Text(tr(R.string.undo_edits), style = type.body, color = colors.ivoryDim) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = ::save, enabled = title.isNotBlank()) {
                Text(tr(R.string.save), style = type.body.copy(fontWeight = FontWeight.SemiBold), color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr(R.string.cancel), style = type.body, color = colors.ivoryDim)
            }
        },
    )
}
