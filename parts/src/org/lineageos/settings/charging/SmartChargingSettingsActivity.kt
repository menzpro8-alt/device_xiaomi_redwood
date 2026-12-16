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

package org.lineageos.settings.charging

import android.content.Intent
import android.os.Bundle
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
import org.lineageos.settings.R
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperDivider
import org.lineageos.settings.ui.HyperMainSwitchCard
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSliderPreference
import org.lineageos.settings.ui.HyperSmallTitle
import org.lineageos.settings.ui.HyperSwitchPreference

class SmartChargingSettingsActivity : BaseHyperActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                val utils = remember { ChargingUtils.getInstance(context) }
                val supported = remember { utils.isSupported }

                var enabled by remember { mutableStateOf(utils.isEnabled) }
                var limit by remember { mutableIntStateOf(utils.chargingLimit) }
                var bypass by remember { mutableStateOf(utils.isBypassChargingEnabled) }

                LaunchedEffect(resumeTick) {
                    enabled = utils.isEnabled
                    limit = utils.chargingLimit
                    bypass = utils.isBypassChargingEnabled
                }

                HyperScaffold(
                    title = stringResource(R.string.charging_control_title),
                    subtitle = stringResource(R.string.charging_control_summary),
                    onBack = { finish() },
                ) {
                    item(key = "charging_main") {
                        HyperMainSwitchCard(
                            title = stringResource(R.string.charging_control_title),
                            checked = enabled,
                            enabled = supported,
                            onCheckedChange = { checked ->
                                enabled = checked
                                utils.isEnabled = checked
                                ChargingUtils.checkService(context)
                            },
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    item(key = "charging_options") {
                        HyperSmallTitle(stringResource(R.string.charging_control_mode_title))
                        HyperCard {
                            HyperSliderPreference(
                                title = stringResource(R.string.charging_control_limit_title),
                                summary = stringResource(R.string.charging_control_limit_summary),
                                value = limit,
                                min = 60,
                                max = 100,
                                step = 5,
                                valueLabel = "$limit%",
                                enabled = supported && enabled,
                                onValueChange = { newLimit ->
                                    limit = newLimit
                                    utils.chargingLimit = newLimit
                                    val intent = Intent(context, SmartChargingService::class.java).apply {
                                        action = SmartChargingService.ACTION_RE_EVALUATE
                                    }
                                    context.startService(intent)
                                },
                            )
                            HyperDivider()
                            HyperSwitchPreference(
                                title = stringResource(R.string.fastcharge_bypass_title),
                                summary = if (supported) {
                                    stringResource(R.string.fastcharge_bypass_summary)
                                } else {
                                    stringResource(R.string.fastcharge_bypass_unavailable)
                                },
                                checked = bypass,
                                enabled = supported,
                                onCheckedChange = { newBypass ->
                                    bypass = newBypass
                                    utils.isBypassChargingEnabled = newBypass
                                    ChargingUtils.checkService(context)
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
