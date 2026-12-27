package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.core.SecurityManager
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.RoyalBlue

@Composable
fun LockScreen(
    biometricEnabled: Boolean,
    onVerifyPin: (String) -> Boolean,
    onBiometricSuccess: () -> Unit
) {
    val s = LocalStrings.current
    val context = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    val triggerBio = {
        val activity = context as? FragmentActivity
        if (activity != null && SecurityManager.isBiometricAvailable(activity)) {
            SecurityManager.showBiometricPrompt(
                activity = activity,
                title = "NoteBook Mini",
                subtitle = s.unlockTitle,
                negativeText = s.enterPin,
                onSuccess = onBiometricSuccess,
                onError = {}
            )
        }
    }

    LaunchedEffect(Unit) {
        if (biometricEnabled) triggerBio()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RoyalBlue, DeepNavy)))
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(R.drawable.logo_notebook_mini),
                contentDescription = "NoteBook Mini Logo",
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(22.dp))
            )
            Spacer(Modifier.height(16.dp))
            Text(s.unlockTitle, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                if (error) s.wrongPin else s.enterPin,
                color = if (error) Color(0xFFFF8A80) else Color.White.copy(alpha = 0.78f),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(4) { idx ->
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (idx < pin.length) GoldAccent else Color.White.copy(alpha = 0.28f))
                    )
                }
            }
            Spacer(Modifier.height(34.dp))

            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("BIO", "0", "DEL")
            )
            keys.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    row.forEach { k ->
                        Box(
                            modifier = Modifier
                                .size(70.dp)
                                .clip(CircleShape)
                                .background(
                                    if (k == "BIO" || k == "DEL") Color.Transparent
                                    else Color.White.copy(alpha = 0.14f)
                                )
                                .testTag("pin_key_$k")
                                .clickable {
                                    when (k) {
                                        "DEL" -> {
                                            if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                            error = false
                                        }
                                        "BIO" -> if (biometricEnabled) triggerBio()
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
                            contentAlignment = Alignment.Center
                        ) {
                            when (k) {
                                "DEL" -> Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", tint = Color.White)
                                "BIO" -> if (biometricEnabled) Icon(Icons.Filled.Fingerprint, contentDescription = s.useBiometric, tint = GoldAccent, modifier = Modifier.size(34.dp))
                                else -> Text(k, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }
}
