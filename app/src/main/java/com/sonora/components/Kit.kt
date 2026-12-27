package com.sonora.components

import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.content
import com.sonora.theme.contentInverse
import com.sonora.i18n.tr
import com.sonora.R

/**
 * Shared building blocks so every screen speaks the same layout
 * language: one header, one search field, one tab strip, one pair of
 * buttons. Screens used to hand-roll each of these with slightly
 * different paddings, weights and caps styles.
 */

/** Standard horizontal page inset. */
val PageInset: Dp = 20.dp

/**
 * Large page title with an optional one-line subtitle and trailing
 * actions (icon buttons). Sits under the status bar.
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val type = LocalSonoraTypography.current
    val colors = LocalSonoraColors.current
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = PageInset, end = PageInset, top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = type.display,
                color = colors.ivory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    style = type.caption,
                    color = colors.ivoryDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            actions()
        }
    }
}

/** 44dp frosted round button, the player's glass circle; used in headers. */
@Composable
fun HeaderIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    val colors = LocalSonoraColors.current
    GlassCircleButton(onClick = onClick, description = description, size = 44.dp, modifier = modifier) {
        Icon(icon, contentDescription = null, tint = tint ?: colors.content, modifier = Modifier.size(22.dp))
    }
}

/**
 * Compact rounded search field with a clear button. 48dp tall, no
 * Material underline; IME search closes the keyboard.
 */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: androidx.compose.ui.focus.FocusRequester? = null,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val focus = LocalFocusManager.current
    Row(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(glassFill())
            .padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = colors.ivoryDim, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(placeholder, style = type.body, color = colors.ivoryFaint, maxLines = 1)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = type.body.copy(color = colors.ivory),
                cursorBrush = SolidColor(colors.ivory),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .let { if (focusRequester != null) it.focusRequester(focusRequester) else it }
                    .semantics { contentDescription = placeholder },
            )
        }
        if (value.isNotEmpty()) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClickLabel = tr(R.string.clear_search)) { onValueChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Close, contentDescription = tr(R.string.clear_search), tint = colors.ivoryDim, modifier = Modifier.size(18.dp))
            }
        } else {
            Spacer(Modifier.width(14.dp))
        }
    }
}

/**
 * Library-style tabs: the glass segmented control (frosted track, the
 * chosen segment lifted in solid content colour), inset to the page.
 */
@Composable
fun <T> PillTabs(
    entries: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = PageInset),
) {
    GlassSegmented(
        options = entries,
        selected = selected,
        label = label,
        onSelect = onSelect,
        modifier = modifier.padding(contentPadding),
    )
}

/**
 * Glass chip showing the current order; tapping opens a sort sheet with
 * every option and a check on the active one. Replaces the old popup
 * menu, which floated as a bare grey list.
 */
@Composable
fun <T> SortMenu(
    entries: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    var open by remember { mutableStateOf(false) }
    Row(
        modifier
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .background(glassFill())
            .clickable(role = Role.Button, onClickLabel = tr(R.string.change_sort)) { tick(); open = true }
            .semantics { contentDescription = tr(R.string.sorted_by, label(selected)) }
            .padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, tint = colors.content, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            label(selected),
            style = type.caption.copy(fontWeight = FontWeight.SemiBold),
            color = colors.content,
            maxLines = 1,
        )
    }
    if (open) {
        GlassSheet(onDismiss = { open = false }) {
            Text(
                tr(R.string.sort_by),
                style = type.headline,
                color = colors.ivory,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            )
            SheetGroup {
                entries.forEachIndexed { index, entry ->
                    if (index > 0) SheetDivider(inset = 18.dp)
                    val active = entry == selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(role = Role.RadioButton) {
                                tick()
                                onSelect(entry)
                                open = false
                            }
                            .semantics { this.selected = active }
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            label(entry),
                            style = type.body.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal),
                            color = if (active) colors.ivory else colors.ivoryDim,
                            modifier = Modifier.weight(1f),
                        )
                        if (active) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

/**
 * Compact transport for lists: a frosted shuffle circle beside a solid
 * play disc, the player's controls in miniature. Saves the full-width
 * Play/Shuffle row that used to push content down.
 */
@Composable
fun PlayShuffleButtons(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalSonoraColors.current
    val tick = rememberTapTick()
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassCircleButton(onClick = { if (enabled) onShuffle() }, description = tr(R.string.shuffle), size = 44.dp) {
            Icon(Icons.Filled.Shuffle, contentDescription = null, tint = colors.content, modifier = Modifier.size(20.dp))
        }
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(colors.content.copy(alpha = if (enabled) 1f else 0.4f))
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = tr(R.string.play)) { tick(); onPlay() }
                .semantics { contentDescription = tr(R.string.play) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = colors.contentInverse, modifier = Modifier.size(26.dp))
        }
    }
}

/** Solid (primary) or tonal pill button with an optional leading icon. */
@Composable
fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    enabled: Boolean = true,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    val fg = if (primary) colors.contentInverse else colors.ivory
    val bg = if (primary) colors.content else glassFill()
    val press = rememberPressScale()
    Row(
        modifier
            .pressScale(press)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(if (enabled) bg else bg.copy(alpha = bg.alpha * 0.4f))
            .clickable(interactionSource = press.interaction, indication = LocalIndication.current, enabled = enabled, role = Role.Button) { tick(); onClick() }
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            label,
            style = type.body.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
        )
    }
}

/** Sentence-case section title with an optional "See all" style action. */
@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = PageInset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = type.title.copy(fontWeight = FontWeight.Bold),
            color = colors.ivory,
            modifier = Modifier.weight(1f),
        )
        if (action != null && onAction != null) {
            Text(
                action,
                style = type.caption.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ivoryDim,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * Empty lists: a glass orb with the icon floating over a soft accent
 * glow, an optional [title], the [message] and an optional action. It
 * drifts in rather than popping, and the orb bobs gently while shown.
 */
@Composable
fun EmptyState(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    title: String? = null,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val motion = com.sonora.theme.rememberMotionEnabled()
    val enter = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (motion) 0f else 1f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        enter.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.85f, stiffness = 260f))
    }
    val bob = if (motion) {
        androidx.compose.animation.core.rememberInfiniteTransition(label = "empty-bob").animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.tween(2600, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "empty-bob-y",
        )
    } else {
        null
    }
    val glow = (LocalGlassTint.current ?: colors.accent)
    Column(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = enter.value.coerceIn(0f, 1f)
                translationY = (1f - enter.value) * 20.dp.toPx()
            }
            .padding(horizontal = 40.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(132.dp)
                .graphicsLayer { translationY = (bob?.value ?: 0f) * 4.dp.toPx() }
                .drawBehind {
                    drawCircle(
                        androidx.compose.ui.graphics.Brush.radialGradient(
                            listOf(glow.copy(alpha = if (colors.isLight) 0.22f else 0.30f), glow.copy(alpha = 0f)),
                        ),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(glassFill())
                    .drawBehind {
                        drawCircle(
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                0f to androidx.compose.ui.graphics.Color.White.copy(alpha = if (colors.isLight) 0.9f else 0.45f),
                                0.5f to androidx.compose.ui.graphics.Color.White.copy(alpha = 0.04f),
                                1f to androidx.compose.ui.graphics.Color.White.copy(alpha = if (colors.isLight) 0.5f else 0.2f),
                            ),
                            radius = size.minDimension / 2f - 0.6.dp.toPx(),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()),
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = colors.ivory, modifier = Modifier.size(32.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        if (title != null) {
            Text(
                title,
                style = type.title,
                color = colors.ivory,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
        }
        Text(
            message,
            style = type.body,
            color = colors.ivoryDim,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            PillButton(label = actionLabel, onClick = onAction)
        }
    }
}
