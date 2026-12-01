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

package org.lineageos.settings.utils;

import android.os.SystemProperties;

public final class RomUtils {

    private static final String PROP_OPLUS = "ro.oplus.version.my_manifest";
    private static final String PROP_MIUI = "ro.miui.ui.version.name";

    private RomUtils() {
        // Utility class
    }

    public static boolean isOplusRom() {
        return !SystemProperties.get(PROP_OPLUS, "").isEmpty();
    }

    public static boolean isMiuiRom() {
        return !isOplusRom() && !SystemProperties.get(PROP_MIUI, "").isEmpty();
    }

    public static boolean isAospRom() {
        return !isOplusRom() && !isMiuiRom();
    }
}
