package com.xiaomi.moneymanager.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.data.PaymentWallet
import com.xiaomi.moneymanager.domain.BudgetAlertLevel
import com.xiaomi.moneymanager.domain.CategoryCapacityStatus
import com.xiaomi.moneymanager.domain.Expense
import com.xiaomi.moneymanager.domain.ExpenseTemplate
import com.xiaomi.moneymanager.domain.InsightSeverity
import com.xiaomi.moneymanager.domain.InsightType
import com.xiaomi.moneymanager.domain.SpendPaceStatus
import com.xiaomi.moneymanager.ui.MoneyManagerUiState
import com.xiaomi.moneymanager.ui.components.ExpenseRowCard
import com.xiaomi.moneymanager.ui.components.MonthSwitcherPill
import com.xiaomi.moneymanager.ui.components.icon
import com.xiaomi.moneymanager.ui.theme.MoneyColors
import com.xiaomi.moneymanager.ui.theme.color
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun OverviewScreen(
    state: MoneyManagerUiState,
    onShiftMonth: (Long) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleCategoryFilter: (ExpenseCategory?) -> Unit,
    onToggleWalletFilter: (PaymentWallet?) -> Unit,
    onAddExpense: () -> Unit,
    onEditExpense: (Expense) -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    onOpenCategoryBudgets: () -> Unit,
    onOpenRecurringManager: () -> Unit,
    onOpenDebtBook: () -> Unit,
    onOpenQuickChat: () -> Unit,
    onLogTemplate: (ExpenseTemplate) -> Unit,
    modifier: Modifier = Modifier
) {
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMM yyyy", Locale.US) }
    val dayHeaderFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US) }
    val shortDateFormatter = remember { DateTimeFormatter.ofPattern("MMM d", Locale.US) }

    val groupedByDate = remember(state.overviewFilteredExpenses) {
        state.overviewFilteredExpenses
            .groupBy { it.date }
            .toSortedMap(compareByDescending { it })
    }

    val alertStatuses = remember(state.overviewCategoryBudgetStatuses) {
        state.overviewCategoryBudgetStatuses.filter { it.alertLevel != BudgetAlertLevel.SAFE }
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
                    text = "Expenses",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onOpenQuickChat,
                        shape = RoundedCornerShape(50),
                        color = MoneyColors.PeriodBViolet.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MoneyColors.PeriodBViolet.copy(alpha = 0.30f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "AI Quick Chat",
                                tint = MoneyColors.PeriodBViolet,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "AI",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MoneyColors.PeriodBViolet
                            )
                        }
                    }
                    MonthSwitcherPill(
                        label = state.overviewMonth.format(monthFormatter),
                        onPrevious = { onShiftMonth(-1) },
                        onNext = { onShiftMonth(1) }
                    )
                }
            }
        }

        // Hero Budget, Consumption & Spend Forecast Card (F5)
        item {
            val budgetRatio = if (state.monthlyBudgetCents > 0L) {
                (state.overviewTotalCents.toFloat() / state.monthlyBudgetCents.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val rawPercent = if (state.monthlyBudgetCents > 0L) {
                (state.overviewTotalCents.toFloat() / state.monthlyBudgetCents.toFloat()) * 100f
            } else {
                0f
            }
            val progressColor = when {
                rawPercent >= 100f -> MoneyColors.CoralDanger
                rawPercent >= 75f -> MoneyColors.AmberWarning
                else -> MoneyColors.EmeraldSaving
            }
            val remainingCents = state.monthlyBudgetCents - state.overviewTotalCents
            val forecast = state.overviewSpendForecast
            val paceColor = when (forecast.paceStatus) {
                SpendPaceStatus.OVER_PACE -> MoneyColors.CoralDanger
                SpendPaceStatus.CAUTION -> MoneyColors.AmberWarning
                SpendPaceStatus.ON_TRACK -> MoneyColors.EmeraldSaving
            }

            val heroBrush = if (isSystemInDarkTheme()) {
                Brush.linearGradient(
                    colors = listOf(MoneyColors.HeroDarkStart, MoneyColors.HeroDarkMid, MoneyColors.HeroDarkEnd)
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(MoneyColors.HeroBlueStart, MoneyColors.HeroBlueMid, MoneyColors.HeroBlueEnd)
                )
            }
            val heroProgressColor = when {
                rawPercent >= 100f -> Color(0xFFFCA5A5)
                rawPercent >= 75f -> Color(0xFFFDE68A)
                else -> Color(0xFF6EE7B7)
            }

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.Transparent,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(heroBrush)
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(
                                text = "Total Consumed",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.80f)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = MoneyFormatter.format(state.overviewTotalCents, state.currency),
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.18f))
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.0f%% of budget", rawPercent),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { budgetRatio },
                        color = heroProgressColor,
                        trackColor = Color.White.copy(alpha = 0.24f),
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (remainingCents >= 0L) {
                                "${MoneyFormatter.format(remainingCents, state.currency)} left"
                            } else {
                                "${MoneyFormatter.format(-remainingCents, state.currency)} over budget"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (remainingCents >= 0L) {
                                Color.White.copy(alpha = 0.88f)
                            } else {
                                Color(0xFFFECACA)
                            }
                        )
                        Text(
                            text = "Avg ${MoneyFormatter.formatCompact(state.overviewDailyAvgCents, state.currency)}/day • ${state.overviewTransactionCount} items",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.84f)
                        )
                    }

                    if (forecast.isCurrentMonth) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.20f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when (forecast.paceStatus) {
                                                SpendPaceStatus.OVER_PACE -> Color(0xFFFCA5A5)
                                                SpendPaceStatus.CAUTION -> Color(0xFFFDE68A)
                                                SpendPaceStatus.ON_TRACK -> Color(0xFF6EE7B7)
                                            }
                                        )
                                )
                                Text(
                                    text = "Projected: ${MoneyFormatter.formatCompact(forecast.projectedMonthEndCents, state.currency)} • Safe: ${MoneyFormatter.formatCompact(forecast.safeDailyAllowanceCents, state.currency)}/day",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = when (forecast.paceStatus) {
                                    SpendPaceStatus.ON_TRACK -> "On track"
                                    SpendPaceStatus.CAUTION -> "Caution"
                                    SpendPaceStatus.OVER_PACE -> "Over pace"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Quick Tools Row: Category Caps (F3) & Recurring (F4)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenCategoryBudgets)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Category Caps",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    state.overviewCategoryCapacityStatuses.isNotEmpty() ->
                                        "${state.overviewCategoryCapacityStatuses.size} synced by %"
                                    state.categoryBudgets.isEmpty() -> "Set % weights"
                                    else -> "${state.categoryBudgets.size} configured"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenRecurringManager)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Recurring",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (state.recurringRules.isEmpty()) {
                                    "Add bills"
                                } else {
                                    "${MoneyFormatter.formatCompact(state.overviewMonthlyCommitmentCents, state.currency)}/mo"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Percentage-Weighted Category Capacity Split Card
        item {
            CategoryCapacitySplitCard(
                monthlyBudgetCents = state.monthlyBudgetCents,
                statuses = state.overviewCategoryCapacityStatuses,
                currency = state.currency,
                onClick = onOpenCategoryBudgets
            )
        }

        // Debt Book Strip
        item {
            val summary = state.debtLedgerSummary
            val hasAnyActive = summary.totalIOweCents > 0L || summary.totalOwedToMeCents > 0L
            val accentTint = when {
                summary.totalIOweCents > 0L -> MoneyColors.CoralDanger
                summary.totalOwedToMeCents > 0L -> MoneyColors.EmeraldSaving
                else -> MaterialTheme.colorScheme.onSurface
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (hasAnyActive) {
                    accentTint.copy(alpha = 0.10f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                tonalElevation = if (hasAnyActive) 0.dp else 1.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (hasAnyActive) {
                        accentTint.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenDebtBook)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasAnyActive) {
                                "Debt Book • ${summary.activeDebtCount} active"
                            } else {
                                "Debt Book"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = accentTint
                        )
                        Text(
                            text = "${state.creditors.size} people • ${summary.paidDebtCount} settled in history",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (hasAnyActive) {
                        Column(horizontalAlignment = Alignment.End) {
                            if (summary.totalIOweCents > 0L) {
                                Text(
                                    text = "-${MoneyFormatter.formatCompact(summary.totalIOweCents, state.currency)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MoneyColors.CoralDanger
                                )
                            }
                            if (summary.totalOwedToMeCents > 0L) {
                                Text(
                                    text = "+${MoneyFormatter.formatCompact(summary.totalOwedToMeCents, state.currency)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MoneyColors.EmeraldSaving
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Open",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // F3: Overspending Alert Banner
        if (alertStatuses.isNotEmpty()) {
            item {
                val hasExceeded = alertStatuses.any { it.alertLevel == BudgetAlertLevel.EXCEEDED }
                val bannerColor = if (hasExceeded) MoneyColors.CoralDanger else MoneyColors.AmberWarning
                val topAlert = alertStatuses.first()
                val pct = (topAlert.usageRatio * 100f).toInt()
                val subtitle = if (alertStatuses.size == 1) {
                    "${topAlert.category.displayName} is at $pct% of its monthly cap"
                } else {
                    "${alertStatuses.size} categories need attention • Top: ${topAlert.category.displayName} ($pct%)"
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = bannerColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenCategoryBudgets)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = bannerColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasExceeded) "Category Cap Exceeded" else "Category Cap Warning",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = bannerColor
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Manage",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = bannerColor
                        )
                    }
                }
            }
        }

        // F5: Smart Insights Horizontal Carousel
        if (state.overviewInsights.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Smart Insights",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.overviewInsights.forEach { insight ->
                            val accent = when (insight.severity) {
                                InsightSeverity.WARNING -> MoneyColors.AmberWarning
                                InsightSeverity.POSITIVE -> MoneyColors.EmeraldSaving
                                InsightSeverity.INFO -> MoneyColors.PeriodABlue
                            }
                            val icon = when (insight.type) {
                                InsightType.ANOMALY_SPIKE -> Icons.Rounded.Insights
                                InsightType.CATEGORY_SURGE -> Icons.AutoMirrored.Rounded.TrendingUp
                                InsightType.CATEGORY_SAVING -> Icons.AutoMirrored.Rounded.TrendingDown
                                InsightType.WALLET_CONCENTRATION -> Icons.Rounded.AccountBalanceWallet
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                                modifier = Modifier.width(240.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = insight.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = insight.detail,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // F4: Upcoming Bills (14 days) Strip
        if (state.overviewUpcomingBills.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Upcoming Bills (14 days)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Manage",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable(onClick = onOpenRecurringManager)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        state.overviewUpcomingBills.forEach { bill ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onOpenRecurringManager)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EventRepeat,
                                        contentDescription = null,
                                        tint = MoneyColors.AmberWarning,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = bill.rule.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val dueLabel = when (bill.daysUntilDue) {
                                            0L -> "Due today"
                                            1L -> "Tomorrow"
                                            else -> "In ${bill.daysUntilDue}d (${bill.dueDate.format(shortDateFormatter)})"
                                        }
                                        Text(
                                            text = "${MoneyFormatter.formatCompact(bill.rule.amountCents, state.currency)} • $dueLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // F6: 1-Tap Quick Log Template Chips
        if (state.templates.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Quick Log (1-tap)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.templates.forEach { template ->
                            val catColor = template.category.color()
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = catColor.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, catColor.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onLogTemplate(template) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = template.category.icon(),
                                        contentDescription = null,
                                        tint = catColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "${template.title} • ${MoneyFormatter.formatCompact(template.amountCents, state.currency)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Search, Category & Wallet Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.overviewSearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search expenses, wallets, or notes...") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = if (state.overviewSearchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.overviewCategoryFilter == null,
                        onClick = { onToggleCategoryFilter(null) },
                        label = { Text("All Categories") }
                    )
                    state.allCategories.forEach { cat ->
                        FilterChip(
                            selected = state.overviewCategoryFilter == cat,
                            onClick = { onToggleCategoryFilter(cat) },
                            leadingIcon = {
                                Icon(
                                    imageVector = cat.icon(),
                                    contentDescription = null,
                                    tint = cat.color(),
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(cat.displayName.substringBefore(" &")) }
                        )
                    }
                }

                // F2: Wallet Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.overviewWalletFilter == null,
                        onClick = { onToggleWalletFilter(null) },
                        label = { Text("All Wallets") }
                    )
                    PaymentWallet.entries.forEach { wallet ->
                        FilterChip(
                            selected = state.overviewWalletFilter == wallet,
                            onClick = { onToggleWalletFilter(wallet) },
                            leadingIcon = {
                                Icon(
                                    imageVector = wallet.icon(),
                                    contentDescription = null,
                                    tint = wallet.color(),
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(wallet.displayName) }
                        )
                    }
                }
            }
        }

        // Empty state or Grouped Daily List
        if (groupedByDate.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (state.allExpenses.isEmpty()) {
                                "Start tracking your spending"
                            } else {
                                "No expenses match this view"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (state.allExpenses.isEmpty()) {
                                "Tap Add Expense to record your first transaction and track budgets, recurring bills, insights, and charts."
                            } else {
                                "Try switching months, clearing filters, or adding an expense."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onAddExpense,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Expense")
                        }
                    }
                }
            }
        } else {
            val today = LocalDate.now()
            groupedByDate.forEach { (date, dayExpenses) ->
                val dayTotal = dayExpenses.sumOf { it.amountCents }
                item(key = "header_$date") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val dateTitle = when (date) {
                            today -> "Today • ${date.format(dayHeaderFormatter)}"
                            today.minusDays(1) -> "Yesterday • ${date.format(dayHeaderFormatter)}"
                            else -> date.format(dayHeaderFormatter)
                        }
                        Text(
                            text = dateTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "-${MoneyFormatter.format(dayTotal, state.currency)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                items(
                    items = dayExpenses,
                    key = { it.id }
                ) { expense ->
                    ExpenseRowCard(
                        expense = expense,
                        currency = state.currency,
                        onClick = { onEditExpense(expense) },
                        onDelete = { onDeleteExpense(expense) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryCapacitySplitCard(
    monthlyBudgetCents: Long,
    statuses: List<CategoryCapacityStatus>,
    currency: CurrencyConfig,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Category Capacity Split",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (statuses.isNotEmpty()) {
                            "${MoneyFormatter.formatCompact(monthlyBudgetCents, currency)}/mo • ${statuses.size} categories synced"
                        } else {
                            "Assign % weights to auto-split your monthly capacity"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (statuses.isNotEmpty()) "Edit" else "Set %",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (statuses.isNotEmpty()) {
                // Proportional multi-category bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    statuses.forEach { status ->
                        if (status.percent > 0) {
                            Box(
                                modifier = Modifier
                                    .weight(status.percent.toFloat())
                                    .fillMaxHeight()
                                    .background(status.category.color())
                            )
                        }
                    }
                }
            }
        }
    }
}
