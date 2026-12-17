package com.android.internal.penguin.glass;

import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.widget.Checkable;
import android.widget.ImageView;
import android.widget.TextView;

final class LiquidTabBar implements ViewTreeObserver.OnPreDrawListener,
        View.OnLayoutChangeListener {

    private static final float SIDE_MARGIN_DP = 16f;
    private static final float INNER_PADDING_DP = 4f;
    private static final float MIN_HEIGHT_DP = 56f;
    private static final float MAX_HEIGHT_DP = 64f;
    private static final float BLUR_DP = 20f;
    private static final float LENS_DP = 24f;
    private static final float MAX_EDGE_BUMP_DP = 9f;
    private static final float PRESSED_SCALE = 82f / 56f;

    final ViewGroup mBar;
    private final GlassStyle mStyle;
    private final java.util.ArrayList<ViewGroup> mWrappers = new java.util.ArrayList<>();
    private final java.util.ArrayList<Drawable> mWrapperBackgrounds = new java.util.ArrayList<>();
    private final java.util.ArrayList<Float> mWrapperElevations = new java.util.ArrayList<>();
    private final java.util.ArrayList<ViewGroup> mClipped = new java.util.ArrayList<>();
    private final java.util.ArrayList<Boolean> mClippedChildren = new java.util.ArrayList<>();
    private final java.util.ArrayList<Boolean> mClippedToPadding = new java.util.ArrayList<>();
    private final java.util.ArrayList<Boolean> mClippedToOutline = new java.util.ArrayList<>();
    private final java.util.ArrayList<View> mDividers = new java.util.ArrayList<>();
    private boolean mWrappersCleared;
    private final float mDensity;
    private final LiquidGlass mGlass = new LiquidGlass();
    private final Pill mPill = new Pill();
    private Drawable mOriginalBackground;
    private final float mOriginalElevation;
    private final android.view.ViewOutlineProvider mOriginalOutline;
    private final boolean mOriginalClipChildren;
    private final boolean mOriginalClipToPadding;
    private final boolean mOriginalClipToOutline;

    private final LiquidMotion mMotion = new LiquidMotion(PRESSED_SCALE, this::onMotion);
    private final Lens mLens = new Lens();
    private final Drawable mOriginalForeground;

    private final float mTouchSlop;
    private boolean mDragging;
    private boolean mMoved;
    private float mDownX;

    private final RectF mCapsule = new RectF();
    private final Rect mTmp = new Rect();
    private ViewGroup mItems;
    private int mSelected = -1;
    private int mItemCount;
    private boolean mDark;
    private int mAddedPadding;
    private int mLastGlassKey;
    private float mLabelLuminance = -1f;
    private final java.util.ArrayList<View[]> mTabParts = new java.util.ArrayList<>();

    LiquidTabBar(ViewGroup bar) {
        mBar = bar;
        mDensity = bar.getResources().getDisplayMetrics().density;
        mStyle = GlassStyle.read(bar.getContext());
        mOriginalBackground = bar.getBackground();
        mOriginalElevation = bar.getElevation();
        mOriginalOutline = bar.getOutlineProvider();
        mOriginalForeground = bar.getForeground();
        mOriginalClipChildren = bar.getClipChildren();
        mOriginalClipToPadding = bar.getClipToPadding();
        mOriginalClipToOutline = bar.getClipToOutline();
        mTouchSlop = ViewConfiguration.get(bar.getContext()).getScaledTouchSlop();

        bar.setBackground(mPill);
        bar.setForeground(mLens);
        bar.setElevation(0f);
        bar.setOutlineProvider(null);
        bar.setClipChildren(false);
        bar.setClipToPadding(false);
        bar.setClipToOutline(false);
        bar.addOnLayoutChangeListener(this);
        bar.getViewTreeObserver().addOnPreDrawListener(this);
        restyleMaterialItems();
        clearWrappers();
        unclipAncestors();
        relayout();
    }

    private void clearWrappers() {
        if (mWrappersCleared || mBar.getHeight() <= 0) return;
        mWrappersCleared = true;
        int dividerMaxH = Math.max(2, Math.round(dp(2f)));
        ViewParent p = mBar.getParent();
        while (p instanceof ViewGroup parent && mWrappers.size() < 3
                && parent.getParent() instanceof ViewGroup
                && parent.getHeight() > 0
                && parent.getHeight() <= mBar.getHeight() + dp(24f)) {
            mWrappers.add(parent);
            mWrapperBackgrounds.add(parent.getBackground());
            mWrapperElevations.add(parent.getElevation());
            parent.setBackground(null);
            parent.setElevation(0f);
            for (int i = 0; i < parent.getChildCount(); i++) {
                View child = parent.getChildAt(i);
                if (child != mBar && !(child instanceof ViewGroup)
                        && !(child instanceof ImageView) && !(child instanceof TextView)
                        && child.getVisibility() == View.VISIBLE
                        && child.getHeight() > 0 && child.getHeight() <= dividerMaxH
                        && child.getWidth() >= mBar.getWidth() - dp(8f)) {
                    mDividers.add(child);
                    child.setVisibility(View.INVISIBLE);
                }
            }
            p = parent.getParent();
        }
    }

    private void unclipAncestors() {
        ViewParent p = mBar.getParent();
        while (p instanceof ViewGroup parent && mClipped.size() < 3) {
            mClipped.add(parent);
            mClippedChildren.add(parent.getClipChildren());
            mClippedToPadding.add(parent.getClipToPadding());
            mClippedToOutline.add(parent.getClipToOutline());
            parent.setClipChildren(false);
            parent.setClipToPadding(false);
            parent.setClipToOutline(false);
            p = parent.getParent();
        }
    }

    private void restoreWrappers() {
        for (int i = 0; i < mWrappers.size(); i++) {
            mWrappers.get(i).setBackground(mWrapperBackgrounds.get(i));
            mWrappers.get(i).setElevation(mWrapperElevations.get(i));
        }
        mWrappers.clear();
        mWrapperBackgrounds.clear();
        mWrapperElevations.clear();
        for (int i = 0; i < mDividers.size(); i++) {
            mDividers.get(i).setVisibility(View.VISIBLE);
        }
        mDividers.clear();
        mWrappersCleared = false;
        for (int i = 0; i < mClipped.size(); i++) {
            ViewGroup parent = mClipped.get(i);
            parent.setClipChildren(mClippedChildren.get(i));
            parent.setClipToPadding(mClippedToPadding.get(i));
            parent.setClipToOutline(mClippedToOutline.get(i));
        }
        mClipped.clear();
        mClippedChildren.clear();
        mClippedToPadding.clear();
        mClippedToOutline.clear();
    }

    void remove() {
        mMotion.cancel();
        mBar.setScaleX(1f);
        mBar.setScaleY(1f);
        mBar.setTranslationX(0f);
        mBar.setForeground(mOriginalForeground);
        mBar.removeOnLayoutChangeListener(this);
        mBar.getViewTreeObserver().removeOnPreDrawListener(this);
        LiquidGlass.removeFrom(mBar);
        setAddedPadding(0);
        restoreItemsInset();
        restoreWrappers();
        mBar.setBackground(mOriginalBackground);
        mBar.setElevation(mOriginalElevation);
        mBar.setOutlineProvider(mOriginalOutline);
        mBar.setClipChildren(mOriginalClipChildren);
        mBar.setClipToPadding(mOriginalClipToPadding);
        mBar.setClipToOutline(mOriginalClipToOutline);
    }

    private float dp(float v) {
        return v * mDensity;
    }

    private void setAddedPadding(int added) {
        if (added == mAddedPadding) return;
        int delta = added - mAddedPadding;
        mAddedPadding = added;
        mBar.setPaddingRelative(mBar.getPaddingStart() + delta, mBar.getPaddingTop(),
                mBar.getPaddingEnd() + delta, mBar.getPaddingBottom());
    }

    @Override
    public void onLayoutChange(View v, int left, int top, int right, int bottom, int oldLeft,
            int oldTop, int oldRight, int oldBottom) {
        relayout();
    }

    private void relayout() {
        int w = mBar.getWidth();
        int h = mBar.getHeight();
        if (w == 0 || h == 0) return;
        if (!mWrappersCleared) clearWrappers();
        int navOverlap = navigationOverlap(h);
        float availTop = 0f;
        float availBottom = h - navOverlap;
        if (availBottom - availTop < dp(40f)) {
            availBottom = h;
        }
        float contentTop = mBar.getPaddingTop();
        float contentBottom = Math.min(h - mBar.getPaddingBottom(), availBottom);
        if (contentBottom - contentTop < dp(40f)) {
            contentTop = mBar.getPaddingTop();
            contentBottom = h - mBar.getPaddingBottom();
        }
        float contentHeight = Math.max(0f, contentBottom - contentTop);
        float targetHeight = Math.max(dp(MIN_HEIGHT_DP),
                Math.min(dp(MAX_HEIGHT_DP), contentHeight));
        float availHeight = Math.max(0f, availBottom - availTop);
        float aaPad = availHeight > 2f ? 1f : 0f;
        float height = Math.min(targetHeight, availHeight - 2f * aaPad);
        mItems = findItems(mBar);
        float boundTop = Math.max(availTop + aaPad,
                height <= contentHeight ? contentTop : availTop + aaPad);
        float boundBottom = Math.min(availBottom - aaPad,
                height <= contentHeight ? contentBottom : availBottom - aaPad);
        boolean hasSpan = mItems != null && tabContentSpan(mItems, mSpan);
        float cy = hasSpan ? mSpan.centerY() : (contentTop + contentBottom) / 2f;
        if (height <= boundBottom - boundTop) {
            cy = Math.max(boundTop + height / 2f, Math.min(boundBottom - height / 2f, cy));
        } else {
            cy = (availTop + availBottom) / 2f;
        }
        float side = dp(SIDE_MARGIN_DP);
        mCapsule.set(side, cy - height / 2f, w - side, cy + height / 2f);

        mDark = isDark();
        int key = (int) mCapsule.left * 31 + (int) mCapsule.top * 17 + (int) mCapsule.right * 7
                + (int) mCapsule.bottom + (mDark ? 1 : 0);
        if (key != mLastGlassKey) {
            mLastGlassKey = key;
            mGlass.setShape(mCapsule.left, mCapsule.top, mCapsule.right, mCapsule.bottom,
                            height / 2f)
                    .setLens(mStyle.lensDepth(mDensity), mStyle.lensDepth(mDensity),
                            mStyle.dispersion(mDensity))
                    .setLook(mStyle.blurRadius(mDensity), 1.25f, mStyle.rim(mDark),
                            mStyle.wash(mDark))
                    .applyTo(mBar);
        }
        int inset = Math.round(dp(SIDE_MARGIN_DP + INNER_PADDING_DP));
        if (mItems == mBar) {
            if (mBar.getPaddingStart() < inset) mAddedPadding = 0;
            setAddedPadding(inset);
        } else {
            insetItems(inset);
        }
        collectTabParts();
        updateSelection(mSelected >= 0);
        recolorTabs();
    }

    private final RectF mSpan = new RectF();
    private boolean mSpanFound;
    private final int[] mWindowLocation = new int[2];

    private int navigationOverlap(int height) {
        WindowInsets insets = mBar.getRootWindowInsets();
        View root = mBar.getRootView();
        if (insets == null || root == null || root.getHeight() == 0) return 0;
        int navBottom = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
        int gestureBottom = insets.getInsets(WindowInsets.Type.mandatorySystemGestures()).bottom;
        int bottom = Math.max(navBottom, gestureBottom);
        if (bottom <= 0) return 0;
        mBar.getLocationInWindow(mWindowLocation);
        int barBottom = mWindowLocation[1] + height;
        if (navBottom > 0 && barBottom <= root.getHeight() - navBottom) return 0;
        int overlap = barBottom - (root.getHeight() - bottom);
        return Math.max(0, Math.min(overlap, height));
    }

    private boolean tabContentSpan(ViewGroup items, RectF out) {
        out.setEmpty();
        mSpanFound = false;
        for (int i = 0; i < items.getChildCount(); i++) {
            View child = items.getChildAt(i);
            if (child.getVisibility() == View.VISIBLE) addContent(child, out, 0);
        }
        return mSpanFound;
    }

    private void addContent(View v, RectF out, int depth) {
        if (v.getVisibility() != View.VISIBLE || v.getWidth() == 0 || v.getHeight() == 0) return;
        boolean leaf = v instanceof ImageView
                || (v instanceof TextView t && t.getText() != null && t.length() > 0);
        if (leaf) {
            mTmp.set(0, 0, v.getWidth(), v.getHeight());
            try {
                mBar.offsetDescendantRectToMyCoords(v, mTmp);
            } catch (IllegalArgumentException e) {
                return;
            }
            if (!mSpanFound) {
                mSpanFound = true;
                out.set(mTmp);
            } else {
                out.union(mTmp.left, mTmp.top, mTmp.right, mTmp.bottom);
            }
            return;
        }
        if (depth < 6 && v instanceof ViewGroup g) {
            for (int i = 0; i < g.getChildCount(); i++) addContent(g.getChildAt(i), out, depth + 1);
        }
    }

    private void collectTabParts() {
        mTabParts.clear();
        if (mItems == null) return;
        for (int i = 0; i < mItems.getChildCount(); i++) {
            View child = mItems.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || child.getWidth() == 0) continue;
            View[] parts = new View[6];
            parts[5] = child;
            collect(child, parts);
            mTabParts.add(parts);
        }
    }

    private void collect(View v, View[] parts) {
        String name = entryName(v);
        if (name != null) {
            if (name.endsWith("active_indicator_view")) parts[0] = v;
            else if (name.endsWith("item_icon_view") && v instanceof ImageView) parts[1] = v;
            else if (name.endsWith("large_label_view") && v instanceof TextView) parts[2] = v;
            else if (name.endsWith("small_label_view") && v instanceof TextView) parts[3] = v;
            else if (name.endsWith("item_icon_container")) parts[4] = v;
        }
        if (v instanceof ViewGroup g) {
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), parts);
        }
    }

    private static String entryName(View v) {
        int id = v.getId();
        if (id == View.NO_ID || (id >>> 24) == 0) return null;
        try {
            return v.getResources().getResourceEntryName(id);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void recolorTabs() {
        int accent = mStyle.accent(isDark());
        int label = mStyle.label(isDark());
        for (int i = 0; i < mTabParts.size(); i++) {
            View[] parts = mTabParts.get(i);
            int color = i == mSelected ? accent : label;
            if (parts[0] != null && parts[0].getBackground() != null) parts[0].setBackground(null);
            for (int j = 4; j < 6; j++) {
                if (parts[j] != null
                        && parts[j].getBackground() instanceof android.graphics.drawable.RippleDrawable) {
                    parts[j].setBackground(null);
                }
            }
            if (parts[1] instanceof ImageView icon) {
                ColorStateList tint = icon.getImageTintList();
                if (tint == null || tint.getDefaultColor() != color || tint.isStateful()) {
                    icon.setImageTintList(ColorStateList.valueOf(color));
                }
            }
            for (int j = 2; j < 4; j++) {
                if (parts[j] instanceof TextView text && text.getCurrentTextColor() != color) {
                    text.setTextColor(color);
                }
            }
        }
    }

    private ViewGroup mInsetItems;
    private int mItemsMarginStart;
    private int mItemsMarginEnd;

    private void insetItems(int inset) {
        if (mItems == null || mItems == mBar || mItems == mInsetItems) return;
        if (!(mItems.getLayoutParams() instanceof ViewGroup.MarginLayoutParams lp)) return;
        restoreItemsInset();
        mInsetItems = mItems;
        mItemsMarginStart = lp.getMarginStart();
        mItemsMarginEnd = lp.getMarginEnd();
        lp.setMarginStart(mItemsMarginStart + inset);
        lp.setMarginEnd(mItemsMarginEnd + inset);
        mItems.setLayoutParams(lp);
    }

    private void restoreItemsInset() {
        if (mInsetItems != null
                && mInsetItems.getLayoutParams() instanceof ViewGroup.MarginLayoutParams lp) {
            lp.setMarginStart(mItemsMarginStart);
            lp.setMarginEnd(mItemsMarginEnd);
            mInsetItems.setLayoutParams(lp);
        }
        mInsetItems = null;
    }

    private ViewGroup findItems(ViewGroup group) {
        int visible = 0;
        int lastRight = Integer.MIN_VALUE / 2;
        boolean row = true;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || child.getWidth() == 0) continue;
            if (child.getLeft() < lastRight - 2) row = false;
            lastRight = child.getRight();
            visible++;
        }
        if (row && visible >= 2 && visible <= 6) return group;
        for (int i = 0; i < group.getChildCount(); i++) {
            if (group.getChildAt(i) instanceof ViewGroup child) {
                ViewGroup found = findItems(child);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static boolean isSelected(View v, int depth) {
        if (v.isSelected() || v.isActivated()) return true;
        if (v instanceof Checkable c && c.isChecked()) return true;
        for (int state : v.getDrawableState()) {
            if (state == android.R.attr.state_checked || state == android.R.attr.state_selected) {
                return true;
            }
        }
        if (depth > 0 && v instanceof ViewGroup g) {
            for (int i = 0; i < g.getChildCount(); i++) {
                if (isSelected(g.getChildAt(i), depth - 1)) return true;
            }
        }
        return false;
    }

    private void updateSelection(boolean animate) {
        if (mItems == null) {
            mSelected = -1;
            return;
        }
        int count = 0;
        int selected = -1;
        for (int i = 0; i < mItems.getChildCount(); i++) {
            View child = mItems.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || child.getWidth() == 0) continue;
            if (selected < 0 && isSelected(child, 2)) selected = count;
            count++;
        }
        mItemCount = count;
        mMotion.setMax(count - 1);
        if (selected < 0 || selected == mSelected) return;
        if (mSelected < 0 || !animate || Float.isNaN(mMotion.value())) {
            mMotion.snapTo(selected);
        } else if (!mDragging) {
            if (Math.round(mMotion.target()) != selected) {
                mMotion.animateToValue(selected);
            } else {
                mMotion.updateValue(selected);
            }
        }
        mSelected = selected;
        mBar.invalidate();
    }

    @Override
    public boolean onPreDraw() {
        if (mBar.getBackground() != mPill) {
            mOriginalBackground = mBar.getBackground();
            mBar.setBackground(mPill);
            mLastGlassKey = 0;
            relayout();
        }
        if (mBar.getElevation() != 0f) mBar.setElevation(0f);
        if (mBar.getClipToOutline()) mBar.setClipToOutline(false);
        for (int i = 0; i < mWrappers.size(); i++) {
            ViewGroup parent = mWrappers.get(i);
            Drawable bg = parent.getBackground();
            if (bg != null) {
                mWrapperBackgrounds.set(i, bg);
                parent.setBackground(null);
            }
            if (parent.getElevation() != 0f) parent.setElevation(0f);
        }
        if (mItems != null && !mDragging) updateSelection(true);
        recolorTabs();
        return true;
    }

    void onObserveTouch(MotionEvent ev) {
        float x = ev.getX() + mBar.getTranslationX();
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!mCapsule.contains(x, ev.getY()) || mSelected < 0 || mItemCount < 2) return;
                mDragging = true;
                mMoved = false;
                mDownX = x;
                mMotion.setEdgeBump(0f);
                mMotion.pressDown();
                mMotion.updateValue(indexAt(x));
                break;
            case MotionEvent.ACTION_MOVE:
                if (!mDragging) return;
                if (!mMoved && Math.abs(x - mDownX) > mTouchSlop) mMoved = true;
                if (mMoved) {
                    mMotion.updateValue(continuousIndexAt(x));
                    mMotion.setEdgeBump(edgeBumpFor(x));
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!mDragging) return;
                mDragging = false;
                int target = Math.round(mMotion.target());
                boolean up = ev.getActionMasked() == MotionEvent.ACTION_UP;
                if (up && mMoved && target != mSelected) {
                    View tab = tabAt(target);
                    if (tab != null) tab.performClick();
                } else if (!up) {
                    target = mSelected;
                }
                mMotion.updateValue(target);
                mMotion.release();
                mBar.postOnAnimation(() -> updateSelection(true));
                break;
        }
    }

    private float tabWidth() {
        return pillWidth();
    }

    private float pillWidth() {
        int count = Math.max(mItemCount, 1);
        return (mCapsule.width() - 2f * dp(INNER_PADDING_DP)) / count;
    }

    private float indexAt(float x) {
        float inner = dp(INNER_PADDING_DP);
        float index = (float) Math.floor((x - mCapsule.left - inner) / tabWidth());
        if (mBar.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) index = mItemCount - 1 - index;
        return Math.max(0, Math.min(mItemCount - 1, index));
    }

    private float continuousIndexAt(float x) {
        float inner = dp(INNER_PADDING_DP);
        float index = (x - mCapsule.left - inner) / tabWidth() - 0.5f;
        if (mBar.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) index = mItemCount - 1 - index;
        return Math.max(0f, Math.min(mItemCount - 1, index));
    }

    private float edgeBumpFor(float x) {
        if (mItemCount < 2) return 0f;
        float inner = dp(INNER_PADDING_DP);
        float raw = (x - mCapsule.left - inner) / Math.max(1f, tabWidth()) - 0.5f;
        float max = mItemCount - 1;
        float excess;
        if (raw < 0f) {
            excess = raw;
        } else if (raw > max) {
            excess = raw - max;
        } else {
            return 0f;
        }
        return (float) (Math.tanh(excess) * dp(MAX_EDGE_BUMP_DP));
    }

    private View tabAt(int index) {
        if (mItems == null) return null;
        int seen = 0;
        for (int i = 0; i < mItems.getChildCount(); i++) {
            View child = mItems.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || child.getWidth() == 0) continue;
            if (seen++ == index) return child;
        }
        return null;
    }

    private float pillCenterX() {
        float v = mMotion.value();
        if (mBar.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) v = mItemCount - 1 - v;
        return mCapsule.left + dp(INNER_PADDING_DP) + (v + 0.5f) * tabWidth();
    }

    private void onMotion() {
        mBar.setTranslationX(mMotion.edgeBump());
        mPill.invalidateSelf();
        mLens.invalidateSelf();
        mBar.invalidate();
    }

    private boolean pillRect(RectF out) {
        if (mSelected < 0 || Float.isNaN(mMotion.value()) || mCapsule.isEmpty()) return false;
        float bump = mMotion.edgeBump();
        float norm = Math.min(1f, Math.abs(bump) / Math.max(dp(MAX_EDGE_BUMP_DP), 1f));
        float w = pillWidth() * mMotion.stretchX() * (1f - 0.10f * norm);
        float h = (mCapsule.height() - 2f * dp(INNER_PADDING_DP)) * mMotion.stretchY()
                * (1f + 0.04f * norm);
        float cx = pillCenterX() + bump * 0.2f;
        float cy = mCapsule.centerY();
        int barH = mBar.getHeight();
        if (barH > 0) {
            float aaPad = barH > 2 ? 1f : 0f;
            float maxH = barH - 2f * aaPad;
            if (h > maxH) h = maxH;
            cy = Math.max(aaPad + h / 2f, Math.min(barH - aaPad - h / 2f, cy));
        }
        out.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f);
        return true;
    }

    private void restyleMaterialItems() {
        int accent = mStyle.accent(isDark());
        int label = mStyle.label(isDark());
        ColorStateList colors = new ColorStateList(
                new int[][] {{android.R.attr.state_checked}, {android.R.attr.state_selected}, {}},
                new int[] {accent, accent, label});
        invoke("setItemActiveIndicatorEnabled", boolean.class, false);
        invoke("setItemIconTintList", ColorStateList.class, colors);
        invoke("setItemTextColor", ColorStateList.class, colors);
        invoke("setItemRippleColor", ColorStateList.class, null);
    }

    private boolean isDark() {
        int night = mBar.getContext().getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        if (night == Configuration.UI_MODE_NIGHT_YES) return true;
        if (night == Configuration.UI_MODE_NIGHT_NO) return false;
        if (mLabelLuminance < 0f) {
            TextView label = findLabel(mBar);
            if (label != null) {
                mLabelLuminance = android.graphics.Color.luminance(label.getCurrentTextColor());
            }
        }
        return mLabelLuminance > 0.25f;
    }

    private static TextView findLabel(View v) {
        if (v instanceof TextView text && text.getVisibility() == View.VISIBLE
                && text.length() > 0) {
            return text;
        }
        if (v instanceof ViewGroup g) {
            for (int i = 0; i < g.getChildCount(); i++) {
                TextView found = findLabel(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    private void invoke(String name, Class<?> type, Object arg) {
        try {
            mBar.getClass().getMethod(name, type).invoke(mBar, arg);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }

    private final class Pill extends Drawable {
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF mRect = new RectF();
        private android.graphics.Bitmap mShadowBitmap;
        private float mShadowW;
        private float mShadowH;
        private boolean mShadowDark;

        private void drawShadow(Canvas canvas) {
            float pad = dp(10f) * 2f;
            if (mShadowBitmap == null || mShadowW != mCapsule.width()
                    || mShadowH != mCapsule.height() || mShadowDark != mDark) {
                mShadowW = mCapsule.width();
                mShadowH = mCapsule.height();
                mShadowDark = mDark;
                int bw = Math.max(1, Math.round(mShadowW + 2 * pad));
                int bh = Math.max(1, Math.round(mShadowH + 2 * pad));
                mShadowBitmap = android.graphics.Bitmap.createBitmap(bw, bh,
                        android.graphics.Bitmap.Config.ALPHA_8);
                Canvas c = new Canvas(mShadowBitmap);
                mShadow.setMaskFilter(new BlurMaskFilter(dp(10f), BlurMaskFilter.Blur.OUTER));
                mShadow.setColor(0xFF000000);
                float r = mShadowH / 2f;
                c.drawRoundRect(pad, pad, pad + mShadowW, pad + mShadowH, r, r, mShadow);
                mShadow.setMaskFilter(null);
            }
            mShadow.setColor(mDark ? 0x33000000 : 0x1A000000);
            canvas.drawBitmap(mShadowBitmap, mCapsule.left - pad, mCapsule.top - pad, mShadow);
        }

        @Override
        public void draw(Canvas canvas) {
            if (mCapsule.isEmpty()) return;
            drawShadow(canvas);

            if (!pillRect(mRect)) return;
            mStyle.drawNavigator(canvas, mRect, mMotion.press(), mDark, mDensity);
        }

        @Override
        public void setAlpha(int alpha) {}

        @Override
        public void setColorFilter(ColorFilter colorFilter) {}

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private final class Lens extends Drawable {
        private final RenderNode mNode = new RenderNode("LiquidTabBarLens");
        private final LiquidGlass mGlass = new LiquidGlass();
        private final Paint mFill = new Paint();
        private final RectF mRect = new RectF();
        private int mLastW;
        private int mLastH;
        private int mLastPressKey = -1;
        private boolean mLastDark;

        @Override
        public void draw(Canvas canvas) {
            if (!mCapsule.isEmpty()) mStyle.drawRim(canvas, mCapsule, mDark, mDensity);
            float press = mMotion.press();
            if (press < 0.01f || !canvas.isHardwareAccelerated() || !pillRect(mRect)) return;
            int w = Math.max(1, Math.round(mRect.width()));
            int h = Math.max(1, Math.round(mRect.height()));
            int left = Math.round(mRect.left);
            int top = Math.round(mRect.top);
            mNode.setPosition(left, top, left + w, top + h);
            float p = Math.min(1.15f, press);
            mNode.setAlpha(Math.min(1f, press * 1.15f));
            int pressKey = Math.round(p * 100f);
            boolean sizeChanged = w != mLastW || h != mLastH;
            if (sizeChanged || pressKey != mLastPressKey || mDark != mLastDark) {
                mLastW = w;
                mLastH = h;
                mLastPressKey = pressKey;
                mLastDark = mDark;
                float lensFactor = Math.max(0.6f, mStyle.refraction);
                mGlass.setShape(0f, 0f, w, h, h / 2f)
                        .setLens(dp(14f) * p, dp(20f) * p * lensFactor,
                                dp(2.6f) * p * lensFactor)
                        .setLook(0f, 1f + 0.18f * Math.min(1f, press),
                                p * mStyle.highlight * (mDark ? 0.85f : 1f), 0)
                        .setInnerShadow(dp(9f), 0.16f * Math.min(1f, press));
                LiquidGlass.setBackdrop(mNode, mGlass.build());
            }
            if (sizeChanged || !mNode.hasDisplayList()) {
                Canvas c = mNode.beginRecording(w, h);
                mFill.setColor(0x01000000);
                c.drawRect(0f, 0f, 1f, 1f, mFill);
                mNode.endRecording();
            }
            canvas.drawRenderNode(mNode);
        }

        @Override
        public void setAlpha(int alpha) {}

        @Override
        public void setColorFilter(ColorFilter colorFilter) {}

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
