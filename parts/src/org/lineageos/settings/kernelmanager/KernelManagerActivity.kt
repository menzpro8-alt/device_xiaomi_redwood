/*
 * Copyright (C) 2025 KamiKaonashi
 *               2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 */

package org.lineageos.settings.kernelmanager

import android.os.Bundle
import android.widget.Toast
import org.lineageos.settings.ui.BaseHyperActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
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
import org.lineageos.settings.ui.HyperHorizontalPadding
import org.lineageos.settings.ui.HyperInfoCard
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSingleChoiceDialog
import org.lineageos.settings.ui.HyperSmallTitle

class KernelManagerActivity : BaseHyperActivity() {

    private fun formatMhz(khz: String?): String {
        val value = khz?.trim()?.toIntOrNull() ?: 0
        return "${value / 1000} MHz"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                val utils = remember { KernelManagerUtils() }

                val governors = remember { utils.availableGovernors?.toList() ?: emptyList() }
                val effFreqs = remember {
                    utils.getAvailableFrequencies(KernelManagerUtils.EFFICIENCY_CLUSTER)?.toList() ?: emptyList()
                }
                val perfFreqs = remember {
                    utils.getAvailableFrequencies(KernelManagerUtils.PERFORMANCE_CLUSTER)?.toList() ?: emptyList()
                }

                var selectedGov by remember {
                    mutableStateOf(utils.getCurrentGovernor(KernelManagerUtils.EFFICIENCY_CLUSTER))
                }
                var effMin by remember {
                    mutableStateOf(utils.getCurrentMinFrequency(KernelManagerUtils.EFFICIENCY_CLUSTER))
                }
                var effMax by remember {
                    mutableStateOf(utils.getCurrentMaxFrequency(KernelManagerUtils.EFFICIENCY_CLUSTER))
                }
                var perfMin by remember {
                    mutableStateOf(utils.getCurrentMinFrequency(KernelManagerUtils.PERFORMANCE_CLUSTER))
                }
                var perfMax by remember {
                    mutableStateOf(utils.getCurrentMaxFrequency(KernelManagerUtils.PERFORMANCE_CLUSTER))
                }

                var activeDialog by remember { mutableStateOf<String?>(null) }

                fun reloadFromSysfs() {
                    selectedGov = utils.getCurrentGovernor(KernelManagerUtils.EFFICIENCY_CLUSTER)
                    effMin = utils.getCurrentMinFrequency(KernelManagerUtils.EFFICIENCY_CLUSTER)
                    effMax = utils.getCurrentMaxFrequency(KernelManagerUtils.EFFICIENCY_CLUSTER)
                    perfMin = utils.getCurrentMinFrequency(KernelManagerUtils.PERFORMANCE_CLUSTER)
                    perfMax = utils.getCurrentMaxFrequency(KernelManagerUtils.PERFORMANCE_CLUSTER)
                }

                HyperScaffold(
                    title = stringResource(R.string.kernel_manager_title),
                    subtitle = stringResource(R.string.kernel_manager_summary),
                    onBack = { finish() },
                ) {
                    item(key = "km_gov") {
                        HyperSmallTitle(stringResource(R.string.cpu_governor_title))
                        HyperCard {
                            HyperArrowPreference(
                                title = stringResource(R.string.cpu_governor_title),
                                summary = stringResource(R.string.cpu_governor_summary, selectedGov),
                                endText = selectedGov,
                                enabled = governors.isNotEmpty(),
                                onClick = { activeDialog = "gov" },
                            )
                        }
                    }

                    item(key = "km_eff") {
                        HyperSmallTitle(stringResource(R.string.efficiency_cluster_title))
                        HyperCard {
                            HyperArrowPreference(
                                title = stringResource(R.string.cpu_min_freq_title),
                                endText = formatMhz(effMin),
                                enabled = effFreqs.isNotEmpty(),
                                onClick = { activeDialog = "eff_min" },
                            )
                            HyperDivider()
                            HyperArrowPreference(
                                title = stringResource(R.string.cpu_max_freq_title),
                                endText = formatMhz(effMax),
                                enabled = effFreqs.isNotEmpty(),
                                onClick = { activeDialog = "eff_max" },
                            )
                        }
                    }

                    item(key = "km_perf") {
                        HyperSmallTitle(stringResource(R.string.performance_cluster_title))
                        HyperCard {
                            HyperArrowPreference(
                                title = stringResource(R.string.cpu_min_freq_title),
                                endText = formatMhz(perfMin),
                                enabled = perfFreqs.isNotEmpty(),
                                onClick = { activeDialog = "perf_min" },
                            )
                            HyperDivider()
                            HyperArrowPreference(
                                title = stringResource(R.string.cpu_max_freq_title),
                                endText = formatMhz(perfMax),
                                enabled = perfFreqs.isNotEmpty(),
                                onClick = { activeDialog = "perf_max" },
                            )
                        }
                    }

                    item(key = "km_actions") {
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = HyperHorizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HyperButton(
                                text = stringResource(R.string.apply_settings),
                                primary = true,
                                onClick = {
                                    if (selectedGov.isNotEmpty()) {
                                        utils.setGovernor(selectedGov)
                                    }
                                    if (effFreqs.isNotEmpty()) {
                                        var minV = effMin
                                        var maxV = effMax
                                        if ((minV.toIntOrNull() ?: 0) > (maxV.toIntOrNull() ?: 0)) {
                                            val tmp = minV; minV = maxV; maxV = tmp
                                            effMin = minV; effMax = maxV
                                        }
                                        utils.setEfficiencyClusterFrequency(minV, maxV)
                                    }
                                    if (perfFreqs.isNotEmpty()) {
                                        var minV = perfMin
                                        var maxV = perfMax
                                        if ((minV.toIntOrNull() ?: 0) > (maxV.toIntOrNull() ?: 0)) {
                                            val tmp = minV; minV = maxV; maxV = tmp
                                            perfMin = minV; perfMax = maxV
                                        }
                                        utils.setPerformanceClusterFrequency(minV, maxV)
                                    }
                                    Toast.makeText(context, R.string.settings_applied, Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f),
                            )
                            HyperButton(
                                text = stringResource(R.string.reset_settings),
                                onClick = {
                                    utils.resetToDefaults()
                                    reloadFromSysfs()
                                    Toast.makeText(context, R.string.settings_reset, Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    item(key = "km_info") {
                        HyperSmallTitle(stringResource(R.string.kernel_info_category))
                        HyperInfoCard(
                            title = stringResource(R.string.kernel_info_title),
                            summary = stringResource(R.string.kernel_info_summary),
                        )
                    }
                }

                when (activeDialog) {
                    "gov" -> HyperSingleChoiceDialog(
                        title = stringResource(R.string.cpu_governor_title),
                        options = governors,
                        selectedIndex = governors.indexOf(selectedGov).coerceAtLeast(0),
                        onSelect = { selectedGov = governors[it] },
                        onDismiss = { activeDialog = null },
                    )

                    "eff_min" -> HyperSingleChoiceDialog(
                        title = stringResource(R.string.cpu_min_freq_title),
                        options = effFreqs.map { formatMhz(it) },
                        selectedIndex = effFreqs.indexOf(effMin).coerceAtLeast(0),
                        onSelect = { effMin = effFreqs[it] },
                        onDismiss = { activeDialog = null },
                    )

                    "eff_max" -> HyperSingleChoiceDialog(
                        title = stringResource(R.string.cpu_max_freq_title),
                        options = effFreqs.map { formatMhz(it) },
                        selectedIndex = effFreqs.indexOf(effMax).coerceAtLeast(0),
                        onSelect = { effMax = effFreqs[it] },
                        onDismiss = { activeDialog = null },
                    )

                    "perf_min" -> HyperSingleChoiceDialog(
                        title = stringResource(R.string.cpu_min_freq_title),
                        options = perfFreqs.map { formatMhz(it) },
                        selectedIndex = perfFreqs.indexOf(perfMin).coerceAtLeast(0),
                        onSelect = { perfMin = perfFreqs[it] },
                        onDismiss = { activeDialog = null },
                    )

                    "perf_max" -> HyperSingleChoiceDialog(
                        title = stringResource(R.string.cpu_max_freq_title),
                        options = perfFreqs.map { formatMhz(it) },
                        selectedIndex = perfFreqs.indexOf(perfMax).coerceAtLeast(0),
                        onSelect = { perfMax = perfFreqs[it] },
                        onDismiss = { activeDialog = null },
                    )
                }
            }
        }
    }
}
