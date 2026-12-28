package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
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
 * Bengali/English StaticLayout rendering, summary KPI cards, category breakdown progress bars,
 * bordered zebra-striped tables with repeated column headers across multi-page continuations,
 * and accurate "Page X of Y • HK IT LAB" footers. Also supports CSV and TXT export.
 */
class ReportExporter(
    private val context: Context,
    private val storage: StorageManager
) {

    private sealed class PageBlock(val height: Float) {
        object CategorySectionHeader : PageBlock(28f)
        data class CategoryRow(val item: CategoryBreakdown, val maxAmountMinor: Long, val totalAmountMinor: Long) : PageBlock(26f)
        object SpacerSmall : PageBlock(12f)
        object TxSectionHeader : PageBlock(28f)
        object TxTableHeader : PageBlock(22f)
        data class TxRow(val tx: TransactionEntity, val zebraIndex: Int) : PageBlock(26f)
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
        if (req.categoryBreakdown.isNotEmpty()) {
            blocks += PageBlock.CategorySectionHeader
            val topCats = req.categoryBreakdown.take(18)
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
        val firstPageStartY = if (req.openingMinor != null) 216f else 198f
        val pages = mutableListOf<MutableList<PageBlock>>()
        var curPage = mutableListOf<PageBlock>()
        var curY = firstPageStartY

        for (block in blocks) {
            val needed = when (block) {
                is PageBlock.TxSectionHeader -> block.height + 48f // keep header with table header + 1st row
                is PageBlock.CategorySectionHeader -> block.height + 26f
                else -> block.height
            }
            if (curY + needed > pageHeight - footerReserved && curPage.isNotEmpty()) {
                pages.add(curPage)
                curPage = mutableListOf()
                curY = contHeaderBottom
                // Repeat transaction column headers automatically on continuation pages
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
        val textMuted = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(88, 104, 130); textSize = 8.5f }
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

        // Column widths for A4 transaction table (total = contentWidth = 531f)
        val colDateW = 70f
        val colTitleW = 276f
        val colMethodW = 82f
        val colAmtW = contentWidth - colDateW - colTitleW - colMethodW // 103f

        val logoBitmap = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.logo_notebook_mini)
        }.getOrNull()

        val doc = PdfDocument()
        pages.forEachIndexed { pageIdx, pageBlocks ->
            val pageNum = pageIdx + 1
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            val canvas = page.canvas

            // Subtle white A4 background + outer frame line
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), whiteFill)

            var y: Float
            if (pageNum == 1) {
                // Corporate A4 Masthead (Royal Blue + Gold stripe)
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 98f, navyPaint)
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 20f, navyDeepPaint)
                canvas.drawRect(0f, 94f, pageWidth.toFloat(), 98f, goldPaint)

                canvas.drawText(
                    "NOTEBOOK MINI  •  OFFICIAL A4 FINANCIAL STATEMENT",
                    margin,
                    13.5f,
                    TextPaint(textWhiteSub).apply { textSize = 7.5f; letterSpacing = 0.08f }
                )
                val genLabel = if (req.isBengali) "তৈরি: $generatedStr" else "Generated: $generatedStr"
                drawRightText(canvas, genLabel, pageWidth - margin, 13.5f, TextPaint(textGold).apply { textSize = 7.5f })

                if (logoBitmap != null) {
                    val dst = Rect(margin.toInt(), 28, (margin + 56).toInt(), 84)
                    canvas.drawBitmap(logoBitmap, null, dst, null)
                }

                val titleX = if (logoBitmap != null) margin + 68f else margin
                canvas.drawText("NoteBook Mini", titleX, 49f, textWhiteTitle)
                drawTextBlock(canvas, req.reportTitle, titleX, 55f, (contentWidth - 68f).toInt(), textGold, 1)
                val subLine = "${req.dateRangeLabel}  •  ${req.baseCurrency.code} (${req.baseCurrency.symbol})  •  A4 Offline Statement"
                drawTextBlock(canvas, subLine, titleX, 72f, (contentWidth - 68f).toInt(), textWhiteSub, 1)

                // 3-Card Summary KPI Row
                y = 114f
                val gap = 10f
                val cardW = (contentWidth - gap * 2) / 3f
                val cardH = 58f

                // Income KPI
                val c1 = margin
                canvas.drawRoundRect(c1, y, c1 + cardW, y + cardH, 8f, 8f, cardFillInc)
                canvas.drawRoundRect(c1, y, c1 + cardW, y + cardH, 8f, 8f, cardBorderInc)
                drawTextBlock(canvas, if (req.isBengali) "মোট আয় (Total Income)" else "TOTAL INCOME", c1 + 10f, y + 10f, (cardW - 20f).toInt(), textMuted, 1)
                drawTextBlock(canvas, fmt(req.totalIncomeMinor), c1 + 10f, y + 29f, (cardW - 20f).toInt(), greenBold, 1)

                // Expense KPI
                val c2 = c1 + cardW + gap
                canvas.drawRoundRect(c2, y, c2 + cardW, y + cardH, 8f, 8f, cardFillExp)
                canvas.drawRoundRect(c2, y, c2 + cardW, y + cardH, 8f, 8f, cardBorderExp)
                drawTextBlock(canvas, if (req.isBengali) "মোট ব্যয় (Total Expense)" else "TOTAL EXPENSE", c2 + 10f, y + 10f, (cardW - 20f).toInt(), textMuted, 1)
                drawTextBlock(canvas, fmt(req.totalExpenseMinor), c2 + 10f, y + 29f, (cardW - 20f).toInt(), redBold, 1)

                // Net Balance KPI
                val c3 = c2 + cardW + gap
                canvas.drawRoundRect(c3, y, c3 + cardW, y + cardH, 8f, 8f, cardFillBal)
                canvas.drawRoundRect(c3, y, c3 + cardW, y + cardH, 8f, 8f, cardBorderBal)
                drawTextBlock(canvas, if (req.isBengali) "নিট ব্যালেন্স (Balance)" else "NET BALANCE", c3 + 10f, y + 10f, (cardW - 20f).toInt(), textMuted, 1)
                drawTextBlock(canvas, fmt(req.balanceMinor), c3 + 10f, y + 29f, (cardW - 20f).toInt(), blueBold, 1)

                y += cardH + 8f
                if (req.openingMinor != null) {
                    val stripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 248, 224) }
                    val stripBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(235, 198, 86); style = Paint.Style.STROKE; strokeWidth = 0.8f }
                    canvas.drawRoundRect(margin, y, pageWidth - margin, y + 20f, 5f, 5f, stripPaint)
                    canvas.drawRoundRect(margin, y, pageWidth - margin, y + 20f, 5f, 5f, stripBorder)
                    val opText = if (req.isBengali) "পূর্ববর্তী মাসের জের (Carry Forward): ${fmt(req.openingMinor)}"
                    else "Opening Carry Forward Balance: ${fmt(req.openingMinor)}"
                    drawTextBlock(canvas, opText, margin + 10f, y + 4f, (contentWidth - 20f).toInt(), textDarkBold, 1)
                    y += 28f
                } else {
                    y += 10f
                }
                y = firstPageStartY
            } else {
                // Compact continuation header strip on pages 2..N
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 36f, navyPaint)
                canvas.drawRect(0f, 34f, pageWidth.toFloat(), 36f, goldPaint)
                canvas.drawText("NoteBook Mini  •  ${req.reportTitle}", margin, 22f, TextPaint(textWhiteSub).apply { textSize = 9.5f; isFakeBoldText = true })
                drawRightText(canvas, req.dateRangeLabel, pageWidth - margin, 22f, TextPaint(textGold).apply { textSize = 8.5f })
                y = contHeaderBottom
            }

            // Render blocks
            for (block in pageBlocks) {
                when (block) {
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
                        val barW = contentWidth * 0.36f
                        val amtX = barX + barW + 10f

                        drawTextBlock(canvas, c.categoryName, margin, y + 4f, labelW.toInt(), textDark, 1)
                        canvas.drawRoundRect(barX, y + 8f, barX + barW, y + 15f, 4f, 4f, trackPaint)
                        canvas.drawRoundRect(barX, y + 8f, barX + barW * pctRatio, y + 15f, 4f, 4f, barFillPaint)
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

                        drawTextBlock(canvas, dt, margin + 6f, y + 7f, (colDateW - 8f).toInt(), TextPaint(textMuted).apply { textSize = 8.2f }, 1)
                        drawTextBlock(canvas, titleCat, margin + colDateW + 6f, y + 7f, (colTitleW - 10f).toInt(), TextPaint(textDark).apply { textSize = 8.6f }, 1)
                        drawTextBlock(canvas, tx.paymentMethod.ifBlank { "-" }, margin + colDateW + colTitleW + 6f, y + 7f, (colMethodW - 10f).toInt(), TextPaint(textMuted).apply { textSize = 8.1f }, 1)

                        val amtPaint = TextPaint(
                            when (tx.type) {
                                "INCOME" -> greenBold
                                "EXPENSE" -> redBold
                                else -> blueBold
                            }
                        ).apply { textSize = 8.9f }
                        drawRightText(canvas, "$prefix$txAmt", pageWidth - margin - 6f, y + 16f, amtPaint)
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
            val footerLeft = "NoteBook Mini v2.0.1  •  HK IT LAB  •  100% Offline A4 Report"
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

    private fun csvEscape(s: String): String {
        val cleaned = s.replace("\"", "\"\"")
        return "\"$cleaned\""
    }
}
