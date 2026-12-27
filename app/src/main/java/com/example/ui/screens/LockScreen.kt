package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.core.SecurityManager
import com.example.data.prefs.AppThemeMode
import com.example.data.prefs.LockMode
import com.example.ui.components.GlassCard
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.LocalGlassSettings
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldLight
import com.example.ui.theme.PlusJakartaFamily
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueBright

@Composable
fun LockScreen(
    lockMode: LockMode,
    hasPinConfigured: Boolean,
    onVerifyPin: (String) -> Boolean,
    onBiometricSuccess: () -> Unit
) {
    val s = LocalStrings.current
    val settings = LocalGlassSettings.current
    val isDark = settings.themeMode != AppThemeMode.LIGHT
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val bioAvailable = remember(activity) { activity != null && SecurityManager.isBiometricAvailable(activity) }

    val showBio = (lockMode == LockMode.BIOMETRIC || lockMode == LockMode.PIN_AND_BIOMETRIC) && bioAvailable
    val showPinPad = (lockMode == LockMode.PIN || lockMode == LockMode.PIN_AND_BIOMETRIC) && hasPinConfigured

    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var bioError by remember { mutableStateOf<String?>(null) }

    val triggerBio = {
        if (activity != null && bioAvailable) {
            bioError = null
            SecurityManager.showBiometricPrompt(
                activity = activity,
                title = "NoteBook Mini",
                subtitle = if (s.isBn) "অ্যাপ আনলক করতে বায়োমেট্রিক ব্যবহার করুন" else "Verify with Biometric to unlock",
                negativeText = if (showPinPad) s.enterPin else (if (s.isBn) "বাতিল" else "Cancel"),
                onSuccess = onBiometricSuccess,
                onError = { bioError = it }
            )
        }
    }

    LaunchedEffect(lockMode) {
        if (showBio) triggerBio()
    }

    val modeLabel = when (lockMode) {
        LockMode.PIN -> if (s.isBn) "PIN লক সক্রিয়" else "PIN Lock Active"
        LockMode.BIOMETRIC -> if (s.isBn) "বায়োমেট্রিক লক সক্রিয়" else "Biometric Lock Active"
        LockMode.PIN_AND_BIOMETRIC -> if (s.isBn) "PIN + বায়োমেট্রিক লক" else "PIN + Biometric Lock"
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
                .padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // App Emblem with glass ring
            Box(
                modifier = Modifier
                    .size(98.dp)
                    .background(Color.White.copy(alpha = if (isDark) 0.14f else 0.72f), RoundedCornerShape(28.dp))
                    .border(
                        1.4.dp,
                        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.8f), GoldAccent.copy(alpha = 0.5f))),
                        RoundedCornerShape(28.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.logo_notebook_mini),
                    contentDescription = "NoteBook Mini Logo",
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
            }
            Spacer(Modifier.height(14.dp))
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
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(modeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            if (!showPinPad) {
                // Dedicated Biometric-only iOS Glass Unlock Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 28.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon3DBadge(
                            icon = Icons.Filled.Fingerprint,
                            topColor = RoyalBlueBright,
                            bottomColor = RoyalBlue,
                            contentDescription = s.useBiometric,
                            size = 76.dp,
                            iconSize = 42.dp,
                            cornerRadius = 24.dp,
                            iconTint = GoldLight,
                            modifier = Modifier
                                .clickable { triggerBio() }
                                .testTag("biometric_unlock_button")
                        )
                        Text(
                            text = if (bioAvailable) {
                                if (s.isBn) "আনলক করতে ফিঙ্গারপ্রিন্ট / বায়োমেট্রিক স্পর্শ করুন" else "Tap to unlock with Biometric"
                            } else {
                                if (s.isBn) "এই ডিভাইসে বায়োমেট্রিক পাওয়া যায়নি" else "Biometric sensor unavailable on this device"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                                Text(if (s.isBn) "বায়োমেট্রিক দিয়ে আনলক করুন" else "Unlock with Biometric", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            // Never trap user if device hardware lacks biometric and no PIN was configured
                            OutlinedButton(
                                onClick = onBiometricSuccess,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text(if (s.isBn) "চালিয়ে যান" else "Continue")
                            }
                        }
                    }
                }
            } else {
                // PIN or PIN + Biometric frosted iOS glass keypad
                Text(
                    text = if (error) s.wrongPin else (bioError ?: s.enterPin),
                    color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (error) FontWeight.SemiBold else FontWeight.Normal
                )
                Spacer(Modifier.height(18.dp))

                // 4 animated glass dots
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    repeat(4) { idx ->
                        val dotColor by animateColorAsState(
                            targetValue = when {
                                error -> MaterialTheme.colorScheme.error
                                idx < pin.length -> MaterialTheme.colorScheme.primary
                                else -> if (isDark) Color.White.copy(alpha = 0.25f) else RoyalBlue.copy(alpha = 0.22f)
                            },
                            label = "dot"
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .border(1.dp, if (isDark) Color.White.copy(alpha = 0.3f) else Color.White, CircleShape)
                        )
                    }
                }

                Spacer(Modifier.height(28.dp))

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
                            val isSpecial = k == "BIO" || k == "DEL"
                            Surface(
                                modifier = Modifier
                                    .size(72.dp)
                                    .shadow(
                                        elevation = if (isSpecial) 0.dp else if (isDark) 4.dp else 8.dp,
                                        shape = CircleShape,
                                        ambientColor = RoyalBlue.copy(alpha = 0.14f),
                                        spotColor = RoyalBlue.copy(alpha = 0.14f)
                                    )
                                    .clip(CircleShape)
                                    .testTag("pin_key_$k")
                                    .clickable(enabled = !(k == "BIO" && !showBio)) {
                                        when (k) {
                                            "DEL" -> {
                                                if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                                error = false
                                            }
                                            "BIO" -> if (showBio) triggerBio()
                                            else -> {
                                                if (pin.length < 4) {
                                                    pin += k
                                                    error = false
                                                    if (pin.length == 4) {
                                                        if (!onVerifyPin(pin)) {
                                                            error = true
                                                            pin = ""
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                shape = CircleShape,
                                color = when {
                                    isSpecial -> Color.Transparent
                                    isDark -> Color.White.copy(alpha = 0.14f)
                                    else -> Color.White.copy(alpha = 0.78f)
                                },
                                border = if (isSpecial) null else BorderStroke(
                                    1.1.dp,
                                    if (isDark) Color.White.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.95f)
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when (k) {
                                        "DEL" -> Icon(
                                            Icons.AutoMirrored.Filled.Backspace,
                                            contentDescription = "Backspace",
                                            tint = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        "BIO" -> if (showBio) {
                                            Icon3DBadge(
                                                icon = Icons.Filled.Fingerprint,
                                                topColor = GoldLight,
                                                bottomColor = GoldAccent,
                                                contentDescription = s.useBiometric,
                                                size = 54.dp,
                                                iconSize = 28.dp,
                                                cornerRadius = 27.dp,
                                                iconTint = RoyalBlue
                                            )
                                        }
                                        else -> Text(
                                            k,
                                            fontFamily = PlusJakartaFamily,
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground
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
}
