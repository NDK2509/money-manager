package com.xiaomi.moneymanager.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.domain.DaySpendingSummary
import com.xiaomi.moneymanager.domain.Debt
import com.xiaomi.moneymanager.domain.DebtDirection
import com.xiaomi.moneymanager.domain.DebtLedgerEngine
import com.xiaomi.moneymanager.domain.Expense
import com.xiaomi.moneymanager.ui.MoneyManagerUiState
import com.xiaomi.moneymanager.ui.components.CategoryBadge
import com.xiaomi.moneymanager.ui.components.ExpenseRowCard
import com.xiaomi.moneymanager.ui.components.MonthSwitcherPill
import com.xiaomi.moneymanager.ui.theme.MoneyColors
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CalendarScreen(
    state: MoneyManagerUiState,
    onShiftMonth: (Long) -> Unit,
    onJumpToday: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onEditExpense: (Expense) -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    onEditDebt: (Debt) -> Unit,
    onMarkDebtDone: (Debt) -> Unit,
    onOpenDebtBook: () -> Unit,
    onOpenRecurringManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMM yyyy", Locale.US) }
    val selectedDayFormatter = remember { DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.US) }
    val today = remember { LocalDate.now() }
    val stats = state.calendarStats

    val calendarCells = remember(state.calendarMonth) {
        buildMonthGridCells(state.calendarMonth)
    }
    val selectedDaySummary = stats.dailySummaries[state.selectedCalendarDate]
    val creditorsById = remember(state.creditors) { state.creditors.associateBy { it.id } }
    var confirmDoneDebt by remember { mutableStateOf<Debt?>(null) }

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
                    text = "Calendar",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(onClick = onJumpToday) {
                        Text("Today")
                    }
                    MonthSwitcherPill(
                        label = state.calendarMonth.format(monthFormatter),
                        onPrevious = { onShiftMonth(-1) },
                        onNext = { onShiftMonth(1) }
                    )
                }
            }
        }

        // Monthly Calendar KPI Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CalendarKpiCard(
                        title = "Month Total",
                        value = MoneyFormatter.formatCompact(stats.totalSpentCents, state.currency),
                        subtitle = "${stats.transactionCount} expenses",
                        modifier = Modifier.weight(1f)
                    )
                    CalendarKpiCard(
                        title = "Spending Days",
                        value = "${stats.activeDaysCount} / ${state.calendarMonth.lengthOfMonth()}",
                        subtitle = "Active avg ${MoneyFormatter.formatCompact(stats.activeDayAverageCents, state.currency)}",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CalendarKpiCard(
                        title = "Daily Average",
                        value = MoneyFormatter.formatCompact(stats.dailyAverageCents, state.currency),
                        subtitle = "Per calendar day",
                        modifier = Modifier.weight(1f)
                    )
                    CalendarKpiCard(
                        title = "Peak Day",
                        value = if (stats.peakDay != null) {
                            MoneyFormatter.formatCompact(stats.maxDailySpentCents, state.currency)
                        } else {
                            "—"
                        },
                        subtitle = stats.peakDay?.let {
                            "Day ${it.dayOfMonth}"
                        } ?: "No activity",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Active Debts Banner
        val summary = state.debtLedgerSummary
        if (summary.totalIOweCents > 0L || summary.totalOwedToMeCents > 0L) {
            item {
                val bannerColor = if (summary.totalIOweCents > 0L) {
                    MoneyColors.CoralDanger
                } else {
                    MoneyColors.EmeraldSaving
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = bannerColor.copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenDebtBook)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Debt Book (${summary.activeDebtCount} active) • Open ›",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = bannerColor
                        )
                        val parts = buildList {
                            if (summary.totalIOweCents > 0L) {
                                add("I Owe: -${MoneyFormatter.formatCompact(summary.totalIOweCents, state.currency)}")
                            }
                            if (summary.totalOwedToMeCents > 0L) {
                                add("Owed to Me: +${MoneyFormatter.formatCompact(summary.totalOwedToMeCents, state.currency)}")
                            }
                        }.joinToString(" • ")
                        Text(
                            text = parts,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Interactive Statistical Calendar Grid
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val weekDays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                    Row(modifier = Modifier.fillMaxWidth()) {
                        weekDays.forEach { dayName ->
                            Text(
                                text = dayName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    calendarCells.chunked(7).forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            week.forEach { date ->
                                if (date == null) {
                                    Spacer(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(64.dp)
                                    )
                                } else {
                                    val hasScheduledBill = !state.calendarScheduledDates[date].isNullOrEmpty()
                                    val debtTotalCents = state.calendarDailyDebtTotals[date] ?: 0L
                                    val owedToMeTotalCents = state.calendarDailyOwedToMeTotals[date] ?: 0L
                                    CalendarDayCell(
                                        date = date,
                                        summary = stats.dailySummaries[date],
                                        debtTotalCents = debtTotalCents,
                                        owedToMeTotalCents = owedToMeTotalCents,
                                        isSelected = date == state.selectedCalendarDate,
                                        isToday = date == today,
                                        hasScheduledBill = hasScheduledBill,
                                        currency = state.currency,
                                        onClick = { onSelectDate(date) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Selected Day Detail Header
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = state.selectedCalendarDate.format(selectedDayFormatter),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val dayTotal = selectedDaySummary?.totalCents ?: 0L
                    val dayDebtTotal = state.calendarDailyDebtTotals[state.selectedCalendarDate] ?: 0L
                    val dayOwedToMeTotal = state.calendarDailyOwedToMeTotals[state.selectedCalendarDate] ?: 0L
                    Text(
                        text = if (dayTotal > 0L) {
                            "Spent: ${MoneyFormatter.format(dayTotal, state.currency)} (${state.selectedDateExpenses.size} items)"
                        } else {
                            "No spending recorded on this day"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (dayDebtTotal > 0L) {
                        Text(
                            text = "I Owe: -${MoneyFormatter.format(dayDebtTotal, state.currency)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MoneyColors.CoralDanger
                        )
                    }
                    if (dayOwedToMeTotal > 0L) {
                        Text(
                            text = "Owed to Me: +${MoneyFormatter.format(dayOwedToMeTotal, state.currency)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MoneyColors.EmeraldSaving
                        )
                    }
                }
            }
        }

        // Day-by-Day Debts on Selected Date
        if (state.selectedDateDebts.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MoneyColors.CoralDanger.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, MoneyColors.CoralDanger.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Debts (${state.selectedDateDebts.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MoneyColors.CoralDanger
                        )
                        state.selectedDateDebts.forEachIndexed { idx, debt ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onEditDebt(debt) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = debt.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val creditorLabel = DebtLedgerEngine.resolveCreditorDisplayName(debt, creditorsById)
                                    val subtitle = buildList {
                                        if (creditorLabel.isNotBlank()) add(creditorLabel)
                                        if (debt.note.isNotBlank()) add(debt.note)
                                    }.joinToString(" • ")
                                    if (subtitle.isNotBlank()) {
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                val isOwedToMe = debt.direction == DebtDirection.OWED_TO_ME
                                Text(
                                    text = "${if (isOwedToMe) "+" else "-"}${MoneyFormatter.format(debt.amountCents, state.currency)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isOwedToMe) MoneyColors.EmeraldSaving else MoneyColors.CoralDanger
                                )
                                Spacer(Modifier.width(8.dp))
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MoneyColors.EmeraldSaving.copy(alpha = 0.18f))
                                        .clickable { confirmDoneDebt = debt }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircleOutline,
                                        contentDescription = "Mark debt done",
                                        tint = MoneyColors.EmeraldSaving,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Done",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MoneyColors.EmeraldSaving
                                    )
                                }
                            }
                            if (idx < state.selectedDateDebts.lastIndex) {
                                HorizontalDivider(color = MoneyColors.CoralDanger.copy(alpha = 0.18f))
                            }
                        }
                    }
                }
            }
        }

        // F4: Scheduled Recurring Bills on selected date
        if (state.selectedDateScheduledRules.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MoneyColors.AmberWarning.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, MoneyColors.AmberWarning.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenRecurringManager)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EventRepeat,
                                contentDescription = null,
                                tint = MoneyColors.AmberWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Scheduled Bills (${state.selectedDateScheduledRules.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MoneyColors.AmberWarning
                            )
                        }
                        state.selectedDateScheduledRules.forEach { rule ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CategoryBadge(category = rule.category, size = 28.dp, iconSize = 15.dp)
                                    Column {
                                        Text(
                                            text = rule.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${rule.frequency.displayName} • ${rule.wallet.displayName} • ${if (rule.autoPost) "Auto" else "Manual"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = MoneyFormatter.format(rule.amountCents, state.currency),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        items(
            items = state.selectedDateExpenses,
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

    confirmDoneDebt?.let { debt ->
        AlertDialog(
            onDismissRequest = { confirmDoneDebt = null },
            title = { Text("Mark Debt as Done?") },
            text = {
                Text(
                    "\"${debt.title}\" will be moved to Debt History and locked so it cannot be edited."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMarkDebtDone(debt)
                        confirmDoneDebt = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MoneyColors.EmeraldSaving)
                ) {
                    Text("Mark Done")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDoneDebt = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CalendarKpiCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    summary: DaySpendingSummary?,
    debtTotalCents: Long,
    owedToMeTotalCents: Long,
    isSelected: Boolean,
    isToday: Boolean,
    hasScheduledBill: Boolean,
    currency: CurrencyConfig,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val hasSpend = (summary?.totalCents ?: 0L) > 0L
    val hasDebt = debtTotalCents > 0L
    val hasOwedToMe = owedToMeTotalCents > 0L
    val intensity = summary?.intensity ?: 0f

    val bgColor = when {
        hasSpend -> primary.copy(alpha = 0.08f + intensity * 0.24f)
        hasDebt -> MoneyColors.CoralDanger.copy(alpha = 0.09f)
        hasOwedToMe -> MoneyColors.EmeraldSaving.copy(alpha = 0.09f)
        isSelected -> MaterialTheme.colorScheme.surfaceVariant
        else -> Color.Transparent
    }

    Surface(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = when {
            isSelected -> BorderStroke(1.6.dp, primary)
            hasDebt -> BorderStroke(1.dp, MoneyColors.CoralDanger.copy(alpha = 0.45f))
            hasOwedToMe -> BorderStroke(1.dp, MoneyColors.EmeraldSaving.copy(alpha = 0.45f))
            isToday -> BorderStroke(1.dp, primary.copy(alpha = 0.45f))
            else -> null
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) primary else MaterialTheme.colorScheme.onSurface
                )
                if (isToday) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(primary)
                    )
                }
                if (hasScheduledBill) {
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(MoneyColors.AmberWarning)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (summary != null && summary.totalCents > 0L) {
                    Text(
                        text = MoneyFormatter.formatCompact(summary.totalCents, currency),
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        textAlign = TextAlign.Center
                    )
                }
                if (hasDebt) {
                    Text(
                        text = "-${MoneyFormatter.formatCompact(debtTotalCents, currency)}",
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MoneyColors.CoralDanger,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        textAlign = TextAlign.Center
                    )
                }
                if (hasOwedToMe) {
                    Text(
                        text = "+${MoneyFormatter.formatCompact(owedToMeTotalCents, currency)}",
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MoneyColors.EmeraldSaving,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        textAlign = TextAlign.Center
                    )
                }
                if ((summary == null || summary.totalCents <= 0L) && !hasDebt && !hasOwedToMe) {
                    Text(
                        text = "·",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                    )
                }
            }
        }
    }
}

private fun buildMonthGridCells(yearMonth: YearMonth): List<LocalDate?> {
    val firstDay = yearMonth.atDay(1)
    val leadingBlanks = firstDay.dayOfWeek.value - 1
    val totalDays = yearMonth.lengthOfMonth()
    val cells = ArrayList<LocalDate?>(42)
    repeat(leadingBlanks) { cells.add(null) }
    for (day in 1..totalDays) {
        cells.add(yearMonth.atDay(day))
    }
    while (cells.size % 7 != 0) {
        cells.add(null)
    }
    return cells
}
