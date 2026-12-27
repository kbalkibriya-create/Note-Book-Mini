package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.BackupPreview
import com.example.core.DateUtil
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel

@Composable
fun BackupRestoreScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn

    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var restorePreview by remember { mutableStateOf<BackupPreview?>(null) }
    var isWorking by remember { mutableStateOf(false) }

    val createDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            isWorking = true
            val fname = "NoteBookMini_Backup_${System.currentTimeMillis()}.zip"
            vm.exportBackup(uri, fname) { res ->
                isWorking = false
                if (res.success) {
                    vm.showToast(if (isBn) "ব্যাকআপ সম্পন্ন (${res.recordCount} রেকর্ড, ${res.attachmentCount} ছবি)" else "Backup created (${res.recordCount} records, ${res.attachmentCount} images)")
                } else {
                    vm.showToast(res.error ?: "Backup failed")
                }
            }
        }
    }

    val openDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            isWorking = true
            vm.inspectBackup(uri) { prev ->
                isWorking = false
                if (prev.valid) {
                    pendingRestoreUri = uri
                    restorePreview = prev
                } else {
                    vm.showToast(prev.error ?: "Corrupted backup archive")
                }
            }
        }
    }

    Scaffold(topBar = { NoteBookTopBar(title = s.backupTitle, onBack = onBack) }) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(if (isBn) "সম্পূর্ণ অফলাইন ব্যাকআপ (ZIP)" else "Full Offline Backup (ZIP)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            if (isBn) "সমস্ত হিসাব, নোট, বাজেট, রিমাইন্ডার এবং সংযুক্ত রসিদ ছবি SHA-256 নিরাপত্তা চেকসামসহ একটি ZIP ফাইলে সংরক্ষিত হবে।"
                            else "Exports complete Room database + all receipt images into a checksum-verified ZIP file via Android Storage Access Framework.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isWorking) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = { createDoc.launch("NoteBookMini_Backup_${DateUtil.dateKey(System.currentTimeMillis())}.zip") },
                            enabled = !isWorking,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Backup, null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "লোকাল ব্যাকআপ তৈরি করুন" else "Create Local Backup")
                        }
                        OutlinedButton(
                            onClick = { openDoc.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                            enabled = !isWorking,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Restore, null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBn) "ব্যাকআপ থেকে রিস্টোর করুন" else "Restore from Backup")
                        }
                    }
                }
            }

            item {
                Text(if (isBn) "ব্যাকআপ ইতিহাস" else "Backup History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (state.backupHistory.isEmpty()) {
                item {
                    Text(if (isBn) "এখনো কোনো ব্যাকআপ তৈরি হয়নি" else "No backups created yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                items(state.backupHistory, key = { it.id }) { h ->
                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(h.fileName, fontWeight = FontWeight.Bold)
                            Text("${DateUtil.formatDateTime(h.createdAtMs, isBn)} • ${h.sizeBytes / 1024} KB • v${h.version}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${h.recordCount} records • ${h.attachmentCount} images • SHA256 ✓", style = MaterialTheme.typography.labelSmall, color = fc.income)
                        }
                    }
                }
            }
        }
    }

    val uri = pendingRestoreUri
    val prev = restorePreview
    if (uri != null && prev != null) {
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null; restorePreview = null },
            title = { Text(if (isBn) "রিস্টোর নিশ্চিত করুন" else "Confirm Restore") },
            text = {
                Text(
                    if (isBn) "এই ব্যাকআপে ${prev.recordCount} টি রেকর্ড ও ${prev.attachmentCount} টি ছবি আছে (চেকসাম সঠিক ✓)। রিস্টোর করলে বর্তমান ডেটা প্রতিস্থাপিত হবে।"
                    else "Backup verified (SHA-256 ✓): ${prev.recordCount} records, ${prev.attachmentCount} images. Restoring will replace current local data. Continue?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    isWorking = true
                    vm.restoreBackup(uri) { res ->
                        isWorking = false
                        pendingRestoreUri = null
                        restorePreview = null
                        vm.showToast(
                            if (res.success) (if (isBn) "রিস্টোর সফল হয়েছে!" else "Restore completed!")
                            else (res.error ?: "Restore failed")
                        )
                    }
                }) { Text(if (isBn) "রিস্টোর করুন" else "Restore") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null; restorePreview = null }) { Text(s.cancel) }
            }
        )
    }
}
