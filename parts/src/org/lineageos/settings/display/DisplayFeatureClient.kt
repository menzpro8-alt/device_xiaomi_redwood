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

import android.os.HwBinder
import android.os.HwParcel
import android.os.IHwBinder
import android.os.RemoteException
import android.os.SystemClock
import android.util.Log

/**
 * Direct HwBinder client for `vendor.xiaomi.hardware.displayfeature@1.0::IDisplayFeature`
 * without requiring the generated vendor Java stub JAR.
 *
 * Transaction code verified from vendor.xiaomi.hardware.displayfeature@1.0-impl.so vtable:
 *  1: setFeature(int32 displayId, int32 mode, int32 value, int32 cookie)
 */
object DisplayFeatureClient {

    private const val TAG = "DisplayFeatureClient"
    private const val INTERFACE_DESCRIPTOR =
        "vendor.xiaomi.hardware.displayfeature@1.0::IDisplayFeature"
    private const val INSTANCE_NAME = "default"
    private const val LOOKUP_BACKOFF_MS = 30_000L

    private const val TRANSACT_SET_FEATURE = 1
    private const val DISPLAY_PRIMARY = 0

    private const val EXPERT_MODE = 26
    private const val EXPERT_VALUE = 0
    private const val EXPERT_COOKIE = 10

    enum class ColorProfile(
        val key: String,
        val mode: Int,
        val value: Int,
        val cookie: Int,
        val isExpert: Boolean = false,
    ) {
        DEFAULT("default", -1, 0, 0),
        VIVID("vivid", 0, 2, 255),
        SATURATED("saturated", 1, 2, 255),
        STANDARD("standard", 2, 2, 255),
        ORIGINAL("original", 26, 1, 0, isExpert = true),
        P3("p3", 26, 2, 0, isExpert = true),
        SRGB("srgb", 26, 3, 0, isExpert = true);

        companion object {
            fun fromKey(key: String?): ColorProfile =
                entries.find { it.key == key } ?: DEFAULT
        }
    }

    @Volatile
    private var cachedBinder: IHwBinder? = null

    @Volatile
    private var nextLookupMs = 0L

    private val deathRecipient = IHwBinder.DeathRecipient {
        cachedBinder = null
        nextLookupMs = 0L
    }

    private fun getService(): IHwBinder? {
        cachedBinder?.let { return it }
        val now = SystemClock.elapsedRealtime()
        if (now < nextLookupMs) return null

        val binder = try {
            HwBinder.getService(INTERFACE_DESCRIPTOR, INSTANCE_NAME, false)
        } catch (t: Throwable) {
            Log.w(TAG, "IDisplayFeature@1.0 service unavailable: ${t.message}")
            nextLookupMs = now + LOOKUP_BACKOFF_MS
            return null
        }

        if (binder == null) {
            nextLookupMs = now + LOOKUP_BACKOFF_MS
            return null
        }

        try {
            binder.linkToDeath(deathRecipient, 0L)
        } catch (e: RemoteException) {
            Log.w(TAG, "Failed to linkToDeath on IDisplayFeature", e)
        }
        cachedBinder = binder
        nextLookupMs = 0L
        return binder
    }

    val isAvailable: Boolean
        get() = getService() != null

    fun setFeature(mode: Int, value: Int, cookie: Int): Boolean {
        val binder = getService() ?: return false
        val request = HwParcel()
        val reply = HwParcel()
        return try {
            request.writeInterfaceToken(INTERFACE_DESCRIPTOR)
            request.writeInt32(DISPLAY_PRIMARY)
            request.writeInt32(mode)
            request.writeInt32(value)
            request.writeInt32(cookie)
            binder.transact(TRANSACT_SET_FEATURE, request, reply, 0)
            reply.verifySuccess()
            request.releaseTemporaryStorage()
            true
        } catch (e: Exception) {
            Log.e(TAG, "setFeature($mode, $value, $cookie) failed", e)
            cachedBinder = null
            nextLookupMs = SystemClock.elapsedRealtime() + LOOKUP_BACKOFF_MS
            false
        } finally {
            request.release()
            reply.release()
        }
    }

    fun applyProfile(profile: ColorProfile): Boolean {
        if (profile == ColorProfile.DEFAULT) return true
        val ok = setFeature(profile.mode, profile.value, profile.cookie)
        if (ok && profile.isExpert) {
            setFeature(EXPERT_MODE, EXPERT_VALUE, EXPERT_COOKIE)
        }
        return ok
    }
}
