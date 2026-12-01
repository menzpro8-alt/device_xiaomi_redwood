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

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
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
    collapseProgress: Float,
    backdrop: HyperBackdropState,
    redrawSignal: Int,
    onBack: (() -> Unit)? = null,
    alwaysShowTitle: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = HyperTheme.colors
    val density = LocalDensity.current
    val blurRadiusPx = with(density) { 8.dp.toPx() }
    val clampedProgress = collapseProgress.coerceIn(0f, 1f)

    var barWidthPx by remember { mutableFloatStateOf(0f) }
    var barHeightPx by remember { mutableFloatStateOf(0f) }
    var barCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val glassRenderEffect = remember(barWidthPx, barHeightPx, blurRadiusPx, colors.isDark) {
        if (barWidthPx > 1f && barHeightPx > 1f) {
            createMiuixGlassRenderEffect(
                widthPx = barWidthPx,
                heightPx = barHeightPx,
                blurRadiusPx = blurRadiusPx,
                isDark = colors.isDark,
                cornerRadiusPx = 0f,
            )
        } else {
            null
        }
    }

    val topScrimBrush = remember(colors.surface, colors.isDark) {
        Brush.verticalGradient(
            0.0f to colors.surface.copy(alpha = if (colors.isDark) 0.72f else 0.78f),
            0.78f to colors.surface.copy(alpha = if (colors.isDark) 0.45f else 0.50f),
            1.0f to Color.Transparent,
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
                barCoordinates = coords
                barWidthPx = coords.size.width.toFloat()
                barHeightPx = coords.size.height.toFloat()
            },
    ) {
        // Progressive live blurred backdrop band (fades in smoothly when scrolling)
        if (clampedProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        alpha = clampedProgress
                        if (glassRenderEffect != null) {
                            renderEffect = glassRenderEffect
                            clip = true
                        }
                    }
                    .drawBehind {
                        @Suppress("UNUSED_VARIABLE")
                        val trigger = redrawSignal
                        val srcCoords = backdrop.coordinates
                        val dstCoords = barCoordinates
                        if (glassRenderEffect != null && srcCoords != null && dstCoords != null &&
                            srcCoords.isAttached && dstCoords.isAttached
                        ) {
                            val offset = dstCoords.positionInWindow() - srcCoords.positionInWindow()
                            withTransform({
                                translate(left = -offset.x, top = -offset.y)
                            }) {
                                drawLayer(backdrop.graphicsLayer)
                            }
                        } else {
                            drawRect(colors.surface.copy(alpha = 0.88f))
                        }
                    },
            )
            // Soft bottom fade scrim so scrolling cards dissolve cleanly under the glass bar
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = clampedProgress }
                    .background(topScrimBrush),
            )
        }

        // Top bar controls (status bar inset + 60dp row with centered title)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(60.dp)
                .padding(horizontal = 12.dp),
        ) {
            if (onBack != null) {
                // Miuix 44dp circular GlassIconButton
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(44.dp)
                        .shadow(
                            elevation = if (colors.isDark) 10.dp else 6.dp,
                            shape = CircleShape,
                            ambientColor = Color.Black.copy(alpha = 0.16f),
                            spotColor = Color.Black.copy(alpha = 0.20f),
                        )
                        .clip(CircleShape)
                        .background(buttonGlassBg)
                        .border(width = 0.85.dp, brush = buttonGlassBorder, shape = CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    BackArrowIcon(color = colors.onSurface)
                }
            }

            val titleAlpha = if (alwaysShowTitle) 1f else clampedProgress
            val titleTranslationY = if (alwaysShowTitle) 0f else (1f - clampedProgress) * 10f
            if (titleAlpha > 0.02f) {
                Text(
                    text = title,
                    style = HyperTheme.typography.topBarTitle,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 56.dp)
                        .graphicsLayer {
                            alpha = titleAlpha
                            translationY = titleTranslationY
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
    val rampPx = with(density) { 48.dp.toPx() }

    val collapseProgress by remember(rampPx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / rampPx).coerceIn(0f, 1f)
            }
        }
    }
    val redrawSignal = listState.firstVisibleItemIndex * 10000 +
        listState.firstVisibleItemScrollOffset

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .hyperBackdropSource(backdrop, colors.surface)
                .background(colors.surface)
                .hyperOverScrollVertical(),
            contentPadding = PaddingValues(
                top = topBarHeightDp,
                bottom = 32.dp,
            ),
        ) {
            item(key = "__hyper_large_header__") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = (1f - collapseProgress * 1.25f).coerceIn(0f, 1f) }
                        .padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 14.dp),
                ) {
                    Text(
                        text = title,
                        style = HyperTheme.typography.largeTitle,
                        color = colors.onSurface,
                    )
                    if (!subtitle.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = subtitle,
                            style = HyperTheme.typography.itemSummary,
                            color = colors.onSurfaceSummary,
                        )
                    }
                }
            }
            content()
            item(key = "__hyper_nav_spacer__") {
                Spacer(modifier = Modifier.navigationBarsPadding())
            }
        }

        HyperGlassTopBar(
            title = title,
            collapseProgress = collapseProgress,
            backdrop = backdrop,
            redrawSignal = redrawSignal,
            onBack = onBack,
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
            .clickable(
                enabled = enabled,
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
            ) { onCheckedChange(!checked) },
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
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    fun snapValue(fraction: Float): Int {
        val clamped = fraction.coerceIn(0f, 1f)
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
                .pointerInput(enabled, min, max, step) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        currentOnValueChange(snapValue(offset.x / trackWidthPx))
                    }
                }
                .pointerInput(enabled, min, max, step) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        currentOnValueChange(snapValue(change.position.x / trackWidthPx))
                    }
                },
        ) {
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

@Composable
private fun ApplyDialogBlurBehind(blurRadiusPx: Int = 36) {
    val view = LocalView.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply {
                blurBehindRadius = blurRadiusPx
            }
            window.setDimAmount(0.28f)
        }
    }
}

@Composable
private fun HyperGlassDialogSurface(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = HyperTheme.colors
    val density = LocalDensity.current
    val enterProgress = remember { Animatable(0f) }
    val slideOffsetPx = with(density) { 64.dp.toPx() }
    LaunchedEffect(Unit) {
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.85f,
                stiffness = 420f,
            ),
        )
    }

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
                val p = enterProgress.value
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
fun HyperSingleChoiceDialog(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = HyperTheme.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ApplyDialogBlurBehind()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismiss,
                )
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            HyperGlassDialogSurface(modifier = Modifier.padding(vertical = 0.dp)) {
                Column(modifier = Modifier.padding(vertical = 20.dp)) {
                    Text(
                        text = title,
                        style = HyperTheme.typography.dialogTitle,
                        color = colors.onSurface,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    )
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
                                    .clickable {
                                        onSelect(index)
                                        onDismiss()
                                    }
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
                        destructive = true,
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                    )
                }
            }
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
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        ApplyDialogBlurBehind()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismiss,
                )
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            HyperGlassDialogSurface {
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
                                destructive = true,
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        HyperButton(
                            text = confirmText,
                            primary = true,
                            onClick = onConfirm,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BackArrowIcon(color: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = 2.dp.toPx()
        val midY = size.height / 2f
        drawLine(
            color = color,
            start = Offset(size.width * 0.2f, midY),
            end = Offset(size.width * 0.85f, midY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.2f, midY),
            end = Offset(size.width * 0.48f, size.height * 0.22f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.2f, midY),
            end = Offset(size.width * 0.48f, size.height * 0.78f),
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
    val icon: @Composable (Color) -> Unit,
)

/**
 * Floating iOS / Miuix-style liquid glass bottom navigation bar using Miuix's exact
 * PuredThinGlass (20dp blur + 3-layer AGSL blend) and sliding capsule indicator.
 */
@Composable
fun HyperGlassBottomBar(
    tabs: List<HyperNavTab>,
    selectedIndex: Int,
    pagePosition: Float,
    onSelect: (Int) -> Unit,
    backdrop: HyperBackdropState? = null,
    redrawSignal: Int = 0,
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
    // Matches Miuix GlassNavigationBarDefaults.indicatorColor()
    val indicatorBg = if (colors.isDark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }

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
                .height(64.dp)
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
            // Live Miuix PuredThinGlass backdrop layer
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
                            val trigger = redrawSignal + (pagePosition * 1000f).toInt()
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

            // Specular outer glass rim + interactive tabs
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .border(width = 0.9.dp, brush = glassBorder, shape = CircleShape)
                    .padding(5.dp),
            ) {
                val count = tabs.size.coerceAtLeast(1)
                val tabWidth = maxWidth / count
                val clampedPos = pagePosition.coerceIn(0f, (count - 1).toFloat())

                // Live sliding glass indicator pill (Miuix GlassNavigationIndicator style)
                Box(
                    modifier = Modifier
                        .offset(x = tabWidth * clampedPos)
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
                            tab.icon(tint)
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = tab.label,
                                fontSize = 11.sp,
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

        // Left & right note heads (outlined circles)
        val leftCenter = Offset(w * 0.27f, h * 0.75f)
        val rightCenter = Offset(w * 0.72f, h * 0.67f)
        drawCircle(color = color, radius = r, center = leftCenter, style = Stroke(width = stroke))
        drawCircle(color = color, radius = r, center = rightCenter, style = Stroke(width = stroke))

        // Vertical stems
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
        // Top connecting beam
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

        // Inner hole & main gear ring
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
        // 8 gear teeth around the ring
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
