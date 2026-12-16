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

import android.app.Activity
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

/**
 * Color palette modeled directly after Miuix (HyperOS) Light & Dark themes.
 */
@Immutable
data class HyperColors(
    val primary: Color,
    val onPrimary: Color,
    val disabledPrimary: Color,
    val surface: Color,
    val onSurface: Color,
    val onSurfaceSecondary: Color,
    val onSurfaceSummary: Color,
    val onSurfaceAction: Color,
    val disabledOnSurface: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val secondaryVariant: Color,
    val onSecondaryVariant: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val dividerLine: Color,
    val sliderBackground: Color,
    val windowDimming: Color,
    val error: Color,
    val isDark: Boolean,
)

private val HyperLightColors = HyperColors(
    primary = Color(0xFF3482FF),
    onPrimary = Color.White,
    disabledPrimary = Color(0xFFC2D9FF),
    surface = Color(0xFFF7F7F7),
    onSurface = Color(0xFF000000),
    onSurfaceSecondary = Color(0xCC000000),
    onSurfaceSummary = Color(0x99000000),
    onSurfaceAction = Color(0x66000000),
    disabledOnSurface = Color(0xFFB2B2B2),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFE8E8E8),
    secondaryVariant = Color(0xFFF0F0F0),
    onSecondaryVariant = Color(0xFF303030),
    tertiaryContainer = Color(0xFFEAF2FF),
    onTertiaryContainer = Color(0xFF3482FF),
    dividerLine = Color(0xFFE0E0E0),
    sliderBackground = Color(0x14000000),
    windowDimming = Color.Black.copy(alpha = 0.30f),
    error = Color(0xFFE94634),
    isDark = false,
)

private val HyperDarkColors = HyperColors(
    primary = Color(0xFF277AF7),
    onPrimary = Color.White,
    disabledPrimary = Color(0xFF253E64),
    surface = Color.Black,
    onSurface = Color(0xFFF2F2F2),
    onSurfaceSecondary = Color(0xCCFFFFFF),
    onSurfaceSummary = Color(0x80FFFFFF),
    onSurfaceAction = Color(0x66FFFFFF),
    disabledOnSurface = Color(0xFF666666),
    surfaceContainer = Color(0xFF1F1F1F),
    surfaceContainerHigh = Color(0xFF2D2D2D),
    secondaryVariant = Color(0xFF333333),
    onSecondaryVariant = Color(0xFFD9D9D9),
    tertiaryContainer = Color(0xFF2B3B54),
    onTertiaryContainer = Color(0xFF4788FF),
    dividerLine = Color(0xFF333333),
    sliderBackground = Color(0x26FFFFFF),
    windowDimming = Color.Black.copy(alpha = 0.60f),
    error = Color(0xFFE94634),
    isDark = true,
)

@Immutable
data class HyperTypography(
    val largeTitle: TextStyle = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Normal),
    val topBarTitle: TextStyle = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium),
    val itemTitle: TextStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    val itemSummary: TextStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp),
    val sectionTitle: TextStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
    val button: TextStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
    val dialogTitle: TextStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    val body: TextStyle = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 21.sp),
)

private val DefaultHyperTypography = HyperTypography()

val LocalHyperColors = staticCompositionLocalOf { HyperLightColors }
val LocalHyperTypography = staticCompositionLocalOf { DefaultHyperTypography }

object HyperTheme {
    val colors: HyperColors
        @Composable get() = LocalHyperColors.current

    val typography: HyperTypography
        @Composable get() = LocalHyperTypography.current
}

@OptIn(ExperimentalFoundationApi::class)
@Suppress("DEPRECATION")
@Composable
fun HyperMiuixTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) HyperDarkColors else HyperLightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.statusBarColor = AndroidColor.TRANSPARENT
            window.navigationBarColor = AndroidColor.TRANSPARENT
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalHyperColors provides colors,
        LocalHyperTypography provides DefaultHyperTypography,
        LocalOverscrollConfiguration provides null,
        content = content,
    )
}
