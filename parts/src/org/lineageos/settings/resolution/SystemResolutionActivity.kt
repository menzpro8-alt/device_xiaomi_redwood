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

package org.lineageos.settings.resolution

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
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lineageos.settings.R
import org.lineageos.settings.ui.HyperArrowPreference
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperInfoCard
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSingleChoiceDialog

class SystemResolutionActivity : BaseHyperActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                val utils = remember { ResolutionUtils(context) }
                val entries = stringArrayResource(R.array.system_resolution_entries).toList()
                val stateMap = ResolutionUtils.SYSTEM_STATE_MAP

                var currentState by remember { mutableIntStateOf(utils.globalState) }
                var showPicker by remember { mutableStateOf(false) }

                LaunchedEffect(resumeTick) {
                    currentState = utils.currentActualState
                }

                val selectedIdx = stateMap.indexOf(currentState).coerceAtLeast(0)
                val resString = utils.getResolutionString(currentState)

                HyperScaffold(
                    title = stringResource(R.string.system_resolution_title),
                    subtitle = stringResource(R.string.system_resolution_summary, resString),
                    onBack = { finish() },
                ) {
                    item(key = "sys_res_picker") {
                        HyperCard {
                            HyperArrowPreference(
                                title = stringResource(R.string.system_resolution_title),
                                summary = resString,
                                endText = entries.getOrElse(selectedIdx) { "" },
                                onClick = { showPicker = true },
                            )
                        }
                    }
                    item(key = "sys_res_note") {
                        Spacer(modifier = Modifier.height(12.dp))
                        HyperInfoCard(summary = stringResource(R.string.system_resolution_note))
                    }
                }

                if (showPicker) {
                    HyperSingleChoiceDialog(
                        title = stringResource(R.string.system_resolution_title),
                        options = entries,
                        selectedIndex = selectedIdx,
                        onSelect = { idx ->
                            val newState = stateMap[idx]
                            if (utils.globalState != newState) {
                                utils.globalState = newState
                                currentState = newState
                            }
                        },
                        onDismiss = { showPicker = false },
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
