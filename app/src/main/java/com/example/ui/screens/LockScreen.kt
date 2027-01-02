package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.core.BiometricAvailability
import com.example.core.SecurityManager
import com.example.data.prefs.*
import com.example.ui.components.AnimatedBiometricScanner
import com.example.ui.components.GlassCard
import com.example.ui.components.LocalGlassSettings
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.PlusJakartaFamily
import com.example.ui.theme.RoyalBlue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LockScreen(
    lockMode: LockMode,
    hasPinConfigured: Boolean,
    autoFallbackEnabled: Boolean,
    maxAttempts: Int,
    onVerifyPin: (String) -> Boolean,
    onBiometricSuccess: () -> Unit
) {
    val s = LocalStrings.current
    val settings = LocalGlassSettings.current
    val isDark = settings.themeMode != AppThemeMode.LIGHT
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val activity = context as? FragmentActivity

    val bioStatus = remember(activity) {
        if (activity != null) SecurityManager.biometricAvailability(activity) else BiometricAvailability.UNAVAILABLE
    }
    val bioAvailable = bioStatus == BiometricAvailability.READY
    val faceMode = lockMode.usesFace()
    val maxTries = maxAttempts.coerceIn(4, 5)

    // Determine whether user can fall back between PIN and Biometric/Face
    val canUseBio = bioAvailable && (lockMode.usesBiometric() || autoFallbackEnabled)
    val canUsePin = hasPinConfigured

    var activeMethodIsBio by remember(lockMode, bioAvailable, hasPinConfigured) {
        mutableStateOf(
            when {
                lockMode == LockMode.BIOMETRIC || lockMode == LockMode.FACE -> bioAvailable
                lockMode == LockMode.PIN_AND_BIOMETRIC || lockMode == LockMode.PIN_AND_FACE -> bioAvailable
                else -> false
            }
        )
    }

    var pin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var pinFailCount by remember { mutableIntStateOf(0) }
    var bioFailCount by remember { mutableIntStateOf(0) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var bioError by remember { mutableStateOf<String?>(null) }

    // Shake animation for wrong PIN
    val shakeX = remember { Animatable(0f) }

    val triggerShake: () -> Unit = {
        scope.launch {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val offsets = listOf(-18f, 18f, -14f, 14f, -8f, 8f, 0f)
            offsets.forEach { target ->
                shakeX.animateTo(target, tween(45))
            }
        }
    }

    val triggerBio: () -> Unit = {
        if (activity != null && bioAvailable) {
            bioError = null
            SecurityManager.showBiometricPrompt(
                activity = activity,
                title = "NoteBook Mini",
                subtitle = if (faceMode) {
                    if (s.isBn) "ফেস লক / বায়োমেট্রিক যাচাই করুন" else "Verify with Face Unlock / Biometric"
                } else {
                    if (s.isBn) "অ্যাপ আনলক করতে বায়োমেট্রিক ব্যবহার করুন" else "Verify with Biometric to unlock"
                },
                negativeText = if (canUsePin) s.enterPin else (if (s.isBn) "বাতিল" else "Cancel"),
                preferFaceWeakAuth = faceMode,
                onSuccess = onBiometricSuccess,
                onFailedAttempt = {
                    bioFailCount++
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (autoFallbackEnabled && canUsePin && bioFailCount >= maxTries) {
                        activeMethodIsBio = false
                        bioFailCount = 0
                        statusNotice = if (s.isBn)
                            "$maxTries বার বায়োমেট্রিক ব্যর্থ — PIN মোড চালু হলো"
                        else
                            "Biometric failed $maxTries times — switched to PIN"
                    } else {
                        bioError = if (s.isBn) "ম্যাচ করেনি ($bioFailCount/$maxTries)" else "Not recognized ($bioFailCount/$maxTries)"
                    }
                },
                onError = { _, errText ->
                    bioError = errText
                    if (autoFallbackEnabled && canUsePin) {
                        statusNotice = if (s.isBn) "PIN দিয়ে আনলক করুন" else "Use your PIN to unlock"
                        activeMethodIsBio = false
                    }
                }
            )
        }
    }

    // Auto-launch biometric prompt when entering Bio/Face panel
    LaunchedEffect(activeMethodIsBio) {
        if (activeMethodIsBio && bioAvailable) {
            delay(260)
            triggerBio()
        }
    }

    val modeLabel = when (lockMode) {
        LockMode.PIN -> if (s.isBn) "PIN লক" else "PIN Lock"
        LockMode.BIOMETRIC -> if (s.isBn) "বায়োমেট্রিক লক" else "Biometric Lock"
        LockMode.FACE -> if (s.isBn) "ফেস লক" else "Face Lock"
        LockMode.PIN_AND_BIOMETRIC -> if (s.isBn) "PIN + বায়োমেট্রিক" else "PIN + Biometric"
        LockMode.PIN_AND_FACE -> if (s.isBn) "PIN + ফেস লক" else "PIN + Face Lock"
        LockMode.OFF -> ""
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 440.dp)
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // App Emblem with glass ring
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .background(Color.White.copy(alpha = if (isDark) 0.14f else 0.72f), RoundedCornerShape(28.dp))
                    .border(
                        1.4.dp,
                        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.85f), GoldAccent.copy(alpha = 0.55f))),
                        RoundedCornerShape(28.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.logo_notebook_mini),
                    contentDescription = "NoteBook Mini Logo",
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = s.unlockTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (modeLabel.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(modeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (statusNotice != null) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFB923C).copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, Color(0xFFFB923C).copy(alpha = 0.65f))
                ) {
                    Text(
                        text = statusNotice!!,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) Color(0xFFFED7AA) else Color(0xFF9A3412),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            AnimatedContent(targetState = activeMethodIsBio || !canUsePin, label = "lockPanel") { showBioPanel ->
                if (showBioPanel) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 28.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AnimatedBiometricScanner(
                                isFaceMode = faceMode,
                                isError = bioError != null,
                                size = 88.dp,
                                onClick = { triggerBio() },
                                modifier = Modifier.testTag("biometric_unlock_button")
                            )
                            Text(
                                text = when {
                                    bioAvailable && faceMode -> if (s.isBn) "ফেস লক / বায়োমেট্রিক স্ক্যান করতে ট্যাপ করুন" else "Tap to scan Face Unlock / Biometric"
                                    bioAvailable -> if (s.isBn) "ফিঙ্গারপ্রিন্ট / বায়োমেট্রিক স্ক্যান করতে ট্যাপ করুন" else "Tap to scan Fingerprint / Biometric"
                                    else -> if (s.isBn) "এই ডিভাইসে বায়োমেট্রিক পাওয়া যায়নি" else "Biometric sensor unavailable on this device"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (bioFailCount > 0) {
                                Text(
                                    text = if (s.isBn) "চেষ্টা: $bioFailCount/$maxTries" else "Attempts: $bioFailCount/$maxTries",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (bioError != null) {
                                Text(bioError!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                            }
                            if (bioAvailable) {
                                Button(
                                    onClick = { triggerBio() },
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("biometric_retry_btn"),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Icon(Icons.Filled.Fingerprint, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (faceMode) (if (s.isBn) "ফেস আনলক শুরু করুন" else "Scan Face")
                                        else (if (s.isBn) "বায়োমেট্রিক আনলক" else "Unlock with Biometric"),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Text(
                                    text = when (bioStatus) {
                                        BiometricAvailability.NONE_ENROLLED ->
                                            if (s.isBn) "ডিভাইসে কোনো ফিঙ্গারপ্রিন্ট বা ফেস লক যোগ করা হয়নি।" else "No Fingerprint or Face Lock enrolled on this device."
                                        BiometricAvailability.NO_HARDWARE ->
                                            if (s.isBn) "এই ডিভাইসে বায়োমেট্রিক সেন্সর নেই।" else "No biometric hardware detected on this device."
                                        else ->
                                            if (s.isBn) "বায়োমেট্রিক এখন ব্যবহার করা যাচ্ছে না।" else "Biometric authentication is currently unavailable."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                                if (bioStatus == BiometricAvailability.NONE_ENROLLED) {
                                    OutlinedButton(
                                        onClick = { SecurityManager.openEnrollmentSettings(context) },
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Text(if (s.isBn) "ডিভাইস সিকিউরিটি সেটিংস খুলুন" else "Open Security Settings")
                                    }
                                }
                            }
                            if (canUsePin) {
                                TextButton(
                                    onClick = {
                                        activeMethodIsBio = false
                                        statusNotice = null
                                    },
                                    modifier = Modifier.testTag("switch_to_pin_btn")
                                ) {
                                    Icon(Icons.Filled.Pin, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (s.isBn) "PIN দিয়ে আনলক করুন" else "Use PIN Instead", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = when {
                                pinError -> if (s.isBn) "ভুল PIN ($pinFailCount/$maxTries)" else "Wrong PIN ($pinFailCount/$maxTries)"
                                else -> s.enterPin
                            },
                            color = if (pinError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (pinError) FontWeight.Bold else FontWeight.Normal
                        )
                        Spacer(Modifier.height(16.dp))

                        // Animated bouncing PIN dots with wrong-PIN horizontal shake
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            modifier = Modifier.graphicsLayer { translationX = shakeX.value }
                        ) {
                            repeat(4) { idx ->
                                val filled = idx < pin.length
                                val dotScale by animateFloatAsState(
                                    targetValue = if (filled) 1.3f else 1f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
                                    label = "dotScale$idx"
                                )
                                val dotColor by animateColorAsState(
                                    targetValue = when {
                                        pinError -> MaterialTheme.colorScheme.error
                                        filled -> MaterialTheme.colorScheme.primary
                                        else -> if (isDark) Color.White.copy(alpha = 0.28f) else RoyalBlue.copy(alpha = 0.22f)
                                    },
                                    label = "dotColor$idx"
                                )
                                Box(
                                    modifier = Modifier
                                        .size(17.dp)
                                        .graphicsLayer {
                                            scaleX = dotScale
                                            scaleY = dotScale
                                        }
                                        .clip(CircleShape)
                                        .background(dotColor)
                                        .border(1.dp, if (isDark) Color.White.copy(alpha = 0.35f) else Color.White, CircleShape)
                                )
                            }
                        }

                        Spacer(Modifier.height(26.dp))

                        val keys = listOf(
                            listOf("1", "2", "3"),
                            listOf("4", "5", "6"),
                            listOf("7", "8", "9"),
                            listOf("BIO", "0", "DEL")
                        )

                        keys.forEach { row ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(20.dp),
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                row.forEach { k ->
                                    AnimatedPinKey(
                                        key = k,
                                        isDark = isDark,
                                        showBio = canUseBio,
                                        isFaceMode = faceMode,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            when (k) {
                                                "DEL" -> {
                                                    if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                                    pinError = false
                                                }
                                                "BIO" -> if (canUseBio) {
                                                    activeMethodIsBio = true
                                                    statusNotice = null
                                                }
                                                else -> {
                                                    if (pin.length < 4) {
                                                        pin += k
                                                        pinError = false
                                                        if (pin.length == 4) {
                                                            if (onVerifyPin(pin)) {
                                                                pinFailCount = 0
                                                            } else {
                                                                pinFailCount++
                                                                pinError = true
                                                                pin = ""
                                                                triggerShake()
                                                                if (autoFallbackEnabled && canUseBio && pinFailCount >= maxTries) {
                                                                    pinFailCount = 0
                                                                    statusNotice = if (s.isBn)
                                                                        "$maxTries বার ভুল PIN — বায়োমেট্রিক/ফেস লক চালু হলো"
                                                                    else
                                                                        "$maxTries wrong PINs — switched to Biometric/Face"
                                                                    activeMethodIsBio = true
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedPinKey(
    key: String,
    isDark: Boolean,
    showBio: Boolean,
    isFaceMode: Boolean,
    onClick: () -> Unit
) {
    val isSpecial = key == "BIO" || key == "DEL"
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "keyScale"
    )

    Surface(
        modifier = Modifier
            .size(72.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isSpecial) 0.dp else if (isDark) 4.dp else 9.dp,
                shape = CircleShape,
                ambientColor = RoyalBlue.copy(alpha = 0.16f),
                spotColor = RoyalBlue.copy(alpha = 0.16f)
            )
            .clip(CircleShape)
            .testTag("pin_key_$key")
            .clickable(
                enabled = !(key == "BIO" && !showBio),
                interactionSource = interaction,
                indication = ripple(),
                onClick = onClick
            ),
        shape = CircleShape,
        color = when {
            isSpecial -> Color.Transparent
            pressed -> if (isDark) Color.White.copy(alpha = 0.28f) else RoyalBlue.copy(alpha = 0.16f)
            isDark -> Color.White.copy(alpha = 0.14f)
            else -> Color.White.copy(alpha = 0.82f)
        },
        border = if (isSpecial) null else BorderStroke(
            1.1.dp,
            if (isDark) Color.White.copy(alpha = 0.28f) else Color.White
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            when (key) {
                "DEL" -> Icon(
                    Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Backspace",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(26.dp)
                )
                "BIO" -> if (showBio) {
                    AnimatedBiometricScanner(
                        isFaceMode = isFaceMode,
                        size = 50.dp,
                        onClick = onClick
                    )
                }
                else -> Text(
                    key,
                    fontFamily = PlusJakartaFamily,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}
