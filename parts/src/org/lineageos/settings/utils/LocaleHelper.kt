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
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import java.util.Locale
import org.lineageos.settings.R

object LocaleHelper {

    private const val PREFS_NAME = "app_locale_prefs"
    private const val KEY_LOCALE_TAG = "locale_tag"

    const val TAG_SYSTEM = ""

    data class LanguageOption(
        val tag: String,
        val nativeLabel: String?,
    )

    // Mirrors packages/resources/devicesettings/res/values-*
    private val DEVICE_SETTINGS_LOCALE_TAGS = listOf(
        "af", "ar", "as", "ast-ES", "az", "be", "bg", "bn", "bs", "ca", "ckb",
        "cs", "csb-PL", "cy", "da", "de", "el", "en", "en-AU", "en-CA", "en-GB",
        "en-IN", "eo", "es", "es-MX", "es-US", "et", "eu", "fa", "fi", "fil-PH",
        "fr", "frp-IT", "fur-IT", "fy-NL", "ga-IE", "gd", "gl", "gu", "he",
        "hr", "hu", "hy-AM", "id", "is", "it", "ja", "ka", "kab-DZ", "kk-KZ",
        "km-KH", "kn", "ko", "ky-KG", "lb", "lo-LA", "lt", "lv", "mk-MK", "ml",
        "mn-MN", "mr", "ms-MY", "my-MM", "nb", "ne-NP", "nl", "nn-NO", "oc-FR",
        "or", "pa-IN", "pl", "pt-BR", "pt-PT", "ro", "ru", "sc-IT", "si-LK",
        "sk", "sl", "sq", "sr", "sv", "ta", "te", "th", "tr", "ug", "uk",
        "ur-PK", "uz-UZ", "vi", "zh-CN", "zh-HK", "zh-TW",
    )

    val supportedLanguages: List<LanguageOption> by lazy {
        val entries = DEVICE_SETTINGS_LOCALE_TAGS.map { tag ->
            val locale = Locale.forLanguageTag(tag)
            val raw = locale.getDisplayName(locale).ifBlank { tag }
            val label = raw.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(locale) else it.toString()
            }
            LanguageOption(tag = tag, nativeLabel = label)
        }.sortedBy { it.nativeLabel?.lowercase(Locale.ROOT) }
        listOf(LanguageOption(TAG_SYSTEM, null)) + entries
    }

    fun getSavedLocaleTag(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LOCALE_TAG, TAG_SYSTEM).orEmpty()
    }

    fun setSavedLocaleTag(context: Context, tag: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LOCALE_TAG, tag).apply()
    }

    fun getDisplayLabel(context: Context, tag: String): String {
        val option = supportedLanguages.firstOrNull { it.tag == tag }
        return option?.nativeLabel ?: context.getString(R.string.app_language_system_default)
    }

    fun wrapContext(base: Context, tag: String): Context {
        if (tag.isEmpty()) {
            val sysLocale = Resources.getSystem().configuration.locales[0]
            if (sysLocale != null) {
                Locale.setDefault(sysLocale)
            }
            return base
        }
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocales(LocaleList(locale))
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
