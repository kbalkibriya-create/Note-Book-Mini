package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.prefs.usesBiometric
import com.example.data.prefs.usesFace
import com.example.ui.components.AnimatedBiometricScanner
import com.example.ui.components.LocalGlassSettings
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldLight
import com.example.ui.theme.PlusJakartaFamily
import com.example.ui.theme.RoyalBlue
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val s = LocalStrings.current
    val settings = LocalGlassSettings.current
    var startAnim by remember { mutableStateOf(false) }

    val logoScale by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0.42f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "logoScale"
    )
    val logoRotY by animateFloatAsState(
        targetValue = if (startAnim) 0f else -36f,
        animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
        label = "logoRotY"
    )
    val logoRotX by animateFloatAsState(
        targetValue = if (startAnim) 0f else 18f,
        animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
        label = "logoRotX"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 680, delayMillis = 280),
        label = "textAlpha"
    )
    val progress by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 2050, easing = FastOutSlowInEasing),
        label = "splashProg"
    )

    // Continuous GPU-accelerated art-style motion
    val infinite = rememberInfiniteTransition(label = "splashArt")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7200, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit"
    )
    val shimmerShift by infinite.animateFloat(
        initialValue = -1.2f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(tween(1950, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "shimmer"
    )
    val floatY by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "floatY"
    )
    val bioPulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bioPulse"
    )

    LaunchedEffect(Unit) {
        startAnim = true
        delay(2250)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A327D), RoyalBlue, DeepNavy)
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        // Art-style ambient rotating constellation rings & luminous particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height * 0.42f

            // Ambient radial aura
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(GoldAccent.copy(alpha = 0.24f), Color(0xFF38BDF8).copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = 220.dp.toPx()
                ),
                radius = 220.dp.toPx(),
                center = Offset(cx, cy)
            )

            // Outer orbiting art arcs
            val outerR = 132.dp.toPx()
            drawArc(
                brush = Brush.sweepGradient(listOf(Color.Transparent, GoldLight.copy(alpha = 0.85f), Color.Transparent)),
                startAngle = orbitAngle,
                sweepAngle = 115f,
                useCenter = false,
                topLeft = Offset(cx - outerR, cy - outerR),
                size = Size(outerR * 2, outerR * 2),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(Color.Transparent, Color(0xFF60A5FA).copy(alpha = 0.72f), Color.Transparent)),
                startAngle = -orbitAngle * 0.8f + 180f,
                sweepAngle = 95f,
                useCenter = false,
                topLeft = Offset(cx - outerR * 1.12f, cy - outerR * 1.12f),
                size = Size(outerR * 2.24f, outerR * 2.24f),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Orbiting starlight sparkles
            for (i in 0..7) {
                val rad = Math.toRadians((orbitAngle + i * 45.0))
                val dist = outerR * (if (i % 2 == 0) 1.0f else 1.14f)
                val px = cx + (cos(rad) * dist).toFloat()
                val py = cy + (sin(rad) * dist).toFloat()
                drawCircle(
                    color = if (i % 2 == 0) GoldLight.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.6f),
                    radius = if (i % 2 == 0) 4.dp.toPx() else 2.2.dp.toPx(),
                    center = Offset(px, py)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Art-Style 3D Levitating Logo Glass Frame with diagonal glossy sweep
            Box(
                modifier = Modifier
                    .size(204.dp)
                    .graphicsLayer {
                        scaleX = logoScale
                        scaleY = logoScale
                        rotationY = logoRotY
                        rotationX = logoRotX
                        translationY = floatY
                        cameraDistance = 14f * density
                    }
                    .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(48.dp))
                    .border(
                        width = 1.6.dp,
                        brush = Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.78f), GoldLight.copy(alpha = 0.62f), Color(0xFF60A5FA).copy(alpha = 0.35f))
                        ),
                        shape = RoundedCornerShape(48.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(166.dp)
                        .shadow(20.dp, RoundedCornerShape(38.dp), ambientColor = GoldAccent, spotColor = GoldAccent)
                        .clip(RoundedCornerShape(38.dp))
                        .border(2.2.dp, GoldAccent, RoundedCornerShape(38.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.logo_notebook_mini),
                        contentDescription = "NoteBook Mini Logo",
                        modifier = Modifier.fillMaxSize()
                    )
                    // Sweeping diagonal glass shine across logo art
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.36f),
                                        Color.Transparent
                                    ),
                                    start = Offset(shimmerShift * 360f - 100f, 0f),
                                    end = Offset(shimmerShift * 360f + 120f, 420f)
                                )
                            )
                    )
                }
            }

            Spacer(Modifier.height(26.dp))

            Text(
                text = "NoteBook Mini",
                fontFamily = PlusJakartaFamily,
                fontSize = 33.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                modifier = Modifier.alpha(textAlpha)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = s.tagline,
                style = MaterialTheme.typography.titleMedium,
                color = GoldLight,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(textAlpha)
            )
            Spacer(Modifier.height(14.dp))

            // Animated Biometric / Security Pulse Emblem on Splash
            Row(
                modifier = Modifier
                    .alpha(textAlpha)
                    .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                    .border(1.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer {
                            scaleX = bioPulse
                            scaleY = bioPulse
                        }
                        .background(GoldAccent.copy(alpha = 0.25f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (settings.lockMode.usesBiometric()) Icons.Filled.Fingerprint else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = GoldLight,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = "${s.offlineBadge} • v2.0.1",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.96f),
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (settings.lockMode.usesBiometric()) {
                Spacer(Modifier.height(18.dp))
                Box(modifier = Modifier.alpha(textAlpha)) {
                    AnimatedBiometricScanner(
                        isFaceMode = settings.lockMode.usesFace(),
                        size = 44.dp,
                        onClick = {}
                    )
                }
            }

            Spacer(Modifier.height(34.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .width(196.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50)),
                color = GoldAccent,
                trackColor = Color.White.copy(alpha = 0.22f)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp, start = 24.dp, end = 24.dp)
                .alpha(textAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = s.taglineBottom,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.80f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "HK IT LAB • Glass Edition v2.0.1",
                fontFamily = PlusJakartaFamily,
                style = MaterialTheme.typography.labelSmall,
                color = GoldLight.copy(alpha = 0.85f),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
