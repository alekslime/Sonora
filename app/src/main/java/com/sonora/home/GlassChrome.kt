package com.sonora.home

import com.sonora.components.rememberLiquidSpan
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import com.sonora.components.pressScale
import com.sonora.components.rememberPressScale
import androidx.compose.foundation.LocalIndication
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.sonora.components.liquidGlass
import com.sonora.components.rememberTapTick
import com.sonora.theme.LocalSonoraColors
import com.sonora.theme.LocalSonoraTypography
import com.sonora.theme.content

/** Expanded tab capsule and search circle height. */
val TabBarHeight = 62.dp
/** Mini-player pill height. */
val MiniBarHeight = 56.dp
/** Gap between the stacked bars and around them. */
val ChromeGap = 8.dp
private val CollapsedHeight = 54.dp

/** From this width the mini-player sits beside the tabs in one row. */
val ChromeWideWidth = 600.dp
/** The bars never stretch wider than this; they centre on big screens. */
private val ChromeMaxWidth = 960.dp

/**
 * Space the floating bars take above the navigation bar, expanded.
 * [wide] (window at least [ChromeWideWidth] across) keeps everything on
 * one row.
 */
fun chromeHeight(hasMini: Boolean, wide: Boolean = false): Dp =
    TabBarHeight + ChromeGap * 2 + if (hasMini && !wide) MiniBarHeight + ChromeGap else 0.dp

/**
 * The floating glass bars at the foot of every browsing screen: the
 * mini-player pill over a tab capsule with a separate search circle.
 * Scrolling down collapses everything into one row (current tab, the
 * mini-player, search); scrolling back up or tapping the tab circle
 * opens it again. One layout interpolates between the two arrangements,
 * so each piece glides to its new place instead of crossfading copies.
 */
@Composable
fun GlassChrome(
    selected: HomeTab,
    onSelect: (HomeTab) -> Unit,
    onSearch: () -> Unit,
    collapsed: Boolean,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    mini: (@Composable (Modifier) -> Unit)? = null,
) {
    val p by animateFloatAsState(
        targetValue = if (collapsed) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "chrome-collapse",
    )
    val tabShape = CircleShape
    Layout(
        modifier = modifier.padding(horizontal = 16.dp, vertical = ChromeGap),
        content = {
            Box(
                Modifier
                    .liquidGlass(tabShape)
                    .fillMaxSize(),
            ) {
                // Full tab row fades out as the capsule shrinks to a circle
                // that shows only the current tab.
                if (p < 0.98f) {
                    TabRow(
                        selected = selected,
                        onSelect = onSelect,
                        modifier = Modifier.graphicsLayer { alpha = (1f - p * 1.8f).coerceIn(0f, 1f) },
                        enabled = p < 0.5f,
                    )
                }
                if (p > 0.02f) {
                    CurrentTabButton(
                        tab = selected,
                        onClick = onExpand,
                        modifier = Modifier.graphicsLayer { alpha = ((p - 0.45f) * 1.8f).coerceIn(0f, 1f) },
                        enabled = p >= 0.5f,
                    )
                }
            }
            SearchCircle(onSearch)
            mini?.invoke(Modifier)
        },
    ) { measurables, constraints ->
        val full = constraints.maxWidth
        val wide = full >= (ChromeWideWidth - 32.dp).roundToPx()
        // Tabs alone stay a comfortable capsule; with the mini-player the
        // row may grow, up to a cap.
        val cap = if (wide && measurables.size <= 2) 560.dp else ChromeMaxWidth
        val w = minOf(full, cap.roundToPx())
        val left = (full - w) / 2
        val gap = ChromeGap.roundToPx()
        val tabH = lerp(TabBarHeight.toPx(), CollapsedHeight.toPx(), p).toInt()
        val miniH = lerp(MiniBarHeight.toPx(), CollapsedHeight.toPx(), p).toInt()
        val hasMini = measurables.size > 2
        val searchW = tabH
        // Wide: tabs, mini-player and search share one row.
        val oneRow = wide && hasMini
        val tabExpandedW = if (oneRow) minOf(420.dp.roundToPx(), (w - searchW - gap * 2) / 2) else w - searchW - gap
        // Expanded: capsule fills the row beside search. Collapsed: a circle.
        val tabW = lerp(tabExpandedW.toFloat(), tabH.toFloat(), p).toInt()
        val search = measurables[1].measure(Constraints.fixed(searchW, tabH))
        val tabs = measurables[0].measure(Constraints.fixed(tabW, tabH))
        // Mini: full width on its own row, or squeezed between the circles.
        val miniExpandedW = if (oneRow) w - tabExpandedW - searchW - gap * 2 else w
        val miniCollapsedW = w - tabH * 2 - gap * 2
        val miniW = lerp(miniExpandedW.toFloat(), miniCollapsedW.toFloat(), p).toInt().coerceAtLeast(0)
        val miniP = if (hasMini) measurables[2].measure(Constraints.fixed(miniW, miniH)) else null
        val expandedH = tabH + if (hasMini && !oneRow) miniH + gap else 0
        val height = lerp(expandedH.toFloat(), tabH.toFloat(), p).toInt()
        layout(full, height) {
            val rowY = height - tabH
            tabs.place(left, rowY)
            search.place(left + w - searchW, rowY)
            if (miniP != null) {
                val inRow = (rowY + (tabH - miniH) / 2).toFloat()
                val x0 = if (oneRow) (tabExpandedW + gap).toFloat() else 0f
                val y0 = if (oneRow) inRow else 0f
                val x = lerp(x0, (tabH + gap).toFloat(), p).toInt()
                val y = lerp(y0, inRow, p).toInt()
                miniP.place(left + x, y)
            }
        }
    }
}

@Composable
private fun TabRow(
    selected: HomeTab,
    onSelect: (HomeTab) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSonoraColors.current
    val type = LocalSonoraTypography.current
    val tick = rememberTapTick()
    val span = rememberLiquidSpan(HomeTab.entries.indexOf(selected), HomeTab.entries.size)
    val light = colors.isLight
    val bead = colors.content.copy(alpha = if (light) 0.07f else 0.12f)
    val sheen = Color.White.copy(alpha = if (light) 0.55f else 0.12f)
    val rimHi = Color.White.copy(alpha = if (light) 0.95f else 0.42f)
    val rimLo = Color.White.copy(alpha = if (light) 0.30f else 0.06f)
    Row(
        modifier
            .fillMaxSize()
            .padding(4.dp)
            // One glass bead slides under the tabs, stretching between them.
            .drawBehind {
                val x = span.start * size.width
                val w = (span.end - span.start) * size.width
                val r = CornerRadius(size.height / 2f)
                drawRoundRect(bead, Offset(x, 0f), Size(w, size.height), r)
                drawRoundRect(
                    Brush.verticalGradient(0f to sheen, 0.5f to Color.Transparent),
                    Offset(x, 0f),
                    Size(w, size.height),
                    r,
                )
                // The bead is a droplet of glass in the glass: its own rim,
                // lit from the top left like the bar around it.
                val hair = 1.dp.toPx()
                drawRoundRect(
                    Brush.linearGradient(
                        0f to rimHi,
                        0.45f to rimLo,
                        0.6f to rimLo,
                        1f to rimHi.copy(alpha = rimHi.alpha * 0.7f),
                        start = Offset(x, 0f),
                        end = Offset(x + w, size.height),
                    ),
                    Offset(x + hair / 2f, hair / 2f),
                    Size(w - hair, size.height - hair),
                    CornerRadius(size.height / 2f - hair / 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(hair),
                )
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeTab.entries.forEach { tab ->
            val active = tab == selected
            val tint by animateColorAsState(
                if (active) colors.accent else colors.content,
                animationSpec = tween(180),
                label = "tab-tint",
            )
            val iconScale by animateFloatAsState(
                if (active) 1f else 0.9f,
                animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
                label = "tab-icon",
            )
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .clickable(enabled = enabled, role = Role.Tab, onClickLabel = tab.label) { tick(); onSelect(tab) }
                    .semantics {
                        contentDescription = "${tab.label} tab"
                        this.selected = active
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    if (active) tab.icon else tab.iconIdle,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        },
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    tab.label,
                    style = type.tabLabel.copy(
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}

@Composable
private fun CurrentTabButton(
    tab: HomeTab,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSonoraColors.current
    val tick = rememberTapTick()
    Box(
        modifier
            .fillMaxSize()
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Show tabs") { tick(); onClick() }
            .semantics { contentDescription = "${tab.label} tab. Show tabs" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(tab.icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun SearchCircle(onClick: () -> Unit) {
    val colors = LocalSonoraColors.current
    val tick = rememberTapTick()
    val press = rememberPressScale(0.9f)
    Box(
        Modifier
            .pressScale(press)
            .liquidGlass(CircleShape)
            .fillMaxSize()
            .clickable(interactionSource = press.interaction, indication = LocalIndication.current, role = Role.Button, onClickLabel = "Search") { tick(); onClick() }
            .semantics { contentDescription = "Search library" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = colors.content, modifier = Modifier.size(26.dp))
    }
}
