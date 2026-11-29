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
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.domain.BudgetAlertLevel
import com.xiaomi.moneymanager.domain.ChartBarPoint
import com.xiaomi.moneymanager.domain.ChartRangePreset
import com.xiaomi.moneymanager.domain.MonthlyDuration
import com.xiaomi.moneymanager.ui.MoneyManagerUiState
import com.xiaomi.moneymanager.ui.components.CategoryBadge
import com.xiaomi.moneymanager.ui.components.CategoryDonutChart
import com.xiaomi.moneymanager.ui.components.MonthRangePickerDialog
import com.xiaomi.moneymanager.ui.components.MonthSwitcherPill
import com.xiaomi.moneymanager.ui.components.SpendingBarChart
import com.xiaomi.moneymanager.ui.components.icon
import com.xiaomi.moneymanager.ui.theme.MoneyColors
import com.xiaomi.moneymanager.ui.theme.color
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ChartsScreen(
    state: MoneyManagerUiState,
    onSelectPreset: (ChartRangePreset) -> Unit,
    onShiftSingleMonth: (Long) -> Unit,
    onSetCustomDuration: (MonthlyDuration) -> Unit,
    onToggleCategorySelection: (ExpenseCategory?) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCustomPicker by remember { mutableStateOf(false) }

    val trendPoints = remember(state.chartDuration, state.chartDailySeries, state.chartMonthlySeries) {
        if (state.chartDuration.isSingleMonth) {
            state.chartDailySeries
        } else {
            val shortFmt = DateTimeFormatter.ofPattern("MMM", Locale.US)
            val fullFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)
            state.chartMonthlySeries.map { mt ->
                ChartBarPoint(
                    label = mt.yearMonth.format(shortFmt),
                    fullLabel = mt.yearMonth.format(fullFmt),
                    amountCents = mt.totalCents,
                    key = mt.yearMonth.toString()
                )
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Charts",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                if (state.chartDuration.isSingleMonth) {
                    MonthSwitcherPill(
                        label = state.chartDuration.formatLabel(),
                        onPrevious = { onShiftSingleMonth(-1) },
                        onNext = { onShiftSingleMonth(1) }
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { showCustomPicker = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DateRange,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = state.chartDuration.formatLabel(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Range Presets
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChartRangePreset.entries.forEach { preset ->
                    FilterChip(
                        selected = state.chartPreset == preset,
                        onClick = {
                            if (preset == ChartRangePreset.CUSTOM) {
                                showCustomPicker = true
                            } else {
                                onSelectPreset(preset)
                            }
                        },
                        label = { Text(preset.label) }
                    )
                }
            }
        }

        // Category Donut Chart Card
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
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Category Breakdown",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (state.selectedChartCategory != null) "Tap center to reset" else "Tap slice to inspect",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    CategoryDonutChart(
                        slices = state.chartCategorySlices,
                        totalCents = state.chartTotalCents,
                        currency = state.currency,
                        selectedCategory = state.selectedChartCategory,
                        onSelectCategory = onToggleCategorySelection
                    )
                }
            }
        }

        // Daily / Monthly Spending Bar Chart Card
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
                        text = if (state.chartDuration.isSingleMonth) {
                            "Daily Spending Trend"
                        } else {
                            "Monthly Spending Trend"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SpendingBarChart(
                        points = trendPoints,
                        currency = state.currency
                    )
                }
            }
        }

        // F2: Wallet Breakdown Card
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
                        text = "Wallet Breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (state.chartWalletSlices.isEmpty()) {
                        Text(
                            text = "No wallet activity in ${state.chartDuration.formatLabel()}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.chartWalletSlices.forEach { slice ->
                            val walletColor = slice.wallet.color()
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(walletColor.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = slice.wallet.icon(),
                                            contentDescription = slice.wallet.displayName,
                                            tint = walletColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = slice.wallet.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${slice.transactionCount} transactions",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = MoneyFormatter.format(slice.totalCents, state.currency),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%.1f%%", slice.percentage),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = walletColor,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { (slice.percentage / 100f).coerceIn(0f, 1f) },
                                    color = walletColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Ranked Category List (with F3 compact cap badges in 1M mode)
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
                        text = "Categories Ranked",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (state.chartCategorySlices.isEmpty()) {
                        Text(
                            text = "No expenses in ${state.chartDuration.formatLabel()}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        state.chartCategorySlices.forEachIndexed { idx, slice ->
                            val isSelected = slice.category == state.selectedChartCategory
                            val catColor = slice.category.color()
                            val budgetStatus = if (state.chartDuration.isSingleMonth) {
                                state.chartCategoryBudgetStatuses[slice.category]
                            } else {
                                null
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) catColor.copy(alpha = 0.09f)
                                        else MaterialTheme.colorScheme.surface
                                    )
                                    .clickable { onToggleCategorySelection(slice.category) }
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryBadge(
                                        category = slice.category,
                                        size = 36.dp,
                                        iconSize = 18.dp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = slice.category.displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (budgetStatus != null) {
                                                val badgeColor = when (budgetStatus.alertLevel) {
                                                    BudgetAlertLevel.EXCEEDED -> MoneyColors.CoralDanger
                                                    BudgetAlertLevel.WARNING -> MoneyColors.AmberWarning
                                                    BudgetAlertLevel.SAFE -> MoneyColors.EmeraldSaving
                                                }
                                                val badgeLabel = if (budgetStatus.alertLevel == BudgetAlertLevel.EXCEEDED) {
                                                    "Over cap"
                                                } else {
                                                    "${(budgetStatus.usageRatio * 100f).toInt()}% cap"
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(badgeColor.copy(alpha = 0.14f))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = badgeLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = badgeColor
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${slice.transactionCount} transactions",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = MoneyFormatter.format(slice.totalCents, state.currency),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%.1f%%", slice.percentage),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = catColor,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                LinearProgressIndicator(
                                    progress = { (slice.percentage / 100f).coerceIn(0f, 1f) },
                                    color = catColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )

                                if (isSelected) {
                                    val matching = state.chartExpenses
                                        .filter { it.category == slice.category }
                                        .take(4)
                                    Column(
                                        modifier = Modifier.padding(top = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        matching.forEach { item ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${item.date} • ${item.title}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = MoneyFormatter.format(item.amountCents, state.currency),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (idx < state.chartCategorySlices.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomPicker) {
        MonthRangePickerDialog(
            title = "Select Chart Duration",
            initialDuration = state.chartDuration,
            onDismiss = { showCustomPicker = false },
            onConfirm = { duration ->
                onSetCustomDuration(duration)
                showCustomPicker = false
            }
        )
    }
}
