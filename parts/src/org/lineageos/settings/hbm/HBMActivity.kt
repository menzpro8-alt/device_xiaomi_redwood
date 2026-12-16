/*
 * Copyright (C) 2022-2026 The LineageOS Project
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

package org.lineageos.settings.hbm

import android.content.ComponentName
import android.os.Bundle
import android.provider.Settings
import android.service.quicksettings.TileService
import org.lineageos.settings.ui.BaseHyperActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.preference.PreferenceManager
import org.lineageos.settings.R
import org.lineageos.settings.display.DcDimmingUtils
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperDivider
import org.lineageos.settings.ui.HyperInfoCard
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSliderPreference
import org.lineageos.settings.ui.HyperSmallTitle
import org.lineageos.settings.ui.HyperSwitchPreference
import org.lineageos.settings.utils.FileUtils

class HBMActivity : BaseHyperActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }

                var dcDimmingEnabled by remember { mutableStateOf(false) }
                var hbmEnabled by remember { mutableStateOf(false) }
                var autoHbmEnabled by remember { mutableStateOf(false) }
                var threshold by remember { mutableIntStateOf(20000) }
                var disableDelay by remember { mutableIntStateOf(1) }

                LaunchedEffect(resumeTick) {
                    dcDimmingEnabled = prefs.getBoolean(DcDimmingUtils.DC_DIMMING_ENABLE_KEY, false)
                    hbmEnabled = prefs.getBoolean(HBMUtils.KEY_HBM, false) && !dcDimmingEnabled
                    autoHbmEnabled = prefs.getBoolean(HBMUtils.KEY_AUTO_HBM, false)
                    threshold = prefs.getString(HBMUtils.KEY_AUTO_HBM_THRESHOLD, "20000")?.toIntOrNull() ?: 20000
                    disableDelay = prefs.getString(HBMUtils.KEY_HBM_DISABLE_TIME, "1")?.toIntOrNull() ?: 1
                }

                HyperScaffold(
                    title = stringResource(R.string.hbm_fragment_title),
                    onBack = { finish() },
                ) {
                    item(key = "hbm_controls") {
                        HyperCard {
                            HyperSwitchPreference(
                                title = stringResource(R.string.hbm_mode_title),
                                summary = stringResource(R.string.hbm_mode_summary),
                                checked = hbmEnabled,
                                enabled = !dcDimmingEnabled,
                                onCheckedChange = { newValue ->
                                    if (dcDimmingEnabled) return@HyperSwitchPreference
                                    val node = HBMUtils.getHbmNode()
                                    if (FileUtils.writeLine(node, if (newValue) "1" else "0")) {
                                        hbmEnabled = newValue
                                        if (newValue) {
                                            // HBM is applied by the kernel at max backlight
                                            Settings.System.putInt(
                                                context.contentResolver,
                                                Settings.System.SCREEN_BRIGHTNESS,
                                                255,
                                            )
                                        }
                                        prefs.edit().putBoolean(HBMUtils.KEY_HBM, newValue).apply()
                                        TileService.requestListeningState(
                                            context,
                                            ComponentName(context, HBMModeTileService::class.java),
                                        )
                                    }
                                },
                            )
                            HyperDivider()
                            HyperSwitchPreference(
                                title = stringResource(R.string.auto_hbm_title),
                                summary = stringResource(R.string.auto_hbm_summary),
                                checked = autoHbmEnabled,
                                onCheckedChange = { newValue ->
                                    autoHbmEnabled = newValue
                                    prefs.edit().putBoolean(HBMUtils.KEY_AUTO_HBM, newValue).apply()
                                    HBMUtils.enableService(context)
                                },
                            )
                        }
                    }

                    item(key = "auto_hbm_tuning") {
                        HyperSmallTitle(stringResource(R.string.auto_hbm_title))
                        HyperCard {
                            HyperSliderPreference(
                                title = stringResource(R.string.auto_hbm_threshold_title),
                                summary = stringResource(R.string.auto_hbm_threshold_summary),
                                value = threshold,
                                min = 0,
                                max = 60000,
                                step = 1000,
                                valueLabel = "$threshold lux",
                                enabled = autoHbmEnabled,
                                onValueChange = { newVal ->
                                    threshold = newVal
                                    prefs.edit().putString(HBMUtils.KEY_AUTO_HBM_THRESHOLD, newVal.toString()).apply()
                                },
                            )
                            HyperDivider()
                            HyperSliderPreference(
                                title = stringResource(R.string.hbm_disable_time_title),
                                summary = stringResource(R.string.hbm_disable_time_summary),
                                value = disableDelay,
                                min = 1,
                                max = 10,
                                step = 1,
                                valueLabel = "${disableDelay}s",
                                enabled = autoHbmEnabled,
                                onValueChange = { newVal ->
                                    disableDelay = newVal
                                    prefs.edit().putString(HBMUtils.KEY_HBM_DISABLE_TIME, newVal.toString()).apply()
                                },
                            )
                        }
                    }

                    item(key = "hbm_warning") {
                        Spacer(modifier = Modifier.height(12.dp))
                        HyperInfoCard(summary = stringResource(R.string.hbm_mode_warning))
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}
