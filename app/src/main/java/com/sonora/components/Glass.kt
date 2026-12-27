package com.sonora.components

import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import com.sonora.theme.SonoraMotion
import androidx.compose.runtime.State
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import com.sonora.theme.rememberMotionEnabled
import kotlinx.coroutines.delay
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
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
    // Browsing glass is bone with only a breath of the cover; the player
    // passes its own [mix] and keeps its cover-tinted look.
    val amount = mix ?: if (colors.isLight) 0.10f else 0.18f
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
    /** Saturated cover colour top to bottom, for pages that sit on the art. */
    vivid: Boolean = false,
    /**
     * Music energy 0..1 (bass and beat), read only while drawing. When
     * given, a glow of the cover colour breathes behind the content and
     * the art swells slightly with it.
     */
    energy: State<Float>? = null,
) {
    val art = album?.let { rememberBackdropArtwork(it) }
    val colors = LocalSonoraColors.current
    val light = colors.isLight && !vivid
    val tintTarget = remember(album?.artSeed, light, accent, ambient, vivid) {
        val pull = if (ambient) 0.08f else 0f
        if (vivid) {
            accent?.let { lerp(it, Color.Black, 0.5f) }
                ?: album?.let { Color.hsv(((it.artSeed % 360 + 360) % 360).toFloat(), 0.6f, 0.35f) }
                ?: Color(0xFF181614)
        } else if (accent != null) {
            if (light) lerp(accent, Color.White, 0.72f + pull) else lerp(accent, Color.Black, 0.74f + pull)
        } else if (album != null) {
            val hue = ((album.artSeed % 360 + 360) % 360).toFloat()
            if (light) Color.hsv(hue, 0.30f, 0.92f) else Color.hsv(hue, 0.55f, 0.20f)
        } else {
            colors.obsidian
        }
    }
    // A new cover washes in rather than cutting: slow colour, eased.
    val tint by animateColorAsState(
        tintTarget,
        animationSpec = tween(900, easing = SonoraMotion.EmphasisEasing),
        label = "backdrop-tint",
    )
    // Browsing screens breathe: the art drifts and a glow of the cover
    // colour wanders behind the glass. Read only in layers and draws.
    val drift = rememberDriftClock(enabled = ambient)
    // Browsing screens feel the music too, gently: energy sampled on the
    // 20 Hz drift tick (not every frame) so the glass over it re-blurs
    // no more often than the drift already makes it.
    val ambientBeat = remember { mutableFloatStateOf(0f) }
    if (ambient && energy != null) {
        LaunchedEffect(energy) {
            snapshotFlow { drift.floatValue }.collect { ambientBeat.floatValue = energy.value }
        }
    }
    val glow = remember(accent, light) {
        accent?.let { if (light) lerp(it, Color.White, 0.35f) else it }
    }
    val scrim = if (light) Color.White else Color.Black
    val mid = if (light) Color(0xFFF6F1E8) else Color(0xFF100F0E)
    val bottom = if (light) colors.abyss else Color.Black
    Box(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .background(
                if (vivid) {
                    Brush.verticalGradient(listOf(tint, tint))
                } else if (ambient) {
                    Brush.verticalGradient(0f to tint, 0.35f to mid, 1f to colors.obsidian)
                } else {
                    Brush.verticalGradient(0f to tint, 0.5f to mid, 1f to bottom)
                },
            ),
    ) {
        // The incoming art fades in while settling from a slight zoom, so a
        // track change reads as the colour flowing in, not a cut.
        AnimatedContent(
            targetState = art,
            transitionSpec = {
                (fadeIn(tween(900, easing = SonoraMotion.EmphasisEasing)) +
                    scaleIn(tween(1400, easing = SonoraMotion.EmphasisEasing), initialScale = 1.08f))
                    .togetherWith(fadeOut(tween(900, delayMillis = 200)))
            },
            label = "backdrop-art",
            modifier = Modifier.fillMaxSize(),
        ) { current ->
            if (current != null) {
                Image(
                    bitmap = current,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            // Incommensurate periods (29/37/41/53 s) so the
                            // drift never visibly repeats; the 1.25 zoom
                            // leaves room for it without showing an edge.
                            val t = drift.floatValue
                            val beat = if (ambient) 0.4f * ambientBeat.floatValue else energy?.value ?: 0f
                            val swell = 1.25f + 0.04f * sin(t * TAU / 41f) + 0.03f * beat
                            scaleX = swell
                            scaleY = swell
                            translationX = size.width * 0.035f * sin(t * TAU / 29f)
                            translationY = size.height * 0.025f * cos(t * TAU / 37f)
                            rotationZ = 1.6f * sin(t * TAU / 53f)
                            if (ambient) alpha = if (light) 0.55f else 0.65f
                        },
                    contentScale = ContentScale.Crop,
                )
            }
        }
        if (ambient && glow != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val t = drift.floatValue
                        val centre = Offset(
                            size.width * (0.5f + 0.32f * sin(t * TAU / 23f)),
                            size.height * (0.18f + 0.10f * cos(t * TAU / 31f)),
                        )
                        val beat = ambientBeat.floatValue
                        val radius = size.width * (0.75f + 0.12f * sin(t * TAU / 19f) + 0.10f * beat)
                        drawCircle(
                            Brush.radialGradient(
                                0f to glow.copy(alpha = (if (light) 0.20f else 0.26f) + 0.16f * beat),
                                1f to glow.copy(alpha = 0f),
                                center = centre,
                                radius = radius,
                            ),
                            radius = radius,
                            center = centre,
                        )
                    },
            )
        }
        if (energy != null && !ambient) {
            val pulseColor = accent?.let { lerp(it, Color.White, 0.25f) } ?: Color.White
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val e = energy.value
                        if (e <= 0.01f) return@drawBehind
                        // Behind the cover: the light the music gives off.
                        val centre = Offset(size.width / 2f, size.height * 0.36f)
                        val radius = size.width * (0.62f + 0.22f * e)
                        drawCircle(
                            Brush.radialGradient(
                                0f to pulseColor.copy(alpha = 0.42f * e),
                                0.55f to pulseColor.copy(alpha = 0.14f * e),
                                1f to pulseColor.copy(alpha = 0f),
                                center = centre,
                                radius = radius,
                            ),
                            radius = radius,
                            center = centre,
                        )
                    },
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    if (vivid) {
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.08f),
                            0.5f to Color.Black.copy(alpha = 0.22f),
                            1f to Color.Black.copy(alpha = 0.42f),
                        )
                    } else if (ambient) {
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
    val press = rememberPressScale(0.92f)
    Surface(
        onClick = { tick(); onClick() },
        interactionSource = press.interaction,
        modifier = modifier
            .pressScale(press)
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
    val span = rememberLiquidSpan(options.indexOf(selected), options.size)
    val pill = colors.content
    Row(
        modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(glassFill())
            .padding(4.dp)
            // The chosen segment is one pill that slides (and stretches)
            // between options instead of jumping.
            .drawBehind {
                val x = span.start * size.width
                drawRoundRect(
                    pill,
                    topLeft = Offset(x, 0f),
                    size = Size((span.end - span.start) * size.width, size.height),
                    cornerRadius = CornerRadius(size.height / 2f),
                )
            },
    ) {
        options.forEach { option ->
            val active = option == selected
            val fg by animateColorAsState(
                if (active) colors.contentInverse else colors.content.copy(alpha = 0.75f),
                animationSpec = tween(180),
                label = "segment-fg",
            )
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Tab, onClickLabel = label(option)) { tick(); onSelect(option) }
                    .semantics { this.selected = active },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(option),
                    style = type.caption.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                    color = fg,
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
                title.uppercase(),
                style = type.labelCaps.copy(fontSize = 11.sp),
                color = colors.accent,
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
 * One row in a [SheetGroup]: quiet bone icon chip, title and optional
 * subtitle, and a trailing slot (switch, chevron, value).
 */
@Composable
fun SheetRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    /** The glyph's colour; bone by default, like the icon's paper. */
    iconTint: Color = LocalSonoraColors.current.ivory,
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
                .background(if (destructive) tint.copy(alpha = 0.16f) else colors.content.copy(alpha = if (colors.isLight) 0.07f else 0.09f)),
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
fun GlassSwitch(checked: Boolean, label: String? = null, onCheckedChange: (Boolean) -> Unit) {
    val colors = LocalSonoraColors.current
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        // The switch is its own TalkBack stop, so it needs the row's name.
        modifier = if (label != null) Modifier.semantics { contentDescription = label } else Modifier,
        colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = colors.accent,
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
    val bg = if (active) colors.accent else colors.content.copy(alpha = if (colors.isLight) 0.05f else 0.06f)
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

private const val TAU = (2.0 * Math.PI).toFloat()

/**
 * Seconds of ambient drift. Ticks at 20 Hz rather than every frame (the
 * motion is far below a pixel per tick, so it still looks smooth, and the
 * glass blurred over it re-renders less), only while the app is resumed,
 * and not at all when [enabled] is off or system animations are.
 */
@Composable
private fun rememberDriftClock(enabled: Boolean): androidx.compose.runtime.MutableFloatState {
    val clock = remember { mutableFloatStateOf(0f) }
    val motion = rememberMotionEnabled()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(enabled, motion, lifecycle) {
        if (!enabled || !motion) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = withFrameNanos { it }
            while (true) {
                delay(50)
                val now = withFrameNanos { it }
                clock.floatValue += (now - last) / 1_000_000_000f
                last = now
            }
        }
    }
    return clock
}

/**
 * Music energy for [ArtBackdrop]: bass and beat from the playback
 * analyzer (about 10 updates a second), smoothed so it rises with a hit
 * and falls away slowly, like a light that glows on a kick. Zero while
 * paused, with nothing analysed (demo), or with system animations off.
 */
@Composable
fun rememberMusicEnergy(playing: Boolean): State<Float> {
    val level = remember { Animatable(0f) }
    val motion = rememberMotionEnabled()
    LaunchedEffect(playing, motion) {
        if (!playing || !motion) {
            level.animateTo(0f, tween(700))
            return@LaunchedEffect
        }
        com.sonora.playback.PlaybackHub.bands.collect { b ->
            val target = (b.bass * 0.75f + b.pulse * 0.6f).coerceIn(0f, 1f)
            launch {
                if (target > level.value) {
                    level.animateTo(target, spring(dampingRatio = 0.9f, stiffness = 900f))
                } else {
                    level.animateTo(target, tween(520, easing = LinearOutSlowInEasing))
                }
            }
        }
    }
    return level.asState()
}
