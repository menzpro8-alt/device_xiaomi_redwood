package com.android.internal.penguin.glass;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;

public final class GlassHook {
    private GlassHook() {}

    public static Object create(Context context) {
        if (context == null) return null;
        return LiquidTabBars.create(context);
    }

    public static void onLayout(Object handle, View host) {
        if (handle instanceof LiquidTabBars bars && host != null) {
            bars.onLayout(host);
        }
    }

    public static boolean onTouch(Object handle, MotionEvent event) {
        if (handle instanceof LiquidTabBars bars && event != null) {
            return bars.onTouch(event);
        }
        return false;
    }
}
