package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FinanceCategories
import com.example.core.FinanceFormat
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.financeColors
import com.example.viewmodel.MonthlyPoint
import kotlin.math.max

@Composable
fun IncomeExpenseBarChart(
    points: List<MonthlyPoint>,
    isBn: Boolean,
    useBnNum: Boolean,
    modifier: Modifier = Modifier
) {
    val incomeColor = MaterialTheme.financeColors.income
    val expenseColor = MaterialTheme.financeColors.expense
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val maxVal = max(
        100L,
        points.maxOfOrNull { max(it.incomePoisha, it.expensePoisha) } ?: 100L
    ).toFloat()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendDot(incomeColor, if (isBn) "আয়" else "Income")
            ChartLegendDot(expenseColor, if (isBn) "খরচ" else "Expense")
        }
        Spacer(Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val h = size.height
            val w = size.width
            // Horizontal gridlines
            for (i in 0..3) {
                val y = h * (i / 3f)
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }
            if (points.isEmpty()) return@Canvas
            val groupW = w / points.size
            val barW = (groupW * 0.28f).coerceAtMost(24f)
            points.forEachIndexed { idx, p ->
                val centerX = idx * groupW + groupW / 2f
                val incH = ((p.incomePoisha.toFloat() / maxVal) * (h - 10f)).coerceAtLeast(if (p.incomePoisha > 0) 6f else 2f)
                val expH = ((p.expensePoisha.toFloat() / maxVal) * (h - 10f)).coerceAtLeast(if (p.expensePoisha > 0) 6f else 2f)
                drawRoundRect(
                    color = incomeColor,
                    topLeft = Offset(centerX - barW - 3f, h - incH),
                    size = Size(barW, incH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = expenseColor,
                    topLeft = Offset(centerX + 3f, h - expH),
                    size = Size(barW, expH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { p ->
                Text(
                    text = FinanceFormat.monthLabelShort(p.monthKey, isBn),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun ExpenseCategoryPieChart(
    categories: List<Pair<String, Long>>,
    isBn: Boolean,
    useBnNum: Boolean,
    currency: String,
    modifier: Modifier = Modifier
) {
    val total = categories.sumOf { it.second }.coerceAtLeast(1L)
    if (categories.isEmpty() || categories.sumOf { it.second } <= 0L) {
        Text(
            text = if (isBn) "এই সময়ে এখনো কোনো খরচ নেই" else "No expenses recorded in this period",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 20.dp)
        )
        return
    }
    val top = categories.take(6)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Canvas(modifier = Modifier.size(128.dp)) {
            val stroke = Stroke(width = 30f, cap = StrokeCap.Butt)
            var startAngle = -90f
            top.forEachIndexed { idx, (_, amt) ->
                val sweep = (amt.toFloat() / total.toFloat()) * 360f
                drawArc(
                    color = ChartPalette[idx % ChartPalette.size],
                    startAngle = startAngle,
                    sweepAngle = sweep.coerceAtLeast(2f),
                    useCenter = false,
                    style = stroke
                )
                startAngle += sweep
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            top.forEachIndexed { idx, (catId, amt) ->
                val pct = (amt.toDouble() / total.toDouble()) * 100.0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(ChartPalette[idx % ChartPalette.size], CircleShape)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = FinanceCategories.findById(catId).label(isBn),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = FinanceFormat.formatPercent(pct, useBnNum),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun SmoothTrendLineChart(
    labels: List<String>,
    values: List<Long>,
    lineColor: Color,
    isBn: Boolean,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    val maxVal = max(100L, values.maxOrNull() ?: 100L).toFloat()

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) {
            val w = size.width
            val h = size.height
            for (i in 0..2) {
                val y = h * (i / 2f)
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }
            if (values.isEmpty()) return@Canvas
            val stepX = if (values.size > 1) w / (values.size - 1) else w
            val linePath = Path()
            val fillPath = Path()
            values.forEachIndexed { idx, v ->
                val x = if (values.size > 1) idx * stepX else w / 2f
                val y = h - ((v.toFloat() / maxVal) * (h - 16f)) - 8f
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            val lastX = if (values.size > 1) (values.size - 1) * stepX else w / 2f
            fillPath.lineTo(lastX, h)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.25f), Color.Transparent))
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )
            values.forEachIndexed { idx, v ->
                val x = if (values.size > 1) idx * stepX else w / 2f
                val y = h - ((v.toFloat() / maxVal) * (h - 16f)) - 8f
                drawCircle(color = lineColor, radius = 6f, center = Offset(x, y))
                drawCircle(color = Color.White, radius = 3f, center = Offset(x, y))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            labels.forEach { lbl ->
                Text(
                    text = lbl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
