package com.android.internal.penguin.glass;

import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.view.View;

import java.lang.reflect.Method;
import java.util.function.BiConsumer;

public final class LiquidGlass {

    private static final String SHADER = ""
            + "uniform shader content;\n"
            + "uniform float4 shape;\n"
            + "uniform float radius;\n"
            + "uniform float refractionHeight;\n"
            + "uniform float refractionAmount;\n"
            + "uniform float dispersion;\n"
            + "uniform float saturation;\n"
            + "uniform float rim;\n"
            + "uniform float innerShadow;\n"
            + "uniform float innerShadowWidth;\n"
            + "layout(color) uniform half4 tint;\n"
            + "\n"
            + "float sdf(float2 p, float2 b, float r) {\n"
            + "  float2 q = abs(p) - b + r;\n"
            + "  return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;\n"
            + "}\n"
            + "\n"
            + "float2 sdfNormal(float2 p, float2 b, float r) {\n"
            + "  float2 w = abs(p) - (b - r);\n"
            + "  float2 s = float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);\n"
            + "  float2 q = max(w, 0.0);\n"
            + "  float l = length(q);\n"
            + "  if (max(w.x, w.y) > 0.0 && l > 0.0) return s * q / l;\n"
            + "  return s * (w.x > w.y ? float2(1.0, 0.0) : float2(0.0, 1.0));\n"
            + "}\n"
            + "\n"
            + "half4 main(float2 coord) {\n"
            + "  float2 center = (shape.xy + shape.zw) * 0.5;\n"
            + "  float2 halfSize = (shape.zw - shape.xy) * 0.5;\n"
            + "  float2 p = coord - center;\n"
            + "  float d = sdf(p, halfSize, radius);\n"
            + "  if (d > 1.0) return half4(0.0);\n"
            + "  float lensRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));\n"
            + "  float2 n = sdfNormal(p, halfSize, lensRadius);\n"
            + "  float depth = 1.0 - clamp(-d / refractionHeight, 0.0, 1.0);\n"
            + "  float dome = 1.0 - sqrt(1.0 - depth * depth);\n"
            + "  float barrel = clamp(refractionAmount / 24.0, 0.0, 1.0) * 0.022 * (1.0 - depth);\n"
            + "  float2 sampleCoord = coord - n * dome * refractionAmount - p * barrel;\n"
            + "  half4 color;\n"
            + "  if (dispersion > 0.0) {\n"
            + "    float2 spread = n * dome * (0.65 + 0.35 * depth) * dispersion * 0.38;\n"
            + "    half4 g = content.eval(sampleCoord);\n"
            + "    color = half4(content.eval(sampleCoord + spread).r, g.g,\n"
            + "        content.eval(sampleCoord - spread).b, g.a);\n"
            + "  } else {\n"
            + "    color = content.eval(sampleCoord);\n"
            + "  }\n"
            + "  half lum = dot(color.rgb, half3(0.2126, 0.7152, 0.0722));\n"
            + "  color.rgb = clamp(mix(half3(lum), color.rgb, saturation), 0.0, 1.0);\n"
            + "  color.rgb = mix(color.rgb, tint.rgb, tint.a);\n"
            + "  float outerRim = 1.0 - smoothstep(0.0, 1.8, -d);\n"
            + "  float fresnel = pow(depth, 3.0);\n"
            + "  float keyDot = max(dot(n, float2(-0.5215, -0.8532)), 0.0);\n"
            + "  float bounceDot = max(dot(n, float2(0.5215, 0.8532)), 0.0);\n"
            + "  float topGleam = pow(keyDot, 1.6) * 0.52 + keyDot * 0.14;\n"
            + "  float bottomCaustic = pow(bounceDot, 2.0) * 0.20;\n"
            + "  float spec = outerRim * (0.10 + topGleam + bottomCaustic)\n"
            + "      + fresnel * (0.08 * keyDot + 0.03 * bounceDot);\n"
            + "  color.rgb += half3(spec * rim);\n"
            + "  float inset = 1.0 - smoothstep(0.0, max(innerShadowWidth, 0.001), -d);\n"
            + "  color.rgb *= 1.0 - innerShadow * inset * inset;\n"
            + "  float alpha = 1.0 - smoothstep(-0.75, 0.75, d);\n"
            + "  return half4(clamp(color.rgb, 0.0, 1.0), 1.0) * alpha;\n"
            + "}\n";

    private static final Method sViewSetBackdrop;
    private static final Method sNodeSetBackdrop;
    private static volatile BiConsumer<View, RenderEffect> sViewSetBackdropBridge;
    private static volatile BiConsumer<RenderNode, RenderEffect> sNodeSetBackdropBridge;

    static void initBridge(
            BiConsumer<View, RenderEffect> viewSetBackdrop,
            BiConsumer<RenderNode, RenderEffect> nodeSetBackdrop) {
        sViewSetBackdropBridge = viewSetBackdrop;
        sNodeSetBackdropBridge = nodeSetBackdrop;
    }

    static {
        Method viewMethod = null;
        try {
            viewMethod = View.class.getMethod("setBackdropRenderEffect", RenderEffect.class);
        } catch (ReflectiveOperationException ignored) {
        }
        sViewSetBackdrop = viewMethod;

        Method nodeMethod = null;
        try {
            nodeMethod = RenderNode.class.getMethod("setBackdropRenderEffect", RenderEffect.class);
        } catch (ReflectiveOperationException ignored) {
        }
        sNodeSetBackdrop = nodeMethod;
    }

    private final RuntimeShader mShader = new RuntimeShader(SHADER);
    private RenderEffect mCachedEffect;
    private boolean mDirty = true;
    private float mLeft = Float.NaN;
    private float mTop = Float.NaN;
    private float mRight = Float.NaN;
    private float mBottom = Float.NaN;
    private float mRadius = Float.NaN;
    private float mRefractionHeight = Float.NaN;
    private float mRefractionAmount = Float.NaN;
    private float mDispersion = Float.NaN;
    private float mSaturation = Float.NaN;
    private float mRim = Float.NaN;
    private int mTint;
    private boolean mTintSet;
    private float mInnerShadowWidth = 1f;
    private float mInnerShadow;

    {
        mShader.setFloatUniform("innerShadow", 0f);
        mShader.setFloatUniform("innerShadowWidth", 1f);
    }

    public LiquidGlass setInnerShadow(float width, float strength) {
        float w = Math.max(width, 0.001f);
        if (w != mInnerShadowWidth || strength != mInnerShadow) {
            mInnerShadowWidth = w;
            mInnerShadow = strength;
            mShader.setFloatUniform("innerShadowWidth", w);
            mShader.setFloatUniform("innerShadow", strength);
            mDirty = true;
        }
        return this;
    }

    private float mBlurRadius;

    public static final int TINT_LIGHT = 0x99F2F2F7;
    public static final int TINT_DARK = 0x991C1C1E;

    public LiquidGlass setShape(float left, float top, float right, float bottom, float radius) {
        if (left != mLeft || top != mTop || right != mRight || bottom != mBottom
                || radius != mRadius) {
            mLeft = left;
            mTop = top;
            mRight = right;
            mBottom = bottom;
            mRadius = radius;
            mShader.setFloatUniform("shape", left, top, right, bottom);
            mShader.setFloatUniform("radius", radius);
            mDirty = true;
        }
        return this;
    }

    public LiquidGlass setLens(float height, float amount, float dispersion) {
        float h = Math.max(height, 1f);
        if (h != mRefractionHeight || amount != mRefractionAmount || dispersion != mDispersion) {
            mRefractionHeight = h;
            mRefractionAmount = amount;
            mDispersion = dispersion;
            mShader.setFloatUniform("refractionHeight", h);
            mShader.setFloatUniform("refractionAmount", amount);
            mShader.setFloatUniform("dispersion", dispersion);
            mDirty = true;
        }
        return this;
    }

    public LiquidGlass setLook(float blurRadius, float saturation, float rim, int tint) {
        if (blurRadius != mBlurRadius || saturation != mSaturation || rim != mRim
                || !mTintSet || tint != mTint) {
            mBlurRadius = blurRadius;
            mSaturation = saturation;
            mRim = rim;
            mTint = tint;
            mTintSet = true;
            mShader.setFloatUniform("saturation", saturation);
            mShader.setFloatUniform("rim", rim);
            mShader.setColorUniform("tint", tint);
            mDirty = true;
        }
        return this;
    }

    public RenderEffect build() {
        if (!mDirty && mCachedEffect != null) return mCachedEffect;
        RenderEffect lens = RenderEffect.createRuntimeShaderEffect(mShader, "content");
        if (mBlurRadius > 0f) {
            lens = RenderEffect.createChainEffect(lens,
                    RenderEffect.createBlurEffect(mBlurRadius, mBlurRadius, Shader.TileMode.CLAMP));
        }
        mCachedEffect = lens;
        mDirty = false;
        return lens;
    }

    public void applyTo(View view) {
        setBackdrop(view, build());
    }

    public static void removeFrom(View view) {
        setBackdrop(view, null);
    }

    private static void setBackdrop(View view, RenderEffect effect) {
        BiConsumer<View, RenderEffect> bridge = sViewSetBackdropBridge;
        if (bridge != null) {
            try {
                bridge.accept(view, effect);
            } catch (RuntimeException ignored) {
            }
            return;
        }
        if (sViewSetBackdrop != null) {
            try {
                sViewSetBackdrop.invoke(view, effect);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
    }

    static void setBackdrop(RenderNode node, RenderEffect effect) {
        BiConsumer<RenderNode, RenderEffect> bridge = sNodeSetBackdropBridge;
        if (bridge != null) {
            try {
                bridge.accept(node, effect);
            } catch (RuntimeException ignored) {
            }
            return;
        }
        if (sNodeSetBackdrop != null) {
            try {
                sNodeSetBackdrop.invoke(node, effect);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
    }
}
