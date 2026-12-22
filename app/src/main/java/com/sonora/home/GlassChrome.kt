package com.sonora.home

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

/** Space the floating bars take above the navigation bar, expanded. */
fun chromeHeight(hasMini: Boolean): Dp =
    TabBarHeight + ChromeGap * 2 + if (hasMini) MiniBarHeight + ChromeGap else 0.dp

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
        val w = constraints.maxWidth
        val gap = ChromeGap.roundToPx()
        val tabH = lerp(TabBarHeight.toPx(), CollapsedHeight.toPx(), p).toInt()
        val miniH = lerp(MiniBarHeight.toPx(), CollapsedHeight.toPx(), p).toInt()
        val hasMini = measurables.size > 2
        val searchW = tabH
        // Expanded: capsule fills the row beside search. Collapsed: a circle.
        val tabW = lerp((w - searchW - gap).toFloat(), tabH.toFloat(), p).toInt()
        val search = measurables[1].measure(Constraints.fixed(searchW, tabH))
        val tabs = measurables[0].measure(Constraints.fixed(tabW, tabH))
        // Mini: full width on its own row, or squeezed between the circles.
        val miniExpandedW = w
        val miniCollapsedW = w - tabH * 2 - gap * 2
        val miniW = lerp(miniExpandedW.toFloat(), miniCollapsedW.toFloat(), p).toInt().coerceAtLeast(0)
        val miniP = if (hasMini) measurables[2].measure(Constraints.fixed(miniW, miniH)) else null
        val expandedH = tabH + if (hasMini) miniH + gap else 0
        val height = lerp(expandedH.toFloat(), tabH.toFloat(), p).toInt()
        layout(w, height) {
            val rowY = height - tabH
            tabs.place(0, rowY)
            search.place(w - searchW, rowY)
            if (miniP != null) {
                val x = lerp(0f, (tabH + gap).toFloat(), p).toInt()
                val y = lerp(0f, (rowY + (tabH - miniH) / 2).toFloat(), p).toInt()
                miniP.place(x, y)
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
    Row(
        modifier
            .fillMaxSize()
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HomeTab.entries.forEach { tab ->
            val active = tab == selected
            val tint = if (active) colors.accent else colors.content
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        if (active) colors.content.copy(alpha = if (colors.isLight) 0.07f else 0.12f) else Color.Transparent,
                    )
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
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    tab.label,
                    style = type.caption.copy(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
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
    Box(
        Modifier
            .liquidGlass(CircleShape)
            .fillMaxSize()
            .clickable(role = Role.Button, onClickLabel = "Search") { tick(); onClick() }
            .semantics { contentDescription = "Search library" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = colors.content, modifier = Modifier.size(26.dp))
    }
}
