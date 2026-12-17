package com.android.internal.penguin.glass;

import android.view.Choreographer;

final class LiquidMotion {

    interface Listener {
        void onMotion();
    }

    static final class Spring implements Choreographer.FrameCallback {
        private static final double MIN_DT = 0.001;
        private static final double MAX_DT = 0.032;
        private static final double INITIAL_DT = 1.0 / 120.0;

        private final double mDamping;
        private final double mNaturalFreq;
        private final double mDampedFreq;
        private final double mGammaPlus;
        private final double mGammaMinus;
        private final float mValueThreshold;
        private final float mVelocityThreshold;
        private final Runnable mOnUpdate;
        private final Runnable mOnEnd;

        private float mValue;
        private float mVelocity;
        private float mTarget;
        private boolean mRunning;
        private long mLastFrameNanos;
        private long mStartNanos;

        Spring(float damping, float stiffness, float threshold, Runnable onUpdate,
                Runnable onEnd) {
            mDamping = damping;
            mNaturalFreq = Math.sqrt(stiffness);
            if (damping > 1f) {
                double root = Math.sqrt(mDamping * mDamping - 1.0);
                mGammaPlus = -mDamping * mNaturalFreq + mNaturalFreq * root;
                mGammaMinus = -mDamping * mNaturalFreq - mNaturalFreq * root;
                mDampedFreq = 0.0;
            } else if (damping < 1f) {
                mGammaPlus = 0.0;
                mGammaMinus = 0.0;
                mDampedFreq = mNaturalFreq * Math.sqrt(1.0 - mDamping * mDamping);
            } else {
                mGammaPlus = 0.0;
                mGammaMinus = 0.0;
                mDampedFreq = 0.0;
            }
            mValueThreshold = threshold * 0.75f;
            mVelocityThreshold = mValueThreshold * 62.5f;
            mOnUpdate = onUpdate;
            mOnEnd = onEnd;
        }

        float getValue() {
            return mValue;
        }

        float getVelocity() {
            return mVelocity;
        }

        void setStartValue(float value) {
            mValue = value;
        }

        void setValue(float value) {
            mValue = value;
        }

        boolean isRunning() {
            return mRunning;
        }

        void animateToFinalPosition(float target) {
            mTarget = target;
            if (mRunning) return;
            if (isAtEquilibrium(mValue, mVelocity)) {
                mValue = mTarget;
                mVelocity = 0f;
                if (mOnUpdate != null) mOnUpdate.run();
                if (mOnEnd != null) mOnEnd.run();
                return;
            }
            mRunning = true;
            mLastFrameNanos = 0L;
            mStartNanos = System.nanoTime();
            Choreographer.getInstance().postFrameCallback(this);
        }

        void skipToEnd() {
            if (mRunning) {
                Choreographer.getInstance().removeFrameCallback(this);
                mRunning = false;
            }
            mValue = mTarget;
            mVelocity = 0f;
            if (mOnUpdate != null) mOnUpdate.run();
            if (mOnEnd != null) mOnEnd.run();
        }

        void cancel() {
            if (mRunning) {
                Choreographer.getInstance().removeFrameCallback(this);
                mRunning = false;
            }
            mVelocity = 0f;
        }

        @Override
        public void doFrame(long frameTimeNanos) {
            if (!mRunning) return;
            double dt;
            if (mLastFrameNanos == 0L) {
                long elapsed = frameTimeNanos - mStartNanos;
                dt = elapsed > 0L ? elapsed / 1e9 : INITIAL_DT;
            } else {
                dt = (frameTimeNanos - mLastFrameNanos) / 1e9;
            }
            mLastFrameNanos = frameTimeNanos;
            dt = Math.max(MIN_DT, Math.min(MAX_DT, dt));
            step(dt);
            if (isAtEquilibrium(mValue, mVelocity)) {
                mValue = mTarget;
                mVelocity = 0f;
                mRunning = false;
                if (mOnUpdate != null) mOnUpdate.run();
                if (mOnEnd != null) mOnEnd.run();
            } else {
                if (mOnUpdate != null) mOnUpdate.run();
                if (mRunning) {
                    Choreographer.getInstance().postFrameCallback(this);
                }
            }
        }

        private void step(double dt) {
            double lastDisplacement = mValue - mTarget;
            double displacement;
            double currentVelocity;
            if (mDamping > 1.0) {
                double coeffB = (mGammaMinus * lastDisplacement - mVelocity)
                        / (mGammaMinus - mGammaPlus);
                double coeffA = lastDisplacement - coeffB;
                double eMinus = Math.exp(mGammaMinus * dt);
                double ePlus = Math.exp(mGammaPlus * dt);
                displacement = coeffA * eMinus + coeffB * ePlus;
                currentVelocity = coeffA * mGammaMinus * eMinus + coeffB * mGammaPlus * ePlus;
            } else if (mDamping == 1.0) {
                double coeffA = lastDisplacement;
                double coeffB = mVelocity + mNaturalFreq * lastDisplacement;
                double e = Math.exp(-mNaturalFreq * dt);
                displacement = (coeffA + coeffB * dt) * e;
                currentVelocity = (coeffB - mNaturalFreq * (coeffA + coeffB * dt)) * e;
            } else {
                double cosCoeff = lastDisplacement;
                double sinCoeff = (mDamping * mNaturalFreq * lastDisplacement + mVelocity)
                        / mDampedFreq;
                double e = Math.exp(-mDamping * mNaturalFreq * dt);
                double cos = Math.cos(mDampedFreq * dt);
                double sin = Math.sin(mDampedFreq * dt);
                displacement = e * (cosCoeff * cos + sinCoeff * sin);
                currentVelocity = displacement * (-mNaturalFreq) * mDamping
                        + e * (-mDampedFreq * cosCoeff * sin + mDampedFreq * sinCoeff * cos);
            }
            mValue = (float) (mTarget + displacement);
            mVelocity = (float) currentVelocity;
        }

        private boolean isAtEquilibrium(float value, float velocity) {
            return Math.abs(velocity) < mVelocityThreshold
                    && Math.abs(value - mTarget) < mValueThreshold;
        }
    }

    private final Listener mListener;
    private final float mPressedScale;
    private float mMax;
    private float mTarget = Float.NaN;
    private boolean mReleasePending;

    private final Spring mValueAnim;
    private final Spring mVelocityAnim;
    private final Spring mPressAnim;
    private final Spring mScaleXAnim;
    private final Spring mScaleYAnim;
    private final Spring mEdgeBumpAnim;

    LiquidMotion(float pressedScale, Listener listener) {
        mPressedScale = pressedScale;
        mListener = listener;
        mValueAnim = new Spring(0.66f, 400f, 0.001f, this::onValueUpdate, this::onValueEnd);
        mVelocityAnim = new Spring(0.72f, 280f, 0.01f, mListener::onMotion, null);
        mPressAnim = new Spring(0.60f, 480f, 0.001f, mListener::onMotion, null);
        mScaleXAnim = new Spring(0.58f, 440f, 0.001f, mListener::onMotion, null);
        mScaleYAnim = new Spring(0.62f, 460f, 0.001f, mListener::onMotion, null);
        mEdgeBumpAnim = new Spring(0.58f, 420f, 0.05f, mListener::onMotion, null);
        mValueAnim.setStartValue(Float.NaN);
        mScaleXAnim.setStartValue(1f);
        mScaleYAnim.setStartValue(1f);
        mEdgeBumpAnim.setStartValue(0f);
    }

    private void onValueUpdate() {
        float span = Math.max(mMax, 1f);
        mVelocityAnim.animateToFinalPosition(mValueAnim.getVelocity() / span);
        checkRelease();
        mListener.onMotion();
    }

    private void onValueEnd() {
        mVelocityAnim.animateToFinalPosition(0f);
        checkRelease();
    }

    void setMax(float max) {
        mMax = Math.max(max, 0f);
    }

    float value() {
        return mValueAnim.getValue();
    }

    float target() {
        return mTarget;
    }

    float velocity() {
        return mVelocityAnim.getValue();
    }

    float press() {
        return Math.max(0f, mPressAnim.getValue());
    }

    float scaleX() {
        return mScaleXAnim.getValue();
    }

    float scaleY() {
        return mScaleYAnim.getValue();
    }

    float edgeBump() {
        return mEdgeBumpAnim.getValue();
    }

    void setEdgeBump(float target) {
        mEdgeBumpAnim.animateToFinalPosition(target);
    }

    float stretchX() {
        float speed = Math.min(0.28f, Math.abs(mVelocityAnim.getValue()) / 8.5f);
        return mScaleXAnim.getValue() * (1f + speed * 0.95f);
    }

    float stretchY() {
        float speed = Math.min(0.28f, Math.abs(mVelocityAnim.getValue()) / 8.5f);
        return mScaleYAnim.getValue() * (1f - speed * 0.32f);
    }

    void snapTo(float value) {
        mValueAnim.cancel();
        mVelocityAnim.cancel();
        mVelocityAnim.setStartValue(0f);
        mEdgeBumpAnim.cancel();
        mEdgeBumpAnim.setStartValue(0f);
        mTarget = clamp(value);
        mValueAnim.setStartValue(mTarget);
        mListener.onMotion();
    }

    void pressDown() {
        mReleasePending = false;
        mPressAnim.animateToFinalPosition(1f);
        mScaleXAnim.animateToFinalPosition(mPressedScale);
        mScaleYAnim.animateToFinalPosition(mPressedScale);
    }

    void release() {
        mEdgeBumpAnim.animateToFinalPosition(0f);
        mReleasePending = true;
        checkRelease();
    }

    private void checkRelease() {
        if (!mReleasePending) return;
        float threshold = Math.max(mMax, 1e-3f) * 0.025f;
        if (mValueAnim.isRunning() && Math.abs(mValueAnim.getValue() - mTarget) >= threshold) {
            return;
        }
        mReleasePending = false;
        mPressAnim.animateToFinalPosition(0f);
        mScaleXAnim.animateToFinalPosition(1f);
        mScaleYAnim.animateToFinalPosition(1f);
    }

    void updateValue(float value) {
        if (Float.isNaN(mValueAnim.getValue())) {
            snapTo(value);
            return;
        }
        mTarget = clamp(value);
        mValueAnim.animateToFinalPosition(mTarget);
    }

    void animateToValue(float value) {
        pressDown();
        updateValue(value);
        release();
    }

    private float clamp(float value) {
        return Math.max(0f, Math.min(mMax, value));
    }

    void cancel() {
        mValueAnim.cancel();
        mVelocityAnim.cancel();
        mPressAnim.cancel();
        mScaleXAnim.cancel();
        mScaleYAnim.cancel();
        mEdgeBumpAnim.cancel();
    }
}
