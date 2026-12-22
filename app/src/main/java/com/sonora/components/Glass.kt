package com.sonora.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonora.data.Album
import com.sonora.data.rememberBackdropArtwork
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.content
import com.sonora.theme.contentInverse
import com.sonora.theme.frost

/**
 * The player's glass language, shared by the whole app: a pre-blurred
 * cover backdrop with frosted, cover-tinted controls floating on it.
 * No live blur anywhere; the backdrop is blurred once per album off the
 * main thread, so glass costs a translucent fill and nothing more.
 */

/** Cover accent of the backdrop behind the current screen, if any. */
val LocalGlassTint = compositionLocalOf<Color?> { null }

val GlassShape = RoundedCornerShape(28.dp)
val GlassCardShape = RoundedCornerShape(24.dp)

/**
 * Frosted fill, nudged toward the cover colour like the player dock.
 * Browsing screens mix in less of the cover on light backgrounds, where
 * a full player-strength tint turns every card pink or green; the player
 * passes [mix] to keep its own look.
 */
@Composable
fun glassFill(tint: Color? = LocalGlassTint.current, mix: Float? = null): Color {
    val colors = LocalSonoraColors.current
    val amount = mix ?: if (colors.isLight) 0.22f else 0.45f
    return tint?.let { lerp(colors.frost, it.copy(alpha = colors.frost.alpha), amount) } ?: colors.frost
}

/** Opaque sheet colour with a breath of the cover in it. */
@Composable
fun sheetFill(tint: Color? = LocalGlassTint.current): Color {
    val colors = LocalSonoraColors.current
    return tint?.let { lerp(colors.charcoal, it, if (colors.isLight) 0.05f else 0.08f) } ?: colors.charcoal
}

/**
 * Full-bleed cover backdrop. [ambient] is the quieter version for
 * browsing screens: the colour stays at the top and the lower part
 * settles toward the canvas so long lists stay easy to read.
 */
@Composable
fun ArtBackdrop(
    album: Album?,
    accent: Color?,
    modifier: Modifier = Modifier,
    ambient: Boolean = false,
) {
    val art = album?.let { rememberBackdropArtwork(it) }
    val colors = LocalSonoraColors.current
    val light = colors.isLight
    val tintTarget = remember(album?.artSeed, light, accent, ambient) {
        val pull = if (ambient) 0.08f else 0f
        if (accent != null) {
            if (light) lerp(accent, Color.White, 0.72f + pull) else lerp(accent, Color.Black, 0.74f + pull)
        } else if (album != null) {
            val hue = ((album.artSeed % 360 + 360) % 360).toFloat()
            if (light) Color.hsv(hue, 0.30f, 0.92f) else Color.hsv(hue, 0.55f, 0.20f)
        } else {
            colors.obsidian
        }
    }
    val tint by animateColorAsState(tintTarget, animationSpec = tween(600), label = "backdrop-tint")
    val scrim = if (light) Color.White else Color.Black
    val mid = if (light) Color(0xFFF8F7FD) else Color(0xFF0B0B10)
    val bottom = if (light) colors.abyss else Color.Black
    Box(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .background(
                if (ambient) {
                    Brush.verticalGradient(0f to tint, 0.35f to mid, 1f to colors.obsidian)
                } else {
                    Brush.verticalGradient(0f to tint, 0.5f to mid, 1f to bottom)
                },
            ),
    ) {
        Crossfade(targetState = art, animationSpec = tween(600), label = "backdrop-art") { current ->
            if (current != null) {
                Image(
                    bitmap = current,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.25f
                            scaleY = 1.25f
                            if (ambient) alpha = if (light) 0.55f else 0.65f
                        },
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    if (ambient) {
                        Brush.verticalGradient(
                            0f to scrim.copy(alpha = if (light) 0.40f else 0.35f),
                            0.30f to scrim.copy(alpha = if (light) 0.72f else 0.62f),
                            0.60f to scrim.copy(alpha = if (light) 0.90f else 0.86f),
                            1f to scrim.copy(alpha = if (light) 0.94f else 0.92f),
                        )
                    } else {
                        Brush.verticalGradient(
                            0f to scrim.copy(alpha = 0.28f),
                            0.45f to scrim.copy(alpha = 0.42f),
                            1f to scrim.copy(alpha = 0.72f),
                        )
                    },
                ),
        )
    }
}

/** Backdrop plus the tint local, so every glass control inside matches it. */
@Composable
fun GlassScene(
    album: Album?,
    accent: Color?,
    modifier: Modifier = Modifier,
    ambient: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        ArtBackdrop(album = album, accent = accent, ambient = ambient)
        CompositionLocalProvider(LocalGlassTint provides accent) { content() }
    }
}

/** Round frosted button: the player's back, like and options buttons. */
@Composable
fun GlassCircleButton(
    onClick: () -> Unit,
    description: String,
    size: Dp,
    modifier: Modifier = Modifier,
    tint: Color? = LocalGlassTint.current,
    mix: Float? = null,
    icon: @Composable () -> Unit,
) {
    val tick = rememberTapTick()
    Surface(
        onClick = { tick(); onClick() },
        modifier = modifier
            .size(size)
            .semantics { contentDescription = description },
        shape = CircleShape,
        color = glassFill(tint, mix),
    ) {
        Box(contentAlignment = Alignment.Center) { icon() }
    }
}

/** Glass icon button sized for headers and toolbars. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val colors = LocalSonoraColors.current
    GlassCircleButton(onClick = onClick, description = description, size = size, modifier = modifier) {
        Icon(icon, contentDescription = null, tint = colors.content, modifier = Modifier.size(size * 0.5f))
    }
}

/** Frosted card: the dock's material as a container. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .clip(GlassCardShape)
            .background(glassFill()),
        content = content,
    )
}

/** The player's labelled dock, as a reusable row of items. */
@Composable
fun GlassDock(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(GlassShape)
            .background(glassFill())
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** One dock slot: icon over a small label; [selected] lifts it. */
@Composable
fun RowScope.GlassDockItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    description: String = label,
    role: Role = Role.Button,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    Column(
        Modifier
            .weight(1f)
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) colors.content.copy(alpha = if (colors.isLight) 0.08f else 0.12f) else Color.Transparent)
            .clickable(role = role, onClickLabel = description) { tick(); onClick() }
            .semantics {
                contentDescription = description
                if (role == Role.Tab) this.selected = selected
            }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = colors.content.copy(alpha = if (selected || role == Role.Button) 1f else 0.62f),
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            style = type.caption.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = colors.content.copy(alpha = if (selected) 0.95f else 0.62f),
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}

/**
 * Segmented glass control: a frosted track with the chosen segment
 * lifted in solid content colour. Library panes, theme picker.
 */
@Composable
fun <T> GlassSegmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    Row(
        modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(glassFill())
            .padding(4.dp),
    ) {
        options.forEach { option ->
            val active = option == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(CircleShape)
                    .background(if (active) colors.content else Color.Transparent)
                    .clickable(role = Role.Tab, onClickLabel = label(option)) { tick(); onSelect(option) }
                    .semantics { this.selected = active },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(option),
                    style = type.caption.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                    color = if (active) colors.contentInverse else colors.content.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
        }
    }
}

/**
 * One bottom sheet for the whole app: opaque (a see-through sheet over
 * live content reads as a glitch without real blur), tinted by the
 * cover behind it, with the player's large rounded top.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSheet(
    onDismiss: () -> Unit,
    tint: Color? = LocalGlassTint.current,
    expanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalSonoraColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = expanded),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = sheetFill(tint),
        contentColor = colors.ivory,
        content = content,
    )
}

/** Grouped settings-style card inside a sheet: rows separated by hairlines. */
@Composable
fun SheetGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        if (title != null) {
            Text(
                title,
                style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ivoryFaint,
                modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(GlassCardShape)
                .background(colors.content.copy(alpha = if (colors.isLight) 0.05f else 0.06f)),
            content = content,
        )
    }
}

/**
 * One row in a [SheetGroup]: tinted icon chip, title and optional
 * subtitle, and a trailing slot (switch, chevron, value).
 */
@Composable
fun SheetRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    iconTint: Color = LocalSonoraColors.current.amber,
    destructive: Boolean = false,
    trailing: @Composable (() -> Unit)? = null,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    val tint = if (destructive) colors.coral else iconTint
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button) { tick(); onClick() }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
        ) {
            Text(
                title,
                style = type.body.copy(fontWeight = FontWeight.SemiBold),
                color = if (destructive) colors.coral else colors.ivory,
            )
            if (subtitle != null) {
                Text(subtitle, style = type.caption, color = colors.ivoryDim)
            }
        }
        trailing?.invoke()
    }
}

/** Hairline between rows of a [SheetGroup], inset past the icon chip. */
@Composable
fun SheetDivider(inset: Dp = 64.dp) {
    val colors = LocalSonoraColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = inset)
            .height(1.dp)
            .background(colors.content.copy(alpha = 0.06f)),
    )
}

/** Switch in the glass palette: solid content thumb on a soft track. */
@Composable
fun GlassSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = LocalSonoraColors.current
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = colors.amber,
            checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = colors.content.copy(alpha = 0.7f),
            uncheckedTrackColor = colors.content.copy(alpha = 0.12f),
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}

/**
 * Big quick-toggle tile (icon, label, state) for the top of a sheet,
 * like a control-centre button; lights up in the accent when on.
 */
@Composable
fun RowScope.QuickToggle(
    icon: ImageVector,
    label: String,
    state: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    val bg = if (active) colors.amber else colors.content.copy(alpha = if (colors.isLight) 0.05f else 0.06f)
    val fg = if (active) Color.White else colors.ivory
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(22.dp))
            .background(bg)
            .clickable(role = Role.Button, onClickLabel = "$label: $state") { tick(); onClick() }
            .semantics { contentDescription = "$label, $state" }
            .padding(horizontal = 14.dp, vertical = 14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(14.dp))
        Text(label, style = type.body.copy(fontWeight = FontWeight.SemiBold), color = fg, maxLines = 1)
        Text(state, style = type.caption, color = fg.copy(alpha = 0.75f), maxLines = 1)
    }
}
