package com.sonora.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.sonora.theme.LocalSonoraColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild
import kotlin.math.ceil
import kotlin.math.min

/**
 * Live blur source for floating glass: the shell marks its content
 * (backdrop and screens) as the source, and the bars that float over
 * it see whatever scrolls underneath.
 */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * Height of the floating bars over the content, so lists can pad their
 * end and scroll clear of them. Zero where nothing floats.
 */
val LocalChromeInset = compositionLocalOf { 0.dp }

/**
 * Liquid glass, the floating material of the bars and the mini-player.
 *
 * On Android 13 and up it is a real lens: the screen behind is lightly
 * frosted, then bent by a shader along the rim, so content sliding
 * under the bar curves into its edge with a faint prism split, and a
 * touch of extra saturation keeps colours alive through the glass. A
 * thin tint, a bright rim lit from the top left and a soft inner glow
 * finish the slab. Older versions fall back to plain backdrop blur, and
 * without any blur source to an almost opaque tint.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color? = LocalGlassTint.current,
    shadow: Dp = 18.dp,
): Modifier {
    val colors = LocalSonoraColors.current
    val haze = LocalHazeState.current
    val light = colors.isLight
    val base = if (light) Color(0xFFF7F7FA) else Color(0xFF1B1B21)
    val tone = tint?.let { lerp(base, it, if (light) 0.10f else 0.18f) } ?: base
    val shadowed = this.shadow(
        shadow,
        shape,
        ambientColor = Color.Black.copy(alpha = if (light) 0.16f else 0.3f),
        spotColor = Color.Black.copy(alpha = if (light) 0.16f else 0.3f),
    )
    if (haze != null && Build.VERSION.SDK_INT >= 33) {
        val lens = rememberLensShader()
        if (lens != null) return shadowed.lensGlass(haze, lens, shape, tone, light)
    }
    val glass = if (haze != null) {
        Modifier.hazeChild(
            state = haze,
            style = HazeStyle(
                backgroundColor = colors.obsidian,
                tint = HazeTint(tone.copy(alpha = if (light) 0.66f else 0.58f)),
                blurRadius = 26.dp,
                noiseFactor = 0.06f,
            ),
        )
    } else {
        Modifier.background(tone.copy(alpha = 0.94f))
    }
    return shadowed
        .clip(shape)
        .then(glass)
        .drawBehind { drawGlassFinish(shape, light) }
}

/**
 * Rim light and sheen shared by every glass surface: a sheen over the
 * top half, then the rim (see [drawGlassRim]).
 */
fun DrawScope.drawGlassFinish(shape: Shape, light: Boolean, strength: Float = 1f) {
    val sheen = Brush.verticalGradient(
        0f to Color.White.copy(alpha = (if (light) 0.30f else 0.07f) * strength),
        0.5f to Color.Transparent,
    )
    when (val outline = shape.createOutline(size, layoutDirection, this)) {
        is Outline.Rounded -> drawRoundRect(sheen, cornerRadius = CornerRadius(outline.roundRect.topLeftCornerRadius.x))
        else -> drawPath(Path().apply { addOutline(outline) }, sheen)
    }
    drawGlassRim(shape, light, strength)
}

/**
 * The edge of a glass slab: a hairline that is brightest at the top left
 * and bottom right (light from above, caught again where the slab curves
 * away) and a wider, fainter glow just inside it. Drawn over content, so
 * covers and photos that touch the edge sit under the glass rim too.
 */
fun DrawScope.drawGlassRim(shape: Shape, light: Boolean, strength: Float = 1f) {
    val outline = shape.createOutline(size, layoutDirection, this)
    val rim = Brush.linearGradient(
        0f to Color.White.copy(alpha = (if (light) 0.95f else 0.55f) * strength),
        0.38f to Color.White.copy(alpha = (if (light) 0.35f else 0.10f) * strength),
        0.62f to Color.White.copy(alpha = (if (light) 0.30f else 0.06f) * strength),
        1f to Color.White.copy(alpha = (if (light) 0.80f else 0.34f) * strength),
        start = Offset.Zero,
        end = Offset(size.width, size.height),
    )
    val glow = Brush.verticalGradient(
        0f to Color.White.copy(alpha = (if (light) 0.40f else 0.12f) * strength),
        0.5f to Color.Transparent,
        1f to Color.White.copy(alpha = (if (light) 0.25f else 0.07f) * strength),
    )
    val hair = 1.dp.toPx()
    val glowWidth = 3.5.dp.toPx()
    when (outline) {
        is Outline.Rounded -> {
            val r = outline.roundRect.topLeftCornerRadius.x
            inset(glowWidth / 2f) { radius ->
                drawRoundRect(glow, topLeft = radius.first, size = radius.second, cornerRadius = CornerRadius((r - glowWidth / 2f).coerceAtLeast(0f)), style = Stroke(glowWidth))
            }
            inset(hair / 2f) { radius ->
                drawRoundRect(rim, topLeft = radius.first, size = radius.second, cornerRadius = CornerRadius((r - hair / 2f).coerceAtLeast(0f)), style = Stroke(hair))
            }
        }
        else -> {
            val path = Path().apply { addOutline(outline) }
            clipPath(path) {
                drawPath(path, glow, style = Stroke(glowWidth * 2f))
                drawPath(path, rim, style = Stroke(hair * 2f))
            }
        }
    }
}

/**
 * Glass for surfaces that sit inside the scrolling content (cards,
 * fields, round buttons): the frosted fill plus the same rim light and
 * sheen as the floating bars, so everything reads as one material.
 */
@Composable
fun Modifier.glassSurface(shape: Shape, fill: Color = glassFill()): Modifier {
    val light = LocalSonoraColors.current.isLight
    return this
        .clip(shape)
        .background(fill)
        .drawWithContent {
            drawContent()
            drawGlassRim(shape, light, 0.8f)
        }
}

private inline fun DrawScope.inset(by: Float, block: (Pair<Offset, Size>) -> Unit) {
    block(Offset(by, by) to Size(size.width - by * 2f, size.height - by * 2f))
}

@RequiresApi(33)
@Composable
private fun Modifier.lensGlass(haze: HazeState, shader: RuntimeShader, shape: Shape, tone: Color, light: Boolean): Modifier {
    val layer = rememberGraphicsLayer()
    var position by remember { mutableStateOf(Offset.Unspecified) }
    return this
        .onGloballyPositioned { position = it.positionInWindow() }
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val clip = Path().apply { addOutline(outline) }
            val radius = when (outline) {
                is Outline.Rounded -> outline.roundRect.topLeftCornerRadius.x
                else -> min(size.width, size.height) / 2f
            }
            // The rim bends content in from just outside the slab, so the
            // snapshot is taken with a margin around it.
            val pad = ceil(22.dp.toPx())
            shader.setFloatUniform("size", size.width, size.height)
            shader.setFloatUniform("pad", pad)
            shader.setFloatUniform("radius", radius)
            shader.setFloatUniform("depth", min(24.dp.toPx(), min(size.width, size.height) * 0.5f))
            shader.setFloatUniform("amount", 20.dp.toPx())
            shader.setFloatUniform("prism", 0.16f)
            shader.setFloatUniform("vibrance", if (light) 1.25f else 1.4f)
            val frost = 7.dp.toPx()
            layer.renderEffect = RenderEffect.createChainEffect(
                RenderEffect.createRuntimeShaderEffect(shader, "content"),
                RenderEffect.createBlurEffect(frost, frost, Shader.TileMode.CLAMP),
            ).asComposeRenderEffect()
            val wash = tone.copy(alpha = if (light) 0.40f else 0.33f)
            val snap = IntSize(ceil(size.width + pad * 2f).toInt(), ceil(size.height + pad * 2f).toInt())
            onDrawBehind {
                val source = haze.contentLayer
                val origin = haze.positionOnScreen
                val at = position
                clipPath(clip) {
                    if (source != null && at.isSpecified && origin.isSpecified) {
                        layer.topLeft = IntOffset(-pad.toInt(), -pad.toInt())
                        layer.record(snap) {
                            translate(origin.x - at.x + pad, origin.y - at.y + pad) { drawLayer(source) }
                        }
                        drawLayer(layer)
                        drawRect(wash)
                    } else {
                        drawRect(tone.copy(alpha = 0.94f))
                    }
                }
                drawGlassFinish(shape, light)
            }
        }
        .clip(shape)
}

/**
 * One compiled lens per glass surface (each holds its own size uniforms).
 * Null if the shader fails to compile on this GPU, so the glass falls
 * back to plain blur instead of crashing.
 */
@Composable
private fun rememberLensShader(): RuntimeShader? = remember {
    if (Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(LENS_SHADER) }.getOrNull() else null
}

/**
 * The lens: a rounded-rect distance field gives each pixel its depth
 * into the slab. Inside a band along the rim, samples are pushed out
 * along the normal on a circular profile (shallow inside, steep at the
 * very edge), so the backdrop curves into the rim like a thick glass
 * edge. The three channels bend by slightly different amounts for a
 * hint of prism, and the result is lifted in saturation.
 */
private const val LENS_SHADER = """
uniform shader content;
uniform float2 size;
uniform float pad;
uniform float radius;
uniform float depth;
uniform float amount;
uniform float prism;
uniform float vibrance;

float sdRoundRect(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r, r);
    return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0, 0.0))) - r;
}

half4 main(float2 xy) {
    float2 hs = size * 0.5;
    float2 p = xy - pad - hs;
    float d = sdRoundRect(p, hs, radius);
    float into = clamp(-d / depth, 0.0, 1.0);
    float bend = 1.0 - into;
    float k = 1.0 - sqrt(max(1.0 - bend * bend, 0.0));
    float2 g = float2(
        sdRoundRect(p + float2(1.0, 0.0), hs, radius) - sdRoundRect(p - float2(1.0, 0.0), hs, radius),
        sdRoundRect(p + float2(0.0, 1.0), hs, radius) - sdRoundRect(p - float2(0.0, 1.0), hs, radius));
    float2 n = g / max(length(g), 0.0001);
    float2 off = n * k * amount;
    half4 c = content.eval(xy + off);
    if (prism > 0.0) {
        c.r = content.eval(xy + off * (1.0 + prism)).r;
        c.b = content.eval(xy + off * (1.0 - prism)).b;
    }
    half l = dot(c.rgb, half3(0.2126, 0.7152, 0.0722));
    c.rgb = clamp(mix(half3(l), c.rgb, half(vibrance)), half3(0.0), half3(c.a));
    return c;
}
"""
