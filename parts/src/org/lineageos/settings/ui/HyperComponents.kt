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

import android.content.Context
import android.os.Build
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationSource
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.runtime.SideEffect
import org.lineageos.settings.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

val HyperCardRadius = 18.dp
val HyperHorizontalPadding = 12.dp

/**
 * Miuix-style floating Glass TopAppBar with live blurred backdrop band (fades in on scroll),
 * circular 44dp glass back button, and smooth collapsing title transition.
 */
@Composable
fun HyperGlassTopBar(
    title: String,
    collapseProgress: () -> Float,
    backdrop: HyperBackdropState,
    redrawSignal: () -> Int,
    onBack: (() -> Unit)? = null,
    onInfoClick: (() -> Unit)? = null,
    alwaysShowTitle: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = HyperTheme.colors
    val density = LocalDensity.current
    val strongSigmaPx = with(density) { 14.dp.toPx() }
    val midSigmaPx = with(density) { 5.dp.toPx() }
    val bandOverhangDp = 10.dp
    val clampedProgress = collapseProgress().coerceIn(0f, 1f)

    var bandHeightPx by remember { mutableFloatStateOf(0f) }
    var bandCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val midBlurEffect = remember(bandHeightPx, midSigmaPx) {
        createTopBarProgressiveBlurEffect(
            heightPx = bandHeightPx,
            blurRadiusPx = midSigmaPx,
            fadeStart = 0.62f,
            fadeEnd = 1.0f,
        )
    }
    val strongBlurEffect = remember(bandHeightPx, strongSigmaPx) {
        createTopBarProgressiveBlurEffect(
            heightPx = bandHeightPx,
            blurRadiusPx = strongSigmaPx,
            fadeStart = 0.42f,
            fadeEnd = 0.84f,
        )
    }

    val topScrimBrush = remember(colors.surface) {
        Brush.verticalGradient(
            0f to colors.surface.copy(alpha = 0.56f),
            0.25f to colors.surface.copy(alpha = 0.48f),
            0.5f to colors.surface.copy(alpha = 0.34f),
            0.75f to colors.surface.copy(alpha = 0.16f),
            0.9f to colors.surface.copy(alpha = 0.05f),
            1f to Color.Transparent,
        )
    }

    val buttonGlassBg = if (colors.isDark) Color(0xB82A2A2E) else Color(0xCCFFFFFF)
    val buttonGlassBorder = if (colors.isDark) {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.06f)),
        )
    } else {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.95f), Color.Black.copy(alpha = 0.08f)),
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                bandCoordinates = coords
                bandHeightPx = coords.size.height.toFloat()
            },
    ) {
        if (clampedProgress > 0.01f) {
            if (midBlurEffect != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            alpha = clampedProgress
                            renderEffect = midBlurEffect
                            clip = true
                        }
                        .drawBehind {
                            @Suppress("UNUSED_VARIABLE")
                            val trigger = redrawSignal()
                            val srcCoords = backdrop.coordinates
                            val dstCoords = bandCoordinates
                            if (srcCoords != null && dstCoords != null &&
                                srcCoords.isAttached && dstCoords.isAttached
                            ) {
                                val offset = dstCoords.positionInWindow() - srcCoords.positionInWindow()
                                withTransform({
                                    translate(left = -offset.x, top = -offset.y)
                                }) {
                                    drawLayer(backdrop.graphicsLayer)
                                }
                            }
                        },
                )
            }
            if (strongBlurEffect != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            alpha = clampedProgress
                            renderEffect = strongBlurEffect
                            clip = true
                        }
                        .drawBehind {
                            @Suppress("UNUSED_VARIABLE")
                            val trigger = redrawSignal()
                            val srcCoords = backdrop.coordinates
                            val dstCoords = bandCoordinates
                            if (srcCoords != null && dstCoords != null &&
                                srcCoords.isAttached && dstCoords.isAttached
                            ) {
                                val offset = dstCoords.positionInWindow() - srcCoords.positionInWindow()
                                withTransform({
                                    translate(left = -offset.x, top = -offset.y)
                                }) {
                                    drawLayer(backdrop.graphicsLayer)
                                }
                            }
                        },
                )
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = clampedProgress }
                    .background(topScrimBrush),
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(bottom = bandOverhangDp)
                .height(60.dp)
                .padding(horizontal = 12.dp),
        ) {
            val rowWidthPx = with(density) { maxWidth.toPx() }
            val expandBelowBack = onBack != null && alwaysShowTitle
            val expandedScale = when {
                expandBelowBack -> 1.24f
                onBack != null -> 1.16f
                else -> 1.22f
            }
            val startReservedDp = if (onBack != null) 56.dp else 12.dp
            val endReservedDp = if (onInfoClick != null) 56.dp else 12.dp
            val collapsedMinXPx = with(density) { startReservedDp.toPx() }
            val startXPx = with(density) { (if (expandBelowBack) 12.dp else startReservedDp).toPx() }
            val collapsedMaxWidthDp = (maxWidth - startReservedDp - endReservedDp).coerceAtLeast(120.dp)
            val maxTitleWidthDp = if (expandBelowBack) {
                ((maxWidth - 24.dp) / expandedScale).coerceAtMost(collapsedMaxWidthDp).coerceAtLeast(120.dp)
            } else {
                collapsedMaxWidthDp
            }
            var titleWidthPx by remember { mutableFloatStateOf(0f) }

            val animatedProgress by animateFloatAsState(
                targetValue = clampedProgress,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "top_bar_title_slide",
            )

            val buttonPillAlpha = animatedProgress.coerceIn(0f, 1f)

            if (onBack != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    if (buttonPillAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = buttonPillAlpha }
                                .shadow(
                                    elevation = if (colors.isDark) 10.dp else 6.dp,
                                    shape = CircleShape,
                                    ambientColor = Color.Black.copy(alpha = 0.16f),
                                    spotColor = Color.Black.copy(alpha = 0.20f),
                                )
                                .clip(CircleShape)
                                .background(buttonGlassBg)
                                .border(width = 0.85.dp, brush = buttonGlassBorder, shape = CircleShape),
                        )
                    }
                    BackArrowIcon(color = colors.onSurface)
                }
            }

            if (onInfoClick != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onInfoClick),
                    contentAlignment = Alignment.Center,
                ) {
                    if (buttonPillAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = buttonPillAlpha }
                                .shadow(
                                    elevation = if (colors.isDark) 10.dp else 6.dp,
                                    shape = CircleShape,
                                    ambientColor = Color.Black.copy(alpha = 0.16f),
                                    spotColor = Color.Black.copy(alpha = 0.20f),
                                )
                                .clip(CircleShape)
                                .background(buttonGlassBg)
                                .border(width = 0.85.dp, brush = buttonGlassBorder, shape = CircleShape),
                        )
                    }
                    HyperInfoIcon(color = colors.onSurface)
                }
            }

            val titleAlpha = if (alwaysShowTitle) 1f else animatedProgress
            val centerXPx = ((rowWidthPx - titleWidthPx) * 0.5f).coerceAtLeast(collapsedMinXPx)
            val currentXPx = startXPx + (centerXPx - startXPx) * animatedProgress
            val currentScale = if (alwaysShowTitle) {
                expandedScale - (expandedScale - 1f) * animatedProgress
            } else {
                1f
            }
            val currentYPx = when {
                expandBelowBack -> (1f - animatedProgress) * with(density) { 46.dp.toPx() }
                alwaysShowTitle -> 0f
                else -> (1f - animatedProgress) * with(density) { 6.dp.toPx() }
            }

            if (titleAlpha > 0.02f) {
                Text(
                    text = title,
                    style = HyperTheme.typography.topBarTitle,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .widthIn(max = maxTitleWidthDp)
                        .onSizeChanged { titleWidthPx = it.width.toFloat() }
                        .graphicsLayer {
                            alpha = titleAlpha
                            translationX = currentXPx
                            translationY = currentYPx
                            scaleX = currentScale
                            scaleY = currentScale
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        },
                )
            }
        }
    }
}

/**
 * HyperOS / Miuix-style page scaffold with floating GlassTopAppBar & collapsing large title.
 */
@Composable
fun HyperScaffold(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    val colors = HyperTheme.colors
    val density = LocalDensity.current
    val backdrop = rememberHyperBackdropState()
    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topBarHeightDp = statusTopDp + 60.dp
    val expandedExtraDp = if (onBack != null) 64.dp else 8.dp
    val rampPx = with(density) { (if (onBack != null) 64.dp else 48.dp).toPx() }

    val collapseProgressState = remember(listState, rampPx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / rampPx).coerceIn(0f, 1f)
            }
        }
    }
    val redrawSignal = remember(listState) {
        { listState.firstVisibleItemIndex * 10000 + listState.firstVisibleItemScrollOffset }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .hyperBackdropSource(backdrop, colors.surface, redrawSignal)
                .background(colors.surface)
                .hyperOverScrollVertical(),
            contentPadding = PaddingValues(
                top = topBarHeightDp + expandedExtraDp,
                bottom = 32.dp,
            ),
        ) {
            if (!subtitle.isNullOrEmpty()) {
                item(key = "__hyper_subtitle_header__") {
                    Text(
                        text = subtitle,
                        style = HyperTheme.typography.itemSummary,
                        color = colors.onSurfaceSummary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = (1f - collapseProgressState.value * 1.25f).coerceIn(0f, 1f) }
                            .padding(start = 24.dp, end = 24.dp, top = 0.dp, bottom = 12.dp),
                    )
                }
            }
            content()
            item(key = "__hyper_nav_spacer__") {
                Spacer(modifier = Modifier.navigationBarsPadding())
            }
        }

        HyperGlassTopBar(
            title = title,
            collapseProgress = { collapseProgressState.value },
            backdrop = backdrop,
            redrawSignal = redrawSignal,
            onBack = onBack,
            alwaysShowTitle = true,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
fun HyperSmallTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = HyperTheme.typography.sectionTitle,
        color = HyperTheme.colors.onSurfaceSummary,
        modifier = modifier.padding(start = 26.dp, end = 26.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
fun HyperCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = HyperCardRadius,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = HyperHorizontalPadding)
            .clip(RoundedCornerShape(cornerRadius))
            .background(HyperTheme.colors.surfaceContainer),
        content = content,
    )
}

@Composable
fun HyperDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.5.dp)
            .background(HyperTheme.colors.dividerLine),
    )
}

@Composable
fun HyperArrowPreference(
    title: String,
    summary: String? = null,
    endText: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = HyperTheme.typography.itemTitle,
                color = if (enabled) colors.onSurface else colors.disabledOnSurface,
            )
            if (!summary.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = HyperTheme.typography.itemSummary,
                    color = if (enabled) colors.onSurfaceSummary else colors.disabledOnSurface,
                )
            }
        }
        if (!endText.isNullOrEmpty()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = endText,
                style = HyperTheme.typography.itemSummary,
                color = if (enabled) colors.onSurfaceSummary else colors.disabledOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        ChevronRightIcon(color = if (enabled) colors.onSurfaceAction else colors.disabledOnSurface)
    }
}

@Composable
fun HyperSwitchPreference(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = HyperTheme.typography.itemTitle,
                color = if (enabled) colors.onSurface else colors.disabledOnSurface,
            )
            if (!summary.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = HyperTheme.typography.itemSummary,
                    color = if (enabled) colors.onSurfaceSummary else colors.disabledOnSurface,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        HyperSwitch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}

/**
 * Highlighted HyperOS-style Main Switch card (similar to Miuix prominent toggle).
 */
@Composable
fun HyperMainSwitchCard(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val colors = HyperTheme.colors
    val containerColor by animateColorAsState(
        targetValue = if (checked && enabled) colors.tertiaryContainer else colors.surfaceContainer,
        label = "mainSwitchBg",
    )
    val titleColor by animateColorAsState(
        targetValue = when {
            !enabled -> colors.disabledOnSurface
            checked -> colors.onTertiaryContainer
            else -> colors.onSurface
        },
        label = "mainSwitchText",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HyperHorizontalPadding)
            .clip(RoundedCornerShape(HyperCardRadius))
            .background(containerColor)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = HyperTheme.typography.itemTitle,
            color = titleColor,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(12.dp))
        HyperSwitch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}

/**
 * Authentic Miuix / HyperOS capsule switch with spring thumb animation.
 */
@Composable
fun HyperSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val colors = HyperTheme.colors
    val trackColor by animateColorAsState(
        targetValue = when {
            checked && enabled -> colors.primary
            checked && !enabled -> colors.disabledPrimary
            !checked && enabled -> colors.surfaceContainerHigh
            else -> colors.surfaceContainerHigh.copy(alpha = 0.5f)
        },
        label = "switchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 4.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "switchThumb",
    )

    Box(
        modifier = Modifier
            .width(48.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(trackColor)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onValueChange = onCheckedChange,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (enabled) Color.White else Color.White.copy(alpha = 0.7f)),
        )
    }
}

/**
 * Authentic Miuix / HyperOS thick pill slider preference.
 */
@Composable
fun HyperSliderPreference(
    title: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int = 1,
    valueLabel: String = value.toString(),
    summary: String? = null,
    enabled: Boolean = true,
    onValueChange: (Int) -> Unit,
) {
    val colors = HyperTheme.colors
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    fun snapValue(rawX: Float): Int {
        val rawFraction = rawX / trackWidthPx
        val clamped = (if (isRtl) 1f - rawFraction else rawFraction).coerceIn(0f, 1f)
        val raw = min + clamped * (max - min)
        val stepped = if (step > 1) {
            min + (((raw - min) / step).roundToInt() * step)
        } else {
            raw.roundToInt()
        }
        return stepped.coerceIn(min, max)
    }

    val fraction = if (max > min) {
        ((value - min).toFloat() / (max - min).toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = HyperTheme.typography.itemTitle,
                    color = if (enabled) colors.onSurface else colors.disabledOnSurface,
                )
                if (!summary.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = summary,
                        style = HyperTheme.typography.itemSummary,
                        color = if (enabled) colors.onSurfaceSummary else colors.disabledOnSurface,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = valueLabel,
                style = HyperTheme.typography.itemSummary,
                color = if (enabled) colors.primary else colors.disabledOnSurface,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.sliderBackground)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(enabled, min, max, step, isRtl) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        val snapped = snapValue(offset.x)
                        if (snapped != currentValue) {
                            currentOnValueChange(snapped)
                        }
                    }
                }
                .pointerInput(enabled, min, max, step, isRtl) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val snapped = snapValue(change.position.x)
                        if (snapped != currentValue) {
                            currentOnValueChange(snapped)
                        }
                    }
                },
        ) {
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceAtLeast(0.04f))
                        .height(28.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (enabled) colors.primary else colors.disabledPrimary),
                )
            }
        }
    }
}

@Composable
fun HyperInfoCard(
    title: String? = null,
    summary: String,
) {
    val colors = HyperTheme.colors
    HyperCard {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            if (!title.isNullOrEmpty()) {
                Text(
                    text = title,
                    style = HyperTheme.typography.itemTitle,
                    color = colors.onSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = summary,
                style = HyperTheme.typography.itemSummary,
                color = colors.onSurfaceSummary,
            )
        }
    }
}

@Composable
fun HyperButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = HyperTheme.colors
    val bg = when {
        !enabled -> colors.secondaryVariant.copy(alpha = 0.5f)
        destructive -> colors.error
        primary -> colors.primary
        else -> colors.secondaryVariant
    }
    val fg = when {
        !enabled -> colors.disabledOnSurface
        destructive -> Color.White
        primary -> colors.onPrimary
        else -> colors.onSecondaryVariant
    }
    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = HyperTheme.typography.button,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HyperDialogFrame(
    onDismiss: () -> Unit,
    handleIme: Boolean = false,
    hideSelectionHandle: Boolean = false,
    content: @Composable (dismissAnimated: (afterDismiss: (() -> Unit)?) -> Unit) -> Unit,
) {
    val dismissTrigger = remember { mutableStateOf<((() -> Unit)?) -> Unit>({ onDismiss() }) }

    Dialog(
        onDismissRequest = { dismissTrigger.value(null) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val colors = HyperTheme.colors
        val density = LocalDensity.current
        val view = LocalView.current
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val scope = rememberCoroutineScope()
        val progress = remember { Animatable(0f) }
        var isDismissing by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = 420f,
                ),
            )
        }

        val dismissAnimated: ((() -> Unit)?) -> Unit = { afterDismiss ->
            if (!isDismissing) {
                isDismissing = true
                keyboardController?.hide()
                val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(view.windowToken, 0)
                focusManager.clearFocus(force = true)
                scope.launch {
                    progress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 180),
                    )
                    afterDismiss?.invoke()
                    onDismiss()
                }
            }
        }
        dismissTrigger.value = dismissAnimated

        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        DisposableEffect(dialogWindow, handleIme) {
            if (dialogWindow != null) {
                WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
                dialogWindow.setWindowAnimations(0)
                if (handleIme) {
                    @Suppress("DEPRECATION")
                    dialogWindow.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
                }
            }
            onDispose {}
        }

        val currentProgress = progress.value.coerceIn(0f, 1f)
        val targetBlurRadius = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (36f * currentProgress).roundToInt()
        } else {
            0
        }
        val targetDim = (0.28f * currentProgress * 100f).roundToInt() / 100f
        var lastBlurRadius by remember { mutableIntStateOf(-1) }
        var lastDim by remember { mutableFloatStateOf(-1f) }
        SideEffect {
            val window = dialogWindow ?: return@SideEffect
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (targetBlurRadius != lastBlurRadius) {
                    lastBlurRadius = targetBlurRadius
                    if (targetBlurRadius > 0) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    }
                    window.attributes = window.attributes.apply {
                        blurBehindRadius = targetBlurRadius
                    }
                }
                if (targetDim != lastDim) {
                    lastDim = targetDim
                    window.setDimAmount(targetDim)
                }
            }
        }

        var imeStable by remember { mutableStateOf(!handleIme) }
        if (handleIme) {
            val imeBottom = WindowInsets.ime.getBottom(density)
            val imeSrc = WindowInsets.imeAnimationSource.getBottom(density)
            val imeTarget = WindowInsets.imeAnimationTarget.getBottom(density)
            LaunchedEffect(imeBottom, imeSrc, imeTarget) {
                imeStable = false
                if (imeSrc == imeTarget) {
                    delay(70L)
                    imeStable = true
                }
            }
        }

        val showSelectionHandle = imeStable && !isDismissing && !hideSelectionHandle
        val selectionColors = remember(colors.primary, showSelectionHandle) {
            TextSelectionColors(
                handleColor = if (showSelectionHandle) colors.primary else Color.Transparent,
                backgroundColor = colors.primary.copy(alpha = 0.25f),
            )
        }

        val insets = if (handleIme) {
            WindowInsets.ime.union(WindowInsets.navigationBars)
        } else {
            WindowInsets.navigationBars
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = { dismissAnimated(null) },
                )
                .windowInsetsPadding(insets)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            HyperGlassDialogSurface(progress = { progress.value }) {
                CompositionLocalProvider(LocalTextSelectionColors provides selectionColors) {
                    content(dismissAnimated)
                }
            }
        }
    }
}

@Composable
private fun HyperGlassDialogSurface(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = HyperTheme.colors
    val density = LocalDensity.current
    val slideOffsetPx = with(density) { 64.dp.toPx() }

    val glassBg = if (colors.isDark) Color(0xCC202024) else Color(0xDCFFFFFF)
    val glassSheen = if (colors.isDark) {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.02f)),
        )
    } else {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.12f)),
        )
    }
    val glassBorder = if (colors.isDark) {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.06f)),
        )
    } else {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.95f), Color.Black.copy(alpha = 0.08f)),
        )
    }
    val shape = RoundedCornerShape(32.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = progress()
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * slideOffsetPx
                val s = 0.94f + 0.06f * p
                scaleX = s
                scaleY = s
            }
            .shadow(
                elevation = if (colors.isDark) 24.dp else 18.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.28f),
            )
            .clip(shape)
            .background(glassBg)
            .background(glassSheen)
            .border(width = 1.dp, brush = glassBorder, shape = shape)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = {},
            ),
        content = content,
    )
}

@Composable
fun HyperBottomDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = HyperTheme.colors
    HyperDialogFrame(onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(vertical = 20.dp)) {
            Text(
                text = title,
                style = HyperTheme.typography.dialogTitle,
                color = colors.onSurface,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
fun HyperInputDialog(
    title: String,
    initialValue: String,
    summary: String? = null,
    placeholder: String? = null,
    suffix: String? = null,
    numericOnly: Boolean = true,
    allowDecimal: Boolean = false,
    hideSelectionHandle: Boolean = false,
    trailingContent: (@Composable (text: String, setText: (String) -> Unit) -> Unit)? = null,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = HyperTheme.colors
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    val fieldBg = if (colors.isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.Black.copy(alpha = 0.05f)
    }
    val fieldBorder = if (colors.isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color.Black.copy(alpha = 0.10f)
    }

    HyperDialogFrame(
        onDismiss = onDismiss,
        handleIme = true,
        hideSelectionHandle = hideSelectionHandle,
    ) { dismissAnimated ->
        Column(modifier = Modifier.padding(24.dp)) {
            Text(
                text = title,
                style = HyperTheme.typography.dialogTitle,
                color = colors.onSurface,
            )
            if (!summary.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = summary,
                    style = HyperTheme.typography.itemSummary,
                    color = colors.onSurfaceSummary,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(fieldBg)
                    .border(1.dp, fieldBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (text.isEmpty() && !placeholder.isNullOrEmpty()) {
                        Text(
                            text = placeholder,
                            style = HyperTheme.typography.body,
                            color = colors.onSurfaceSummary,
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = { input ->
                            text = when {
                                !numericOnly -> input
                                allowDecimal -> {
                                    var seenSep = false
                                    buildString {
                                        for (ch in input) {
                                            when {
                                                ch.isDigit() -> append(ch)
                                                (ch == '.' || ch == ',') && !seenSep -> {
                                                    seenSep = true
                                                    append(ch)
                                                }
                                            }
                                        }
                                    }
                                }
                                else -> input.filter { it.isDigit() }
                            }
                        },
                        singleLine = true,
                        textStyle = HyperTheme.typography.body.copy(color = colors.onSurface),
                        cursorBrush = SolidColor(colors.primary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = when {
                                !numericOnly -> KeyboardType.Text
                                allowDecimal -> KeyboardType.Decimal
                                else -> KeyboardType.Number
                            },
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val trimmed = text.trim()
                                if (trimmed.isNotEmpty()) {
                                    dismissAnimated { onConfirm(trimmed) }
                                }
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (trailingContent != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    trailingContent(text) { text = it }
                } else if (!suffix.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = suffix,
                        style = HyperTheme.typography.itemSummary,
                        color = colors.onSurfaceSummary,
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HyperButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = { dismissAnimated(null) },
                    modifier = Modifier.weight(1f),
                )
                HyperButton(
                    text = stringResource(R.string.action_apply),
                    primary = true,
                    enabled = text.trim().isNotEmpty(),
                    onClick = {
                        val trimmed = text.trim()
                        if (trimmed.isNotEmpty()) {
                            dismissAnimated { onConfirm(trimmed) }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun HyperListPopup(
    expanded: Boolean,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    width: Dp = 110.dp,
) {
    val colors = HyperTheme.colors
    val density = LocalDensity.current
    val gapPx = with(density) { 4.dp.roundToPx() }
    val shape = RoundedCornerShape(16.dp)
    val popupBg = if (colors.isDark) Color(0xFF2C2C2E) else Color.White
    val popupBorder = if (colors.isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }
    var visible by remember { mutableStateOf(expanded) }
    val progress = remember { Animatable(if (expanded) 1f else 0f) }

    LaunchedEffect(expanded) {
        if (expanded) {
            visible = true
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        } else if (visible) {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 150),
            )
            visible = false
        }
    }

    if (!visible) return

    val positionProvider = remember(gapPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
                val maxY = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
                val x = (anchorBounds.right - popupContentSize.width).coerceIn(0, maxX)
                val aboveY = anchorBounds.top - popupContentSize.height - gapPx
                val y = if (aboveY >= 0) aboveY else (anchorBounds.bottom + gapPx).coerceIn(0, maxY)
                return IntOffset(x, y)
            }
        }
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = false,
            dismissOnClickOutside = true,
        ),
    ) {
        Column(
            modifier = Modifier
                .width(width)
                .graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    alpha = p
                    scaleX = 0.88f + 0.12f * p
                    scaleY = 0.88f + 0.12f * p
                    transformOrigin = TransformOrigin(1f, 1f)
                }
                .shadow(elevation = 16.dp, shape = shape)
                .clip(shape)
                .background(popupBg)
                .border(1.dp, popupBorder, shape),
        ) {
            options.forEachIndexed { index, label ->
                val isSelected = index == selectedIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isSelected) colors.tertiaryContainer.copy(alpha = 0.85f)
                            else Color.Transparent,
                        )
                        .clickable {
                            onSelect(index)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = label,
                        style = HyperTheme.typography.body,
                        color = if (isSelected) colors.onTertiaryContainer else colors.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (isSelected) {
                        CheckIcon(color = colors.primary)
                    }
                }
            }
        }
    }
}

@Composable
fun HyperArrowUpDownIcon(color: Color) {
    Canvas(modifier = Modifier.size(14.dp)) {
        val stroke = 1.6.dp.toPx()
        val cx = size.width * 0.5f
        val dx = size.width * 0.24f
        drawLine(
            color = color,
            start = Offset(cx - dx, size.height * 0.36f),
            end = Offset(cx, size.height * 0.18f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(cx, size.height * 0.18f),
            end = Offset(cx + dx, size.height * 0.36f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(cx - dx, size.height * 0.64f),
            end = Offset(cx, size.height * 0.82f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(cx, size.height * 0.82f),
            end = Offset(cx + dx, size.height * 0.64f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun HyperSingleChoiceDialog(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    subtitle: String? = null,
) {
    val colors = HyperTheme.colors
    HyperDialogFrame(onDismiss = onDismiss) { dismissAnimated ->
        Column(modifier = Modifier.padding(vertical = 20.dp)) {
            Text(
                text = title,
                style = HyperTheme.typography.dialogTitle,
                color = colors.onSurface,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    style = HyperTheme.typography.itemSummary,
                    color = colors.onSurfaceSummary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .hyperOverScrollVertical(),
            ) {
                itemsIndexed(options) { index, label ->
                    val isSelected = index == selectedIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isSelected) colors.tertiaryContainer.copy(alpha = 0.85f) else Color.Transparent)
                            .clickable { dismissAnimated { onSelect(index) } }
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            style = HyperTheme.typography.body,
                            color = if (isSelected) colors.onTertiaryContainer else colors.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                            CheckIcon(color = colors.primary)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            HyperButton(
                text = stringResource(R.string.action_cancel),
                onClick = { dismissAnimated(null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            )
        }
    }
}

@Composable
fun HyperAlertDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = HyperTheme.colors
    HyperDialogFrame(onDismiss = onDismiss) { dismissAnimated ->
        Column(modifier = Modifier.padding(24.dp)) {
            Text(
                text = title,
                style = HyperTheme.typography.dialogTitle,
                color = colors.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = message,
                style = HyperTheme.typography.body,
                color = colors.onSurfaceSecondary,
            )
            Spacer(modifier = Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (dismissText != null) {
                    HyperButton(
                        text = dismissText,
                        onClick = { dismissAnimated(null) },
                        modifier = Modifier.weight(1f),
                    )
                }
                HyperButton(
                    text = confirmText,
                    primary = true,
                    onClick = { dismissAnimated { onConfirm() } },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BackArrowIcon(color: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = 2.1.dp.toPx()
        val tipX = size.width * 0.34f
        val endX = size.width * 0.66f
        val midY = size.height * 0.5f
        drawLine(
            color = color,
            start = Offset(endX, size.height * 0.20f),
            end = Offset(tipX, midY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(tipX, midY),
            end = Offset(endX, size.height * 0.80f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun HyperInfoIcon(color: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = 1.8.dp.toPx()
        val radius = (size.minDimension - stroke) * 0.5f
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        drawCircle(
            color = color,
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = stroke),
        )
        drawCircle(
            color = color,
            radius = 1.15.dp.toPx(),
            center = Offset(cx, size.height * 0.31f),
        )
        drawLine(
            color = color,
            start = Offset(cx, size.height * 0.46f),
            end = Offset(cx, size.height * 0.71f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun ChevronRightIcon(color: Color) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val stroke = 1.8.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.35f, size.height * 0.22f),
            end = Offset(size.width * 0.68f, size.height * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.68f, size.height * 0.5f),
            end = Offset(size.width * 0.35f, size.height * 0.78f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun CheckIcon(color: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val stroke = 2.2.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.18f, size.height * 0.52f),
            end = Offset(size.width * 0.42f, size.height * 0.76f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.42f, size.height * 0.76f),
            end = Offset(size.width * 0.84f, size.height * 0.26f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

data class HyperNavTab(
    val label: String,
    val icon: (@Composable (Color) -> Unit)? = null,
)

/**
 * Floating iOS / Miuix-style liquid glass bottom navigation bar using Miuix's exact
 * PuredThinGlass (20dp blur + 3-layer AGSL blend) and sliding capsule indicator.
 */
@Composable
fun HyperGlassBottomBar(
    tabs: List<HyperNavTab>,
    selectedIndex: Int,
    pagePosition: () -> Float,
    onSelect: (Int) -> Unit,
    backdrop: HyperBackdropState? = null,
    redrawSignal: () -> Int = { 0 },
    modifier: Modifier = Modifier,
) {
    val colors = HyperTheme.colors
    val density = LocalDensity.current
    val blurRadiusPx = with(density) { 8.dp.toPx() }
    var barWidthPx by remember { mutableFloatStateOf(0f) }
    var barHeightPx by remember { mutableFloatStateOf(0f) }
    var barCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val fallbackBg = if (colors.isDark) Color(0xCC242426) else Color(0xCCF5F5F7)
    val glassRenderEffect = remember(barWidthPx, barHeightPx, blurRadiusPx, colors.isDark) {
        if (backdrop != null && barWidthPx > 1f && barHeightPx > 1f) {
            createMiuixGlassRenderEffect(
                widthPx = barWidthPx,
                heightPx = barHeightPx,
                blurRadiusPx = blurRadiusPx,
                isDark = colors.isDark,
            )
        } else {
            null
        }
    }

    val glassBorder = if (colors.isDark) {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f)),
        )
    } else {
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.85f), Color.Black.copy(alpha = 0.08f)),
        )
    }
    val indicatorBg = if (colors.isDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }

    val hasIcons = tabs.any { it.icon != null }
    val barHeight = if (hasIcons) 64.dp else 54.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .shadow(
                    elevation = if (colors.isDark) 20.dp else 14.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.20f),
                    spotColor = Color.Black.copy(alpha = 0.25f),
                )
                .clip(CircleShape)
                .onGloballyPositioned { coords ->
                    barCoordinates = coords
                    barWidthPx = coords.size.width.toFloat()
                    barHeightPx = coords.size.height.toFloat()
                },
        ) {
            if (backdrop != null && glassRenderEffect != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            renderEffect = glassRenderEffect
                            clip = true
                            shape = CircleShape
                        }
                        .drawBehind {
                            @Suppress("UNUSED_VARIABLE")
                            val trigger = redrawSignal() + (pagePosition() * 1000f).toInt()
                            val srcCoords = backdrop.coordinates
                            val dstCoords = barCoordinates
                            if (srcCoords != null && dstCoords != null &&
                                srcCoords.isAttached && dstCoords.isAttached
                            ) {
                                val offset = dstCoords.positionInWindow() - srcCoords.positionInWindow()
                                withTransform({
                                    translate(left = -offset.x, top = -offset.y)
                                }) {
                                    drawLayer(backdrop.graphicsLayer)
                                }
                            } else {
                                drawRect(fallbackBg)
                            }
                        },
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(fallbackBg),
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .border(width = 0.9.dp, brush = glassBorder, shape = CircleShape)
                    .padding(5.dp),
            ) {
                val count = tabs.size.coerceAtLeast(1)
                val tabWidth = maxWidth / count
                val tabWidthPx = with(density) { tabWidth.toPx() }

                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            val clampedPos = pagePosition().coerceIn(0f, (count - 1).toFloat())
                            translationX = tabWidthPx * clampedPos
                        }
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(indicatorBg),
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val isSelected = index == selectedIndex
                        val tint by animateColorAsState(
                            targetValue = if (isSelected) colors.primary else colors.onSurface,
                            label = "navTabTint",
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .clickable(
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() },
                                ) { onSelect(index) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (tab.icon != null) {
                                tab.icon.invoke(tint)
                                Spacer(modifier = Modifier.height(3.dp))
                            }
                            Text(
                                text = tab.label,
                                fontSize = if (tab.icon != null) 11.sp else 14.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = tint,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Outlined Brightness / Sun icon for Display tab.
 */
@Composable
fun HyperBrightnessIcon(color: Color, modifier: Modifier = Modifier.size(21.dp)) {
    Canvas(modifier = modifier) {
        val stroke = 1.75.dp.toPx()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val innerR = size.minDimension * 0.21f
        val rayStart = size.minDimension * 0.34f
        val rayEnd = size.minDimension * 0.45f

        drawCircle(
            color = color,
            radius = innerR,
            center = Offset(cx, cy),
            style = Stroke(width = stroke),
        )
        for (i in 0 until 8) {
            val angle = (i * 45.0) * PI / 180.0
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            drawLine(
                color = color,
                start = Offset(cx + rayStart * cosA, cy + rayStart * sinA),
                end = Offset(cx + rayEnd * cosA, cy + rayEnd * sinA),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Outlined Music Note icon for Audio tab.
 */
@Composable
fun HyperAudioIcon(color: Color, modifier: Modifier = Modifier.size(21.dp)) {
    Canvas(modifier = modifier) {
        val stroke = 1.75.dp.toPx()
        val w = size.width
        val h = size.height
        val r = w * 0.12f

        val leftCenter = Offset(w * 0.27f, h * 0.75f)
        val rightCenter = Offset(w * 0.72f, h * 0.67f)
        drawCircle(color = color, radius = r, center = leftCenter, style = Stroke(width = stroke))
        drawCircle(color = color, radius = r, center = rightCenter, style = Stroke(width = stroke))

        val leftStemX = leftCenter.x + r
        val rightStemX = rightCenter.x + r
        drawLine(
            color = color,
            start = Offset(leftStemX, leftCenter.y),
            end = Offset(leftStemX, h * 0.25f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(rightStemX, rightCenter.y),
            end = Offset(rightStemX, h * 0.16f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(leftStemX, h * 0.25f),
            end = Offset(rightStemX, h * 0.16f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Outlined Settings Gear icon for System tab.
 */
@Composable
fun HyperSettingsGearIcon(color: Color, modifier: Modifier = Modifier.size(21.dp)) {
    Canvas(modifier = modifier) {
        val stroke = 1.75.dp.toPx()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val centerHoleR = size.minDimension * 0.14f
        val ringR = size.minDimension * 0.30f
        val toothOuterR = size.minDimension * 0.43f

        drawCircle(
            color = color,
            radius = centerHoleR,
            center = Offset(cx, cy),
            style = Stroke(width = stroke),
        )
        drawCircle(
            color = color,
            radius = ringR,
            center = Offset(cx, cy),
            style = Stroke(width = stroke),
        )
        for (i in 0 until 8) {
            val angle = (i * 45.0) * PI / 180.0
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            drawLine(
                color = color,
                start = Offset(cx + ringR * cosA, cy + ringR * sinA),
                end = Offset(cx + toothOuterR * cosA, cy + toothOuterR * sinA),
                strokeWidth = stroke * 1.35f,
                cap = StrokeCap.Round,
            )
        }
    }
}
