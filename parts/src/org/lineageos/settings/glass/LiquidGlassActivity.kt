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

package org.lineageos.settings.glass

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.provider.Settings
import org.lineageos.settings.ui.BaseHyperActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.lineageos.settings.R
import org.lineageos.settings.ui.HyperAppEntry
import org.lineageos.settings.ui.HyperButton
import org.lineageos.settings.ui.HyperCard
import org.lineageos.settings.ui.HyperCardRadius
import org.lineageos.settings.ui.HyperDivider
import org.lineageos.settings.ui.HyperHorizontalPadding
import org.lineageos.settings.ui.HyperMainSwitchCard
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperScaffold
import org.lineageos.settings.ui.HyperSliderPreference
import org.lineageos.settings.ui.HyperSmallTitle
import org.lineageos.settings.ui.HyperSwitch
import org.lineageos.settings.ui.HyperTheme

private const val KEY_ENABLED = "penguin_glass_tab_bars"
private const val KEY_BLUR = "penguin_liquid_glass_blur"
private const val KEY_TINT = "penguin_liquid_glass_tint"
private const val KEY_FROST = "penguin_liquid_glass_frost"
private const val KEY_HIGHLIGHT = "penguin_liquid_glass_highlight"
private const val KEY_REFRACTION = "penguin_liquid_glass_refraction"
private const val KEY_INCLUDED = "penguin_glass_tab_bars_included"
private const val KEY_INLINE = "penguin_glass_tab_bars_inline"

private const val DEFAULT_BLUR = 100
private const val DEFAULT_TINT = 0
private const val DEFAULT_FROST = 100
private const val DEFAULT_HIGHLIGHT = 100
private const val DEFAULT_REFRACTION = 100

private fun readInt(context: Context, key: String, default: Int): Int =
    Settings.Secure.getInt(context.contentResolver, key, default)

private fun writeInt(context: Context, key: String, value: Int) {
    Settings.Secure.putInt(context.contentResolver, key, value)
}

private fun readPackageSet(context: Context, key: String): Set<String> {
    val raw = Settings.Secure.getString(context.contentResolver, key) ?: return emptySet()
    return raw.split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()
}

private fun writePackageSet(context: Context, key: String, packages: Set<String>) {
    Settings.Secure.putString(
        context.contentResolver,
        key,
        packages.sorted().joinToString(","),
    )
}

private fun Drawable.toImageBitmap(sizePx: Int = 96): ImageBitmap {
    if (this is BitmapDrawable && bitmap != null) {
        return bitmap.asImageBitmap()
    }
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return bmp.asImageBitmap()
}

class LiquidGlassActivity : BaseHyperActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                val context = LocalContext.current
                val colors = HyperTheme.colors

                var enabled by remember {
                    mutableStateOf(readInt(context, KEY_ENABLED, 0) != 0)
                }
                var blur by remember {
                    mutableIntStateOf(readInt(context, KEY_BLUR, DEFAULT_BLUR).coerceIn(0, 200))
                }
                var tint by remember {
                    mutableIntStateOf(readInt(context, KEY_TINT, DEFAULT_TINT).coerceIn(-100, 100))
                }
                var frost by remember {
                    mutableIntStateOf(readInt(context, KEY_FROST, DEFAULT_FROST).coerceIn(0, 200))
                }
                var highlight by remember {
                    mutableIntStateOf(
                        readInt(context, KEY_HIGHLIGHT, DEFAULT_HIGHLIGHT).coerceIn(0, 200),
                    )
                }
                var refraction by remember {
                    mutableIntStateOf(
                        readInt(context, KEY_REFRACTION, DEFAULT_REFRACTION).coerceIn(0, 200),
                    )
                }
                var includedPackages by remember {
                    mutableStateOf(readPackageSet(context, KEY_INCLUDED))
                }
                var inlinePackages by remember {
                    mutableStateOf(readPackageSet(context, KEY_INLINE))
                }
                var apps by remember { mutableStateOf<List<HyperAppEntry>>(emptyList()) }
                var searchQuery by remember { mutableStateOf("") }

                LaunchedEffect(resumeTick) {
                    enabled = readInt(context, KEY_ENABLED, 0) != 0
                    blur = readInt(context, KEY_BLUR, DEFAULT_BLUR).coerceIn(0, 200)
                    tint = readInt(context, KEY_TINT, DEFAULT_TINT).coerceIn(-100, 100)
                    frost = readInt(context, KEY_FROST, DEFAULT_FROST).coerceIn(0, 200)
                    highlight = readInt(context, KEY_HIGHLIGHT, DEFAULT_HIGHLIGHT).coerceIn(0, 200)
                    refraction =
                        readInt(context, KEY_REFRACTION, DEFAULT_REFRACTION).coerceIn(0, 200)
                    includedPackages = readPackageSet(context, KEY_INCLUDED)
                    inlinePackages = readPackageSet(context, KEY_INLINE)
                }

                LaunchedEffect(Unit) {
                    apps = withContext(Dispatchers.IO) {
                        val pm = context.packageManager
                        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                            addCategory(Intent.CATEGORY_LAUNCHER)
                        }
                        val seen = HashSet<String>()
                        val result = ArrayList<HyperAppEntry>()
                        for (ri in pm.queryIntentActivities(launcherIntent, 0)) {
                            val pkg = ri.activityInfo?.packageName ?: continue
                            if (!seen.add(pkg)) continue
                            val appInfo = try {
                                pm.getApplicationInfo(pkg, 0)
                            } catch (_: Exception) {
                                continue
                            }
                            val label = appInfo.loadLabel(pm)?.toString() ?: pkg
                            val icon = try {
                                appInfo.loadIcon(pm).toImageBitmap()
                            } catch (_: Exception) {
                                null
                            }
                            result.add(HyperAppEntry(pkg, label, icon))
                        }
                        result.sortBy { it.label.lowercase() }
                        result
                    }
                }

                val filteredApps = remember(apps, searchQuery, includedPackages) {
                    val base = if (searchQuery.isBlank()) {
                        apps
                    } else {
                        val q = searchQuery.trim().lowercase()
                        apps.filter {
                            it.label.lowercase().contains(q) ||
                                it.packageName.lowercase().contains(q)
                        }
                    }
                    base.sortedWith(
                        compareByDescending<HyperAppEntry> { it.packageName in includedPackages }
                            .thenBy { it.label.lowercase() },
                    )
                }

                fun toggleIncluded(packageName: String, checked: Boolean) {
                    val nextIncluded = if (checked) {
                        includedPackages + packageName
                    } else {
                        includedPackages - packageName
                    }
                    includedPackages = nextIncluded
                    writePackageSet(context, KEY_INCLUDED, nextIncluded)
                    if (!checked && packageName in inlinePackages) {
                        val nextInline = inlinePackages - packageName
                        inlinePackages = nextInline
                        writePackageSet(context, KEY_INLINE, nextInline)
                    }
                }

                fun toggleInline(packageName: String) {
                    val nextInline = if (packageName in inlinePackages) {
                        inlinePackages - packageName
                    } else {
                        inlinePackages + packageName
                    }
                    inlinePackages = nextInline
                    writePackageSet(context, KEY_INLINE, nextInline)
                }

                HyperScaffold(
                    title = stringResource(R.string.liquid_glass_title),
                    subtitle = stringResource(R.string.liquid_glass_summary),
                    onBack = { finish() },
                ) {
                    item(key = "glass_main") {
                        HyperMainSwitchCard(
                            title = stringResource(R.string.liquid_glass_enable_title),
                            checked = enabled,
                            onCheckedChange = { checked ->
                                enabled = checked
                                writeInt(context, KEY_ENABLED, if (checked) 1 else 0)
                            },
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    item(key = "glass_sliders") {
                        HyperSmallTitle(stringResource(R.string.liquid_glass_appearance_section))
                        HyperCard {
                            HyperSliderPreference(
                                title = stringResource(R.string.liquid_glass_blur_title),
                                value = blur,
                                min = 0,
                                max = 200,
                                valueLabel = "$blur%",
                                enabled = enabled,
                                onValueChange = { newVal ->
                                    blur = newVal
                                    writeInt(context, KEY_BLUR, newVal)
                                },
                            )
                            HyperDivider()
                            HyperSliderPreference(
                                title = stringResource(R.string.liquid_glass_tint_title),
                                value = tint,
                                min = -100,
                                max = 100,
                                valueLabel = if (tint > 0) "+$tint%" else "$tint%",
                                enabled = enabled,
                                onValueChange = { newVal ->
                                    tint = newVal
                                    writeInt(context, KEY_TINT, newVal)
                                },
                            )
                            HyperDivider()
                            HyperSliderPreference(
                                title = stringResource(R.string.liquid_glass_frost_title),
                                value = frost,
                                min = 0,
                                max = 200,
                                valueLabel = "$frost%",
                                enabled = enabled,
                                onValueChange = { newVal ->
                                    frost = newVal
                                    writeInt(context, KEY_FROST, newVal)
                                },
                            )
                            HyperDivider()
                            HyperSliderPreference(
                                title = stringResource(R.string.liquid_glass_highlight_title),
                                value = highlight,
                                min = 0,
                                max = 200,
                                valueLabel = "$highlight%",
                                enabled = enabled,
                                onValueChange = { newVal ->
                                    highlight = newVal
                                    writeInt(context, KEY_HIGHLIGHT, newVal)
                                },
                            )
                            HyperDivider()
                            HyperSliderPreference(
                                title = stringResource(R.string.liquid_glass_refraction_title),
                                value = refraction,
                                min = 0,
                                max = 200,
                                valueLabel = "$refraction%",
                                enabled = enabled,
                                onValueChange = { newVal ->
                                    refraction = newVal
                                    writeInt(context, KEY_REFRACTION, newVal)
                                },
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item(key = "glass_reset") {
                        HyperButton(
                            text = stringResource(R.string.liquid_glass_reset_defaults),
                            onClick = {
                                blur = DEFAULT_BLUR
                                tint = DEFAULT_TINT
                                frost = DEFAULT_FROST
                                highlight = DEFAULT_HIGHLIGHT
                                refraction = DEFAULT_REFRACTION
                                writeInt(context, KEY_BLUR, DEFAULT_BLUR)
                                writeInt(context, KEY_TINT, DEFAULT_TINT)
                                writeInt(context, KEY_FROST, DEFAULT_FROST)
                                writeInt(context, KEY_HIGHLIGHT, DEFAULT_HIGHLIGHT)
                                writeInt(context, KEY_REFRACTION, DEFAULT_REFRACTION)
                            },
                            enabled = enabled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    item(key = "glass_apps_header") {
                        HyperSmallTitle(stringResource(R.string.liquid_glass_apps_section))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = HyperHorizontalPadding, vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surfaceContainer)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_apps_hint),
                                    style = HyperTheme.typography.body,
                                    color = colors.onSurfaceSummary,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = HyperTheme.typography.body.copy(color = colors.onSurface),
                                cursorBrush = SolidColor(colors.primary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    itemsIndexed(
                        items = filteredApps,
                        key = { _, item -> item.packageName },
                    ) { index, app ->
                        val isIncluded = app.packageName in includedPackages
                        val isInline = app.packageName in inlinePackages
                        val isFirst = index == 0
                        val isLast = index == filteredApps.lastIndex
                        val shape = RoundedCornerShape(
                            topStart = if (isFirst) HyperCardRadius else 0.dp,
                            topEnd = if (isFirst) HyperCardRadius else 0.dp,
                            bottomStart = if (isLast) HyperCardRadius else 0.dp,
                            bottomEnd = if (isLast) HyperCardRadius else 0.dp,
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = HyperHorizontalPadding)
                                .clip(shape)
                                .background(colors.surfaceContainer),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = enabled) {
                                        toggleIncluded(app.packageName, !isIncluded)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (app.icon != null) {
                                    Image(
                                        bitmap = app.icon,
                                        contentDescription = app.label,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.secondaryVariant),
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = HyperTheme.typography.itemTitle,
                                        color = if (enabled) {
                                            colors.onSurface
                                        } else {
                                            colors.disabledOnSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = HyperTheme.typography.itemSummary,
                                        color = if (enabled) {
                                            colors.onSurfaceSummary
                                        } else {
                                            colors.disabledOnSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isIncluded) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (isInline) {
                                                    colors.tertiaryContainer
                                                } else {
                                                    colors.secondaryVariant
                                                },
                                            )
                                            .clickable(enabled = enabled) {
                                                toggleInline(app.packageName)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = stringResource(
                                                if (isInline) {
                                                    R.string.liquid_glass_mode_inline
                                                } else {
                                                    R.string.liquid_glass_mode_floating
                                                },
                                            ),
                                            style = HyperTheme.typography.itemSummary,
                                            color = when {
                                                !enabled -> colors.disabledOnSurface
                                                isInline -> colors.onTertiaryContainer
                                                else -> colors.onSecondaryVariant
                                            },
                                            maxLines = 1,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                HyperSwitch(
                                    checked = isIncluded,
                                    enabled = enabled,
                                    onCheckedChange = { checked ->
                                        toggleIncluded(app.packageName, checked)
                                    },
                                )
                            }
                            if (!isLast) {
                                HyperDivider()
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }
}
