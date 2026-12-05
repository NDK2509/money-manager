package com.xiaomi.moneymanager.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.domain.Creditor
import com.xiaomi.moneymanager.domain.Debt
import com.xiaomi.moneymanager.ui.theme.MoneyColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtEditorSheet(
    editingDebt: Debt?,
    initialDate: LocalDate,
    initialCreditorId: Long?,
    currency: CurrencyConfig,
    creditors: List<Creditor>,
    onQuickCreateCreditor: (name: String, onCreated: (Long) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (title: String, amountCents: Long, date: LocalDate, note: String, creditorId: Long?) -> Unit,
    onMarkDone: ((Debt) -> Unit)? = null
) {
    // Locked History entries cannot be edited.
    if (editingDebt?.isPaid == true) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember(editingDebt) {
        mutableStateOf(
            if (editingDebt != null) {
                MoneyFormatter.formatEditableMajor(editingDebt.amountCents, currency)
            } else {
                ""
            }
        )
    }
    var titleText by remember(editingDebt) { mutableStateOf(editingDebt?.title.orEmpty()) }
    var noteText by remember(editingDebt) { mutableStateOf(editingDebt?.note.orEmpty()) }
    var selectedDate by remember(editingDebt, initialDate) {
        mutableStateOf(editingDebt?.date ?: initialDate)
    }
    var selectedCreditorId by remember(editingDebt, initialCreditorId) {
        mutableStateOf(editingDebt?.creditorId ?: initialCreditorId)
    }
    var showNewCreditorInput by remember { mutableStateOf(false) }
    var newCreditorName by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showMarkDoneConfirm by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf<String?>(null) }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US) }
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (editingDebt == null) "Add Debt" else "Edit Debt",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Creditor Picker + Quick-Create
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Creditor",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCreditorId == null,
                        onClick = { selectedCreditorId = null },
                        label = { Text("None") }
                    )
                    creditors.forEach { creditor ->
                        FilterChip(
                            selected = selectedCreditorId == creditor.id,
                            onClick = { selectedCreditorId = creditor.id },
                            label = { Text(creditor.name) }
                        )
                    }
                    FilterChip(
                        selected = showNewCreditorInput,
                        onClick = { showNewCreditorInput = !showNewCreditorInput },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PersonAddAlt1,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("+ New") }
                    )
                }

                AnimatedVisibility(visible = showNewCreditorInput) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newCreditorName,
                            onValueChange = { newCreditorName = it },
                            label = { Text("New creditor name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val trimmed = newCreditorName.trim()
                                if (trimmed.isNotEmpty()) {
                                    onQuickCreateCreditor(trimmed) { createdId ->
                                        selectedCreditorId = createdId
                                        newCreditorName = ""
                                        showNewCreditorInput = false
                                    }
                                }
                            },
                            enabled = newCreditorName.trim().isNotEmpty(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Add")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = AmountInputFormatter.sanitize(it, allowDecimals = currency.showDecimals)
                    amountError = null
                },
                label = { Text("Debt Amount (${currency.code})") },
                prefix = if (!currency.symbolAfter) {
                    { Text(currency.symbol, fontWeight = FontWeight.Bold, color = MoneyColors.CoralDanger) }
                } else null,
                suffix = if (currency.symbolAfter) {
                    { Text(currency.symbol, fontWeight = FontWeight.Bold, color = MoneyColors.CoralDanger) }
                } else null,
                isError = amountError != null,
                supportingText = amountError?.let { msg -> { Text(msg) } },
                singleLine = true,
                visualTransformation = visualTransformation,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (currency.showDecimals) KeyboardType.Decimal else KeyboardType.Number
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                currency.quickAmountsMajor.forEach { major ->
                    val label = MoneyFormatter.formatCompact(major * 100L, currency)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MoneyColors.CoralDanger.copy(alpha = 0.12f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                amountText = major.toString()
                                amountError = null
                            }
                    ) {
                        Text(
                            text = "-$label",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MoneyColors.CoralDanger,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it },
                label = { Text("Reason / Title (e.g. Lunch split)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = MoneyColors.CoralDanger,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Date",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = selectedDate.format(dateFormatter),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Note (optional)") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (editingDebt != null && onMarkDone != null) {
                    OutlinedButton(
                        onClick = { showMarkDoneConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MoneyColors.EmeraldSaving
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircleOutline,
                            contentDescription = "Mark Done",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Done")
                    }
                }

                Button(
                    onClick = {
                        val parsedCents = MoneyFormatter.parseInputToCents(amountText, currency)
                        if (parsedCents == null) {
                            amountError = "Enter a valid positive amount"
                        } else {
                            onSave(titleText, parsedCents, selectedDate, noteText, selectedCreditorId)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MoneyColors.CoralDanger
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text(
                        text = if (editingDebt == null) "Save Debt" else "Update Debt",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(selectedDate) {
            selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showMarkDoneConfirm && editingDebt != null && onMarkDone != null) {
        AlertDialog(
            onDismissRequest = { showMarkDoneConfirm = false },
            title = { Text("Mark Debt as Done?") },
            text = {
                Text(
                    "\"${editingDebt.title}\" will be moved to Debt History and locked so it cannot be edited."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showMarkDoneConfirm = false
                        onMarkDone(editingDebt)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MoneyColors.EmeraldSaving)
                ) {
                    Text("Mark Done")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMarkDoneConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
