package com.example.ui.screens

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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.fragment.app.FragmentActivity
import com.example.core.BiometricAvailability
import com.example.core.DateUtil
import com.example.core.Money
import com.example.core.SecurityManager
import com.example.data.db.NoteEntity
import com.example.data.prefs.usesFace
import com.example.ui.components.DatePickerDialogSimple
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import com.example.ui.vm.ToastType
import kotlinx.coroutines.launch

@Composable
fun NotebookScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val fc = LocalFinanceColors.current
    val isBn = s.isBn
    val scope = rememberCoroutineScope()

    var filter by remember { mutableStateOf("ACTIVE") } // ACTIVE, PINNED, FAV, ARCHIVED, TRASH
    var dateFilter by remember { mutableStateOf("ALL") } // ALL, TODAY, WEEK, MONTH, CUSTOM
    var customStartMs by remember { mutableStateOf(DateUtil.monthStartMs(DateUtil.currentYearMonth().first, DateUtil.currentYearMonth().second)) }
    var customEndMs by remember { mutableStateOf(DateUtil.nowMs()) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    var selectedCategory by remember { mutableStateOf("ALL") }
    var sortBy by remember { mutableStateOf("NEWEST") } // NEWEST, OLDEST, TITLE_ASC, PINNED_FIRST
    var query by remember { mutableStateOf("") }
    val context = LocalContext.current
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var showNewEditor by remember { mutableStateOf(false) }
    var pinUnlockTarget by remember { mutableStateOf<NoteEntity?>(null) }

    val availableCategories = remember(state.notes) {
        state.notes
            .asSequence()
            .filter { it.category.isNotBlank() }
            .map { it.category.trim() }
            .distinct()
            .sorted()
            .toList()
    }

    val filtered = remember(state.notes, filter, dateFilter, customStartMs, customEndMs, selectedCategory, sortBy, query) {
        val q = query.trim().lowercase()
        val now = DateUtil.nowMs()
        val (curY, curM) = DateUtil.currentYearMonth()
        val cStart = DateUtil.startOfDayMs(minOf(customStartMs, customEndMs))
        val cEnd = DateUtil.endOfDayMs(maxOf(customStartMs, customEndMs))

        val base = state.notes.filter { n ->
            val matchFilter = when (filter) {
                "TRASH" -> n.isDeleted
                "ARCHIVED" -> !n.isDeleted && n.isArchived
                "PINNED" -> !n.isDeleted && !n.isArchived && n.isPinned
                "FAV" -> !n.isDeleted && !n.isArchived && n.isFavorite
                else -> !n.isDeleted && !n.isArchived
            }
            if (!matchFilter) return@filter false

            val matchDate = when (dateFilter) {
                "TODAY" -> n.updatedAtMs in DateUtil.startOfDayMs(now)..DateUtil.endOfDayMs(now)
                "WEEK" -> n.updatedAtMs >= DateUtil.startOfDayMs(now - 6 * DateUtil.DAY_MS)
                "MONTH" -> n.updatedAtMs in DateUtil.monthStartMs(curY, curM)..DateUtil.monthEndMs(curY, curM)
                "CUSTOM" -> n.updatedAtMs in cStart..cEnd
                else -> true
            }
            if (!matchDate) return@filter false

            if (selectedCategory != "ALL" && !n.category.equals(selectedCategory, ignoreCase = true)) {
                return@filter false
            }
            if (q.isEmpty()) true
            else n.title.lowercase().contains(q) || n.content.lowercase().contains(q) || n.category.lowercase().contains(q)
        }

        when (sortBy) {
            "OLDEST" -> base.sortedBy { it.updatedAtMs }
            "TITLE_ASC" -> base.sortedBy { it.title.lowercase() }
            "PINNED_FIRST" -> base.sortedWith(compareByDescending<NoteEntity> { it.isPinned }.thenByDescending { it.updatedAtMs })
            else -> base.sortedByDescending { it.updatedAtMs }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { NoteBookTopBar(title = s.notebookTitle, onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingNote = null; showNewEditor = true },
                containerColor = Color(0xFF00695C),
                modifier = Modifier.testTag("note_add_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = s.addNote, tint = Color.White)
            }
        }
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .background(Color.Transparent)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Search Bar inside GlassCard
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(if (isBn) "নোটের শিরোনাম, লেখা বা খাত খুঁজুন..." else "Search title, content, category...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = s.search) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(
                                    onClick = { query = "" },
                                    modifier = Modifier.testTag("note_search_clear")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = if (isBn) "মুছুন" else "Clear")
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
                        modifier = Modifier.fillMaxWidth().testTag("note_search_input")
                    )
                }

                // Status Filter Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val chips = listOf(
                        "ACTIVE" to if (isBn) "সব নোট" else "All",
                        "PINNED" to if (isBn) "পিন করা" else "Pinned",
                        "FAV" to if (isBn) "প্রিয়" else "Favorite",
                        "ARCHIVED" to if (isBn) "আর্কাইভ" else "Archived",
                        "TRASH" to if (isBn) "রিসাইকেল বিন" else "Trash"
                    )
                    items(chips) { (k, label) ->
                        FilterChip(
                            selected = filter == k,
                            onClick = { filter = k },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("note_status_${k.lowercase()}")
                        )
                    }
                }

                // Date Range Filter Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        Icon(
                            Icons.Filled.DateRange,
                            contentDescription = if (isBn) "তারিখ সীমা" else "Date range",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    val dates = listOf(
                        "ALL" to s.all,
                        "TODAY" to if (isBn) "আজ" else "Today",
                        "WEEK" to if (isBn) "৭ দিন" else "Week",
                        "MONTH" to if (isBn) "এই মাস" else "This Month",
                        "CUSTOM" to if (isBn) "কাস্টম" else "Custom"
                    )
                    items(dates) { (k, label) ->
                        FilterChip(
                            selected = dateFilter == k,
                            onClick = {
                                dateFilter = k
                                if (k == "CUSTOM") showStartPicker = true
                            },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("note_date_${k.lowercase()}")
                        )
                    }
                }

                if (dateFilter == "CUSTOM") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showStartPicker = true },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("note_custom_start_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                "${if (isBn) "শুরু" else "From"}: ${DateUtil.formatDate(customStartMs, "dd MMM", state.settings.useBengaliDigits)}",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        OutlinedButton(
                            onClick = { showEndPicker = true },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("note_custom_end_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                "${if (isBn) "শেষ" else "To"}: ${DateUtil.formatDate(customEndMs, "dd MMM", state.settings.useBengaliDigits)}",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                // Category Chips
                if (availableCategories.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            Icon(
                                Icons.Filled.FilterList,
                                contentDescription = if (isBn) "খাত" else "Category",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedCategory == "ALL",
                                onClick = { selectedCategory = "ALL" },
                                label = { Text(if (isBn) "সব খাত" else "All Categories", maxLines = 1) },
                                modifier = Modifier.testTag("note_cat_all")
                            )
                        }
                        items(availableCategories) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) "ALL" else cat },
                                label = { Text(cat, maxLines = 1) }
                            )
                        }
                    }
                }

                // Sort Chips
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        Icon(
                            Icons.Filled.SwapVert,
                            contentDescription = if (isBn) "সাজান" else "Sort",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    val sorts = listOf(
                        "NEWEST" to if (isBn) "নতুন আগে" else "Newest",
                        "OLDEST" to if (isBn) "পুরোনো আগে" else "Oldest",
                        "TITLE_ASC" to if (isBn) "শিরোনাম A-Z" else "Title A-Z",
                        "PINNED_FIRST" to if (isBn) "পিন আগে" else "Pinned First"
                    )
                    items(sorts) { (k, label) ->
                        FilterChip(
                            selected = sortBy == k,
                            onClick = { sortBy = k },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("note_sort_${k.lowercase()}")
                        )
                    }
                }

                // Count pill
                Text(
                    "${if (state.settings.useBengaliDigits) Money.toBengaliDigits(filtered.size.toString()) else filtered.size} ${if (isBn) "টি নোট পাওয়া গেছে" else "notes"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.EditNote,
                    title = if (isBn) "কোনো নোট নেই" else "No notes found",
                    subtitle = if (isBn) "চেকলিস্ট, ফরম্যাটিং, ছবি এবং প্রাইভেট লক সহ ব্যক্তিগত নোট সংরক্ষণ করুন।" else "Create rich notes with checklists, headings, image attachments, and lock protection.",
                    actionLabel = s.addNote,
                    onAction = { editingNote = null; showNewEditor = true },
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { note ->
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (!note.isDeleted) {
                                        if (note.isLocked) {
                                            val activity = context as? FragmentActivity
                                            val bioStatus = SecurityManager.biometricAvailability(context)
                                            val hasPin = !state.settings.pinHash.isNullOrBlank()
                                            when {
                                                bioStatus == BiometricAvailability.READY && activity != null -> {
                                                    SecurityManager.showBiometricPrompt(
                                                        activity = activity,
                                                        title = if (isBn) "লক করা নোট খুলুন" else "Unlock Private Note",
                                                        subtitle = if (isBn) "ফিঙ্গারপ্রিন্ট বা ফেস দিয়ে যাচাই করুন" else "Verify with Fingerprint or Face",
                                                        negativeText = if (hasPin) (if (isBn) "PIN ব্যবহার করুন" else "Use PIN") else s.cancel,
                                                        preferFaceWeakAuth = state.settings.lockMode.usesFace(),
                                                        onSuccess = {
                                                            editingNote = note
                                                            showNewEditor = true
                                                        },
                                                        onFailedAttempt = {
                                                            vm.showToast(if (isBn) "যাচাই মেলেনি" else "Authentication failed", ToastType.WARNING)
                                                        },
                                                        onError = { _, err ->
                                                            if (hasPin) pinUnlockTarget = note
                                                            else vm.showToast(err, ToastType.WARNING)
                                                        }
                                                    )
                                                }
                                                hasPin -> {
                                                    pinUnlockTarget = note
                                                }
                                                else -> {
                                                    vm.showToast(
                                                        if (isBn) "নোট খুলতে সেটিংসে PIN বা ফিঙ্গারপ্রিন্ট/ফেস সেট করুন"
                                                        else "Set up Fingerprint/Face or PIN in Settings to open locked notes",
                                                        ToastType.WARNING
                                                    )
                                                }
                                            }
                                        } else {
                                            editingNote = note
                                            showNewEditor = true
                                        }
                                    }
                                },
                            cornerRadius = 20.dp
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        note.title.ifBlank { "Untitled" },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (note.isPinned) Icon(Icons.Filled.PushPin, contentDescription = "Pinned", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    if (note.isFavorite) Icon(Icons.Filled.Star, contentDescription = "Favorite", tint = GoldDeep, modifier = Modifier.size(16.dp))
                                    if (note.isLocked) Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = fc.warning, modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = if (note.isLocked) "••••••••••••" else note.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${note.category} • ${DateUtil.formatDate(note.updatedAtMs, state.settings.dateFormat, state.settings.useBengaliDigits)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row {
                                        if (note.isDeleted) {
                                            TextButton(
                                                onClick = {
                                                    scope.launch {
                                                        vm.repo.restoreNote(note)
                                                        vm.showToast(if (isBn) "নোট পুনরুদ্ধার হয়েছে" else "Note restored", ToastType.SAVED)
                                                    }
                                                }
                                            ) { Text(if (isBn) "পুনরুদ্ধার" else "Restore") }
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        vm.repo.deleteNotePermanently(note)
                                                        vm.showToast(if (isBn) "নোট স্থায়ীভাবে মুছে ফেলা হয়েছে" else "Note permanently deleted", ToastType.DELETED)
                                                    }
                                                }
                                            ) { Icon(Icons.Filled.DeleteForever, contentDescription = "Delete permanently", tint = fc.expense) }
                                        } else {
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        vm.repo.updateNote(note.copy(isPinned = !note.isPinned))
                                                        vm.showToast(
                                                            if (!note.isPinned) (if (isBn) "নোট পিন করা হয়েছে" else "Note pinned")
                                                            else (if (isBn) "পিন সরানো হয়েছে" else "Note unpinned"),
                                                            ToastType.EDITED
                                                        )
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Filled.PushPin,
                                                    contentDescription = "Pin",
                                                    tint = if (note.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        vm.repo.updateNote(note.copy(isFavorite = !note.isFavorite))
                                                        vm.showToast(
                                                            if (!note.isFavorite) (if (isBn) "প্রিয়তে যোগ হয়েছে" else "Added to favorites")
                                                            else (if (isBn) "প্রিয় থেকে সরানো হয়েছে" else "Removed from favorites"),
                                                            ToastType.EDITED
                                                        )
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Filled.Star,
                                                    contentDescription = "Favorite",
                                                    tint = if (note.isFavorite) GoldDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        vm.repo.updateNote(note.copy(isArchived = !note.isArchived))
                                                        vm.showToast(
                                                            if (!note.isArchived) (if (isBn) "নোট আর্কাইভ হয়েছে" else "Note archived")
                                                            else (if (isBn) "আর্কাইভ থেকে ফিরিয়ে আনা হয়েছে" else "Note unarchived"),
                                                            ToastType.EDITED
                                                        )
                                                    }
                                                }
                                            ) { Icon(Icons.Filled.Archive, contentDescription = "Archive", modifier = Modifier.size(18.dp)) }
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        vm.repo.trashNote(note)
                                                        vm.showToast(if (isBn) "নোট রিসাইকেল বিনে সরানো হয়েছে" else "Note moved to trash", ToastType.DELETED)
                                                    }
                                                }
                                            ) { Icon(Icons.Filled.Delete, contentDescription = "Trash", tint = fc.expense, modifier = Modifier.size(18.dp)) }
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

    if (showStartPicker) {
        DatePickerDialogSimple(
            initialMs = customStartMs,
            onSelected = { customStartMs = it },
            onDismiss = { showStartPicker = false }
        )
    }
    if (showEndPicker) {
        DatePickerDialogSimple(
            initialMs = customEndMs,
            onSelected = { customEndMs = it },
            onDismiss = { showEndPicker = false }
        )
    }

    pinUnlockTarget?.let { lockedNote ->
        var enteredPin by remember(lockedNote.id) { mutableStateOf("") }
        var pinErr by remember(lockedNote.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { pinUnlockTarget = null },
            shape = RoundedCornerShape(22.dp),
            title = { Text(if (isBn) "প্রাইভেট নোটের PIN দিন" else "Enter PIN to Unlock Note", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = enteredPin,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) { enteredPin = it; pinErr = false } },
                        label = { Text("4-Digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = pinErr,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinErr) {
                        Text(if (isBn) "ভুল PIN!" else "Incorrect PIN!", color = fc.expense, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (SecurityManager.verifyPin(enteredPin, state.settings.pinHash, state.settings.pinSalt)) {
                        pinUnlockTarget = null
                        editingNote = lockedNote
                        showNewEditor = true
                    } else {
                        pinErr = true
                    }
                }) { Text(if (isBn) "খুলুন" else "Unlock") }
            },
            dismissButton = { TextButton(onClick = { pinUnlockTarget = null }) { Text(s.cancel) } }
        )
    }

    if (showNewEditor) {
        val e = editingNote
        var title by remember(e) { mutableStateOf(e?.title ?: "") }
        var content by remember(e) { mutableStateOf(e?.content ?: "") }
        var category by remember(e) { mutableStateOf(e?.category ?: "Personal") }
        var isLocked by remember(e) { mutableStateOf(e?.isLocked ?: false) }

        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null && e != null) {
                scope.launch {
                    vm.storage.importAndCompressUri(uri)?.let {
                        vm.repo.addNoteAttachment(e.id, it.filePath, it.thumbnailPath)
                        vm.showToast(if (isBn) "ছবি সংযুক্ত হয়েছে" else "Image attached", ToastType.SAVED)
                    }
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showNewEditor = false },
            title = { Text(if (e == null) s.addNote else s.edit) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(s.title) }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(s.category) }, singleLine = true)
                    // Rich Text Toolbar Helpers
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        val tools = listOf(
                            "B" to "**bold**",
                            "I" to "*italic*",
                            "U" to "__underline__",
                            "H1" to "\n# ",
                            "•" to "\n• ",
                            "1." to "\n1. ",
                            "☑" to "\n☐ ",
                            "★" to " ==highlight== "
                        )
                        items(tools) { (lbl, snippet) ->
                            AssistChip(onClick = { content += snippet }, label = { Text(lbl) })
                        }
                    }
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text(s.description) },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = isLocked, onCheckedChange = { isLocked = it })
                            Text(if (isBn) "প্রাইভেট লক" else "Lock Note")
                        }
                        if (e != null) {
                            TextButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                                Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(s.attachPhoto)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        val now = System.currentTimeMillis()
                        val obj = (e ?: NoteEntity(title = title.trim(), content = content, updatedAtMs = now)).copy(
                            title = title.trim().ifBlank { "Note" },
                            content = content,
                            category = category.trim().ifBlank { "Personal" },
                            isLocked = isLocked,
                            updatedAtMs = now
                        )
                        if (e == null) {
                            vm.repo.saveNote(obj)
                            vm.showToast(if (isBn) "নোট সংরক্ষিত হয়েছে" else "Note saved", ToastType.SAVED)
                        } else {
                            vm.repo.updateNote(obj)
                            vm.showToast(if (isBn) "নোট আপডেট হয়েছে" else "Note updated", ToastType.EDITED)
                        }
                        showNewEditor = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showNewEditor = false }) { Text(s.cancel) } }
        )
    }
}
