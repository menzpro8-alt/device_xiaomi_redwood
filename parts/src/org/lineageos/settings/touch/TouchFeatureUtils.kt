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

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import java.util.concurrent.Executors

object TouchFeatureUtils {

    private val executor = Executors.newSingleThreadExecutor()
    private const val GAME_MODE_SETTLE_MS = 50L

    private const val PREF_GAME_MODE = "touch_feature_game_mode"
    private const val PREF_SENSITIVITY = "touch_feature_sensitivity"
    private const val PREF_TOLERANCE = "touch_feature_tolerance"
    private const val PREF_EDGE_FILTER = "touch_feature_edge_filter"

    private fun prefs(context: Context): SharedPreferences =
        PreferenceManager.getDefaultSharedPreferences(context)

    fun isGameModeEnabled(context: Context): Boolean =
        prefs(context).getBoolean(PREF_GAME_MODE, false)

    fun getSensitivity(context: Context): Int =
        prefs(context).getInt(PREF_SENSITIVITY, TouchFeatureClient.SENSITIVITY_DEFAULT)
            .coerceIn(TouchFeatureClient.SENSITIVITY_MIN, TouchFeatureClient.SENSITIVITY_MAX)

    fun getTolerance(context: Context): Int =
        prefs(context).getInt(PREF_TOLERANCE, TouchFeatureClient.TOLERANCE_DEFAULT)
            .coerceIn(TouchFeatureClient.TOLERANCE_MIN, TouchFeatureClient.TOLERANCE_MAX)

    fun getEdgeFilter(context: Context): Int =
        prefs(context).getInt(PREF_EDGE_FILTER, TouchFeatureClient.EDGE_FILTER_DEFAULT)
            .coerceIn(TouchFeatureClient.EDGE_FILTER_MIN, TouchFeatureClient.EDGE_FILTER_MAX)

    fun setGameModeEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(PREF_GAME_MODE, enabled).apply()
        applyAll(context)
    }

    fun setSensitivity(context: Context, value: Int) {
        val clamped = value.coerceIn(
            TouchFeatureClient.SENSITIVITY_MIN,
            TouchFeatureClient.SENSITIVITY_MAX,
        )
        prefs(context).edit().putInt(PREF_SENSITIVITY, clamped).apply()
        if (isGameModeEnabled(context)) {
            executor.execute {
                if (TouchFeatureClient.isAvailable) {
                    TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_UP_THRESHOLD, clamped)
                }
            }
        }
    }

    fun setTolerance(context: Context, value: Int) {
        val clamped = value.coerceIn(
            TouchFeatureClient.TOLERANCE_MIN,
            TouchFeatureClient.TOLERANCE_MAX,
        )
        prefs(context).edit().putInt(PREF_TOLERANCE, clamped).apply()
        if (isGameModeEnabled(context)) {
            executor.execute {
                if (TouchFeatureClient.isAvailable) {
                    TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_TOLERANCE, clamped)
                }
            }
        }
    }

    fun setEdgeFilter(context: Context, value: Int) {
        val clamped = value.coerceIn(
            TouchFeatureClient.EDGE_FILTER_MIN,
            TouchFeatureClient.EDGE_FILTER_MAX,
        )
        prefs(context).edit().putInt(PREF_EDGE_FILTER, clamped).apply()
        if (isGameModeEnabled(context)) {
            executor.execute {
                if (TouchFeatureClient.isAvailable) {
                    TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_EDGE_FILTER, clamped)
                }
            }
        }
    }

    fun resetDefaults(context: Context) {
        prefs(context).edit()
            .putInt(PREF_SENSITIVITY, TouchFeatureClient.SENSITIVITY_DEFAULT)
            .putInt(PREF_TOLERANCE, TouchFeatureClient.TOLERANCE_DEFAULT)
            .putInt(PREF_EDGE_FILTER, TouchFeatureClient.EDGE_FILTER_DEFAULT)
            .apply()
        if (isGameModeEnabled(context)) {
            val sensitivity = getSensitivity(context)
            val tolerance = getTolerance(context)
            val edgeFilter = getEdgeFilter(context)
            executor.execute {
                if (TouchFeatureClient.isAvailable) {
                    applyTuningValues(sensitivity, tolerance, edgeFilter)
                }
            }
        }
    }

    /**
     * Applies current touch feature settings to the HAL.
     *
     * Note: FT3519T resets registers 0x81/0x85/0x8D when Touch_Game_Mode transitions to 1,
     * so MODE_GAME_MODE must always be written BEFORE individual tuning modes, with a short
     * settle delay on a background thread.
     */
    fun applyAll(context: Context) {
        val enabled = isGameModeEnabled(context)
        val sensitivity = getSensitivity(context)
        val tolerance = getTolerance(context)
        val edgeFilter = getEdgeFilter(context)
        executor.execute {
            if (!TouchFeatureClient.isAvailable) return@execute
            if (enabled) {
                TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_GAME_MODE, 1)
                try {
                    Thread.sleep(GAME_MODE_SETTLE_MS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return@execute
                }
                applyTuningValues(sensitivity, tolerance, edgeFilter)
            } else {
                TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_GAME_MODE, 0)
            }
        }
    }

    private fun applyTuningValues(sensitivity: Int, tolerance: Int, edgeFilter: Int) {
        TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_UP_THRESHOLD, sensitivity)
        TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_TOLERANCE, tolerance)
        TouchFeatureClient.setModeValue(TouchFeatureClient.MODE_EDGE_FILTER, edgeFilter)
    }

    @JvmStatic
    fun restoreOnBoot(context: Context) {
        if (isGameModeEnabled(context)) {
            applyAll(context)
        }
    }
}
