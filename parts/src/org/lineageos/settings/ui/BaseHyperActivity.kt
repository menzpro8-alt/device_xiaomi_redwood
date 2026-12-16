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

package org.lineageos.settings.ui

import android.content.Context
import androidx.activity.ComponentActivity
import org.lineageos.settings.utils.LocaleHelper

open class BaseHyperActivity : ComponentActivity() {

    private var appliedLocaleTag: String = LocaleHelper.TAG_SYSTEM

    override fun attachBaseContext(newBase: Context) {
        appliedLocaleTag = LocaleHelper.getSavedLocaleTag(newBase)
        super.attachBaseContext(LocaleHelper.wrapContext(newBase, appliedLocaleTag))
    }

    override fun onResume() {
        super.onResume()
        if (LocaleHelper.getSavedLocaleTag(this) != appliedLocaleTag) {
            recreate()
        }
    }
}
