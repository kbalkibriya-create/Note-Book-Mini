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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DateUtil
import com.example.data.db.NoteEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.GoldDeep
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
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
    var query by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var showNewEditor by remember { mutableStateOf(false) }

    val filtered = remember(state.notes, filter, query) {
        val q = query.trim().lowercase()
        state.notes.filter { n ->
            val matchFilter = when (filter) {
                "TRASH" -> n.isDeleted
                "ARCHIVED" -> !n.isDeleted && n.isArchived
                "PINNED" -> !n.isDeleted && !n.isArchived && n.isPinned
                "FAV" -> !n.isDeleted && !n.isArchived && n.isFavorite
                else -> !n.isDeleted && !n.isArchived
            }
            if (!matchFilter) return@filter false
            if (q.isEmpty()) true
            else n.title.lowercase().contains(q) || n.content.lowercase().contains(q) || n.category.lowercase().contains(q)
        }
    }

    Scaffold(
        topBar = { NoteBookTopBar(title = s.notebookTitle, onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = { editingNote = null; showNewEditor = true }, containerColor = Color(0xFF00695C)) {
                Icon(Icons.Filled.Add, contentDescription = s.addNote, tint = Color.White)
            }
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(s.search) },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val chips = listOf(
                    "ACTIVE" to if (isBn) "সব নোট" else "All",
                    "PINNED" to if (isBn) "পিন করা" else "Pinned",
                    "FAV" to if (isBn) "প্রিয়" else "Favorite",
                    "ARCHIVED" to if (isBn) "আর্কাইভ" else "Archived",
                    "TRASH" to if (isBn) "রিসাইকেল বিন" else "Trash"
                )
                items(chips) { (k, label) ->
                    FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(label) })
                }
            }
            Spacer(Modifier.height(8.dp))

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
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { note ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (!note.isDeleted) { editingNote = note; showNewEditor = true }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(note.title.ifBlank { "Untitled" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (note.isPinned) Icon(Icons.Filled.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    if (note.isFavorite) Icon(Icons.Filled.Star, null, tint = GoldDeep, modifier = Modifier.size(16.dp))
                                    if (note.isLocked) Icon(Icons.Filled.Lock, null, tint = fc.warning, modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = if (note.isLocked) "••••••••••••" else note.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${note.category} • ${DateUtil.formatDate(note.updatedAtMs, state.settings.dateFormat, isBn)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row {
                                        if (note.isDeleted) {
                                            TextButton(onClick = { scope.launch { vm.repo.restoreNote(note) } }) { Text(if (isBn) "পুনরুদ্ধার" else "Restore") }
                                            IconButton(onClick = { scope.launch { vm.repo.deleteNotePermanently(note) } }) { Icon(Icons.Filled.DeleteForever, null, tint = fc.expense) }
                                        } else {
                                            IconButton(onClick = { scope.launch { vm.repo.updateNote(note.copy(isPinned = !note.isPinned)) } }) { Icon(Icons.Filled.PushPin, null, tint = if (note.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
                                            IconButton(onClick = { scope.launch { vm.repo.updateNote(note.copy(isFavorite = !note.isFavorite)) } }) { Icon(Icons.Filled.Star, null, tint = if (note.isFavorite) GoldDeep else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp)) }
                                            IconButton(onClick = { scope.launch { vm.repo.updateNote(note.copy(isArchived = !note.isArchived)) } }) { Icon(Icons.Filled.Archive, null, modifier = Modifier.size(18.dp)) }
                                            IconButton(onClick = { scope.launch { vm.repo.trashNote(note) } }) { Icon(Icons.Filled.Delete, null, tint = fc.expense, modifier = Modifier.size(18.dp)) }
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
                        vm.showToast(if (isBn) "ছবি সংযুক্ত হয়েছে" else "Image attached")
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
                    OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text(s.description) }, minLines = 5, maxLines = 10, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = isLocked, onCheckedChange = { isLocked = it })
                            Text(if (isBn) "প্রাইভেট লক" else "Lock Note")
                        }
                        if (e != null) {
                            TextButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                                Icon(Icons.Filled.AttachFile, null, modifier = Modifier.size(16.dp))
                                Text(s.attachPhoto)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        val obj = (e ?: NoteEntity(title = title.trim(), content = content)).copy(
                            title = title.trim().ifBlank { "Note" },
                            content = content,
                            category = category.trim().ifBlank { "Personal" },
                            isLocked = isLocked
                        )
                        if (e == null) vm.repo.saveNote(obj) else vm.repo.updateNote(obj)
                        vm.showToast(if (isBn) "নোট সংরক্ষিত হয়েছে" else "Note saved")
                        showNewEditor = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showNewEditor = false }) { Text(s.cancel) } }
        )
    }
}
