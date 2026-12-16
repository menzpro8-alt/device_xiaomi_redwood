/*
 * Copyright (C) 2025 compose-miuix-ui contributors
 *               2026 The LineageOS Project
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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign

private object HyperSpringMath {
    const val MAX_FRAME_DELTA_SECONDS = 0.016f
    const val MIN_FRAME_DELTA_SECONDS = 0.001f
    const val HIGH_VELOCITY_THRESHOLD = 5000.0
    const val CRITICAL_DAMPING_RATIO = 1.0f
    const val STANDARD_SPRING_PERIOD = 0.4f
    const val SLOWER_SPRING_PERIOD_FOR_HIGH_VELOCITY = 0.55f

    /** Miuix damping formula: x - x^2 + x^3/3 */
    fun obtainDampingDistance(normalizedInput: Float, range: Float): Float {
        val x = max(0.0f, min(normalizedInput, 1.0f)).toDouble()
        val dampedFactor = x - x.pow(2.0) + (x.pow(3.0) / 3.0)
        return (dampedFactor * range).toFloat()
    }

    /** Exact inverse of obtainDampingDistance for seamless reversal mid-pull. */
    fun obtainTouchDistance(currentPixelOffset: Float, range: Float): Float {
        var absPixelOffset = abs(currentPixelOffset)
        val absMaxOffset = abs(obtainDampingDistance(1.0f, range))
        if (absPixelOffset <= 0f) return 0f
        if (absPixelOffset >= absMaxOffset) absPixelOffset = absMaxOffset
        val base = range - (3.0 * absPixelOffset)
        val part2 = range.toDouble().pow(2.0 / 3.0) * sign(base) * abs(base).pow(1.0 / 3.0)
        return (range - part2).toFloat()
    }
}

private class HyperSpringOperator(dampingRatio: Float, naturalPeriod: Float) {
    private val dampingCoefficient: Double
    private val stiffnessOverMass: Double

    init {
        val angularFrequency = (2.0 * PI) / naturalPeriod
        stiffnessOverMass = angularFrequency * angularFrequency
        dampingCoefficient = 2.0 * dampingRatio * angularFrequency
    }

    fun updateVelocity(
        currentVelocity: Double,
        deltaTime: Float,
        currentPosition: Double,
        targetPosition: Double,
    ): Double {
        val velocityDecayFactor = 1.0 - dampingCoefficient * deltaTime
        val velocityIncreaseFromSpring = stiffnessOverMass * (targetPosition - currentPosition) * deltaTime
        return currentVelocity * velocityDecayFactor + velocityIncreaseFromSpring
    }
}

private class HyperSpringEngine {
    private var springOperator: HyperSpringOperator? = null
    var velocity: Double = 0.0
    var currentPos: Double = 0.0
    private var targetPos: Double = 0.0
    private var initialPos: Double = 0.0
    private var initialVelocity: Double = 0.0
    private var hasLeftOrigin: Boolean = false

    private fun isAtEquilibrium(): Boolean {
        if (initialPos < targetPos && currentPos > targetPos) return true
        if (initialPos <= targetPos || currentPos >= targetPos) {
            if (initialPos == targetPos && initialVelocity != 0.0) {
                if (sign(initialVelocity) != sign(currentPos) && hasLeftOrigin) return true
                if (!hasLeftOrigin && abs(velocity) > 5.0) return false
            }
            return (initialPos == targetPos && sign(initialVelocity) != sign(currentPos)) ||
                abs(currentPos - targetPos) < 1.0
        }
        return true
    }

    fun start(startValue: Float, targetValue: Float, initialVel: Float) {
        currentPos = startValue.toDouble()
        initialPos = startValue.toDouble()
        targetPos = targetValue.toDouble()
        velocity = initialVel.toDouble()
        initialVelocity = initialVel.toDouble()
        hasLeftOrigin = abs(currentPos - targetPos) >= 1.0

        springOperator = HyperSpringOperator(
            HyperSpringMath.CRITICAL_DAMPING_RATIO,
            if (abs(initialVel) > HyperSpringMath.HIGH_VELOCITY_THRESHOLD) {
                HyperSpringMath.SLOWER_SPRING_PERIOD_FOR_HIGH_VELOCITY
            } else {
                HyperSpringMath.STANDARD_SPRING_PERIOD
            },
        )
    }

    fun step(deltaTime: Float): Boolean {
        val operator = springOperator ?: return false
        val dt = deltaTime.coerceIn(
            HyperSpringMath.MIN_FRAME_DELTA_SECONDS,
            HyperSpringMath.MAX_FRAME_DELTA_SECONDS,
        )
        velocity = operator.updateVelocity(velocity, dt, currentPos, targetPos)
        currentPos += dt * velocity
        if (!hasLeftOrigin && abs(currentPos - targetPos) >= 1.0) {
            hasLeftOrigin = true
        }
        if (isAtEquilibrium()) {
            currentPos = targetPos
            velocity = 0.0
            return true
        }
        return false
    }

    suspend fun runSettleAnimation(
        startValue: Float,
        targetValue: Float = 0f,
        initialVelocity: Float,
        onFrame: (Float) -> Unit,
        onSettle: () -> Unit,
    ) {
        start(startValue = startValue, targetValue = targetValue, initialVel = initialVelocity)
        var lastFrameTimeNanos = -1L
        var isFinished = false
        try {
            while (!isFinished && currentCoroutineContext().isActive) {
                isFinished = withFrameNanos { frameTimeNanos ->
                    if (lastFrameTimeNanos == -1L) {
                        lastFrameTimeNanos = frameTimeNanos
                        return@withFrameNanos false
                    }
                    val dt = (frameTimeNanos - lastFrameTimeNanos) / 1_000_000_000f
                    lastFrameTimeNanos = frameTimeNanos
                    val finished = step(dt)
                    onFrame(currentPos.toFloat())
                    finished
                }
            }
        } finally {
            onSettle()
        }
    }
}

/**
 * Port of Miuix's exact vertical spring overscroll (SpringMath + critically damped SpringEngine).
 */
@Composable
fun Modifier.hyperOverScrollVertical(): Modifier {
    val scope = rememberCoroutineScope()
    val engine = remember { HyperSpringEngine() }
    var offset by remember { mutableFloatStateOf(0f) }
    val stateHolder = remember {
        object {
            var scrollRange = 1600f
            var rawTouchAccumulation = 0f
            var gestureActive = false
            var animationJob: Job? = null
        }
    }

    fun startSpringAnimation(initialVelocity: Float = 0f) {
        if (abs(offset) <= 1f && initialVelocity == 0f) {
            offset = 0f
            stateHolder.rawTouchAccumulation = 0f
            return
        }
        stateHolder.animationJob?.cancel()
        stateHolder.animationJob = scope.launch {
            engine.runSettleAnimation(
                startValue = offset,
                targetValue = 0f,
                initialVelocity = initialVelocity,
                onFrame = { pos -> offset = pos },
                onSettle = {
                    if (abs(offset) <= 1f) {
                        offset = 0f
                        stateHolder.rawTouchAccumulation = 0f
                    }
                },
            )
        }
    }

    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy == 0f || !stateHolder.gestureActive) return Offset.Zero

                if (offset != 0f && sign(dy) != sign(offset)) {
                    stateHolder.animationJob?.cancel()
                    val range = stateHolder.scrollRange.coerceAtLeast(1f)
                    val touchDist = HyperSpringMath.obtainTouchDistance(offset, range) * sign(offset)
                    val newTouch = touchDist + dy
                    if (sign(newTouch) != sign(offset) || abs(newTouch) < 1f) {
                        val consumedY = -touchDist
                        offset = 0f
                        stateHolder.rawTouchAccumulation = 0f
                        return Offset(0f, consumedY)
                    } else {
                        stateHolder.rawTouchAccumulation = newTouch
                        val norm = (abs(newTouch) / range).coerceIn(0f, 1f)
                        offset = HyperSpringMath.obtainDampingDistance(norm, range) * sign(newTouch)
                        return Offset(0f, dy)
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                val dy = available.y
                if (dy == 0f || !stateHolder.gestureActive) return Offset.Zero
                stateHolder.animationJob?.cancel()
                val range = stateHolder.scrollRange.coerceAtLeast(1f)
                val baseTouch = if (offset != 0f) {
                    HyperSpringMath.obtainTouchDistance(offset, range) * sign(offset)
                } else {
                    0f
                }
                val newTouch = baseTouch + dy
                stateHolder.rawTouchAccumulation = newTouch
                val norm = (abs(newTouch) / range).coerceIn(0f, 1f)
                offset = HyperSpringMath.obtainDampingDistance(norm, range) * sign(newTouch)
                return Offset(0f, dy)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (abs(offset) > 1f) {
                    startSpringAnimation(initialVelocity = 0f)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val vy = available.y
                if (abs(offset) > 1f) {
                    startSpringAnimation(initialVelocity = 0f)
                    return available
                } else if (abs(vy) > 150f) {
                    startSpringAnimation(initialVelocity = vy * 0.45f)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    return this
        .onSizeChanged { size ->
            if (size.height > 0) {
                stateHolder.scrollRange = size.height.toFloat()
            }
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val anyPressed = event.changes.any { it.pressed }
                    if (anyPressed && !stateHolder.gestureActive) {
                        stateHolder.animationJob?.cancel()
                    } else if (!anyPressed && stateHolder.gestureActive &&
                        stateHolder.animationJob?.isActive != true && abs(offset) > 1f
                    ) {
                        startSpringAnimation(initialVelocity = 0f)
                    }
                    stateHolder.gestureActive = anyPressed
                }
            }
        }
        .clipToBounds()
        .nestedScroll(connection)
        .graphicsLayer { translationY = offset }
}
