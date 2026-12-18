package com.android.internal.penguin.glass;

import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

import java.lang.reflect.Method;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.LongToIntFunction;

final class ComposeTabBar {
    private static final float SIDE_MARGIN_DP = 20f;
    private static final float INNER_PADDING_DP = 2.5f;
    private static final float VERTICAL_INSET_DP = 2f;
    private static final float MIN_CAPSULE_HEIGHT_DP = 56f;
    private static final float MAX_CAPSULE_HEIGHT_DP = 64f;
    private static final float MAX_EDGE_BUMP_DP = 9f;
    private static final long HOLD_PRESS_DELAY_MS = 120L;
    private static final int MAX_NODES = 400;
    private static final long UPDATE_INTERVAL_MS = 250L;
    private static final int MAX_MISSES = 5;
    private static final long RETRY_DELAY_MS = 250L;
    private static Method sUpdateDisplayList;
    private static Method sGetChildId;
    private static Method sGetVirtualDescendantId;
    private static volatile Function<View, RenderNode> sUpdateDisplayListBridge;
    private static volatile BiFunction<AccessibilityNodeInfo, Integer, Long> sGetChildIdBridge;
    private static volatile LongToIntFunction sGetVirtualDescendantIdBridge;

    static void initBridge(
            Function<View, RenderNode> updateDisplayList,
            BiFunction<AccessibilityNodeInfo, Integer, Long> getChildId,
            LongToIntFunction getVirtualDescendantId) {
        sUpdateDisplayListBridge = updateDisplayList;
        sGetChildIdBridge = getChildId;
        sGetVirtualDescendantIdBridge = getVirtualDescendantId;
    }

    static {
        try {
            sUpdateDisplayList = View.class.getMethod("updateDisplayListIfDirty");
        } catch (ReflectiveOperationException ignored) {
        }
        try {
            sGetChildId = AccessibilityNodeInfo.class.getMethod("getChildId", int.class);
            sGetVirtualDescendantId =
                    AccessibilityNodeInfo.class.getMethod("getVirtualDescendantId", long.class);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    private static boolean canCaptureDisplayList() {
        return sUpdateDisplayListBridge != null || sUpdateDisplayList != null;
    }

    private static RenderNode updateDisplayList(View view) {
        Function<View, RenderNode> bridge = sUpdateDisplayListBridge;
        if (bridge != null) {
            try {
                return bridge.apply(view);
            } catch (RuntimeException e) {
                return null;
            }
        }
        if (sUpdateDisplayList == null) return null;
        try {
            return (RenderNode) sUpdateDisplayList.invoke(view);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static int childVirtualId(AccessibilityNodeInfo node, int index) {
        BiFunction<AccessibilityNodeInfo, Integer, Long> getChildId = sGetChildIdBridge;
        LongToIntFunction getVirtualId = sGetVirtualDescendantIdBridge;
        if (getChildId != null && getVirtualId != null) {
            try {
                Long childId = getChildId.apply(node, index);
                if (childId == null) return Integer.MIN_VALUE;
                return getVirtualId.applyAsInt(childId);
            } catch (RuntimeException e) {
                return Integer.MIN_VALUE;
            }
        }
        if (sGetChildId == null || sGetVirtualDescendantId == null) return Integer.MIN_VALUE;
        try {
            long childId = (Long) sGetChildId.invoke(node, index);
            return (Integer) sGetVirtualDescendantId.invoke(null, childId);
        } catch (ReflectiveOperationException e) {
            return Integer.MIN_VALUE;
        }
    }
    private static final String KEY_SHADER = ""
            + "uniform shader content;\n"
            + "uniform float2 ref;\n"
            + "uniform float3 indicator;\n"
            + "half4 main(float2 p) {\n"
            + "  half4 c = content.eval(p);\n"
            + "  half4 k = content.eval(float2(ref.x, p.y));\n"
            + "  float d = distance(float3(c.rgb), float3(k.rgb));\n"
            + "  if (indicator.z > 0.0 && abs(p.y - indicator.y) < indicator.z) {\n"
            + "    float3 i = float3(content.eval(indicator.xy).rgb);\n"
            + "    float3 b = float3(k.rgb);\n"
            + "    float3 e = i - b;\n"
            + "    float t = clamp(dot(float3(c.rgb) - b, e) / max(dot(e, e), 1e-4), 0.0, 1.0);\n"
            + "    d = min(d, distance(float3(c.rgb), b + e * t));\n"
            + "  }\n"
            + "  return c * half(smoothstep(0.05, 0.16, d));\n"
            + "}\n";

    final View mView;
    private final GlassStyle mStyle;
    private final int mBarId;
    private final float mDensity;
    private final Mask mMask = new Mask();
    private final Rect mBar = new Rect();
    private final ViewGroup mHost;
    private final int[] mTabIds;
    private final boolean mFloat;
    private int mShift;
    private int mOriginalHeight;
    private int mBaseHeight;
    private boolean mOwned;
    private boolean mMoved;
    private boolean mPressed;
    private float mDownX;
    private int mDragHoverIndex = -1;
    private final float mTouchSlop;
    private int mSelected = -1;
    private long mLastUpdateMs;
    private int mLastHostW;
    private int mLastHostH;
    private boolean mSelectionDirty;
    private int mMissCount;
    private boolean mRetryPending;
    private boolean mRemoved;
    private final Runnable mRetry = this::runRetry;
    private final Runnable mRemove = this::remove;
    private final LiquidMotion mMotion = new LiquidMotion(82f / 56f, () -> mMask.invalidateSelf());
    private final Runnable mHoldRunnable = this::onHold;

    private void onHold() {
        if (mOwned && !mPressed && mSelected >= 0 && mTabIds.length > 0) {
            mPressed = true;
            mMotion.pressDown();
        }
    }

    private ComposeTabBar(View view, int barId, Rect bar, int[] tabIds, boolean floatOver) {
        mView = view;
        mBarId = barId;
        mTabIds = tabIds;
        mDensity = view.getResources().getDisplayMetrics().density;
        mTouchSlop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
        mStyle = GlassStyle.read(view.getContext());
        mBar.set(bar);
        mHost = view.getParent() instanceof ViewGroup g ? g : null;
        if (mHost != null) {
            mMask.setBounds(0, 0, mHost.getWidth(), mHost.getHeight());
            mHost.getOverlay().add(mMask);
        }
        mMotion.setMax(Math.max(tabIds.length - 1, 0));
        int shift = mHost != null ? mHost.getHeight() - (view.getTop() + bar.top) : 0;
        mFloat = floatOver && canCaptureDisplayList() && mHost != null && mHost.getLayoutParams() != null
                && mHost.getParent() instanceof ViewGroup parent
                && mHost.getLayoutParams().height != ViewGroup.LayoutParams.WRAP_CONTENT
                && parent.getLayoutParams() != null
                && parent.getLayoutParams().height != ViewGroup.LayoutParams.WRAP_CONTENT
                && shift > 0 && shift <= bar.height() + 200 * mDensity;
        if (mFloat) {
            mShift = shift;
            mOriginalHeight = mHost.getLayoutParams().height;
            mBaseHeight = mHost.getHeight();
            setHeight(mHost.getHeight() + mShift);
        }
    }

    private void setHeight(int height) {
        ViewGroup.LayoutParams lp = mHost.getLayoutParams();
        if (lp == null || lp.height == height) return;
        lp.height = height;
        mHost.setLayoutParams(lp);
    }

    void remove() {
        if (mRemoved) return;
        mRemoved = true;
        mDragHoverIndex = -1;
        mRetryPending = false;
        mView.removeCallbacks(mRetry);
        mView.removeCallbacks(mRemove);
        mView.removeCallbacks(mHoldRunnable);
        mPressed = false;
        mMotion.cancel();
        if (mHost != null) mHost.getOverlay().remove(mMask);
        if (mFloat) setHeight(mOriginalHeight);
    }

    boolean onTouch(MotionEvent ev) {
        if (!mFloat) return false;
        RectF capsule = mMask.mCapsuleInWindow;
        int count = mTabIds.length;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mView.removeCallbacks(mHoldRunnable);
                mOwned = !capsule.isEmpty() && capsule.contains(ev.getX(), ev.getY());
                mMoved = false;
                mPressed = false;
                mDragHoverIndex = -1;
                mDownX = ev.getX();
                if (mOwned && mSelected >= 0 && count > 0) {
                    mMotion.setEdgeBump(0f);
                    mView.postDelayed(mHoldRunnable, HOLD_PRESS_DELAY_MS);
                    mMotion.updateValue(indexAt(ev.getX(), capsule, count));
                }
                return mOwned;
            case MotionEvent.ACTION_MOVE:
                if (!mOwned) return false;
                if (!mMoved && Math.abs(ev.getX() - mDownX) > mTouchSlop) {
                    mMoved = true;
                    mView.removeCallbacks(mHoldRunnable);
                    if (!mPressed && mSelected >= 0 && count > 0) {
                        mPressed = true;
                        mMotion.pressDown();
                    }
                }
                if (mMoved && mSelected >= 0 && count > 0) {
                    float continuous = continuousIndexAt(ev.getX(), capsule, count);
                    mMotion.updateValue(continuous);
                    mMotion.setEdgeBump(edgeBumpFor(ev.getX(), capsule, count));
                    int hover = Math.max(0, Math.min(count - 1, Math.round(continuous)));
                    if (hover != mDragHoverIndex) {
                        if (mDragHoverIndex >= 0) {
                            mView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                        }
                        mDragHoverIndex = hover;
                    }
                }
                return true;
            case MotionEvent.ACTION_UP:
                mView.removeCallbacks(mHoldRunnable);
                if (!mOwned) return false;
                mOwned = false;
                mPressed = false;
                mDragHoverIndex = -1;
                if (count > 0 && (mMoved || capsule.contains(ev.getX(), ev.getY()))) {
                    int index = mMoved ? Math.round(mMotion.target())
                            : (int) indexAt(ev.getX(), capsule, count);
                    index = Math.max(0, Math.min(count - 1, index));
                    AccessibilityNodeProvider provider = mView.getAccessibilityNodeProvider();
                    if (provider != null) {
                        provider.performAction(mTabIds[index],
                                AccessibilityNodeInfo.ACTION_CLICK, null);
                    }
                    if (mSelected >= 0) {
                        mSelected = index;
                        mMotion.updateValue(index);
                    }
                } else if (mSelected >= 0) {
                    mMotion.updateValue(mSelected);
                }
                mMotion.release();
                mSelectionDirty = true;
                return true;
            case MotionEvent.ACTION_CANCEL:
                mView.removeCallbacks(mHoldRunnable);
                boolean owned = mOwned;
                mOwned = false;
                mPressed = false;
                mDragHoverIndex = -1;
                if (owned) {
                    if (mSelected >= 0) mMotion.updateValue(mSelected);
                    mMotion.release();
                }
                return owned;
            default:
                return mOwned;
        }
    }

    private float indexAt(float x, RectF capsule, int count) {
        float inner = INNER_PADDING_DP * mDensity;
        float tab = Math.max(1f, (capsule.width() - 2f * inner) / count);
        float index = (float) Math.floor((x - capsule.left - inner) / tab);
        if (mView.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) index = count - 1 - index;
        return Math.max(0f, Math.min(count - 1, index));
    }

    private float continuousIndexAt(float x, RectF capsule, int count) {
        float inner = INNER_PADDING_DP * mDensity;
        float tab = Math.max(1f, (capsule.width() - 2f * inner) / count);
        float index = (x - capsule.left - inner) / tab - 0.5f;
        if (mView.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) index = count - 1 - index;
        return Math.max(0f, Math.min(count - 1, index));
    }

    private float edgeBumpFor(float x, RectF capsule, int count) {
        if (count < 2) return 0f;
        float inner = INNER_PADDING_DP * mDensity;
        float tab = Math.max(1f, (capsule.width() - 2f * inner) / count);
        float raw = (x - capsule.left - inner) / tab - 0.5f;
        float max = count - 1;
        float excess;
        if (raw < 0f) {
            excess = raw;
        } else if (raw > max) {
            excess = raw - max;
        } else {
            return 0f;
        }
        return (float) (Math.tanh(excess) * MAX_EDGE_BUMP_DP * mDensity);
    }

    boolean update() {
        if (mRemoved || mHost == null || mView.getParent() != mHost) return false;
        int hostW = mHost.getWidth();
        int hostH = mHost.getHeight();
        if (mMask.getBounds().width() != hostW || mMask.getBounds().height() != hostH) {
            mMask.setBounds(0, 0, hostW, hostH);
        }
        long now = SystemClock.uptimeMillis();
        if (!mSelectionDirty && hostW == mLastHostW && hostH == mLastHostH
                && (now - mLastUpdateMs) < UPDATE_INTERVAL_MS) {
            return true;
        }
        mLastUpdateMs = now;
        mLastHostW = hostW;
        mLastHostH = hostH;
        mSelectionDirty = false;
        AccessibilityNodeProvider provider = mView.getAccessibilityNodeProvider();
        if (provider == null) return false;
        AccessibilityNodeInfo node = provider.createAccessibilityNodeInfo(mBarId);
        if (node == null || (!mFloat && !node.isVisibleToUser())) return onTransientMiss();
        mMissCount = 0;
        if (mRetryPending) {
            mRetryPending = false;
            mView.removeCallbacks(mRetry);
        }
        Rect live = boundsInView(mView, node);
        if (live.height() > 160 * mDensity || live.width() < mView.getWidth() * 0.9f) {
            return false;
        }
        if (mFloat) {
            int base = ((ViewGroup) mHost.getParent()).getHeight() - mHost.getTop();
            View root = mHost.getRootView();
            if (root != null && root.getHeight() > 0) {
                mHost.getLocationInWindow(sLocation);
                base = Math.min(base, root.getHeight() - sLocation[1]);
            }
            if (base > 0 && base <= mBaseHeight + 4 * mShift) {
                if (base != mBaseHeight) {
                    mBaseHeight = base;
                    setHeight(base + mShift);
                }
            } else if (base > 0) {
                return false;
            }
        }
        if (mFloat) updateSelection(provider);
        Rect bar = mFloat ? mBar : boundsInView(mView, node);
        if (!bar.equals(mBar)) {
            mBar.set(bar);
            mMask.invalidateSelf();
        }
        return true;
    }

    private void runRetry() {
        mRetryPending = false;
        if (mRemoved) return;
        mLastUpdateMs = 0L;
        if (!mView.isAttachedToWindow() || !update()) {
            remove();
        }
    }

    private boolean onTransientMiss() {
        if (++mMissCount >= MAX_MISSES) return false;
        if (!mRetryPending) {
            mRetryPending = true;
            mView.postDelayed(mRetry, RETRY_DELAY_MS);
        }
        return true;
    }

    private void updateSelection(AccessibilityNodeProvider provider) {
        int selected = -1;
        for (int i = 0; i < mTabIds.length; i++) {
            AccessibilityNodeInfo tab = provider.createAccessibilityNodeInfo(mTabIds[i]);
            if (tab != null && tab.isSelected()) {
                selected = i;
                break;
            }
        }
        if (selected < 0 || selected == mSelected) return;
        if (mSelected < 0) mMotion.snapTo(selected);
        else if (!mOwned && Math.round(mMotion.target()) != selected) mMotion.animateToValue(selected);
        mSelected = selected;
        mMask.invalidateSelf();
    }

    static ComposeTabBar find(View view, boolean floatOver) {
        if (!canCaptureDisplayList()) return null;
        AccessibilityNodeProvider provider = view.getAccessibilityNodeProvider();
        if (provider == null || view.getWidth() == 0) return null;
        AccessibilityNodeInfo root =
                provider.createAccessibilityNodeInfo(AccessibilityNodeProvider.HOST_VIEW_ID);
        if (root == null) return null;
        float density = view.getResources().getDisplayMetrics().density;
        WindowInsets insets = view.getRootWindowInsets();
        View decor = view.getRootView();
        int navOverlap = 0;
        if (insets != null && decor != null && decor.getHeight() > 0) {
            int navBottom = insets.getInsets(WindowInsets.Type.navigationBars()).bottom;
            if (navBottom > 0) {
                view.getLocationInWindow(sLocation);
                navOverlap = Math.max(0, sLocation[1] + view.getHeight() - (decor.getHeight() - navBottom));
            }
        }
        int contentBottom = view.getHeight() - navOverlap;
        int[] budget = {MAX_NODES};
        int[] found = {AccessibilityNodeProvider.HOST_VIEW_ID};
        Rect bar = new Rect();
        java.util.ArrayList<Integer> tabs = new java.util.ArrayList<>();
        if (!search(view, provider, root, density, contentBottom, budget, found, bar, tabs)) return null;
        int[] tabIds = new int[tabs.size()];
        for (int i = 0; i < tabIds.length; i++) tabIds[i] = tabs.get(i);
        return new ComposeTabBar(view, found[0], bar, tabIds, floatOver);
    }

    private static boolean search(View view, AccessibilityNodeProvider provider,
            AccessibilityNodeInfo node, float density, int contentBottom, int[] budget, int[] found,
            Rect bar, java.util.ArrayList<Integer> tabs) {
        for (int i = 0; i < node.getChildCount() && budget[0] > 0; i++) {
            int id = childVirtualId(node, i);
            if (id == Integer.MIN_VALUE) continue;
            AccessibilityNodeInfo child = provider.createAccessibilityNodeInfo(id);
            budget[0]--;
            if (child == null || !child.isVisibleToUser()) continue;
            Rect r = boundsInView(view, child);
            if (r.bottom < contentBottom - 56 * density) continue;
            if (isBar(view, provider, child, r, density, contentBottom, tabs)) {
                found[0] = id;
                bar.set(r);
                return true;
            }
            if (search(view, provider, child, density, contentBottom, budget, found, bar, tabs)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isBar(View view, AccessibilityNodeProvider provider,
            AccessibilityNodeInfo node, Rect r, float density, int contentBottom,
            java.util.ArrayList<Integer> tabs) {
        tabs.clear();
        int w = view.getWidth();
        if (r.width() < w * 0.9f || r.height() < 40 * density || r.height() > 160 * density) {
            return false;
        }
        if (r.bottom < contentBottom - 120 * density) return false;
        int selected = 0;
        int lastRight = Integer.MIN_VALUE / 2;
        for (int i = 0; i < node.getChildCount(); i++) {
            int id = childVirtualId(node, i);
            if (id == Integer.MIN_VALUE) continue;
            AccessibilityNodeInfo child = provider.createAccessibilityNodeInfo(id);
            if (child == null || !child.isVisibleToUser()) continue;
            Rect c = boundsInView(view, child);
            if (!(child.isClickable() || child.isSelected()) || c.width() < w * 0.12f
                    || c.height() < r.height() * 0.6f) {
                continue;
            }
            if (c.left < lastRight - 2) return false;
            lastRight = c.right;
            tabs.add(id);
            if (child.isSelected()) selected++;
        }
        return tabs.size() >= 2 && tabs.size() <= 6 && selected == 1;
    }

    private static final int[] sLocation = new int[2];

    private static Rect boundsInView(View view, AccessibilityNodeInfo node) {
        Rect r = new Rect();
        node.getBoundsInScreen(r);
        view.getLocationOnScreen(sLocation);
        r.offset(-sLocation[0], -sLocation[1]);
        return r;
    }

    private final class Mask extends Drawable {
        private final Paint mPage = new Paint();
        private final Paint mShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mRim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF mCapsule = new RectF();
        private final Path mPath = new Path();
        private Bitmap mShadowBitmap;
        private float mShadowW;
        private float mShadowH;

        Mask() {
            mRim.setStyle(Paint.Style.STROKE);
        }

        private float dp(float v) {
            return v * mDensity;
        }

        final RectF mCapsuleInWindow = new RectF();
        private final int[] mHostLocation = new int[2];

        private void setCapsuleBounds(RectF bar, float minTop, float maxBottom) {
            float side = dp(SIDE_MARGIN_DP);
            float rawH = Math.max(0f, bar.height() - 2f * dp(VERTICAL_INSET_DP));
            float targetH = Math.max(dp(MIN_CAPSULE_HEIGHT_DP),
                    Math.min(dp(MAX_CAPSULE_HEIGHT_DP), rawH));
            float availH = Math.max(0f, maxBottom - minTop);
            float capsuleH = Math.min(targetH, availH);
            float cy = Math.max(minTop + capsuleH / 2f,
                    Math.min(maxBottom - capsuleH / 2f, bar.centerY()));
            mCapsule.set(bar.left + side, cy - capsuleH / 2f, bar.right - side,
                    cy + capsuleH / 2f);
        }

        @Override
        public void draw(Canvas canvas) {
            if (mBar.isEmpty() || !canvas.isHardwareAccelerated()) return;
            if (mFloat) {
                drawFloating(canvas);
                return;
            }
            float ox = mView.getLeft();
            float oy = mView.getTop();
            mBarF.set(mBar);
            mBarF.offset(ox, oy);
            setCapsuleBounds(mBarF, mBarF.top, mBarF.bottom);
            if (mCapsule.isEmpty()) return;
            RenderNode rn = updateDisplayList(mView);
            if (rn == null) return;
            float r = mCapsule.height() / 2f;
            int page = pageColor();
            boolean dark = isDark(page);

            mPage.setColor(page);
            canvas.drawRect(mBarF.left, mBarF.top, mBarF.right, oy + mView.getHeight(), mPage);
            mPath.reset();
            mPath.addRoundRect(mCapsule, r, r, Path.Direction.CW);
            canvas.save();
            canvas.clipOutPath(mPath);
            drawShadow(canvas, dark);
            canvas.restore();

            float scale = mCapsule.width() / mBarF.width();
            canvas.save();
            canvas.clipPath(mPath);
            canvas.translate(mCapsule.centerX(), mCapsule.centerY());
            canvas.scale(scale, scale);
            canvas.translate(-mBarF.centerX(), -mBarF.centerY());
            canvas.clipRect(mBarF);
            canvas.drawRenderNode(rn);
            canvas.restore();

            drawRim(canvas, r, dark);
        }

        private final RectF mBarF = new RectF();
        private float mRimTop = Float.NaN;
        private boolean mRimDark;

        private final RenderNode mGlassNode = new RenderNode("ComposeTabBarGlass");
        private final RenderNode mTabsNode = new RenderNode("ComposeTabBarTabs");
        private final RenderNode mLensNode = new RenderNode("ComposeTabBarLens");
        private final LiquidGlass mGlass = new LiquidGlass();
        private final LiquidGlass mLensGlass = new LiquidGlass();
        private final Paint mDot = new Paint();
        private final RectF mSource = new RectF();
        private RuntimeShader mKey;
        private int mGlassKey;
        private int mKeyShaderHash;
        private int mLensW;
        private int mLensH;
        private int mLensPressKey = -1;
        private boolean mLensDark;

        private void drawFloating(Canvas canvas) {
            if (mView.getHeight() <= mShift) return;
            float ox = mView.getLeft();
            float oy = mView.getTop();
            float sourceTop = oy + mView.getHeight() - mShift;
            mSource.set(mBar.left + ox, sourceTop, mBar.right + ox, sourceTop + mBar.height());
            float barTop = sourceTop - mShift;
            mBarF.set(mSource.left, barTop, mSource.right, barTop + mSource.height());
            setCapsuleBounds(mBarF, 0f, sourceTop);
            if (mCapsule.isEmpty()) return;
            RenderNode rn = updateDisplayList(mView);
            if (rn == null) {
                if (!mRemoved) {
                    mView.removeCallbacks(mRemove);
                    mView.post(mRemove);
                }
                return;
            }
            mHost.getLocationInWindow(mHostLocation);
            mCapsuleInWindow.set(mCapsule);
            mCapsuleInWindow.offset(mHostLocation[0], mHostLocation[1]);
            float bump = mMotion.edgeBump();
            if (bump != 0f) mCapsule.offset(bump, 0f);
            float r = mCapsule.height() / 2f;
            boolean dark = isDark(pageColor());

            mPath.reset();
            mPath.addRoundRect(mCapsule, r, r, Path.Direction.CW);
            canvas.save();
            canvas.clipOutPath(mPath);
            drawShadow(canvas, dark);
            canvas.restore();

            int left = Math.round(mCapsule.left);
            int top = Math.round(mCapsule.top);
            int w = Math.max(1, Math.round(mCapsule.width()));
            int h = Math.max(1, Math.round(mCapsule.height()));
            int key = (w * 31 + h) * 2 + (dark ? 1 : 0);
            boolean glassChanged = key != mGlassKey;
            if (glassChanged) {
                mGlassKey = key;
                mGlass.setShape(0f, 0f, w, h, h / 2f)
                        .setLens(mStyle.lensDepth(mDensity), mStyle.lensDepth(mDensity),
                                mStyle.dispersion(mDensity))
                        .setLook(mStyle.blurRadius(mDensity), 1.25f, mStyle.rim(dark),
                                mStyle.wash(dark));
                LiquidGlass.setBackdrop(mGlassNode, mGlass.build());
            }
            mGlassNode.setPosition(left, top, left + w, top + h);
            if (glassChanged || !mGlassNode.hasDisplayList()) {
                Canvas g = mGlassNode.beginRecording(w, h);
                mDot.setColor(0x01000000);
                g.drawRect(0f, 0f, 1f, 1f, mDot);
                mGlassNode.endRecording();
            }
            canvas.drawRenderNode(mGlassNode);

            float scale = mCapsule.width() / mSource.width();
            mTabsNode.setPosition(left, top, left + w, top + h);
            Canvas c = mTabsNode.beginRecording(w, h);
            c.translate(mCapsule.centerX() - left, mCapsule.centerY() - top);
            c.scale(scale, scale);
            c.translate(-mSource.centerX(), -mSource.centerY());
            c.clipRect(mSource);
            c.drawRenderNode(rn);
            mTabsNode.endRecording();
            if (mKey == null) mKey = new RuntimeShader(KEY_SHADER);
            int keyShaderHash = ((w * 31 + h) * 31 + mSelected) * 31 + mTabIds.length;
            if (keyShaderHash != mKeyShaderHash) {
                mKeyShaderHash = keyShaderHash;
                mKey.setFloatUniform("ref", dp(3f), h / 2f);
                if (mSelected >= 0 && mTabIds.length > 0) {
                    float tab = mSource.width() / mTabIds.length;
                    float iconX = mSource.left + (mSelected + 0.5f) * tab;
                    float x = (iconX - dp(14f) - mSource.centerX()) * scale + mCapsule.centerX()
                            - left;
                    float y = (mSource.top + mSource.height() * 0.35f - mSource.centerY()) * scale
                            + mCapsule.centerY() - top;
                    mKey.setFloatUniform("indicator", x, y, dp(24f) * scale);
                } else {
                    mKey.setFloatUniform("indicator", 0f, 0f, 0f);
                }
                mTabsNode.setRenderEffect(RenderEffect.createRuntimeShaderEffect(mKey, "content"));
            }
            canvas.save();
            canvas.clipPath(mPath);
            boolean hasPill = drawPill(canvas, dark);
            canvas.drawRenderNode(mTabsNode);
            canvas.restore();

            drawRim(canvas, r, dark);
            if (hasPill) drawLens(canvas, dark);
        }

        private final RectF mPill = new RectF();

        private boolean drawPill(Canvas canvas, boolean dark) {
            float v = mMotion.value();
            if (mSelected < 0 || Float.isNaN(v) || mTabIds.length == 0) return false;
            if (mView.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) {
                v = mTabIds.length - 1 - v;
            }
            float inner = dp(INNER_PADDING_DP);
            float tab = (mCapsule.width() - 2f * inner) / mTabIds.length;
            float bump = mMotion.edgeBump();
            float norm = Math.min(1f, Math.abs(bump) / Math.max(dp(MAX_EDGE_BUMP_DP), 1f));
            float w = tab * mMotion.stretchX() * (1f - 0.10f * norm);
            float h = (mCapsule.height() - 2f * inner) * mMotion.stretchY() * (1f + 0.04f * norm);
            float cx = mCapsule.left + inner + (v + 0.5f) * tab + bump * 0.2f;
            mPill.set(cx - w / 2f, mCapsule.centerY() - h / 2f, cx + w / 2f,
                    mCapsule.centerY() + h / 2f);
            mStyle.drawNavigator(canvas, mPill, mMotion.press(), dark, mDensity);
            return true;
        }

        private void drawLens(Canvas canvas, boolean dark) {
            float press = mMotion.press();
            if (press < 0.01f || mPill.isEmpty()) return;
            int w = Math.max(1, Math.round(mPill.width()));
            int h = Math.max(1, Math.round(mPill.height()));
            int left = Math.round(mPill.left);
            int top = Math.round(mPill.top);
            mLensNode.setPosition(left, top, left + w, top + h);
            float p = Math.min(1.15f, press);
            mLensNode.setAlpha(Math.min(1f, press * 1.15f));
            int pressKey = Math.round(p * 100f);
            boolean sizeChanged = w != mLensW || h != mLensH;
            if (sizeChanged || pressKey != mLensPressKey || dark != mLensDark) {
                mLensW = w;
                mLensH = h;
                mLensPressKey = pressKey;
                mLensDark = dark;
                float lensFactor = Math.max(0.6f, mStyle.refraction);
                float clampedPress = Math.min(1f, press);
                int wash = (Math.round(0.12f * clampedPress * 255f) << 24)
                        | (mStyle.accent(dark) & 0xFFFFFF);
                mLensGlass.setShape(0f, 0f, w, h, h / 2f)
                        .setLens(dp(14f) * p, dp(20f) * p * lensFactor,
                                dp(1.1f) * p * lensFactor)
                        .setLook(0f, 1f + 0.18f * clampedPress,
                                p * mStyle.highlight * (dark ? 0.52f : 0.85f), wash)
                        .setInnerShadow(dp(9f), 0.16f * clampedPress);
                LiquidGlass.setBackdrop(mLensNode, mLensGlass.build());
            }
            if (sizeChanged || !mLensNode.hasDisplayList()) {
                Canvas c = mLensNode.beginRecording(w, h);
                mDot.setColor(0x01000000);
                c.drawRect(0f, 0f, 1f, 1f, mDot);
                mLensNode.endRecording();
            }
            canvas.drawRenderNode(mLensNode);
        }

        private void drawRim(Canvas canvas, float r, boolean dark) {
            if (mFloat) {
                mStyle.drawRim(canvas, mCapsule, dark, mDensity);
                return;
            }
            float width = dp(1f);
            mRim.setStrokeWidth(width);
            if (mRimTop != mCapsule.top || mRimDark != dark) {
                mRimTop = mCapsule.top;
                mRimDark = dark;
                mRim.setShader(new LinearGradient(0f, mCapsule.top, 0f, mCapsule.bottom,
                        dark ? 0x59FFFFFF : 0x80FFFFFF, dark ? 0x14FFFFFF : 0x1A000000,
                        Shader.TileMode.CLAMP));
            }
            float half = width / 2f;
            canvas.drawRoundRect(mCapsule.left + half, mCapsule.top + half,
                    mCapsule.right - half, mCapsule.bottom - half, r - half, r - half, mRim);
        }

        private void drawShadow(Canvas canvas, boolean dark) {
            float pad = dp(10f) * 2f;
            if (mShadowBitmap == null || mShadowW != mCapsule.width()
                    || mShadowH != mCapsule.height()) {
                mShadowW = mCapsule.width();
                mShadowH = mCapsule.height();
                int bw = Math.max(1, Math.round(mShadowW + 2 * pad));
                int bh = Math.max(1, Math.round(mShadowH + 2 * pad));
                mShadowBitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ALPHA_8);
                Canvas c = new Canvas(mShadowBitmap);
                mShadow.setMaskFilter(new BlurMaskFilter(dp(10f), BlurMaskFilter.Blur.OUTER));
                mShadow.setColor(0xFF000000);
                float r = mShadowH / 2f;
                c.drawRoundRect(pad, pad, pad + mShadowW, pad + mShadowH, r, r, mShadow);
                mShadow.setMaskFilter(null);
            }
            mShadow.setColor(dark ? 0x40000000 : 0x1F000000);
            canvas.drawBitmap(mShadowBitmap, mCapsule.left - pad, mCapsule.top - pad, mShadow);
        }

        private int mPageColor;
        private boolean mPageResolved;

        private int pageColor() {
            if (!mPageResolved) {
                mPageResolved = true;
                TypedArray a = mView.getContext().obtainStyledAttributes(
                        new int[] {android.R.attr.colorBackground});
                mPageColor = a.getColor(0, 0xFFFFFFFF) | 0xFF000000;
                a.recycle();
            }
            return mPageColor;
        }

        private boolean isDark(int color) {
            return android.graphics.Color.luminance(color) < 0.4f;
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
