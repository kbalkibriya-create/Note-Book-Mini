package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.DateUtil
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ImageZoomDialog
import com.example.ui.components.NoteBookTopBar
import com.example.ui.i18n.LocalStrings
import com.example.ui.vm.AppUiState
import com.example.ui.vm.AppViewModel
import kotlinx.coroutines.launch
import java.io.File

private data class GalleryEntry(
    val filePath: String,
    val thumbPath: String,
    val dateMs: Long,
    val label: String,
    val isTx: Boolean,
    val id: Long
)

@Composable
fun ImageGalleryScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    val s = LocalStrings.current
    val isBn = s.isBn
    val scope = rememberCoroutineScope()
    var zoomEntry by remember { mutableStateOf<GalleryEntry?>(null) }

    val entries = remember(state.txAttachments, state.noteAttachments) {
        buildList {
            state.txAttachments.forEach {
                add(GalleryEntry(it.filePath, it.thumbnailPath, it.createdAtMs, it.category, true, it.id))
            }
            state.noteAttachments.forEach {
                add(GalleryEntry(it.filePath, it.thumbnailPath, it.createdAtMs, "Note", false, it.id))
            }
        }.sortedByDescending { it.dateMs }
    }

    Scaffold(topBar = { NoteBookTopBar(title = "${s.galleryTitle} (${entries.size})", onBack = onBack) }) { pad ->
        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Filled.PhotoLibrary,
                    title = if (isBn) "কোনো রসিদ বা ছবি নেই" else "No saved receipt images yet",
                    subtitle = if (isBn) "আয়, ব্যয়, বাসা ভাড়া বা নোটে ছবি সংযুক্ত করলে তা এখানে দেখা যাবে।" else "Attach receipts when adding transactions, rent payments, or notes to view them here."
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(110.dp),
                modifier = Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(entries, key = { "${it.isTx}_${it.id}" }) { entry ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AsyncImage(
                            model = File(entry.thumbPath).takeIf { it.exists() } ?: File(entry.filePath),
                            contentDescription = entry.label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { zoomEntry = entry }
                        )
                        Text(
                            DateUtil.formatDate(entry.dateMs, "dd/MM/yyyy", isBn),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    zoomEntry?.let { e ->
        ImageZoomDialog(
            filePath = e.filePath,
            onRotate = { scope.launch { vm.storage.rotateImageFile(e.filePath, e.thumbPath) } },
            onDelete = if (e.isTx) {
                {
                    state.txAttachments.firstOrNull { it.id == e.id }?.let { att ->
                        scope.launch { vm.repo.deleteTransactionAttachment(att); zoomEntry = null }
                    }
                }
            } else null,
            onDismiss = { zoomEntry = null }
        )
    }
}
