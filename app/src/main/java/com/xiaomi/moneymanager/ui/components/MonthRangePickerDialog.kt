package com.xiaomi.moneymanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.domain.MonthlyDuration
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun MonthRangePickerDialog(
    title: String,
    initialDuration: MonthlyDuration,
    onDismiss: () -> Unit,
    onConfirm: (MonthlyDuration) -> Unit
) {
    var isRangeMode by remember(initialDuration) {
        mutableStateOf(!initialDuration.isSingleMonth)
    }
    var startYm by remember(initialDuration) { mutableStateOf(initialDuration.start) }
    var endYm by remember(initialDuration) { mutableStateOf(initialDuration.end) }
    var pickingEnd by remember { mutableStateOf(false) }
    var displayYear by remember(initialDuration) { mutableIntStateOf(initialDuration.end.year) }

    val previewDuration = remember(isRangeMode, startYm, endYm) {
        if (isRangeMode) MonthlyDuration.of(startYm, endYm) else MonthlyDuration.singleMonth(startYm)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = previewDuration.formatLabel() + if (previewDuration.monthCount > 1) {
                        " (${previewDuration.monthCount} months)"
                    } else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isRangeMode,
                        onClick = {
                            isRangeMode = false
                            pickingEnd = false
                            endYm = startYm
                        },
                        label = { Text("Single Month") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = isRangeMode,
                        onClick = {
                            isRangeMode = true
                            pickingEnd = false
                        },
                        label = { Text("Month Range") },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (isRangeMode) {
                    Text(
                        text = if (!pickingEnd) "Tap Start Month, then End Month" else "Now tap End Month",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Year stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { displayYear -= 1 },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous year")
                    }
                    Text(
                        text = displayYear.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = { displayYear += 1 },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next year")
                    }
                }

                // 4x3 Month grid
                val months = Month.entries.chunked(3)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    months.forEach { rowMonths ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowMonths.forEach { month ->
                                val ym = YearMonth.of(displayYear, month)
                                val isEndpoint = if (isRangeMode) {
                                    ym == previewDuration.start || ym == previewDuration.end
                                } else {
                                    ym == startYm
                                }
                                val isInRange = isRangeMode &&
                                    !ym.isBefore(previewDuration.start) &&
                                    !ym.isAfter(previewDuration.end)

                                val bg = when {
                                    isEndpoint -> MaterialTheme.colorScheme.primary
                                    isInRange -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                }
                                val fg = when {
                                    isEndpoint -> MaterialTheme.colorScheme.onPrimary
                                    isInRange -> MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSurface
                                }

                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (!isRangeMode) {
                                                startYm = ym
                                                endYm = ym
                                            } else if (!pickingEnd) {
                                                startYm = ym
                                                endYm = ym
                                                pickingEnd = true
                                            } else {
                                                endYm = ym
                                                pickingEnd = false
                                            }
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = bg,
                                    border = if (isEndpoint) {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                    } else null
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = month.getDisplayName(TextStyle.SHORT, Locale.US),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isEndpoint) FontWeight.Bold else FontWeight.Medium,
                                            color = fg,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(previewDuration) }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
