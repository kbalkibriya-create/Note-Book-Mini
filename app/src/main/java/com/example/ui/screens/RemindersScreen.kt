package com.example.ui.screens

import android.Manifest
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.data.db.ReminderEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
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
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showAdd = true
        else vm.showToast(if (isBn) "রিমাইন্ডারের জন্য নোটিফিকেশন অনুমতি প্রয়োজন" else "Notification permission required for reminders")
    }

    Scaffold(
        topBar = { NoteBookTopBar(title = s.remindersTitle, onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        showAdd = true
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Filled.Add, contentDescription = s.add, tint = Color.White)
            }
        }
    ) { pad ->
        if (state.reminders.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Filled.NotificationsActive,
                    title = if (isBn) "কোনো রিমাইন্ডার সেট করা নেই" else "No reminders yet",
                    subtitle = if (isBn) "বাসা ভাড়া, বিদ্যুৎ, গ্যাস, পানি, ইন্টারনেট বা ধার পরিশোধের অফলাইন রিমাইন্ডার সেট করুন।" else "Schedule offline rent, bill, loan, and custom payment reminders.",
                    actionLabel = s.add,
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else showAdd = true
                    }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.reminders, key = { it.id }) { rem ->
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(rem.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${rem.type} • ${rem.repeatRule} • ${DateUtil.formatDateTime(rem.triggerAtMs, isBn)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = rem.isEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch { vm.repo.saveReminder(rem.copy(isEnabled = enabled)) }
                                }
                            )
                            IconButton(onClick = { scope.launch { vm.repo.deleteReminder(rem.id) } }) {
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
                        vm.showToast(if (isBn) "রিমাইন্ডার সেট হয়েছে" else "Reminder scheduled")
                        showAdd = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(s.cancel) } }
        )
    }
}
