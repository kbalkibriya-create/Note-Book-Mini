package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.DateUtil
import com.example.core.Money
import com.example.data.db.CurrencyEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TxType
import com.example.data.prefs.AppThemeMode
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.LocalFinanceColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteBookTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val isDark = LocalGlassSettings.current.themeMode != AppThemeMode.LIGHT
    TopAppBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("topbar_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = LocalStrings.current.back)
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = if (isDark) Color(0xFF0E1A30).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.58f),
            titleContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                Button(onClick = onAction, modifier = Modifier.testTag("empty_state_action")) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = LocalFinanceColors.current.expense)
            ) {
                Text(strings.delete, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
fun TransactionRowCard(
    tx: TransactionEntity,
    currency: CurrencyEntity?,
    useBengaliDigits: Boolean,
    isBengali: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fc = LocalFinanceColors.current
    val (accentColor, bgColor, icon, prefix) = when (tx.type) {
        TxType.INCOME -> Quad(fc.income, fc.incomeContainer, Icons.Filled.ArrowDownward, "+")
        TxType.EXPENSE -> Quad(fc.expense, fc.expenseContainer, Icons.Filled.ArrowUpward, "-")
        TxType.LOAN_GIVEN -> Quad(fc.warning, fc.warningContainer, Icons.Filled.CallMade, "-")
        TxType.LOAN_GIVEN_RETURN -> Quad(fc.income, fc.incomeContainer, Icons.Filled.CallReceived, "+")
        TxType.LOAN_BORROWED -> Quad(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, Icons.Filled.CallReceived, "+")
        TxType.LOAN_BORROWED_REPAY -> Quad(fc.expense, fc.expenseContainer, Icons.Filled.CallMade, "-")
        TxType.SAVINGS_DEPOSIT -> Quad(fc.gold, fc.goldContainer, Icons.Filled.Savings, "")
        TxType.SAVINGS_WITHDRAW -> Quad(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, Icons.Filled.Savings, "")
        else -> Quad(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, Icons.Filled.SwapHoriz, "")
    }
    val sym = currency?.symbol ?: tx.currencyCode
    val dec = currency?.decimalDigits ?: 2

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tx_row_${tx.id}"),
        cornerRadius = 18.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon3DBadge(
                icon = icon,
                topColor = accentColor.copy(alpha = 0.85f),
                bottomColor = accentColor,
                contentDescription = tx.type,
                size = 42.dp,
                iconSize = 20.dp,
                cornerRadius = 13.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.title.ifBlank { tx.categoryNameSnapshot.ifBlank { tx.type } },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        if (tx.categoryNameSnapshot.isNotBlank()) append(tx.categoryNameSnapshot).append(" • ")
                        append(DateUtil.formatDate(tx.dateMs, "dd MMM yyyy", isBengali))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$prefix${Money.format(tx.amountMinor, sym, dec, useBengaliDigits)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )
                if (tx.currencyCode != tx.baseCurrencyCode && tx.baseAmountMinor == null) {
                    Text(
                        text = if (isBengali) "রেট নেই" else "No rate",
                        style = MaterialTheme.typography.labelSmall,
                        color = fc.warning
                    )
                } else {
                    Text(
                        text = tx.paymentMethod,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun CategoryIcon(iconKey: String, tint: Color, size: Dp = 20.dp) {
    val icon = when (iconKey) {
        "work" -> Icons.Filled.Work
        "store" -> Icons.Filled.Storefront
        "laptop" -> Icons.Filled.Laptop
        "add_card" -> Icons.Filled.AddCard
        "home" -> Icons.Filled.Home
        "gift" -> Icons.Filled.CardGiftcard
        "trending_up" -> Icons.Filled.TrendingUp
        "shopping_cart" -> Icons.Filled.ShoppingCart
        "rice" -> Icons.Filled.Grain
        "eco" -> Icons.Filled.Eco
        "water" -> Icons.Filled.SetMeal
        "restaurant" -> Icons.Filled.Restaurant
        "oil" -> Icons.Filled.Opacity
        "bolt" -> Icons.Filled.Bolt
        "flame" -> Icons.Filled.LocalFireDepartment
        "water_drop" -> Icons.Filled.WaterDrop
        "wifi" -> Icons.Filled.Wifi
        "phone" -> Icons.Filled.Smartphone
        "bus" -> Icons.Filled.DirectionsBus
        "medical" -> Icons.Filled.LocalHospital
        "school" -> Icons.Filled.School
        "shirt" -> Icons.Filled.Checkroom
        "movie" -> Icons.Filled.Movie
        "bag" -> Icons.Filled.ShoppingBag
        "flight" -> Icons.Filled.Flight
        else -> Icons.Filled.Category
    }
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size))
}

@Composable
fun AttachmentThumbnailStrip(
    paths: List<String>,
    onImageClick: (String) -> Unit,
    onRemove: ((String) -> Unit)? = null
) {
    if (paths.isEmpty()) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(paths) { path ->
            Box(modifier = Modifier.size(78.dp)) {
                AsyncImage(
                    model = File(path),
                    contentDescription = "Receipt attachment",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onImageClick(path) }
                )
                if (onRemove != null) {
                    IconButton(
                        onClick = { onRemove(path) },
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .background(Color.Black.copy(alpha = 0.65f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImageZoomDialog(
    filePath: String,
    onRotate: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var reloadKey by remember { mutableIntStateOf(0) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AsyncImage(
                model = "${File(filePath).absolutePath}?v=$reloadKey".let { File(filePath) },
                contentDescription = "Full receipt preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val next = (scale * zoom).coerceIn(1f, 5f)
                            scale = next
                            if (next > 1f) {
                                offsetX += pan.x
                                offsetY += pan.y
                            } else {
                                offsetX = 0f; offsetY = 0f
                            }
                        }
                    }
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(12.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                }
                Row {
                    if (onRotate != null) {
                        IconButton(onClick = { onRotate(); reloadKey++ }) {
                            Icon(Icons.Filled.RotateRight, contentDescription = "Rotate", tint = Color.White)
                        }
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Color(0xFFFF6B6B))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerDialogSimple(
    initialMs: Long,
    onSelected: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMs)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let(onSelected)
                onDismiss()
            }) { Text(LocalStrings.current.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(LocalStrings.current.cancel) }
        }
    ) {
        DatePicker(state = state)
    }
}
