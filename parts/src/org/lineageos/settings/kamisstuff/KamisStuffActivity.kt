/*
 * Copyright (C) 2025 KamiKaonashi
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

package org.lineageos.settings.kamisstuff

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.preference.PreferenceManager
import kotlinx.coroutines.launch
import org.lineageos.settings.R
import org.lineageos.settings.charging.SmartChargingSettingsActivity
import org.lineageos.settings.dirac.DiracActivity
import org.lineageos.settings.display.DcDimmingSettingsActivity
import org.lineageos.settings.display.DisplayColorActivity
import org.lineageos.settings.fps.FPSInfoService
import org.lineageos.settings.hbm.HBMActivity
import org.lineageos.settings.kcal.KcalSettingsActivity
import org.lineageos.settings.kernelmanager.KernelManagerActivity
import org.lineageos.settings.preferences.DT2WSwitchPreference
import org.lineageos.settings.refreshrate.RefreshActivity
import org.lineageos.settings.resolution.ResolutionActivity
import org.lineageos.settings.resolution.SystemResolutionActivity
import org.lineageos.settings.speaker.ClearSpeakerActivity
import org.lineageos.settings.thermal.ThermalActivity
import org.lineageos.settings.touch.TouchFeatureActivity
import org.lineageos.settings.ui.HyperArrowPreference
import org.lineageos.settings.ui.HyperAudioIcon
import org.lineageos.settings.ui.HyperBrightnessIcon
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperDivider
import org.lineageos.settings.ui.HyperGlassBottomBar
import org.lineageos.settings.ui.HyperGlassTopBar
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperNavTab
import org.lineageos.settings.ui.HyperSettingsGearIcon
import org.lineageos.settings.ui.HyperSwitchPreference
import org.lineageos.settings.ui.HyperTheme
import org.lineageos.settings.ui.hyperBackdropSource
import org.lineageos.settings.ui.hyperOverScrollVertical
import org.lineageos.settings.ui.rememberHyperBackdropState
import org.lineageos.settings.useless.UselessActivity
import org.lineageos.settings.utils.FileUtils

class KamisStuffActivity : ComponentActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                KamisStuffScreen(resumeTick = resumeTick)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}

private fun isFpsInfoServiceRunning(context: Context): Boolean {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        ?: return false
    @Suppress("DEPRECATION")
    for (service in manager.getRunningServices(Int.MAX_VALUE)) {
        if (FPSInfoService::class.java.name == service.service.className) {
            return true
        }
    }
    return false
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KamisStuffScreen(resumeTick: Int) {
    val context = LocalContext.current
    val colors = HyperTheme.colors
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    val touchPollingNode = stringResource(R.string.config_touchPollingSysNode)

    val htsrSupported = remember(touchPollingNode) {
        FileUtils.isFileReadable(touchPollingNode) && FileUtils.isFileWritable(touchPollingNode)
    }
    val dt2wSupported = remember { DT2WSwitchPreference.isSupported(context) }

    var fpsEnabled by remember { mutableStateOf(false) }
    var htsrEnabled by remember { mutableStateOf(false) }
    var dt2wEnabled by remember { mutableStateOf(false) }

    LaunchedEffect(resumeTick) {
        fpsEnabled = isFpsInfoServiceRunning(context)
        if (htsrSupported) {
            val htsrVal = FileUtils.readOneLine(touchPollingNode)?.trim()
            htsrEnabled = htsrVal == "1" || htsrVal == "480HZ"
        }
        if (dt2wSupported) {
            DT2WSwitchPreference.registerObserver(context)
            val secureVal = Settings.Secure.getInt(
                context.contentResolver,
                DT2WSwitchPreference.getSettingKey(),
                -1,
            )
            dt2wEnabled = if (secureVal != -1) {
                val enabled = secureVal == 1
                if (DT2WSwitchPreference.readFromSysfs(context) != enabled) {
                    DT2WSwitchPreference.writeToSysfs(context, enabled)
                }
                enabled
            } else {
                val enabled = DT2WSwitchPreference.readFromSysfs(context)
                DT2WSwitchPreference.syncSettings(context, enabled)
                enabled
            }
        }
    }

    val displayLabel = stringResource(R.string.tab_display)
    val audioLabel = stringResource(R.string.tab_audio)
    val systemLabel = stringResource(R.string.tab_system)
    val tabs = remember(displayLabel, audioLabel, systemLabel) {
        listOf(
            HyperNavTab(label = displayLabel, icon = { tint -> HyperBrightnessIcon(tint) }),
            HyperNavTab(label = audioLabel, icon = { tint -> HyperAudioIcon(tint) }),
            HyperNavTab(label = systemLabel, icon = { tint -> HyperSettingsGearIcon(tint) }),
        )
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val listStates = listOf(
        rememberLazyListState(),
        rememberLazyListState(),
        rememberLazyListState(),
    )
    val scope = rememberCoroutineScope()
    val backdrop = rememberHyperBackdropState()
    val density = LocalDensity.current
    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topBarHeightDp = statusTopDp + 60.dp
    val rampPx = with(density) { 48.dp.toPx() }
    val activeListState = listStates[pagerState.currentPage]
    val collapseProgress by remember(activeListState, rampPx) {
        derivedStateOf {
            if (activeListState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (activeListState.firstVisibleItemScrollOffset / rampPx).coerceIn(0f, 1f)
            }
        }
    }
    val redrawSignal = activeListState.firstVisibleItemIndex * 10000 +
        activeListState.firstVisibleItemScrollOffset

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        // Swipeable Pager (backdrop source for both GlassTopAppBar and GlassBottomBar)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .hyperBackdropSource(backdrop, colors.surface)
                .background(colors.surface),
        ) { page ->
            val pageListState = listStates[page]
            LazyColumn(
                state = pageListState,
                modifier = Modifier
                    .fillMaxSize()
                    .hyperOverScrollVertical(),
                contentPadding = PaddingValues(top = topBarHeightDp + 8.dp, bottom = 112.dp),
            ) {
                when (page) {
                        0 -> item(key = "tab_display") {
                            HyperCard {
                                HyperArrowPreference(
                                    title = stringResource(R.string.refresh_title),
                                    summary = stringResource(R.string.refresh_summary),
                                    onClick = { context.startActivity(Intent(context, RefreshActivity::class.java)) },
                                )
                                HyperDivider()
                                HyperArrowPreference(
                                    title = stringResource(R.string.upscale_title),
                                    summary = stringResource(R.string.upscale_summary),
                                    onClick = { context.startActivity(Intent(context, ResolutionActivity::class.java)) },
                                )
                                HyperDivider()
                                HyperArrowPreference(
                                    title = stringResource(R.string.advanced_settings_kcal),
                                    summary = stringResource(R.string.kcal_summary),
                                    onClick = { context.startActivity(Intent(context, KcalSettingsActivity::class.java)) },
                                )
                                HyperDivider()
                                HyperArrowPreference(
                                    title = stringResource(R.string.display_color_title),
                                    summary = stringResource(R.string.display_color_summary),
                                    onClick = { context.startActivity(Intent(context, DisplayColorActivity::class.java)) },
                                )
                                HyperDivider()
                                HyperArrowPreference(
                                    title = stringResource(R.string.system_resolution_title),
                                    summary = stringResource(R.string.system_resolution_summary_setting),
                                    onClick = { context.startActivity(Intent(context, SystemResolutionActivity::class.java)) },
                                )
                                HyperDivider()
                                HyperSwitchPreference(
                                    title = stringResource(R.string.fps_info_title),
                                    summary = stringResource(R.string.fps_info_summary),
                                    checked = fpsEnabled,
                                    onCheckedChange = { enabled ->
                                        fpsEnabled = enabled
                                        prefs.edit().putBoolean("fps_info", enabled).apply()
                                        val fpsIntent = Intent(context, FPSInfoService::class.java)
                                        if (enabled) context.startService(fpsIntent) else context.stopService(fpsIntent)
                                    },
                                )
                                HyperDivider()
                                HyperSwitchPreference(
                                    title = stringResource(R.string.high_touch_polling_title),
                                    summary = if (htsrSupported) {
                                        stringResource(R.string.high_touch_polling_summary)
                                    } else {
                                        stringResource(R.string.sysfs_node_unavailable)
                                    },
                                    checked = htsrEnabled,
                                    enabled = htsrSupported,
                                    onCheckedChange = { enabled ->
                                        if (FileUtils.writeLine(touchPollingNode, if (enabled) "1" else "0")) {
                                            htsrEnabled = enabled
                                            prefs.edit().putBoolean("high_touch_polling", enabled).apply()
                                        }
                                    },
                                )
                                HyperDivider()
                                HyperArrowPreference(
                                    title = stringResource(R.string.touch_feature_title),
                                    summary = stringResource(R.string.touch_feature_summary),
                                    onClick = { context.startActivity(Intent(context, TouchFeatureActivity::class.java)) },
                                )
                                HyperDivider()
                                HyperSwitchPreference(
                                    title = stringResource(R.string.dt2w_enable_title),
                                    summary = if (dt2wSupported) {
                                        stringResource(R.string.dt2w_enable_summary)
                                    } else {
                                        stringResource(R.string.sysfs_node_unavailable)
                                    },
                                    checked = dt2wEnabled,
                                    enabled = dt2wSupported,
                                    onCheckedChange = { enabled ->
                                        dt2wEnabled = enabled
                                        DT2WSwitchPreference.writeToSysfs(context, enabled)
                                        DT2WSwitchPreference.syncSettings(context, enabled)
                                    },
                                )
                                HyperDivider()
                                HyperArrowPreference(
                                    title = stringResource(R.string.dc_dimming_enable_title),
                                    summary = stringResource(R.string.dc_dimming_enable_summary),
                                    onClick = { context.startActivity(Intent(context, DcDimmingSettingsActivity::class.java)) },
                                )
                                HyperDivider()
                                HyperArrowPreference(
                                    title = stringResource(R.string.hbm_fragment_title),
                                    summary = stringResource(R.string.hbm_fragment_summary),
                                    onClick = { context.startActivity(Intent(context, HBMActivity::class.java)) },
                                )
                            }
                        }

                        1 -> item(key = "tab_audio") {
                            HyperCard {
                                HyperArrowPreference(
                                    title = stringResource(R.string.dirac_title),
                                    summary = stringResource(R.string.dirac_summary),
                                    onClick = { context.startActivity(Intent(context, DiracActivity::class.java)) },
                                )
                                HyperDivider()
                                HyperArrowPreference(
                                    title = stringResource(R.string.clear_speaker_title),
                                    summary = stringResource(R.string.clear_speaker_summary),
                                    onClick = { context.startActivity(Intent(context, ClearSpeakerActivity::class.java)) },
                                )
                            }
                        }

                        2 -> item(key = "tab_system") {
                            HyperCard {
                                HyperArrowPreference(
                                    title = stringResource(R.string.thermal_title),
                                    summary = stringResource(R.string.thermal_summary),
                                    onClick = { context.startActivity(Intent(context, ThermalActivity::class.java)) },
                                )
                                HyperDivider()
                                HyperArrowPreference(
                                    title = stringResource(R.string.charging_control_title),
                                    summary = stringResource(R.string.charging_control_mode_limit_summary),
                                    onClick = { context.startActivity(Intent(context, SmartChargingSettingsActivity::class.java)) },
                                )
                                HyperDivider()
                                HyperArrowPreference(
                                    title = stringResource(R.string.kernel_manager_title),
                                    summary = stringResource(R.string.kernel_manager_summary),
                                    onClick = { context.startActivity(Intent(context, KernelManagerActivity::class.java)) },
                                )
                                HyperDivider()
                                HyperArrowPreference(
                                    title = stringResource(R.string.useless_mode_title),
                                    summary = stringResource(R.string.useless_mode_summary),
                                    onClick = { context.startActivity(Intent(context, UselessActivity::class.java)) },
                                )
                            }
                        }
                    }
                }
            }

        // Floating Miuix GlassTopAppBar
        HyperGlassTopBar(
            title = stringResource(R.string.device_settings_app_name),
            collapseProgress = collapseProgress,
            backdrop = backdrop,
            redrawSignal = redrawSignal,
            onBack = null,
            alwaysShowTitle = true,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // Floating iOS / Miuix PuredThinGlass Bottom Navigation Bar
        HyperGlassBottomBar(
            tabs = tabs,
            selectedIndex = pagerState.currentPage,
            pagePosition = pagerState.currentPage + pagerState.currentPageOffsetFraction,
            backdrop = backdrop,
            redrawSignal = redrawSignal,
            onSelect = { index ->
                scope.launch {
                    pagerState.animateScrollToPage(
                        page = index,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
