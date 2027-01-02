package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.R
import com.example.core.DateUtil
import com.example.core.Money
import com.example.core.StorageManager
import com.example.data.db.CurrencyEntity
import com.example.data.db.TransactionEntity
import com.example.domain.CategoryBreakdown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class ReportExportRequest(
    val reportTitle: String,
    val dateRangeLabel: String,
    val baseCurrency: CurrencyEntity,
    val openingMinor: Long? = null,
    val totalIncomeMinor: Long,
    val totalExpenseMinor: Long,
    val balanceMinor: Long,
    val categoryBreakdown: List<CategoryBreakdown> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val currenciesByCode: Map<String, CurrencyEntity> = emptyMap(),
    val isBengali: Boolean = true,
    val useBengaliDigits: Boolean = true
)

/**
 * Generates corporate-grade A4 (595 × 842 pt) offline PDF reports with embedded NoteBook Mini logo,
 * Bengali/English StaticLayout rendering, summary KPI cards, vector Income-vs-Expense bar chart
 * and Category Spending donut pie chart, category breakdown progress bars, zebra-striped multi-page
 * tables with repeated headers, and accurate "Page X of Y • HK IT LAB" footers.
 * Also supports direct SAF Save-to-Device, Android PrintManager printing, CSV, and TXT export.
 */
class ReportExporter(
    private val context: Context,
    private val storage: StorageManager
) {

    private sealed class PageBlock(val height: Float) {
        object ChartsStrip : PageBlock(136f)
        object CategorySectionHeader : PageBlock(28f)
        data class CategoryRow(val item: CategoryBreakdown, val maxAmountMinor: Long, val totalAmountMinor: Long) : PageBlock(25f)
        object SpacerSmall : PageBlock(10f)
        object TxSectionHeader : PageBlock(28f)
        object TxTableHeader : PageBlock(22f)
        data class TxRow(val tx: TransactionEntity, val zebraIndex: Int) : PageBlock(25f)
        object EmptyTxNotice : PageBlock(30f)
    }

    suspend fun exportPdf(req: ReportExportRequest): File = withContext(Dispatchers.IO) {
        val pageWidth = 595 // Standard ISO A4 width in PostScript points (72 DPI)
        val pageHeight = 842 // Standard ISO A4 height in PostScript points (72 DPI)
        val margin = 32f
        val contentWidth = pageWidth - margin * 2
        val footerReserved = 42f
        val contHeaderBottom = 56f

        val blocks = mutableListOf<PageBlock>()
        if (req.totalIncomeMinor > 0L || req.totalExpenseMinor > 0L || req.categoryBreakdown.isNotEmpty()) {
            blocks += PageBlock.ChartsStrip
            blocks += PageBlock.SpacerSmall
        }
        if (req.categoryBreakdown.isNotEmpty()) {
            blocks += PageBlock.CategorySectionHeader
            val topCats = req.categoryBreakdown.take(16)
            val maxAmt = topCats.maxOfOrNull { it.amountMinor }?.coerceAtLeast(1L) ?: 1L
            val totalAmt = req.categoryBreakdown.sumOf { it.amountMinor }.coerceAtLeast(1L)
            topCats.forEach { blocks += PageBlock.CategoryRow(it, maxAmt, totalAmt) }
            blocks += PageBlock.SpacerSmall
        }
        blocks += PageBlock.TxSectionHeader
        if (req.transactions.isEmpty()) {
            blocks += PageBlock.EmptyTxNotice
        } else {
            blocks += PageBlock.TxTableHeader
            req.transactions.forEachIndexed { idx, tx ->
                blocks += PageBlock.TxRow(tx, idx)
            }
        }

        // Pre-paginate deterministically so footers display accurate "Page X of Y"
        val firstPageStartY = if (req.openingMinor != null) 212f else 192f
        val pages = mutableListOf<MutableList<PageBlock>>()
        var curPage = mutableListOf<PageBlock>()
        var curY = firstPageStartY

        for (block in blocks) {
            val needed = when (block) {
                is PageBlock.TxSectionHeader -> block.height + 48f
                is PageBlock.CategorySectionHeader -> block.height + 26f
                else -> block.height
            }
            if (curY + needed > pageHeight - footerReserved && curPage.isNotEmpty()) {
                pages.add(curPage)
                curPage = mutableListOf()
                curY = contHeaderBottom
                if (block is PageBlock.TxRow) {
                    curPage.add(PageBlock.TxTableHeader)
                    curY += PageBlock.TxTableHeader.height
                }
            }
            curPage.add(block)
            curY += block.height
        }
        if (curPage.isNotEmpty() || pages.isEmpty()) {
            pages.add(curPage)
        }
        val totalPages = pages.size

        // Reusable Paints
        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(10, 46, 120) }
        val navyDeepPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(7, 29, 79) }
        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(245, 180, 0) }
        val cardFillInc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(232, 246, 238) }
        val cardFillExp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(253, 236, 236) }
        val cardFillBal = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(232, 240, 254) }
        val cardBgNeutral = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 255) }
        val cardBorderInc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(148, 214, 174); style = Paint.Style.STROKE; strokeWidth = 0.9f }
        val cardBorderExp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(240, 168, 168); style = Paint.Style.STROKE; strokeWidth = 0.9f }
        val cardBorderBal = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(162, 194, 244); style = Paint.Style.STROKE; strokeWidth = 0.9f }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(206, 216, 234); style = Paint.Style.STROKE; strokeWidth = 0.7f }
        val zebraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(246, 249, 254) }
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 244) }
        val barFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(21, 101, 192) }
        val tableHeaderBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 235, 252) }
        val whiteFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

        val textDark = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(18, 28, 48); textSize = 9.5f }
        val textDarkBold = TextPaint(textDark).apply { isFakeBoldText = true }
        val textMuted = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(88, 104, 130); textSize = 8.2f }
        val textWhiteTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 17f; isFakeBoldText = true }
        val textWhiteSub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(232, 240, 255); textSize = 9f }
        val textGold = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 215, 90); textSize = 10.5f; isFakeBoldText = true }
        val greenBold = TextPaint(textDark).apply { color = Color.rgb(20, 118, 52); textSize = 11.5f; isFakeBoldText = true }
        val redBold = TextPaint(textDark).apply { color = Color.rgb(190, 32, 32); textSize = 11.5f; isFakeBoldText = true }
        val blueBold = TextPaint(textDark).apply { color = Color.rgb(13, 71, 161); textSize = 11.5f; isFakeBoldText = true }

        val fmt = { m: Long ->
            Money.format(m, req.baseCurrency.symbol, req.baseCurrency.decimalDigits, req.useBengaliDigits)
        }
        val generatedStr = DateUtil.formatDate(System.currentTimeMillis(), "dd MMM yyyy", req.useBengaliDigits)

        val colDateW = 70f
        val colTitleW = 276f
        val colMethodW = 82f

        val logoBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.logo_notebook_mini)
        }.getOrNull()

        val doc = PdfDocument()
        pages.forEachIndexed { pageIdx, pageBlocks ->
            val pageNum = pageIdx + 1
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            val canvas = page.canvas

            canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), whiteFill)

            var y: Float
            if (pageNum == 1) {
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, navyPaint)
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 20f, navyDeepPaint)
                canvas.drawRect(0f, 92f, pageWidth.toFloat(), 96f, goldPaint)

                canvas.drawText(
                    "NOTEBOOK MINI  •  OFFICIAL A4 FINANCIAL STATEMENT",
                    margin,
                    13.5f,
                    TextPaint(textWhiteSub).apply { textSize = 7.5f; letterSpacing = 0.08f }
                )
                val genLabel = if (req.isBengali) "তৈরি: $generatedStr" else "Generated: $generatedStr"
                drawRightText(canvas, genLabel, pageWidth - margin, 13.5f, TextPaint(textGold).apply { textSize = 7.5f })

                if (logoBitmap != null) {
                    val dst = Rect(margin.toInt(), 27, (margin + 55).toInt(), 82)
                    canvas.drawBitmap(logoBitmap, null, dst, null)
                }

                val titleX = if (logoBitmap != null) margin + 67f else margin
                canvas.drawText("NoteBook Mini", titleX, 48f, textWhiteTitle)
                drawTextBlock(canvas, req.reportTitle, titleX, 54f, (contentWidth - 68f).toInt(), textGold, 1)
                val subLine = "${req.dateRangeLabel}  •  ${req.baseCurrency.code} (${req.baseCurrency.symbol})  •  A4 Offline Statement"
                drawTextBlock(canvas, subLine, titleX, 71f, (contentWidth - 68f).toInt(), textWhiteSub, 1)

                // 3-Card Summary KPI Row
                y = 110f
                val gap = 10f
                val cardW = (contentWidth - gap * 2) / 3f
                val cardH = 56f

                val c1 = margin
                canvas.drawRoundRect(c1, y, c1 + cardW, y + cardH, 8f, 8f, cardFillInc)
                canvas.drawRoundRect(c1, y, c1 + cardW, y + cardH, 8f, 8f, cardBorderInc)
                drawTextBlock(canvas, if (req.isBengali) "মোট আয় (Total Income)" else "TOTAL INCOME", c1 + 10f, y + 10f, (cardW - 20f).toInt(), textMuted, 1)
                drawTextBlock(canvas, fmt(req.totalIncomeMinor), c1 + 10f, y + 28f, (cardW - 20f).toInt(), greenBold, 1)

                val c2 = c1 + cardW + gap
                canvas.drawRoundRect(c2, y, c2 + cardW, y + cardH, 8f, 8f, cardFillExp)
                canvas.drawRoundRect(c2, y, c2 + cardW, y + cardH, 8f, 8f, cardBorderExp)
                drawTextBlock(canvas, if (req.isBengali) "মোট ব্যয় (Total Expense)" else "TOTAL EXPENSE", c2 + 10f, y + 10f, (cardW - 20f).toInt(), textMuted, 1)
                drawTextBlock(canvas, fmt(req.totalExpenseMinor), c2 + 10f, y + 28f, (cardW - 20f).toInt(), redBold, 1)

                val c3 = c2 + cardW + gap
                canvas.drawRoundRect(c3, y, c3 + cardW, y + cardH, 8f, 8f, cardFillBal)
                canvas.drawRoundRect(c3, y, c3 + cardW, y + cardH, 8f, 8f, cardBorderBal)
                drawTextBlock(canvas, if (req.isBengali) "নিট ব্যালেন্স (Balance)" else "NET BALANCE", c3 + 10f, y + 10f, (cardW - 20f).toInt(), textMuted, 1)
                drawTextBlock(canvas, fmt(req.balanceMinor), c3 + 10f, y + 28f, (cardW - 20f).toInt(), blueBold, 1)

                y += cardH + 8f
                if (req.openingMinor != null) {
                    val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 248, 224) }
                    val stripBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(235, 198, 86); style = Paint.Style.STROKE; strokeWidth = 0.8f }
                    canvas.drawRoundRect(margin, y, pageWidth - margin, y + 20f, 5f, 5f, stripPaint)
                    canvas.drawRoundRect(margin, y, pageWidth - margin, y + 20f, 5f, 5f, stripBorder)
                    val opText = if (req.isBengali) "পূর্ববর্তী মাসের জের (Carry Forward): ${fmt(req.openingMinor)}"
                    else "Opening Carry Forward Balance: ${fmt(req.openingMinor)}"
                    drawTextBlock(canvas, opText, margin + 10f, y + 4f, (contentWidth - 20f).toInt(), textDarkBold, 1)
                }
                y = firstPageStartY
            } else {
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 36f, navyPaint)
                canvas.drawRect(0f, 34f, pageWidth.toFloat(), 36f, goldPaint)
                canvas.drawText("NoteBook Mini  •  ${req.reportTitle}", margin, 22f, TextPaint(textWhiteSub).apply { textSize = 9.5f; isFakeBoldText = true })
                drawRightText(canvas, req.dateRangeLabel, pageWidth - margin, 22f, TextPaint(textGold).apply { textSize = 8.5f })
                y = contHeaderBottom
            }

            // Render blocks
            for (block in pageBlocks) {
                when (block) {
                    PageBlock.ChartsStrip -> {
                        val gap = 10f
                        val halfW = (contentWidth - gap) / 2f
                        val boxH = block.height - 4f

                        // Left: Vector Income vs Expense Bar Chart Card
                        canvas.drawRoundRect(margin, y, margin + halfW, y + boxH, 8f, 8f, cardBgNeutral)
                        canvas.drawRoundRect(margin, y, margin + halfW, y + boxH, 8f, 8f, borderPaint)
                        drawTextBlock(
                            canvas,
                            if (req.isBengali) "আয় বনাম ব্যয় (Bar Chart)" else "Income vs Expense",
                            margin + 10f,
                            y + 8f,
                            (halfW - 20f).toInt(),
                            TextPaint(textDarkBold).apply { textSize = 9.2f },
                            1
                        )
                        val maxBar = maxOf(req.totalIncomeMinor, req.totalExpenseMinor, 1L).toFloat()
                        val chartTop = y + 30f
                        val chartBottom = y + boxH - 28f
                        val maxBarH = (chartBottom - chartTop).coerceAtLeast(20f)
                        val incH = (req.totalIncomeMinor / maxBar) * maxBarH
                        val expH = (req.totalExpenseMinor / maxBar) * maxBarH
                        val netPositive = (req.totalIncomeMinor - req.totalExpenseMinor).coerceAtLeast(0L)
                        val netH = (netPositive / maxBar) * maxBarH

                        val barW = 34f
                        val startX = margin + (halfW - (barW * 3 + 36f)) / 2f
                        // Baseline
                        canvas.drawLine(margin + 14f, chartBottom, margin + halfW - 14f, chartBottom, borderPaint)
                        // Income bar
                        canvas.drawRoundRect(startX, chartBottom - incH, startX + barW, chartBottom, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(22, 163, 74) })
                        drawCenteredText(canvas, if (req.isBengali) "আয়" else "Inc", startX + barW / 2f, chartBottom + 12f, textMuted)
                        // Expense bar
                        val bx2 = startX + barW + 18f
                        canvas.drawRoundRect(bx2, chartBottom - expH, bx2 + barW, chartBottom, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(220, 38, 38) })
                        drawCenteredText(canvas, if (req.isBengali) "ব্যয়" else "Exp", bx2 + barW / 2f, chartBottom + 12f, textMuted)
                        // Net bar
                        val bx3 = bx2 + barW + 18f
                        canvas.drawRoundRect(bx3, chartBottom - netH, bx3 + barW, chartBottom, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(21, 101, 192) })
                        drawCenteredText(canvas, if (req.isBengali) "উদ্বৃত্ত" else "Net", bx3 + barW / 2f, chartBottom + 12f, textMuted)

                        // Savings rate note
                        val savPct = if (req.totalIncomeMinor > 0L) {
                            (((req.totalIncomeMinor - req.totalExpenseMinor) * 100L) / req.totalIncomeMinor).toInt()
                        } else 0
                        val savLabel = if (req.isBengali) "সঞ্চয় হার: $savPct%" else "Savings rate: $savPct%"
                        drawCenteredText(canvas, savLabel, margin + halfW / 2f, chartBottom + 23f, TextPaint(textDarkBold).apply { textSize = 7.6f; color = Color.rgb(10, 46, 120) })

                        // Right: Vector Category Donut Pie Chart Card
                        val rx = margin + halfW + gap
                        canvas.drawRoundRect(rx, y, rx + halfW, y + boxH, 8f, 8f, cardBgNeutral)
                        canvas.drawRoundRect(rx, y, rx + halfW, y + boxH, 8f, 8f, borderPaint)
                        drawTextBlock(
                            canvas,
                            if (req.isBengali) "খাতভিত্তিক ব্যয় (Pie Chart)" else "Spending Breakdown",
                            rx + 10f,
                            y + 8f,
                            (halfW - 20f).toInt(),
                            TextPaint(textDarkBold).apply { textSize = 9.2f },
                            1
                        )
                        val pieItems = req.categoryBreakdown.take(6)
                        val pieTotal = pieItems.sumOf { it.amountMinor }
                        if (pieItems.isNotEmpty() && pieTotal > 0L) {
                            val cx = rx + 62f
                            val cy = y + boxH / 2f + 8f
                            val outerR = 40f
                            val oval = RectF(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
                            var startAngle = -90f
                            pieItems.forEach { cat ->
                                val sweep = ((cat.amountMinor.toFloat() / pieTotal.toFloat()) * 360f).coerceAtLeast(1f)
                                val slicePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cat.colorHex.toInt() }
                                canvas.drawArc(oval, startAngle, sweep, true, slicePaint)
                                startAngle += sweep
                            }
                            canvas.drawCircle(cx, cy, 20f, cardBgNeutral)

                            // Compact Legend beside donut
                            var ly = y + 31f
                            val legendX = rx + 112f
                            val legendMaxW = (halfW - 120f).toInt()
                            pieItems.forEach { cat ->
                                val pct = ((cat.amountMinor * 100L) / pieTotal).toInt()
                                canvas.drawCircle(legendX + 3.5f, ly + 5f, 3.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cat.colorHex.toInt() })
                                drawTextBlock(canvas, "${cat.categoryName} ($pct%)", legendX + 11f, ly, legendMaxW - 12, TextPaint(textDark).apply { textSize = 7.4f }, 1)
                                ly += 14.5f
                            }
                        } else {
                            drawCenteredText(
                                canvas,
                                if (req.isBengali) "খাতভিত্তিক ডেটা নেই" else "No category data",
                                rx + halfW / 2f,
                                y + boxH / 2f + 10f,
                                textMuted
                            )
                        }

                        y += block.height
                    }

                    PageBlock.CategorySectionHeader -> {
                        canvas.drawRect(margin, y + 4f, margin + 4f, y + 18f, goldPaint)
                        val title = if (req.isBengali) "খাতভিত্তিক বিশ্লেষণ (Category Breakdown)" else "Category Breakdown"
                        drawTextBlock(canvas, title, margin + 10f, y + 3f, (contentWidth - 10f).toInt(), TextPaint(textDarkBold).apply { textSize = 11f }, 1)
                        y += block.height
                    }

                    is PageBlock.CategoryRow -> {
                        val c = block.item
                        val pctRatio = (c.amountMinor.toFloat() / block.maxAmountMinor.toFloat()).coerceIn(0f, 1f)
                        val pctInt = ((c.amountMinor * 100L) / block.totalAmountMinor).toInt().coerceIn(0, 100)
                        val labelW = contentWidth * 0.36f
                        val barX = margin + labelW + 8f
                        val barW = contentWidth * 0.34f
                        val amtX = barX + barW + 10f

                        drawTextBlock(canvas, c.categoryName, margin, y + 4f, labelW.toInt(), textDark, 1)
                        canvas.drawRoundRect(barX, y + 8f, barX + barW, y + 15f, 4f, 4f, trackPaint)
                        canvas.drawRoundRect(barX, y + 8f, barX + barW * pctRatio, y + 15f, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.colorHex.toInt() })
                        drawTextBlock(canvas, "${fmt(c.amountMinor)} ($pctInt%)", amtX, y + 4f, (pageWidth - margin - amtX).toInt(), textDarkBold, 1)
                        canvas.drawLine(margin, y + block.height - 2f, pageWidth - margin, y + block.height - 2f, Paint().apply { color = Color.rgb(235, 239, 246); strokeWidth = 0.5f })
                        y += block.height
                    }

                    PageBlock.SpacerSmall -> y += block.height

                    PageBlock.TxSectionHeader -> {
                        canvas.drawRect(margin, y + 4f, margin + 4f, y + 18f, navyPaint)
                        val txLabel = if (req.isBengali) "লেনদেনের বিবরণ (${req.transactions.size})" else "Transaction Ledger (${req.transactions.size})"
                        drawTextBlock(canvas, txLabel, margin + 10f, y + 3f, (contentWidth - 10f).toInt(), TextPaint(textDarkBold).apply { textSize = 11f }, 1)
                        y += block.height
                    }

                    PageBlock.TxTableHeader -> {
                        canvas.drawRect(margin, y, pageWidth - margin, y + block.height, tableHeaderBg)
                        canvas.drawRect(margin, y, pageWidth - margin, y + block.height, borderPaint)
                        val hdrPaint = TextPaint(textDarkBold).apply { textSize = 8.5f; color = Color.rgb(10, 46, 120) }
                        drawTextBlock(canvas, if (req.isBengali) "তারিখ" else "DATE", margin + 6f, y + 6f, (colDateW - 8f).toInt(), hdrPaint, 1)
                        drawTextBlock(canvas, if (req.isBengali) "বিবরণ ও খাত" else "TITLE / CATEGORY", margin + colDateW + 6f, y + 6f, (colTitleW - 10f).toInt(), hdrPaint, 1)
                        drawTextBlock(canvas, if (req.isBengali) "মাধ্যম" else "METHOD", margin + colDateW + colTitleW + 6f, y + 6f, (colMethodW - 10f).toInt(), hdrPaint, 1)
                        drawRightText(canvas, if (req.isBengali) "পরিমাণ" else "AMOUNT", pageWidth - margin - 6f, y + 14.5f, hdrPaint)
                        y += block.height
                    }

                    is PageBlock.TxRow -> {
                        val tx = block.tx
                        if (block.zebraIndex % 2 == 1) {
                            canvas.drawRect(margin, y, pageWidth - margin, y + block.height, zebraPaint)
                        }
                        canvas.drawRect(margin, y, pageWidth - margin, y + block.height, borderPaint)

                        val txCur = req.currenciesByCode[tx.currencyCode] ?: req.baseCurrency
                        val txAmt = Money.format(tx.amountMinor, txCur.symbol, txCur.decimalDigits, req.useBengaliDigits)
                        val prefix = if (tx.type == "INCOME") "+ " else if (tx.type == "EXPENSE") "- " else ""
                        val dt = DateUtil.formatDate(tx.dateMs, "dd/MM/yyyy", req.useBengaliDigits)
                        val titleCat = if (tx.categoryNameSnapshot.isNotBlank()) "${tx.title} • ${tx.categoryNameSnapshot}" else tx.title

                        drawTextBlock(canvas, dt, margin + 6f, y + 6.5f, (colDateW - 8f).toInt(), TextPaint(textMuted).apply { textSize = 8.1f }, 1)
                        drawTextBlock(canvas, titleCat, margin + colDateW + 6f, y + 6.5f, (colTitleW - 10f).toInt(), TextPaint(textDark).apply { textSize = 8.5f }, 1)
                        drawTextBlock(canvas, tx.paymentMethod.ifBlank { "-" }, margin + colDateW + colTitleW + 6f, y + 6.5f, (colMethodW - 10f).toInt(), TextPaint(textMuted).apply { textSize = 8f }, 1)

                        val amtPaint = TextPaint(
                            when (tx.type) {
                                "INCOME" -> greenBold
                                "EXPENSE" -> redBold
                                else -> blueBold
                            }
                        ).apply { textSize = 8.8f }
                        drawRightText(canvas, "$prefix$txAmt", pageWidth - margin - 6f, y + 15.5f, amtPaint)
                        y += block.height
                    }

                    PageBlock.EmptyTxNotice -> {
                        val emptyTxt = if (req.isBengali) "এই সময়সীমায় কোনো লেনদেন পাওয়া যায়নি।" else "No transactions recorded for this period."
                        drawTextBlock(canvas, emptyTxt, margin + 8f, y + 8f, contentWidth.toInt(), textMuted, 1)
                        y += block.height
                    }
                }
            }

            // Corporate A4 Footer
            canvas.drawLine(margin, pageHeight - 30f, pageWidth - margin, pageHeight - 30f, borderPaint)
            val footerLeft = "NoteBook Mini v2.0.1  •  HK IT LAB  •  A4 Offline Report"
            canvas.drawText(footerLeft, margin, pageHeight - 16f, TextPaint(textMuted).apply { textSize = 7.8f })
            drawRightText(
                canvas,
                "Page $pageNum of $totalPages",
                pageWidth - margin,
                pageHeight - 16f,
                TextPaint(textDarkBold).apply { textSize = 8f; color = Color.rgb(10, 46, 120) }
            )

            doc.finishPage(page)
        }
        logoBitmap?.recycle()

        val safeName = "NoteBookMini_A4_${System.currentTimeMillis()}.pdf"
        val outFile = storage.getExportFile(safeName)
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }

    /**
     * Writes the formatted A4 PDF directly to a user-selected SAF destination Uri for offline backup.
     */
    suspend fun savePdfToUri(req: ReportExportRequest, targetUri: Uri): Boolean = withContext(Dispatchers.IO) {
        val tempFile = exportPdf(req)
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            FileInputStream(tempFile).use { input ->
                input.copyTo(out)
            }
            true
        } ?: false
    }

    /**
     * Opens the native Android PrintManager preview dialog so users can print or Save as PDF offline.
     */
    fun printPdf(activityContext: Context, pdfFile: File, jobName: String) {
        val printManager = activityContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination?.fileDescriptor ?: return).use { output ->
                            input.copyTo(output)
                        }
                    }
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onWriteCancelled()
                    } else {
                        callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    }
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        val attributes = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .build()
        printManager.print(jobName, adapter, attributes)
    }

    suspend fun exportCsv(req: ReportExportRequest): File = withContext(Dispatchers.IO) {
        val sb = StringBuilder()
        sb.appendLine("Date,Type,Title,Category,Amount,Currency,BaseCurrency,RateSnapshot,BaseAmount,PaymentMethod,Description,Tags")
        for (tx in req.transactions) {
            val cur = req.currenciesByCode[tx.currencyCode] ?: req.baseCurrency
            val major = Money.formatInputString(tx.amountMinor, cur.decimalDigits)
            val baseMajor = tx.baseAmountMinor?.let {
                val bDec = req.currenciesByCode[tx.baseCurrencyCode]?.decimalDigits ?: 2
                Money.formatInputString(it, bDec)
            } ?: ""
            sb.appendLine(
                listOf(
                    DateUtil.formatDate(tx.dateMs, "yyyy-MM-dd", false),
                    tx.type,
                    csvEscape(tx.title),
                    csvEscape(tx.categoryNameSnapshot),
                    major,
                    tx.currencyCode,
                    tx.baseCurrencyCode,
                    tx.rateSnapshotDecimal ?: "",
                    baseMajor,
                    csvEscape(tx.paymentMethod),
                    csvEscape(tx.description),
                    csvEscape(tx.tags)
                ).joinToString(",")
            )
        }
        val outFile = storage.getExportFile("NoteBookMini_${System.currentTimeMillis()}.csv")
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        outFile
    }

    suspend fun exportTxt(req: ReportExportRequest): File = withContext(Dispatchers.IO) {
        val fmt = { m: Long -> Money.format(m, req.baseCurrency.symbol, req.baseCurrency.decimalDigits, req.useBengaliDigits) }
        val sb = StringBuilder()
        sb.appendLine("=========================================")
        sb.appendLine("NoteBook Mini - ${req.reportTitle}")
        sb.appendLine("${req.dateRangeLabel} | ${req.baseCurrency.code}")
        sb.appendLine("=========================================")
        req.openingMinor?.let { sb.appendLine("Opening Balance: ${fmt(it)}") }
        sb.appendLine("Total Income   : ${fmt(req.totalIncomeMinor)}")
        sb.appendLine("Total Expense  : ${fmt(req.totalExpenseMinor)}")
        sb.appendLine("Balance        : ${fmt(req.balanceMinor)}")
        sb.appendLine("-----------------------------------------")
        for (tx in req.transactions) {
            val cur = req.currenciesByCode[tx.currencyCode] ?: req.baseCurrency
            sb.appendLine("${DateUtil.formatDate(tx.dateMs, "yyyy-MM-dd", false)} | ${tx.type} | ${tx.title} | ${Money.format(tx.amountMinor, cur.symbol, cur.decimalDigits, false)}")
        }
        val outFile = storage.getExportFile("NoteBookMini_${System.currentTimeMillis()}.txt")
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        outFile
    }

    fun shareFile(file: File, mimeType: String) {
        val uri = storage.getShareUri(file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, "Share Report").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun drawTextBlock(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Int,
        paint: TextPaint,
        maxLines: Int = 2
    ) {
        canvas.save()
        canvas.translate(x, y)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(maxLines)
            .build()
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawRightText(canvas: Canvas, text: String, rightX: Float, baselineY: Float, paint: TextPaint) {
        val w = paint.measureText(text)
        canvas.drawText(text, rightX - w, baselineY, paint)
    }

    private fun drawCenteredText(canvas: Canvas, text: String, centerX: Float, baselineY: Float, paint: TextPaint) {
        val w = paint.measureText(text)
        canvas.drawText(text, centerX - w / 2f, baselineY, paint)
    }

    private fun csvEscape(s: String): String {
        val cleaned = s.replace("\"", "\"\"")
        return "\"$cleaned\""
    }
}
