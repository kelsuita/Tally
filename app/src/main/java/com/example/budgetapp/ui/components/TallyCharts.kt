package com.example.budgetapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class ChartSlice(
    val label: String,
    val value: Double,
    val color: Color,
)

data class TrendPoint(
    val label: String,
    val value: Double,
)

data class BarPoint(
    val label: String,
    val value: Double,
)

@Composable
fun tallyChartPalette(): List<Color> {
    val primary = MiuixTheme.colorScheme.primary
    return remember(primary) {
        listOf(
            primary,
            Color(0xFF24B47E),
            Color(0xFFFF8F00),
            Color(0xFFE53935),
            Color(0xFF7C4DFF),
            Color(0xFF00ACC1),
            Color(0xFFEC407A),
            Color(0xFF8D6E63),
        )
    }
}

/**
 * 纯 Compose 原生圆环图（支持点击扇区高亮与回调）。
 */
@Composable
fun TallyDonutChart(
    slices: List<ChartSlice>,
    centerLabel: String,
    centerValue: String,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = remember(slices) { slices.sumOf { it.value }.coerceAtLeast(0.0) }
    val trackColor = MiuixTheme.colorScheme.secondaryContainer

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(192.dp)
                .pointerInput(slices, total) {
                    detectTapGestures { offset ->
                        if (total <= 0.0 || slices.isEmpty()) return@detectTapGestures
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        val dist = hypot(dx, dy)
                        val minDim = minOf(size.width, size.height).toFloat()
                        val minR = minDim * 0.24f
                        val maxR = minDim * 0.52f
                        if (dist < minR || dist > maxR) {
                            onSelect(null)
                            return@detectTapGestures
                        }
                        var deg = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
                        deg = (deg + 90f + 360f) % 360f
                        var acc = 0f
                        var hit: Int? = null
                        slices.forEachIndexed { idx, slice ->
                            val sweep = ((slice.value / total) * 360.0).toFloat()
                            if (deg >= acc && deg <= acc + sweep) {
                                hit = idx
                            }
                            acc += sweep
                        }
                        onSelect(if (hit == selectedIndex) null else hit)
                    }
                },
        ) {
            val baseStroke = 26.dp.toPx()
            val inset = 22.dp.toPx()
            if (total <= 0.0 || slices.isEmpty()) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2, size.height - inset * 2),
                    style = Stroke(width = baseStroke),
                )
                return@Canvas
            }
            val gap = if (slices.size > 1) 2.2f else 0f
            var startAngle = -90f
            slices.forEachIndexed { idx, slice ->
                val rawSweep = ((slice.value / total) * 360.0).toFloat()
                val sweep = (rawSweep - gap).coerceAtLeast(0.8f)
                val isSelected = selectedIndex == idx
                val strokeW = if (isSelected) baseStroke + 6.dp.toPx() else baseStroke
                val pad = if (isSelected) inset - 3.dp.toPx() else inset
                drawArc(
                    color = if (selectedIndex != null && !isSelected) slice.color.copy(alpha = 0.4f) else slice.color,
                    startAngle = startAngle + gap / 2f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = Size(size.width - pad * 2, size.height - pad * 2),
                    style = Stroke(width = strokeW, cap = StrokeCap.Butt),
                )
                startAngle += rawSweep
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = centerValue,
                style = MiuixTheme.textStyles.headline1.copy(fontWeight = FontWeight.Bold),
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

/**
 * 纯 Compose 原生折线面积图（支持点击/横向拖动实时查看某日数据）。
 */
@Composable
fun TallyTrendLineChart(
    points: List<TrendPoint>,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    var activeIndex by remember(points) { mutableStateOf<Int?>(null) }
    val gridColor = MiuixTheme.colorScheme.dividerLine.copy(alpha = 0.5f)
    val maxVal = remember(points) { (points.maxOfOrNull { it.value } ?: 0.0).coerceAtLeast(1.0) }
    val activePoint = activeIndex?.let { points.getOrNull(it) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = activePoint?.let { "${it.label}：${formatMoney(it.value)}" }
                    ?: "点击或拖动图表查看明细",
                style = MiuixTheme.textStyles.footnote1,
                color = if (activePoint != null) lineColor else MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = "峰值 ${formatCompactMoney(maxVal)}",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Spacer(Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .pointerInput(points) {
                    detectTapGestures { pos ->
                        if (points.size >= 2) {
                            val ratio = (pos.x / size.width).coerceIn(0f, 1f)
                            activeIndex = (ratio * (points.size - 1)).roundToInt()
                        }
                    }
                }
                .pointerInput(points) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, _ ->
                            if (points.size >= 2) {
                                val ratio = (change.position.x / size.width).coerceIn(0f, 1f)
                                activeIndex = (ratio * (points.size - 1)).roundToInt()
                            }
                        },
                    )
                },
        ) {
            val w = size.width
            val h = size.height
            val topPad = 10.dp.toPx()
            val bottomPad = 12.dp.toPx()
            val chartH = (h - topPad - bottomPad).coerceAtLeast(1f)

            // 水平参考线
            for (i in 0..2) {
                val y = topPad + chartH * (i / 2f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            if (points.isEmpty()) return@Canvas
            val stepX = if (points.size > 1) w / (points.size - 1) else 0f
            val coords = points.mapIndexed { idx, pt ->
                val x = if (points.size > 1) idx * stepX else w / 2f
                val y = topPad + chartH * (1f - (pt.value / maxVal).toFloat().coerceIn(0f, 1f))
                Offset(x, y)
            }

            if (coords.size >= 2) {
                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, topPad + chartH)
                    lineTo(coords.first().x, topPad + chartH)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f)),
                        startY = topPad,
                        endY = topPad + chartH,
                    ),
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            activeIndex?.let { idx ->
                coords.getOrNull(idx)?.let { pt ->
                    drawLine(
                        color = lineColor.copy(alpha = 0.5f),
                        start = Offset(pt.x, topPad),
                        end = Offset(pt.x, topPad + chartH),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                    )
                    drawCircle(color = Color.White, radius = 6.dp.toPx(), center = pt)
                    drawCircle(color = lineColor, radius = 4.dp.toPx(), center = pt)
                }
            }
        }
        if (points.size >= 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = points.first().label,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    text = points[points.size / 2].label,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    text = points.last().label,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

/**
 * 纯 Compose 原生柱状图（适用于年度 12 个月收支对比）。
 */
@Composable
fun TallyBarChart(
    bars: List<BarPoint>,
    barColor: Color,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val maxVal = remember(bars) { (bars.maxOfOrNull { it.value } ?: 0.0).coerceAtLeast(1.0) }
    val trackColor = MiuixTheme.colorScheme.secondaryContainer

    Column(modifier = modifier.fillMaxWidth()) {
        val activeBar = selectedIndex?.let { bars.getOrNull(it) }
        Text(
            text = activeBar?.let { "${it.label}：${formatMoney(it.value)}" } ?: "点击柱条查看单月汇总",
            style = MiuixTheme.textStyles.footnote1,
            color = if (activeBar != null) barColor else MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .pointerInput(bars) {
                    detectTapGestures { pos ->
                        if (bars.isEmpty()) return@detectTapGestures
                        val idx = ((pos.x / size.width) * bars.size).toInt().coerceIn(0, bars.lastIndex)
                        onSelect(idx)
                    }
                },
        ) {
            if (bars.isEmpty()) return@Canvas
            val slotW = size.width / bars.size
            val barW = (slotW * 0.56f).coerceAtMost(22.dp.toPx())
            val maxH = size.height - 6.dp.toPx()

            bars.forEachIndexed { idx, bar ->
                val ratio = (bar.value / maxVal).toFloat().coerceIn(0f, 1f)
                val barH = if (bar.value > 0) (maxH * ratio).coerceAtLeast(4.dp.toPx()) else 0f
                val left = idx * slotW + (slotW - barW) / 2f
                val isSelected = selectedIndex == idx
                drawRoundRect(
                    color = trackColor.copy(alpha = 0.5f),
                    topLeft = Offset(left, 0f),
                    size = Size(barW, maxH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
                if (barH > 0f) {
                    drawRoundRect(
                        color = if (selectedIndex != null && !isSelected) barColor.copy(alpha = 0.35f) else barColor,
                        topLeft = Offset(left, maxH - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            bars.forEach { bar ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = bar.label,
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * 纯 Compose 原生年度消费热力图（12 个月横向滚动紧凑矩阵）。
 */
@Composable
fun TallyYearHeatmap(
    year: Int,
    dailyAmounts: Map<LocalDate, Double>,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val maxVal = remember(dailyAmounts) {
        (dailyAmounts.values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    }
    val primary = MiuixTheme.colorScheme.primary
    val emptyColor = MiuixTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (m in 1..12) {
            val ym = YearMonth.of(year, m)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${m}月",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(4.dp))
                val days = ym.lengthOfMonth()
                val rows = (days + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (r in 0 until rows) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (c in 0 until 7) {
                                val dayNum = r * 7 + c + 1
                                if (dayNum > days) {
                                    Spacer(Modifier.size(11.dp))
                                } else {
                                    val date = ym.atDay(dayNum)
                                    val amount = dailyAmounts[date] ?: 0.0
                                    val cellColor = if (amount <= 0.004) {
                                        emptyColor
                                    } else {
                                        val norm = (amount / maxVal).toFloat().coerceIn(0f, 1f)
                                        val alpha = when {
                                            norm < 0.2f -> 0.22f
                                            norm < 0.45f -> 0.45f
                                            norm < 0.75f -> 0.70f
                                            else -> 0.95f
                                        }
                                        primary.copy(alpha = alpha)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(cellColor)
                                            .clickable { onDayClick(date) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
