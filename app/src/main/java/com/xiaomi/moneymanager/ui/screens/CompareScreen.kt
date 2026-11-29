package com.xiaomi.moneymanager.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.domain.MonthlyDuration
import com.xiaomi.moneymanager.ui.ComparePreset
import com.xiaomi.moneymanager.ui.MoneyManagerUiState
import com.xiaomi.moneymanager.ui.components.CategoryBadge
import com.xiaomi.moneymanager.ui.components.CategoryComparisonBarChart
import com.xiaomi.moneymanager.ui.components.ComparisonLegend
import com.xiaomi.moneymanager.ui.components.MonthRangePickerDialog
import com.xiaomi.moneymanager.ui.components.MonthlyTrendComparisonChart
import com.xiaomi.moneymanager.ui.theme.MoneyColors
import java.util.Locale
import kotlin.math.max

private enum class EditingDurationTarget {
    PERIOD_A,
    PERIOD_B
}

@Composable
fun CompareScreen(
    state: MoneyManagerUiState,
    onSetPeriodA: (MonthlyDuration) -> Unit,
    onSetPeriodB: (MonthlyDuration) -> Unit,
    onSwapPeriods: () -> Unit,
    onApplyPreset: (ComparePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingTarget by remember { mutableStateOf<EditingDurationTarget?>(null) }
    val result = state.comparisonResult

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Compare Durations",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Compare any two months or multi-month ranges",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Quick comparison presets
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ComparePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = false,
                        onClick = { onApplyPreset(preset) },
                        label = { Text(preset.label) }
                    )
                }
            }
        }

        // Period A vs Period B selector cards + Swap button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DurationSelectorCard(
                    tag = "PERIOD A (BASE)",
                    duration = state.comparePeriodA,
                    accentColor = MoneyColors.PeriodABlue,
                    onClick = { editingTarget = EditingDurationTarget.PERIOD_A },
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    IconButton(
                        onClick = onSwapPeriods,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Swap Period A and Period B",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                DurationSelectorCard(
                    tag = "PERIOD B (TARGET)",
                    duration = state.comparePeriodB,
                    accentColor = MoneyColors.PeriodBViolet,
                    onClick = { editingTarget = EditingDurationTarget.PERIOD_B },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Comparison Summary Card
        item {
            val isIncrease = result.deltaCents > 0L
            val isSaving = result.deltaCents < 0L
            val deltaColor = when {
                isIncrease -> MoneyColors.CoralDanger
                isSaving -> MoneyColors.EmeraldSaving
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val pctBadge = when {
                result.deltaPercent == null -> "New"
                else -> String.format(Locale.US, "%+.1f%%", result.deltaPercent)
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Period B vs Period A",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = MoneyFormatter.format(result.deltaCents, state.currency, signed = true),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = deltaColor
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(deltaColor.copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isIncrease || isSaving) {
                                Icon(
                                    imageVector = if (isIncrease) Icons.AutoMirrored.Rounded.TrendingUp else Icons.AutoMirrored.Rounded.TrendingDown,
                                    contentDescription = null,
                                    tint = deltaColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = pctBadge,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = deltaColor
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PeriodSummaryBox(
                            label = "Period A",
                            amount = MoneyFormatter.format(result.totalACents, state.currency),
                            meta = "${result.transactionCountA} items • ${result.periodA.monthCount} mo",
                            color = MoneyColors.PeriodABlue,
                            modifier = Modifier.weight(1f)
                        )
                        PeriodSummaryBox(
                            label = "Period B",
                            amount = MoneyFormatter.format(result.totalBCents, state.currency),
                            meta = "${result.transactionCountB} items • ${result.periodB.monthCount} mo",
                            color = MoneyColors.PeriodBViolet,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (result.periodA.monthCount > 1 || result.periodB.monthCount > 1) {
                        val avgPctText = result.avgDeltaPercent?.let {
                            String.format(Locale.US, " (%+.1f%%)", it)
                        } ?: ""
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Monthly Average",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${MoneyFormatter.formatCompact(result.monthlyAvgACents, state.currency)}/mo → ${MoneyFormatter.formatCompact(result.monthlyAvgBCents, state.currency)}/mo$avgPctText",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Key Insights
                    if (result.biggestIncrease != null || result.biggestSaving != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            result.biggestIncrease?.let { inc ->
                                InsightBadge(
                                    title = "Biggest Increase",
                                    categoryName = inc.category.displayName,
                                    deltaText = MoneyFormatter.format(inc.deltaCents, state.currency, signed = true),
                                    color = MoneyColors.CoralDanger,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            result.biggestSaving?.let { sav ->
                                InsightBadge(
                                    title = "Biggest Saving",
                                    categoryName = sav.category.displayName,
                                    deltaText = MoneyFormatter.format(sav.deltaCents, state.currency, signed = true),
                                    color = MoneyColors.EmeraldSaving,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Category Side-by-Side Comparison Chart
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Category Comparison",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ComparisonLegend(
                        labelA = result.periodA.formatLabel(),
                        labelB = result.periodB.formatLabel()
                    )
                    CategoryComparisonBarChart(
                        comparisons = result.categoryComparisons,
                        currency = state.currency
                    )
                }
            }
        }

        // Monthly Trend Comparison Chart
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Monthly Totals Comparison",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    MonthlyTrendComparisonChart(
                        seriesA = result.monthlySeriesA,
                        seriesB = result.monthlySeriesB,
                        currency = state.currency
                    )
                }
            }
        }

        // Detailed Category Delta Table
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Category Delta Details",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (result.categoryComparisons.isEmpty()) {
                        Text(
                            text = "No expenses found in the selected durations.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val maxCatAmount = result.categoryComparisons
                            .maxOfOrNull { max(it.amountACents, it.amountBCents) }
                            ?.coerceAtLeast(1L) ?: 1L

                        result.categoryComparisons.forEachIndexed { idx, item ->
                            val deltaColor = when {
                                item.deltaCents > 0L -> MoneyColors.CoralDanger
                                item.deltaCents < 0L -> MoneyColors.EmeraldSaving
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            val pctLabel = item.deltaPercent?.let {
                                String.format(Locale.US, "%+.1f%%", it)
                            } ?: "New"

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryBadge(
                                        category = item.category,
                                        size = 34.dp,
                                        iconSize = 18.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.category.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "A: ${MoneyFormatter.formatCompact(item.amountACents, state.currency)}  •  B: ${MoneyFormatter.formatCompact(item.amountBCents, state.currency)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = MoneyFormatter.format(item.deltaCents, state.currency, signed = true),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = deltaColor
                                        )
                                        Text(
                                            text = pctLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = deltaColor
                                        )
                                    }
                                }

                                // Proportional dual bars
                                DualShareBar(
                                    fractionA = item.amountACents.toFloat() / maxCatAmount.toFloat(),
                                    fractionB = item.amountBCents.toFloat() / maxCatAmount.toFloat()
                                )
                            }

                            if (idx < result.categoryComparisons.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }
    }

    editingTarget?.let { target ->
        val initial = if (target == EditingDurationTarget.PERIOD_A) {
            state.comparePeriodA
        } else {
            state.comparePeriodB
        }
        MonthRangePickerDialog(
            title = if (target == EditingDurationTarget.PERIOD_A) "Select Period A" else "Select Period B",
            initialDuration = initial,
            onDismiss = { editingTarget = null },
            onConfirm = { picked ->
                if (target == EditingDurationTarget.PERIOD_A) {
                    onSetPeriodA(picked)
                } else {
                    onSetPeriodB(picked)
                }
                editingTarget = null
            }
        )
    }
}

@Composable
private fun DurationSelectorCard(
    tag: String,
    duration: MonthlyDuration,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.5f)),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = tag,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = duration.formatLabel(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (duration.monthCount == 1) "1 month • Tap to edit" else "${duration.monthCount} months • Tap to edit",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PeriodSummaryBox(
    label: String,
    amount: String,
    meta: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.08f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = amount,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InsightBadge(
    title: String,
    categoryName: String,
    deltaText: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.1f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = categoryName,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = deltaText,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun DualShareBar(
    fractionA: Float,
    fractionB: Float
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fractionA.coerceIn(0f, 1f))
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MoneyColors.PeriodABlue)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fractionB.coerceIn(0f, 1f))
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MoneyColors.PeriodBViolet)
            )
        }
    }
}
