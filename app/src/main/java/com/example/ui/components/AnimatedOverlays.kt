package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.prefs.AppThemeMode
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldLight
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueBright
import com.example.ui.vm.ToastBanner
import com.example.ui.vm.ToastType
import kotlinx.coroutines.delay

/**
 * Floating iOS Dynamic Island–style animated glass toast popup for
 * Save, Edit, Delete, Unsave, Warning, and Info events.
 */
@Composable
fun AnimatedToastOverlay(
    banner: ToastBanner?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = LocalGlassSettings.current
    val isDark = settings.themeMode != AppThemeMode.LIGHT
    var visible by remember { mutableStateOf(false) }
    var activeBanner by remember { mutableStateOf<ToastBanner?>(null) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(banner?.id) {
        if (banner != null) {
            activeBanner = banner
            visible = true
            progress.snapTo(1f)
            progress.animateTo(0f, animationSpec = tween(durationMillis = 2700, easing = LinearEasing))
            visible = false
            delay(280)
            onDismiss()
        } else {
            visible = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = visible && activeBanner != null,
            enter = slideInVertically(
                initialOffsetY = { -it - 40 },
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(tween(180)) + scaleIn(initialScale = 0.88f),
            exit = slideOutVertically(
                targetOffsetY = { -it - 40 },
                animationSpec = tween(220)
            ) + fadeOut(tween(180)) + scaleOut(targetScale = 0.90f)
        ) {
            activeBanner?.let { tb ->
                val (icon, topC, botC, labelBn, labelEn) = toastMeta(tb.type)
                val isBn = LocalStrings.current.isBn
                val bg = if (isDark) Color(0xFF0E1B33).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.94f)

                Surface(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .shadow(
                            elevation = 16.dp,
                            shape = RoundedCornerShape(26.dp),
                            ambientColor = botC.copy(alpha = 0.45f),
                            spotColor = botC.copy(alpha = 0.45f)
                        )
                        .clip(RoundedCornerShape(26.dp))
                        .clickable {
                            visible = false
                            onDismiss()
                        }
                        .testTag("animated_toast_popup"),
                    shape = RoundedCornerShape(26.dp),
                    color = bg,
                    border = BorderStroke(
                        1.2.dp,
                        Brush.linearGradient(listOf(topC.copy(alpha = 0.7f), Color.White.copy(alpha = 0.45f), botC.copy(alpha = 0.55f)))
                    )
                ) {
                    Column {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon3DBadge(
                                icon = icon,
                                topColor = topC,
                                bottomColor = botC,
                                size = 36.dp,
                                iconSize = 19.dp,
                                cornerRadius = 12.dp,
                                liveAnimation = Icon3DAnimation.PULSE
                            )
                            Column(modifier = Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = if (isBn) labelBn else labelEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = botC,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = tb.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(botC.copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(progress.value)
                                    .background(Brush.horizontalGradient(listOf(topC, botC)))
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class ToastMeta(
    val icon: ImageVector,
    val topColor: Color,
    val bottomColor: Color,
    val labelBn: String,
    val labelEn: String
)

private fun toastMeta(type: ToastType): ToastMeta = when (type) {
    ToastType.SAVED -> ToastMeta(Icons.Filled.CheckCircle, Color(0xFF34D399), Color(0xFF047857), "সংরক্ষিত", "SAVED")
    ToastType.EDITED -> ToastMeta(Icons.Filled.Edit, Color(0xFF60A5FA), Color(0xFF1D4ED8), "সম্পাদিত", "UPDATED")
    ToastType.DELETED -> ToastMeta(Icons.Filled.Delete, Color(0xFFFB7185), Color(0xFFBE123C), "মুছে ফেলা হয়েছে", "DELETED")
    ToastType.UNSAVED -> ToastMeta(Icons.Filled.Undo, Color(0xFFFBBF24), Color(0xFFB45309), "অসংরক্ষিত", "UNSAVED")
    ToastType.WARNING -> ToastMeta(Icons.Filled.Warning, Color(0xFFFB923C), Color(0xFFC2410C), "সতর্কতা", "NOTICE")
    ToastType.INFO -> ToastMeta(Icons.Filled.AutoAwesome, Color(0xFF38BDF8), RoyalBlue, "তথ্য", "INFO")
}

/**
 * Live animated Biometric / Face ID Scanner widget with pulsing radar ring & scanning laser beam.
 */
@Composable
fun AnimatedBiometricScanner(
    isFaceMode: Boolean,
    isError: Boolean = false,
    size: Dp = 84.dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "bioScan")
    val scanY by infinite.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.84f,
        animationSpec = infiniteRepeatable(tween(1550, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scanY"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearOutSlowInEasing), RepeatMode.Restart),
        label = "pulse"
    )

    val mainColor = when {
        isError -> Color(0xFFEF4444)
        isFaceMode -> Color(0xFF38BDF8)
        else -> GoldAccent
    }
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .size(size * 1.24f)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        // Expanding radar wave
        Box(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    val s = 1f + pulse * 0.42f
                    scaleX = s
                    scaleY = s
                    alpha = (1f - pulse) * 0.45f
                }
                .border(2.dp, mainColor, shape)
        )

        // Glass scanner body
        Box(
            modifier = Modifier
                .size(size)
                .shadow(14.dp, shape, ambientColor = mainColor, spotColor = mainColor)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(RoyalBlueBright.copy(alpha = 0.92f), RoyalBlue.copy(alpha = 0.96f))
                    )
                )
                .border(1.4.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.72f), mainColor.copy(alpha = 0.6f))), shape),
            contentAlignment = Alignment.Center
        ) {
            if (isFaceMode) {
                Canvas(modifier = Modifier.fillMaxSize().padding(18.dp)) {
                    val w = this.size.width
                    val h = this.size.height
                    val corner = w * 0.24f
                    val st = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                    // Four corner brackets
                    val tl = Path().apply { moveTo(0f, corner); lineTo(0f, 0f); lineTo(corner, 0f) }
                    val tr = Path().apply { moveTo(w - corner, 0f); lineTo(w, 0f); lineTo(w, corner) }
                    val bl = Path().apply { moveTo(0f, h - corner); lineTo(0f, h); lineTo(corner, h) }
                    val br = Path().apply { moveTo(w - corner, h); lineTo(w, h); lineTo(w, h - corner) }
                    drawPath(tl, Color.White, style = st)
                    drawPath(tr, Color.White, style = st)
                    drawPath(bl, Color.White, style = st)
                    drawPath(br, Color.White, style = st)
                    // Eyes
                    drawLine(Color.White, Offset(w * 0.32f, h * 0.34f), Offset(w * 0.32f, h * 0.44f), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(w * 0.68f, h * 0.34f), Offset(w * 0.68f, h * 0.44f), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                    // Smile arc
                    drawArc(
                        color = Color.White,
                        startAngle = 20f,
                        sweepAngle = 140f,
                        useCenter = false,
                        topLeft = Offset(w * 0.28f, h * 0.42f),
                        size = Size(w * 0.44f, h * 0.30f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.Filled.Fingerprint,
                    contentDescription = "Biometric scanner",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.56f)
                )
            }

            // Sweeping horizontal laser beam
            Canvas(modifier = Modifier.fillMaxSize()) {
                val y = this.size.height * scanY
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.Transparent, mainColor.copy(alpha = 0.35f), mainColor.copy(alpha = 0.9f), Color.Transparent),
                        startY = y - 16f,
                        endY = y + 6f
                    ),
                    topLeft = Offset(8.dp.toPx(), y - 16f),
                    size = Size(this.size.width - 16.dp.toPx(), 20f)
                )
                drawRoundRect(
                    color = mainColor,
                    topLeft = Offset(10.dp.toPx(), y - 1.5f),
                    size = Size(this.size.width - 20.dp.toPx(), 3f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
    }
}

/**
 * Premium iOS frosted glass Exit Confirmation Dialog (shown on double back-press).
 */
@Composable
fun GlassExitConfirmationDialog(
    onConfirmExit: () -> Unit,
    onDismiss: () -> Unit
) {
    val isBn = LocalStrings.current.isBn
    val isDark = LocalGlassSettings.current.themeMode != AppThemeMode.LIGHT
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = if (isDark) Color(0xFF101D36).copy(alpha = 0.95f) else Color.White.copy(alpha = 0.95f),
            border = BorderStroke(
                1.3.dp,
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.85f), GoldAccent.copy(alpha = 0.65f)))
            ),
            shadowElevation = 24.dp,
            modifier = Modifier.testTag("exit_confirm_dialog")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(R.drawable.logo_notebook_mini),
                        contentDescription = "NoteBook Mini",
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .border(2.dp, GoldAccent, RoundedCornerShape(20.dp))
                    )
                }
                Text(
                    text = if (isBn) "অ্যাপ থেকে বের হবেন?" else "Exit NoteBook Mini?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isBn) "আপনার সমস্ত হিসাব নিরাপদে লোকাল ডাটাবেজে সংরক্ষিত আছে।" else "All your records are safely saved in your device's offline database.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("exit_cancel_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (isBn) "না, থাকুন" else "Stay", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = onConfirmExit,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("exit_confirm_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFBE123C))
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isBn) "বের হন" else "Exit", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}
