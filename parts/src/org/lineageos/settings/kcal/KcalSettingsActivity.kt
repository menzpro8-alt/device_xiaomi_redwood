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

package org.lineageos.settings.kcal

import android.content.Context
import android.os.Bundle
import android.provider.Settings
import org.lineageos.settings.ui.BaseHyperActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lineageos.settings.R
import org.lineageos.settings.ui.HyperButton
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperCardRadius
import org.lineageos.settings.ui.HyperDivider
import org.lineageos.settings.ui.HyperHorizontalPadding
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSingleChoiceDialog
import org.lineageos.settings.ui.HyperSliderPreference
import org.lineageos.settings.ui.HyperSmallTitle
import org.lineageos.settings.ui.HyperSwitchPreference
import org.lineageos.settings.utils.FileUtils

class KcalSettingsActivity : BaseHyperActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                val cr = context.contentResolver

                val kcalRed = stringResource(R.string.config_kcalRedSysNode)
                val kcalGreen = stringResource(R.string.config_kcalGreenSysNode)
                val kcalBlue = stringResource(R.string.config_kcalBlueSysNode)
                val kcalSat = stringResource(R.string.config_kcalSatSysNode)
                val kcalVal = stringResource(R.string.config_kcalValSysNode)
                val kcalCont = stringResource(R.string.config_kcalContSysNode)
                val kcalHue = stringResource(R.string.config_kcalHueSysNode)

                val presetEntries = stringArrayResource(R.array.preset_enteries).toList()
                val presetValues = stringArrayResource(R.array.preset_values).toList()

                var setOnBoot by remember { mutableStateOf(false) }
                var grayscale by remember { mutableStateOf(false) }
                var red by remember { mutableIntStateOf(KcalController.RED_DEFAULT) }
                var green by remember { mutableIntStateOf(KcalController.GREEN_DEFAULT) }
                var blue by remember { mutableIntStateOf(KcalController.BLUE_DEFAULT) }
                var saturation by remember { mutableIntStateOf(KcalController.SATURATION_DEFAULT) }
                var value by remember { mutableIntStateOf(KcalController.VALUE_DEFAULT) }
                var contrast by remember { mutableIntStateOf(KcalController.CONTRAST_DEFAULT) }
                var hue by remember { mutableIntStateOf(KcalController.HUE_DEFAULT) }

                var previewIndex by remember { mutableIntStateOf(0) }
                var showPresets by remember { mutableStateOf(false) }

                fun readSysfsInt(path: String, key: String, def: Int): Int {
                    val line = FileUtils.readOneLine(path)
                    if (line != null) {
                        line.trim().toIntOrNull()?.let { return it }
                    }
                    return Settings.Secure.getInt(cr, key, def)
                }

                fun applyPresetString(preset: String) {
                    val parts = preset.split(" ")
                    if (parts.size < 7) return
                    val r = parts[0].toIntOrNull() ?: return
                    val g = parts[1].toIntOrNull() ?: return
                    val b = parts[2].toIntOrNull() ?: return
                    val s = parts[3].toIntOrNull() ?: return
                    val v = parts[4].toIntOrNull() ?: return
                    val c = parts[5].toIntOrNull() ?: return
                    val h = parts[6].toIntOrNull() ?: return

                    red = r; green = g; blue = b; saturation = s; value = v; contrast = c; hue = h

                    Settings.Secure.putInt(cr, KcalController.PREF_RED, r)
                    Settings.Secure.putInt(cr, KcalController.PREF_GREEN, g)
                    Settings.Secure.putInt(cr, KcalController.PREF_BLUE, b)
                    Settings.Secure.putInt(cr, KcalController.PREF_SATURATION, s)
                    Settings.Secure.putInt(cr, KcalController.PREF_VALUE, v)
                    Settings.Secure.putInt(cr, KcalController.PREF_CONTRAST, c)
                    Settings.Secure.putInt(cr, KcalController.PREF_HUE, h)

                    FileUtils.setValue(kcalRed, r)
                    FileUtils.setValue(kcalGreen, g)
                    FileUtils.setValue(kcalBlue, b)
                    FileUtils.setValue(kcalSat, if (grayscale) 0 else s)
                    FileUtils.setValue(kcalVal, v)
                    FileUtils.setValue(kcalCont, c)
                    FileUtils.setValue(kcalHue, h)
                }

                LaunchedEffect(resumeTick) {
                    setOnBoot = Settings.Secure.getInt(cr, KcalController.PREF_SETONBOOT, 0) == 1
                    red = readSysfsInt(kcalRed, KcalController.PREF_RED, KcalController.RED_DEFAULT)
                    green = readSysfsInt(kcalGreen, KcalController.PREF_GREEN, KcalController.GREEN_DEFAULT)
                    blue = readSysfsInt(kcalBlue, KcalController.PREF_BLUE, KcalController.BLUE_DEFAULT)
                    val sysfsSat = readSysfsInt(kcalSat, KcalController.PREF_SATURATION, KcalController.SATURATION_DEFAULT)
                    value = readSysfsInt(kcalVal, KcalController.PREF_VALUE, KcalController.VALUE_DEFAULT)
                    contrast = readSysfsInt(kcalCont, KcalController.PREF_CONTRAST, KcalController.CONTRAST_DEFAULT)
                    hue = readSysfsInt(kcalHue, KcalController.PREF_HUE, KcalController.HUE_DEFAULT)
                    grayscale = sysfsSat == 0 &&
                        Settings.Secure.getInt(cr, KcalController.PREF_GRAYSCALE, 0) == 1
                    saturation = if (grayscale) {
                        Settings.Secure.getInt(cr, KcalController.PREF_SATURATION, KcalController.SATURATION_DEFAULT)
                    } else {
                        sysfsSat
                    }
                }

                HyperScaffold(
                    title = stringResource(R.string.advanced_settings_kcal),
                    onBack = { finish() },
                ) {
                    item(key = "kcal_preview") {
                        val imgRes = if (previewIndex == 0) R.drawable.kcal_image_one else R.drawable.kcal_image_two
                        Image(
                            painter = painterResource(imgRes),
                            contentDescription = "KCAL Preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = HyperHorizontalPadding)
                                .height(190.dp)
                                .clip(RoundedCornerShape(HyperCardRadius))
                                .clickable { previewIndex = (previewIndex + 1) % 2 },
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "kcal_actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = HyperHorizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HyperButton(
                                text = stringResource(R.string.kcal_presets),
                                primary = true,
                                onClick = { showPresets = true },
                                modifier = Modifier.weight(1f),
                            )
                            HyperButton(
                                text = stringResource(R.string.kcal_reset),
                                onClick = {
                                    grayscale = KcalController.GRAYSCALE_DEFAULT
                                    setOnBoot = KcalController.SETONBOOT_DEFAULT
                                    Settings.Secure.putInt(cr, KcalController.PREF_GRAYSCALE, 0)
                                    Settings.Secure.putInt(cr, KcalController.PREF_SETONBOOT, 0)
                                    applyPresetString(
                                        "${KcalController.RED_DEFAULT} ${KcalController.GREEN_DEFAULT} " +
                                            "${KcalController.BLUE_DEFAULT} ${KcalController.SATURATION_DEFAULT} " +
                                            "${KcalController.VALUE_DEFAULT} ${KcalController.CONTRAST_DEFAULT} " +
                                            "${KcalController.HUE_DEFAULT}",
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "kcal_toggles") {
                        HyperCard {
                            HyperSwitchPreference(
                                title = stringResource(R.string.set_on_boot),
                                checked = setOnBoot,
                                onCheckedChange = { checked ->
                                    setOnBoot = checked
                                    Settings.Secure.putInt(cr, KcalController.PREF_SETONBOOT, if (checked) 1 else 0)
                                },
                            )
                            HyperDivider()
                            HyperSwitchPreference(
                                title = stringResource(R.string.grayscale),
                                checked = grayscale,
                                onCheckedChange = { checked ->
                                    grayscale = checked
                                    Settings.Secure.putInt(cr, KcalController.PREF_GRAYSCALE, if (checked) 1 else 0)
                                    FileUtils.setValue(kcalSat, if (checked) 0 else saturation)
                                },
                            )
                        }
                    }

                    item(key = "kcal_rgb") {
                        HyperSmallTitle(stringResource(R.string.cat_colormanagement))
                        HyperCard {
                            HyperSliderPreference(
                                title = stringResource(R.string.color_red),
                                value = red,
                                min = 1,
                                max = 256,
                                onValueChange = { v ->
                                    red = v
                                    Settings.Secure.putInt(cr, KcalController.PREF_RED, v)
                                    FileUtils.setValue(kcalRed, v)
                                },
                            )
                            HyperDivider()
                            HyperSliderPreference(
                                title = stringResource(R.string.color_green),
                                value = green,
                                min = 1,
                                max = 256,
                                onValueChange = { v ->
                                    green = v
                                    Settings.Secure.putInt(cr, KcalController.PREF_GREEN, v)
                                    FileUtils.setValue(kcalGreen, v)
                                },
                            )
                            HyperDivider()
                            HyperSliderPreference(
                                title = stringResource(R.string.color_blue),
                                value = blue,
                                min = 1,
                                max = 256,
                                onValueChange = { v ->
                                    blue = v
                                    Settings.Secure.putInt(cr, KcalController.PREF_BLUE, v)
                                    FileUtils.setValue(kcalBlue, v)
                                },
                            )
                        }
                    }

                    item(key = "kcal_calibration") {
                        HyperSmallTitle(stringResource(R.string.cat_calibration))
                        HyperCard {
                            HyperSliderPreference(
                                title = stringResource(R.string.saturation),
                                value = saturation,
                                min = 0,
                                max = 383,
                                enabled = !grayscale,
                                onValueChange = { v ->
                                    saturation = v
                                    Settings.Secure.putInt(cr, KcalController.PREF_SATURATION, v)
                                    if (!grayscale) FileUtils.setValue(kcalSat, v)
                                },
                            )
                            HyperDivider()
                            HyperSliderPreference(
                                title = stringResource(R.string.value),
                                value = value,
                                min = 0,
                                max = 383,
                                onValueChange = { v ->
                                    value = v
                                    Settings.Secure.putInt(cr, KcalController.PREF_VALUE, v)
                                    FileUtils.setValue(kcalVal, v)
                                },
                            )
                            HyperDivider()
                            HyperSliderPreference(
                                title = stringResource(R.string.contrast),
                                value = contrast,
                                min = 0,
                                max = 383,
                                onValueChange = { v ->
                                    contrast = v
                                    Settings.Secure.putInt(cr, KcalController.PREF_CONTRAST, v)
                                    FileUtils.setValue(kcalCont, v)
                                },
                            )
                            HyperDivider()
                            HyperSliderPreference(
                                title = stringResource(R.string.hue),
                                value = hue,
                                min = 0,
                                max = 1536,
                                onValueChange = { v ->
                                    hue = v
                                    Settings.Secure.putInt(cr, KcalController.PREF_HUE, v)
                                    FileUtils.setValue(kcalHue, v)
                                },
                            )
                        }
                    }
                }

                if (showPresets) {
                    HyperSingleChoiceDialog(
                        title = stringResource(R.string.presets_dialog_title),
                        options = presetEntries,
                        selectedIndex = -1,
                        onSelect = { idx ->
                            presetValues.getOrNull(idx)?.let { applyPresetString(it) }
                        },
                        onDismiss = { showPresets = false },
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
