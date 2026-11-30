package com.xiaomi.moneymanager.ui.components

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.domain.CategoryBudget
import com.xiaomi.moneymanager.domain.CategoryCapacityEngine
import com.xiaomi.moneymanager.domain.CategoryCapacityWeights
import com.xiaomi.moneymanager.domain.Expense
import com.xiaomi.moneymanager.ui.theme.MoneyColors
import com.xiaomi.moneymanager.ui.theme.color
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryBudgetsSheet(
    currency: CurrencyConfig,
    yearMonth: YearMonth,
    monthlyBudgetCents: Long,
    categories: List<ExpenseCategory>,
    monthExpenses: List<Expense>,
    budgets: List<CategoryBudget>,
    capacityWeights: CategoryCapacityWeights,
    onSaveCapacityWeights: (CategoryCapacityWeights) -> Unit,
    onClearCapacityWeights: () -> Unit,
    onUpsertBudget: (ExpenseCategory, Long) -> Unit,
    onClearBudget: (ExpenseCategory) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeMode by remember { mutableIntStateOf(0) } // 0 = By % Weight, 1 = Manual Caps
    var draftWeights by remember(capacityWeights) {
        mutableStateOf(
            if (capacityWeights.isConfigured) {
                capacityWeights
            } else {
                CategoryCapacityWeights.smartDefault(categories)
            }
        )
    }

    val budgetMap = remember(budgets) { budgets.associateBy { it.category } }
    val spentByCategory = remember(monthExpenses, yearMonth) {
        monthExpenses
            .filter { YearMonth.from(it.date) == yearMonth }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }
    }

    val previewCapacities = remember(monthlyBudgetCents, draftWeights, categories) {
        CategoryCapacityEngine.splitCapacityCents(monthlyBudgetCents, draftWeights, categories)
    }

    val inputs = remember(currency, categories) {
        mutableStateMapOf<ExpenseCategory, String>().apply {
            categories.forEach { cat ->
                val limit = budgetMap[cat]?.monthlyLimitCents
                put(cat, if (limit != null) MoneyFormatter.formatEditableMajor(limit, currency) else "")
            }
        }
    }
    val dirtyCategories = remember(currency) {
        mutableStateMapOf<ExpenseCategory, Boolean>()
    }

    LaunchedEffect(budgets, currency, categories) {
        categories.forEach { cat ->
            if (dirtyCategories[cat] != true) {
                val limit = budgetMap[cat]?.monthlyLimitCents
                inputs[cat] = if (limit != null) MoneyFormatter.formatEditableMajor(limit, currency) else ""
            }
        }
    }

    val visualTransformation = remember(currency) {
        DotGroupingVisualTransformation(
            groupingSeparator = currency.groupingSeparator,
            decimalSeparator = currency.decimalSeparator
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Category Capacities",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Monthly Capacity: ${MoneyFormatter.format(monthlyBudgetCents, currency)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("Done")
                }
            }

            // Mode toggle: By % Weight vs Manual Caps
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("By % Weight", "Manual Caps").forEachIndexed { idx, label ->
                    val selected = activeMode == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.surface else Color.Transparent
                            )
                            .clickable { activeMode = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            if (activeMode == 0) {
                val totalPct = draftWeights.totalPercent
                val isValid = draftWeights.isValidTotal
                val diff = 100 - totalPct
                val bannerColor = if (isValid) MoneyColors.EmeraldSaving else MoneyColors.CoralDanger

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = bannerColor.copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isValid) {
                            "Total: 100% allocated • auto-syncs with Monthly Budget"
                        } else {
                            val deltaText = if (diff > 0) "add $diff%" else "reduce ${-diff}%"
                            "Total: $totalPct% • $deltaText to reach 100%"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = bannerColor,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                // Quick action chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { draftWeights = CategoryCapacityWeights.smartDefault(categories) },
                        label = { Text("Smart Default") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { draftWeights = CategoryCapacityWeights.equalSplit(categories) },
                        label = { Text("Split Equally") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { draftWeights = CategoryCapacityWeights() },
                        label = { Text("Clear All (0%)") }
                    )
                }

                // Proportional stacked allocation bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    categories.forEach { category ->
                        val pct = draftWeights.weightFor(category.id)
                        if (pct > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(pct.toFloat())
                                    .fillMaxHeight()
                                    .background(category.color())
                            )
                        }
                    }
                }

                // Per-category percentage sliders & steppers
                categories.forEach { category ->
                    val pct = draftWeights.weightFor(category.id)
                    val computedCap = previewCapacities[category] ?: 0L
                    val spent = spentByCategory[category] ?: 0L
                    val ratio = if (computedCap > 0L) spent.toFloat() / computedCap.toFloat() else 0f
                    val remaining = computedCap - spent
                    val catColor = category.color()
                    val barColor = when {
                        pct == 0 -> catColor
                        ratio >= 1.0f -> MoneyColors.CoralDanger
                        ratio >= 0.80f -> MoneyColors.AmberWarning
                        else -> catColor
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        border = if (pct > 0) {
                            BorderStroke(1.dp, catColor.copy(alpha = 0.28f))
                        } else {
                            null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryBadge(category = category, size = 34.dp, iconSize = 18.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = category.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (pct > 0) {
                                            "Capacity: ${MoneyFormatter.format(computedCap, currency)}"
                                        } else {
                                            "Excluded (0%)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (pct > 0) catColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (pct > 0) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (pct > 0) catColor else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WeightStepButton(
                                    icon = Icons.Rounded.Remove,
                                    contentDescription = "Decrease ${category.displayName}",
                                    enabled = pct > 0,
                                    onClick = { draftWeights = draftWeights.withWeight(category.id, pct - 1) }
                                )
                                Slider(
                                    value = pct.toFloat(),
                                    onValueChange = { raw ->
                                        draftWeights = draftWeights.withWeight(category.id, raw.roundToInt())
                                    },
                                    valueRange = 0f..100f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = catColor,
                                        activeTrackColor = catColor
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                WeightStepButton(
                                    icon = Icons.Rounded.Add,
                                    contentDescription = "Increase ${category.displayName}",
                                    enabled = pct < 100,
                                    onClick = { draftWeights = draftWeights.withWeight(category.id, pct + 1) }
                                )
                            }

                            if (pct > 0) {
                                LinearProgressIndicator(
                                    progress = { ratio.coerceIn(0f, 1f) },
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surface,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Spent ${MoneyFormatter.formatCompact(spent, currency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (remaining >= 0L) {
                                            "${MoneyFormatter.formatCompact(remaining, currency)} left"
                                        } else {
                                            "${MoneyFormatter.formatCompact(-remaining, currency)} over"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (remaining < 0L) {
                                            MoneyColors.CoralDanger
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = { onSaveCapacityWeights(draftWeights) },
                    enabled = draftWeights.isValidTotal && monthlyBudgetCents >= 100L,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Save & Sync Capacities")
                }

                if (capacityWeights.isConfigured) {
                    TextButton(
                        onClick = onClearCapacityWeights,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Disable % Auto-Sync",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            } else {
                Text(
                    text = "Set explicit monthly caps per category (alerts trigger at 80% warning and 100% exceeded).",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                categories.forEach { category ->
                    val spent = spentByCategory[category] ?: 0L
                    val existingLimit = budgetMap[category]?.monthlyLimitCents
                    val rawText = inputs[category].orEmpty()
                    val parsedPreviewLimit = MoneyFormatter.parseInputToCents(rawText, currency)
                    val previewLimit = parsedPreviewLimit ?: existingLimit

                    val ratio = if (previewLimit != null && previewLimit > 0L) {
                        spent.toFloat() / previewLimit.toFloat()
                    } else {
                        0f
                    }
                    val barColor = when {
                        previewLimit == null -> category.color()
                        ratio >= 1.0f -> MoneyColors.CoralDanger
                        ratio >= 0.80f -> MoneyColors.AmberWarning
                        else -> MoneyColors.EmeraldSaving
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CategoryBadge(category = category, size = 34.dp, iconSize = 18.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = category.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (previewLimit != null) {
                                            "Spent ${MoneyFormatter.formatCompact(spent, currency)} of ${MoneyFormatter.formatCompact(previewLimit, currency)} (${String.format(Locale.US, "%.0f%%", ratio * 100f)})"
                                        } else {
                                            "Spent ${MoneyFormatter.formatCompact(spent, currency)} • No cap set"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (previewLimit != null && ratio >= 0.80f) barColor else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (previewLimit != null) {
                                LinearProgressIndicator(
                                    progress = { ratio.coerceIn(0f, 1f) },
                                    color = barColor,
                                    trackColor = MaterialTheme.colorScheme.surface,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = rawText,
                                    onValueChange = {
                                        inputs[category] = AmountInputFormatter.sanitize(
                                            it,
                                            allowDecimals = currency.showDecimals
                                        )
                                        dirtyCategories[category] = true
                                    },
                                    label = { Text("Monthly cap (${currency.code})") },
                                    singleLine = true,
                                    visualTransformation = visualTransformation,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = if (currency.showDecimals) KeyboardType.Decimal else KeyboardType.Number
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )

                                val canSave = parsedPreviewLimit != null && parsedPreviewLimit != existingLimit
                                IconButton(
                                    onClick = {
                                        parsedPreviewLimit?.let {
                                            dirtyCategories[category] = false
                                            onUpsertBudget(category, it)
                                        }
                                    },
                                    enabled = canSave,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Save cap",
                                        tint = if (canSave) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    )
                                }

                                if (existingLimit != null) {
                                    IconButton(
                                        onClick = {
                                            dirtyCategories[category] = false
                                            inputs[category] = ""
                                            onClearBudget(category)
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear cap",
                                            tint = MaterialTheme.colorScheme.error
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
}

@Composable
private fun WeightStepButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                },
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
