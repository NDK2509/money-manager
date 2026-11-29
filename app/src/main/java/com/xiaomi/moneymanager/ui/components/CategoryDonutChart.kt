package com.xiaomi.moneymanager.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.domain.CategorySlice
import com.xiaomi.moneymanager.ui.theme.color
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

@Composable
fun CategoryDonutChart(
    slices: List<CategorySlice>,
    totalCents: Long,
    currency: CurrencyConfig,
    selectedCategory: ExpenseCategory?,
    onSelectCategory: (ExpenseCategory?) -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
        )
    }

    val selectedSlice = slices.firstOrNull { it.category == selectedCategory }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = modifier.size(220.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(slices, selectedCategory) {
                    detectTapGestures { offset ->
                        if (slices.isEmpty()) return@detectTapGestures
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        val dist = hypot(dx, dy)
                        val minDim = minOf(size.width, size.height).toFloat()
                        val outerRadius = minDim / 2f
                        val innerRadius = outerRadius * 0.45f

                        if (dist in innerRadius..outerRadius) {
                            var angleDeg = (atan2(dy, dx) * 180.0 / PI).toFloat() + 90f
                            if (angleDeg < 0f) angleDeg += 360f

                            var acc = 0f
                            var tapped: ExpenseCategory? = null
                            for (slice in slices) {
                                val next = acc + slice.sweepAngle
                                if (angleDeg in acc..next) {
                                    tapped = slice.category
                                    break
                                }
                                acc = next
                            }
                            if (tapped != null) {
                                onSelectCategory(if (tapped == selectedCategory) null else tapped)
                            }
                        } else if (selectedCategory != null) {
                            onSelectCategory(null)
                        }
                    }
                }
        ) {
            val baseStroke = 26.dp.toPx()
            val selectedStroke = 33.dp.toPx()
            val padding = selectedStroke / 2f + 4.dp.toPx()
            val diameter = minOf(size.width, size.height) - padding * 2f
            if (diameter <= 0f) return@Canvas

            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            if (slices.isEmpty()) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = baseStroke)
                )
                return@Canvas
            }

            val gapDeg = if (slices.size > 1) 2.2f else 0f
            var startAngle = -90f
            val animFraction = progress.value

            slices.forEach { slice ->
                val isSelected = slice.category == selectedCategory
                val rawSweep = slice.sweepAngle * animFraction
                val sweep = (rawSweep - gapDeg).coerceAtLeast(if (rawSweep > 0.5f) 1f else 0f)
                val alpha = if (selectedCategory == null || isSelected) 1f else 0.35f

                if (sweep > 0f) {
                    drawArc(
                        color = slice.category.color().copy(alpha = alpha),
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(
                            width = if (isSelected) selectedStroke else baseStroke,
                            cap = StrokeCap.Butt
                        )
                    )
                }
                startAngle += rawSweep
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 34.dp)
        ) {
            if (selectedSlice != null) {
                Text(
                    text = selectedSlice.category.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    color = selectedSlice.category.color(),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = MoneyFormatter.formatCompact(selectedSlice.totalCents, currency),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "%.1f%% • %d items",
                        selectedSlice.percentage,
                        selectedSlice.transactionCount
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "Total Spent",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = MoneyFormatter.formatCompact(totalCents, currency),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (slices.isEmpty()) "No data" else "${slices.size} categories",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
