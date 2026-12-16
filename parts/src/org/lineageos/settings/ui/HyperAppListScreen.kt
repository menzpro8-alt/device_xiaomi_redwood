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

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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

data class HyperAppEntry(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
)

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

/**
 * Reusable HyperOS-style Per-App Profile List screen (used by Refresh Rate, Resolution, and Thermal).
 */
@Composable
fun HyperPerAppListScreen(
    title: String,
    subtitle: String? = null,
    modeLabels: List<String>,
    getStateForPackage: (String) -> Int,
    onSelectState: (String, Int) -> Unit,
    onBack: () -> Unit,
    headerContent: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val colors = HyperTheme.colors
    var apps by remember { mutableStateOf<List<HyperAppEntry>>(emptyList()) }
    var stateMap by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedApp by remember { mutableStateOf<HyperAppEntry?>(null) }

    LaunchedEffect(Unit) {
        val (loadedApps, loadedStates) = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val seen = HashSet<String>()
            val result = ArrayList<HyperAppEntry>()
            val states = HashMap<String, Int>()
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
                states[pkg] = getStateForPackage(pkg).coerceIn(0, modeLabels.lastIndex)
            }
            result.sortBy { it.label.lowercase() }
            result to states
        }
        apps = loadedApps
        stateMap = loadedStates
    }

    val filteredApps = remember(apps, searchQuery) {
        if (searchQuery.isBlank()) {
            apps
        } else {
            val q = searchQuery.trim().lowercase()
            apps.filter {
                it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
    }

    HyperScaffold(
        title = title,
        subtitle = subtitle,
        onBack = onBack,
    ) {
        if (headerContent != null) {
            item(key = "header_content") {
                headerContent()
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
        item(key = "search_bar") {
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
            val state = (stateMap[app.packageName] ?: 0).coerceIn(0, modeLabels.lastIndex)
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
                        .clickable { selectedApp = app }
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
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = app.packageName,
                            style = HyperTheme.typography.itemSummary,
                            color = colors.onSurfaceSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (state != 0) colors.tertiaryContainer else colors.secondaryVariant,
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = modeLabels[state],
                            style = HyperTheme.typography.itemSummary,
                            color = if (state != 0) colors.onTertiaryContainer else colors.onSecondaryVariant,
                            maxLines = 1,
                        )
                    }
                }
                if (!isLast) {
                    HyperDivider()
                }
            }
        }
    }

    selectedApp?.let { app ->
        val currentState = (stateMap[app.packageName] ?: 0).coerceIn(0, modeLabels.lastIndex)
        HyperSingleChoiceDialog(
            title = app.label,
            options = modeLabels,
            selectedIndex = currentState,
            onSelect = { newState ->
                onSelectState(app.packageName, newState)
                stateMap = stateMap + (app.packageName to newState.coerceIn(0, modeLabels.lastIndex))
            },
            onDismiss = { selectedApp = null },
        )
    }
}
