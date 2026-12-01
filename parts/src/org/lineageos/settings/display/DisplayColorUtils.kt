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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.preference.PreferenceManager
import org.lineageos.settings.display.DisplayFeatureClient.ColorProfile

object DisplayColorUtils {

    private const val PREF_COLOR_PROFILE = "display_color_profile"
    private const val PREF_AOD_STANDARD = "display_color_aod_standard"
    private const val SETTING_DOZE_ALWAYS_ON = "doze_always_on"

    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var receiverRegistered = false

    @Volatile
    private var isDozing = false

    private fun prefs(context: Context): SharedPreferences =
        PreferenceManager.getDefaultSharedPreferences(context)

    fun getProfile(context: Context): ColorProfile =
        ColorProfile.fromKey(prefs(context).getString(PREF_COLOR_PROFILE, ColorProfile.DEFAULT.key))

    fun setProfile(context: Context, profile: ColorProfile) {
        prefs(context).edit().putString(PREF_COLOR_PROFILE, profile.key).apply()
        if (profile != ColorProfile.DEFAULT) {
            DisplayFeatureClient.applyProfile(profile)
            registerAodReceiver(context)
        }
    }

    fun isAodStandardEnabled(context: Context): Boolean =
        prefs(context).getBoolean(PREF_AOD_STANDARD, true)

    fun setAodStandardEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(PREF_AOD_STANDARD, enabled).apply()
        if (enabled && getProfile(context) != ColorProfile.DEFAULT) {
            registerAodReceiver(context)
        }
    }

    private fun isAlwaysOnEnabled(context: Context): Boolean =
        Settings.Secure.getInt(context.contentResolver, SETTING_DOZE_ALWAYS_ON, 0) == 1

    @Synchronized
    fun registerAodReceiver(context: Context) {
        if (receiverRegistered) return
        val appContext = context.applicationContext
        if (!DisplayFeatureClient.isAvailable) return

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val profile = getProfile(appContext)
                if (profile == ColorProfile.DEFAULT || profile == ColorProfile.STANDARD) {
                    isDozing = false
                    return
                }
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        if (!isAodStandardEnabled(appContext) || !isAlwaysOnEnabled(appContext)) {
                            isDozing = false
                            return
                        }
                        isDozing = true
                        handler.removeCallbacksAndMessages(null)
                        DisplayFeatureClient.applyProfile(ColorProfile.STANDARD)
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        if (isDozing) {
                            isDozing = false
                            handler.removeCallbacksAndMessages(null)
                            handler.postDelayed(
                                { DisplayFeatureClient.applyProfile(getProfile(appContext)) },
                                100L,
                            )
                        }
                    }
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
    }

    @JvmStatic
    fun restoreOnBoot(context: Context) {
        val profile = getProfile(context)
        if (profile != ColorProfile.DEFAULT && DisplayFeatureClient.isAvailable) {
            DisplayFeatureClient.applyProfile(profile)
            registerAodReceiver(context)
        }
    }
}
