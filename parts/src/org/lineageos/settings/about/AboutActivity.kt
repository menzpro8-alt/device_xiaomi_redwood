/*
 * Copyright (C) 2026 compose-miuix-ui contributors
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

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.BitmapDrawable
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemProperties
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.lineageos.settings.R
import org.lineageos.settings.ui.BaseHyperActivity
import org.lineageos.settings.ui.HyperArrowPreference
import org.lineageos.settings.ui.HyperBgEffectBackground
import org.lineageos.settings.ui.HyperBottomDialog
import org.lineageos.settings.ui.HyperDivider
import org.lineageos.settings.ui.HyperGlassTopBar
import org.lineageos.settings.ui.HyperHorizontalPadding
import org.lineageos.settings.ui.HyperMiuixTheme
import org.lineageos.settings.ui.HyperSettingsGearIcon
import org.lineageos.settings.ui.HyperSingleChoiceDialog
import org.lineageos.settings.ui.HyperSmallTitle
import org.lineageos.settings.ui.HyperSwitchPreference
import org.lineageos.settings.ui.HyperTheme
import org.lineageos.settings.ui.hyperAboutTextBlend
import org.lineageos.settings.ui.hyperBackdropSource
import org.lineageos.settings.ui.hyperOverScrollVertical
import org.lineageos.settings.ui.isHyperBgShaderSupported
import org.lineageos.settings.ui.rememberHyperBackdropState
import org.lineageos.settings.utils.RomUtils

private const val AVATAR_CACHE_TTL_MS = 24L * 60L * 60L * 1000L

class AboutActivity : BaseHyperActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HyperMiuixTheme {
                AboutScreen(onBack = { finish() })
            }
        }
    }
}

private fun resolveDeviceMarketName(context: Context): String {
    val raw = SystemProperties.get("ro.product.marketname", "").trim().ifEmpty { Build.MODEL }
    return if (raw.startsWith("Redmi ", ignoreCase = true)) {
        "${context.getString(R.string.brand_prefix_redmi)}${raw.substring(5)}"
    } else {
        raw
    }
}

private fun resolveRomVersion(): String {
    fun prop(key: String): String = try {
        SystemProperties.get(key, "").trim()
    } catch (_: Throwable) {
        ""
    }

    return when {
        RomUtils.isOplusRom() -> prop("ro.build.display.id.show")
        RomUtils.isMiuiRom() -> {
            prop("ro.mi.os.version.incremental")
                .ifEmpty { prop("ro.build.version.incremental") }
                .ifEmpty { Build.VERSION.INCREMENTAL }
        }
        else -> {
            val lineageVer = prop("ro.lineage.build.version")
            if (lineageVer.isNotEmpty()) {
                "LineageOS $lineageVer"
            } else {
                "Android ${Build.VERSION.RELEASE}"
            }
        }
    }
}

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
    }
}

private fun openGitHubProfile(context: Context, username: String) =
    openUrl(context, "https://github.com/$username")

private fun openDeviceInfoSettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
    } catch (_: ActivityNotFoundException) {
    }
}

@Composable
private fun rememberGitHubAvatar(username: String): ImageBitmap? {
    val context = LocalContext.current
    var avatar by remember(username) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(username) {
        val initial = withContext(Dispatchers.IO) {
            val cachedFile = File(context.cacheDir, "gh_avatar_$username.img")
            if (cachedFile.isFile) {
                BitmapFactory.decodeFile(cachedFile.absolutePath)?.asImageBitmap()
            } else {
                null
            }
        }
        if (initial != null) {
            avatar = initial
        }

        val fresh = withContext(Dispatchers.IO) {
            val cachedFile = File(context.cacheDir, "gh_avatar_$username.img")
            val now = System.currentTimeMillis()
            if (cachedFile.isFile && (now - cachedFile.lastModified()) < AVATAR_CACHE_TTL_MS) {
                return@withContext null
            }
            var conn: HttpURLConnection? = null
            try {
                conn = (URL("https://github.com/$username.png?size=128").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4000
                    readTimeout = 4000
                    instanceFollowRedirects = true
                }
                if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                    val bytes = conn.inputStream.use { it.readBytes() }
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bmp != null) {
                        val tmp = File(context.cacheDir, "gh_avatar_${username}.tmp")
                        tmp.writeBytes(bytes)
                        tmp.renameTo(cachedFile)
                        bmp.asImageBitmap()
                    } else {
                        null
                    }
                } else {
                    null
                }
            } catch (_: Throwable) {
                null
            } finally {
                conn?.disconnect()
            }
        }
        if (fresh != null) {
            avatar = fresh
        }
    }

    return avatar
}

private val AboutGlassCardRadius = 20.dp
private const val ABOUT_GLASS_LIGHT_ALPHA = 0x8C / 255f
private const val ABOUT_GLASS_DARK_ALPHA = 0x14 / 255f

@Composable
private fun AboutGlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = HyperTheme.colors
    val cardBg = if (colors.isDark) {
        colors.onSurface.copy(alpha = ABOUT_GLASS_DARK_ALPHA)
    } else {
        colors.surfaceContainer.copy(alpha = ABOUT_GLASS_LIGHT_ALPHA)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = HyperHorizontalPadding)
            .clip(RoundedCornerShape(AboutGlassCardRadius))
            .background(cardBg),
        content = content,
    )
}

private data class DeviceSpecs(
    val device: String,
    val battery: String,
    val cpu: String,
    val ram: String,
    val resolution: String,
    val screen: String,
    val camera: String,
)

private fun resolveDeviceSpecs(context: Context): DeviceSpecs {
    val device = resolveDeviceMarketName(context)

    val battery = readBatteryCapacityMah(context)?.let { "${it}mAh" }
        ?: context.getString(R.string.config_spec_battery)

    val cpu = when {
        Build.SOC_MODEL.equals("SM7325", ignoreCase = true) ->
            context.getString(R.string.about_spec_cpu_sm7325)
        Build.SOC_MODEL.isNotBlank() && Build.SOC_MODEL != Build.UNKNOWN -> Build.SOC_MODEL
        else -> context.getString(R.string.about_spec_cpu_sm7325)
    }

    val ram = readStandardRam(context)
    val resolution = readPhysicalResolution(context)
    val screen = context.getString(R.string.config_spec_screen)
    val camera = resolveCameraSummary(context)

    return DeviceSpecs(
        device = device,
        battery = battery,
        cpu = cpu,
        ram = ram,
        resolution = resolution,
        screen = screen,
        camera = camera,
    )
}

private fun readBatteryCapacityMah(context: Context): Int? {
    return try {
        val cls = Class.forName("com.android.internal.os.PowerProfile")
        val profile = cls.getConstructor(Context::class.java).newInstance(context)
        val cap = (cls.getMethod("getBatteryCapacity").invoke(profile) as? Double)?.roundToInt()
        cap?.takeIf { it > 0 }?.let { ((it + 50) / 100) * 100 }
    } catch (_: ReflectiveOperationException) {
        null
    }
}

private fun readStandardRam(context: Context): String {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val mi = ActivityManager.MemoryInfo()
    if (am == null) return "N/A"
    am.getMemoryInfo(mi)
    val totalGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0)
    val tiers = doubleArrayOf(2.0, 3.0, 4.0, 6.0, 8.0, 12.0, 16.0, 24.0)
    val ramGb = tiers.firstOrNull { totalGb <= it } ?: kotlin.math.ceil(totalGb)
    val zramGb = readStandardZramGb()
    return if (zramGb != null) {
        String.format(Locale.getDefault(), "%.1f + %.1f GB", ramGb, zramGb)
    } else {
        String.format(Locale.getDefault(), "%.1f GB", ramGb)
    }
}

private fun readZramDisksizeMiB(): Int? {
    return try {
        val bytes = File("/sys/block/zram0/disksize").readText().trim().toLongOrNull() ?: return null
        if (bytes <= 0L) return null
        (bytes / (1024L * 1024L)).toInt()
    } catch (_: Throwable) {
        null
    }
}

private fun readStandardZramGb(): Double? {
    val zramMiB = readZramDisksizeMiB() ?: readSwapTotalMiB() ?: return null
    if (zramMiB <= 0) return null
    val zramGb = zramMiB / 1024.0
    val tiers = doubleArrayOf(1.0, 2.0, 3.0, 4.0, 6.0, 8.0, 12.0, 16.0)
    return tiers.firstOrNull { zramGb <= it } ?: kotlin.math.ceil(zramGb)
}

private fun readSwapTotalMiB(): Int? {
    return try {
        val line = File("/proc/meminfo").useLines { lines ->
            lines.firstOrNull { it.startsWith("SwapTotal:") }
        } ?: return null
        val kb = line.substringAfter(":").trim().substringBefore(" ").toLongOrNull() ?: return null
        (kb / 1024L).toInt()
    } catch (_: java.io.IOException) {
        null
    }
}

private fun readPhysicalResolution(context: Context): String {
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return "N/A"
    val bounds = wm.maximumWindowMetrics.bounds
    val height = max(bounds.width(), bounds.height())
    val width = min(bounds.width(), bounds.height())
    return "${height}\u00D7${width}"
}

private fun resolveCameraSummary(context: Context): String {
    var front = context.getString(R.string.config_spec_camera_front)
    var rear = context.getString(R.string.config_spec_camera_rear)

    if (front.isBlank() || rear.isBlank()) {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        if (cm != null) {
            val frontMps = mutableListOf<Int>()
            val rearMps = mutableListOf<Int>()
            try {
                for (id in cm.cameraIdList) {
                    val chars = cm.getCameraCharacteristics(id)
                    val facing = chars.get(CameraCharacteristics.LENS_FACING)
                    val size = chars.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE) ?: continue
                    val mp = ((size.width.toLong() * size.height.toLong()) / 1_000_000.0).roundToInt()
                    if (mp <= 0) continue
                    when (facing) {
                        CameraCharacteristics.LENS_FACING_FRONT -> frontMps.add(mp)
                        CameraCharacteristics.LENS_FACING_BACK -> rearMps.add(mp)
                    }
                }
            } catch (_: CameraAccessException) {
            }
            if (front.isBlank() && frontMps.isNotEmpty()) {
                front = frontMps.joinToString("+") { "${it}MP" }
            }
            if (rear.isBlank() && rearMps.isNotEmpty()) {
                rear = rearMps.joinToString("+") { "${it}MP" }
            }
        }
    }

    val parts = buildList {
        if (front.isNotBlank()) add(context.getString(R.string.about_spec_camera_front, front))
        if (rear.isNotBlank()) add(context.getString(R.string.about_spec_camera_rear, rear))
    }
    return parts.joinToString(" ")
}

@Composable
private fun AboutDeviceSpecsCard(
    specs: DeviceSpecs,
    onClick: () -> Unit,
) {
    AboutGlassCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SpecItem(
                    iconRes = R.drawable.model,
                    label = stringResource(R.string.about_spec_device),
                    value = specs.device,
                    modifier = Modifier.weight(1f),
                )
                SpecItem(
                    iconRes = R.drawable.battery,
                    label = stringResource(R.string.about_spec_battery),
                    value = specs.battery,
                    modifier = Modifier.weight(1f),
                )
                SpecItem(
                    iconRes = R.drawable.cpu,
                    label = stringResource(R.string.about_spec_cpu),
                    value = specs.cpu,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SpecItem(
                    iconRes = R.drawable.ram,
                    label = stringResource(R.string.about_spec_ram),
                    value = specs.ram,
                    modifier = Modifier.weight(1f),
                )
                SpecItem(
                    iconRes = R.drawable.resolution,
                    label = stringResource(R.string.about_spec_resolution),
                    value = specs.resolution,
                    modifier = Modifier.weight(1f),
                )
                SpecItem(
                    iconRes = R.drawable.screen,
                    label = stringResource(R.string.about_spec_screen),
                    value = specs.screen,
                    modifier = Modifier.weight(1f),
                )
            }
            SpecItem(
                iconRes = R.drawable.camera,
                label = stringResource(R.string.about_spec_camera),
                value = specs.camera,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SpecItem(
    @DrawableRes iconRes: Int,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    maxLines: Int = 2,
) {
    val colors = HyperTheme.colors
    Column(modifier = modifier) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = colors.onSurfaceSummary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = colors.onSurfaceSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            maxLines = maxLines,
            softWrap = true,
        )
    }
}

@Composable
private fun AboutInfoRow(
    title: String,
    value: String? = null,
    summary: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = HyperTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = HyperTheme.typography.itemTitle,
                color = colors.onSurface,
            )
            if (!summary.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = summary,
                    style = HyperTheme.typography.itemSummary,
                    color = colors.onSurfaceSummary,
                )
            }
        }
        if (!value.isNullOrEmpty()) {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = value,
                style = HyperTheme.typography.itemSummary,
                color = colors.onSurfaceAction,
            )
        }
        if (onClick != null) {
            Spacer(modifier = Modifier.width(4.dp))
            AboutChevronIcon(color = colors.onSurfaceAction)
        }
    }
}

@Composable
private fun AboutChevronIcon(color: Color) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val stroke = 1.8.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.35f, size.height * 0.22f),
            end = Offset(size.width * 0.68f, size.height * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.68f, size.height * 0.5f),
            end = Offset(size.width * 0.35f, size.height * 0.78f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

private data class CreditAuthor(
    val name: String,
    val github: String? = null,
)

private val ABOUT_CREDITS = listOf(
    CreditAuthor("カオナシ", "KamiKaonashi"),
    CreditAuthor("Mayuresh", "mayuresh2543"),
    CreditAuthor("YuKongA", "YuKongA"),
    CreditAuthor("Adithya R", "adithya2306"),
    CreditAuthor("Anierin Bliss", "AnierinBliss"),
    CreditAuthor("Arian", "ArianK16a"),
    CreditAuthor("Bruno Martins", "bgcngm"),
    CreditAuthor("Chaohui Wang", "wangchaohui"),
    CreditAuthor("Emanuel", "EmanuelCN"),
    CreditAuthor("Mudit", "Mudit200408"),
    CreditAuthor("Peter Kalauskas"),
    CreditAuthor("Kleidione Freitas", "kleidione"),
    CreditAuthor("K. Samba Siva Rao", "kssrao13882"),
    CreditAuthor("someone5678", "someone5678"),
    CreditAuthor("TheScarastic", "TheScarastic"),
    CreditAuthor("alibei", "alibei"),
    CreditAuthor("Nauval Rizky", "nullxception"),
    CreditAuthor("Aditya Mohan", "poad42"),
    CreditAuthor("星辉无月", "hss2671"),
)

@Composable
private fun AboutProfileRow(
    name: String,
    username: String? = null,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = HyperTheme.colors
    val avatar = username?.let { rememberGitHubAvatar(it) }
    val avatarBorder = if (colors.isDark) {
        Color.White.copy(alpha = 0.18f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = if (avatar != null) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (avatar != null) {
            Image(
                bitmap = avatar,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .border(0.75.dp, avatarBorder, CircleShape),
            )
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = HyperTheme.typography.itemTitle,
                color = colors.onSurface,
            )
            if (!subtitle.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = HyperTheme.typography.itemSummary,
                    color = colors.onSurfaceSummary,
                )
            }
        }
        if (onClick != null) {
            Spacer(modifier = Modifier.width(8.dp))
            AboutChevronIcon(color = colors.onSurfaceAction)
        }
    }
}

@Composable
private fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val colors = HyperTheme.colors
    val density = LocalDensity.current
    val shaderSupported = remember { isHyperBgShaderSupported() }
    val romVersion = remember { resolveRomVersion() }
    val deviceSpecs = remember(context) { resolveDeviceSpecs(context) }

    val appIcon: ImageBitmap? = remember(context) {
        try {
            val drawable = context.packageManager.getApplicationIcon(context.packageName)
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                drawable.bitmap.asImageBitmap()
            } else {
                val sizePx = with(density) { 74.dp.roundToPx() }.coerceAtLeast(128)
                val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                val canvas = AndroidCanvas(bmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bmp.asImageBitmap()
            }
        } catch (_: Throwable) {
            null
        }
    }

    var isOs3Effect by remember { mutableStateOf(true) }
    var dynamicBackground by remember { mutableStateOf(shaderSupported) }
    var isFullScreenBackground by remember { mutableStateOf(true) }
    var showEffectDialog by remember { mutableStateOf(false) }
    var showVariantPicker by remember { mutableStateOf(false) }
    var showMaintainerLinksDialog by remember { mutableStateOf(false) }

    val lazyListState = rememberLazyListState()
    val backdrop = rememberHyperBackdropState()
    val bgBackdrop = rememberHyperBackdropState()
    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topBarHeightDp = statusTopDp + 60.dp
    val logoHeightPx = remember { mutableIntStateOf(0) }

    val scrollProgress by remember(lazyListState) {
        derivedStateOf {
            when {
                lazyListState.firstVisibleItemIndex > 0 -> 1f
                else -> {
                    val spacer = lazyListState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.key == "logoSpacer" }
                    if (spacer != null && spacer.size > 0) {
                        (lazyListState.firstVisibleItemScrollOffset.toFloat() / spacer.size)
                            .coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                }
            }
        }
    }

    val topBarCollapseState = remember {
        derivedStateOf {
            if (scrollProgress >= 0.45f) {
                ((scrollProgress - 0.45f) / 0.55f).coerceIn(0f, 1f)
            } else {
                0f
            }
        }
    }

    val bgFrameTick = remember { mutableIntStateOf(0) }
    LaunchedEffect(isOs3Effect, dynamicBackground, isFullScreenBackground, colors.isDark) {
        bgFrameTick.intValue++
    }
    val bgRedrawSignal = remember {
        { bgFrameTick.intValue }
    }
    val redrawSignal = remember(lazyListState) {
        {
            lazyListState.firstVisibleItemIndex * 10000 +
                lazyListState.firstVisibleItemScrollOffset +
                bgFrameTick.intValue
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        HyperBgEffectBackground(
            dynamicBackground = dynamicBackground,
            isOs3Effect = isOs3Effect,
            isFullSize = isFullScreenBackground,
            modifier = Modifier
                .fillMaxSize()
                .hyperBackdropSource(backdrop, colors.surface, redrawSignal),
            bgModifier = Modifier.hyperBackdropSource(bgBackdrop, colors.surface, bgRedrawSignal),
            alpha = { 1f - scrollProgress },
            onFrame = {
                if (scrollProgress < 1f) {
                    bgFrameTick.intValue++
                }
            },
        ) {
            Layout(
                modifier = Modifier.fillMaxSize(),
                content = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                top = topBarHeightDp + 52.dp,
                                start = 24.dp,
                                end = 24.dp,
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(88.dp)
                                .graphicsLayer {
                                    val iconProgress =
                                        ((scrollProgress - 0.35f) / 0.15f).coerceIn(0f, 1f)
                                    clip = true
                                    shape = RoundedCornerShape(24.dp)
                                    alpha = 1f - iconProgress
                                    scaleX = 1f - (iconProgress * 0.05f)
                                    scaleY = 1f - (iconProgress * 0.05f)
                                }
                                .background(
                                    if (colors.isDark) Color(0xFF1E222B) else Color.White,
                                ),
                        ) {
                            if (appIcon != null) {
                                Image(
                                    bitmap = appIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(74.dp),
                                )
                            } else {
                                HyperSettingsGearIcon(color = colors.primary)
                            }
                        }

                        Text(
                            text = stringResource(R.string.about_app_title),
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 35.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .padding(top = 14.dp, bottom = 6.dp)
                                .graphicsLayer {
                                    val nameProgress =
                                        ((scrollProgress - 0.20f) / 0.15f).coerceIn(0f, 1f)
                                    alpha = 1f - nameProgress
                                    scaleX = 1f - (nameProgress * 0.05f)
                                    scaleY = 1f - (nameProgress * 0.05f)
                                }
                                .hyperAboutTextBlend(
                                    backdrop = bgBackdrop,
                                    isDark = colors.isDark,
                                    redrawSignal = bgRedrawSignal,
                                    enabled = shaderSupported,
                                ),
                        )

                        Text(
                            text = romVersion,
                            color = colors.onSurfaceSummary,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    val subProgress =
                                        ((scrollProgress - 0.05f) / 0.15f).coerceIn(0f, 1f)
                                    alpha = 1f - subProgress
                                    scaleX = 1f - (subProgress * 0.05f)
                                    scaleY = 1f - (subProgress * 0.05f)
                                },
                        )
                    }

                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier
                            .fillMaxSize()
                            .hyperOverScrollVertical(),
                        contentPadding = PaddingValues(top = topBarHeightDp, bottom = 32.dp),
                    ) {
                        item(key = "logoSpacer") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .layout { measurable, constraints ->
                                        val totalHeight = (
                                            logoHeightPx.intValue -
                                                topBarHeightDp.roundToPx() +
                                                126.dp.roundToPx()
                                            ).coerceAtLeast(0)
                                        val placeable = measurable.measure(
                                            constraints.copy(
                                                minHeight = totalHeight,
                                                maxHeight = totalHeight,
                                            ),
                                        )
                                        layout(placeable.width, placeable.height) {
                                            placeable.place(0, 0)
                                        }
                                    }
                                    .then(
                                        if (shaderSupported) {
                                            Modifier.pointerInput(Unit) {
                                                detectTapGestures(
                                                    onTap = { showEffectDialog = true },
                                                )
                                            }
                                        } else {
                                            Modifier
                                        },
                                    ),
                            )
                        }

                        item(key = "about_cards") {
                            Box {
                                Spacer(modifier = Modifier.fillParentMaxHeight())
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    AboutGlassCard {
                                        AboutProfileRow(
                                            name = "Rimaki",
                                            username = "Rimaki5",
                                            subtitle = stringResource(R.string.about_maintainer_title),
                                            onClick = { showMaintainerLinksDialog = true },
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    AboutDeviceSpecsCard(
                                        specs = deviceSpecs,
                                        onClick = { openDeviceInfoSettings(context) },
                                    )

                                    HyperSmallTitle(stringResource(R.string.about_credits_category))

                                    AboutGlassCard {
                                        ABOUT_CREDITS.forEach { credit ->
                                            AboutProfileRow(
                                                name = credit.name,
                                                username = credit.github,
                                                onClick = credit.github?.let { gh ->
                                                    { openGitHubProfile(context, gh) }
                                                },
                                            )
                                        }
                                    }

                                    HyperSmallTitle(stringResource(R.string.about_source_category))

                                    AboutGlassCard {
                                        AboutInfoRow(
                                            title = stringResource(R.string.about_app_title),
                                            onClick = {
                                                openUrl(
                                                    context,
                                                    "https://github.com/Fucking-Projekt/device_batu/tree/lineage-24.0-64_32/parts",
                                                )
                                            },
                                        )
                                        AboutInfoRow(
                                            title = stringResource(R.string.about_source_device_tree),
                                            onClick = {
                                                openUrl(
                                                    context,
                                                    "https://github.com/Fucking-Projekt/device_batu/tree/lineage-24.0-64_32",
                                                )
                                            },
                                        )
                                        AboutInfoRow(
                                            title = stringResource(R.string.about_source_vendor_tree),
                                            onClick = {
                                                openUrl(
                                                    context,
                                                    "https://github.com/Fucking-Projekt/vendor_batu/tree/lineage-24.0-64_32",
                                                )
                                            },
                                        )
                                        AboutInfoRow(
                                            title = stringResource(R.string.about_source_kernel_tree),
                                            onClick = {
                                                openUrl(
                                                    context,
                                                    "https://github.com/Fucking-Projekt/android_kernel_xiaomi_stone/tree/meme-bak",
                                                )
                                            },
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    AboutGlassCard {
                                        AboutInfoRow(
                                            title = stringResource(R.string.about_license_title),
                                            value = "Apache-2.0",
                                            onClick = {
                                                openUrl(
                                                    context,
                                                    "https://www.apache.org/licenses/LICENSE-2.0.txt",
                                                )
                                            },
                                        )
                                        AboutInfoRow(
                                            title = stringResource(R.string.about_third_party_licenses),
                                            onClick = {
                                                context.startActivity(
                                                    Intent(context, LicensesActivity::class.java),
                                                )
                                            },
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))
                                    Spacer(modifier = Modifier.navigationBarsPadding())
                                }
                            }
                        }
                    }
                },
            ) { measurables, constraints ->
                val relaxed = constraints.copy(minWidth = 0, minHeight = 0)
                val logoPlaceable = measurables[0].measure(relaxed)
                if (logoHeightPx.intValue != logoPlaceable.height) {
                    logoHeightPx.intValue = logoPlaceable.height
                }
                val listPlaceable = measurables[1].measure(relaxed)
                val width = constraints.constrainWidth(
                    maxOf(logoPlaceable.width, listPlaceable.width),
                )
                val height = constraints.constrainHeight(
                    maxOf(logoPlaceable.height, listPlaceable.height),
                )
                layout(width, height) {
                    logoPlaceable.placeRelative(0, 0)
                    listPlaceable.placeRelative(0, 0)
                }
            }
        }

        HyperGlassTopBar(
            title = stringResource(R.string.about_title),
            collapseProgress = { topBarCollapseState.value },
            backdrop = backdrop,
            redrawSignal = redrawSignal,
            onBack = onBack,
            alwaysShowTitle = false,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }

    if (showEffectDialog && shaderSupported) {
        HyperBottomDialog(
            title = stringResource(R.string.about_bg_effect_title),
            onDismiss = { showEffectDialog = false },
        ) {
            HyperArrowPreference(
                title = stringResource(R.string.about_bg_effect_variant),
                endText = if (isOs3Effect) "OS3" else "OS2",
                onClick = { showVariantPicker = true },
            )
            HyperDivider()
            HyperSwitchPreference(
                title = stringResource(R.string.about_bg_effect_dynamic),
                checked = dynamicBackground,
                onCheckedChange = { dynamicBackground = it },
            )
            HyperDivider()
            HyperSwitchPreference(
                title = stringResource(R.string.about_bg_effect_fullscreen),
                checked = isFullScreenBackground,
                onCheckedChange = { isFullScreenBackground = it },
            )
        }
    }

    if (showVariantPicker) {
        HyperSingleChoiceDialog(
            title = stringResource(R.string.about_bg_effect_variant),
            options = listOf("OS2", "OS3"),
            selectedIndex = if (isOs3Effect) 1 else 0,
            onSelect = { isOs3Effect = (it == 1) },
            onDismiss = { showVariantPicker = false },
        )
    }

    if (showMaintainerLinksDialog) {
        HyperBottomDialog(
            title = "Rimaki",
            onDismiss = { showMaintainerLinksDialog = false },
        ) {
            HyperArrowPreference(
                title = stringResource(R.string.about_social_github),
                onClick = {
                    showMaintainerLinksDialog = false
                    openUrl(context, "https://github.com/Rimaki5")
                },
            )
            HyperDivider()
            HyperArrowPreference(
                title = stringResource(R.string.about_social_telegram),
                onClick = {
                    showMaintainerLinksDialog = false
                    openUrl(context, "https://t.me/Rimaki5")
                },
            )
            HyperDivider()
            HyperArrowPreference(
                title = stringResource(R.string.about_social_coolapk),
                onClick = {
                    showMaintainerLinksDialog = false
                    openUrl(context, "https://www.coolapk.com/u/41428465")
                },
            )
        }
    }
}
