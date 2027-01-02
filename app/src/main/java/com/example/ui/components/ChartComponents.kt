package com.example.ui.components

import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.DateUtil
import com.example.core.Money
import com.example.domain.CategoryBreakdown
import com.example.domain.MonthlySummary
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.LocalFinanceColors
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.components.MarkerView
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.PercentFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.listener.OnChartValueSelectedListener
import com.github.mikephil.charting.utils.MPPointF
import kotlin.math.abs
import kotlin.math.pow

/**
 * Modern interactive MPAndroidChart grouped BarChart for Monthly Income vs Expense.
 * Uses dashed horizontal gridlines, theme-synced colors, rounded pill marker tooltip,
 * and live real-time dataset refresh whenever transactions change.
 */
@Composable
fun MonthlyIncomeExpenseBarChart(
    months: List<MonthlySummary>,
    currencySymbol: String,
    decimals: Int,
    modifier: Modifier = Modifier,
    showValues: Boolean = false,
    useBengaliDigits: Boolean = false
) {
    val strings = LocalStrings.current
    val fc = LocalFinanceColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface.toArgb()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f).toArgb()
    val incomeColor = fc.income.toArgb()
    val expenseColor = fc.expense.toArgb()
    val goldBorder = GoldAccent.toArgb()

    val hasAny = months.any { it.incomeMinor > 0L || it.expenseMinor > 0L }
    if (!hasAny) {
        EmptyChartPlaceholder(modifier = modifier.height(210.dp))
        return
    }

    val divisor = 10.0.pow(decimals.coerceIn(0, 6))
    val labels = months.map { DateUtil.shortMonthName(it.month, strings.isBn) }
    val compactFormatter = CompactAxisFormatter(useBengaliDigits)

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(250.dp),
        factory = { ctx ->
            BarChart(ctx).apply {
                description.isEnabled = false
                setDrawGridBackground(false)
                setDrawBarShadow(false)
                setDrawValueAboveBar(true)
                setPinchZoom(false)
                isDoubleTapToZoomEnabled = false
                setScaleEnabled(true)
                extraBottomOffset = 8f
                extraTopOffset = 10f
                legend.apply {
                    isEnabled = true
                    verticalAlignment = Legend.LegendVerticalAlignment.TOP
                    horizontalAlignment = Legend.LegendHorizontalAlignment.RIGHT
                    form = Legend.LegendForm.CIRCLE
                    formSize = 8.5f
                    xEntrySpace = 14f
                    textSize = 11f
                }
                xAxis.apply {
                    position = XAxis.XAxisPosition.BOTTOM
                    setDrawGridLines(false)
                    setDrawAxisLine(false)
                    granularity = 1f
                    setCenterAxisLabels(true)
                    textSize = 10.5f
                }
                axisRight.isEnabled = false
                axisLeft.apply {
                    axisMinimum = 0f
                    setDrawAxisLine(false)
                    enableGridDashedLine(10f, 8f, 0f)
                    textSize = 10f
                }
                animateY(550)
            }
        },
        update = { chart ->
            chart.legend.textColor = onSurface
            chart.xAxis.textColor = muted
            chart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            chart.xAxis.labelCount = labels.size.coerceAtMost(12)
            chart.axisLeft.textColor = muted
            chart.axisLeft.gridColor = grid
            chart.axisLeft.valueFormatter = compactFormatter

            val incEntries = months.mapIndexed { i, m -> BarEntry(i.toFloat(), (m.incomeMinor / divisor).toFloat()) }
            val expEntries = months.mapIndexed { i, m -> BarEntry(i.toFloat(), (m.expenseMinor / divisor).toFloat()) }

            val incLabel = if (strings.isBn) "আয়" else "Income"
            val expLabel = if (strings.isBn) "ব্যয়" else "Expense"

            val incSet = BarDataSet(incEntries, incLabel).apply {
                color = incomeColor
                highLightColor = goldBorder
                highLightAlpha = 90
                setDrawValues(showValues)
                valueTextColor = incomeColor
                valueTextSize = 8.5f
                valueFormatter = compactFormatter
            }
            val expSet = BarDataSet(expEntries, expLabel).apply {
                color = expenseColor
                highLightColor = goldBorder
                highLightAlpha = 90
                setDrawValues(showValues)
                valueTextColor = expenseColor
                valueTextSize = 8.5f
                valueFormatter = compactFormatter
            }

            val groupSpace = 0.26f
            val barSpace = 0.05f
            val barWidth = 0.32f
            val data = BarData(incSet, expSet).apply {
                this.barWidth = barWidth
            }
            chart.data = data
            chart.xAxis.axisMinimum = 0f
            chart.xAxis.axisMaximum = months.size.toFloat()
            chart.groupBars(0f, groupSpace, barSpace)
            chart.setFitBars(true)
            chart.marker = PillValueMarker(
                context = chart.context,
                unit = currencySymbol,
                bgColor = fc.navyDeep.toArgb(),
                borderColor = goldBorder,
                useBengaliDigits = useBengaliDigits
            )
            chart.data?.notifyDataChanged()
            chart.notifyDataSetChanged()
            chart.invalidate()
        }
    )
}

/**
 * Focused single-month MPAndroidChart BarChart comparing Income, Expense, and Net Balance.
 */
@Composable
fun SingleMonthIncomeExpenseBarChart(
    incomeMinor: Long,
    expenseMinor: Long,
    currencySymbol: String,
    decimals: Int,
    modifier: Modifier = Modifier,
    useBengaliDigits: Boolean = false
) {
    val strings = LocalStrings.current
    val fc = LocalFinanceColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface.toArgb()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f).toArgb()
    val incomeColor = fc.income.toArgb()
    val expenseColor = fc.expense.toArgb()
    val netColor = MaterialTheme.colorScheme.primary.toArgb()
    val goldBorder = GoldAccent.toArgb()

    if (incomeMinor <= 0L && expenseMinor <= 0L) {
        EmptyChartPlaceholder(modifier = modifier.height(210.dp))
        return
    }

    val divisor = 10.0.pow(decimals.coerceIn(0, 6))
    val netMinor = (incomeMinor - expenseMinor).coerceAtLeast(0L)
    val labels = if (strings.isBn) listOf("মোট আয়", "মোট ব্যয়", "উদ্বৃত্ত") else listOf("Income", "Expense", "Net")
    val compactFormatter = CompactAxisFormatter(useBengaliDigits)

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(235.dp),
        factory = { ctx ->
            BarChart(ctx).apply {
                description.isEnabled = false
                setDrawGridBackground(false)
                setDrawBarShadow(false)
                setDrawValueAboveBar(true)
                setPinchZoom(false)
                setScaleEnabled(false)
                legend.isEnabled = false
                extraTopOffset = 12f
                extraBottomOffset = 6f
                xAxis.apply {
                    position = XAxis.XAxisPosition.BOTTOM
                    setDrawGridLines(false)
                    setDrawAxisLine(false)
                    granularity = 1f
                    textSize = 11f
                }
                axisRight.isEnabled = false
                axisLeft.apply {
                    axisMinimum = 0f
                    setDrawAxisLine(false)
                    enableGridDashedLine(10f, 8f, 0f)
                    textSize = 10f
                }
                animateY(550)
            }
        },
        update = { chart ->
            chart.xAxis.textColor = onSurface
            chart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            chart.xAxis.labelCount = 3
            chart.axisLeft.textColor = muted
            chart.axisLeft.gridColor = grid
            chart.axisLeft.valueFormatter = compactFormatter

            val entries = listOf(
                BarEntry(0f, (incomeMinor / divisor).toFloat()),
                BarEntry(1f, (expenseMinor / divisor).toFloat()),
                BarEntry(2f, (netMinor / divisor).toFloat())
            )
            val set = BarDataSet(entries, "").apply {
                colors = listOf(incomeColor, expenseColor, netColor)
                highLightColor = goldBorder
                setDrawValues(true)
                valueTextColor = onSurface
                valueTextSize = 10.5f
                valueFormatter = compactFormatter
            }
            chart.data = BarData(set).apply { barWidth = 0.52f }
            chart.setFitBars(true)
            chart.marker = PillValueMarker(
                context = chart.context,
                unit = currencySymbol,
                bgColor = fc.navyDeep.toArgb(),
                borderColor = goldBorder,
                useBengaliDigits = useBengaliDigits
            )
            chart.data?.notifyDataChanged()
            chart.notifyDataSetChanged()
            chart.invalidate()
        }
    )
}

/**
 * Modern glossy Cubic-Bezier LineChart with vertical gradient fill and hollow glowing dots.
 */
@Composable
fun TrendLineChart(
    months: List<MonthlySummary>,
    currencySymbol: String,
    decimals: Int,
    plotIncome: Boolean = true,
    useBengaliDigits: Boolean = false,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val fc = LocalFinanceColors.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f).toArgb()
    val surfaceColor = MaterialTheme.colorScheme.surface.toArgb()
    val lineColor = if (plotIncome) fc.income.toArgb() else fc.gold.toArgb()
    val fillTop = if (plotIncome) fc.income.copy(alpha = 0.42f).toArgb() else fc.gold.copy(alpha = 0.44f).toArgb()
    val goldBorder = GoldAccent.toArgb()

    val hasAny = months.any { if (plotIncome) it.incomeMinor > 0L else it.closingBalanceMinor != 0L }
    if (!hasAny) {
        EmptyChartPlaceholder(modifier = modifier.height(195.dp))
        return
    }
    val divisor = 10.0.pow(decimals.coerceIn(0, 6))
    val labels = months.map { DateUtil.shortMonthName(it.month, strings.isBn) }
    val compactFormatter = CompactAxisFormatter(useBengaliDigits)

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(215.dp),
        factory = { ctx ->
            LineChart(ctx).apply {
                description.isEnabled = false
                setTouchEnabled(true)
                isDragEnabled = true
                setPinchZoom(false)
                legend.isEnabled = false
                axisRight.isEnabled = false
                extraTopOffset = 10f
                extraBottomOffset = 6f
                xAxis.apply {
                    position = XAxis.XAxisPosition.BOTTOM
                    setDrawGridLines(false)
                    setDrawAxisLine(false)
                    granularity = 1f
                    textSize = 10.5f
                }
                axisLeft.apply {
                    setDrawAxisLine(false)
                    enableGridDashedLine(10f, 8f, 0f)
                    textSize = 10f
                }
                animateX(550)
            }
        },
        update = { chart ->
            chart.xAxis.textColor = muted
            chart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            chart.axisLeft.textColor = muted
            chart.axisLeft.gridColor = grid
            chart.axisLeft.valueFormatter = compactFormatter
            val entries = months.mapIndexed { i, m ->
                val raw = if (plotIncome) m.incomeMinor else m.closingBalanceMinor
                Entry(i.toFloat(), (raw / divisor).toFloat())
            }
            val set = LineDataSet(entries, "").apply {
                color = lineColor
                lineWidth = 3.0f
                setCircleColor(lineColor)
                circleRadius = 5f
                circleHoleRadius = 2.6f
                circleHoleColor = surfaceColor
                setDrawCircleHole(true)
                mode = LineDataSet.Mode.CUBIC_BEZIER
                cubicIntensity = 0.22f
                setDrawFilled(true)
                fillDrawable = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(fillTop, AndroidColor.TRANSPARENT)
                )
                highLightColor = goldBorder
                highlightLineWidth = 1.4f
                enableDashedHighlightLine(8f, 6f, 0f)
                setDrawValues(false)
            }
            chart.data = LineData(set)
            chart.marker = PillValueMarker(
                context = chart.context,
                unit = currencySymbol,
                bgColor = fc.navyDeep.toArgb(),
                borderColor = goldBorder,
                useBengaliDigits = useBengaliDigits
            )
            chart.data?.notifyDataChanged()
            chart.notifyDataSetChanged()
            chart.invalidate()
        }
    )
}

/**
 * Sleek interactive MPAndroidChart Donut PieChart for Category-wise Expense / Income breakdown.
 */
@Composable
fun CategoryPieChart(
    items: List<CategoryBreakdown>,
    currencySymbol: String,
    decimals: Int,
    useBengaliDigits: Boolean,
    centerLabel: String,
    modifier: Modifier = Modifier,
    onSliceSelected: ((CategoryBreakdown?) -> Unit)? = null
) {
    val fc = LocalFinanceColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface.toArgb()
    val surface = MaterialTheme.colorScheme.surface.toArgb()
    val goldBorder = GoldAccent.toArgb()
    val totalMinor = items.fold(0L) { acc, c -> Money.safeAdd(acc, c.amountMinor) }

    if (items.isEmpty() || totalMinor <= 0L) {
        EmptyChartPlaceholder(modifier = modifier.height(210.dp))
        return
    }
    val divisor = 10.0.pow(decimals.coerceIn(0, 6))
    val topItems = items.take(8)

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(265.dp),
        factory = { ctx ->
            PieChart(ctx).apply {
                description.isEnabled = false
                isDrawHoleEnabled = true
                holeRadius = 58f
                transparentCircleRadius = 64f
                setTransparentCircleAlpha(85)
                setUsePercentValues(true)
                setDrawEntryLabels(false)
                setCenterTextSize(12.5f)
                setExtraOffsets(8f, 8f, 8f, 8f)
                legend.apply {
                    isEnabled = true
                    isWordWrapEnabled = true
                    verticalAlignment = Legend.LegendVerticalAlignment.BOTTOM
                    horizontalAlignment = Legend.LegendHorizontalAlignment.CENTER
                    orientation = Legend.LegendOrientation.HORIZONTAL
                    form = Legend.LegendForm.CIRCLE
                    formSize = 8.5f
                    xEntrySpace = 10f
                    yEntrySpace = 4f
                    textSize = 11f
                }
                animateY(600)
            }
        },
        update = { chart ->
            chart.setHoleColor(surface)
            chart.setTransparentCircleColor(onSurface)
            chart.setCenterTextColor(onSurface)
            chart.legend.textColor = onSurface
            chart.centerText = "$centerLabel\n${Money.format(totalMinor, currencySymbol, decimals, useBengaliDigits)}"

            val entries = topItems.map { PieEntry((it.amountMinor / divisor).toFloat(), it.categoryName, it) }
            val colors = topItems.map { it.colorHex.toInt() }
            val set = PieDataSet(entries, "").apply {
                this.colors = colors
                sliceSpace = 3f
                selectionShift = 8f
                setDrawValues(true)
                valueTextColor = AndroidColor.WHITE
                valueTextSize = 10f
                valueFormatter = object : PercentFormatter(chart) {
                    override fun getFormattedValue(value: Float): String {
                        if (value < 6f) return ""
                        val formatted = String.format("%.0f%%", value)
                        return if (useBengaliDigits) Money.toBengaliDigits(formatted) else formatted
                    }
                }
            }
            chart.data = PieData(set)
            chart.setOnChartValueSelectedListener(object : OnChartValueSelectedListener {
                override fun onValueSelected(e: Entry?, h: Highlight?) {
                    onSliceSelected?.invoke(e?.data as? CategoryBreakdown)
                }
                override fun onNothingSelected() {
                    onSliceSelected?.invoke(null)
                }
            })
            chart.marker = PillValueMarker(
                context = chart.context,
                unit = currencySymbol,
                bgColor = fc.navyDeep.toArgb(),
                borderColor = goldBorder,
                isPercent = true,
                useBengaliDigits = useBengaliDigits
            )
            chart.data?.notifyDataChanged()
            chart.notifyDataSetChanged()
            chart.invalidate()
        }
    )
}

private class CompactAxisFormatter(private val useBengaliDigits: Boolean) : ValueFormatter() {
    override fun getFormattedValue(value: Float): String {
        val a = abs(value)
        val raw = when {
            a >= 1_000_000f -> String.format("%.1fM", value / 1_000_000f).replace(".0M", "M")
            a >= 1_000f -> String.format("%.1fK", value / 1_000f).replace(".0K", "K")
            else -> String.format("%.0f", value)
        }
        return if (useBengaliDigits) Money.toBengaliDigits(raw) else raw
    }
}

private class PillValueMarker(
    context: android.content.Context,
    private val unit: String,
    bgColor: Int,
    borderColor: Int,
    private val isPercent: Boolean = false,
    private val useBengaliDigits: Boolean = false
) : MarkerView(context, android.R.layout.simple_list_item_1) {
    private val tv: TextView = findViewById(android.R.id.text1)

    init {
        tv.setTextColor(AndroidColor.WHITE)
        tv.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 28f
            setColor(bgColor)
            setStroke(2, borderColor)
        }
        tv.setPadding(26, 12, 26, 12)
        tv.textSize = 11.5f
    }

    override fun refreshContent(e: Entry?, highlight: Highlight?) {
        if (e != null) {
            val raw = if (isPercent && e is PieEntry) {
                val cb = e.data as? CategoryBreakdown
                if (cb != null) "${cb.categoryName}: ${String.format("%.1f%%", e.y)}"
                else String.format("%.1f%%", e.y)
            } else {
                "$unit ${String.format("%,.2f", e.y)}"
            }
            tv.text = if (useBengaliDigits) Money.toBengaliDigits(raw) else raw
        }
        super.refreshContent(e, highlight)
    }

    override fun getOffset(): MPPointF = MPPointF(-(width / 2f), -height.toFloat() - 12f)
}

@Composable
private fun EmptyChartPlaceholder(modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                Icons.Filled.BarChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                modifier = Modifier.size(34.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.noChartData,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
