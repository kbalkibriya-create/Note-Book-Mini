package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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

import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.example.R

val LocalGlassSettings = compositionLocalOf { UserSettings() }

enum class Icon3DAnimation { NONE, BREATHE, FLOAT, PULSE, SHIMMER, BOUNCE }

/**
 * Full-display edge-to-edge blurred ambient backdrop supporting:
 * - Animated theme-mode shifts (Light / Dark / AMOLED) blended with active Accent color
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
    val rawPalette = remember(settings.bgColorPreset, settings.themeMode, settings.accent) {
        bgColorsFor(settings.bgColorPreset, settings.accent, isDark, isAmoled)
    }

    // Smoothly animate backdrop colors when user toggles Theme Mode or Accent!
    val c0 by animateColorAsState(rawPalette[0], tween(360), label = "bg0")
    val c1 by animateColorAsState(rawPalette[1], tween(360), label = "bg1")
    val c2 by animateColorAsState(rawPalette[2], tween(360), label = "bg2")
    val c3 by animateColorAsState(rawPalette[3], tween(360), label = "bg3")
    val palette = listOf(c0, c1, c2, c3)

    val scrimTarget = when {
        settings.bgStyle == BgStyle.PHOTO && isAmoled -> Color.Black.copy(alpha = 0.62f)
        settings.bgStyle == BgStyle.PHOTO && isDark -> Color(0xFF040A18).copy(alpha = 0.48f)
        settings.bgStyle == BgStyle.PHOTO -> Color.White.copy(alpha = 0.28f)
        isAmoled -> Color.Black.copy(alpha = 0.68f)
        isDark -> Color(0xFF050D1E).copy(alpha = 0.34f)
        else -> Color.White.copy(alpha = 0.14f)
    }
    val scrim by animateColorAsState(scrimTarget, tween(320), label = "scrim")

    Box(modifier = modifier.fillMaxSize()) {
        // Layer 1: Background Visual (GPU-accelerated blur layer behind crisp UI)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { clip = true }
                .then(if (blurDp > 0.dp && settings.bgStyle != BgStyle.TEXTURE) Modifier.blur(blurDp * 0.55f) else Modifier)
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

        // Layer 2: Theme-reactive readability scrim
        Box(modifier = Modifier.fillMaxSize().background(scrim))

        // Layer 3: Foreground crisp app content
        content()
    }
}

private fun bgColorsFor(
    preset: BgColorPreset,
    accent: AppAccent,
    isDark: Boolean,
    isAmoled: Boolean
): List<Color> {
    val accentTint = when (accent) {
        AppAccent.ROYAL_BLUE -> if (isDark) Color(0xFF1D62C9) else Color(0xFF91C2FF)
        AppAccent.EMERALD_GOLD -> if (isDark) Color(0xFF0E7C66) else Color(0xFF88E5CC)
        AppAccent.SAPPHIRE_AMBER -> if (isDark) Color(0xFF1E3A8A) else Color(0xFFA5B4FC)
        AppAccent.CRIMSON_GOLD -> if (isDark) Color(0xFF9F1239) else Color(0xFFFDA4AF)
        AppAccent.VIOLET_GLASS -> if (isDark) Color(0xFF6D28D9) else Color(0xFFC4B5FD)
    }

    if (isAmoled) {
        return listOf(Color(0xFF000000), Color(0xFF050A14), accentTint.copy(alpha = 0.45f), Color(0xFF332605))
    }
    return when (preset) {
        BgColorPreset.ROYAL_OCEAN -> if (isDark)
            listOf(Color(0xFF061126), Color(0xFF0B224D), accentTint, Color(0xFFC99700))
        else
            listOf(Color(0xFFEAF3FF), Color(0xFFD2E4FF), accentTint, Color(0xFFFFEAB0))

        BgColorPreset.AURORA_GOLD -> if (isDark)
            listOf(Color(0xFF071326), Color(0xFF142D52), Color(0xFF8C6200), accentTint)
        else
            listOf(Color(0xFFFFF8E6), Color(0xFFFFE9AE), Color(0xFFCDE2FF), Color(0xFFB5F0DF))

        BgColorPreset.PEARL_FROST -> if (isDark)
            listOf(Color(0xFF0D131F), Color(0xFF1A2332), accentTint.copy(alpha = 0.65f), Color(0xFF3D475B))
        else
            listOf(Color(0xFFF8FAFF), Color(0xFFE6EDF8), Color(0xFFDCE7F7), Color(0xFFF0E4FF))

        BgColorPreset.SUNSET_CORAL -> if (isDark)
            listOf(Color(0xFF170D29), Color(0xFF471B3B), Color(0xFF9A3548), Color(0xFFCE7820))
        else
            listOf(Color(0xFFFFF1EB), Color(0xFFFFD5C8), Color(0xFFE8C8F5), Color(0xFFFFE6B0))

        BgColorPreset.EMERALD_MIST -> if (isDark)
            listOf(Color(0xFF041714), Color(0xFF08342D), Color(0xFF126356), Color(0xFFC99B00))
        else
            listOf(Color(0xFFE6FBF5), Color(0xFFC3F0E3), Color(0xFFCFE6FF), Color(0xFFFFF2C2))

        BgColorPreset.MIDNIGHT_SAPPHIRE -> if (isDark)
            listOf(Color(0xFF040917), Color(0xFF0D1D42), Color(0xFF283B92), Color(0xFF6B2FA0))
        else
            listOf(Color(0xFFE4ECFF), Color(0xFFC9D8FF), Color(0xFFDFCCFF), Color(0xFFBDE3FF))
    }
}

@Composable
private fun AmbientMeshBackground(palette: List<Color>, isDark: Boolean) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(colors = listOf(palette[0], palette[1], palette[0]))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette[2].copy(alpha = if (isDark) 0.56f else 0.72f), Color.Transparent),
                center = Offset(size.width * 0.14f, size.height * 0.14f),
                radius = size.width * 0.78f
            ),
            radius = size.width * 0.78f,
            center = Offset(size.width * 0.14f, size.height * 0.14f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette[3].copy(alpha = if (isDark) 0.44f else 0.64f), Color.Transparent),
                center = Offset(size.width * 0.90f, size.height * 0.32f),
                radius = size.width * 0.68f
            ),
            radius = size.width * 0.68f,
            center = Offset(size.width * 0.90f, size.height * 0.32f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette[2].copy(alpha = if (isDark) 0.38f else 0.50f), Color.Transparent),
                center = Offset(size.width * 0.24f, size.height * 0.84f),
                radius = size.width * 0.72f
            ),
            radius = size.width * 0.72f,
            center = Offset(size.width * 0.24f, size.height * 0.84f)
        )
    }
}

@Composable
private fun TextureBackground(preset: BgTexturePreset, palette: List<Color>, isDark: Boolean) {
    Box(Modifier.fillMaxSize()) {
        AmbientMeshBackground(palette, isDark)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color(0xFF0D47A1).copy(alpha = 0.08f)
            when (preset) {
                BgTexturePreset.SILK_MESH -> {
                    val step = 40.dp.toPx()
                    var x = -size.height * 0.2f
                    while (x < size.width + size.height * 0.3f) {
                        drawLine(strokeColor, Offset(x, 0f), Offset(x - size.height * 0.32f, size.height), strokeWidth = 1.2f)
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
                                val y = baseY + sin((x / size.width) * Math.PI * 2.5 + band * 0.9).toFloat() * 34.dp.toPx()
                                lineTo(x, y)
                                x += 28f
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
                            drawCircle(strokeColor.copy(alpha = strokeColor.alpha * 1.8f), radius = 2.3f, center = Offset(x, y))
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
                                listOf(palette[3].copy(alpha = 0.24f), Color.Transparent),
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
                            color = if (isDark) GoldLight.copy(alpha = 0.26f) else palette[2].copy(alpha = 0.28f),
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
 * iOS-inspired frosted Glassmorphism Card with specular gradient rim highlight
 * and tactile spring press scale animation when clickable.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    tintOverride: Color? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val settings = LocalGlassSettings.current
    val isDark = settings.themeMode != AppThemeMode.LIGHT
    val alpha = (settings.glassOpacityPercent / 100f).coerceIn(0.42f, 0.96f)
    val targetFill = tintOverride ?: if (isDark) {
        if (settings.themeMode == AppThemeMode.AMOLED) Color(0xFF0C101A).copy(alpha = alpha)
        else Color(0xFF152440).copy(alpha = alpha)
    } else {
        Color.White.copy(alpha = alpha)
    }
    val baseFill by animateColorAsState(targetFill, tween(280), label = "glassFill")

    val primaryTint = MaterialTheme.colorScheme.primary
    val borderBrush = Brush.linearGradient(
        colors = if (isDark) listOf(
            Color.White.copy(alpha = 0.34f),
            primaryTint.copy(alpha = 0.24f),
            GoldLight.copy(alpha = 0.20f)
        ) else listOf(
            Color.White.copy(alpha = 0.96f),
            Color.White.copy(alpha = 0.48f),
            primaryTint.copy(alpha = 0.22f)
        )
    )
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && (onClick != null || onLongClick != null)) 0.972f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "cardScale"
    )

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isDark) 6.dp else 10.dp,
                shape = shape,
                ambientColor = if (isDark) Color.Black.copy(alpha = 0.48f) else primaryTint.copy(alpha = 0.16f),
                spotColor = if (isDark) Color.Black.copy(alpha = 0.48f) else primaryTint.copy(alpha = 0.16f)
            )
            .then(
                when {
                    onLongClick != null -> Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        onClick = onClick ?: {},
                        onLongClick = onLongClick
                    )
                    onClick != null -> Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        onClick = onClick
                    )
                    else -> Modifier
                }
            ),
        shape = shape,
        color = baseFill,
        border = BorderStroke(1.1.dp, borderBrush)
    ) {
        Column(content = content)
    }
}

/**
 * Hyper-realistic layered 3D glossy squircle icon badge with:
 * - Physical bottom bevel depth ledge
 * - Multi-stop metallic-glass gradient
 * - Curved upper glass lens reflection
 * - Inner icon drop shadow for true floating 3D pop
 * - Optional GPU-accelerated live animation (BREATHE / FLOAT / PULSE)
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
    liveAnimation: Icon3DAnimation = Icon3DAnimation.NONE,
    animPhaseOffsetMs: Int = 0,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    val deepShadowColor = remember(bottomColor) { bottomColor.copy(alpha = 0.65f) }
    val darkBase = remember(bottomColor) {
        Color(
            red = (bottomColor.red * 0.62f).coerceIn(0f, 1f),
            green = (bottomColor.green * 0.62f).coerceIn(0f, 1f),
            blue = (bottomColor.blue * 0.62f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    val liveScale: Float
    val liveOffsetY: Float
    val liveTilt: Float
    val liveAlphaRing: Float
    val liveShimmerX: Float

    if (liveAnimation != Icon3DAnimation.NONE) {
        val infinite = rememberInfiniteTransition(label = "icon3d")
        val duration = when (liveAnimation) {
            Icon3DAnimation.FLOAT -> 2600
            Icon3DAnimation.PULSE -> 1800
            Icon3DAnimation.SHIMMER -> 2400
            Icon3DAnimation.BOUNCE -> 1650
            else -> 2300
        }
        val t by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(duration, easing = FastOutSlowInEasing),
                repeatMode = if (liveAnimation == Icon3DAnimation.SHIMMER) RepeatMode.Restart else RepeatMode.Reverse,
                initialStartOffset = StartOffset(animPhaseOffsetMs.coerceAtLeast(0))
            ),
            label = "t3d"
        )
        liveScale = when (liveAnimation) {
            Icon3DAnimation.BREATHE -> 0.96f + t * 0.08f
            Icon3DAnimation.PULSE -> 0.96f + t * 0.07f
            Icon3DAnimation.BOUNCE -> if (t > 0.65f) 1.04f else 0.96f + t * 0.04f
            else -> 1f
        }
        liveOffsetY = when (liveAnimation) {
            Icon3DAnimation.FLOAT -> -3.0f + t * 6.0f
            Icon3DAnimation.BOUNCE -> -kotlin.math.sin(t * Math.PI).toFloat() * 4.5f
            else -> 0f
        }
        liveTilt = if (liveAnimation == Icon3DAnimation.FLOAT) (-2.2f + t * 4.4f) else 0f
        liveAlphaRing = if (liveAnimation == Icon3DAnimation.PULSE) (0.38f - t * 0.28f) else 0f
        liveShimmerX = if (liveAnimation == Icon3DAnimation.SHIMMER) (-1.2f + t * 2.8f) else -2f
    } else {
        liveScale = 1f
        liveOffsetY = 0f
        liveTilt = 0f
        liveAlphaRing = 0f
        liveShimmerX = -2f
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = liveScale
                scaleY = liveScale
                translationY = liveOffsetY
                rotationZ = liveTilt
            },
        contentAlignment = Alignment.Center
    ) {
        if (liveAnimation == Icon3DAnimation.PULSE && liveAlphaRing > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1.0f + (0.35f - liveAlphaRing) * 0.9f
                        scaleX = s
                        scaleY = s
                        alpha = liveAlphaRing
                    }
                    .background(topColor, shape)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(
                    elevation = 10.dp,
                    shape = shape,
                    ambientColor = deepShadowColor,
                    spotColor = deepShadowColor
                )
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(topColor, bottomColor, darkBase)
                    )
                )
                .border(
                    width = 1.1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.78f),
                            Color.White.copy(alpha = 0.14f),
                            Color.Black.copy(alpha = 0.28f)
                        )
                    ),
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = cornerRadius.toPx()
                // Physical lower 3D keycap thickness bevel
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.22f),
                    topLeft = Offset(0f, this.size.height * 0.86f),
                    size = Size(this.size.width, this.size.height * 0.16f),
                    cornerRadius = CornerRadius(r, r)
                )
                // Glossy curved upper lens sheen
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.56f), Color.White.copy(alpha = 0.04f)),
                        startY = 0f,
                        endY = this.size.height * 0.50f
                    ),
                    topLeft = Offset(this.size.width * 0.08f, this.size.height * 0.06f),
                    size = Size(this.size.width * 0.84f, this.size.height * 0.44f),
                    cornerRadius = CornerRadius(r * 0.8f, r * 0.8f)
                )
                // Specular top-left glint dot
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(this.size.width * 0.22f, this.size.height * 0.18f),
                        radius = this.size.width * 0.28f
                    ),
                    radius = this.size.width * 0.28f,
                    center = Offset(this.size.width * 0.22f, this.size.height * 0.18f)
                )
                // Warm bottom-right bounce light
                drawCircle(
                    color = Color.White.copy(alpha = 0.18f),
                    radius = this.size.width * 0.36f,
                    center = Offset(this.size.width * 0.85f, this.size.height * 0.88f)
                )
                // Optional sweeping diagonal metallic light sheen
                if (liveShimmerX > -1.5f) {
                    val sx = liveShimmerX * this.size.width
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
                            start = Offset(sx - this.size.width * 0.35f, 0f),
                            end = Offset(sx + this.size.width * 0.25f, this.size.height)
                        )
                    )
                }
            }
            // Subtle extruded shadow behind icon vector
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.Black.copy(alpha = 0.28f),
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer { translationY = 1.8f }
            )
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }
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
                    topColor = Color(0xFF38BDF8),
                    bottomColor = DeepNavy,
                    size = 48.dp,
                    iconTint = GoldLight,
                    liveAnimation = Icon3DAnimation.BREATHE
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HK IT LAB",
                        fontFamily = PlusJakartaFamily,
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
                    Text("v2.0.1", fontFamily = PlusJakartaFamily, style = MaterialTheme.typography.labelSmall, color = DeepNavy, fontWeight = FontWeight.Bold)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f))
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
                            fontFamily = PlusJakartaFamily,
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

/**
 * Official NoteBook Mini Logo with continuous diagonal metallic-gold shine sweep
 * and luminous rim aura visible across Light, Dark, and AMOLED themes.
 */
@Composable
fun ShiningAppLogo(
    size: Dp = 50.dp,
    cornerRadius: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    val isDark = LocalGlassSettings.current.themeMode != AppThemeMode.LIGHT
    val primary = MaterialTheme.colorScheme.primary
    val infinite = rememberInfiniteTransition(label = "logoShine")
    val sweep by infinite.animateFloat(
        initialValue = -1.4f,
        targetValue = 2.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "logoSweep"
    )
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logoGlow"
    )
    val shape = RoundedCornerShape(cornerRadius)
    val innerRadius = (cornerRadius - 4.dp).coerceAtLeast(6.dp)
    val innerShape = RoundedCornerShape(innerRadius)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        // Outer luminous shine halo (adapts to Light, Dark & AMOLED)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = glowAlpha }
                .shadow(
                    elevation = if (isDark) 14.dp else 10.dp,
                    shape = shape,
                    ambientColor = GoldLight,
                    spotColor = if (isDark) GoldLight else primary
                )
                .background(
                    Brush.linearGradient(
                        listOf(
                            GoldLight.copy(alpha = if (isDark) 0.45f else 0.38f),
                            primary.copy(alpha = if (isDark) 0.32f else 0.25f),
                            GoldAccent.copy(alpha = if (isDark) 0.42f else 0.34f)
                        )
                    ),
                    shape
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(
                    if (isDark) Color(0xFF10203C).copy(alpha = 0.90f)
                    else Color.White.copy(alpha = 0.92f)
                )
                .border(
                    width = 1.6.dp,
                    brush = Brush.linearGradient(
                        listOf(GoldLight, GoldAccent, Color.White.copy(alpha = 0.9f), primary.copy(alpha = 0.7f))
                    ),
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.logo_notebook_mini),
                contentDescription = "NoteBook Mini Logo",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .clip(innerShape)
            )
            // Sweeping glossy light beam across logo on EVERY theme
            Canvas(modifier = Modifier.fillMaxSize()) {
                val x = sweep * this.size.width
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (isDark) 0.48f else 0.62f),
                            GoldLight.copy(alpha = if (isDark) 0.32f else 0.24f),
                            Color.Transparent
                        ),
                        start = Offset(x - this.size.width * 0.45f, 0f),
                        end = Offset(x + this.size.width * 0.20f, this.size.height)
                    )
                )
            }
        }
    }
}

/**
 * bKash-inspired tactile "Tap for Balance" animated sliding pill button.
 * Tap to slide the glowing currency coin across, reveal the live balance,
 * and auto-hide gracefully after [autoHideMs] (or tap again to hide immediately).
 */
@Composable
fun BkashBalancePill(
    isRevealed: Boolean,
    amountText: String,
    currencySymbol: String,
    tapLabel: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = GoldLight,
    pillBackground: Color = Color.White.copy(alpha = 0.94f),
    textColor: Color = DeepNavy,
    autoHideMs: Long = 6000L
) {
    LaunchedEffect(isRevealed) {
        if (isRevealed && autoHideMs > 0L) {
            kotlinx.coroutines.delay(autoHideMs)
            onToggle()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(50))
            .background(pillBackground)
            .border(
                width = 1.4.dp,
                brush = Brush.horizontalGradient(listOf(accentColor, Color.White, accentColor.copy(alpha = 0.7f))),
                shape = RoundedCornerShape(50)
            )
            .clickable { onToggle() }
            .padding(horizontal = 6.dp, vertical = 5.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val knobSize = 36.dp
        val travel = (maxWidth - knobSize - 2.dp).coerceAtLeast(0.dp)
        val knobOffset by animateDpAsState(
            targetValue = if (isRevealed) travel else 0.dp,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "bkashKnob"
        )
        val labelAlpha by animateFloatAsState(
            targetValue = 1f,
            animationSpec = tween(220),
            label = "bkashLabel"
        )

        // Text slot sits centered opposite the animated sliding coin knob
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (isRevealed) 10.dp else 42.dp,
                    end = if (isRevealed) 42.dp else 10.dp
                )
                .graphicsLayer { alpha = labelAlpha },
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.animation.AnimatedContent(
                targetState = isRevealed,
                label = "bkashContent"
            ) { revealed ->
                if (revealed) {
                    Text(
                        text = amountText,
                        fontFamily = DisplayNumberFamily,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = textColor,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = tapLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = textColor,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Animated 3D Currency Coin Knob
        Box(
            modifier = Modifier
                .offset(x = knobOffset)
                .size(knobSize)
                .shadow(5.dp, CircleShape, ambientColor = GoldDeep, spotColor = GoldDeep)
                .background(
                    Brush.linearGradient(
                        if (isRevealed) listOf(Color(0xFF34D399), Color(0xFF059669))
                        else listOf(GoldLight, GoldDeep)
                    ),
                    CircleShape
                )
                .border(1.2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = currencySymbol.take(2),
                fontFamily = PlusJakartaFamily,
                fontWeight = FontWeight.Black,
                color = if (isRevealed) Color.White else DeepNavy,
                style = MaterialTheme.typography.titleSmall
            )
        }
    }
}

