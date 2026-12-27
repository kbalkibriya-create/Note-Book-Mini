package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldLight
import com.example.ui.theme.PlusJakartaFamily
import com.example.ui.theme.RoyalBlue
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val s = LocalStrings.current
    var startAnim by remember { mutableStateOf(false) }

    val logoScale by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0.55f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "logoScale"
    )
    val logoRotationY by animateFloatAsState(
        targetValue = if (startAnim) 0f else -28f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "logoRotY"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 650, delayMillis = 260),
        label = "textAlpha"
    )
    val progress by animateFloatAsState(
        targetValue = if (startAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 1550, easing = LinearEasing),
        label = "splashProg"
    )

    val pulseInf = rememberInfiniteTransition(label = "pulse")
    val glowAlpha by pulseInf.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
        label = "glow"
    )

    LaunchedEffect(Unit) {
        startAnim = true
        delay(1750)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0B3F9E), RoyalBlue, DeepNavy)
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        // Ambient iOS glass shimmer orbs
        Box(
            modifier = Modifier
                .size(290.dp)
                .alpha(glowAlpha * 0.42f)
                .background(
                    Brush.radialGradient(
                        colors = listOf(GoldAccent.copy(alpha = 0.48f), Color.Transparent)
                    ),
                    CircleShape
                )
        )
        Box(
            modifier = Modifier
                .offset(x = (-120).dp, y = (-220).dp)
                .size(220.dp)
                .alpha(0.32f)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF60A5FA), Color.Transparent)
                    ),
                    CircleShape
                )
        )

        // Centered frosted glass emblem frame
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(196.dp)
                    .graphicsLayer {
                        scaleX = logoScale
                        scaleY = logoScale
                        rotationY = logoRotationY
                        cameraDistance = 12f * density
                    }
                    .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(46.dp))
                    .border(
                        width = 1.4.dp,
                        brush = Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.65f), GoldLight.copy(alpha = 0.4f), Color.White.copy(alpha = 0.12f))
                        ),
                        shape = RoundedCornerShape(46.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(162.dp)
                        .shadow(16.dp, RoundedCornerShape(36.dp), ambientColor = GoldAccent, spotColor = GoldAccent)
                        .clip(RoundedCornerShape(36.dp))
                        .border(2.dp, GoldAccent, RoundedCornerShape(36.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.logo_notebook_mini),
                        contentDescription = "NoteBook Mini Logo",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(Modifier.height(26.dp))

            Text(
                text = "NoteBook Mini",
                fontFamily = PlusJakartaFamily,
                fontSize = 32.sp,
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
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .alpha(textAlpha)
                    .background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                    .border(1.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "${s.offlineBadge} • v2.0.1",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.95f),
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(44.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .width(188.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50)),
                color = GoldAccent,
                trackColor = Color.White.copy(alpha = 0.2f)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp, start = 24.dp, end = 24.dp)
                .alpha(textAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = s.taglineBottom,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center
            )
            Text(
                text = "HK IT LAB • v2.0.1",
                fontFamily = PlusJakartaFamily,
                style = MaterialTheme.typography.labelSmall,
                color = GoldLight.copy(alpha = 0.82f),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
