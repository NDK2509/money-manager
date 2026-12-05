package com.xiaomi.moneymanager.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.ai.PaymentAppLauncher
import com.xiaomi.moneymanager.data.CategoryPalette
import com.xiaomi.moneymanager.domain.Debt
import com.xiaomi.moneymanager.domain.Expense
import com.xiaomi.moneymanager.domain.ExpenseAnalytics
import com.xiaomi.moneymanager.domain.JsonBackupCodec
import com.xiaomi.moneymanager.ui.components.CategoryBudgetsSheet
import com.xiaomi.moneymanager.ui.components.DebtEditorSheet
import com.xiaomi.moneymanager.ui.components.ExpenseEditorSheet
import com.xiaomi.moneymanager.ui.components.FloatingBottomNavBar
import com.xiaomi.moneymanager.ui.components.ModernGradientFab
import com.xiaomi.moneymanager.ui.components.QuickAddSpeedDialFab
import com.xiaomi.moneymanager.ui.components.QuickChatSheet
import com.xiaomi.moneymanager.ui.components.RecurringManagerSheet
import com.xiaomi.moneymanager.ui.screens.CalendarScreen
import com.xiaomi.moneymanager.ui.screens.ChartsScreen
import com.xiaomi.moneymanager.ui.screens.CompareScreen
import com.xiaomi.moneymanager.ui.screens.DebtBookScreen
import com.xiaomi.moneymanager.ui.screens.OverviewScreen
import com.xiaomi.moneymanager.ui.screens.SettingsScreen
import com.xiaomi.moneymanager.util.HapticFeedbackHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.LocalDate

@Composable
fun MoneyManagerApp(
    viewModel: MoneyManagerViewModel,
    haptics: HapticFeedbackHelper,
    paymentAppLauncher: PaymentAppLauncher? = null
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resolvedLauncher = remember(context, paymentAppLauncher) {
        paymentAppLauncher ?: PaymentAppLauncher(context)
    }
    var isQuickAddMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel, resolvedLauncher) {
        viewModel.paymentAppLaunchEvents.collect { target ->
            val opened = resolvedLauncher.launch(target)
            if (!opened) {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Could not open ${target.displayName}")
            }
        }
    }

    LaunchedEffect(state.activeTab) {
        isQuickAddMenuExpanded = false
    }

    BackHandler(enabled = isQuickAddMenuExpanded) {
        isQuickAddMenuExpanded = false
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val expensesSnapshot = state.allExpenses
        val currencySnapshot = state.currency
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val csv = ExpenseAnalytics.buildCsvExport(expensesSnapshot, currencySnapshot)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Unable to open destination file")
                }
            }
            snackbarHostState.showSnackbar(
                if (result.isSuccess) "CSV exported successfully"
                else "CSV export failed: ${result.exceptionOrNull()?.message ?: "Unknown error"}"
            )
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = viewModel.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Unable to open destination file")
                }
            }
            snackbarHostState.showSnackbar(
                if (result.isSuccess) "Backup exported successfully"
                else "Backup export failed: ${result.exceptionOrNull()?.message ?: "Unknown error"}"
            )
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                runCatching {
                    val rawBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        val buffer = ByteArray(8192)
                        val out = ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > JsonBackupCodec.MAX_BACKUP_BYTES) {
                                error("Backup file exceeds 5 MiB limit")
                            }
                            out.write(buffer, 0, read)
                        }
                        out.toByteArray()
                    } ?: error("Unable to read backup file")
                    JsonBackupCodec.decode(rawBytes.toString(Charsets.UTF_8)).getOrThrow()
                }
            }
            decoded.onSuccess { payload ->
                viewModel.setPendingRestorePayload(payload)
            }.onFailure { err ->
                snackbarHostState.showSnackbar("Invalid backup: ${err.message ?: "Parse error"}")
            }
        }
    }

    val deleteWithUndo: (Expense) -> Unit = { expense ->
        haptics.click()
        viewModel.deleteExpense(expense)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "Deleted \"${expense.title}\"",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreExpense(expense)
            }
        }
    }

    val markDebtDoneWithFeedback: (Debt) -> Unit = { debt ->
        haptics.heavyClick()
        viewModel.markDebtDone(debt) {
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Saved \"${debt.title}\" to Debt History (locked)")
            }
        }
    }

    val deleteDebtWithFeedback: (Debt) -> Unit = { debt ->
        haptics.click()
        viewModel.deleteDebt(debt)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("Deleted \"${debt.title}\"")
        }
    }

    BackHandler(enabled = state.isDebtBookVisible && !state.isDebtEditorVisible) {
        viewModel.closeDebtBook()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 86.dp)
            )
        }
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize()) {
            Crossfade(
                targetState = state.activeTab,
                animationSpec = tween(durationMillis = 220),
                label = "main_tab_crossfade",
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) { tab ->
                when (tab) {
                    MainTab.OVERVIEW -> OverviewScreen(
                        state = state,
                        onShiftMonth = {
                            haptics.tick()
                            viewModel.shiftOverviewMonth(it)
                        },
                        onSearchChange = viewModel::setOverviewSearchQuery,
                        onToggleCategoryFilter = {
                            haptics.tick()
                            viewModel.toggleOverviewCategoryFilter(it)
                        },
                        onToggleWalletFilter = {
                            haptics.tick()
                            viewModel.toggleOverviewWalletFilter(it)
                        },
                        onAddExpense = {
                            haptics.click()
                            viewModel.openAddExpense()
                        },
                        onEditExpense = {
                            haptics.tick()
                            viewModel.openEditExpense(it)
                        },
                        onDeleteExpense = deleteWithUndo,
                        onOpenCategoryBudgets = {
                            haptics.tick()
                            viewModel.openCategoryBudgets()
                        },
                        onOpenRecurringManager = {
                            haptics.tick()
                            viewModel.openRecurringManager()
                        },
                        onOpenDebtBook = {
                            haptics.tick()
                            viewModel.openDebtBook()
                        },
                        onOpenQuickChat = {
                            haptics.click()
                            viewModel.openQuickChat()
                        },
                        onLogTemplate = { template ->
                            haptics.heavyClick()
                            viewModel.logFromTemplate(template) { created ->
                                scope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    val res = snackbarHostState.showSnackbar(
                                        message = "Logged \"${created.title}\"",
                                        actionLabel = "Undo",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (res == SnackbarResult.ActionPerformed) {
                                        viewModel.deleteExpense(created)
                                    }
                                }
                            }
                        }
                    )

                    MainTab.CALENDAR -> CalendarScreen(
                        state = state,
                        onShiftMonth = {
                            haptics.tick()
                            viewModel.shiftCalendarMonth(it)
                        },
                        onJumpToday = {
                            haptics.tick()
                            viewModel.jumpCalendarToToday()
                        },
                        onSelectDate = {
                            haptics.tick()
                            viewModel.selectCalendarDate(it)
                        },
                        onEditExpense = {
                            haptics.tick()
                            viewModel.openEditExpense(it)
                        },
                        onDeleteExpense = deleteWithUndo,
                        onEditDebt = {
                            haptics.tick()
                            viewModel.openEditDebt(it)
                        },
                        onMarkDebtDone = markDebtDoneWithFeedback,
                        onOpenDebtBook = {
                            haptics.tick()
                            viewModel.openDebtBook()
                        },
                        onOpenRecurringManager = {
                            haptics.tick()
                            viewModel.openRecurringManager()
                        }
                    )

                    MainTab.CHARTS -> ChartsScreen(
                        state = state,
                        onSelectPreset = {
                            haptics.tick()
                            viewModel.setChartPreset(it)
                        },
                        onShiftSingleMonth = {
                            haptics.tick()
                            viewModel.shiftChartSingleMonth(it)
                        },
                        onSetCustomDuration = {
                            haptics.tick()
                            viewModel.setCustomChartDuration(it)
                        },
                        onToggleCategorySelection = {
                            haptics.tick()
                            viewModel.toggleChartCategorySelection(it)
                        }
                    )

                    MainTab.COMPARE -> CompareScreen(
                        state = state,
                        onSetPeriodA = {
                            haptics.tick()
                            viewModel.setComparePeriodA(it)
                        },
                        onSetPeriodB = {
                            haptics.tick()
                            viewModel.setComparePeriodB(it)
                        },
                        onSwapPeriods = {
                            haptics.click()
                            viewModel.swapComparePeriods()
                        },
                        onApplyPreset = {
                            haptics.tick()
                            viewModel.applyComparePreset(it)
                        }
                    )

                    MainTab.SETTINGS -> SettingsScreen(
                        currency = state.currency,
                        monthlyBudgetCents = state.monthlyBudgetCents,
                        expenseCount = state.allExpenses.size,
                        debtCount = state.debtLedgerSummary.activeDebtCount,
                        paidDebtCount = state.debtLedgerSummary.paidDebtCount,
                        creditorCount = state.creditors.size,
                        allCategories = state.allCategories,
                        customCategories = state.customCategories,
                        categoryBudgetCount = state.categoryBudgets.size,
                        weightedCategoryCount = state.overviewCategoryCapacityStatuses.size,
                        recurringRuleCount = state.recurringRules.size,
                        pendingRestorePayload = state.pendingRestorePayload,
                        onSelectCurrency = {
                            haptics.tick()
                            viewModel.setCurrency(it)
                        },
                        onSaveBudget = {
                            haptics.click()
                            val autoSync = state.categoryCapacityWeights.isValidTotal
                            viewModel.setMonthlyBudget(it)
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (autoSync) {
                                        "Monthly budget updated & category capacities synced"
                                    } else {
                                        "Monthly budget updated"
                                    }
                                )
                            }
                        },
                        onSaveCustomCategory = { editingId, name, colorHex, iconKey ->
                            haptics.heavyClick()
                            viewModel.saveCustomCategory(editingId, name, colorHex, iconKey)
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (editingId == null) "Created category \"$name\"" else "Updated category \"$name\""
                                )
                            }
                        },
                        onDeleteCustomCategory = { categoryId ->
                            haptics.click()
                            viewModel.deleteCustomCategory(categoryId)
                            scope.launch {
                                snackbarHostState.showSnackbar("Category deleted; expenses moved to Other")
                            }
                        },
                        onOpenDebtBook = {
                            haptics.tick()
                            viewModel.openDebtBook()
                        },
                        onOpenCategoryBudgets = {
                            haptics.tick()
                            viewModel.openCategoryBudgets()
                        },
                        onOpenRecurringManager = {
                            haptics.tick()
                            viewModel.openRecurringManager()
                        },
                        onExportCsv = {
                            exportCsvLauncher.launch("money-manager-expenses-${LocalDate.now()}.csv")
                        },
                        onExportJsonBackup = {
                            exportBackupLauncher.launch("money-manager-backup-${LocalDate.now()}.json")
                        },
                        onRestoreJsonBackup = {
                            restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onConfirmRestore = { replaceAll ->
                            if (replaceAll) haptics.heavyClick() else haptics.click()
                            viewModel.confirmRestore(replaceAll = replaceAll) {
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (replaceAll) "Backup restored (replaced all)" else "Backup merged"
                                    )
                                }
                            }
                        },
                        onCancelRestore = {
                            viewModel.setPendingRestorePayload(null)
                        },
                        onClearAllData = {
                            haptics.heavyClick()
                            viewModel.clearAllData()
                            scope.launch {
                                snackbarHostState.showSnackbar("All data cleared")
                            }
                        }
                    )
                }
            }

            // Subtle fade scrim behind floating rounded dock
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(112.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                MaterialTheme.colorScheme.background.copy(alpha = 0.92f)
                            )
                        )
                    )
            )

            FloatingBottomNavBar(
                activeTab = state.activeTab,
                onSelectTab = { tab ->
                    haptics.tick()
                    viewModel.selectTab(tab)
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )

            val supportsQuickAddMenu =
                state.activeTab == MainTab.OVERVIEW || state.activeTab == MainTab.CALENDAR

            AnimatedVisibility(
                visible = supportsQuickAddMenu && isQuickAddMenuExpanded,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(130)),
                modifier = Modifier.fillMaxSize()
            ) {
                val dismissInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                        .clickable(
                            interactionSource = dismissInteraction,
                            indication = null
                        ) { isQuickAddMenuExpanded = false }
                )
            }

            when (state.activeTab) {
                MainTab.OVERVIEW, MainTab.CALENDAR -> {
                    val targetDate = if (state.activeTab == MainTab.CALENDAR) {
                        state.selectedCalendarDate
                    } else {
                        null
                    }
                    QuickAddSpeedDialFab(
                        expanded = isQuickAddMenuExpanded,
                        onToggle = {
                            haptics.click()
                            isQuickAddMenuExpanded = !isQuickAddMenuExpanded
                        },
                        onAiChat = {
                            isQuickAddMenuExpanded = false
                            haptics.click()
                            viewModel.openQuickChat()
                        },
                        onAddDebt = {
                            isQuickAddMenuExpanded = false
                            haptics.click()
                            viewModel.openAddDebt(targetDate)
                        },
                        onAddExpense = {
                            isQuickAddMenuExpanded = false
                            haptics.click()
                            viewModel.openAddExpense(targetDate)
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 18.dp, bottom = 92.dp)
                    )
                }

                MainTab.SETTINGS -> Unit

                else -> ModernGradientFab(
                    onClick = {
                        haptics.click()
                        viewModel.openAddExpense()
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 18.dp, bottom = 92.dp)
                )
            }

            if (state.isDebtBookVisible) {
                DebtBookScreen(
                    currency = state.currency,
                    creditors = state.creditors,
                    summary = state.debtLedgerSummary,
                    onBack = {
                        haptics.tick()
                        viewModel.closeDebtBook()
                    },
                    onSaveCreditor = { editingId, name, phone, note, colorHex ->
                        haptics.heavyClick()
                        viewModel.saveCreditor(editingId, name, phone, note, colorHex) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (editingId == null) "Added creditor \"$name\"" else "Updated \"$name\""
                                )
                            }
                        }
                    },
                    onDeleteCreditor = { creditorId ->
                        haptics.click()
                        viewModel.deleteCreditor(creditorId)
                    },
                    onAddDebt = { creditorId, direction ->
                        haptics.click()
                        viewModel.openAddDebt(initialCreditorId = creditorId, initialDirection = direction)
                    },
                    onEditDebt = { debt ->
                        haptics.tick()
                        viewModel.openEditDebt(debt)
                    },
                    onDeleteDebt = deleteDebtWithFeedback,
                    onMarkDebtDone = markDebtDoneWithFeedback
                )
            }
        }
    }

    if (state.isQuickChatVisible) {
        QuickChatSheet(
            currency = state.currency,
            messages = state.quickChatMessages,
            pendingDraft = state.pendingQuickChatDraft,
            aiCoreAvailability = state.aiCoreAvailability,
            aiCoreDownloadBytes = state.aiCoreDownloadBytes,
            isProcessing = state.isQuickChatProcessing,
            onDismiss = viewModel::closeQuickChat,
            onSendMessage = { msg ->
                haptics.tick()
                viewModel.sendQuickChatMessage(msg)
            },
            onClearChat = {
                haptics.tick()
                viewModel.clearQuickChat()
            },
            onDownloadAiCore = {
                haptics.click()
                viewModel.downloadAiCoreModel()
            },
            onEditExpense = { expense ->
                haptics.tick()
                viewModel.openEditExpense(expense)
            },
            onEditDebt = { debt ->
                haptics.tick()
                viewModel.openEditDebt(debt)
            },
            onUndoRecord = { messageId ->
                haptics.click()
                viewModel.undoQuickChatRecord(messageId)
            },
            onOpenPaymentApp = { target ->
                haptics.click()
                viewModel.openPaymentApp(target)
            },
            onSelectPaymentApp = { messageId, target ->
                haptics.click()
                viewModel.selectQuickChatPaymentApp(messageId, target)
            }
        )
    }

    if (state.isEditorVisible) {
        ExpenseEditorSheet(
            editingExpense = state.editingExpense,
            initialDate = state.editorInitialDate,
            currency = state.currency,
            categories = state.allCategories,
            templates = state.templates,
            onDismiss = viewModel::closeEditor,
            onSave = { title, amountCents, category, wallet, date, note, saveAsTemplate ->
                haptics.heavyClick()
                viewModel.saveExpense(title, amountCents, category, wallet, date, note, saveAsTemplate)
            },
            onDelete = { expense ->
                deleteWithUndo(expense)
            }
        )
    }

    if (state.isCategoryBudgetsVisible) {
        CategoryBudgetsSheet(
            currency = state.currency,
            yearMonth = state.overviewMonth,
            monthlyBudgetCents = state.monthlyBudgetCents,
            categories = state.allCategories,
            monthExpenses = state.allExpenses,
            budgets = state.categoryBudgets,
            capacityWeights = state.categoryCapacityWeights,
            onSaveCapacityWeights = { weights ->
                haptics.heavyClick()
                viewModel.saveCategoryCapacityWeights(weights) { count ->
                    viewModel.closeCategoryBudgets()
                    scope.launch {
                        snackbarHostState.showSnackbar("Synced capacities for $count categories")
                    }
                }
            },
            onClearCapacityWeights = {
                haptics.click()
                viewModel.clearCategoryCapacityWeights()
                scope.launch {
                    snackbarHostState.showSnackbar("Category % auto-sync disabled")
                }
            },
            onUpsertBudget = { category, limitCents ->
                haptics.click()
                viewModel.upsertCategoryBudget(category, limitCents)
            },
            onClearBudget = { category ->
                haptics.tick()
                viewModel.clearCategoryBudget(category)
            },
            onDismiss = viewModel::closeCategoryBudgets
        )
    }

    if (state.isRecurringManagerVisible) {
        RecurringManagerSheet(
            currency = state.currency,
            categories = state.allCategories,
            rules = state.recurringRules,
            onSaveRule = { rule ->
                haptics.click()
                viewModel.saveRecurringRule(rule)
            },
            onDeleteRule = { id ->
                haptics.click()
                viewModel.deleteRecurringRule(id)
            },
            onPostNow = { rule ->
                haptics.heavyClick()
                viewModel.postRecurringRuleNow(rule)
                scope.launch {
                    snackbarHostState.showSnackbar("Posted \"${rule.title}\"")
                }
            },
            onDismiss = viewModel::closeRecurringManager
        )
    }

    if (state.isDebtEditorVisible) {
        DebtEditorSheet(
            editingDebt = state.editingDebt,
            initialDate = state.debtEditorInitialDate,
            initialCreditorId = state.debtEditorInitialCreditorId,
            initialDirection = state.debtEditorInitialDirection,
            currency = state.currency,
            creditors = state.creditors,
            onQuickCreateCreditor = { name, onCreated ->
                haptics.click()
                viewModel.saveCreditor(
                    editingId = null,
                    name = name,
                    phone = "",
                    note = "",
                    colorHex = CategoryPalette.colorSwatches[7],
                    onSaved = onCreated
                )
            },
            onDismiss = viewModel::closeDebtEditor,
            onSave = { title, amountCents, date, note, creditorId, direction ->
                haptics.heavyClick()
                viewModel.saveDebt(title, amountCents, date, note, creditorId, direction)
            },
            onMarkDone = markDebtDoneWithFeedback,
            onDelete = deleteDebtWithFeedback
        )
    }
}
