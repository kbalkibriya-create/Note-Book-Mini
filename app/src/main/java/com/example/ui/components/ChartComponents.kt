package com.example.ui.components

import android.graphics.Color as AndroidColor
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.DateUtil
import com.example.core.Money
import com.example.domain.CategoryBreakdown
import com.example.domain.MonthlySummary
import com.example.ui.i18n.LocalStrings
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
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.utils.MPPointF
import kotlin.math.pow

/**
 * Interactive MPAndroidChart grouped BarChart for Monthly Income vs Expense.
 * Supports tap highlight tooltips, pinch-zoom, and smooth animations.
 * Note: MPAndroidChart consumes Float strictly for visual bar pixel heights; all
 * underlying accounting math remains exact Long minor units.
 */
@Composable
fun MonthlyIncomeExpenseBarChart(
    months: List<MonthlySummary>,
    currencySymbol: String,
    decimals: Int,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val fc = LocalFinanceColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface.toArgb()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f).toArgb()
    val incomeColor = fc.income.toArgb()
    val expenseColor = fc.expense.toArgb()

    val hasAny = months.any { it.incomeMinor > 0L || it.expenseMinor > 0L }
    if (!hasAny) {
        EmptyChartPlaceholder(modifier = modifier.height(210.dp))
        return
    }

    val divisor = 10.0.pow(decimals.coerceIn(0, 6))
    val labels = months.map { DateUtil.shortMonthName(it.month, strings.isBn) }

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(230.dp),
        factory = { ctx ->
            BarChart(ctx).apply {
                description.isEnabled = false
                setDrawGridBackground(false)
                setDrawBarShadow(false)
                setPinchZoom(false)
                isDoubleTapToZoomEnabled = false
                setScaleEnabled(true)
                legend.apply {
                    isEnabled = true
                    verticalAlignment = Legend.LegendVerticalAlignment.TOP
                    horizontalAlignment = Legend.LegendHorizontalAlignment.RIGHT
                    form = Legend.LegendForm.CIRCLE
                    textSize = 11f
                }
                xAxis.apply {
                    position = XAxis.XAxisPosition.BOTTOM
                    setDrawGridLines(false)
                    granularity = 1f
                    setCenterAxisLabels(true)
                    textSize = 10f
                }
                axisRight.isEnabled = false
                axisLeft.apply {
                    axisMinimum = 0f
                    setDrawAxisLine(false)
                    textSize = 10f
                }
                animateY(650)
            }
        },
        update = { chart ->
            chart.legend.textColor = onSurface
            chart.xAxis.textColor = muted
            chart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            chart.axisLeft.textColor = muted
            chart.axisLeft.gridColor = grid

            val incEntries = months.mapIndexed { i, m -> BarEntry(i.toFloat(), (m.incomeMinor / divisor).toFloat()) }
            val expEntries = months.mapIndexed { i, m -> BarEntry(i.toFloat(), (m.expenseMinor / divisor).toFloat()) }

            val incSet = BarDataSet(incEntries, if (strings.isBn) "আয়" else "Income").apply {
                color = incomeColor
                setDrawValues(false)
            }
            val expSet = BarDataSet(expEntries, if (strings.isBn) "ব্যয়" else "Expense").apply {
                color = expenseColor
                setDrawValues(false)
            }

            val groupSpace = 0.24f
            val barSpace = 0.04f
            val barWidth = 0.34f
            val data = BarData(incSet, expSet).apply {
                this.barWidth = barWidth
            }
            chart.data = data
            chart.xAxis.axisMinimum = 0f
            chart.xAxis.axisMaximum = months.size.toFloat()
            chart.groupBars(0f, groupSpace, barSpace)
            chart.setFitBars(true)
            chart.marker = SimpleValueMarker(chart.context, currencySymbol, onSurface, fc.navyDeep.toArgb())
            chart.invalidate()
        }
    )
}

/**
 * Interactive MPAndroidChart LineChart for Monthly Income or Balance trend.
 */
@Composable
fun TrendLineChart(
    months: List<MonthlySummary>,
    currencySymbol: String,
    decimals: Int,
    plotIncome: Boolean = true,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val fc = LocalFinanceColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface.toArgb()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val grid = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f).toArgb()
    val lineColor = if (plotIncome) fc.income.toArgb() else fc.gold.toArgb()
    val fillColor = if (plotIncome) fc.income.copy(alpha = 0.2f).toArgb() else fc.gold.copy(alpha = 0.22f).toArgb()

    val hasAny = months.any { if (plotIncome) it.incomeMinor > 0L else it.closingBalanceMinor != 0L }
    if (!hasAny) {
        EmptyChartPlaceholder(modifier = modifier.height(190.dp))
        return
    }
    val divisor = 10.0.pow(decimals.coerceIn(0, 6))
    val labels = months.map { DateUtil.shortMonthName(it.month, strings.isBn) }

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(200.dp),
        factory = { ctx ->
            LineChart(ctx).apply {
                description.isEnabled = false
                setTouchEnabled(true)
                isDragEnabled = true
                setPinchZoom(false)
                legend.isEnabled = false
                axisRight.isEnabled = false
                xAxis.apply {
                    position = XAxis.XAxisPosition.BOTTOM
                    setDrawGridLines(false)
                    granularity = 1f
                    textSize = 10f
                }
                axisLeft.apply {
                    setDrawAxisLine(false)
                    textSize = 10f
                }
                animateX(600)
            }
        },
        update = { chart ->
            chart.xAxis.textColor = muted
            chart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)
            chart.axisLeft.textColor = muted
            chart.axisLeft.gridColor = grid
            val entries = months.mapIndexed { i, m ->
                val raw = if (plotIncome) m.incomeMinor else m.closingBalanceMinor
                Entry(i.toFloat(), (raw / divisor).toFloat())
            }
            val set = LineDataSet(entries, "").apply {
                color = lineColor
                lineWidth = 2.6f
                setCircleColor(lineColor)
                circleRadius = 4f
                setDrawCircleHole(true)
                mode = LineDataSet.Mode.CUBIC_BEZIER
                setDrawFilled(true)
                this.fillColor = fillColor
                setDrawValues(false)
            }
            chart.data = LineData(set)
            chart.marker = SimpleValueMarker(chart.context, currencySymbol, onSurface, fc.navyDeep.toArgb())
            chart.invalidate()
        }
    )
}

/**
 * Interactive MPAndroidChart Donut PieChart for Category-wise Expense breakdown.
 */
@Composable
fun CategoryPieChart(
    items: List<CategoryBreakdown>,
    currencySymbol: String,
    decimals: Int,
    useBengaliDigits: Boolean,
    centerLabel: String,
    modifier: Modifier = Modifier
) {
    val fc = LocalFinanceColors.current
    val onSurface = MaterialTheme.colorScheme.onSurface.toArgb()
    val surface = MaterialTheme.colorScheme.surface.toArgb()
    val totalMinor = items.fold(0L) { acc, c -> Money.safeAdd(acc, c.amountMinor) }

    if (items.isEmpty() || totalMinor <= 0L) {
        EmptyChartPlaceholder(modifier = modifier.height(210.dp))
        return
    }
    val divisor = 10.0.pow(decimals.coerceIn(0, 6))
    val topItems = items.take(7)

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp),
        factory = { ctx ->
            PieChart(ctx).apply {
                description.isEnabled = false
                isDrawHoleEnabled = true
                holeRadius = 56f
                transparentCircleRadius = 61f
                setUsePercentValues(true)
                setDrawEntryLabels(false)
                setCenterTextSize(12f)
                legend.apply {
                    isEnabled = true
                    isWordWrapEnabled = true
                    verticalAlignment = Legend.LegendVerticalAlignment.BOTTOM
                    horizontalAlignment = Legend.LegendHorizontalAlignment.CENTER
                    orientation = Legend.LegendOrientation.HORIZONTAL
                    form = Legend.LegendForm.CIRCLE
                    textSize = 11f
                }
                animateY(650)
            }
        },
        update = { chart ->
            chart.setHoleColor(surface)
            chart.setCenterTextColor(onSurface)
            chart.legend.textColor = onSurface
            chart.centerText = "$centerLabel\n${Money.format(totalMinor, currencySymbol, decimals, useBengaliDigits)}"

            val entries = topItems.map { PieEntry((it.amountMinor / divisor).toFloat(), it.categoryName) }
            val colors = topItems.map { it.colorHex.toInt() }
            val set = PieDataSet(entries, "").apply {
                this.colors = colors
                sliceSpace = 2.5f
                selectionShift = 6f
                setDrawValues(false)
            }
            chart.data = PieData(set)
            chart.marker = SimpleValueMarker(chart.context, "%", onSurface, fc.navyDeep.toArgb(), isPercent = true)
            chart.invalidate()
        }
    )
}

private class SimpleValueMarker(
    context: android.content.Context,
    private val unit: String,
    textColor: Int,
    bgColor: Int,
    private val isPercent: Boolean = false
) : MarkerView(context, android.R.layout.simple_list_item_1) {
    private val tv: TextView = findViewById(android.R.id.text1)

    init {
        tv.setTextColor(AndroidColor.WHITE)
        tv.setBackgroundColor(bgColor)
        tv.setPadding(20, 10, 20, 10)
        tv.textSize = 11f
    }

    override fun refreshContent(e: Entry?, highlight: Highlight?) {
        if (e != null) {
            tv.text = if (isPercent) String.format("%.1f%%", e.y) else "$unit ${String.format("%,.2f", e.y)}"
        }
        super.refreshContent(e, highlight)
    }

    override fun getOffset(): MPPointF = MPPointF(-(width / 2f), -height.toFloat() - 8f)
}

@Composable
private fun EmptyChartPlaceholder(modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = strings.noChartData,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
