package com.android.internal.penguin.glass;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.WeakHashMap;

public final class LiquidTabBars {
    private static final String TAG = "LiquidTabBars";

    public static final String SETTING_ENABLED = "penguin_glass_tab_bars";
    public static final String SETTING_INCLUDED = "penguin_glass_tab_bars_included";
    public static final String SETTING_INLINE = "penguin_glass_tab_bars_inline";

    private static final String[] BAR_CLASSES = {
            "BottomNavigationView", "NavigationBarView", "PivotBar", "BottomNavigation",
            "BottomBar", "TabBar",
    };
    private static final String[] SCROLLER_CLASSES = {
            "RecyclerView", "ListView", "ScrollView", "GridView",
    };
    private static final String[] EXCLUDED_BAR_CLASSES = {
            "ScrollView", "RecyclerView", "ViewPager",
    };
    private static final String[] EXCLUDED_BAR_IDS = {
            "camera", "shutter", "capture", "preview", "recorder", "lens", "picker", "control",
            "overlay", "banner", "snackbar", "toast", "player", "seek", "media_controller",
    };
    private static final long EAGER_SCAN_INTERVAL_MS = 250;
    private static final long SCAN_INTERVAL_MS = 750;
    private static final long COMPOSE_SCAN_INTERVAL_MS = 600;
    private static final long EAGER_MS = 2500;

    private final boolean mFloat;
    private final float mDensity;
    private final long mCreated;
    private final List<LiquidTabBar> mBars = new ArrayList<>();
    private ComposeTabBar mComposeBar;
    private long mNextComposeScan;
    private int mComposeMisses;
    private int mViewMisses;
    private int mLastRootW;
    private int mLastRootH;
    private final WeakHashMap<View, Boolean> mPadded = new WeakHashMap<>();
    private final WeakHashMap<View, Boolean> mFloated = new WeakHashMap<>();
    private long mLastScan;
    private boolean mScanPending;
    private final int[] mLocation = new int[2];

    private LiquidTabBars(Context context, boolean floatOverContent) {
        mFloat = floatOverContent;
        mDensity = context.getResources().getDisplayMetrics().density;
        mCreated = SystemClock.uptimeMillis();
    }

    public static LiquidTabBars create(Context context) {
        if (Process.myUid() < Process.FIRST_APPLICATION_UID) return null;
        try {
            if (Settings.Secure.getInt(context.getContentResolver(), SETTING_ENABLED, 0) == 0) {
                return null;
            }
            String pkg = context.getPackageName();
            if (pkg == null || pkg.isEmpty() || !listed(context, SETTING_INCLUDED, pkg)) {
                return null;
            }
            return new LiquidTabBars(context, !listed(context, SETTING_INLINE, pkg));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static boolean listed(Context context, String key, String pkg) {
        String list = Settings.Secure.getString(context.getContentResolver(), key);
        if (list == null || list.isEmpty()) return false;
        for (String entry : list.split(",")) {
            if (pkg.equals(entry.trim())) return true;
        }
        return false;
    }

    public void onLayout(View root) {
        boolean attached = false;
        for (int i = mBars.size() - 1; i >= 0; i--) {
            LiquidTabBar bar = mBars.get(i);
            if (bar.mBar.isAttachedToWindow()) {
                attached = true;
            } else {
                bar.remove();
                mBars.remove(i);
            }
        }
        if (mComposeBar != null) {
            if (mComposeBar.mView.isAttachedToWindow() && mComposeBar.update()) {
                attached = true;
            } else {
                mComposeBar.remove();
                mComposeBar = null;
            }
        }
        if (attached || !(root instanceof ViewGroup)) return;
        long now = SystemClock.uptimeMillis();
        int rootW = root.getWidth();
        int rootH = root.getHeight();
        boolean sizeChanged = rootW != mLastRootW || rootH != mLastRootH;
        if (sizeChanged) {
            mLastRootW = rootW;
            mLastRootH = rootH;
            mViewMisses = 0;
            mComposeMisses = 0;
            mNextComposeScan = 0;
        }
        boolean eager = now - mCreated < EAGER_MS;
        long interval = eager ? EAGER_SCAN_INTERVAL_MS
                : (SCAN_INTERVAL_MS << Math.min(mViewMisses, 3));
        long wait = interval - (now - mLastScan);
        if (!sizeChanged && wait > 0) {
            if (!mScanPending && mViewMisses < 3) {
                mScanPending = true;
                root.postDelayed(() -> {
                    mScanPending = false;
                    if (root.isAttachedToWindow()) onLayout(root);
                }, wait);
            }
            return;
        }
        mLastScan = now;
        WindowInsets insets = root.getRootWindowInsets();
        int navBottom = insets != null
                ? insets.getInsets(WindowInsets.Type.navigationBars()).bottom : 0;
        int bottomEdge = rootH - navBottom;
        ViewGroup found = find((ViewGroup) root, rootW, bottomEdge);
        if (found == null) {
            found = findHeuristic((ViewGroup) root, rootW, bottomEdge, rootH);
        }
        if (found == null) {
            mViewMisses = Math.min(mViewMisses + 1, 4);
            if (now >= mNextComposeScan) {
                findCompose((ViewGroup) root, bottomEdge);
                if (mComposeBar == null) {
                    mComposeMisses = Math.min(mComposeMisses + 1, 4);
                    mNextComposeScan = now + (COMPOSE_SCAN_INTERVAL_MS << mComposeMisses);
                } else {
                    mComposeMisses = 0;
                    mViewMisses = 0;
                }
            }
            if (mComposeBar == null && !mScanPending && mComposeMisses < 3) {
                mScanPending = true;
                root.postDelayed(() -> {
                    mScanPending = false;
                    if (root.isAttachedToWindow()) onLayout(root);
                }, Math.max(mNextComposeScan - now, SCAN_INTERVAL_MS));
            }
            return;
        }
        mViewMisses = 0;
        mComposeMisses = 0;
        try {
            mBars.add(new LiquidTabBar(found));
            if (mFloat) floatOverContent(found);
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not restyle " + found.getClass().getName(), e);
        }
    }

    public boolean onTouch(MotionEvent ev) {
        if (mComposeBar != null && mComposeBar.onTouch(ev)) return true;
        for (int i = 0; i < mBars.size(); i++) {
            LiquidTabBar bar = mBars.get(i);
            View view = bar.mBar;
            if (!view.isAttachedToWindow() || !view.isShown()) continue;
            view.getLocationInWindow(mLocation);
            MotionEvent local = MotionEvent.obtain(ev);
            local.offsetLocation(-mLocation[0], -mLocation[1]);
            float sx = view.getScaleX();
            float sy = view.getScaleY();
            if (sx != 1f || sy != 1f) {
                local.setLocation(local.getX() / sx, local.getY() / sy);
            }
            bar.onObserveTouch(local);
            local.recycle();
        }
        return false;
    }

    private void findCompose(ViewGroup group, int bottomEdge) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || child.getWidth() == 0) continue;
            child.getLocationInWindow(mLocation);
            if (mLocation[1] + child.getHeight() < bottomEdge - 4) continue;
            if (child.getAccessibilityNodeProvider() != null) {
                try {
                    mComposeBar = ComposeTabBar.find(child, mFloat);
                } catch (RuntimeException e) {
                    Log.w(TAG, "Could not look for a Compose tab bar", e);
                }
                if (mComposeBar != null) return;
            }
            if (child instanceof ViewGroup g) {
                findCompose(g, bottomEdge);
                if (mComposeBar != null) return;
            }
        }
    }

    private ViewGroup find(ViewGroup group, int rootWidth, int bottomEdge) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || !(child instanceof ViewGroup g)) continue;
            if (isBar(g, rootWidth, bottomEdge)) return g;
            ViewGroup found = find(g, rootWidth, bottomEdge);
            if (found != null) return found;
        }
        return null;
    }

    private ViewGroup findHeuristic(ViewGroup group, int rootW, int bottomEdge, int rootH) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || !(child instanceof ViewGroup g)) continue;
            if (g.getWidth() == 0 || g.getHeight() == 0) continue;
            ViewGroup deeper = findHeuristic(g, rootW, bottomEdge, rootH);
            if (deeper != null) return deeper;
            if (isHeuristicBar(g, rootW, bottomEdge, rootH)) return g;
        }
        return null;
    }

    private boolean isHeuristicBar(ViewGroup vg, int rootW, int bottomEdge, int rootH) {
        if (vg.getVisibility() != View.VISIBLE || !vg.isShown()) return false;
        if (matches(vg.getClass(), EXCLUDED_BAR_CLASSES)) return false;
        if (hasExcludedId(vg) || (vg.getParent() instanceof View parent && hasExcludedId(parent))) {
            return false;
        }
        int w = vg.getWidth();
        int h = vg.getHeight();
        if (rootW <= 0 || rootH <= 0 || w < rootW * 0.55f) return false;
        if (h < 36f * mDensity || h > 96f * mDensity) return false;
        vg.getLocationInWindow(mLocation);
        int bottom = mLocation[1] + h;
        if (bottom < bottomEdge - 12f * mDensity || bottom > rootH + 4) return false;
        if (hasEditText(vg)) return false;

        boolean rtl = vg.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int count = 0;
        int tabLike = 0;
        int iconCount = 0;
        int minW = Integer.MAX_VALUE;
        int maxW = 0;
        int minLeft = Integer.MAX_VALUE;
        int maxRight = Integer.MIN_VALUE;
        float minCy = Float.MAX_VALUE;
        float maxCy = -Float.MAX_VALUE;
        float prevCx = rtl ? Float.MAX_VALUE : -Float.MAX_VALUE;
        int prevLeft = Integer.MAX_VALUE;
        int prevRight = Integer.MIN_VALUE;
        int prevW = 0;

        for (int i = 0; i < vg.getChildCount(); i++) {
            View c = vg.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE || c.getWidth() <= 0 || c.getHeight() <= 0) {
                continue;
            }
            if (++count > 6) return false;
            int cw = c.getWidth();
            int cl = c.getLeft();
            int cr = c.getRight();
            float cx = (cl + cr) * 0.5f;
            float cy = (c.getTop() + c.getBottom()) * 0.5f;
            if (count > 1) {
                if (Math.abs(cx - prevCx) <= 4f || (rtl ? cx >= prevCx : cx <= prevCx)) {
                    return false;
                }
                int maxOverlap = Math.min(cw, prevW) / 2;
                if (rtl ? cr > prevLeft + maxOverlap : cl < prevRight - maxOverlap) {
                    return false;
                }
            }
            prevCx = cx;
            prevLeft = cl;
            prevRight = cr;
            prevW = cw;
            if (cw < minW) minW = cw;
            if (cw > maxW) maxW = cw;
            if (cl < minLeft) minLeft = cl;
            if (cr > maxRight) maxRight = cr;
            if (cy < minCy) minCy = cy;
            if (cy > maxCy) maxCy = cy;
            if (isTabLikeChild(c)) tabLike++;
            if (hasIcon(c)) iconCount++;
        }
        if (count < 3 || iconCount < 3) return false;
        if (maxCy - minCy > Math.max(12f * mDensity, h * 0.35f)) return false;
        boolean similarWidths = maxW <= minW * 2.5f;
        return (similarWidths || tabLike >= 3) && tabLike >= 2
                && (maxRight - minLeft) >= w * 0.5f;
    }

    private static boolean hasExcludedId(View v) {
        int id = v.getId();
        if (id == View.NO_ID) return false;
        try {
            String name = v.getResources().getResourceEntryName(id).toLowerCase(Locale.ROOT);
            for (String excluded : EXCLUDED_BAR_IDS) {
                if (name.contains(excluded)) return true;
            }
        } catch (Resources.NotFoundException ignored) {
        }
        return false;
    }

    private static boolean hasIcon(View v) {
        if (v.getVisibility() != View.VISIBLE) return false;
        if (v instanceof ImageView) return true;
        if (v instanceof TextView t) {
            for (Drawable d : t.getCompoundDrawablesRelative()) {
                if (d != null) return true;
            }
            for (Drawable d : t.getCompoundDrawables()) {
                if (d != null) return true;
            }
        }
        if (v instanceof ViewGroup g) {
            for (int i = 0; i < g.getChildCount(); i++) {
                if (hasIcon(g.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private static boolean hasEditText(View v) {
        if (v instanceof EditText) return true;
        if (v instanceof ViewGroup g) {
            for (int i = 0; i < g.getChildCount(); i++) {
                if (hasEditText(g.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private static boolean isTabLikeChild(View v) {
        if (v.isClickable() || v instanceof ImageView
                || (v instanceof TextView t && t.length() > 0)) {
            return true;
        }
        if (v instanceof ViewGroup g) {
            for (int i = 0; i < g.getChildCount(); i++) {
                if (isTabLikeChild(g.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private boolean isBar(ViewGroup v, int rootWidth, int bottomEdge) {
        int h = v.getHeight();
        if (v.getWidth() < rootWidth * 0.9f || h < 40 * mDensity || h > 160 * mDensity) {
            return false;
        }
        v.getLocationInWindow(mLocation);
        if (mLocation[1] + h < bottomEdge - 4) return false;
        return matches(v.getClass(), BAR_CLASSES);
    }

    private static boolean matches(Class<?> cls, String[] names) {
        for (Class<?> c = cls; c != null && c != View.class; c = c.getSuperclass()) {
            String name = c.getSimpleName();
            for (String n : names) {
                if (name.contains(n)) return true;
            }
        }
        return false;
    }

    private void floatOverContent(ViewGroup bar) {
        if (mFloated.containsKey(bar)) return;
        mFloated.put(bar, Boolean.TRUE);
        ViewParent p = bar.getParent();
        if (!(p instanceof ViewGroup parent)) return;
        int barHeight = bar.getHeight();
        if (barHeight <= 0) return;
        View content = null;
        if (parent instanceof LinearLayout ll && ll.getOrientation() == LinearLayout.VERTICAL) {
            int index = parent.indexOfChild(bar);
            if (index > 0 && bar.getLayoutParams() instanceof ViewGroup.MarginLayoutParams lp) {
                lp.topMargin -= barHeight;
                bar.setLayoutParams(lp);
                content = parent.getChildAt(index - 1);
            }
        } else {
            for (int i = 0; i < parent.getChildCount(); i++) {
                View child = parent.getChildAt(i);
                if (child == bar || Math.abs(child.getBottom() - bar.getTop()) > 2) continue;
                if (extendToBottom(child, bar, barHeight)) {
                    content = child;
                    break;
                }
            }
        }
        if (content != null) padScrollers(content, barHeight);
    }

    private static boolean extendToBottom(View child, View bar, int barHeight) {
        ViewGroup.LayoutParams lp = child.getLayoutParams();
        if (lp instanceof RelativeLayout.LayoutParams rl
                && rl.getRule(RelativeLayout.ABOVE) == bar.getId()) {
            rl.removeRule(RelativeLayout.ABOVE);
            rl.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
            child.setLayoutParams(lp);
            return true;
        }
        if (setConstraint(lp, bar.getId())) {
            child.setLayoutParams(lp);
            return true;
        }
        if (lp instanceof ViewGroup.MarginLayoutParams m && m.bottomMargin >= barHeight - 2) {
            m.bottomMargin -= barHeight;
            child.setLayoutParams(m);
            return true;
        }
        return false;
    }

    private static boolean setConstraint(ViewGroup.LayoutParams lp, int barId) {
        try {
            Class<?> cls = lp.getClass();
            Field toTop = cls.getField("bottomToTop");
            if (barId == View.NO_ID || toTop.getInt(lp) != barId) return false;
            toTop.setInt(lp, -1);
            cls.getField("bottomToBottom").setInt(lp, 0);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private void padScrollers(View view, int barHeight) {
        if (view instanceof ViewGroup group) {
            if (matches(view.getClass(), SCROLLER_CLASSES) && !mPadded.containsKey(view)) {
                mPadded.put(view, true);
                group.setClipToPadding(false);
                view.setPadding(view.getPaddingLeft(), view.getPaddingTop(),
                        view.getPaddingRight(), view.getPaddingBottom() + barHeight);
                return;
            }
            for (int i = 0; i < group.getChildCount(); i++) {
                padScrollers(group.getChildAt(i), barHeight);
            }
        }
    }
}
