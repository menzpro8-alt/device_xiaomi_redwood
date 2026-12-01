/*
 * Copyright (C) 2018-2026 The LineageOS Project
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

package org.lineageos.settings.display

import android.content.ComponentName
import android.os.Bundle
import android.service.quicksettings.TileService
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.preference.PreferenceManager
import org.lineageos.settings.R
import org.lineageos.settings.hbm.HBMModeTileService
import org.lineageos.settings.hbm.HBMUtils
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSwitchPreference
import org.lineageos.settings.utils.FileUtils

class DcDimmingSettingsActivity : ComponentActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
                val supported = remember { FileUtils.fileExists(DcDimmingUtils.DC_DIMMING_NODE) }
                var enabled by remember {
                    mutableStateOf(prefs.getBoolean(DcDimmingUtils.DC_DIMMING_ENABLE_KEY, false))
                }

                LaunchedEffect(resumeTick) {
                    enabled = prefs.getBoolean(DcDimmingUtils.DC_DIMMING_ENABLE_KEY, false)
                }

                HyperScaffold(
                    title = stringResource(R.string.dc_dimming_enable_title),
                    onBack = { finish() },
                ) {
                    item(key = "dc_dimming_card") {
                        HyperCard {
                            HyperSwitchPreference(
                                title = stringResource(R.string.dc_dimming_enable_title),
                                summary = if (supported) {
                                    stringResource(R.string.dc_dimming_enable_summary)
                                } else {
                                    stringResource(R.string.dc_dimming_enable_summary_not_supported)
                                },
                                checked = enabled,
                                enabled = supported,
                                onCheckedChange = { newValue ->
                                    enabled = newValue
                                    FileUtils.writeLine(DcDimmingUtils.DC_DIMMING_NODE, if (newValue) "1" else "0")
                                    prefs.edit().putBoolean(DcDimmingUtils.DC_DIMMING_ENABLE_KEY, newValue).apply()
                                    if (newValue) {
                                        FileUtils.writeLine(HBMUtils.getHbmNode(), "0")
                                        prefs.edit().putBoolean(HBMUtils.KEY_HBM, false).apply()
                                        TileService.requestListeningState(
                                            context,
                                            ComponentName(context, HBMModeTileService::class.java),
                                        )
                                    }
                                    TileService.requestListeningState(
                                        context,
                                        ComponentName(context, DcDimmingTileService::class.java),
                                    )
                                },
                            )
                        }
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
