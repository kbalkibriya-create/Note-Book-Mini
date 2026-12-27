package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.TxType
import com.example.ui.components.*
import com.example.ui.i18n.LocalStrings
import com.example.ui.navigation.Routes
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import kotlinx.coroutines.launch

@Composable
fun TransactionDetailScreen(
    txId: Long,
    state: AppUiState,
    vm: AppViewModel,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val scope = rememberCoroutineScope()

    val tx by remember(txId) { vm.repo.observeTransaction(txId) }.collectAsStateWithLifecycle(initialValue = null)
    val attachments by remember(txId) { vm.repo.observeTxAttachments(txId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    var showDelete by remember { mutableStateOf(false) }
    var zoomPath by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            NoteBookTopBar(
                title = if (isBn) "লেনদেনের বিবরণ" else "Transaction Details",
                onBack = onBack,
                actions = {
                    tx?.let { t ->
                        if (t.type == TxType.INCOME || t.type == TxType.EXPENSE) {
                            IconButton(onClick = { onNavigate(Routes.editTx(t.type, t.id)) }) {
                                Icon(Icons.Filled.Edit, contentDescription = s.edit)
                            }
                        }
                        IconButton(onClick = { showDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = s.delete, tint = fc.expense)
                        }
                    }
                }
            )
        }
    ) { pad ->
        val t = tx
        if (t == null) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Text(if (isBn) "লেনদেন পাওয়া যায়নি" else "Transaction not found")
            }
            return@Scaffold
        }
        val cur = state.currenciesByCode[t.currencyCode] ?: state.baseCurrencyEntity
        val color = when (t.type) {
            TxType.INCOME -> fc.income
            TxType.EXPENSE -> fc.expense
            else -> MaterialTheme.colorScheme.primary
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(t.type, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
                        Text(t.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            Money.format(t.amountMinor, cur.symbol, cur.decimalDigits, state.settings.useBengaliDigits),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = color
                        )
                        if (t.currencyCode != t.baseCurrencyCode) {
                            HorizontalDivider()
                            val rateLabel = t.rateSnapshotDecimal ?: (if (isBn) "উপলব্ধ নয়" else "Missing")
                            Text(
                                "${if (isBn) "সংরক্ষিত বিনিময় হার" else "Snapshot Rate"}: 1 ${t.currencyCode} = $rateLabel ${t.baseCurrencyCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            t.baseAmountMinor?.let { bm ->
                                val bc = state.currenciesByCode[t.baseCurrencyCode] ?: state.baseCurrencyEntity
                                Text(
                                    "${if (isBn) "বেস অঙ্ক" else "Base Equivalent"}: ${Money.format(bm, bc.symbol, bc.decimalDigits, state.settings.useBengaliDigits)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DetailRow(s.category, t.categoryNameSnapshot.ifBlank { "-" })
                        DetailRow(s.date, DateUtil.formatDateTime(t.dateMs, isBn))
                        DetailRow(s.paymentMethod, t.paymentMethod)
                        DetailRow(s.currency, "${cur.flagEmoji} ${cur.code}")
                        if (t.tags.isNotBlank()) DetailRow(s.tags, t.tags)
                        if (t.description.isNotBlank()) DetailRow(s.description, t.description)
                    }
                }
            }

            if (attachments.isNotEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(if (isBn) "সংযুক্ত রসিদ (${attachments.size})" else "Attachments (${attachments.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            AttachmentThumbnailStrip(
                                paths = attachments.map { it.filePath },
                                onImageClick = { zoomPath = it }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDelete) {
        ConfirmDeleteDialog(
            title = s.delete,
            message = s.confirmDelete,
            onConfirm = {
                scope.launch {
                    vm.repo.deleteTransaction(txId)
                    vm.showToast(if (isBn) "মুছে ফেলা হয়েছে" else "Deleted")
                    onBack()
                }
                showDelete = false
            },
            onDismiss = { showDelete = false }
        )
    }
    zoomPath?.let { path ->
        val att = attachments.firstOrNull { it.filePath == path }
        ImageZoomDialog(
            filePath = path,
            onRotate = att?.let { a ->
                { scope.launch { vm.storage.rotateImageFile(a.filePath, a.thumbnailPath) } }
            },
            onDelete = att?.let { a ->
                {
                    scope.launch {
                        vm.repo.deleteTransactionAttachment(a)
                        zoomPath = null
                    }
                }
            },
            onDismiss = { zoomPath = null }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
