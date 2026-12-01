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

package org.lineageos.settings.preferences;

import android.content.ComponentName;
import android.content.Context;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.quicksettings.TileService;
import android.util.AttributeSet;
import android.util.Log;

import androidx.preference.SwitchPreference;

import org.lineageos.settings.R;
import org.lineageos.settings.utils.FileUtils;
import org.lineageos.settings.utils.RomUtils;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;

public class DT2WSwitchPreference extends SwitchPreference {

    private static final String TAG = "DT2WSwitchPreference";
    public static final String FTS_GESTURE_NODE =
            "/sys/devices/platform/soc/4c88000.i2c/i2c-2/2-0038/fts_gesture_mode";
    public static final String SETTING_OPLUS_GESTURE =
            "oplus_customize_gesture_double_touch";
    private static volatile boolean sObserverRegistered = false;

    public DT2WSwitchPreference(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        init();
    }

    public DT2WSwitchPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public DT2WSwitchPreference(Context context) {
        super(context, null);
        init();
    }

    private void init() {
        setPersistent(false);
        if (!isSupported(getContext())) {
            setEnabled(false);
            setSummary(R.string.sysfs_node_unavailable);
        }
    }

    public static String getGestureNode(Context context) {
        if (context != null) {
            String node = context.getString(R.string.config_dt2wSysNode);
            if (node != null && !node.isEmpty()) {
                return node;
            }
        }
        return FTS_GESTURE_NODE;
    }

    public static boolean isSupported() {
        return FileUtils.fileExists(FTS_GESTURE_NODE);
    }

    public static boolean isSupported(Context context) {
        String node = getGestureNode(context);
        return FileUtils.fileExists(node) && FileUtils.isFileWritable(node);
    }

    public static boolean readFromSysfs() {
        return readFromSysfsNode(FTS_GESTURE_NODE);
    }

    public static boolean readFromSysfs(Context context) {
        return readFromSysfsNode(getGestureNode(context));
    }

    private static boolean readFromSysfsNode(String node) {
        File file = new File(node);
        if (file.exists()) {
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (line.contains("Gesture Mode:On") || line.endsWith(":On") || line.equals("1")) {
                        return true;
                    } else if (line.contains("Gesture Mode:Off") || line.endsWith(":Off") || line.equals("0")) {
                        return false;
                    }
                }
            } catch (IOException e) {
                Log.e(TAG, "Failed to read from " + node, e);
            }
        }
        return false;
    }

    public static void writeToSysfs(boolean enabled) {
        writeToSysfsNode(FTS_GESTURE_NODE, enabled);
    }

    public static void writeToSysfs(Context context, boolean enabled) {
        writeToSysfsNode(getGestureNode(context), enabled);
    }

    private static void writeToSysfsNode(String node, boolean enabled) {
        String value = enabled ? "1" : "0";
        if (FileUtils.fileExists(node)) {
            FileUtils.setValue(node, value);
        }
    }

    public static String getSettingKey() {
        return RomUtils.isOplusRom() ? SETTING_OPLUS_GESTURE : Settings.Secure.DOUBLE_TAP_TO_WAKE;
    }

    public static void syncSettings(Context context, boolean enabled) {
        int intValue = enabled ? 1 : 0;
        Settings.Secure.putInt(context.getContentResolver(), getSettingKey(), intValue);
    }

    public static synchronized void registerObserver(Context context) {
        if (sObserverRegistered || context == null) {
            return;
        }
        final Context appContext = context.getApplicationContext();
        if (!isSupported(appContext)) {
            return;
        }
        final String key = getSettingKey();
        final Uri uri = Settings.Secure.getUriFor(key);
        if (uri == null) {
            return;
        }
        ContentObserver observer = new ContentObserver(new Handler(Looper.getMainLooper())) {
            @Override
            public void onChange(boolean selfChange) {
                int val = Settings.Secure.getInt(appContext.getContentResolver(), key, -1);
                if (val == -1) {
                    return;
                }
                boolean enabled = (val == 1);
                if (readFromSysfs(appContext) != enabled) {
                    writeToSysfs(appContext, enabled);
                }
                try {
                    TileService.requestListeningState(appContext,
                            new ComponentName(appContext, DT2WTileService.class));
                } catch (Exception ignored) {
                }
            }
        };
        appContext.getContentResolver().registerContentObserver(uri, false, observer);
        sObserverRegistered = true;
    }

    public void updateState() {
        int value = Settings.Secure.getInt(getContext().getContentResolver(),
                getSettingKey(), -1);

        boolean enabled;
        if (value != -1) {
            enabled = (value == 1);
            // Ensure sysfs matches secure setting
            if (readFromSysfs(getContext()) != enabled) {
                writeToSysfs(getContext(), enabled);
            }
        } else {
            // Read from sysfs node ("Gesture Mode:On" / "Gesture Mode:Off")
            enabled = readFromSysfs(getContext());
            syncSettings(getContext(), enabled);
        }

        setChecked(enabled);
    }

    @Override
    protected void onSetInitialValue(boolean restoreValue, Object defaultValue) {
        updateState();
    }

    @Override
    protected void onClick() {
        boolean newValue = !isChecked();
        if (callChangeListener(newValue)) {
            setChecked(newValue);
            writeToSysfs(getContext(), newValue);
            syncSettings(getContext(), newValue);
        }
    }
}
