package com.xiaomi.moneymanager.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.data.CategoryPalette
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.domain.Creditor
import com.xiaomi.moneymanager.domain.Debt
import com.xiaomi.moneymanager.domain.DebtDirection
import com.xiaomi.moneymanager.domain.DebtLedgerEngine
import com.xiaomi.moneymanager.domain.DebtLedgerSummary
import com.xiaomi.moneymanager.ui.theme.MoneyColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DebtBookScreen(
    currency: CurrencyConfig,
    creditors: List<Creditor>,
    summary: DebtLedgerSummary,
    onBack: () -> Unit,
    onSaveCreditor: (editingId: Long?, name: String, phone: String, note: String, colorHex: Long) -> Unit,
    onDeleteCreditor: (Long) -> Unit,
    onAddDebt: (creditorId: Long?, direction: DebtDirection) -> Unit,
    onEditDebt: (Debt) -> Unit,
    onDeleteDebt: (Debt) -> Unit,
    onMarkDebtDone: (Debt) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by remember { mutableIntStateOf(0) } // 0 = I Owe, 1 = Owed to Me, 2 = History (Locked)
    var selectedPersonFilterId by remember { mutableStateOf<Long?>(null) }
    var showPersonDialog by remember { mutableStateOf(false) }
    var editingPerson by remember { mutableStateOf<Creditor?>(null) }
    var confirmDeletePerson by remember { mutableStateOf<Creditor?>(null) }
    var confirmMarkDoneDebt by remember { mutableStateOf<Debt?>(null) }
    var confirmDeleteDebt by remember { mutableStateOf<Debt?>(null) }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US) }
    val peopleById = remember(creditors) { creditors.associateBy { it.id } }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                        Column {
                            Text(
                                text = "Debt Book",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${creditors.size} people • ${summary.activeDebtCount} active",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                editingPerson = null
                                showPersonDialog = true
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAddAlt1,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "+ Person",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Hero Summary Card: I Owe vs Owed to Me + Net Balance
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color.Transparent,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MoneyColors.HeroDarkStart,
                                        MoneyColors.HeroDarkMid,
                                        MoneyColors.HeroBlueEnd
                                    )
                                )
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "I Owe (${summary.iOweActiveCount})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFCA5A5)
                                    )
                                    Text(
                                        text = if (summary.totalIOweCents > 0L) {
                                            "-${MoneyFormatter.formatCompact(summary.totalIOweCents, currency)}"
                                        } else {
                                            MoneyFormatter.formatCompact(0L, currency)
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Owed to Me (${summary.owedToMeActiveCount})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF6EE7B7)
                                    )
                                    Text(
                                        text = if (summary.totalOwedToMeCents > 0L) {
                                            "+${MoneyFormatter.formatCompact(summary.totalOwedToMeCents, currency)}"
                                        } else {
                                            MoneyFormatter.formatCompact(0L, currency)
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val netPrefix = when {
                                summary.netBalanceCents > 0L -> "+"
                                summary.netBalanceCents < 0L -> "-"
                                else -> ""
                            }
                            val netAbs = kotlin.math.abs(summary.netBalanceCents)
                            Text(
                                text = "Net: $netPrefix${MoneyFormatter.format(netAbs, currency)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                            Text(
                                text = "Settled: ${summary.paidDebtCount} in History",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onAddDebt(selectedPersonFilterId, DebtDirection.I_OWE) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "- I Owe",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MoneyColors.CoralDanger
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onAddDebt(selectedPersonFilterId, DebtDirection.OWED_TO_ME) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "+ Owed to Me",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MoneyColors.EmeraldSaving
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3-Tab Switcher: I Owe | Owed to Me | History
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "I Owe (${summary.iOweActiveCount})",
                        "Owed (${summary.owedToMeActiveCount})",
                        "History (${summary.paidDebtCount})"
                    ).forEachIndexed { idx, label ->
                        val selected = activeSection == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                                .clickable { activeSection = idx }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    !selected -> MaterialTheme.colorScheme.onSurfaceVariant
                                    idx == 0 -> MoneyColors.CoralDanger
                                    else -> MoneyColors.EmeraldSaving
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (activeSection == 0 || activeSection == 1) {
                val targetDirection = if (activeSection == 0) {
                    DebtDirection.I_OWE
                } else {
                    DebtDirection.OWED_TO_ME
                }
                val accentColor = if (targetDirection == DebtDirection.I_OWE) {
                    MoneyColors.CoralDanger
                } else {
                    MoneyColors.EmeraldSaving
                }
                val signPrefix = if (targetDirection == DebtDirection.I_OWE) "-" else "+"

                if (creditors.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedPersonFilterId == null,
                                onClick = { selectedPersonFilterId = null },
                                label = { Text("All People") }
                            )
                            creditors.forEach { person ->
                                FilterChip(
                                    selected = selectedPersonFilterId == person.id,
                                    onClick = {
                                        selectedPersonFilterId =
                                            if (selectedPersonFilterId == person.id) null else person.id
                                    },
                                    label = { Text(person.name) }
                                )
                            }
                        }
                    }
                }

                val visibleSummaries = summary.creditorSummaries
                    .filter { selectedPersonFilterId == null || it.creditor.id == selectedPersonFilterId }
                    .sortedWith(
                        compareByDescending<com.xiaomi.moneymanager.domain.CreditorSummary> {
                            if (targetDirection == DebtDirection.I_OWE) {
                                it.iOweActiveTotalCents
                            } else {
                                it.owedToMeActiveTotalCents
                            }
                        }.thenBy { it.creditor.name.lowercase() }
                    )

                val unassignedForDir = if (targetDirection == DebtDirection.I_OWE) {
                    summary.unassignedIOweDebts
                } else {
                    summary.unassignedOwedToMeDebts
                }
                val unassignedTotalForDir = if (targetDirection == DebtDirection.I_OWE) {
                    summary.unassignedIOweTotalCents
                } else {
                    summary.unassignedOwedToMeTotalCents
                }

                if (visibleSummaries.isEmpty() && unassignedForDir.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (targetDirection == DebtDirection.I_OWE) {
                                        "No unpaid debts you owe"
                                    } else {
                                        "Nobody owes you right now"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Add a person or record an entry above. Unpaid items can be edited, deleted, or marked Done into History.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = visibleSummaries,
                        key = { "person_${targetDirection.id}_${it.creditor.id}" }
                    ) { cs ->
                        val cColor = Color(cs.creditor.colorHex)
                        val dirDebts = if (targetDirection == DebtDirection.I_OWE) {
                            cs.iOweActiveDebts
                        } else {
                            cs.owedToMeActiveDebts
                        }
                        val dirTotal = if (targetDirection == DebtDirection.I_OWE) {
                            cs.iOweActiveTotalCents
                        } else {
                            cs.owedToMeActiveTotalCents
                        }

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            border = BorderStroke(
                                1.dp,
                                if (dirTotal > 0L) {
                                    accentColor.copy(alpha = 0.35f)
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(cColor.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = cs.creditor.name.take(1).uppercase(Locale.US),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = cColor
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cs.creditor.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val meta = buildList {
                                            if (cs.creditor.phone.isNotBlank()) add(cs.creditor.phone)
                                            if (cs.creditor.note.isNotBlank()) add(cs.creditor.note)
                                            if (isEmpty()) add("${dirDebts.size} active • ${cs.paidDebts.size} settled")
                                        }.joinToString(" • ")
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = if (dirTotal > 0L) {
                                            "$signPrefix${MoneyFormatter.format(dirTotal, currency)}"
                                        } else {
                                            MoneyFormatter.format(0L, currency)
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (dirTotal > 0L) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedButton(
                                        onClick = { onAddDebt(cs.creditor.id, targetDirection) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (targetDirection == DebtDirection.I_OWE) "Add Debt" else "Add Loan",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    IconButton(
                                        onClick = {
                                            editingPerson = cs.creditor
                                            showPersonDialog = true
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit person",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { confirmDeletePerson = cs.creditor },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete person",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                if (dirDebts.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                    dirDebts.forEachIndexed { idx, debt ->
                                        ActiveDebtRow(
                                            debt = debt,
                                            dateLabel = debt.date.format(dateFormatter),
                                            amountColor = accentColor,
                                            signPrefix = signPrefix,
                                            currency = currency,
                                            onEdit = { onEditDebt(debt) },
                                            onDeleteClick = { confirmDeleteDebt = debt },
                                            onDoneClick = { confirmMarkDoneDebt = debt }
                                        )
                                        if (idx < dirDebts.lastIndex) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (selectedPersonFilterId == null && unassignedForDir.isNotEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Other Unassigned (${unassignedForDir.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "$signPrefix${MoneyFormatter.format(unassignedTotalForDir, currency)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = accentColor
                                        )
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                    unassignedForDir.forEachIndexed { idx, debt ->
                                        ActiveDebtRow(
                                            debt = debt,
                                            dateLabel = debt.date.format(dateFormatter),
                                            amountColor = accentColor,
                                            signPrefix = signPrefix,
                                            currency = currency,
                                            onEdit = { onEditDebt(debt) },
                                            onDeleteClick = { confirmDeleteDebt = debt },
                                            onDoneClick = { confirmMarkDoneDebt = debt }
                                        )
                                        if (idx < unassignedForDir.lastIndex) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Locked History Tab (strictly read-only, no edit or delete)
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MoneyColors.EmeraldSaving.copy(alpha = 0.11f),
                        border = BorderStroke(1.dp, MoneyColors.EmeraldSaving.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MoneyColors.EmeraldSaving,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Settled entries are archived in History and locked against editing or deleting.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (summary.paidHistory.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "No settled debts in History",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "When you mark any debt Done, it moves here permanently.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = summary.paidHistory,
                        key = { "history_${it.id}" }
                    ) { debt ->
                        val personLabel = DebtLedgerEngine.resolveCreditorDisplayName(debt, peopleById)
                        val paidDateLabel = (debt.paidAtMillis ?: debt.createdAtMillis).let { millis ->
                            Instant.ofEpochMilli(millis)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                                .format(dateFormatter)
                        }
                        val dirBadgeColor = if (debt.direction == DebtDirection.I_OWE) {
                            MoneyColors.CoralDanger
                        } else {
                            MoneyColors.EmeraldSaving
                        }
                        val dirLabel = if (debt.direction == DebtDirection.I_OWE) {
                            "I Owed"
                        } else {
                            "Owed to Me"
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = dirBadgeColor.copy(alpha = 0.13f)
                                        ) {
                                            Text(
                                                text = dirLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = dirBadgeColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = debt.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val sub = buildList {
                                        if (personLabel.isNotBlank()) add(personLabel)
                                        add("Date ${debt.date.format(dateFormatter)}")
                                        add("Paid $paidDateLabel")
                                    }.joinToString(" • ")
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (debt.note.isNotBlank()) {
                                        Text(
                                            text = debt.note,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = MoneyFormatter.format(debt.amountCents, currency),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MoneyColors.EmeraldSaving
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MoneyColors.EmeraldSaving.copy(alpha = 0.14f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = "Locked",
                                                tint = MoneyColors.EmeraldSaving,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Done",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MoneyColors.EmeraldSaving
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

    if (showPersonDialog) {
        PersonEditorDialog(
            editingPerson = editingPerson,
            onDismiss = {
                showPersonDialog = false
                editingPerson = null
            },
            onSave = { name, phone, note, colorHex ->
                onSaveCreditor(editingPerson?.id, name, phone, note, colorHex)
                showPersonDialog = false
                editingPerson = null
            }
        )
    }

    confirmDeletePerson?.let { person ->
        AlertDialog(
            onDismissRequest = { confirmDeletePerson = null },
            title = { Text("Delete Person?") },
            text = {
                Text("Delete \"${person.name}\"? Existing unpaid items and settled history will keep their name for reference.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (selectedPersonFilterId == person.id) {
                            selectedPersonFilterId = null
                        }
                        onDeleteCreditor(person.id)
                        confirmDeletePerson = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeletePerson = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    confirmDeleteDebt?.let { debt ->
        AlertDialog(
            onDismissRequest = { confirmDeleteDebt = null },
            title = { Text("Delete Unpaid Debt?") },
            text = {
                Text(
                    "Permanently delete \"${debt.title}\" (${MoneyFormatter.format(debt.amountCents, currency)})? Only unpaid entries can be deleted."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDebt(debt)
                        confirmDeleteDebt = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteDebt = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    confirmMarkDoneDebt?.let { debt ->
        AlertDialog(
            onDismissRequest = { confirmMarkDoneDebt = null },
            title = { Text("Mark Debt as Done?") },
            text = {
                Text(
                    "\"${debt.title}\" (${MoneyFormatter.format(debt.amountCents, currency)}) will be saved to Debt History and cannot be edited or deleted afterwards."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMarkDebtDone(debt)
                        confirmMarkDoneDebt = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MoneyColors.EmeraldSaving)
                ) {
                    Text("Mark Done")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmMarkDoneDebt = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ActiveDebtRow(
    debt: Debt,
    dateLabel: String,
    amountColor: Color,
    signPrefix: String,
    currency: CurrencyConfig,
    onEdit: () -> Unit,
    onDeleteClick: () -> Unit,
    onDoneClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onEdit)
            .padding(vertical = 4.dp),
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
            val detail = if (debt.note.isNotBlank()) "$dateLabel • ${debt.note}" else dateLabel
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = "$signPrefix${MoneyFormatter.format(debt.amountCents, currency)}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = amountColor
        )
        Spacer(Modifier.width(4.dp))
        IconButton(
            onClick = onDeleteClick,
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete unpaid debt",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(2.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(MoneyColors.EmeraldSaving.copy(alpha = 0.18f))
                .clickable(onClick = onDoneClick)
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircleOutline,
                contentDescription = "Mark debt done",
                tint = MoneyColors.EmeraldSaving,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Done",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MoneyColors.EmeraldSaving
            )
        }
    }
}

@Composable
private fun PersonEditorDialog(
    editingPerson: Creditor?,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, note: String, colorHex: Long) -> Unit
) {
    var name by remember(editingPerson) { mutableStateOf(editingPerson?.name.orEmpty()) }
    var phone by remember(editingPerson) { mutableStateOf(editingPerson?.phone.orEmpty()) }
    var note by remember(editingPerson) { mutableStateOf(editingPerson?.note.orEmpty()) }
    var colorHex by remember(editingPerson) {
        mutableLongStateOf(editingPerson?.colorHex ?: CategoryPalette.colorSwatches[7])
    }
    var nameError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editingPerson == null) "New Person" else "Edit Person") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = null
                    },
                    label = { Text("Person Name") },
                    isError = nameError != null,
                    supportingText = nameError?.let { err -> { Text(err) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone (optional)") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryPalette.colorSwatches.take(8).forEach { swatch ->
                        val selected = swatch == colorHex
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(swatch))
                                .border(
                                    width = if (selected) 2.5.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { colorHex = swatch },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        nameError = "Enter person name"
                    } else {
                        onSave(trimmed, phone, note, colorHex)
                    }
                }
            ) {
                Text(if (editingPerson == null) "Create" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
