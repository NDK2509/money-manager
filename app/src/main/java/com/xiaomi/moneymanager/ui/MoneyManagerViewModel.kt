package com.xiaomi.moneymanager.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.xiaomi.moneymanager.ai.AiCoreDownloadEvent
import com.xiaomi.moneymanager.ai.AiCoreQuickChatService
import com.xiaomi.moneymanager.ai.PaymentAppLauncher
import com.xiaomi.moneymanager.data.CategoryPalette
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.ExpenseRepository
import com.xiaomi.moneymanager.data.FinanceRepository
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.data.PaymentWallet
import com.xiaomi.moneymanager.data.UserPreferences
import com.xiaomi.moneymanager.data.UserPreferencesRepository
import com.xiaomi.moneymanager.domain.AiCoreAvailability
import com.xiaomi.moneymanager.domain.CategoryBudget
import com.xiaomi.moneymanager.domain.CategoryBudgetStatus
import com.xiaomi.moneymanager.domain.CategoryCapacityEngine
import com.xiaomi.moneymanager.domain.CategoryCapacityStatus
import com.xiaomi.moneymanager.domain.CategoryCapacityWeights
import com.xiaomi.moneymanager.domain.CategorySlice
import com.xiaomi.moneymanager.domain.ChartBarPoint
import com.xiaomi.moneymanager.domain.ChartRangePreset
import com.xiaomi.moneymanager.domain.Creditor
import com.xiaomi.moneymanager.domain.Debt
import com.xiaomi.moneymanager.domain.DebtDirection
import com.xiaomi.moneymanager.domain.DebtLedgerEngine
import com.xiaomi.moneymanager.domain.DebtLedgerSummary
import com.xiaomi.moneymanager.domain.DurationComparisonResult
import com.xiaomi.moneymanager.domain.Expense
import com.xiaomi.moneymanager.domain.ExpenseAnalytics
import com.xiaomi.moneymanager.domain.ExpenseTemplate
import com.xiaomi.moneymanager.domain.JsonBackupCodec
import com.xiaomi.moneymanager.domain.MoneyBackupPayload
import com.xiaomi.moneymanager.domain.MonthTotal
import com.xiaomi.moneymanager.domain.MonthlyCalendarStats
import com.xiaomi.moneymanager.domain.MonthlyDuration
import com.xiaomi.moneymanager.domain.PaymentAppCatalog
import com.xiaomi.moneymanager.domain.PaymentAppTarget
import com.xiaomi.moneymanager.domain.QuickChatActionRecord
import com.xiaomi.moneymanager.domain.QuickChatDraft
import com.xiaomi.moneymanager.domain.QuickChatMessage
import com.xiaomi.moneymanager.domain.QuickChatParser
import com.xiaomi.moneymanager.domain.QuickChatRecordKind
import com.xiaomi.moneymanager.domain.QuickChatSender
import com.xiaomi.moneymanager.domain.RecurringEngine
import com.xiaomi.moneymanager.domain.RecurringRule
import com.xiaomi.moneymanager.domain.SpendForecast
import com.xiaomi.moneymanager.domain.SpendPaceStatus
import com.xiaomi.moneymanager.domain.SpendingInsight
import com.xiaomi.moneymanager.domain.UpcomingBill
import com.xiaomi.moneymanager.domain.WalletSlice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

enum class MainTab(val title: String) {
    OVERVIEW("Expenses"),
    CALENDAR("Calendar"),
    CHARTS("Charts"),
    COMPARE("Compare"),
    SETTINGS("Settings")
}

enum class ComparePreset(val label: String) {
    THIS_VS_LAST_MONTH("This vs Last Month"),
    LAST_3M_VS_PRIOR_3M("Last 3M vs Prior 3M"),
    THIS_YEAR_VS_LAST_YEAR("This Year vs Last Year")
}

data class MoneyManagerUiState(
    val currency: CurrencyConfig = CurrencyConfig.USD,
    val monthlyBudgetCents: Long = UserPreferences.DEFAULT_BUDGET_CENTS,
    val allExpenses: List<Expense> = emptyList(),
    val customCategories: List<ExpenseCategory> = emptyList(),
    val allCategories: List<ExpenseCategory> = ExpenseCategory.entries,
    val categoryBudgets: List<CategoryBudget> = emptyList(),
    val recurringRules: List<RecurringRule> = emptyList(),
    val templates: List<ExpenseTemplate> = emptyList(),
    val allDebts: List<Debt> = emptyList(),
    val creditors: List<Creditor> = emptyList(),
    val debtLedgerSummary: DebtLedgerSummary = DebtLedgerSummary(),
    val totalDebtCents: Long = 0L,
    val activeTab: MainTab = MainTab.OVERVIEW,

    // Overview tab
    val overviewMonth: YearMonth = YearMonth.now(),
    val overviewSearchQuery: String = "",
    val overviewCategoryFilter: ExpenseCategory? = null,
    val overviewWalletFilter: PaymentWallet? = null,
    val overviewTotalCents: Long = 0L,
    val overviewTransactionCount: Int = 0,
    val overviewDailyAvgCents: Long = 0L,
    val overviewFilteredExpenses: List<Expense> = emptyList(),
    val overviewCategoryBudgetStatuses: List<CategoryBudgetStatus> = emptyList(),
    val overviewUpcomingBills: List<UpcomingBill> = emptyList(),
    val overviewMonthlyCommitmentCents: Long = 0L,
    val overviewSpendForecast: SpendForecast = SpendForecast(
        isCurrentMonth = true,
        totalSpentCents = 0L,
        recurringPaidCents = 0L,
        upcomingRecurringCents = 0L,
        projectedMonthEndCents = 0L,
        safeDailyAllowanceCents = 0L,
        remainingDays = 0,
        paceStatus = SpendPaceStatus.ON_TRACK
    ),
    val overviewInsights: List<SpendingInsight> = emptyList(),
    val categoryCapacityWeights: CategoryCapacityWeights = CategoryCapacityWeights(),
    val overviewCategoryCapacityStatuses: List<CategoryCapacityStatus> = emptyList(),

    // Calendar tab
    val calendarMonth: YearMonth = YearMonth.now(),
    val selectedCalendarDate: LocalDate = LocalDate.now(),
    val calendarStats: MonthlyCalendarStats = ExpenseAnalytics.computeMonthlyCalendarStats(
        emptyList(),
        YearMonth.now()
    ),
    val selectedDateExpenses: List<Expense> = emptyList(),
    val calendarScheduledDates: Map<LocalDate, List<RecurringRule>> = emptyMap(),
    val selectedDateScheduledRules: List<RecurringRule> = emptyList(),
    val calendarDailyDebtTotals: Map<LocalDate, Long> = emptyMap(),
    val calendarMonthDebtTotalCents: Long = 0L,
    val calendarDailyOwedToMeTotals: Map<LocalDate, Long> = emptyMap(),
    val calendarMonthOwedToMeTotalCents: Long = 0L,
    val selectedDateDebts: List<Debt> = emptyList(),

    // Charts tab
    val chartPreset: ChartRangePreset = ChartRangePreset.ONE_MONTH,
    val chartDuration: MonthlyDuration = MonthlyDuration.singleMonth(YearMonth.now()),
    val chartExpenses: List<Expense> = emptyList(),
    val chartCategorySlices: List<CategorySlice> = emptyList(),
    val chartWalletSlices: List<WalletSlice> = emptyList(),
    val chartCategoryBudgetStatuses: Map<ExpenseCategory, CategoryBudgetStatus> = emptyMap(),
    val chartDailySeries: List<ChartBarPoint> = emptyList(),
    val chartMonthlySeries: List<MonthTotal> = emptyList(),
    val chartTotalCents: Long = 0L,
    val selectedChartCategory: ExpenseCategory? = null,

    // Compare tab
    val comparePeriodA: MonthlyDuration = MonthlyDuration.singleMonth(YearMonth.now().minusMonths(1)),
    val comparePeriodB: MonthlyDuration = MonthlyDuration.singleMonth(YearMonth.now()),
    val comparisonResult: DurationComparisonResult = ExpenseAnalytics.compareMonthlyDurations(
        emptyList(),
        MonthlyDuration.singleMonth(YearMonth.now().minusMonths(1)),
        MonthlyDuration.singleMonth(YearMonth.now())
    ),

    // Modals
    val isEditorVisible: Boolean = false,
    val editingExpense: Expense? = null,
    val editorInitialDate: LocalDate = LocalDate.now(),
    val isCategoryBudgetsVisible: Boolean = false,
    val isRecurringManagerVisible: Boolean = false,
    val isDebtBookVisible: Boolean = false,
    val isDebtEditorVisible: Boolean = false,
    val editingDebt: Debt? = null,
    val debtEditorInitialDate: LocalDate = LocalDate.now(),
    val debtEditorInitialCreditorId: Long? = null,
    val debtEditorInitialDirection: DebtDirection = DebtDirection.I_OWE,
    val pendingRestorePayload: MoneyBackupPayload? = null,

    // AI Quick Chat
    val isQuickChatVisible: Boolean = false,
    val quickChatMessages: List<QuickChatMessage> = emptyList(),
    val pendingQuickChatDraft: QuickChatDraft? = null,
    val aiCoreAvailability: AiCoreAvailability = AiCoreAvailability.CHECKING,
    val aiCoreDownloadBytes: Long? = null,
    val isQuickChatProcessing: Boolean = false
)

private data class QuickChatSessionState(
    val isVisible: Boolean = false,
    val messages: List<QuickChatMessage> = emptyList(),
    val pendingDraft: QuickChatDraft? = null,
    val availability: AiCoreAvailability = AiCoreAvailability.CHECKING,
    val downloadBytes: Long? = null,
    val isProcessing: Boolean = false
)

private data class FinanceBundle(
    val expenses: List<Expense>,
    val customCategories: List<ExpenseCategory>,
    val categoryBudgets: List<CategoryBudget>,
    val recurringRules: List<RecurringRule>,
    val templates: List<ExpenseTemplate>,
    val debts: List<Debt>,
    val creditors: List<Creditor>
)

private data class FilterState(
    val activeTab: MainTab = MainTab.OVERVIEW,
    val overviewMonth: YearMonth = YearMonth.now(),
    val overviewSearchQuery: String = "",
    val overviewCategoryFilter: ExpenseCategory? = null,
    val overviewWalletFilter: PaymentWallet? = null,
    val calendarMonth: YearMonth = YearMonth.now(),
    val selectedCalendarDate: LocalDate = LocalDate.now(),
    val chartPreset: ChartRangePreset = ChartRangePreset.ONE_MONTH,
    val chartDuration: MonthlyDuration = MonthlyDuration.singleMonth(YearMonth.now()),
    val selectedChartCategory: ExpenseCategory? = null,
    val comparePeriodA: MonthlyDuration = MonthlyDuration.singleMonth(YearMonth.now().minusMonths(1)),
    val comparePeriodB: MonthlyDuration = MonthlyDuration.singleMonth(YearMonth.now()),
    val isEditorVisible: Boolean = false,
    val editingExpense: Expense? = null,
    val editorInitialDate: LocalDate = LocalDate.now(),
    val isCategoryBudgetsVisible: Boolean = false,
    val isRecurringManagerVisible: Boolean = false,
    val isDebtBookVisible: Boolean = false,
    val isDebtEditorVisible: Boolean = false,
    val editingDebt: Debt? = null,
    val debtEditorInitialDate: LocalDate = LocalDate.now(),
    val debtEditorInitialCreditorId: Long? = null,
    val debtEditorInitialDirection: DebtDirection = DebtDirection.I_OWE,
    val pendingRestorePayload: MoneyBackupPayload? = null
)

class MoneyManagerViewModel(
    private val expenseRepository: ExpenseRepository,
    private val financeRepository: FinanceRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val aiQuickChatService: AiCoreQuickChatService? = null,
    private val paymentAppLauncher: PaymentAppLauncher? = null
) : ViewModel() {

    private val filterState = MutableStateFlow(FilterState())
    private val quickChatState = MutableStateFlow(QuickChatSessionState())
    private val _paymentAppLaunchEvents = MutableSharedFlow<PaymentAppTarget>(extraBufferCapacity = 1)
    val paymentAppLaunchEvents: SharedFlow<PaymentAppTarget> = _paymentAppLaunchEvents.asSharedFlow()

    @Volatile
    private var installedPaymentApps: List<PaymentAppTarget> = emptyList()

    private val financeBundleFlow = combine(
        combine(
            expenseRepository.observeAllExpenses(),
            financeRepository.observeCustomCategories(),
            financeRepository.observeCreditors(),
            ::Triple
        ),
        financeRepository.observeCategoryBudgets(),
        financeRepository.observeRecurringRules(),
        financeRepository.observeTemplates(),
        financeRepository.observeDebts()
    ) { (expenses, customCategories, creditors), categoryBudgets, recurringRules, templates, debts ->
        FinanceBundle(
            expenses = expenses,
            customCategories = customCategories,
            categoryBudgets = categoryBudgets,
            recurringRules = recurringRules,
            templates = templates,
            debts = debts,
            creditors = creditors
        )
    }

    val uiState: StateFlow<MoneyManagerUiState> = combine(
        financeBundleFlow,
        preferencesRepository.preferencesFlow,
        combine(filterState, quickChatState, ::Pair)
    ) { bundle, prefs, (filters, chatState) ->
        val today = LocalDate.now()
        val expenses = bundle.expenses
        val customCategories = bundle.customCategories
        val allCategories = ExpenseCategory.entries + customCategories
        val categoryBudgets = bundle.categoryBudgets
        val recurringRules = bundle.recurringRules
        val templates = bundle.templates
        val debts = bundle.debts
        val creditors = bundle.creditors
        val activeDebts = debts.filter { !it.isPaid }
        val debtLedgerSummary = DebtLedgerEngine.computeSummary(creditors, debts)
        val totalDebtCents = debtLedgerSummary.totalActiveDebtCents

        // Overview calculations
        val overviewMonthExpenses = expenses.filter { YearMonth.from(it.date) == filters.overviewMonth }
        val previousMonthExpenses = expenses.filter {
            YearMonth.from(it.date) == filters.overviewMonth.minusMonths(1)
        }
        val overviewTotal = overviewMonthExpenses.sumOf { it.amountCents }
        val overviewElapsedDays = if (filters.overviewMonth == YearMonth.from(today)) {
            today.dayOfMonth.coerceAtLeast(1)
        } else {
            filters.overviewMonth.lengthOfMonth()
        }
        val overviewDailyAvg = if (overviewTotal > 0L) overviewTotal / overviewElapsedDays else 0L

        val query = filters.overviewSearchQuery.trim()
        val overviewFiltered = overviewMonthExpenses.filter { expense ->
            val matchesCat = filters.overviewCategoryFilter == null || expense.category == filters.overviewCategoryFilter
            val matchesWallet = filters.overviewWalletFilter == null || expense.wallet == filters.overviewWalletFilter
            val matchesQuery = query.isEmpty() ||
                expense.title.contains(query, ignoreCase = true) ||
                expense.note.contains(query, ignoreCase = true) ||
                expense.category.displayName.contains(query, ignoreCase = true) ||
                expense.wallet.displayName.contains(query, ignoreCase = true)
            matchesCat && matchesWallet && matchesQuery
        }

        val overviewBudgetStatuses = ExpenseAnalytics.computeCategoryBudgetStatuses(
            expenses = overviewMonthExpenses,
            yearMonth = filters.overviewMonth,
            budgets = categoryBudgets
        )
        val upcomingBills = RecurringEngine.computeUpcomingBills(
            rules = recurringRules,
            today = today,
            windowDays = 14
        )
        val monthlyCommitment = RecurringEngine.computeMonthlyCommitmentCents(recurringRules)
        val spendForecast = ExpenseAnalytics.computeSpendForecast(
            expenses = overviewMonthExpenses,
            yearMonth = filters.overviewMonth,
            monthlyBudgetCents = prefs.monthlyBudgetCents,
            recurringRules = recurringRules,
            today = today
        )
        val insights = ExpenseAnalytics.computeSpendingInsights(
            expenses = overviewMonthExpenses,
            yearMonth = filters.overviewMonth,
            previousMonthExpenses = previousMonthExpenses,
            monthlyBudgetCents = prefs.monthlyBudgetCents,
            categoryBudgetStatuses = overviewBudgetStatuses,
            forecast = spendForecast,
            today = today,
            currency = prefs.currency
        )
        val capacityStatuses = CategoryCapacityEngine.computeStatuses(
            monthlyBudgetCents = prefs.monthlyBudgetCents,
            monthExpenses = overviewMonthExpenses,
            weights = prefs.categoryCapacityWeights,
            allCategories = allCategories
        )

        // Calendar calculations
        val calendarStats = ExpenseAnalytics.computeMonthlyCalendarStats(
            expenses = expenses,
            yearMonth = filters.calendarMonth,
            today = today
        )
        val selectedDateExpenses = expenses.filter { it.date == filters.selectedCalendarDate }
        val calendarScheduledDates = RecurringEngine.computeScheduledDatesInMonth(
            rules = recurringRules,
            yearMonth = filters.calendarMonth
        )
        val selectedDateScheduledRules = calendarScheduledDates[filters.selectedCalendarDate].orEmpty()
        val monthDebts = activeDebts.filter { YearMonth.from(it.date) == filters.calendarMonth }
        val monthIOweDebts = monthDebts.filter { it.direction == DebtDirection.I_OWE }
        val monthOwedToMeDebts = monthDebts.filter { it.direction == DebtDirection.OWED_TO_ME }
        val calendarDailyDebtTotals = monthIOweDebts
            .groupBy { it.date }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }
        val calendarMonthDebtTotal = monthIOweDebts.sumOf { it.amountCents }
        val calendarDailyOwedToMeTotals = monthOwedToMeDebts
            .groupBy { it.date }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }
        val calendarMonthOwedToMeTotal = monthOwedToMeDebts.sumOf { it.amountCents }
        val selectedDateDebts = activeDebts.filter { it.date == filters.selectedCalendarDate }

        // Charts calculations
        val chartExpenses = ExpenseAnalytics.filterByDuration(expenses, filters.chartDuration)
        val chartSlices = ExpenseAnalytics.computeCategoryBreakdown(chartExpenses)
        val chartWalletSlices = ExpenseAnalytics.computeWalletBreakdown(chartExpenses)
        val chartCategoryBudgetMap = if (filters.chartDuration.isSingleMonth) {
            ExpenseAnalytics.computeCategoryBudgetStatuses(
                expenses = chartExpenses,
                yearMonth = filters.chartDuration.start,
                budgets = categoryBudgets
            ).associateBy { it.category }
        } else {
            emptyMap()
        }
        val chartTotal = chartExpenses.sumOf { it.amountCents }
        val chartDaily = if (filters.chartDuration.isSingleMonth) {
            ExpenseAnalytics.computeDailySeries(chartExpenses, filters.chartDuration.start)
        } else {
            emptyList()
        }
        val chartMonthly = if (!filters.chartDuration.isSingleMonth) {
            ExpenseAnalytics.computeMonthlySeries(chartExpenses, filters.chartDuration)
        } else {
            emptyList()
        }
        val validSelectedChartCat = filters.selectedChartCategory?.takeIf { cat ->
            chartSlices.any { it.category == cat }
        }

        // Compare calculations
        val comparison = ExpenseAnalytics.compareMonthlyDurations(
            expenses = expenses,
            periodA = filters.comparePeriodA,
            periodB = filters.comparePeriodB
        )

        MoneyManagerUiState(
            currency = prefs.currency,
            monthlyBudgetCents = prefs.monthlyBudgetCents,
            allExpenses = expenses,
            customCategories = customCategories,
            allCategories = allCategories,
            categoryBudgets = categoryBudgets,
            recurringRules = recurringRules,
            templates = templates,
            allDebts = debts,
            creditors = creditors,
            debtLedgerSummary = debtLedgerSummary,
            totalDebtCents = totalDebtCents,
            activeTab = filters.activeTab,
            overviewMonth = filters.overviewMonth,
            overviewSearchQuery = filters.overviewSearchQuery,
            overviewCategoryFilter = filters.overviewCategoryFilter,
            overviewWalletFilter = filters.overviewWalletFilter,
            overviewTotalCents = overviewTotal,
            overviewTransactionCount = overviewMonthExpenses.size,
            overviewDailyAvgCents = overviewDailyAvg,
            overviewFilteredExpenses = overviewFiltered,
            overviewCategoryBudgetStatuses = overviewBudgetStatuses,
            overviewUpcomingBills = upcomingBills,
            overviewMonthlyCommitmentCents = monthlyCommitment,
            overviewSpendForecast = spendForecast,
            overviewInsights = insights,
            categoryCapacityWeights = prefs.categoryCapacityWeights,
            overviewCategoryCapacityStatuses = capacityStatuses,
            calendarMonth = filters.calendarMonth,
            selectedCalendarDate = filters.selectedCalendarDate,
            calendarStats = calendarStats,
            selectedDateExpenses = selectedDateExpenses,
            calendarScheduledDates = calendarScheduledDates,
            selectedDateScheduledRules = selectedDateScheduledRules,
            calendarDailyDebtTotals = calendarDailyDebtTotals,
            calendarMonthDebtTotalCents = calendarMonthDebtTotal,
            calendarDailyOwedToMeTotals = calendarDailyOwedToMeTotals,
            calendarMonthOwedToMeTotalCents = calendarMonthOwedToMeTotal,
            selectedDateDebts = selectedDateDebts,
            chartPreset = filters.chartPreset,
            chartDuration = filters.chartDuration,
            chartExpenses = chartExpenses,
            chartCategorySlices = chartSlices,
            chartWalletSlices = chartWalletSlices,
            chartCategoryBudgetStatuses = chartCategoryBudgetMap,
            chartDailySeries = chartDaily,
            chartMonthlySeries = chartMonthly,
            chartTotalCents = chartTotal,
            selectedChartCategory = validSelectedChartCat,
            comparePeriodA = filters.comparePeriodA,
            comparePeriodB = filters.comparePeriodB,
            comparisonResult = comparison,
            isEditorVisible = filters.isEditorVisible,
            editingExpense = filters.editingExpense,
            editorInitialDate = filters.editorInitialDate,
            isCategoryBudgetsVisible = filters.isCategoryBudgetsVisible,
            isRecurringManagerVisible = filters.isRecurringManagerVisible,
            isDebtBookVisible = filters.isDebtBookVisible,
            isDebtEditorVisible = filters.isDebtEditorVisible,
            editingDebt = filters.editingDebt,
            debtEditorInitialDate = filters.debtEditorInitialDate,
            debtEditorInitialCreditorId = filters.debtEditorInitialCreditorId,
            debtEditorInitialDirection = filters.debtEditorInitialDirection,
            pendingRestorePayload = filters.pendingRestorePayload,
            isQuickChatVisible = chatState.isVisible,
            quickChatMessages = chatState.messages,
            pendingQuickChatDraft = chatState.pendingDraft,
            aiCoreAvailability = chatState.availability,
            aiCoreDownloadBytes = chatState.downloadBytes,
            isQuickChatProcessing = chatState.isProcessing
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MoneyManagerUiState()
    )

    init {
        viewModelScope.launch {
            financeRepository.syncDueRecurringRules(LocalDate.now())
        }
    }

    fun selectTab(tab: MainTab) {
        filterState.update { it.copy(activeTab = tab) }
    }

    // --- Overview actions ---

    fun shiftOverviewMonth(deltaMonths: Long) {
        filterState.update { it.copy(overviewMonth = it.overviewMonth.plusMonths(deltaMonths)) }
    }

    fun setOverviewSearchQuery(query: String) {
        filterState.update { it.copy(overviewSearchQuery = query) }
    }

    fun toggleOverviewCategoryFilter(category: ExpenseCategory?) {
        filterState.update { state ->
            val next = if (state.overviewCategoryFilter == category) null else category
            state.copy(overviewCategoryFilter = next)
        }
    }

    fun toggleOverviewWalletFilter(wallet: PaymentWallet?) {
        filterState.update { state ->
            val next = if (state.overviewWalletFilter == wallet) null else wallet
            state.copy(overviewWalletFilter = next)
        }
    }

    // --- Calendar actions ---

    fun shiftCalendarMonth(deltaMonths: Long) {
        filterState.update { state ->
            val nextMonth = state.calendarMonth.plusMonths(deltaMonths)
            val today = LocalDate.now()
            val nextDate = if (nextMonth == YearMonth.from(today)) {
                today
            } else {
                nextMonth.atDay(1)
            }
            state.copy(calendarMonth = nextMonth, selectedCalendarDate = nextDate)
        }
    }

    fun jumpCalendarToToday() {
        val today = LocalDate.now()
        filterState.update {
            it.copy(
                calendarMonth = YearMonth.from(today),
                selectedCalendarDate = today
            )
        }
    }

    fun selectCalendarDate(date: LocalDate) {
        filterState.update {
            it.copy(
                calendarMonth = YearMonth.from(date),
                selectedCalendarDate = date
            )
        }
    }

    // --- Charts actions ---

    fun setChartPreset(preset: ChartRangePreset) {
        val currentMonth = YearMonth.now()
        filterState.update { state ->
            val nextDuration = when (preset) {
                ChartRangePreset.ONE_MONTH -> MonthlyDuration.singleMonth(state.chartDuration.end)
                ChartRangePreset.THREE_MONTHS -> MonthlyDuration.of(currentMonth.minusMonths(2), currentMonth)
                ChartRangePreset.SIX_MONTHS -> MonthlyDuration.of(currentMonth.minusMonths(5), currentMonth)
                ChartRangePreset.ONE_YEAR -> MonthlyDuration.of(currentMonth.minusMonths(11), currentMonth)
                ChartRangePreset.CUSTOM -> state.chartDuration
            }
            state.copy(
                chartPreset = preset,
                chartDuration = nextDuration,
                selectedChartCategory = null
            )
        }
    }

    fun shiftChartSingleMonth(deltaMonths: Long) {
        filterState.update { state ->
            val nextMonth = state.chartDuration.start.plusMonths(deltaMonths)
            state.copy(
                chartPreset = ChartRangePreset.ONE_MONTH,
                chartDuration = MonthlyDuration.singleMonth(nextMonth),
                selectedChartCategory = null
            )
        }
    }

    fun setCustomChartDuration(duration: MonthlyDuration) {
        filterState.update {
            it.copy(
                chartPreset = if (duration.isSingleMonth) ChartRangePreset.ONE_MONTH else ChartRangePreset.CUSTOM,
                chartDuration = duration,
                selectedChartCategory = null
            )
        }
    }

    fun toggleChartCategorySelection(category: ExpenseCategory?) {
        filterState.update { state ->
            val next = if (state.selectedChartCategory == category) null else category
            state.copy(selectedChartCategory = next)
        }
    }

    // --- Compare actions ---

    fun setComparePeriodA(duration: MonthlyDuration) {
        filterState.update { it.copy(comparePeriodA = duration) }
    }

    fun setComparePeriodB(duration: MonthlyDuration) {
        filterState.update { it.copy(comparePeriodB = duration) }
    }

    fun swapComparePeriods() {
        filterState.update { state ->
            state.copy(
                comparePeriodA = state.comparePeriodB,
                comparePeriodB = state.comparePeriodA
            )
        }
    }

    fun applyComparePreset(preset: ComparePreset) {
        val now = YearMonth.now()
        val (a, b) = when (preset) {
            ComparePreset.THIS_VS_LAST_MONTH -> {
                MonthlyDuration.singleMonth(now.minusMonths(1)) to MonthlyDuration.singleMonth(now)
            }
            ComparePreset.LAST_3M_VS_PRIOR_3M -> {
                MonthlyDuration.of(now.minusMonths(5), now.minusMonths(3)) to
                    MonthlyDuration.of(now.minusMonths(2), now)
            }
            ComparePreset.THIS_YEAR_VS_LAST_YEAR -> {
                val lastYearStart = YearMonth.of(now.year - 1, 1)
                val lastYearSameMonth = YearMonth.of(now.year - 1, now.month)
                val thisYearStart = YearMonth.of(now.year, 1)
                MonthlyDuration.of(lastYearStart, lastYearSameMonth) to
                    MonthlyDuration.of(thisYearStart, now)
            }
        }
        filterState.update { it.copy(comparePeriodA = a, comparePeriodB = b) }
    }

    // --- Editor & CRUD actions ---

    fun openAddExpense(initialDate: LocalDate? = null) {
        val state = filterState.value
        val resolvedDate = initialDate ?: when (state.activeTab) {
            MainTab.CALENDAR -> state.selectedCalendarDate
            MainTab.OVERVIEW -> {
                val today = LocalDate.now()
                if (state.overviewMonth == YearMonth.from(today)) today else state.overviewMonth.atDay(1)
            }
            else -> LocalDate.now()
        }
        filterState.update {
            it.copy(
                isEditorVisible = true,
                editingExpense = null,
                editorInitialDate = resolvedDate
            )
        }
    }

    fun openEditExpense(expense: Expense) {
        filterState.update {
            it.copy(
                isEditorVisible = true,
                editingExpense = expense,
                editorInitialDate = expense.date
            )
        }
    }

    fun closeEditor() {
        filterState.update { it.copy(isEditorVisible = false, editingExpense = null) }
    }

    fun saveExpense(
        title: String,
        amountCents: Long,
        category: ExpenseCategory,
        wallet: PaymentWallet,
        date: LocalDate,
        note: String,
        saveAsTemplate: Boolean = false
    ) {
        val existing = filterState.value.editingExpense
        val resolvedTitle = title.trim().ifEmpty { category.displayName }
        val resolvedNote = note.trim()
        val item = Expense(
            id = existing?.id ?: 0L,
            title = resolvedTitle,
            amountCents = amountCents,
            category = category,
            date = date,
            note = resolvedNote,
            createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
            wallet = wallet,
            recurringRuleId = existing?.recurringRuleId
        )
        viewModelScope.launch {
            expenseRepository.saveExpense(item)
            if (saveAsTemplate && existing == null) {
                financeRepository.saveTemplate(
                    ExpenseTemplate(
                        title = resolvedTitle,
                        amountCents = amountCents,
                        category = category,
                        wallet = wallet,
                        note = resolvedNote,
                        usageCount = 1
                    )
                )
            }
        }
        closeEditor()
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            expenseRepository.deleteExpense(expense.id)
        }
        if (filterState.value.editingExpense?.id == expense.id) {
            closeEditor()
        }
    }

    fun restoreExpense(expense: Expense) {
        viewModelScope.launch {
            expenseRepository.restoreExpense(expense)
        }
    }

    // --- Quick Templates (F6) ---

    fun logFromTemplate(template: ExpenseTemplate, onLogged: (Expense) -> Unit) {
        val today = LocalDate.now()
        viewModelScope.launch {
            val newId = financeRepository.logFromTemplate(template, today)
            val created = Expense(
                id = newId,
                title = template.title,
                amountCents = template.amountCents,
                category = template.category,
                date = today,
                note = template.note,
                wallet = template.wallet
            )
            onLogged(created)
        }
    }

    fun deleteTemplate(id: Long) {
        viewModelScope.launch {
            financeRepository.deleteTemplate(id)
        }
    }

    // --- Category Budgets (F3) ---

    fun openCategoryBudgets() {
        filterState.update { it.copy(isCategoryBudgetsVisible = true) }
    }

    fun closeCategoryBudgets() {
        filterState.update { it.copy(isCategoryBudgetsVisible = false) }
    }

    fun upsertCategoryBudget(category: ExpenseCategory, monthlyLimitCents: Long) {
        viewModelScope.launch {
            financeRepository.upsertCategoryBudget(category, monthlyLimitCents)
        }
    }

    fun clearCategoryBudget(category: ExpenseCategory) {
        viewModelScope.launch {
            financeRepository.deleteCategoryBudget(category)
        }
    }

    // --- Recurring Manager (F4) ---

    fun openRecurringManager() {
        filterState.update { it.copy(isRecurringManagerVisible = true) }
    }

    fun closeRecurringManager() {
        filterState.update { it.copy(isRecurringManagerVisible = false) }
    }

    fun saveRecurringRule(rule: RecurringRule) {
        viewModelScope.launch {
            financeRepository.saveRecurringRule(rule)
            financeRepository.syncDueRecurringRules(LocalDate.now())
        }
    }

    fun deleteRecurringRule(id: Long) {
        viewModelScope.launch {
            financeRepository.deleteRecurringRule(id)
        }
    }

    fun postRecurringRuleNow(rule: RecurringRule) {
        viewModelScope.launch {
            financeRepository.postRecurringRuleNow(rule, LocalDate.now())
        }
    }

    // --- Debt Book, Creditors & Day-by-Day Debts ---

    fun openDebtBook() {
        filterState.update { it.copy(isDebtBookVisible = true) }
    }

    fun closeDebtBook() {
        filterState.update { it.copy(isDebtBookVisible = false) }
    }

    fun saveCreditor(
        editingId: Long?,
        name: String,
        phone: String,
        note: String,
        colorHex: Long,
        onSaved: (Long) -> Unit = {}
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return
        val existing = editingId?.let { id -> uiState.value.creditors.firstOrNull { it.id == id } }
        val creditor = Creditor(
            id = existing?.id ?: 0L,
            name = trimmedName,
            phone = phone.trim(),
            note = note.trim(),
            colorHex = colorHex,
            createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis()
        )
        viewModelScope.launch {
            val savedId = financeRepository.saveCreditor(creditor)
            onSaved(savedId)
        }
    }

    fun deleteCreditor(creditorId: Long) {
        viewModelScope.launch {
            financeRepository.deleteCreditor(creditorId)
        }
    }

    fun openAddDebt(
        initialDate: LocalDate? = null,
        initialCreditorId: Long? = null,
        initialDirection: DebtDirection = DebtDirection.I_OWE
    ) {
        val state = filterState.value
        val resolvedDate = initialDate ?: when (state.activeTab) {
            MainTab.CALENDAR -> state.selectedCalendarDate
            else -> LocalDate.now()
        }
        filterState.update {
            it.copy(
                isDebtEditorVisible = true,
                editingDebt = null,
                debtEditorInitialDate = resolvedDate,
                debtEditorInitialCreditorId = initialCreditorId,
                debtEditorInitialDirection = initialDirection
            )
        }
    }

    fun openEditDebt(debt: Debt) {
        // Paid (Done) debts are saved to immutable History and cannot be edited.
        if (debt.isPaid) return
        filterState.update {
            it.copy(
                isDebtEditorVisible = true,
                editingDebt = debt,
                debtEditorInitialDate = debt.date,
                debtEditorInitialCreditorId = debt.creditorId,
                debtEditorInitialDirection = debt.direction
            )
        }
    }

    fun closeDebtEditor() {
        filterState.update {
            it.copy(
                isDebtEditorVisible = false,
                editingDebt = null,
                debtEditorInitialCreditorId = null,
                debtEditorInitialDirection = DebtDirection.I_OWE
            )
        }
    }

    fun saveDebt(
        title: String,
        amountCents: Long,
        date: LocalDate,
        note: String,
        creditorId: Long?,
        direction: DebtDirection
    ) {
        val existing = filterState.value.editingDebt
        if (existing?.isPaid == true) {
            closeDebtEditor()
            return
        }
        val creditorName = creditorId?.let { id ->
            uiState.value.creditors.firstOrNull { it.id == id }?.name
        }.orEmpty()
        val resolvedTitle = title.trim().ifEmpty {
            when {
                creditorName.isNotEmpty() && direction == DebtDirection.OWED_TO_ME -> "$creditorName owes me"
                creditorName.isNotEmpty() -> "Debt - $creditorName"
                direction == DebtDirection.OWED_TO_ME -> "Owed to Me"
                else -> "Debt"
            }
        }
        val debt = Debt(
            id = existing?.id ?: 0L,
            title = resolvedTitle,
            amountCents = amountCents,
            date = date,
            note = note.trim(),
            createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
            creditorId = creditorId,
            creditorName = creditorName,
            isPaid = false,
            paidAtMillis = null,
            direction = direction
        )
        viewModelScope.launch {
            financeRepository.saveDebt(debt)
        }
        closeDebtEditor()
    }

    fun markDebtDone(debt: Debt, onMarked: () -> Unit = {}) {
        if (debt.isPaid) return
        viewModelScope.launch {
            val changed = financeRepository.markDebtPaid(debt.id)
            if (changed) {
                onMarked()
            }
        }
        if (filterState.value.editingDebt?.id == debt.id) {
            closeDebtEditor()
        }
    }

    fun deleteDebt(debt: Debt) {
        if (debt.isPaid) return
        viewModelScope.launch {
            financeRepository.deleteDebt(debt.id)
        }
        if (filterState.value.editingDebt?.id == debt.id) {
            closeDebtEditor()
        }
    }

    // --- Custom Categories (CRUD) ---

    fun saveCustomCategory(
        editingId: String?,
        name: String,
        colorHex: Long,
        iconKey: String
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return
        val resolvedId = editingId?.takeIf { it.isNotBlank() && !ExpenseCategory.isBuiltInId(it) }
            ?: "custom_${System.currentTimeMillis()}"
        viewModelScope.launch {
            financeRepository.upsertCustomCategory(
                ExpenseCategory(
                    id = resolvedId,
                    displayName = trimmedName,
                    colorHex = colorHex,
                    iconKey = iconKey,
                    isBuiltIn = false
                )
            )
        }
    }

    fun deleteCustomCategory(categoryId: String) {
        if (ExpenseCategory.isBuiltInId(categoryId)) return
        filterState.update { state ->
            state.copy(
                overviewCategoryFilter = state.overviewCategoryFilter?.takeIf { it.id != categoryId },
                selectedChartCategory = state.selectedChartCategory?.takeIf { it.id != categoryId }
            )
        }
        viewModelScope.launch {
            financeRepository.deleteCustomCategory(categoryId)
            val prefs = preferencesRepository.preferencesFlow.first()
            val weights = prefs.categoryCapacityWeights
            if (weights.weightFor(categoryId) > 0) {
                val updatedWeights = weights.withoutCategoryReassigningToOther(categoryId)
                preferencesRepository.setCategoryCapacityWeights(updatedWeights)
                if (updatedWeights.isValidTotal) {
                    val remainingCategories = uiState.value.allCategories.filter { it.id != categoryId }
                    val splits = CategoryCapacityEngine.computeCategoryCapSplits(
                        monthlyBudgetCents = prefs.monthlyBudgetCents,
                        weights = updatedWeights,
                        allCategories = remainingCategories
                    )
                    financeRepository.replaceCategoryBudgets(splits)
                }
            }
        }
    }

    // --- Settings, Backup/Restore & Data utilities ---

    fun setCurrency(currency: CurrencyConfig) {
        viewModelScope.launch {
            preferencesRepository.setCurrency(currency)
        }
    }

    fun setMonthlyBudget(budgetCents: Long) {
        viewModelScope.launch {
            preferencesRepository.setMonthlyBudgetCents(budgetCents)
            val currentState = uiState.value
            val weights = currentState.categoryCapacityWeights
            if (weights.isValidTotal) {
                val splits = CategoryCapacityEngine.computeCategoryCapSplits(
                    monthlyBudgetCents = budgetCents,
                    weights = weights,
                    allCategories = currentState.allCategories
                )
                financeRepository.replaceCategoryBudgets(splits)
            }
        }
    }

    // --- Percentage-Weighted Category Capacity Sync ---

    fun saveCategoryCapacityWeights(
        weights: CategoryCapacityWeights,
        onSynced: (Int) -> Unit = {}
    ) {
        if (!weights.isValidTotal) return
        val currentState = uiState.value
        val splits = CategoryCapacityEngine.computeCategoryCapSplits(
            monthlyBudgetCents = currentState.monthlyBudgetCents,
            weights = weights,
            allCategories = currentState.allCategories
        )
        viewModelScope.launch {
            preferencesRepository.setCategoryCapacityWeights(weights)
            financeRepository.replaceCategoryBudgets(splits)
            onSynced(splits.size)
        }
    }

    fun clearCategoryCapacityWeights() {
        viewModelScope.launch {
            preferencesRepository.setCategoryCapacityWeights(CategoryCapacityWeights())
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            financeRepository.clearAllData()
        }
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val prefs = preferencesRepository.preferencesFlow.first()
        val payload = financeRepository.buildBackupPayload(prefs)
        JsonBackupCodec.encode(payload)
    }

    fun setPendingRestorePayload(payload: MoneyBackupPayload?) {
        filterState.update { it.copy(pendingRestorePayload = payload) }
    }

    fun confirmRestore(replaceAll: Boolean, onComplete: () -> Unit = {}) {
        val payload = filterState.value.pendingRestorePayload ?: return
        filterState.update { it.copy(pendingRestorePayload = null) }
        viewModelScope.launch {
            financeRepository.restoreBackup(payload, replaceAll)
            if (replaceAll) {
                preferencesRepository.setCurrency(CurrencyConfig.fromCode(payload.preferences.currencyCode))
                preferencesRepository.setMonthlyBudgetCents(payload.preferences.monthlyBudgetCents)
                val restoredWeights = CategoryCapacityWeights.decode(payload.preferences.categoryCapacityWeights)
                preferencesRepository.setCategoryCapacityWeights(restoredWeights)
            }
            financeRepository.syncDueRecurringRules(LocalDate.now())
            onComplete()
        }
    }

    // --- AI Quick Chat (AICore + Smart Local Parser) ---

    fun openQuickChat() {
        quickChatState.update { state ->
            val seededMessages = if (state.messages.isEmpty()) {
                listOf(
                    QuickChatMessage(
                        sender = QuickChatSender.ASSISTANT,
                        text = "Type an expense or debt to auto-save — e.g. \"Lunch \$15 via card\", \"Owe Alex \$50\", or \"Sam owes me \$30\"."
                    )
                )
            } else {
                state.messages
            }
            state.copy(isVisible = true, messages = seededMessages)
        }
        refreshAiCoreAvailability()
        refreshInstalledPaymentApps()
    }

    private fun refreshInstalledPaymentApps() {
        val launcher = paymentAppLauncher ?: return
        viewModelScope.launch {
            installedPaymentApps = launcher.discoverInstalledPaymentApps()
        }
    }

    fun openPaymentApp(target: PaymentAppTarget) {
        _paymentAppLaunchEvents.tryEmit(target)
    }

    fun closeQuickChat() {
        quickChatState.update { it.copy(isVisible = false) }
    }

    fun clearQuickChat() {
        quickChatState.update { state ->
            state.copy(
                messages = listOf(
                    QuickChatMessage(
                        sender = QuickChatSender.ASSISTANT,
                        text = "Chat cleared. What expense or debt would you like to record?"
                    )
                ),
                pendingDraft = null,
                isProcessing = false
            )
        }
    }

    fun refreshAiCoreAvailability() {
        val service = aiQuickChatService
        if (service == null) {
            quickChatState.update { it.copy(availability = AiCoreAvailability.UNAVAILABLE) }
            return
        }
        quickChatState.update { it.copy(availability = AiCoreAvailability.CHECKING) }
        viewModelScope.launch {
            val status = service.checkAvailability()
            quickChatState.update { it.copy(availability = status) }
            if (status == AiCoreAvailability.AVAILABLE) {
                service.warmup()
            }
        }
    }

    fun downloadAiCoreModel() {
        val service = aiQuickChatService ?: return
        if (quickChatState.value.availability == AiCoreAvailability.DOWNLOADING) return
        quickChatState.update {
            it.copy(
                availability = AiCoreAvailability.DOWNLOADING,
                downloadBytes = 0L
            )
        }
        viewModelScope.launch {
            service.downloadModel().collect { event ->
                when (event) {
                    is AiCoreDownloadEvent.Progress -> {
                        quickChatState.update {
                            it.copy(
                                availability = AiCoreAvailability.DOWNLOADING,
                                downloadBytes = event.bytesDownloaded
                            )
                        }
                    }

                    AiCoreDownloadEvent.Completed -> {
                        val updated = service.checkAvailability()
                        quickChatState.update {
                            it.copy(
                                availability = updated,
                                downloadBytes = null,
                                messages = it.messages + QuickChatMessage(
                                    sender = QuickChatSender.ASSISTANT,
                                    text = "AI Core Gemini Nano is ready on this device!"
                                )
                            )
                        }
                    }

                    is AiCoreDownloadEvent.Failed -> {
                        val updated = service.checkAvailability()
                        quickChatState.update {
                            it.copy(
                                availability = updated,
                                downloadBytes = null,
                                messages = it.messages + QuickChatMessage(
                                    sender = QuickChatSender.ASSISTANT,
                                    text = "Could not download AI Core (${event.reason}). Offline Smart Parser is still active.",
                                    isError = true
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    fun sendQuickChatMessage(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || quickChatState.value.isProcessing) return

        val snapshot = uiState.value
        val currentSession = quickChatState.value
        val userMsg = QuickChatMessage(sender = QuickChatSender.USER, text = trimmed)

        quickChatState.update {
            it.copy(
                messages = it.messages + userMsg,
                isProcessing = true
            )
        }

        viewModelScope.launch {
            val knownApps = installedPaymentApps.ifEmpty {
                paymentAppLauncher?.discoverInstalledPaymentApps()?.also { installedPaymentApps = it }.orEmpty()
            }
            val defaultDate = when (snapshot.activeTab) {
                MainTab.CALENDAR -> snapshot.selectedCalendarDate
                else -> LocalDate.now()
            }
            val fallbackDraft = QuickChatParser.parseLocalFallback(
                input = trimmed,
                pendingDraft = currentSession.pendingDraft,
                today = defaultDate,
                currency = snapshot.currency,
                categories = snapshot.allCategories,
                creditors = snapshot.creditors,
                installedPaymentApps = knownApps
            )
            val aiOutcome = if (
                aiQuickChatService != null &&
                (currentSession.availability == AiCoreAvailability.AVAILABLE ||
                    currentSession.availability == AiCoreAvailability.CHECKING)
            ) {
                aiQuickChatService.extractStructured(
                    userMessage = trimmed,
                    pendingDraft = currentSession.pendingDraft,
                    today = defaultDate,
                    currency = snapshot.currency,
                    categories = snapshot.allCategories,
                    creditors = snapshot.creditors,
                    installedPaymentApps = knownApps
                ).also { outcome ->
                    if (outcome != null && currentSession.availability != AiCoreAvailability.AVAILABLE) {
                        quickChatState.update { it.copy(availability = AiCoreAvailability.AVAILABLE) }
                    }
                }
            } else {
                null
            }

            val merged = QuickChatParser.mergeWithAiAndFallback(
                aiOutcome = aiOutcome,
                fallbackDraft = fallbackDraft,
                pendingDraft = currentSession.pendingDraft,
                categories = snapshot.allCategories,
                originalUserMessage = trimmed,
                installedPaymentApps = knownApps
            )
            val draft = merged.draft

            if (!draft.isComplete()) {
                val followUp = merged.assistantReply?.takeIf { it.isNotBlank() }
                    ?: QuickChatParser.buildMissingInfoPrompt(draft, snapshot.currency)
                quickChatState.update {
                    it.copy(
                        messages = it.messages + QuickChatMessage(
                            sender = QuickChatSender.ASSISTANT,
                            text = followUp,
                            usedAiCore = merged.usedAiCore
                        ),
                        pendingDraft = if (draft.hasAnyField) draft else it.pendingDraft,
                        isProcessing = false
                    )
                }
                return@launch
            }

            val resolvedDate = draft.date ?: defaultDate
            val amountCents = draft.amountCents ?: 0L
            val resolvedPaymentApp = draft.paymentAppId?.let { appId ->
                PaymentAppCatalog.resolvePaymentApp(appId, trimmed, knownApps)
                    ?.let { target -> paymentAppLauncher?.resolveForLaunch(target) ?: target }
            }
            val paymentAppChoices = if (draft.shouldOpenPaymentApp && resolvedPaymentApp == null) {
                knownApps.ifEmpty { PaymentAppCatalog.defaultQuickChoices() }
            } else {
                emptyList()
            }
            val paymentAppSuffix = when {
                !draft.shouldOpenPaymentApp -> ""
                resolvedPaymentApp == null && paymentAppChoices.isNotEmpty() ->
                    " Choose a bank or wallet below to pay:"
                resolvedPaymentApp == null -> ""
                resolvedPaymentApp.isInstalled -> " Opening ${resolvedPaymentApp.displayName}…"
                else -> " (${resolvedPaymentApp.displayName} is not installed on this device.)"
            }

            when (draft.kind) {
                QuickChatRecordKind.EXPENSE -> {
                    val category = snapshot.allCategories.firstOrNull { it.id == draft.categoryId }
                        ?: ExpenseCategory.OTHER
                    val wallet = draft.walletId?.let { PaymentWallet.fromId(it) } ?: PaymentWallet.CASH
                    val title = draft.title.orEmpty().trim()
                    val newExpense = Expense(
                        id = 0L,
                        title = title,
                        amountCents = amountCents,
                        category = category,
                        wallet = wallet,
                        date = resolvedDate,
                        note = draft.note.trim()
                    )
                    val savedId = expenseRepository.saveExpense(newExpense)
                    val persistedExpense = newExpense.copy(id = savedId)
                    val formattedAmt = MoneyFormatter.format(amountCents, snapshot.currency)
                    val replyText = "Added expense \"$title\" · $formattedAmt (${category.displayName} · ${wallet.displayName}).$paymentAppSuffix"
                    quickChatState.update {
                        it.copy(
                            messages = it.messages + QuickChatMessage(
                                sender = QuickChatSender.ASSISTANT,
                                text = replyText,
                                addedRecord = QuickChatActionRecord(
                                    kind = QuickChatRecordKind.EXPENSE,
                                    expense = persistedExpense,
                                    paymentApp = resolvedPaymentApp,
                                    paymentAppChoices = paymentAppChoices
                                ),
                                usedAiCore = merged.usedAiCore
                            ),
                            pendingDraft = null,
                            isProcessing = false
                        )
                    }
                    if (draft.shouldOpenPaymentApp && resolvedPaymentApp?.isInstalled == true) {
                        _paymentAppLaunchEvents.tryEmit(resolvedPaymentApp)
                    }
                }

                QuickChatRecordKind.DEBT -> {
                    val direction = draft.debtDirection ?: DebtDirection.I_OWE
                    val personRaw = draft.personName?.trim().orEmpty()
                    var creditorId: Long? = null
                    var creditorName = ""
                    if (personRaw.isNotEmpty()) {
                        val normalizedPerson = QuickChatParser.normalizeFolded(personRaw)
                        val existingCreditor = snapshot.creditors.firstOrNull {
                            QuickChatParser.normalizeFolded(it.name) == normalizedPerson
                        }
                        if (existingCreditor != null) {
                            creditorId = existingCreditor.id
                            creditorName = existingCreditor.name
                        } else {
                            val palette = CategoryPalette.colorSwatches
                            val colorHex = palette[kotlin.math.abs(personRaw.hashCode()) % palette.size]
                            creditorId = financeRepository.saveCreditor(
                                Creditor(
                                    name = personRaw,
                                    colorHex = colorHex,
                                    createdAtMillis = System.currentTimeMillis()
                                )
                            )
                            creditorName = personRaw
                        }
                    }

                    val resolvedTitle = draft.title?.trim()?.takeIf { it.isNotEmpty() } ?: when {
                        creditorName.isNotEmpty() && direction == DebtDirection.OWED_TO_ME -> "$creditorName owes me"
                        creditorName.isNotEmpty() -> "Debt - $creditorName"
                        direction == DebtDirection.OWED_TO_ME -> "Owed to Me"
                        else -> "Debt"
                    }
                    val newDebt = Debt(
                        id = 0L,
                        title = resolvedTitle,
                        amountCents = amountCents,
                        date = resolvedDate,
                        note = draft.note.trim(),
                        createdAtMillis = System.currentTimeMillis(),
                        creditorId = creditorId,
                        creditorName = creditorName,
                        isPaid = false,
                        paidAtMillis = null,
                        direction = direction
                    )
                    val savedDebtId = financeRepository.saveDebt(newDebt)
                    val persistedDebt = newDebt.copy(id = savedDebtId)
                    val formattedAmt = MoneyFormatter.format(amountCents, snapshot.currency)
                    val dirLabel = if (direction == DebtDirection.OWED_TO_ME) "Owed to Me" else "I Owe"
                    val replyText = "Added to Debt Book: \"$resolvedTitle\" · $formattedAmt ($dirLabel).$paymentAppSuffix"
                    quickChatState.update {
                        it.copy(
                            messages = it.messages + QuickChatMessage(
                                sender = QuickChatSender.ASSISTANT,
                                text = replyText,
                                addedRecord = QuickChatActionRecord(
                                    kind = QuickChatRecordKind.DEBT,
                                    debt = persistedDebt,
                                    paymentApp = resolvedPaymentApp,
                                    paymentAppChoices = paymentAppChoices
                                ),
                                usedAiCore = merged.usedAiCore
                            ),
                            pendingDraft = null,
                            isProcessing = false
                        )
                    }
                    if (draft.shouldOpenPaymentApp && resolvedPaymentApp?.isInstalled == true) {
                        _paymentAppLaunchEvents.tryEmit(resolvedPaymentApp)
                    }
                }

                null -> {
                    quickChatState.update { it.copy(isProcessing = false) }
                }
            }
        }
    }

    fun selectQuickChatPaymentApp(messageId: String, target: PaymentAppTarget) {
        val msg = quickChatState.value.messages.firstOrNull { it.id == messageId } ?: return
        val record = msg.addedRecord ?: return
        if (record.isUndone) return

        viewModelScope.launch {
            val resolved = paymentAppLauncher?.resolveForLaunch(target) ?: target
            fun mergePaymentNote(existing: String): String {
                val clean = existing.trim()
                return when {
                    clean.isEmpty() -> "Paid via ${resolved.displayName}"
                    clean.contains(resolved.displayName, ignoreCase = true) -> clean
                    else -> "$clean · Paid via ${resolved.displayName}"
                }
            }

            var updatedExpense: Expense? = record.expense
            var updatedDebt: Debt? = record.debt
            when (record.kind) {
                QuickChatRecordKind.EXPENSE -> record.expense?.let { exp ->
                    val next = exp.copy(
                        wallet = PaymentWallet.fromId(resolved.walletId),
                        note = mergePaymentNote(exp.note)
                    )
                    expenseRepository.saveExpense(next)
                    updatedExpense = next
                }

                QuickChatRecordKind.DEBT -> record.debt?.let { debt ->
                    val next = debt.copy(note = mergePaymentNote(debt.note))
                    financeRepository.saveDebt(next)
                    updatedDebt = next
                }
            }

            quickChatState.update { state ->
                state.copy(
                    messages = state.messages.map { item ->
                        if (item.id == messageId) {
                            item.copy(
                                addedRecord = record.copy(
                                    expense = updatedExpense,
                                    debt = updatedDebt,
                                    paymentApp = resolved,
                                    paymentAppChoices = emptyList()
                                )
                            )
                        } else {
                            item
                        }
                    }
                )
            }
            _paymentAppLaunchEvents.tryEmit(resolved)
        }
    }

    fun undoQuickChatRecord(messageId: String) {
        val msg = quickChatState.value.messages.firstOrNull { it.id == messageId } ?: return
        val record = msg.addedRecord ?: return
        if (record.isUndone) return

        viewModelScope.launch {
            when (record.kind) {
                QuickChatRecordKind.EXPENSE -> record.expense?.let { expenseRepository.deleteExpense(it.id) }
                QuickChatRecordKind.DEBT -> record.debt?.let { financeRepository.deleteDebt(it.id) }
            }
            quickChatState.update { state ->
                state.copy(
                    messages = state.messages.map { item ->
                        if (item.id == messageId) {
                            item.copy(addedRecord = record.copy(isUndone = true))
                        } else {
                            item
                        }
                    }
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        aiQuickChatService?.close()
    }

    class Factory(
        private val expenseRepository: ExpenseRepository,
        private val financeRepository: FinanceRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val aiQuickChatService: AiCoreQuickChatService? = null,
        private val paymentAppLauncher: PaymentAppLauncher? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MoneyManagerViewModel(
                expenseRepository = expenseRepository,
                financeRepository = financeRepository,
                preferencesRepository = preferencesRepository,
                aiQuickChatService = aiQuickChatService,
                paymentAppLauncher = paymentAppLauncher
            ) as T
        }
    }
}
