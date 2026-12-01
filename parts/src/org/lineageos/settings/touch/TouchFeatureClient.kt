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

import android.os.HwBinder
import android.os.HwParcel
import android.os.IHwBinder
import android.os.RemoteException
import android.os.SystemClock
import android.util.Log

/**
 * Direct HwBinder client for `vendor.xiaomi.hardware.touchfeature@1.0::ITouchFeature`
 * without requiring the generated vendor Java stub JAR.
 *
 * Transaction codes verified from vendor.xiaomi.hardware.touchfeature@1.0-impl.so vtable:
 *  1: setModeValue(int32 mode, int32 value) -> int32
 *  2: getModeCurValue(int32 mode) -> int32
 *  3: getModeMaxValue(int32 mode) -> int32
 *  4: getModeMinValue(int32 mode) -> int32
 *  5: getModeDefaultValue(int32 mode) -> int32
 *  6: modeReset(int32 mode) -> int32
 *
 * Supported kernel modes on FT3519T (xiaomi_touch.h):
 * - MODE_GAME_MODE (0): 0 = Off, 1 = On
 * - MODE_UP_THRESHOLD (2): 0..4 (default 2) — touch sensitivity / response
 * - MODE_TOLERANCE (3): 0..4 (default 2) — jitter tolerance / tap stability
 * - MODE_EDGE_FILTER (7): 0..3 (default 0) — edge mistouch rejection
 */
object TouchFeatureClient {

    private const val TAG = "TouchFeatureClient"
    private const val INTERFACE_DESCRIPTOR = "vendor.xiaomi.hardware.touchfeature@1.0::ITouchFeature"
    private const val INSTANCE_NAME = "default"
    private const val LOOKUP_BACKOFF_MS = 30_000L

    private const val TRANSACT_SET_MODE_VALUE = 1
    private const val TRANSACT_GET_MODE_CUR_VALUE = 2
    private const val TRANSACT_MODE_RESET = 6

    const val MODE_GAME_MODE = 0
    const val MODE_UP_THRESHOLD = 2
    const val MODE_TOLERANCE = 3
    const val MODE_EDGE_FILTER = 7

    const val SENSITIVITY_MIN = 0
    const val SENSITIVITY_MAX = 4
    const val SENSITIVITY_DEFAULT = 2

    const val TOLERANCE_MIN = 0
    const val TOLERANCE_MAX = 4
    const val TOLERANCE_DEFAULT = 2

    const val EDGE_FILTER_MIN = 0
    const val EDGE_FILTER_MAX = 3
    const val EDGE_FILTER_DEFAULT = 0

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
            Log.w(TAG, "ITouchFeature@1.0 service unavailable: ${t.message}")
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
            Log.w(TAG, "Failed to linkToDeath on ITouchFeature", e)
        }
        cachedBinder = binder
        nextLookupMs = 0L
        return binder
    }

    val isAvailable: Boolean
        get() = getService() != null

    private fun transactInt(code: Int, vararg args: Int): Int? {
        val binder = getService() ?: return null
        val request = HwParcel()
        val reply = HwParcel()
        return try {
            request.writeInterfaceToken(INTERFACE_DESCRIPTOR)
            for (arg in args) {
                request.writeInt32(arg)
            }
            binder.transact(code, request, reply, 0)
            reply.verifySuccess()
            request.releaseTemporaryStorage()
            reply.readInt32()
        } catch (e: Exception) {
            Log.e(TAG, "HIDL transact($code) failed", e)
            cachedBinder = null
            nextLookupMs = SystemClock.elapsedRealtime() + LOOKUP_BACKOFF_MS
            null
        } finally {
            request.release()
            reply.release()
        }
    }

    fun setModeValue(mode: Int, value: Int): Boolean =
        transactInt(TRANSACT_SET_MODE_VALUE, mode, value) == 0

    fun getModeCurValue(mode: Int): Int =
        transactInt(TRANSACT_GET_MODE_CUR_VALUE, mode) ?: -1

    fun resetMode(mode: Int): Boolean =
        transactInt(TRANSACT_MODE_RESET, mode) == 0
}
