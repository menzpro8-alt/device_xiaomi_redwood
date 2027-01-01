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

package org.lineageos.settings.utils

import android.content.Context
import org.lineageos.settings.R
import org.lineageos.settings.charging.ChargingUtils
import org.lineageos.settings.dirac.DiracUtils
import org.lineageos.settings.display.DcDimmingUtils
import org.lineageos.settings.display.DisplayFeatureClient
import org.lineageos.settings.hbm.HBMUtils
import org.lineageos.settings.kernelmanager.KernelManagerUtils
import org.lineageos.settings.preferences.DT2WSwitchPreference
import org.lineageos.settings.touch.TouchFeatureClient

/**
 * Mirrors com.android.settings BasePreferenceController availability checks so
 * unsupported hardware/HAL options can be hidden cleanly from the UI.
 */
object FeatureAvailability {

    enum class AvailabilityStatus {
        AVAILABLE,
        UNSUPPORTED_ON_DEVICE,
    }

    enum class Feature {
        KCAL,
        DISPLAY_COLOR,
        FPS_INFO,
        HIGH_TOUCH_POLLING,
        TOUCH_FEATURE,
        DT2W,
        DC_DIMMING,
        HBM,
        DIRAC,
        THERMAL,
        CHARGING_CONTROL,
        KERNEL_MANAGER,
    }

    private const val THERMAL_SCONFIG_NODE = "/sys/class/thermal/thermal_message/sconfig"
    private const val CPU_GOVERNOR_NODE =
        "/sys/devices/system/cpu/cpufreq/policy${KernelManagerUtils.EFFICIENCY_CLUSTER}/scaling_governor"

    data class Snapshot(
        val kcal: Boolean = false,
        val displayColor: Boolean = false,
        val fpsInfo: Boolean = false,
        val highTouchPolling: Boolean = false,
        val touchFeature: Boolean = false,
        val dt2w: Boolean = false,
        val dcDimming: Boolean = false,
        val hbm: Boolean = false,
        val dirac: Boolean = false,
        val thermal: Boolean = false,
        val chargingControl: Boolean = false,
        val kernelManager: Boolean = false,
    )

    fun getAvailabilityStatus(context: Context, feature: Feature): AvailabilityStatus {
        val supported = try {
            when (feature) {
                Feature.KCAL -> FileUtils.isFileWritable(context.getString(R.string.config_kcalRedSysNode))
                Feature.DISPLAY_COLOR -> DisplayFeatureClient.isAvailable
                Feature.FPS_INFO -> FileUtils.isFileReadable(context.getString(R.string.config_fpsInfoSysNode))
                Feature.HIGH_TOUCH_POLLING -> {
                    val node = context.getString(R.string.config_touchPollingSysNode)
                    FileUtils.isFileReadable(node) && FileUtils.isFileWritable(node)
                }
                Feature.TOUCH_FEATURE -> TouchFeatureClient.isAvailable
                Feature.DT2W -> DT2WSwitchPreference.isSupported(context)
                Feature.DC_DIMMING -> FileUtils.fileExists(DcDimmingUtils.DC_DIMMING_NODE)
                Feature.HBM -> FileUtils.fileExists(HBMUtils.getHbmNode())
                Feature.DIRAC -> {
                    DiracUtils.getInstance(context)
                    true
                }
                Feature.THERMAL -> FileUtils.fileExists(THERMAL_SCONFIG_NODE)
                Feature.CHARGING_CONTROL -> ChargingUtils.getInstance(context).isSupported()
                Feature.KERNEL_MANAGER -> FileUtils.isFileWritable(CPU_GOVERNOR_NODE)
            }
        } catch (_: Throwable) {
            false
        }
        return if (supported) {
            AvailabilityStatus.AVAILABLE
        } else {
            AvailabilityStatus.UNSUPPORTED_ON_DEVICE
        }
    }

    fun isAvailable(context: Context, feature: Feature): Boolean =
        getAvailabilityStatus(context, feature) == AvailabilityStatus.AVAILABLE

    fun checkAll(context: Context): Snapshot = Snapshot(
        kcal = isAvailable(context, Feature.KCAL),
        displayColor = isAvailable(context, Feature.DISPLAY_COLOR),
        fpsInfo = isAvailable(context, Feature.FPS_INFO),
        highTouchPolling = isAvailable(context, Feature.HIGH_TOUCH_POLLING),
        touchFeature = isAvailable(context, Feature.TOUCH_FEATURE),
        dt2w = isAvailable(context, Feature.DT2W),
        dcDimming = isAvailable(context, Feature.DC_DIMMING),
        hbm = isAvailable(context, Feature.HBM),
        dirac = isAvailable(context, Feature.DIRAC),
        thermal = isAvailable(context, Feature.THERMAL),
        chargingControl = isAvailable(context, Feature.CHARGING_CONTROL),
        kernelManager = isAvailable(context, Feature.KERNEL_MANAGER),
    )
}
