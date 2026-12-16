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

package org.lineageos.settings.touch

import android.os.Bundle
import org.lineageos.settings.ui.BaseHyperActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import org.lineageos.settings.ui.HyperArrowPreference
import org.lineageos.settings.ui.HyperButton
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperDivider
import org.lineageos.settings.ui.HyperInfoCard
import org.lineageos.settings.ui.HyperMainSwitchCard
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSingleChoiceDialog
import org.lineageos.settings.ui.HyperSliderPreference
import org.lineageos.settings.ui.HyperSmallTitle

class TouchFeatureActivity : BaseHyperActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                val supported = remember { TouchFeatureClient.isAvailable }

                var gameModeEnabled by remember {
                    mutableStateOf(TouchFeatureUtils.isGameModeEnabled(context))
                }
                var sensitivity by remember {
                    mutableIntStateOf(TouchFeatureUtils.getSensitivity(context))
                }
                var tolerance by remember {
                    mutableIntStateOf(TouchFeatureUtils.getTolerance(context))
                }
                var edgeFilter by remember {
                    mutableIntStateOf(TouchFeatureUtils.getEdgeFilter(context))
                }
                var showEdgeDialog by remember { mutableStateOf(false) }

                LaunchedEffect(resumeTick) {
                    gameModeEnabled = TouchFeatureUtils.isGameModeEnabled(context)
                    sensitivity = TouchFeatureUtils.getSensitivity(context)
                    tolerance = TouchFeatureUtils.getTolerance(context)
                    edgeFilter = TouchFeatureUtils.getEdgeFilter(context)
                }

                val edgeOptions = listOf(
                    stringResource(R.string.touch_feature_edge_off),
                    stringResource(R.string.touch_feature_edge_low),
                    stringResource(R.string.touch_feature_edge_medium),
                    stringResource(R.string.touch_feature_edge_high),
                )
                val controlsEnabled = supported && gameModeEnabled

                HyperScaffold(
                    title = stringResource(R.string.touch_feature_title),
                    subtitle = stringResource(R.string.touch_feature_summary),
                    onBack = { finish() },
                ) {
                    item(key = "touch_main") {
                        HyperMainSwitchCard(
                            title = stringResource(R.string.touch_feature_game_mode_title),
                            checked = gameModeEnabled,
                            enabled = supported,
                            onCheckedChange = { checked ->
                                gameModeEnabled = checked
                                TouchFeatureUtils.setGameModeEnabled(context, checked)
                            },
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    item(key = "touch_tuning") {
                        HyperSmallTitle(stringResource(R.string.touch_feature_tuning_section))
                        HyperCard {
                            HyperSliderPreference(
                                title = stringResource(R.string.touch_feature_sensitivity_title),
                                summary = stringResource(R.string.touch_feature_sensitivity_summary),
                                value = sensitivity,
                                min = TouchFeatureClient.SENSITIVITY_MIN,
                                max = TouchFeatureClient.SENSITIVITY_MAX,
                                step = 1,
                                valueLabel = stringResource(
                                    R.string.touch_feature_level_format,
                                    sensitivity,
                                ),
                                enabled = controlsEnabled,
                                onValueChange = { newVal ->
                                    sensitivity = newVal
                                    TouchFeatureUtils.setSensitivity(context, newVal)
                                },
                            )
                            HyperDivider()
                            HyperSliderPreference(
                                title = stringResource(R.string.touch_feature_tolerance_title),
                                summary = stringResource(R.string.touch_feature_tolerance_summary),
                                value = tolerance,
                                min = TouchFeatureClient.TOLERANCE_MIN,
                                max = TouchFeatureClient.TOLERANCE_MAX,
                                step = 1,
                                valueLabel = stringResource(
                                    R.string.touch_feature_level_format,
                                    tolerance,
                                ),
                                enabled = controlsEnabled,
                                onValueChange = { newVal ->
                                    tolerance = newVal
                                    TouchFeatureUtils.setTolerance(context, newVal)
                                },
                            )
                            HyperDivider()
                            HyperArrowPreference(
                                title = stringResource(R.string.touch_feature_edge_filter_title),
                                summary = stringResource(R.string.touch_feature_edge_filter_summary),
                                endText = edgeOptions.getOrElse(edgeFilter) { edgeOptions.first() },
                                enabled = controlsEnabled,
                                onClick = { showEdgeDialog = true },
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "touch_reset") {
                        HyperButton(
                            text = stringResource(R.string.touch_feature_reset_defaults),
                            onClick = {
                                TouchFeatureUtils.resetDefaults(context)
                                sensitivity = TouchFeatureUtils.getSensitivity(context)
                                tolerance = TouchFeatureUtils.getTolerance(context)
                                edgeFilter = TouchFeatureUtils.getEdgeFilter(context)
                            },
                            enabled = controlsEnabled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "touch_info") {
                        HyperInfoCard(
                            summary = if (supported) {
                                stringResource(R.string.touch_feature_info_footer)
                            } else {
                                stringResource(R.string.touch_feature_unavailable)
                            },
                        )
                    }
                }

                if (showEdgeDialog) {
                    HyperSingleChoiceDialog(
                        title = stringResource(R.string.touch_feature_edge_filter_title),
                        options = edgeOptions,
                        selectedIndex = edgeFilter,
                        onSelect = { index ->
                            edgeFilter = index
                            TouchFeatureUtils.setEdgeFilter(context, index)
                            showEdgeDialog = false
                        },
                        onDismiss = { showEdgeDialog = false },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}
