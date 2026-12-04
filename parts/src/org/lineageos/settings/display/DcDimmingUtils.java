/*
 * Copyright (C) 2018 The LineageOS Project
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

package org.lineageos.settings.display;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.service.quicksettings.TileService;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.hbm.HBMModeTileService;
import org.lineageos.settings.hbm.HBMUtils;
import org.lineageos.settings.utils.FileUtils;

public final class DcDimmingUtils {
    public static final String DC_DIMMING_ENABLE_KEY = "dc_dimming_enable";
    public static final String DC_DIMMING_NODE = "/sys/devices/platform/soc/soc:qcom,dsi-display-primary/dimlayer_exposure";
    public static final String HBM_NODE = "/sys/class/drm/card0-DSI-1/hbm";

    private DcDimmingUtils() {
        // Utility class
    }

    public static boolean isSupported() {
        return FileUtils.fileExists(DC_DIMMING_NODE);
    }

    public static boolean isEnabled(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        if (FileUtils.isFileReadable(DC_DIMMING_NODE)) {
            String value = FileUtils.readOneLine(DC_DIMMING_NODE);
            if (value != null) {
                boolean actual = "1".equals(value.trim());
                if (prefs.getBoolean(DC_DIMMING_ENABLE_KEY, false) != actual) {
                    prefs.edit().putBoolean(DC_DIMMING_ENABLE_KEY, actual).apply();
                }
                return actual;
            }
        }
        return prefs.getBoolean(DC_DIMMING_ENABLE_KEY, false);
    }

    public static boolean setEnabled(Context context, boolean enable) {
        if (!FileUtils.isFileWritable(DC_DIMMING_NODE)) {
            return false;
        }
        if (!FileUtils.writeLine(DC_DIMMING_NODE, enable ? "1" : "0")) {
            return false;
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        prefs.edit().putBoolean(DC_DIMMING_ENABLE_KEY, enable).apply();
        if (enable) {
            String hbmNode = HBMUtils.getHbmNode();
            if (FileUtils.isFileWritable(hbmNode)) {
                FileUtils.writeLine(hbmNode, "0");
            }
            prefs.edit().putBoolean(HBMUtils.KEY_HBM, false).apply();
            TileService.requestListeningState(context,
                    new ComponentName(context, HBMModeTileService.class));
        }
        TileService.requestListeningState(context,
                new ComponentName(context, DcDimmingTileService.class));
        return true;
    }
}
