package com.android.internal.penguin.glass;

import android.content.Context;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.LongToIntFunction;

public final class GlassHook {
    private GlassHook() {}

    public static void initBridge(
            BiConsumer<View, RenderEffect> viewSetBackdrop,
            BiConsumer<RenderNode, RenderEffect> nodeSetBackdrop,
            Function<View, RenderNode> updateDisplayList,
            BiFunction<AccessibilityNodeInfo, Integer, Long> getChildId,
            LongToIntFunction getVirtualDescendantId) {
        LiquidGlass.initBridge(viewSetBackdrop, nodeSetBackdrop);
        ComposeTabBar.initBridge(updateDisplayList, getChildId, getVirtualDescendantId);
    }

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
