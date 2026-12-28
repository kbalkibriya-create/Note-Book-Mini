package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.ExpenseCategoryEntity
import com.example.ui.components.CategoryIconCatalog
import com.example.ui.components.GlassCard
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import com.example.ui.vm.ToastType
import kotlinx.coroutines.launch

/**
 * iPhone-style Glass Expense Category Manager with:
 * - Add / Edit / Delete categories
 * - Strict duplicate prevention (case-insensitive check across English & Bengali names)
 * - Full 42-icon visual picker + 12-color glossy swatch picker
 */
@Composable
fun CategoryManagerScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var editingCat by remember { mutableStateOf<ExpenseCategoryEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deletingCat by remember { mutableStateOf<ExpenseCategoryEntity?>(null) }

    val filtered = remember(state.expenseCategories, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) state.expenseCategories
        else state.expenseCategories.filter {
            it.nameEn.lowercase().contains(q) || it.nameBn.lowercase().contains(q) || it.iconKey.contains(q)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            NoteBookTopBar(
                title = if (isBn) "খরচের খাত ও আইকন" else "Expense Categories",
                onBack = onBack
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingCat = null; showEditor = true },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("cat_manager_add_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = s.add, tint = Color.White)
            }
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(Color.Transparent)
        ) {
            // Search box
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                cornerRadius = 20.dp
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(if (isBn) "খাতের নাম খুঁজুন..." else "Search categories...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = s.search) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("cat_manager_search")
                )
            }

            // Hint banner
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                cornerRadius = 16.dp,
                tintOverride = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (isBn) "ডুপ্লিকেট খাত স্বয়ংক্রিয়ভাবে ব্লক হয় • ${state.expenseCategories.size} টি খাত • ৪২+ আইকন"
                        else "Duplicate names blocked automatically • ${state.expenseCategories.size} categories • 42+ icons",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 98.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { cat ->
                    val baseColor = Color(cat.colorHex)
                    val iconVec = CategoryIconCatalog.iconFor(cat.iconKey)
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cat_item_${cat.id}"),
                        cornerRadius = 20.dp,
                        onClick = { editingCat = cat; showEditor = true },
                        onLongClick = { editingCat = cat; showEditor = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon3DBadge(
                                icon = iconVec,
                                topColor = baseColor.copy(alpha = 0.78f),
                                bottomColor = baseColor,
                                contentDescription = cat.nameEn,
                                size = 44.dp,
                                iconSize = 22.dp,
                                cornerRadius = 14.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isBn) cat.nameBn else cat.nameEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isBn) cat.nameEn else cat.nameBn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { editingCat = cat; showEditor = true },
                                modifier = Modifier.testTag("cat_edit_${cat.id}")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = s.edit, tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = { deletingCat = cat },
                                modifier = Modifier.testTag("cat_delete_${cat.id}")
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = s.delete, tint = fc.expense)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        val e = editingCat
        var nameBn by remember(e) { mutableStateOf(e?.nameBn ?: "") }
        var nameEn by remember(e) { mutableStateOf(e?.nameEn ?: "") }
        var selectedIcon by remember(e) { mutableStateOf(e?.iconKey ?: "shopping_cart") }
        var selectedColor by remember(e) { mutableLongStateOf(e?.colorHex ?: CategoryIconCatalog.paletteHex.first()) }
        var errorMsg by remember(e) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEditor = false },
            shape = RoundedCornerShape(26.dp),
            title = {
                Text(
                    if (e == null) (if (isBn) "নতুন খরচের খাত যোগ করুন" else "Add Expense Category")
                    else (if (isBn) "খরচের খাত সম্পাদনা" else "Edit Expense Category"),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Live 3D Icon Preview Pill
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val col = Color(selectedColor)
                            Icon3DBadge(
                                icon = CategoryIconCatalog.iconFor(selectedIcon),
                                topColor = col.copy(alpha = 0.8f),
                                bottomColor = col,
                                size = 44.dp,
                                iconSize = 22.dp,
                                cornerRadius = 14.dp
                            )
                            Column {
                                Text(
                                    nameBn.ifBlank { nameEn.ifBlank { if (isBn) "প্রিভিউ" else "Preview" } },
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    nameEn.ifBlank { if (isBn) "ইংরেজি নাম" else "English name" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = nameBn,
                        onValueChange = { nameBn = it; errorMsg = null },
                        label = { Text(if (isBn) "খাতের নাম (বাংলা)" else "Category Name (Bengali)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("cat_name_bn_input")
                    )
                    OutlinedTextField(
                        value = nameEn,
                        onValueChange = { nameEn = it; errorMsg = null },
                        label = { Text(if (isBn) "খাতের নাম (English)" else "Category Name (English)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("cat_name_en_input")
                    )

                    if (errorMsg != null) {
                        Text(errorMsg!!, color = fc.expense, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }

                    Text(if (isBn) "রঙ নির্বাচন করুন" else "Choose Color", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CategoryIconCatalog.paletteHex) { hex ->
                            val isSel = selectedColor == hex
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(if (isSel) 3.dp else 1.dp, if (isSel) GoldAccent else Color.White, CircleShape)
                                    .clickable { selectedColor = hex },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSel) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Text(if (isBn) "আইকন নির্বাচন করুন (৪২+ আইকন)" else "Choose Icon (42+ Icons)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CategoryIconCatalog.all) { opt ->
                            val isSel = selectedIcon == opt.key
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectedIcon = opt.key },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSel) Color(selectedColor).copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(
                                    if (isSel) 2.dp else 1.dp,
                                    if (isSel) Color(selectedColor) else Color.Transparent
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        opt.icon,
                                        contentDescription = if (isBn) opt.labelBn else opt.labelEn,
                                        tint = if (isSel) Color(selectedColor) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalBn = nameBn.trim().ifBlank { nameEn.trim() }
                        val finalEn = nameEn.trim().ifBlank { nameBn.trim() }
                        if (finalBn.isBlank() && finalEn.isBlank()) {
                            errorMsg = if (isBn) "খাতের নাম লিখুন" else "Please enter a category name"
                            return@Button
                        }
                        // Strict duplicate check (case-insensitive across BOTH Bengali & English names)
                        val isDuplicate = state.expenseCategories.any { other ->
                            other.id != (e?.id ?: -1L) && (
                                other.nameEn.trim().equals(finalEn, ignoreCase = true) ||
                                    other.nameBn.trim().equals(finalBn, ignoreCase = true) ||
                                    other.nameEn.trim().equals(finalBn, ignoreCase = true) ||
                                    other.nameBn.trim().equals(finalEn, ignoreCase = true)
                                )
                        }
                        if (isDuplicate) {
                            errorMsg = if (isBn) "এই খাতটি আগেই আছে! ডুপ্লিকেট খাত যোগ করা যাবে না।" else "Category already exists! Duplicates are not allowed."
                            vm.showToast(errorMsg!!, ToastType.WARNING)
                            return@Button
                        }
                        scope.launch {
                            if (e == null) {
                                vm.repo.addExpenseCategory(finalEn, finalBn, selectedIcon, selectedColor)
                                vm.showToast(if (isBn) "নতুন খাত সংরক্ষিত হয়েছে" else "Category added", ToastType.SAVED)
                            } else {
                                vm.repo.updateExpenseCategory(
                                    e.copy(nameEn = finalEn, nameBn = finalBn, iconKey = selectedIcon, colorHex = selectedColor)
                                )
                                vm.showToast(if (isBn) "খাত আপডেট হয়েছে" else "Category updated", ToastType.EDITED)
                            }
                            showEditor = false
                        }
                    },
                    modifier = Modifier.testTag("cat_save_btn")
                ) { Text(s.save) }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) { Text(s.cancel) }
            }
        )
    }

    deletingCat?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingCat = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (isBn) "খাতটি মুছে ফেলবেন?" else "Delete Category?") },
            text = {
                Text(
                    if (isBn) "\"${target.nameBn}\" খাতটি মুছে ফেলা হবে। পুরোনো লেনদেনের হিসাব অক্ষত থাকবে।"
                    else "Remove \"${target.nameEn}\"? Existing transaction records will remain intact."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            vm.repo.deleteExpenseCategory(target)
                            vm.showToast(if (isBn) "খাত মুছে ফেলা হয়েছে" else "Category deleted", ToastType.DELETED)
                            deletingCat = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = fc.expense)
                ) { Text(s.delete, color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { deletingCat = null }) { Text(s.cancel) }
            }
        )
    }
}
