/*
 * Copyright (C) 2025 compose-miuix-ui contributors
 *               2026 The LineageOS Project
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

package org.lineageos.settings.about

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import org.lineageos.settings.ui.BaseHyperActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.lineageos.settings.R
import org.lineageos.settings.ui.HyperArrowPreference
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold

private data class ThirdPartyLicense(
    val name: String,
    val author: String,
    val license: String,
    val url: String,
)

private val THIRD_PARTY_LICENSES = listOf(
    ThirdPartyLicense(
        name = "Activity",
        author = "The Android Open Source Project",
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/activity",
    ),
    ThirdPartyLicense(
        name = "Activity Compose",
        author = "The Android Open Source Project",
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/activity",
    ),
    ThirdPartyLicense(
        name = "Compose Animation",
        author = "The Android Open Source Project",
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/compose-animation",
    ),
    ThirdPartyLicense(
        name = "Compose Foundation",
        author = "The Android Open Source Project",
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/compose-foundation",
    ),
    ThirdPartyLicense(
        name = "Compose Material 3",
        author = "The Android Open Source Project",
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/compose-material3",
    ),
    ThirdPartyLicense(
        name = "Compose Runtime",
        author = "The Android Open Source Project",
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/compose-runtime",
    ),
    ThirdPartyLicense(
        name = "Compose UI",
        author = "The Android Open Source Project",
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/compose-ui",
    ),
    ThirdPartyLicense(
        name = "Core",
        author = "The Android Open Source Project",
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/core",
    ),
    ThirdPartyLicense(
        name = "Core Kotlin Extensions",
        author = "The Android Open Source Project",
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/core",
    ),
    ThirdPartyLicense(
        name = "Lifecycle",
        author = "The Android Open Source Project",
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/lifecycle",
    ),
    ThirdPartyLicense(
        name = "Preference",
        author = "The Android Open Source Project",
        license = "Apache-2.0",
        url = "https://developer.android.com/jetpack/androidx/releases/preference",
    ),
    ThirdPartyLicense(
        name = "Kotlin Stdlib",
        author = "JetBrains s.r.o.",
        license = "Apache-2.0",
        url = "https://kotlinlang.org/",
    ),
    ThirdPartyLicense(
        name = "kotlinx-coroutines-android",
        author = "JetBrains s.r.o.",
        license = "Apache-2.0",
        url = "https://github.com/Kotlin/kotlinx.coroutines",
    ),
    ThirdPartyLicense(
        name = "kotlinx-coroutines-core",
        author = "JetBrains s.r.o.",
        license = "Apache-2.0",
        url = "https://github.com/Kotlin/kotlinx.coroutines",
    ),
    ThirdPartyLicense(
        name = "Miuix",
        author = "compose-miuix-ui contributors",
        license = "Apache-2.0",
        url = "https://github.com/compose-miuix-ui/miuix",
    ),
    ThirdPartyLicense(
        name = "LineageOS",
        author = "The LineageOS Project",
        license = "Apache-2.0",
        url = "https://github.com/LineageOS",
    ),
    ThirdPartyLicense(
        name = "CyanogenMod",
        author = "The CyanogenMod Project",
        license = "Apache-2.0",
        url = "https://github.com/CyanogenMod",
    ),
    ThirdPartyLicense(
        name = "Evolution X",
        author = "The Evolution X Project",
        license = "Apache-2.0",
        url = "https://github.com/Evolution-X",
    ),
    ThirdPartyLicense(
        name = "crDroid Android",
        author = "crDroid Android Project",
        license = "Apache-2.0",
        url = "https://github.com/crdroidandroid",
    ),
    ThirdPartyLicense(
        name = "DerpFest ROM",
        author = "DerpFest ROM",
        license = "Apache-2.0",
        url = "https://github.com/DerpFest-AOSP",
    ),
    ThirdPartyLicense(
        name = "OmniROM",
        author = "The OmniROM Project",
        license = "GPL-2.0",
        url = "https://github.com/omnirom",
    ),
)

class LicensesActivity : BaseHyperActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                HyperScaffold(
                    title = stringResource(R.string.about_third_party_licenses),
                    onBack = { finish() },
                ) {
                    items(
                        items = THIRD_PARTY_LICENSES,
                        key = { it.name },
                    ) { item ->
                        HyperCard {
                            HyperArrowPreference(
                                title = item.name,
                                summary = "${item.author} · ${item.license}",
                                onClick = {
                                    try {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(item.url)),
                                        )
                                    } catch (_: Throwable) {
                                    }
                                },
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}
