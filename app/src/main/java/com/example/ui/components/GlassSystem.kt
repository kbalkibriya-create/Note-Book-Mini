package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.prefs.*
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.*
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

val LocalGlassSettings = compositionLocalOf { UserSettings() }

/**
 * Full-display edge-to-edge blurred ambient backdrop supporting:
 * - Curated Gradient Color Palettes (6 presets)
 * - Procedural Default Textures (6 presets)
 * - Custom Gallery Photo with live blur intensity & readability scrim
 */
@Composable
fun GlassAppBackdrop(
    settings: UserSettings,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = settings.themeMode != AppThemeMode.LIGHT
    val isAmoled = settings.themeMode == AppThemeMode.AMOLED
    val blurDp = settings.blurIntensity.dp
    val palette = bgColorsFor(settings.bgColorPreset, isDark, isAmoled)

    Box(modifier = modifier.fillMaxSize()) {
        // Layer 1: Background Visual (blurred cleanly behind foreground UI)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blurDp > 0.dp) Modifier.blur(blurDp * 0.65f) else Modifier)
        ) {
            when (settings.bgStyle) {
                BgStyle.PHOTO -> {
                    val photoFile = settings.customBgPhotoPath?.let { File(it) }
                    if (photoFile != null && photoFile.exists()) {
                        AsyncImage(
                            model = photoFile,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (blurDp > 0.dp) Modifier.blur(blurDp) else Modifier)
                        )
                    } else {
                        AmbientMeshBackground(palette, isDark)
                    }
                }
                BgStyle.TEXTURE -> {
                    TextureBackground(settings.bgTexturePreset, palette, isDark)
                }
                BgStyle.GRADIENT -> {
                    AmbientMeshBackground(palette, isDark)
                }
            }
        }

        // Layer 2: Soft translucent scrim ensuring crisp Bengali & English readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    when {
                        settings.bgStyle == BgStyle.PHOTO && isDark -> Color.Black.copy(alpha = 0.42f)
                        settings.bgStyle == BgStyle.PHOTO && !isDark -> Color.White.copy(alpha = 0.30f)
                        isAmoled -> Color.Black.copy(alpha = 0.55f)
                        isDark -> Color(0xFF071124).copy(alpha = 0.25f)
                        else -> Color.White.copy(alpha = 0.16f)
                    }
                )
        )

        // Layer 3: Foreground crisp app content
        content()
    }
}

private fun bgColorsFor(preset: BgColorPreset, isDark: Boolean, isAmoled: Boolean): List<Color> {
    if (isAmoled) {
        return listOf(Color(0xFF000000), Color(0xFF0A1428), Color(0xFF1A2B55), Color(0xFF2B2105))
    }
    return when (preset) {
        BgColorPreset.ROYAL_OCEAN -> if (isDark)
            listOf(Color(0xFF071530), Color(0xFF0D2D6B), Color(0xFF1656B0), Color(0xFFD49E00))
        else
            listOf(Color(0xFFEAF2FF), Color(0xFFD3E4FF), Color(0xFFA7CBFF), Color(0xFFFFEAB0))

        BgColorPreset.AURORA_GOLD -> if (isDark)
            listOf(Color(0xFF0A162E), Color(0xFF183661), Color(0xFF8C6200), Color(0xFF216E66))
        else
            listOf(Color(0xFFFFF8E6), Color(0xFFFFE9AE), Color(0xFFCDE2FF), Color(0xFFC2F0E2))

        BgColorPreset.PEARL_FROST -> if (isDark)
            listOf(Color(0xFF111827), Color(0xFF1F2937), Color(0xFF374151), Color(0xFF4B5563))
        else
            listOf(Color(0xFFF8FAFF), Color(0xFFE8EEF8), Color(0xFFDCE7F7), Color(0xFFF3E8FF))

        BgColorPreset.SUNSET_CORAL -> if (isDark)
            listOf(Color(0xFF1E1233), Color(0xFF5A2147), Color(0xFF9E3A4A), Color(0xFFD17A22))
        else
            listOf(Color(0xFFFFF1EB), Color(0xFFFFD5C8), Color(0xFFE8C8F5), Color(0xFFFFE8B8))

        BgColorPreset.EMERALD_MIST -> if (isDark)
            listOf(Color(0xFF061E1B), Color(0xFF0B4239), Color(0xFF146B5C), Color(0xFFC99B00))
        else
            listOf(Color(0xFFE6FBF5), Color(0xFFC3F0E3), Color(0xFFCFE6FF), Color(0xFFFFF2C2))

        BgColorPreset.MIDNIGHT_SAPPHIRE -> if (isDark)
            listOf(Color(0xFF050B1C), Color(0xFF0F214C), Color(0xFF2A3E99), Color(0xFF6B2FA0))
        else
            listOf(Color(0xFFE4ECFF), Color(0xFFC9D8FF), Color(0xFFDFCCFF), Color(0xFFBDE3FF))
    }
}

@Composable
private fun AmbientMeshBackground(palette: List<Color>, isDark: Boolean) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(palette[0], palette[1], palette[0])
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette[2].copy(alpha = if (isDark) 0.55f else 0.72f), Color.Transparent),
                center = Offset(size.width * 0.15f, size.height * 0.16f),
                radius = size.width * 0.75f
            ),
            radius = size.width * 0.75f,
            center = Offset(size.width * 0.15f, size.height * 0.16f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette[3].copy(alpha = if (isDark) 0.42f else 0.65f), Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.34f),
                radius = size.width * 0.65f
            ),
            radius = size.width * 0.65f,
            center = Offset(size.width * 0.88f, size.height * 0.34f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette[2].copy(alpha = if (isDark) 0.36f else 0.50f), Color.Transparent),
                center = Offset(size.width * 0.25f, size.height * 0.82f),
                radius = size.width * 0.70f
            ),
            radius = size.width * 0.70f,
            center = Offset(size.width * 0.25f, size.height * 0.82f)
        )
    }
}

@Composable
private fun TextureBackground(preset: BgTexturePreset, palette: List<Color>, isDark: Boolean) {
    Box(Modifier.fillMaxSize()) {
        AmbientMeshBackground(palette, isDark)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF0D47A1).copy(alpha = 0.07f)
            when (preset) {
                BgTexturePreset.SILK_MESH -> {
                    val step = 42.dp.toPx()
                    var x = 0f
                    while (x < size.width) {
                        drawLine(strokeColor, Offset(x, 0f), Offset(x - size.height * 0.35f, size.height), strokeWidth = 1.2f)
                        x += step
                    }
                }
                BgTexturePreset.SOFT_WAVES -> {
                    for (band in 0..7) {
                        val baseY = size.height * (band / 7f)
                        val path = Path().apply {
                            moveTo(0f, baseY)
                            var x = 0f
                            while (x <= size.width + 20f) {
                                val y = baseY + sin((x / size.width) * Math.PI * 2.5 + band * 0.9).toFloat() * 36.dp.toPx()
                                lineTo(x, y)
                                x += 24f
                            }
                        }
                        drawPath(path, color = strokeColor, style = Stroke(width = 2.4f))
                    }
                }
                BgTexturePreset.DOT_GRID -> {
                    val step = 28.dp.toPx()
                    var y = 14f
                    while (y < size.height) {
                        var x = 14f
                        while (x < size.width) {
                            drawCircle(strokeColor.copy(alpha = strokeColor.alpha * 1.6f), radius = 2.2f, center = Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                }
                BgTexturePreset.GLASS_LINES -> {
                    val step = 34.dp.toPx()
                    var y = 0f
                    while (y < size.height) {
                        drawLine(strokeColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        y += step
                    }
                    var x = 0f
                    while (x < size.width) {
                        drawLine(strokeColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        x += step
                    }
                }
                BgTexturePreset.AURORA_BLOOM -> {
                    for (i in 0..4) {
                        val cx = size.width * (0.2f + i * 0.16f)
                        val cy = size.height * (0.18f + cos(i * 1.3).toFloat() * 0.25f + 0.3f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(palette[3].copy(alpha = 0.22f), Color.Transparent),
                                center = Offset(cx, cy),
                                radius = 160.dp.toPx()
                            ),
                            radius = 160.dp.toPx(),
                            center = Offset(cx, cy)
                        )
                    }
                }
                BgTexturePreset.STAR_DUST -> {
                    for (i in 1..60) {
                        val px = ((i * 73 % 97) / 97f) * size.width
                        val py = ((i * 41 % 89) / 89f) * size.height
                        val r = if (i % 5 == 0) 4.5f else 2.1f
                        drawCircle(
                            color = if (isDark) GoldLight.copy(alpha = 0.22f) else palette[2].copy(alpha = 0.24f),
                            radius = r,
                            center = Offset(px, py)
                        )
                    }
                }
            }
        }
    }
}

/**
 * iOS-inspired frosted Glassmorphism Card with specular gradient rim highlight.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    tintOverride: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val settings = LocalGlassSettings.current
    val isDark = settings.themeMode != AppThemeMode.LIGHT
    val alpha = (settings.glassOpacityPercent / 100f).coerceIn(0.42f, 0.96f)
    val baseFill = tintOverride ?: if (isDark) {
        if (settings.themeMode == AppThemeMode.AMOLED) Color(0xFF101522).copy(alpha = alpha)
        else Color(0xFF16243F).copy(alpha = alpha)
    } else {
        Color.White.copy(alpha = alpha)
    }
    val borderBrush = Brush.linearGradient(
        colors = if (isDark) listOf(
            Color.White.copy(alpha = 0.28f),
            Color.White.copy(alpha = 0.08f),
            GoldLight.copy(alpha = 0.14f)
        ) else listOf(
            Color.White.copy(alpha = 0.92f),
            Color.White.copy(alpha = 0.42f),
            RoyalBlue.copy(alpha = 0.14f)
        )
    )
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier
            .shadow(
                elevation = if (isDark) 6.dp else 10.dp,
                shape = shape,
                ambientColor = if (isDark) Color.Black.copy(alpha = 0.4f) else RoyalBlue.copy(alpha = 0.14f),
                spotColor = if (isDark) Color.Black.copy(alpha = 0.4f) else RoyalBlue.copy(alpha = 0.14f)
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = baseFill,
        border = BorderStroke(1.1.dp, borderBrush)
    ) {
        Column(content = content)
    }
}

/**
 * Apple / iOS 3D glossy squircle icon badge with diagonal depth gradient,
 * top-left glass specular sheen, inner bevel highlight, and grounded drop shadow.
 */
@Composable
fun Icon3DBadge(
    icon: ImageVector,
    topColor: Color,
    bottomColor: Color,
    contentDescription: String? = null,
    size: Dp = 46.dp,
    iconSize: Dp = 23.dp,
    cornerRadius: Dp = 14.dp,
    iconTint: Color = Color.White,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = bottomColor.copy(alpha = 0.55f),
                spotColor = bottomColor.copy(alpha = 0.55f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(topColor, bottomColor),
                    start = Offset(0f, 0f),
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.65f), Color.Black.copy(alpha = 0.15f))
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        // 3D glossy upper glass highlight sheen
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.42f), Color.Transparent),
                    startY = 0f,
                    endY = this.size.height * 0.52f
                ),
                cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
            )
            // subtle bottom rim bounce light
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = this.size.width * 0.48f,
                center = Offset(this.size.width * 0.85f, this.size.height * 0.92f)
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Developer Identity Card with clickable Call action & instant Copy button.
 */
@Composable
fun DeveloperInfoCard(
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val phone = "+8801616776254"

    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon3DBadge(
                    icon = Icons.Filled.Verified,
                    topColor = Color(0xFF2196F3),
                    bottomColor = DeepNavy,
                    size = 46.dp,
                    iconTint = GoldLight
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HK IT LAB",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (s.isBn) "ডেভেলপার ও প্রযুক্তি প্রতিষ্ঠান" else "Organisation & Engineering",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .background(GoldAccent, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text("v2.0.1", style = MaterialTheme.typography.labelSmall, color = DeepNavy, fontWeight = FontWeight.Bold)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                Text(
                    text = if (s.isBn) "ডেভেলপার: Md.Kibriya" else "Developer: Md.Kibriya",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(intent) }
                    }
                    .testTag("developer_phone_call"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Call, contentDescription = "Call", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (s.isBn) "যোগাযোগ (কল করতে ট্যাপ করুন)" else "Contact (tap to call)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = phone,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(phone))
                            onCopied(if (s.isBn) "নম্বর কপি হয়েছে: $phone" else "Copied: $phone")
                        },
                        modifier = Modifier.testTag("developer_phone_copy")
                    ) {
                        Box(
                            modifier = Modifier.size(34.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy number", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
