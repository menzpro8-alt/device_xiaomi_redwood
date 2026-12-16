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
import org.lineageos.settings.ui.BaseHyperActivity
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

class DcDimmingSettingsActivity : BaseHyperActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                val supported = remember { DcDimmingUtils.isSupported() }
                var enabled by remember {
                    mutableStateOf(DcDimmingUtils.isEnabled(context))
                }

                LaunchedEffect(resumeTick) {
                    enabled = DcDimmingUtils.isEnabled(context)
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
                                    if (DcDimmingUtils.setEnabled(context, newValue)) {
                                        enabled = newValue
                                    }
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
