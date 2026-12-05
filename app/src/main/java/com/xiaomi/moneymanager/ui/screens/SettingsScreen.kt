package com.xiaomi.moneymanager.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.data.CategoryPalette
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.domain.MoneyBackupPayload
import com.xiaomi.moneymanager.ui.components.AmountInputFormatter
import com.xiaomi.moneymanager.ui.components.CategoryBadge
import com.xiaomi.moneymanager.ui.components.CategoryColorPicker
import com.xiaomi.moneymanager.ui.components.ColorHexUtils
import com.xiaomi.moneymanager.ui.components.DotGroupingVisualTransformation
import com.xiaomi.moneymanager.ui.components.categoryIconForKey
import com.xiaomi.moneymanager.ui.theme.MoneyColors
import com.xiaomi.moneymanager.util.HyperOsHelper

@Composable
fun SettingsScreen(
    currency: CurrencyConfig,
    monthlyBudgetCents: Long,
    expenseCount: Int,
    debtCount: Int,
    paidDebtCount: Int,
    creditorCount: Int,
    allCategories: List<ExpenseCategory>,
    customCategories: List<ExpenseCategory>,
    categoryBudgetCount: Int,
    weightedCategoryCount: Int,
    recurringRuleCount: Int,
    pendingRestorePayload: MoneyBackupPayload?,
    onSelectCurrency: (CurrencyConfig) -> Unit,
    onSaveBudget: (Long) -> Unit,
    onSaveCustomCategory: (editingId: String?, name: String, colorHex: Long, iconKey: String) -> Unit,
    onDeleteCustomCategory: (categoryId: String) -> Unit,
    onOpenDebtBook: () -> Unit,
    onOpenCategoryBudgets: () -> Unit,
    onOpenRecurringManager: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onRestoreJsonBackup: () -> Unit,
    onConfirmRestore: (replaceAll: Boolean) -> Unit,
    onCancelRestore: () -> Unit,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCategoryManager by remember { mutableStateOf(false) }

    BackHandler(enabled = showCategoryManager) {
        showCategoryManager = false
    }

    if (showCategoryManager) {
        CategoryManagerView(
            allCategories = allCategories,
            customCategories = customCategories,
            onBack = { showCategoryManager = false },
            onSaveCategory = onSaveCustomCategory,
            onDeleteCategory = onDeleteCustomCategory,
            modifier = modifier
        )
        return
    }

    var budgetText by remember(monthlyBudgetCents, currency) {
        mutableStateOf(MoneyFormatter.formatEditableMajor(monthlyBudgetCents, currency))
    }
    var budgetError by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val osInfo = remember { HyperOsHelper.getDeviceOsInfo() }
    val visualTransformation = remember(currency) {
        DotGroupingVisualTransformation(
            groupingSeparator = currency.groupingSeparator,
            decimalSeparator = currency.decimalSeparator
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${osInfo.displayLabel} • $expenseCount expenses • ${customCategories.size} custom categories",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Inline Backup Restore Preview Card
        if (pendingRestorePayload != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Restore Backup (v${pendingRestorePayload.schemaVersion})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "• ${pendingRestorePayload.customCategories.size} custom categories\n" +
                                "• ${pendingRestorePayload.expenses.size} expenses\n" +
                                "• ${pendingRestorePayload.creditors.size} creditors\n" +
                                "• ${pendingRestorePayload.debts.size} debts\n" +
                                "• ${pendingRestorePayload.categoryBudgets.size} category caps\n" +
                                "• ${pendingRestorePayload.recurringRules.size} recurring rules\n" +
                                "• ${pendingRestorePayload.templates.size} quick templates",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Choose Merge to append to current records, or Replace All to overwrite local data and preferences.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = onCancelRestore) {
                                Text("Cancel")
                            }
                            OutlinedButton(
                                onClick = { onConfirmRestore(false) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Merge")
                            }
                            Button(
                                onClick = { onConfirmRestore(true) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Replace All")
                            }
                        }
                    }
                }
            }
        }

        // Currency & Monthly Budget Card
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
                        text = "Currency & Budget",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = "Display Currency",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CurrencyConfig.entries.forEach { item ->
                            FilterChip(
                                selected = item == currency,
                                onClick = { onSelectCurrency(item) },
                                label = { Text("${item.symbol} ${item.code}") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = {
                            budgetText = AmountInputFormatter.sanitize(it, allowDecimals = currency.showDecimals)
                            budgetError = null
                        },
                        label = { Text("Monthly Budget (${currency.code})") },
                        isError = budgetError != null,
                        supportingText = budgetError?.let { err -> { Text(err) } },
                        singleLine = true,
                        visualTransformation = visualTransformation,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (currency.showDecimals) KeyboardType.Decimal else KeyboardType.Number
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val parsed = MoneyFormatter.parseInputToCents(budgetText, currency)
                            if (parsed == null) {
                                budgetError = "Enter a valid positive budget"
                            } else {
                                onSaveBudget(parsed)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Save Monthly Budget")
                    }
                }
            }
        }

        // Budgets & Automation Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Categories & Automation",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                    SettingsActionRow(
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        tint = MoneyColors.CoralDanger,
                        title = "Debt Book",
                        subtitle = "$creditorCount creditors • $debtCount unpaid • $paidDebtCount history",
                        onClick = onOpenDebtBook
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                    SettingsActionRow(
                        icon = Icons.Rounded.Category,
                        tint = MoneyColors.PeriodABlue,
                        title = "Manage Categories",
                        subtitle = "${allCategories.size} categories • ${customCategories.size} custom",
                        onClick = { showCategoryManager = true }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                    SettingsActionRow(
                        icon = Icons.Rounded.Tune,
                        tint = MaterialTheme.colorScheme.primary,
                        title = "Category Caps & % Split",
                        subtitle = if (weightedCategoryCount > 0) {
                            "$weightedCategoryCount categories synced by %"
                        } else {
                            "$categoryBudgetCount active category limits"
                        },
                        onClick = onOpenCategoryBudgets
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                    SettingsActionRow(
                        icon = Icons.Rounded.Repeat,
                        tint = MoneyColors.PeriodBViolet,
                        title = "Recurring Rules",
                        subtitle = "$recurringRuleCount scheduled bills & subscriptions",
                        onClick = onOpenRecurringManager
                    )
                }
            }
        }

        // Backup & Data Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Backup & Data",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                    SettingsActionRow(
                        icon = Icons.Rounded.Backup,
                        tint = MaterialTheme.colorScheme.primary,
                        title = "Backup All Data (JSON)",
                        subtitle = "Save categories, expenses, caps, recurring rules & templates",
                        onClick = onExportJsonBackup
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                    SettingsActionRow(
                        icon = Icons.Rounded.Restore,
                        tint = MoneyColors.EmeraldSaving,
                        title = "Restore Backup (JSON)",
                        subtitle = "Import from file with Merge or Replace All",
                        onClick = onRestoreJsonBackup
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                    SettingsActionRow(
                        icon = Icons.Rounded.IosShare,
                        tint = MoneyColors.PeriodABlue,
                        title = "Export Expenses as CSV",
                        subtitle = if (expenseCount > 0) "Spreadsheet-ready export ($expenseCount items)" else "No expenses to export",
                        enabled = expenseCount > 0,
                        onClick = onExportCsv
                    )
                }
            }
        }

        // Danger Zone Card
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
                        text = "Reset",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!confirmClear) {
                        OutlinedButton(
                            onClick = { confirmClear = true },
                            enabled = expenseCount > 0 || debtCount > 0 || paidDebtCount > 0 || creditorCount > 0 || categoryBudgetCount > 0 || recurringRuleCount > 0 || customCategories.isNotEmpty(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Clear All Data")
                        }
                    } else {
                        Text(
                            text = "This removes all local expenses, custom categories, caps, recurring rules, and templates.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { confirmClear = false },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Keep")
                            }
                            Button(
                                onClick = {
                                    onClearAllData()
                                    confirmClear = false
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Confirm Clear")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryManagerView(
    allCategories: List<ExpenseCategory>,
    customCategories: List<ExpenseCategory>,
    onBack: () -> Unit,
    onSaveCategory: (editingId: String?, name: String, colorHex: Long, iconKey: String) -> Unit,
    onDeleteCategory: (categoryId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showForm by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<ExpenseCategory?>(null) }
    var nameText by remember(editingCategory, showForm) {
        mutableStateOf(editingCategory?.displayName.orEmpty())
    }
    var selectedColorHex by remember(editingCategory, showForm) {
        mutableLongStateOf(editingCategory?.colorHex ?: CategoryPalette.colorSwatches.first())
    }
    var selectedIconKey by remember(editingCategory, showForm) {
        mutableStateOf(editingCategory?.iconKey ?: CategoryPalette.iconKeys.first())
    }
    var showColorPicker by remember(editingCategory, showForm) {
        mutableStateOf(editingCategory != null && editingCategory?.colorHex !in CategoryPalette.colorSwatches)
    }
    var nameError by remember { mutableStateOf<String?>(null) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }

    val builtInCategories = remember(allCategories) {
        allCategories.filter { it.isBuiltIn }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Settings"
                        )
                    }
                    Column {
                        Text(
                            text = "Manage Categories",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${customCategories.size} custom • ${builtInCategories.size} default",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!showForm) {
                    Button(
                        onClick = {
                            editingCategory = null
                            nameError = null
                            showForm = true
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                } else {
                    TextButton(
                        onClick = {
                            showForm = false
                            editingCategory = null
                            nameError = null
                        }
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }

        // Inline Create / Edit Category Form
        if (showForm) {
            item {
                val previewCat = ExpenseCategory(
                    id = editingCategory?.id ?: "preview",
                    displayName = nameText.trim().ifEmpty { "Category Preview" },
                    colorHex = selectedColorHex,
                    iconKey = selectedIconKey,
                    isBuiltIn = false
                )

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CategoryBadge(category = previewCat, size = 46.dp, iconSize = 22.dp)
                            Column {
                                Text(
                                    text = if (editingCategory == null) "New Category" else "Edit Category",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = previewCat.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(selectedColorHex),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        OutlinedTextField(
                            value = nameText,
                            onValueChange = {
                                nameText = it
                                nameError = null
                            },
                            label = { Text("Category Name") },
                            placeholder = { Text("e.g. Coffee, Pets, Travel") },
                            isError = nameError != null,
                            supportingText = nameError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "Icon",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CategoryPalette.iconKeys.chunked(6).forEach { rowKeys ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowKeys.forEach { key ->
                                        val isSelected = key == selectedIconKey
                                        val tint = Color(selectedColorHex)
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (isSelected) tint.copy(alpha = 0.16f)
                                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                                )
                                                .border(
                                                    width = if (isSelected) 1.5.dp else 0.dp,
                                                    color = if (isSelected) tint else Color.Transparent,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable { selectedIconKey = key },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = categoryIconForKey(key),
                                                contentDescription = key,
                                                tint = if (isSelected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    repeat(6 - rowKeys.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Color",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (showColorPicker) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (showColorPicker) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                    }
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { showColorPicker = !showColorPicker }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(Color(selectedColorHex))
                                    )
                                    Text(
                                        text = ColorHexUtils.formatHex(selectedColorHex),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Palette,
                                        contentDescription = "Toggle custom color picker",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (showColorPicker) "Hide" else "Custom",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CategoryPalette.colorSwatches.chunked(6).forEach { rowColors ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowColors.forEach { colorHex ->
                                        val isSelected = colorHex == selectedColorHex
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(36.dp)
                                                .clip(CircleShape)
                                                .background(Color(colorHex))
                                                .border(
                                                    width = if (isSelected) 2.5.dp else 0.dp,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                                    shape = CircleShape
                                                )
                                                .clickable { selectedColorHex = colorHex },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = showColorPicker) {
                            CategoryColorPicker(
                                selectedColorHex = selectedColorHex,
                                onColorSelected = { selectedColorHex = it }
                            )
                        }

                        Button(
                            onClick = {
                                val trimmed = nameText.trim()
                                val duplicate = allCategories.any {
                                    it.id != editingCategory?.id &&
                                        it.displayName.equals(trimmed, ignoreCase = true)
                                }
                                when {
                                    trimmed.isEmpty() -> nameError = "Enter a category name"
                                    duplicate -> nameError = "Category \"$trimmed\" already exists"
                                    else -> {
                                        onSaveCategory(
                                            editingCategory?.id,
                                            trimmed,
                                            selectedColorHex,
                                            selectedIconKey
                                        )
                                        showForm = false
                                        editingCategory = null
                                        nameError = null
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(if (editingCategory == null) "Create Category" else "Save Changes")
                        }
                    }
                }
            }
        }

        // Custom Categories Card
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
                        text = "Your Custom Categories",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (customCategories.isEmpty()) {
                        Text(
                            text = "No custom categories yet. Tap + New to add your own category with custom icon and color.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        customCategories.forEachIndexed { idx, cat ->
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryBadge(category = cat, size = 38.dp, iconSize = 19.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = cat.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconButton(
                                        onClick = {
                                            editingCategory = cat
                                            confirmDeleteId = null
                                            nameError = null
                                            showForm = true
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit ${cat.displayName}",
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            confirmDeleteId = if (confirmDeleteId == cat.id) null else cat.id
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete ${cat.displayName}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }

                                if (confirmDeleteId == cat.id) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.09f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "Delete \"${cat.displayName}\"? Any linked expenses or rules will move to Other.",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                OutlinedButton(
                                                    onClick = { confirmDeleteId = null },
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Keep")
                                                }
                                                Button(
                                                    onClick = {
                                                        onDeleteCategory(cat.id)
                                                        confirmDeleteId = null
                                                        if (editingCategory?.id == cat.id) {
                                                            showForm = false
                                                            editingCategory = null
                                                        }
                                                    },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = MaterialTheme.colorScheme.error
                                                    ),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text("Delete")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (idx < customCategories.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            }
                        }
                    }
                }
            }
        }

        // Default Built-in Categories Card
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
                        text = "Default Categories",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    builtInCategories.forEachIndexed { idx, cat ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryBadge(category = cat, size = 36.dp, iconSize = 18.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = cat.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "Default",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (idx < builtInCategories.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.45f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f * alpha)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint.copy(alpha = alpha),
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)
        )
    }
}
