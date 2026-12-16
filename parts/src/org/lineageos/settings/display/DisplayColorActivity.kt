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

package org.lineageos.settings.display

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
import org.lineageos.settings.display.DisplayFeatureClient.ColorProfile
import org.lineageos.settings.ui.HyperArrowPreference
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperDivider
import org.lineageos.settings.ui.HyperInfoCard
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSingleChoiceDialog
import org.lineageos.settings.ui.HyperSwitchPreference

class DisplayColorActivity : BaseHyperActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                val supported = remember { DisplayFeatureClient.isAvailable }

                var currentProfile by remember {
                    mutableStateOf(DisplayColorUtils.getProfile(context))
                }
                var aodStandard by remember {
                    mutableStateOf(DisplayColorUtils.isAodStandardEnabled(context))
                }
                var showProfileDialog by remember { mutableStateOf(false) }

                LaunchedEffect(resumeTick) {
                    currentProfile = DisplayColorUtils.getProfile(context)
                    aodStandard = DisplayColorUtils.isAodStandardEnabled(context)
                }

                val profiles = remember { ColorProfile.entries }
                val profileLabels = listOf(
                    stringResource(R.string.display_color_default),
                    stringResource(R.string.display_color_vivid),
                    stringResource(R.string.display_color_saturated),
                    stringResource(R.string.display_color_standard),
                    stringResource(R.string.display_color_original),
                    stringResource(R.string.display_color_p3),
                    stringResource(R.string.display_color_srgb),
                )
                val selectedIndex = profiles.indexOf(currentProfile).coerceAtLeast(0)

                HyperScaffold(
                    title = stringResource(R.string.display_color_title),
                    subtitle = stringResource(R.string.display_color_summary),
                    onBack = { finish() },
                ) {
                    item(key = "color_controls") {
                        HyperCard {
                            HyperArrowPreference(
                                title = stringResource(R.string.display_color_profile_title),
                                summary = stringResource(R.string.display_color_profile_summary),
                                endText = profileLabels.getOrElse(selectedIndex) {
                                    profileLabels.first()
                                },
                                enabled = supported,
                                onClick = { showProfileDialog = true },
                            )
                            HyperDivider()
                            HyperSwitchPreference(
                                title = stringResource(R.string.display_color_aod_standard_title),
                                summary = stringResource(R.string.display_color_aod_standard_summary),
                                checked = aodStandard,
                                enabled = supported && currentProfile != ColorProfile.DEFAULT,
                                onCheckedChange = { checked ->
                                    aodStandard = checked
                                    DisplayColorUtils.setAodStandardEnabled(context, checked)
                                },
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "color_disclaimer") {
                        HyperInfoCard(
                            title = if (supported) {
                                stringResource(R.string.display_color_disclaimer_title)
                            } else {
                                null
                            },
                            summary = if (supported) {
                                stringResource(R.string.display_color_disclaimer_summary)
                            } else {
                                stringResource(R.string.display_color_unavailable)
                            },
                        )
                    }
                }

                if (showProfileDialog) {
                    HyperSingleChoiceDialog(
                        title = stringResource(R.string.display_color_profile_title),
                        options = profileLabels,
                        selectedIndex = selectedIndex,
                        onSelect = { index ->
                            val picked = profiles.getOrElse(index) { ColorProfile.DEFAULT }
                            currentProfile = picked
                            DisplayColorUtils.setProfile(context, picked)
                            showProfileDialog = false
                        },
                        onDismiss = { showProfileDialog = false },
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
