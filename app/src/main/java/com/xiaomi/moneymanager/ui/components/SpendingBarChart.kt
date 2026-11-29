package com.xiaomi.moneymanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.domain.ChartBarPoint
import kotlin.math.roundToInt

@Composable
fun SpendingBarChart(
    points: List<ChartBarPoint>,
    currency: CurrencyConfig,
    modifier: Modifier = Modifier
) {
    var selectedIndex by remember(points) { mutableIntStateOf(-1) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val mutedBarColor = primaryColor.copy(alpha = 0.72f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val avgLineColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)

    val maxCents = points.maxOfOrNull { it.amountCents } ?: 0L
    val nonZeroPoints = points.filter { it.amountCents > 0L }
    val avgCents = if (nonZeroPoints.isNotEmpty()) {
        nonZeroPoints.sumOf { it.amountCents } / nonZeroPoints.size
    } else {
        0L
    }

    Column(modifier = modifier.fillMaxWidth()) {
        val selectedPoint = points.getOrNull(selectedIndex)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectedPoint != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(primaryColor.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${selectedPoint.fullLabel}: ${MoneyFormatter.format(selectedPoint.amountCents, currency)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = if (avgCents > 0L) {
                        "Active avg: ${MoneyFormatter.formatCompact(avgCents, currency)}"
                    } else {
                        "Tap any bar for exact amount"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (maxCents > 0L) {
                Text(
                    text = "Peak ${MoneyFormatter.formatCompact(maxCents, currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (points.isEmpty() || maxCents <= 0L) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(trackColor.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No spending recorded in this period",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .pointerInput(points) {
                    detectTapGestures { tap ->
                        if (points.isEmpty()) return@detectTapGestures
                        val slotWidth = size.width.toFloat() / points.size.toFloat()
                        val idx = (tap.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                        selectedIndex = if (selectedIndex == idx) -1 else idx
                    }
                }
        ) {
            val count = points.size
            val slotWidth = size.width / count.toFloat()
            val barWidth = (slotWidth * 0.62f).coerceIn(4.dp.toPx(), 26.dp.toPx())
            val chartHeight = size.height - 6.dp.toPx()

            // Subtle baseline
            drawLine(
                color = trackColor,
                start = Offset(0f, chartHeight),
                end = Offset(size.width, chartHeight),
                strokeWidth = 1.dp.toPx()
            )

            // Dashed average line
            if (avgCents > 0L && maxCents > 0L) {
                val avgY = chartHeight - (avgCents.toFloat() / maxCents.toFloat()) * (chartHeight - 10.dp.toPx())
                drawLine(
                    color = avgLineColor,
                    start = Offset(0f, avgY),
                    end = Offset(size.width, avgY),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }

            points.forEachIndexed { index, point ->
                val x = index * slotWidth + (slotWidth - barWidth) / 2f
                val ratio = if (maxCents > 0L) point.amountCents.toFloat() / maxCents.toFloat() else 0f
                val barHeight = if (point.amountCents > 0L) {
                    (ratio * (chartHeight - 10.dp.toPx())).coerceAtLeast(4.dp.toPx())
                } else {
                    2.dp.toPx()
                }
                val top = chartHeight - barHeight
                val isSelected = index == selectedIndex
                val color = when {
                    point.amountCents <= 0L -> trackColor
                    isSelected -> primaryColor
                    selectedIndex >= 0 -> mutedBarColor.copy(alpha = 0.38f)
                    else -> mutedBarColor
                }

                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Axis labels (sparse for daily 1..31, full for <= 12 months)
        val labelIndices = remember(points) {
            when {
                points.size <= 12 -> points.indices.toList()
                else -> {
                    val step = (points.size / 5.0).roundToInt().coerceAtLeast(1)
                    val list = (0 until points.size step step).toMutableList()
                    if (list.lastOrNull() != points.lastIndex) list.add(points.lastIndex)
                    list
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labelIndices.forEach { idx ->
                Text(
                    text = points[idx].label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
