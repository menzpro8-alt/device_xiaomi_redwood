package com.android.internal.penguin.glass;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.provider.Settings;

final class GlassStyle {
    final float blur;
    final float tint;
    final float frost;
    final float highlight;
    final float refraction;
    private final Context mContext;
    private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mRim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mTmp = new RectF();
    private LinearGradient mRimShader;
    private LinearGradient mSheenShader;
    private float mRimTop = Float.NaN;
    private float mRimBottom = Float.NaN;
    private boolean mRimDark;
    private LinearGradient mNavRimShader;
    private LinearGradient mNavFillShader;
    private float mNavRimTop = Float.NaN;
    private float mNavRimBottom = Float.NaN;
    private int mNavRimSwell = -1;
    private boolean mNavRimDark;

    private GlassStyle(Context context) {
        mContext = context;
        blur = percent(context, "blur", 100, 0, 200);
        tint = percent(context, "tint", 0, -100, 100);
        frost = percent(context, "frost", 100, 0, 200);
        highlight = percent(context, "highlight", 100, 0, 200);
        refraction = percent(context, "refraction", 60, 0, 100) / 0.6f;
        mRim.setStyle(Paint.Style.STROKE);
    }

    static GlassStyle read(Context context) {
        return new GlassStyle(context);
    }

    private static float percent(Context context, String name, int def, int min, int max) {
        int value;
        try {
            value = Settings.Secure.getInt(context.getContentResolver(),
                    "penguin_liquid_glass_" + name, def);
        } catch (RuntimeException e) {
            value = def;
        }
        return Math.max(min, Math.min(max, value)) / 100f;
    }

    int accent(boolean dark) {
        return mContext.getColor(dark ? android.R.color.system_accent1_200
                : android.R.color.system_accent1_600);
    }

    int label(boolean dark) {
        return mContext.getColor(dark ? android.R.color.system_neutral2_200
                : android.R.color.system_neutral2_700);
    }

    private static int withAlpha(int color, float alpha) {
        int a = Math.round(Math.max(0f, Math.min(1f, alpha)) * 255f);
        return (a << 24) | (color & 0xFFFFFF);
    }

    int wash(boolean dark) {
        int base = dark ? 0x262629 : 0xFAFBFD;
        float alpha = (dark ? 0.16f : 0.14f) * frost;
        float mix = Math.abs(tint) * 0.6f;
        int target = tint >= 0f ? 0xFF : 0x00;
        int r = Math.round(((base >> 16) & 0xFF) * (1 - mix) + target * mix);
        int g = Math.round(((base >> 8) & 0xFF) * (1 - mix) + target * mix);
        int b = Math.round((base & 0xFF) * (1 - mix) + target * mix);
        return withAlpha((r << 16) | (g << 8) | b, alpha + 0.25f * Math.abs(tint));
    }

    int surfaceFallbackWash(boolean dark) {
        int base = dark ? 0x2C2C30 : 0xF4F5F8;
        float minAlpha = dark ? 0.52f : 0.62f;
        float alpha = Math.max(minAlpha, (dark ? 0.16f : 0.14f) * frost + 0.25f * Math.abs(tint));
        float mix = Math.abs(tint) * 0.6f;
        int target = tint >= 0f ? 0xFF : 0x00;
        int r = Math.round(((base >> 16) & 0xFF) * (1 - mix) + target * mix);
        int g = Math.round(((base >> 8) & 0xFF) * (1 - mix) + target * mix);
        int b = Math.round((base & 0xFF) * (1 - mix) + target * mix);
        return withAlpha((r << 16) | (g << 8) | b, alpha);
    }

    float rim(boolean dark) {
        return (dark ? 0.28f : 0.52f) * highlight;
    }

    float blurRadius(float density) {
        return 10f * density * blur;
    }

    float lensDepth(float density) {
        return Math.max(0.5f, 15f * density * refraction);
    }

    float dispersion(float density) {
        return 0.45f * density * refraction;
    }

    void drawRim(Canvas canvas, RectF capsule, boolean dark, float density) {
        float width = 1.15f * density;
        mRim.setStrokeWidth(width);
        if (mRimShader == null || mSheenShader == null || mRimTop != capsule.top
                || mRimBottom != capsule.bottom || mRimDark != dark) {
            mRimTop = capsule.top;
            mRimBottom = capsule.bottom;
            mRimDark = dark;
            mRimShader = new LinearGradient(0f, capsule.top, 0f, capsule.bottom,
                    new int[] {
                        withAlpha(0xFFFFFF, (dark ? 0.34f : 0.96f) * highlight),
                        withAlpha(0xFFFFFF, (dark ? 0.10f : 0.38f) * highlight),
                        withAlpha(0xFFFFFF, (dark ? 0.04f : 0.16f) * highlight),
                        withAlpha(0xFFFFFF, (dark ? 0.16f : 0.64f) * highlight),
                    },
                    new float[] {0f, 0.28f, 0.68f, 1f}, Shader.TileMode.CLAMP);
            mSheenShader = new LinearGradient(0f, capsule.top, 0f,
                    capsule.top + capsule.height() * 0.42f,
                    new int[] {
                        withAlpha(0xFFFFFF, (dark ? 0.07f : 0.26f) * highlight),
                        withAlpha(0xFFFFFF, 0f),
                    },
                    null, Shader.TileMode.CLAMP);
        }
        float outerR = capsule.height() / 2f;
        mFill.clearShadowLayer();
        mFill.setShader(mSheenShader);
        canvas.drawRoundRect(capsule, outerR, outerR, mFill);
        mFill.setShader(null);

        mRim.setShader(mRimShader);
        float half = width / 2f;
        mTmp.set(capsule);
        mTmp.inset(half, half);
        float r = mTmp.height() / 2f;
        canvas.drawRoundRect(mTmp, r, r, mRim);
    }

    void drawNavigator(Canvas canvas, RectF lens, float swell, boolean dark, float density) {
        float s = Math.max(0f, Math.min(1f, swell));
        float r = lens.height() / 2f;
        int swellKey = Math.round(s * 50f);
        if (mNavRimShader == null || mNavFillShader == null || mNavRimTop != lens.top
                || mNavRimBottom != lens.bottom || mNavRimSwell != swellKey
                || mNavRimDark != dark) {
            mNavRimTop = lens.top;
            mNavRimBottom = lens.bottom;
            mNavRimSwell = swellKey;
            mNavRimDark = dark;
            float topAlpha = ((dark ? 0.44f : 0.62f) * (1f - s) + (dark ? 0.16f : 0.24f) * s)
                    * frost;
            float botAlpha = ((dark ? 0.30f : 0.42f) * (1f - s) + (dark ? 0.08f : 0.12f) * s)
                    * frost;
            int fillBase = dark ? 0x46464A : 0xFFFFFF;
            mNavFillShader = new LinearGradient(0f, lens.top, 0f, lens.bottom,
                    new int[] {
                        withAlpha(fillBase, topAlpha),
                        withAlpha(fillBase, botAlpha),
                    },
                    null, Shader.TileMode.CLAMP);
            mNavRimShader = new LinearGradient(0f, lens.top, 0f, lens.bottom,
                    new int[] {
                        withAlpha(0xFFFFFF, (dark ? 0.58f : 0.98f) * highlight),
                        withAlpha(0xFFFFFF, (0.14f + 0.22f * s) * highlight),
                        withAlpha(0xFFFFFF, (dark ? 0.34f : 0.68f) * highlight),
                    },
                    new float[] {0f, 0.52f, 1f}, Shader.TileMode.CLAMP);
        }
        if (s > 0.01f) {
            mFill.setShadowLayer(12f * density * s, 0f, 3f * density * s,
                    withAlpha(0, (dark ? 0.34f : 0.24f) * s));
        } else {
            mFill.clearShadowLayer();
        }
        mFill.setShader(mNavFillShader);
        canvas.drawRoundRect(lens, r, r, mFill);
        mFill.clearShadowLayer();
        mFill.setShader(null);
        mFill.setColor(withAlpha(accent(dark), 0.12f * (1f - s)));
        canvas.drawRoundRect(lens, r, r, mFill);
        if (tint != 0f) {
            mFill.setColor(tint > 0f ? withAlpha(0xFFFFFF, 0.35f * tint)
                    : withAlpha(0, 0.45f * -tint));
            canvas.drawRoundRect(lens, r, r, mFill);
        }
        float width = (1.05f + 0.65f * s) * density;
        mRim.setStrokeWidth(width);
        mRim.setShader(mNavRimShader);
        float half = width / 2f;
        mTmp.set(lens);
        mTmp.inset(half, half);
        canvas.drawRoundRect(mTmp, r - half, r - half, mRim);
    }
}
