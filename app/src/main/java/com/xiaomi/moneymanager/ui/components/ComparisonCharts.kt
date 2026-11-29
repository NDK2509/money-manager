package com.xiaomi.moneymanager.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.domain.CategoryComparison
import com.xiaomi.moneymanager.domain.MonthTotal
import com.xiaomi.moneymanager.ui.theme.MoneyColors
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

@Composable
fun ComparisonLegend(
    labelA: String,
    labelB: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendDot(color = MoneyColors.PeriodABlue, label = "A: $labelA")
        LegendDot(color = MoneyColors.PeriodBViolet, label = "B: $labelB")
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CategoryComparisonBarChart(
    comparisons: List<CategoryComparison>,
    currency: CurrencyConfig,
    modifier: Modifier = Modifier
) {
    var selectedIdx by remember(comparisons) { mutableIntStateOf(-1) }
    val maxVal = comparisons.maxOfOrNull { max(it.amountACents, it.amountBCents) } ?: 0L

    Column(modifier = modifier.fillMaxWidth()) {
        val selected = comparisons.getOrNull(selectedIdx)
        if (selected != null) {
            val deltaText = MoneyFormatter.format(selected.deltaCents, currency, signed = true)
            val pctText = selected.deltaPercent?.let {
                String.format(Locale.US, " (%+.1f%%)", it)
            } ?: " (New)"
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "${selected.category.displayName}: A ${MoneyFormatter.formatCompact(selected.amountACents, currency)} → B ${MoneyFormatter.formatCompact(selected.amountBCents, currency)} • $deltaText$pctText",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (comparisons.isEmpty() || maxVal <= 0L) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No category expenses in either duration",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            comparisons.forEachIndexed { idx, item ->
                val isSelected = idx == selectedIdx
                val dimAlpha = if (selectedIdx < 0 || isSelected) 1f else 0.42f

                Column(
                    modifier = Modifier
                        .width(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.surfaceVariant
                            else Color.Transparent
                        )
                        .clickable { selectedIdx = if (isSelected) -1 else idx }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Canvas(
                        modifier = Modifier
                            .width(42.dp)
                            .height(124.dp)
                    ) {
                        val chartH = size.height
                        val barW = 14.dp.toPx()
                        val gap = 6.dp.toPx()
                        val startX = (size.width - (barW * 2 + gap)) / 2f

                        val hA = if (item.amountACents > 0L) {
                            (item.amountACents.toFloat() / maxVal.toFloat() * (chartH - 6.dp.toPx()))
                                .coerceAtLeast(4.dp.toPx())
                        } else {
                            2.dp.toPx()
                        }
                        val hB = if (item.amountBCents > 0L) {
                            (item.amountBCents.toFloat() / maxVal.toFloat() * (chartH - 6.dp.toPx()))
                                .coerceAtLeast(4.dp.toPx())
                        } else {
                            2.dp.toPx()
                        }

                        drawRoundRect(
                            color = MoneyColors.PeriodABlue.copy(alpha = dimAlpha),
                            topLeft = Offset(startX, chartH - hA),
                            size = Size(barW, hA),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                        drawRoundRect(
                            color = MoneyColors.PeriodBViolet.copy(alpha = dimAlpha),
                            topLeft = Offset(startX + barW + gap, chartH - hB),
                            size = Size(barW, hB),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.category.displayName.substringBefore(" "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun MonthlyTrendComparisonChart(
    seriesA: List<MonthTotal>,
    seriesB: List<MonthTotal>,
    currency: CurrencyConfig,
    modifier: Modifier = Modifier
) {
    val maxSlots = max(seriesA.size, seriesB.size)
    val maxVal = max(
        seriesA.maxOfOrNull { it.totalCents } ?: 0L,
        seriesB.maxOfOrNull { it.totalCents } ?: 0L
    )

    if (maxSlots == 0 || maxVal <= 0L) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Add expenses to view monthly trend comparison",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val monthFmt = DateTimeFormatter.ofPattern("MMM yy", Locale.US)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (i in 0 until maxSlots) {
            val itemA = seriesA.getOrNull(i)
            val itemB = seriesB.getOrNull(i)
            val valA = itemA?.totalCents ?: 0L
            val valB = itemB?.totalCents ?: 0L

            Column(
                modifier = Modifier.width(72.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(
                    modifier = Modifier
                        .width(44.dp)
                        .height(110.dp)
                ) {
                    val chartH = size.height
                    val barW = 14.dp.toPx()
                    val gap = 6.dp.toPx()
                    val startX = (size.width - (barW * 2 + gap)) / 2f

                    val hA = if (valA > 0L) {
                        (valA.toFloat() / maxVal.toFloat() * (chartH - 6.dp.toPx()))
                            .coerceAtLeast(4.dp.toPx())
                    } else 2.dp.toPx()

                    val hB = if (valB > 0L) {
                        (valB.toFloat() / maxVal.toFloat() * (chartH - 6.dp.toPx()))
                            .coerceAtLeast(4.dp.toPx())
                    } else 2.dp.toPx()

                    if (itemA != null) {
                        drawRoundRect(
                            color = MoneyColors.PeriodABlue,
                            topLeft = Offset(startX, chartH - hA),
                            size = Size(barW, hA),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                    if (itemB != null) {
                        drawRoundRect(
                            color = MoneyColors.PeriodBViolet,
                            topLeft = Offset(startX + barW + gap, chartH - hB),
                            size = Size(barW, hB),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                val label = when {
                    itemA != null && itemB != null && itemA.yearMonth == itemB.yearMonth ->
                        itemA.yearMonth.format(monthFmt)
                    itemA != null && itemB != null ->
                        "${itemA.yearMonth.format(DateTimeFormatter.ofPattern("MMM", Locale.US))} vs ${itemB.yearMonth.format(DateTimeFormatter.ofPattern("MMM", Locale.US))}"
                    itemA != null -> itemA.yearMonth.format(monthFmt)
                    itemB != null -> itemB.yearMonth.format(monthFmt)
                    else -> "M${i + 1}"
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${MoneyFormatter.formatCompact(valA, currency)} / ${MoneyFormatter.formatCompact(valB, currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
