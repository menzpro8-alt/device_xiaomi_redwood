/*
 * Copyright (C) 2020 The LineageOS Project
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

package org.lineageos.settings.thermal;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.UserHandle;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.MediaStore;
import android.telecom.TelecomManager;

import androidx.preference.PreferenceManager;

import com.android.settingslib.applications.AppUtils;

import org.lineageos.settings.utils.FileUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ThermalUtils {

    private static final String THERMAL_CONTROL = "thermal_control_v2";

    protected static final int STATE_DEFAULT = 0;
    protected static final int STATE_BENCHMARK = 1;
    protected static final int STATE_BROWSER = 2;
    protected static final int STATE_CAMERA = 3;
    protected static final int STATE_DIALER = 4;
    protected static final int STATE_GAMING = 5;
    protected static final int STATE_NAVIGATION = 6;
    protected static final int STATE_STREAMING = 7;
    protected static final int STATE_VIDEO = 8;
    protected static final int STATE_ARVR = 9;

    private static final Map<Integer, String> THERMAL_STATE_MAP = Map.of(
        STATE_DEFAULT, "0",
        STATE_BENCHMARK, "10",
        STATE_BROWSER, "11",
        STATE_CAMERA, "12",
        STATE_DIALER, "8",
        STATE_GAMING, "20",
        STATE_NAVIGATION, "19",
        STATE_STREAMING, "4",
        STATE_VIDEO, "21",
        STATE_ARVR, "15"
    );

    private static final String THERMAL_BENCHMARK = "thermal.benchmark=";
    private static final String THERMAL_BROWSER = "thermal.browser=";
    private static final String THERMAL_CAMERA = "thermal.camera=";
    private static final String THERMAL_DIALER = "thermal.dialer=";
    private static final String THERMAL_GAMING = "thermal.gaming=";
    private static final String THERMAL_NAVIGATION = "thermal.navigation=";
    private static final String THERMAL_STREAMING = "thermal.streaming=";
    private static final String THERMAL_VIDEO = "thermal.video=";
    private static final String THERMAL_ARVR = "thermal.arvr=";
    private static final String THERMAL_DEFAULT = "thermal.default=";

    private static final String THERMAL_SCONFIG = "/sys/class/thermal/thermal_message/sconfig";

    private static final String GMAPS_PACKAGE = "com.google.android.apps.maps";
    private static final String GMEET_PACKAGE = "com.google.android.apps.tachyon";

    private Context mContext;
    private SharedPreferences mSharedPrefs;

    protected ThermalUtils(Context context) {
        mContext = context.getApplicationContext();
        mSharedPrefs = PreferenceManager.getDefaultSharedPreferences(mContext);
    }

    public static void startService(Context context) {
        context.startServiceAsUser(new Intent(context, ThermalService.class),
                UserHandle.CURRENT);
    }

    private void writeValue(String profiles) {
        mSharedPrefs.edit().putString(THERMAL_CONTROL, profiles).apply();
    }

    private String getValue() {
        String value = mSharedPrefs.getString(THERMAL_CONTROL, null);

        if (value == null || value.isEmpty()) {
            value = THERMAL_BENCHMARK + ":" + THERMAL_BROWSER + ":" + THERMAL_CAMERA + ":" +
                    THERMAL_DIALER + ":" + THERMAL_GAMING + ":" + THERMAL_NAVIGATION + ":" +
                    THERMAL_STREAMING + ":" + THERMAL_VIDEO + ":" + THERMAL_DEFAULT + ":" +
                    THERMAL_ARVR;
            writeValue(value);
        }
        return value;
    }

    private List<String> parsePackages(String section) {
        List<String> list = new ArrayList<>();
        if (section == null || section.isEmpty()) {
            return list;
        }
        int eqIndex = section.indexOf('=');
        String content = (eqIndex >= 0) ? section.substring(eqIndex + 1) : section;
        for (String pkg : content.split(",")) {
            String trimmed = pkg.trim();
            if (!trimmed.isEmpty()) {
                list.add(trimmed);
            }
        }
        return list;
    }

    protected void writePackage(String packageName, int mode) {
        if (packageName == null || packageName.isEmpty()) {
            return;
        }
        String value = getValue();
        String[] modes = value.split(":", -1);
        String[] prefixes = {
                THERMAL_BENCHMARK, THERMAL_BROWSER, THERMAL_CAMERA,
                THERMAL_DIALER, THERMAL_GAMING, THERMAL_NAVIGATION,
                THERMAL_STREAMING, THERMAL_VIDEO, THERMAL_DEFAULT,
                THERMAL_ARVR
        };
        int[] states = {
                STATE_BENCHMARK, STATE_BROWSER, STATE_CAMERA,
                STATE_DIALER, STATE_GAMING, STATE_NAVIGATION,
                STATE_STREAMING, STATE_VIDEO, STATE_DEFAULT,
                STATE_ARVR
        };

        String[] updated = new String[prefixes.length];
        for (int i = 0; i < prefixes.length; i++) {
            String section = i < modes.length ? modes[i] : prefixes[i];
            List<String> packages = parsePackages(section);
            packages.remove(packageName);
            if (mode == states[i]) {
                packages.add(packageName);
            }
            updated[i] = prefixes[i] + (packages.isEmpty() ? "" : String.join(",", packages) + ",");
        }

        writeValue(String.join(":", updated));
    }

    protected int getStateForPackage(String packageName) {
        if (packageName == null || packageName.isEmpty()) {
            return STATE_DEFAULT;
        }
        String value = getValue();
        String[] modes = value.split(":", -1);
        int state = STATE_DEFAULT;
        if (modes.length > 0 && parsePackages(modes[0]).contains(packageName)) {
            state = STATE_BENCHMARK;
        } else if (modes.length > 1 && parsePackages(modes[1]).contains(packageName)) {
            state = STATE_BROWSER;
        } else if (modes.length > 2 && parsePackages(modes[2]).contains(packageName)) {
            state = STATE_CAMERA;
        } else if (modes.length > 3 && parsePackages(modes[3]).contains(packageName)) {
            state = STATE_DIALER;
        } else if (modes.length > 4 && parsePackages(modes[4]).contains(packageName)) {
            state = STATE_GAMING;
        } else if (modes.length > 5 && parsePackages(modes[5]).contains(packageName)) {
            state = STATE_NAVIGATION;
        } else if (modes.length > 6 && parsePackages(modes[6]).contains(packageName)) {
            state = STATE_STREAMING;
        } else if (modes.length > 7 && parsePackages(modes[7]).contains(packageName)) {
            state = STATE_VIDEO;
        } else if (modes.length > 8 && parsePackages(modes[8]).contains(packageName)) {
            state = STATE_DEFAULT;
        } else if (modes.length > 9 && parsePackages(modes[9]).contains(packageName)) {
            state = STATE_ARVR;
        } else {
            // derive a default state based on package name
            state = getDefaultStateForPackage(packageName);
        }

        return state;
    }

    protected void setDefaultThermalProfile() {
        FileUtils.writeLine(THERMAL_SCONFIG, THERMAL_STATE_MAP.get(STATE_DEFAULT));
    }

    protected void setThermalProfile(String packageName) {
        final int state = getStateForPackage(packageName);
        FileUtils.writeLine(THERMAL_SCONFIG, THERMAL_STATE_MAP.get(state));
    }

    private String getDefaultDialerPackage() {
        final TelecomManager tm = mContext.getSystemService(TelecomManager.class);
        if (tm == null) return null;
        return tm.getDefaultDialerPackage();
    }

    private int getDefaultStateForPackage(String packageName) {
        switch (packageName) {
            case GMAPS_PACKAGE:
                return STATE_NAVIGATION;
            case GMEET_PACKAGE:
                return STATE_STREAMING;
        }

        final PackageManager pm = mContext.getPackageManager();
        final ApplicationInfo appInfo;
        try {
            appInfo = pm.getApplicationInfo(packageName, /* flags */ 0);
        } catch (PackageManager.NameNotFoundException e) {
            return STATE_DEFAULT;
        }

        switch (appInfo.category) {
            case ApplicationInfo.CATEGORY_GAME:
                return STATE_GAMING;
            case ApplicationInfo.CATEGORY_VIDEO:
                return STATE_VIDEO;
            case ApplicationInfo.CATEGORY_MAPS:
                return STATE_NAVIGATION;
        }

        if (AppUtils.isBrowserApp(mContext, packageName, UserHandle.myUserId())) {
            return STATE_BROWSER;
        } else if (packageName.equals(getDefaultDialerPackage())) {
            return STATE_DIALER;
        } else if (isCameraApp(packageName)) {
            return STATE_CAMERA;
        } else {
            return STATE_DEFAULT;
        }
        // TODO: STATE_BENCHMARK, STATE_STREAMING
    }

    private boolean isCameraApp(String packageName) {
        final Intent cameraIntent =
                new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                .setPackage(packageName);

        final List<ResolveInfo> list = mContext.getPackageManager().queryIntentActivitiesAsUser(
                cameraIntent, PackageManager.MATCH_ALL, UserHandle.myUserId());
        for (ResolveInfo info : list) {
            if (info.activityInfo != null) {
                return true;
            }
        }
        return false;
    }
}
