package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.DateUtil
import com.example.data.db.ReminderEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.GoldLight
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import com.example.ui.vm.ToastType
import kotlinx.coroutines.launch

@Composable
fun RemindersScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            vm.setRemindersEnabled(true)
            vm.sendTestOfflineNotification()
        } else {
            vm.showToast(
                if (isBn) "রিমাইন্ডারের জন্য নোটিফিকেশন অনুমতি প্রয়োজন" else "Notification permission required",
                ToastType.WARNING
            )
        }
    }

    val ensureNotifPermission: (() -> Unit) -> Unit = { onGranted ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onGranted()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { NoteBookTopBar(title = s.remindersTitle, onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { ensureNotifPermission { showAdd = true } },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("reminder_add_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = s.add, tint = Color.White)
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(Color.Transparent),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Master Offline Push Notification Control Glass Card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon3DBadge(
                                icon = Icons.Filled.NotificationsActive,
                                topColor = GoldLight,
                                bottomColor = GoldDeep,
                                size = 42.dp,
                                iconSize = 21.dp,
                                cornerRadius = 13.dp
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (isBn) "অফলাইন পুশ নোটিফিকেশন" else "Offline Push Notifications",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (state.settings.remindersEnabled) {
                                        if (isBn) "সক্রিয় • ইন্টারনেট ছাড়াই অ্যালার্ট কাজ করবে" else "Active • Local alerts work offline"
                                    } else {
                                        if (isBn) "বন্ধ আছে" else "Paused"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = state.settings.remindersEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) ensureNotifPermission { vm.setRemindersEnabled(true) }
                                    else vm.setRemindersEnabled(false)
                                },
                                modifier = Modifier.testTag("switch_offline_push")
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { ensureNotifPermission { vm.sendTestOfflineNotification() } },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_test_notification"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isBn) "টেস্ট নোটিফিকেশন" else "Test Alert", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    ensureNotifPermission {
                                        scope.launch {
                                            vm.repo.saveReminder(
                                                ReminderEntity(
                                                    title = if (isBn) "দৈনিক হিসাব রিমাইন্ডার" else "Daily Expense Log",
                                                    message = if (isBn) "আজকের আয়-ব্যয় লিখে রাখুন।" else "Log today's income and expenses.",
                                                    type = "PAYMENT",
                                                    triggerAtMs = System.currentTimeMillis() + DateUtil.DAY_MS,
                                                    repeatRule = "DAILY",
                                                    isEnabled = true
                                                )
                                            )
                                            vm.showToast(if (isBn) "দৈনিক রিমাইন্ডার চালু হয়েছে" else "Daily reminder enabled", ToastType.SAVED)
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(if (isBn) "দৈনিক সেট করুন" else "Add Daily", maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (state.reminders.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.NotificationsActive,
                        title = if (isBn) "কোনো রিমাইন্ডার সেট করা নেই" else "No reminders yet",
                        subtitle = if (isBn) "বাসা ভাড়া, বিদ্যুৎ, গ্যাস, পানি, ইন্টারনেট বা ধার পরিশোধের অফলাইন রিমাইন্ডার সেট করুন।" else "Schedule offline rent, bill, loan, and custom payment reminders.",
                        actionLabel = s.add,
                        onAction = { ensureNotifPermission { showAdd = true } }
                    )
                }
            } else {
                items(state.reminders, key = { it.id }) { rem ->
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(rem.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${rem.type} • ${rem.repeatRule} • ${DateUtil.formatDateTime(rem.triggerAtMs, isBn)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = rem.isEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch { vm.repo.saveReminder(rem.copy(isEnabled = enabled)) }
                                }
                            )
                            IconButton(onClick = {
                                scope.launch {
                                    vm.repo.deleteReminder(rem.id)
                                    vm.showToast(if (isBn) "রিমাইন্ডার মুছে ফেলা হয়েছে" else "Reminder deleted", ToastType.DELETED)
                                }
                            }) {
                                Icon(Icons.Filled.Delete, contentDescription = s.delete, tint = fc.expense)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        val types = listOf("RENT", "ELECTRICITY", "GAS", "WATER", "INTERNET", "LOAN", "PAYMENT", "CUSTOM")
        val repeats = listOf("NONE", "DAILY", "WEEKLY", "MONTHLY", "YEARLY")
        var title by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("RENT") }
        var repeat by remember { mutableStateOf("MONTHLY") }
        var daysAhead by remember { mutableStateOf("1") }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(s.remindersTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(types) { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) }) }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(s.title) }, singleLine = true)
                    OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text(s.description) }, singleLine = true)
                    OutlinedTextField(value = daysAhead, onValueChange = { daysAhead = it }, label = { Text(if (isBn) "কত দিন পরে রিমাইন্ডার" else "Remind after (days)") }, singleLine = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(repeats) { r -> FilterChip(selected = repeat == r, onClick = { repeat = r }, label = { Text(r) }) }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val d = daysAhead.toLongOrNull()?.coerceAtLeast(1L) ?: 1L
                    scope.launch {
                        vm.repo.saveReminder(
                            ReminderEntity(
                                title = title.ifBlank { "$type Reminder" },
                                message = message,
                                type = type,
                                triggerAtMs = System.currentTimeMillis() + d * DateUtil.DAY_MS,
                                repeatRule = repeat,
                                isEnabled = true
                            )
                        )
                        vm.showToast(if (isBn) "রিমাইন্ডার সেট হয়েছে" else "Reminder scheduled", ToastType.SAVED)
                        showAdd = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(s.cancel) } }
        )
    }
}
