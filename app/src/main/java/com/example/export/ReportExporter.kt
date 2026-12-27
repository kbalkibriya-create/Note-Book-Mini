package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
 * Generates real offline PDF (with embedded official NoteBook Mini logo & Bengali StaticLayout text),
 * CSV, and TXT financial reports and opens the Android Share Sheet via FileProvider.
 */
class ReportExporter(
    private val context: Context,
    private val storage: StorageManager
) {

    suspend fun exportPdf(req: ReportExportRequest): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val pageWidth = 595 // A4 points
        val pageHeight = 842
        val margin = 36f
        val contentWidth = (pageWidth - margin * 2).toInt()

        var pageNumber = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = 32f

        val navyPaint = Paint().apply { color = Color.rgb(10, 46, 120); isAntiAlias = true }
        val goldPaint = Paint().apply { color = Color.rgb(245, 180, 0); isAntiAlias = true }
        val bgCard = Paint().apply { color = Color.rgb(242, 246, 255); isAntiAlias = true }
        val borderPaint = Paint().apply { color = Color.rgb(210, 220, 240); style = Paint.Style.STROKE; strokeWidth = 1f }
        val textDark = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(18, 28, 48); textSize = 11f }
        val textMuted = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(90, 105, 130); textSize = 9.5f }
        val textWhite = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 15f; isFakeBoldText = true }
        val textGold = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 213, 79); textSize = 10f }

        // Header Banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, navyPaint)
        canvas.drawRect(0f, 92f, pageWidth.toFloat(), 96f, goldPaint)

        runCatching {
            val logo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_notebook_mini)
            if (logo != null) {
                val dst = Rect(margin.toInt(), 18, (margin + 58).toInt(), 76)
                canvas.drawBitmap(logo, null, dst, null)
                logo.recycle()
            }
        }
        canvas.drawText("NoteBook Mini", margin + 70f, 40f, textWhite)
        drawTextBlock(canvas, req.reportTitle, margin + 70f, 46f, contentWidth - 70, textGold)
        val rangeLine = "${req.dateRangeLabel}  •  ${req.baseCurrency.code} (${req.baseCurrency.symbol})"
        drawTextBlock(canvas, rangeLine, margin + 70f, 64f, contentWidth - 70, TextPaint(textWhite).apply { textSize = 10f; isFakeBoldText = false })

        y = 114f

        // Summary Box
        val boxHeight = if (req.openingMinor != null) 78f else 62f
        canvas.drawRoundRect(margin, y, pageWidth - margin, y + boxHeight, 10f, 10f, bgCard)
        canvas.drawRoundRect(margin, y, pageWidth - margin, y + boxHeight, 10f, 10f, borderPaint)

        val fmt = { m: Long ->
            Money.format(m, req.baseCurrency.symbol, req.baseCurrency.decimalDigits, req.useBengaliDigits)
        }
        val colW = (pageWidth - margin * 2) / 3f
        val lblInc = if (req.isBengali) "মোট আয়" else "Total Income"
        val lblExp = if (req.isBengali) "মোট ব্যয়" else "Total Expense"
        val lblBal = if (req.isBengali) "ব্যালেন্স" else "Balance"
        val greenPaint = TextPaint(textDark).apply { color = Color.rgb(27, 127, 58); textSize = 12f; isFakeBoldText = true }
        val redPaint = TextPaint(textDark).apply { color = Color.rgb(198, 40, 40); textSize = 12f; isFakeBoldText = true }
        val bluePaint = TextPaint(textDark).apply { color = Color.rgb(13, 71, 161); textSize = 12f; isFakeBoldText = true }

        drawTextBlock(canvas, lblInc, margin + 12f, y + 12f, colW.toInt() - 16, textMuted)
        drawTextBlock(canvas, fmt(req.totalIncomeMinor), margin + 12f, y + 28f, colW.toInt() - 16, greenPaint)

        drawTextBlock(canvas, lblExp, margin + colW + 8f, y + 12f, colW.toInt() - 16, textMuted)
        drawTextBlock(canvas, fmt(req.totalExpenseMinor), margin + colW + 8f, y + 28f, colW.toInt() - 16, redPaint)

        drawTextBlock(canvas, lblBal, margin + colW * 2 + 8f, y + 12f, colW.toInt() - 16, textMuted)
        drawTextBlock(canvas, fmt(req.balanceMinor), margin + colW * 2 + 8f, y + 28f, colW.toInt() - 16, bluePaint)

        if (req.openingMinor != null) {
            val lblOp = if (req.isBengali) "পূর্ববর্তী মাসের ব্যালেন্স (Carry Forward): ${fmt(req.openingMinor)}" else "Opening Carry Forward: ${fmt(req.openingMinor)}"
            drawTextBlock(canvas, lblOp, margin + 12f, y + 52f, contentWidth - 24, textMuted)
        }
        y += boxHeight + 18f

        // Helper for page break
        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 40f) {
                drawFooter(canvas, pageWidth, pageHeight, pageNumber)
                doc.finishPage(page)
                pageNumber++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 36f
            }
        }

        // Category breakdown
        if (req.categoryBreakdown.isNotEmpty()) {
            val catTitle = if (req.isBengali) "খাতভিত্তিক বিশ্লেষণ" else "Category Breakdown"
            canvas.drawText(catTitle, margin, y + 12f, TextPaint(textDark).apply { textSize = 12.5f; isFakeBoldText = true })
            y += 22f
            for (c in req.categoryBreakdown.take(15)) {
                ensureSpace(22f)
                drawTextBlock(canvas, c.categoryName, margin, y, (contentWidth * 0.6).toInt(), textDark)
                drawTextBlock(canvas, fmt(c.amountMinor), margin + contentWidth * 0.62f, y, (contentWidth * 0.38).toInt(), TextPaint(textDark).apply { isFakeBoldText = true })
                y += 18f
            }
            y += 12f
        }

        // Transaction Details
        val txTitle = if (req.isBengali) "লেনদেনের বিবরণ (${req.transactions.size})" else "Transaction Details (${req.transactions.size})"
        ensureSpace(32f)
        canvas.drawText(txTitle, margin, y + 12f, TextPaint(textDark).apply { textSize = 12.5f; isFakeBoldText = true })
        y += 22f

        for (tx in req.transactions) {
            ensureSpace(28f)
            val txCur = req.currenciesByCode[tx.currencyCode] ?: req.baseCurrency
            val txAmt = Money.format(tx.amountMinor, txCur.symbol, txCur.decimalDigits, req.useBengaliDigits)
            val dt = DateUtil.formatDate(tx.dateMs, "dd/MM/yyyy", req.useBengaliDigits)
            val line = "$dt  •  ${tx.title} (${tx.categoryNameSnapshot.ifBlank { tx.type }})"
            drawTextBlock(canvas, line, margin, y, (contentWidth * 0.72).toInt(), textDark)
            val p = if (tx.type == "INCOME") greenPaint else if (tx.type == "EXPENSE") redPaint else bluePaint
            drawTextBlock(canvas, txAmt, margin + contentWidth * 0.73f, y, (contentWidth * 0.27).toInt(), TextPaint(p).apply { textSize = 10f })
            y += 19f
            canvas.drawLine(margin, y, pageWidth - margin, y, Paint().apply { color = Color.rgb(230, 234, 242); strokeWidth = 0.6f })
            y += 5f
        }

        drawFooter(canvas, pageWidth, pageHeight, pageNumber)
        doc.finishPage(page)

        val safeName = "NoteBookMini_${System.currentTimeMillis()}.pdf"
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

    private fun drawTextBlock(canvas: Canvas, text: String, x: Float, y: Float, width: Int, paint: TextPaint) {
        canvas.save()
        canvas.translate(x, y)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(2)
            .build()
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawFooter(canvas: Canvas, pageWidth: Int, pageHeight: Int, pageNumber: Int) {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.GRAY; textSize = 9f }
        canvas.drawText("NoteBook Mini  •  Offline Report  •  Page $pageNumber", 36f, pageHeight - 18f, p)
    }

    private fun csvEscape(s: String): String {
        val cleaned = s.replace("\"", "\"\"")
        return "\"$cleaned\""
    }
}
