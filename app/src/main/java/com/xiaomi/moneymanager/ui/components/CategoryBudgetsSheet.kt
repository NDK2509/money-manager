package com.xiaomi.moneymanager.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.domain.CategoryBudget
import com.xiaomi.moneymanager.domain.Expense
import com.xiaomi.moneymanager.ui.theme.MoneyColors
import com.xiaomi.moneymanager.ui.theme.color
import java.time.YearMonth
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryBudgetsSheet(
    currency: CurrencyConfig,
    yearMonth: YearMonth,
    categories: List<ExpenseCategory>,
    monthExpenses: List<Expense>,
    budgets: List<CategoryBudget>,
    onUpsertBudget: (ExpenseCategory, Long) -> Unit,
    onClearBudget: (ExpenseCategory) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val budgetMap = remember(budgets) { budgets.associateBy { it.category } }
    val spentByCategory = remember(monthExpenses, yearMonth) {
        monthExpenses
            .filter { YearMonth.from(it.date) == yearMonth }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }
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
                Column {
                    Text(
                        text = "Category Monthly Caps",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Alerts trigger at 80% warning and 100% exceeded",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("Done")
                }
            }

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
