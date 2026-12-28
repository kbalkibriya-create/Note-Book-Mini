package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.TxType
import com.example.ui.components.*
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorScreen(
    initialType: String,
    txId: Long,
    initialDateMs: Long = 0L,
    state: AppUiState,
    vm: AppViewModel,
    onSaved: () -> Unit,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var txType by remember { mutableStateOf(if (initialType == TxType.INCOME) TxType.INCOME else TxType.EXPENSE) }
    val existing = remember(txId, state.transactions) { state.transactions.firstOrNull { it.id == txId } }

    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var amountText by remember(existing) {
        mutableStateOf(
            existing?.let {
                val dec = state.currenciesByCode[it.currencyCode]?.decimalDigits ?: 2
                Money.formatInputString(it.amountMinor, dec)
            } ?: ""
        )
    }
    var currencyCode by remember(existing) { mutableStateOf(existing?.currencyCode ?: state.settings.baseCurrency) }
    var manualRate by remember(existing) { mutableStateOf(existing?.rateSnapshotDecimal ?: "") }
    var selectedCatId by remember(existing) { mutableStateOf(existing?.categoryId) }
    var selectedCatName by remember(existing) { mutableStateOf(existing?.categoryNameSnapshot ?: "") }
    var paymentMethod by remember(existing) { mutableStateOf(existing?.paymentMethod ?: "Cash") }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var tags by remember(existing) { mutableStateOf(existing?.tags ?: "") }
    var dateMs by remember(existing, initialDateMs) {
        mutableLongStateOf(
            existing?.dateMs ?: if (initialDateMs > 0L) initialDateMs else System.currentTimeMillis()
        )
    }

    val pendingAttachments = remember { mutableStateListOf<Pair<String, String>>() }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCurrencyPicker by remember { mutableStateOf(false) }
    var showNewCatDialog by remember { mutableStateOf(false) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(existing) {
        if (existing != null) txType = existing.type
    }

    // Look up latest manual rate when foreign currency selected
    LaunchedEffect(currencyCode, state.settings.baseCurrency) {
        if (currencyCode == state.settings.baseCurrency) {
            manualRate = "1"
        } else if (existing == null || existing.currencyCode != currencyCode) {
            manualRate = vm.repo.getLatestRateDecimal(currencyCode, state.settings.baseCurrency) ?: ""
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        scope.launch {
            uris.forEach { uri ->
                vm.storage.importAndCompressUri(uri)?.let {
                    pendingAttachments.add(it.filePath to it.thumbnailPath)
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) {
            scope.launch {
                vm.storage.importAndCompressUri(uri)?.let {
                    pendingAttachments.add(it.filePath to it.thumbnailPath)
                }
            }
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val (uri, _) = vm.storage.createCameraUri()
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            vm.showToast(if (isBn) "ক্যামেরা অনুমতি প্রয়োজন" else "Camera permission required")
        }
    }

    val isIncome = txType == TxType.INCOME
    val curEntity = state.currenciesByCode[currencyCode] ?: state.baseCurrencyEntity
    val isForeign = currencyCode != state.settings.baseCurrency
    val methods = if (isBn) listOf("Cash", "bKash", "Nagad", "Rocket", "Bank", "Card")
    else listOf("Cash", "Bank", "Card", "Mobile Wallet", "Cheque")

    Scaffold(
        topBar = {
            NoteBookTopBar(
                title = when {
                    existing != null -> if (isBn) "লেনদেন সম্পাদনা" else "Edit Transaction"
                    isIncome -> s.addIncome
                    else -> s.addExpense
                },
                onBack = onBack
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Income / Expense Toggle
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = isIncome,
                        onClick = { txType = TxType.INCOME; selectedCatId = null; selectedCatName = "" },
                        label = { Text(s.addIncome, fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Filled.ArrowDownward, null, modifier = Modifier.size(18.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = fc.incomeContainer,
                            selectedLabelColor = fc.income,
                            selectedLeadingIconColor = fc.income
                        ),
                        modifier = Modifier.weight(1f).testTag("editor_type_income")
                    )
                    FilterChip(
                        selected = !isIncome,
                        onClick = { txType = TxType.EXPENSE; selectedCatId = null; selectedCatName = "" },
                        label = { Text(s.addExpense, fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Filled.ArrowUpward, null, modifier = Modifier.size(18.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = fc.expenseContainer,
                            selectedLabelColor = fc.expense,
                            selectedLeadingIconColor = fc.expense
                        ),
                        modifier = Modifier.weight(1f).testTag("editor_type_expense")
                    )
                }
            }

            // Amount + Currency Card
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { amountText = it; errorText = null },
                                label = { Text("${s.amount} (${curEntity.symbol})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("tx_amount_input")
                            )
                            AssistChip(
                                onClick = { showCurrencyPicker = true },
                                label = { Text("${curEntity.flagEmoji} ${curEntity.code}", fontWeight = FontWeight.Bold) },
                                trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null) },
                                modifier = Modifier.testTag("tx_currency_btn")
                            )
                        }
                        if (isForeign) {
                            OutlinedTextField(
                                value = manualRate,
                                onValueChange = { manualRate = it },
                                label = { Text("${s.exchangeRate} (1 $currencyCode = ? ${state.settings.baseCurrency})") },
                                supportingText = { Text(s.missingRateHint) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("tx_rate_input")
                            )
                        }
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text(s.title) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("tx_title_input")
                        )
                    }
                }
            }

            // Category Selection + Add Custom
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(s.category, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { showNewCatDialog = true }) {
                                    Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isBn) "নতুন/ব্যবস্থাপনা" else "Manage")
                                }
                            }
                        }
                        val cats = if (isIncome) {
                            state.incomeCategories.map { Triple(it.id, if (isBn) it.nameBn else it.nameEn, it.iconKey to it.colorHex) }
                        } else {
                            state.expenseCategories.map { Triple(it.id, if (isBn) it.nameBn else it.nameEn, it.iconKey to it.colorHex) }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(cats, key = { it.first }) { (id, label, pair) ->
                                val selected = selectedCatId == id || (selectedCatId == null && selectedCatName == label)
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedCatId = id
                                        selectedCatName = label
                                    },
                                    leadingIcon = { CategoryIcon(pair.first, Color(pair.second), 16.dp) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            // Date, Payment Method, Description, Tags
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth().clickable { showDatePicker = true }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(s.date, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(DateUtil.formatDate(dateMs, state.settings.dateFormat, isBn), fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(s.paymentMethod, style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(methods) { method ->
                                FilterChip(
                                    selected = paymentMethod == method,
                                    onClick = { paymentMethod = method },
                                    label = { Text(method) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text(s.description) },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = tags,
                            onValueChange = { tags = it },
                            label = { Text(s.tags) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Multiple Receipt Images
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (isBn) "রসিদ / ছবি সংযুক্তি" else "Receipt Attachments", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.attachPhoto)
                            }
                            OutlinedButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        val (uri, _) = vm.storage.createCameraUri()
                                        pendingCameraUri = uri
                                        cameraLauncher.launch(uri)
                                    } else {
                                        cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.PhotoCamera, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(s.takePhoto)
                            }
                        }
                        AttachmentThumbnailStrip(
                            paths = pendingAttachments.map { it.first },
                            onImageClick = { previewImagePath = it },
                            onRemove = { p -> pendingAttachments.removeAll { it.first == p } }
                        )
                    }
                }
            }

            if (errorText != null) {
                item {
                    Text(errorText!!, color = fc.expense, style = MaterialTheme.typography.bodyMedium)
                }
            }

            item {
                Button(
                    onClick = {
                        val minor = Money.parseToMinor(amountText, curEntity.decimalDigits)
                        if (minor == null || minor <= 0L) {
                            errorText = if (isBn) "সঠিক টাকার পরিমাণ লিখুন" else "Please enter a valid positive amount"
                            return@Button
                        }
                        scope.launch {
                            val rateClean = manualRate.trim().ifBlank { null }
                            if (isForeign && rateClean != null) {
                                vm.repo.saveExchangeRate(currencyCode, state.settings.baseCurrency, rateClean)
                            }
                            val built = vm.repo.buildTransactionWithSnapshot(
                                id = existing?.id ?: 0L,
                                type = txType,
                                title = title.ifBlank { selectedCatName.ifBlank { if (isIncome) s.addIncome else s.addExpense } },
                                amountMinor = minor,
                                currencyCode = currencyCode,
                                baseCurrencyCode = state.settings.baseCurrency,
                                explicitRateDecimal = if (isForeign) rateClean else "1",
                                categoryId = selectedCatId,
                                categoryNameSnapshot = selectedCatName.ifBlank { if (isIncome) "Other Income" else "Other Expenses" },
                                paymentMethod = paymentMethod,
                                description = description,
                                tags = tags,
                                dateMs = dateMs,
                                linkedModule = existing?.linkedModule,
                                linkedRecordId = existing?.linkedRecordId
                            )
                            vm.repo.saveTransaction(built, pendingAttachments.toList(), if (isIncome) "receipt" else "receipt")
                            if (existing != null) {
                                vm.showToast(if (isBn) "হিসাব সম্পাদিত হয়েছে" else "Transaction updated", com.example.ui.vm.ToastType.EDITED)
                            } else {
                                vm.showToast(if (isBn) "হিসাব সংরক্ষিত হয়েছে" else "Transaction saved", com.example.ui.vm.ToastType.SAVED)
                            }
                            onSaved()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("tx_save_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (isIncome) fc.income else fc.expense)
                ) {
                    Icon(Icons.Filled.Check, null)
                    Spacer(Modifier.width(8.dp))
                    Text(s.save, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    if (showDatePicker) {
        DatePickerDialogSimple(initialMs = dateMs, onSelected = { dateMs = it }, onDismiss = { showDatePicker = false })
    }
    if (showCurrencyPicker) {
        SimpleCurrencyPickerDialog(
            currencies = state.currencies,
            isBn = isBn,
            onSelect = { currencyCode = it.code; showCurrencyPicker = false },
            onDismiss = { showCurrencyPicker = false }
        )
    }
    if (showNewCatDialog) {
        var catName by remember { mutableStateOf("") }
        var editingCatId by remember { mutableStateOf<Long?>(null) }
        val customInc = state.incomeCategories.filter { it.isCustom }
        val customExp = state.expenseCategories.filter { it.isCustom }
        AlertDialog(
            onDismissRequest = { showNewCatDialog = false },
            title = { Text(if (isBn) "কাস্টম খাত ব্যবস্থাপনা" else "Manage Custom Categories") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = catName,
                        onValueChange = { catName = it },
                        label = {
                            Text(
                                if (editingCatId != null) (if (isBn) "নতুন নাম লিখুন" else "Rename category")
                                else (if (isBn) "নতুন খাতের নাম" else "New category name")
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("custom_cat_name_input")
                    )
                    val listItems = if (isIncome) customInc.map { it.id to it.nameBn } else customExp.map { it.id to it.nameBn }
                    if (listItems.isNotEmpty()) {
                        HorizontalDivider()
                        listItems.forEach { (cid, cname) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(cname, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                IconButton(onClick = { editingCatId = cid; catName = cname }) {
                                    Icon(Icons.Filled.Edit, contentDescription = s.edit, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = {
                                    scope.launch {
                                        if (isIncome) {
                                            customInc.firstOrNull { it.id == cid }?.let { vm.repo.deleteIncomeCategory(it) }
                                        } else {
                                            customExp.firstOrNull { it.id == cid }?.let { vm.repo.deleteExpenseCategory(it) }
                                        }
                                        if (selectedCatId == cid) { selectedCatId = null; selectedCatName = "" }
                                        if (editingCatId == cid) { editingCatId = null; catName = "" }
                                    }
                                }) {
                                    Icon(Icons.Filled.Delete, contentDescription = s.delete, tint = fc.expense, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val trimmed = catName.trim()
                    if (trimmed.isNotEmpty()) {
                        scope.launch {
                            val eid = editingCatId
                            if (eid != null) {
                                if (isIncome) {
                                    customInc.firstOrNull { it.id == eid }?.let {
                                        vm.repo.updateIncomeCategory(it.copy(nameEn = trimmed, nameBn = trimmed))
                                    }
                                } else {
                                    customExp.firstOrNull { it.id == eid }?.let {
                                        vm.repo.updateExpenseCategory(it.copy(nameEn = trimmed, nameBn = trimmed))
                                    }
                                }
                                if (selectedCatId == eid) selectedCatName = trimmed
                                editingCatId = null
                                catName = ""
                            } else {
                                val newId = if (isIncome) vm.repo.addIncomeCategory(trimmed, trimmed)
                                else vm.repo.addExpenseCategory(trimmed, trimmed)
                                selectedCatId = newId
                                selectedCatName = trimmed
                                showNewCatDialog = false
                            }
                        }
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showNewCatDialog = false }) { Text(s.close) } }
        )
    }
    previewImagePath?.let { path ->
        ImageZoomDialog(filePath = path, onDismiss = { previewImagePath = null })
    }
}

@Composable
fun SimpleCurrencyPickerDialog(
    currencies: List<com.example.data.db.CurrencyEntity>,
    isBn: Boolean,
    onSelect: (com.example.data.db.CurrencyEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, currencies) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) currencies
        else currencies.filter {
            it.code.lowercase().contains(q) || it.nameEn.lowercase().contains(q) || it.nameBn.contains(q) || it.symbol.contains(q)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(LocalStrings.current.currencyTitle) },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(LocalStrings.current.search) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(filtered, key = { it.code }) { c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(c) }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(c.flagEmoji, style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${c.code} (${c.symbol})", fontWeight = FontWeight.Bold)
                                Text(if (isBn) c.nameBn else c.nameEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(LocalStrings.current.close) } }
    )
}
