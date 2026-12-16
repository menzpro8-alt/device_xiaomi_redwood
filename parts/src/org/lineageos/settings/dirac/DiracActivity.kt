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

package org.lineageos.settings.dirac

import android.os.Bundle
import android.util.Log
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
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.preference.PreferenceManager
import org.lineageos.settings.R
import org.lineageos.settings.ui.HyperArrowPreference
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperDivider
import org.lineageos.settings.ui.HyperMainSwitchCard
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSingleChoiceDialog
import org.lineageos.settings.ui.HyperSmallTitle
import org.lineageos.settings.ui.HyperSwitchPreference

class DiracActivity : BaseHyperActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
                val diracUtils = remember {
                    try {
                        DiracUtils.getInstance(context)
                    } catch (e: Exception) {
                        Log.d("DiracActivity", "Dirac is not present in system")
                        null
                    }
                }

                val sceneEntries = stringArrayResource(R.array.scenario_selector_titles).toList()
                val sceneValues = stringArrayResource(R.array.scenario_selector_values).toList()
                val headsetEntries = stringArrayResource(R.array.dirac_headset_pref_entries).toList()
                val headsetValues = stringArrayResource(R.array.dirac_headset_pref_values).toList()
                val presetEntries = stringArrayResource(R.array.dirac_preset_pref_entries).toList()
                val presetValues = stringArrayResource(R.array.dirac_preset_pref_values).toList()

                var enabled by remember { mutableStateOf(diracUtils?.isDiracEnabled == true) }
                var hifiEnabled by remember { mutableStateOf(diracUtils?.hifiMode == true) }
                var selectedScene by remember {
                    mutableStateOf(prefs.getString("scenario_selection", "4") ?: "4")
                }
                var selectedHeadset by remember {
                    mutableStateOf(prefs.getString("dirac_headset_pref", "0") ?: "0")
                }
                var selectedPreset by remember {
                    mutableStateOf(prefs.getString("dirac_preset_pref", "0,0,0,0,0,0,0") ?: "0,0,0,0,0,0,0")
                }

                var activeDialog by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(resumeTick) {
                    if (diracUtils != null) {
                        enabled = diracUtils.isDiracEnabled
                        hifiEnabled = diracUtils.hifiMode
                    }
                }

                val sceneIdx = sceneValues.indexOf(selectedScene).coerceAtLeast(0)
                val headsetIdx = headsetValues.indexOf(selectedHeadset).coerceAtLeast(0)
                val presetIdx = presetValues.indexOf(selectedPreset).coerceAtLeast(0)

                HyperScaffold(
                    title = stringResource(R.string.dirac_title),
                    subtitle = stringResource(R.string.dirac_summary),
                    onBack = { finish() },
                ) {
                    item(key = "dirac_main_switch") {
                        HyperMainSwitchCard(
                            title = stringResource(R.string.dirac_enable),
                            checked = enabled,
                            enabled = diracUtils != null,
                            onCheckedChange = { checked ->
                                val utils = diracUtils ?: return@HyperMainSwitchCard
                                enabled = checked
                                utils.setEnabled(checked)
                                if (!checked) {
                                    hifiEnabled = false
                                    utils.setHifiMode(0)
                                }
                            },
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "dirac_options") {
                        HyperCard {
                            HyperArrowPreference(
                                title = stringResource(R.string.music_headset_scenario_select),
                                endText = sceneEntries.getOrElse(sceneIdx) { "" },
                                enabled = diracUtils != null && enabled,
                                onClick = { activeDialog = "scene" },
                            )
                            HyperDivider()
                            HyperArrowPreference(
                                title = stringResource(R.string.dirac_headset_title),
                                endText = headsetEntries.getOrElse(headsetIdx) { "" },
                                enabled = diracUtils != null && enabled && !hifiEnabled,
                                onClick = { activeDialog = "headset" },
                            )
                            HyperDivider()
                            HyperArrowPreference(
                                title = stringResource(R.string.dirac_preset_title),
                                endText = presetEntries.getOrElse(presetIdx) { "" },
                                enabled = diracUtils != null && enabled && !hifiEnabled,
                                onClick = { activeDialog = "preset" },
                            )
                        }
                    }

                    item(key = "dirac_hifi") {
                        HyperSmallTitle(stringResource(R.string.dirac_hifi_title))
                        HyperCard {
                            HyperSwitchPreference(
                                title = stringResource(R.string.dirac_hifi_enable_title),
                                summary = stringResource(R.string.dirac_hifi_summary),
                                checked = hifiEnabled,
                                enabled = diracUtils != null && enabled,
                                onCheckedChange = { checked ->
                                    val utils = diracUtils ?: return@HyperSwitchPreference
                                    hifiEnabled = checked
                                    utils.setHifiMode(if (checked) 1 else 0)
                                },
                            )
                        }
                    }
                }

                when (activeDialog) {
                    "scene" -> HyperSingleChoiceDialog(
                        title = stringResource(R.string.music_headset_scenario_select),
                        options = sceneEntries,
                        selectedIndex = sceneIdx,
                        onSelect = { idx ->
                            val value = sceneValues[idx]
                            selectedScene = value
                            prefs.edit().putString("scenario_selection", value).apply()
                            value.toIntOrNull()?.let { diracUtils?.setScenario(it) }
                        },
                        onDismiss = { activeDialog = null },
                    )

                    "headset" -> HyperSingleChoiceDialog(
                        title = stringResource(R.string.dirac_headset_title),
                        options = headsetEntries,
                        selectedIndex = headsetIdx,
                        onSelect = { idx ->
                            val value = headsetValues[idx]
                            selectedHeadset = value
                            prefs.edit().putString("dirac_headset_pref", value).apply()
                            value.toIntOrNull()?.let { diracUtils?.setHeadsetType(it) }
                        },
                        onDismiss = { activeDialog = null },
                    )

                    "preset" -> HyperSingleChoiceDialog(
                        title = stringResource(R.string.dirac_preset_title),
                        options = presetEntries,
                        selectedIndex = presetIdx,
                        onSelect = { idx ->
                            val value = presetValues[idx]
                            selectedPreset = value
                            prefs.edit().putString("dirac_preset_pref", value).apply()
                            diracUtils?.setLevel(value)
                        },
                        onDismiss = { activeDialog = null },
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
