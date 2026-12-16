/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.settings.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.RenderEffect as ComposeRenderEffect

/**
 * Captures the background layer behind floating glass components (modeled on Miuix LayerBackdrop).
 */
@Stable
class HyperBackdropState(
    val graphicsLayer: GraphicsLayer,
) {
    var coordinates: LayoutCoordinates? by mutableStateOf(null)
}

@Composable
fun rememberHyperBackdropState(): HyperBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { HyperBackdropState(layer) }
}

fun Modifier.hyperBackdropSource(
    state: HyperBackdropState,
    backgroundColor: Color = Color.Unspecified,
    redrawSignal: () -> Int = { 0 },
): Modifier =
    this
        .onGloballyPositioned { state.coordinates = it }
        .drawWithContent {
            @Suppress("UNUSED_VARIABLE")
            val trigger = redrawSignal()
            state.graphicsLayer.record {
                if (backgroundColor != Color.Unspecified) {
                    drawRect(backgroundColor)
                }
                this@drawWithContent.drawContent()
            }
            drawLayer(state.graphicsLayer)
        }

/**
 * Port of Miuix's GLASS_COLOR_BLEND_SHADER + capsule-edge refraction & rim lighting.
 * Implements the exact 3-layer blend modes used by GlassMaterials.PuredThinGlassLight / Dark:
 * - Light: PlusDarker(0x05000000) -> SoftLight(0x99FFFFFF) -> HardLight(0x66FFFFFF)
 * - Dark:  PlusDarker(0x1A000000) -> Luminosity(0x66565656) -> Overlay(0x993F3F3F)
 */
private const val MIUIX_GLASS_AGSL = """
uniform shader child;
uniform float2 in_size;
uniform float in_radius;
uniform float4 in_blend0;
uniform float4 in_blend1;
uniform float4 in_blend2;
uniform float4 in_blendMode;
uniform float in_isDark;

const float3 kLumWeights = float3(0.3, 0.59, 0.11);

float lumOf(float3 c) {
    return dot(c, kLumWeights);
}

float3 clipColor(float3 c) {
    float l = lumOf(c);
    float n = min(min(c.r, c.g), c.b);
    float x = max(max(c.r, c.g), c.b);
    if (n < 0.0) c = l + (c - l) * l / max(l - n, 0.0001);
    if (x > 1.0) c = l + (c - l) * (1.0 - l) / max(x - l, 0.0001);
    return c;
}

float3 setLum(float3 c, float l) {
    return clipColor(c + (l - lumOf(c)));
}

float softLightChannel(float d, float s) {
    float dd = (d <= 0.25) ? ((16.0 * d - 12.0) * d + 4.0) * d : sqrt(d);
    return (s <= 0.5)
        ? d - (1.0 - 2.0 * s) * d * (1.0 - d)
        : d + (2.0 * s - 1.0) * (dd - d);
}

float3 blendLayer(float3 d, float4 layer, float mode) {
    float3 s = layer.rgb;
    float a = layer.a;
    int m = int(mode + 0.5);
    float3 b;
    if (m == 1) {
        // PlusDarker
        return clamp(d - a * (1.0 - s), 0.0, 1.0);
    } else if (m == 2) {
        // PlusLighter
        return clamp(d + a * s, 0.0, 1.0);
    } else if (m == 3) {
        // SoftLight
        b = float3(
            softLightChannel(d.r, s.r),
            softLightChannel(d.g, s.g),
            softLightChannel(d.b, s.b)
        );
    } else if (m == 4) {
        // HardLight
        b = mix(1.0 - 2.0 * (1.0 - s) * (1.0 - d), 2.0 * s * d, step(s, float3(0.5)));
    } else if (m == 5) {
        // Overlay
        b = mix(1.0 - 2.0 * (1.0 - d) * (1.0 - s), 2.0 * d * s, step(d, float3(0.5)));
    } else if (m == 6) {
        // Luminosity
        b = setLum(d, lumOf(s));
    } else {
        b = s;
    }
    return clamp(mix(d, b, a), 0.0, 1.0);
}

float sdRoundRect(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float2 sdfNormal(float2 p, float2 halfSize, float r) {
    const float eps = 1.0;
    float dx = sdRoundRect(p + float2(eps, 0.0), halfSize, r) - sdRoundRect(p - float2(eps, 0.0), halfSize, r);
    float dy = sdRoundRect(p + float2(0.0, eps), halfSize, r) - sdRoundRect(p - float2(0.0, eps), halfSize, r);
    return normalize(float2(dx, dy) + float2(0.0001));
}

half4 main(float2 fragCoord) {
    float2 halfSize = in_size * 0.5;
    float2 p = fragCoord - halfSize;
    float r = min(in_radius, min(halfSize.x, halfSize.y));
    float2 sampleCoord = fragCoord;
    float distIn = 999.0;
    float2 n = float2(0.0, 1.0);

    if (r > 0.5) {
        distIn = max(-sdRoundRect(p, halfSize, r), 0.0);
        // Subtle liquid-glass refraction near the rounded capsule boundary
        float edgeWidth = min(18.0, r * 0.55);
        float edgeFactor = 1.0 - smoothstep(0.0, edgeWidth, distIn);
        n = sdfNormal(p, halfSize, r);
        sampleCoord = clamp(fragCoord - n * (edgeFactor * edgeFactor * 8.0), float2(0.5), in_size - float2(0.5));
    }

    half4 src = child.eval(sampleCoord);
    float a = float(src.a);
    float3 d = (a > 0.004) ? clamp(float3(src.rgb) / a, 0.0, 1.0) : ((in_isDark > 0.5) ? float3(0.12) : float3(0.97));

    // Exact Miuix PuredThinGlass 3-layer colour blend
    d = blendLayer(d, in_blend0, in_blendMode.x);
    if (in_blendMode.w > 1.5) d = blendLayer(d, in_blend1, in_blendMode.y);
    if (in_blendMode.w > 2.5) d = blendLayer(d, in_blend2, in_blendMode.z);

    // Specular edge rim lighting (capsule/rounded glass only; flat top bars stay uniform edge-to-edge)
    if (r > 0.5) {
        float rimBand = 1.0 - smoothstep(0.0, 2.5, distIn);
        float lightDot = dot(n, normalize(float2(-0.5, -0.86)));
        float rimLight = max(lightDot, 0.0) * rimBand * ((in_isDark > 0.5) ? 0.28 : 0.45)
                       + max(-lightDot, 0.0) * rimBand * 0.10;
        d = clamp(d + float3(rimLight), 0.0, 1.0);
    }

    return half4(half3(d), half(1.0));
}
"""

private fun RuntimeShader.setColorUniform(name: String, color: Color) {
    setFloatUniform(name, color.red, color.green, color.blue, color.alpha)
}

/**
 * Builds the exact Miuix PuredThinGlass RenderEffect (20dp blur + 3-layer AGSL blend + rim).
 */
fun createMiuixGlassRenderEffect(
    widthPx: Float,
    heightPx: Float,
    blurRadiusPx: Float,
    isDark: Boolean,
    cornerRadiusPx: Float = heightPx * 0.5f,
): ComposeRenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    if (widthPx <= 1f || heightPx <= 1f) return null
    return try {
        val blurEffect = RenderEffect.createBlurEffect(
            blurRadiusPx,
            blurRadiusPx,
            Shader.TileMode.CLAMP,
        )
        val shader = RuntimeShader(MIUIX_GLASS_AGSL).apply {
            setFloatUniform("in_size", widthPx, heightPx)
            setFloatUniform("in_radius", cornerRadiusPx)
            setFloatUniform("in_isDark", if (isDark) 1f else 0f)
            if (isDark) {
                // GlassMaterials.PuredThinGlassDark
                setColorUniform("in_blend0", Color(0x1A000000)) // PlusDarker (1)
                setColorUniform("in_blend1", Color(0x66565656)) // Luminosity (6)
                setColorUniform("in_blend2", Color(0x993F3F3F)) // Overlay (5)
                setFloatUniform("in_blendMode", 1f, 6f, 5f, 3f)
            } else {
                // GlassMaterials.PuredThinGlassLight
                setColorUniform("in_blend0", Color(0x05000000)) // PlusDarker (1)
                setColorUniform("in_blend1", Color(0x99FFFFFF)) // SoftLight (3)
                setColorUniform("in_blend2", Color(0x66FFFFFF)) // HardLight (4)
                setFloatUniform("in_blendMode", 1f, 3f, 4f, 3f)
            }
        }
        val glassEffect = RenderEffect.createRuntimeShaderEffect(shader, "child")
        RenderEffect.createChainEffect(glassEffect, blurEffect).asComposeRenderEffect()
    } catch (_: Throwable) {
        try {
            RenderEffect.createBlurEffect(
                blurRadiusPx,
                blurRadiusPx,
                Shader.TileMode.CLAMP,
            ).asComposeRenderEffect()
        } catch (_: Throwable) {
            null
        }
    }
}

private const val TOP_BAR_FADE_AGSL = """
uniform shader child;
uniform float in_height;
uniform float in_fadeStart;
uniform float in_fadeEnd;

half4 main(float2 fragCoord) {
    half4 color = child.eval(fragCoord);
    float t = clamp(fragCoord.y / max(in_height, 1.0), 0.0, 1.0);
    float span = max(in_fadeEnd - in_fadeStart, 0.001);
    float u = clamp((t - in_fadeStart) / span, 0.0, 1.0);
    float fade = 1.0 - u * u * u * (u * (u * 6.0 - 15.0) + 10.0);
    return half4(float4(color) * fade);
}
"""

fun createTopBarProgressiveBlurEffect(
    heightPx: Float,
    blurRadiusPx: Float,
    fadeStart: Float = 0.45f,
    fadeEnd: Float = 1.0f,
): ComposeRenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    if (heightPx <= 1f || blurRadiusPx <= 0.5f) return null
    return try {
        val blurEffect = RenderEffect.createBlurEffect(
            blurRadiusPx,
            blurRadiusPx,
            Shader.TileMode.CLAMP,
        )
        val fadeShader = RuntimeShader(TOP_BAR_FADE_AGSL).apply {
            setFloatUniform("in_height", heightPx)
            setFloatUniform("in_fadeStart", fadeStart)
            setFloatUniform("in_fadeEnd", fadeEnd)
        }
        val fadeEffect = RenderEffect.createRuntimeShaderEffect(fadeShader, "child")
        RenderEffect.createChainEffect(fadeEffect, blurEffect).asComposeRenderEffect()
    } catch (_: Throwable) {
        try {
            RenderEffect.createBlurEffect(
                blurRadiusPx,
                blurRadiusPx,
                Shader.TileMode.CLAMP,
            ).asComposeRenderEffect()
        } catch (_: Throwable) {
            null
        }
    }
}

/**
 * Port of Miuix AboutPage's 3-layer logo text blend shader:
 * - Dark:  ColorDodge(0xE6A1A1A1) -> LinearLight(0x4DE6E6E6) -> Lab(0xFF1AF500)
 * - Light: ColorBurn(0xCC4A4A4A)  -> LinearLight(0xFF4F4F4F) -> Lab(0xFF1AF200)
 */
private const val ABOUT_LOGO_BLEND_AGSL = """
uniform shader child;
uniform float in_isDark;

float blendColorBurnCh(float base, float blend) {
    return (blend <= 0.0) ? 0.0 : max(1.0 - ((1.0 - base) / blend), 0.0);
}

float3 blendColorBurn(float3 base, float3 blend, float opacity) {
    float3 res = float3(
        blendColorBurnCh(base.r, blend.r),
        blendColorBurnCh(base.g, blend.g),
        blendColorBurnCh(base.b, blend.b)
    );
    return res * opacity + base * (1.0 - opacity);
}

float blendColorDodgeCh(float base, float blend) {
    return (blend >= 1.0) ? 1.0 : min(base / (1.0 - blend), 1.0);
}

float3 blendColorDodge(float3 base, float3 blend, float opacity) {
    float3 res = float3(
        blendColorDodgeCh(base.r, blend.r),
        blendColorDodgeCh(base.g, blend.g),
        blendColorDodgeCh(base.b, blend.b)
    );
    return res * opacity + base * (1.0 - opacity);
}

float blendLinearLightCh(float base, float blend) {
    return (blend < 0.5)
        ? max(base + 2.0 * blend - 1.0, 0.0)
        : min(base + 2.0 * (blend - 0.5), 1.0);
}

float3 blendLinearLight(float3 base, float3 blend, float opacity) {
    float3 res = float3(
        blendLinearLightCh(base.r, blend.r),
        blendLinearLightCh(base.g, blend.g),
        blendLinearLightCh(base.b, blend.b)
    );
    return res * opacity + base * (1.0 - opacity);
}

float3 rgb2xyz(float3 c) {
    c.r = c.r > 0.04045 ? pow((c.r + 0.055) / 1.055, 2.4) : c.r / 12.92;
    c.g = c.g > 0.04045 ? pow((c.g + 0.055) / 1.055, 2.4) : c.g / 12.92;
    c.b = c.b > 0.04045 ? pow((c.b + 0.055) / 1.055, 2.4) : c.b / 12.92;
    c *= 100.0;
    return float3(
        c.r * 0.4124 + c.g * 0.3576 + c.b * 0.1805,
        c.r * 0.2126 + c.g * 0.7152 + c.b * 0.0722,
        c.r * 0.0193 + c.g * 0.1192 + c.b * 0.9505
    );
}

float3 xyz2lab(float3 c) {
    float3 w = float3(95.047, 100.0, 108.883);
    c /= w;
    c.x = c.x > 0.008856 ? pow(c.x, 1.0 / 3.0) : 7.787 * c.x + 16.0 / 116.0;
    c.y = c.y > 0.008856 ? pow(c.y, 1.0 / 3.0) : 7.787 * c.y + 16.0 / 116.0;
    c.z = c.z > 0.008856 ? pow(c.z, 1.0 / 3.0) : 7.787 * c.z + 16.0 / 116.0;
    return float3(116.0 * c.y - 16.0, 500.0 * (c.x - c.y), 200.0 * (c.y - c.z));
}

float3 lab2xyz(float3 lab) {
    float y = (lab.x + 16.0) / 116.0;
    float x = lab.y / 500.0 + y;
    float z = y - lab.z / 200.0;
    y = pow(y, 3.0) > 0.008856 ? pow(y, 3.0) : (y - 16.0 / 116.0) / 7.787;
    x = pow(x, 3.0) > 0.008856 ? pow(x, 3.0) : (x - 16.0 / 116.0) / 7.787;
    z = pow(z, 3.0) > 0.008856 ? pow(z, 3.0) : (z - 16.0 / 116.0) / 7.787;
    float3 w = float3(95.047, 100.0, 108.883);
    return float3(x * w.x, y * w.y, z * w.z);
}

float3 xyz2rgb(float3 xyz) {
    xyz /= 100.0;
    float r = xyz.x *  3.2406 + xyz.y * -1.5372 + xyz.z * -0.4986;
    float g = xyz.x * -0.9689 + xyz.y *  1.8758 + xyz.z *  0.0415;
    float b = xyz.x *  0.0557 + xyz.y * -0.2040 + xyz.z *  1.0570;
    r = r > 0.0031308 ? 1.055 * pow(r, 1.0 / 2.4) - 0.055 : 12.92 * r;
    g = g > 0.0031308 ? 1.055 * pow(g, 1.0 / 2.4) - 0.055 : 12.92 * g;
    b = b > 0.0031308 ? 1.055 * pow(b, 1.0 / 2.4) - 0.055 : 12.92 * b;
    return float3(clamp(r, 0.0, 1.0), clamp(g, 0.0, 1.0), clamp(b, 0.0, 1.0));
}

float3 applyLabRange(float3 rgb, float m, float n) {
    float3 lab = xyz2lab(rgb2xyz(rgb));
    lab.r = (n - m) * lab.r + m * 100.0;
    return xyz2rgb(lab2xyz(lab));
}

half4 main(float2 fragCoord) {
    half4 src = child.eval(fragCoord);
    float a = float(src.a);
    float3 c = (a > 0.004)
        ? clamp(float3(src.rgb) / a, 0.0, 1.0)
        : ((in_isDark > 0.5) ? float3(0.08) : float3(0.95));

    if (in_isDark > 0.5) {
        // ColorDodge(0xE6A1A1A1) -> LinearLight(0x4DE6E6E6) -> Lab(0xFF1AF500)
        c = blendColorDodge(c, float3(0.63137), 0.90196);
        c = blendLinearLight(c, float3(0.90196), 0.30196);
        c = applyLabRange(c, 0.10196, 0.96078);
    } else {
        // ColorBurn(0xCC4A4A4A) -> LinearLight(0xFF4F4F4F) -> Lab(0xFF1AF200)
        c = blendColorBurn(c, float3(0.29020), 0.80000);
        c = blendLinearLight(c, float3(0.30980), 1.00000);
        c = applyLabRange(c, 0.10196, 0.94902);
    }

    return half4(half3(clamp(c, 0.0, 1.0)), half(1.0));
}
"""

fun createAboutLogoBlendRenderEffect(
    blurRadiusPx: Float,
    isDark: Boolean,
): ComposeRenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    if (blurRadiusPx <= 0.5f) return null
    return try {
        val blurEffect = RenderEffect.createBlurEffect(
            blurRadiusPx,
            blurRadiusPx,
            Shader.TileMode.CLAMP,
        )
        val shader = RuntimeShader(ABOUT_LOGO_BLEND_AGSL).apply {
            setFloatUniform("in_isDark", if (isDark) 1f else 0f)
        }
        val blendEffect = RenderEffect.createRuntimeShaderEffect(shader, "child")
        RenderEffect.createChainEffect(blendEffect, blurEffect).asComposeRenderEffect()
    } catch (_: Throwable) {
        null
    }
}

/**
 * Applies Miuix AboutPage's foreground blur + ColorDodge/ColorBurn + LinearLight + Lab blend
 * masked to the composable's glyph alpha via [BlendMode.DstIn].
 */
@Composable
fun Modifier.hyperAboutTextBlend(
    backdrop: HyperBackdropState,
    isDark: Boolean,
    redrawSignal: () -> Int,
    blurRadius: Dp = 28.dp,
    enabled: Boolean = true,
): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    val density = LocalDensity.current
    val blurRadiusPx = with(density) { blurRadius.toPx() }
    val renderEffect = remember(blurRadiusPx, isDark) {
        createAboutLogoBlendRenderEffect(blurRadiusPx = blurRadiusPx, isDark = isDark)
    } ?: return this

    val backdropLayer = rememberGraphicsLayer()
    val maskLayer = rememberGraphicsLayer()
    var textCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    return this
        .onGloballyPositioned { textCoords = it }
        .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }
        .drawWithContent {
            @Suppress("UNUSED_VARIABLE")
            val trigger = redrawSignal()
            val srcCoords = backdrop.coordinates?.takeIf { it.isAttached } ?: run {
                drawContent()
                return@drawWithContent
            }
            val dstCoords = textCoords?.takeIf { it.isAttached } ?: run {
                drawContent()
                return@drawWithContent
            }
            val offset = dstCoords.positionInWindow() - srcCoords.positionInWindow()
            backdropLayer.renderEffect = renderEffect
            backdropLayer.clip = true
            backdropLayer.record {
                withTransform({
                    translate(left = -offset.x, top = -offset.y)
                }) {
                    drawLayer(backdrop.graphicsLayer)
                }
            }
            drawLayer(backdropLayer)

            maskLayer.blendMode = BlendMode.DstIn
            maskLayer.record {
                this@drawWithContent.drawContent()
            }
            drawLayer(maskLayer)
        }
}
