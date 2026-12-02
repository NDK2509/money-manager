package com.xiaomi.moneymanager.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import java.util.Locale

object ColorHexUtils {
    private val sixHexRegex = Regex("^[0-9a-fA-F]{6}$")

    fun formatHex(colorHex: Long): String =
        String.format(Locale.US, "#%06X", colorHex and 0xFFFFFFL)

    fun formatRawHex(colorHex: Long): String =
        String.format(Locale.US, "%06X", colorHex and 0xFFFFFFL)

    fun parseHex(raw: String): Long? {
        val cleaned = raw.trim().removePrefix("#")
        if (!sixHexRegex.matches(cleaned)) return null
        return 0xFF000000L or cleaned.toLong(16)
    }

    fun sanitizeHexInput(raw: String): String =
        buildString(6) {
            for (ch in raw) {
                if (ch in '0'..'9' || ch in 'a'..'f' || ch in 'A'..'F') {
                    append(ch.uppercaseChar())
                    if (length >= 6) break
                }
            }
        }
}

private fun colorHexToHsv(colorHex: Long): FloatArray {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(colorHex.toInt(), hsv)
    return hsv
}

private fun hsvToOpaqueHex(hue: Float, saturation: Float, value: Float): Long {
    val safeHue = hue.coerceIn(0f, 360f) % 360f
    val argb = AndroidColor.HSVToColor(
        floatArrayOf(
            safeHue,
            saturation.coerceIn(0f, 1f),
            value.coerceIn(0f, 1f)
        )
    )
    return argb.toLong() and 0xFFFFFFFFL
}

@Composable
fun CategoryColorPicker(
    selectedColorHex: Long,
    onColorSelected: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val initialHsv = remember { colorHexToHsv(selectedColorHex) }
    var hue by remember { mutableFloatStateOf(initialHsv[0].coerceIn(0f, 360f)) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0f, 1f)) }
    var value by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0f, 1f)) }
    var hexInput by remember { mutableStateOf(ColorHexUtils.formatRawHex(selectedColorHex)) }
    var lastEmittedHex by remember { mutableLongStateOf(selectedColorHex) }

    LaunchedEffect(selectedColorHex) {
        if (selectedColorHex != lastEmittedHex) {
            val hsv = colorHexToHsv(selectedColorHex)
            hue = hsv[0].coerceIn(0f, 360f)
            saturation = hsv[1].coerceIn(0f, 1f)
            value = hsv[2].coerceIn(0f, 1f)
            hexInput = ColorHexUtils.formatRawHex(selectedColorHex)
            lastEmittedHex = selectedColorHex
        }
    }

    fun emitHsv(newH: Float, newS: Float, newV: Float) {
        hue = newH.coerceIn(0f, 360f)
        saturation = newS.coerceIn(0f, 1f)
        value = newV.coerceIn(0f, 1f)
        val emitted = hsvToOpaqueHex(hue, saturation, value)
        lastEmittedHex = emitted
        hexInput = ColorHexUtils.formatRawHex(emitted)
        onColorSelected(emitted)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 2D Saturation x Value gradient canvas
            val hueBaseColor = Color.hsv(hue.coerceIn(0f, 360f) % 360f, 1f, 1f)
            val svShape = RoundedCornerShape(16.dp)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
                    .clip(svShape)
                    .pointerInput(Unit) {
                        detectTapGestures { pos ->
                            val s = (pos.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val v = 1f - (pos.y / size.height.toFloat()).coerceIn(0f, 1f)
                            emitHsv(hue, s, v)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val s = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val v = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                            emitHsv(hue, s, v)
                        }
                    }
            ) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.White, hueBaseColor)
                    )
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black)
                    )
                )

                val thumbX = saturation.coerceIn(0f, 1f) * size.width
                val thumbY = (1f - value.coerceIn(0f, 1f)) * size.height
                val thumbCenter = Offset(thumbX, thumbY)
                drawCircle(
                    color = Color.Black.copy(alpha = 0.45f),
                    radius = 10.dp.toPx(),
                    center = thumbCenter,
                    style = Stroke(width = 3.dp.toPx())
                )
                drawCircle(
                    color = Color.White,
                    radius = 10.dp.toPx(),
                    center = thumbCenter,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            // Rainbow Hue Slider
            val hueStops = remember {
                listOf(
                    Color(0xFFFF0000),
                    Color(0xFFFFFF00),
                    Color(0xFF00FF00),
                    Color(0xFF00FFFF),
                    Color(0xFF0000FF),
                    Color(0xFFFF00FF),
                    Color(0xFFFF0000)
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(50))
                    .pointerInput(Unit) {
                        detectTapGestures { pos ->
                            val ratio = (pos.x / size.width.toFloat()).coerceIn(0f, 1f)
                            emitHsv(ratio * 360f, saturation, value)
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val ratio = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            emitHsv(ratio * 360f, saturation, value)
                        }
                    }
            ) {
                drawRect(brush = Brush.horizontalGradient(colors = hueStops))
                val thumbX = (hue.coerceIn(0f, 360f) / 360f) * size.width
                val center = Offset(thumbX, size.height / 2f)
                drawCircle(
                    color = Color.Black.copy(alpha = 0.35f),
                    radius = 11.dp.toPx(),
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )
                drawCircle(
                    color = Color.White,
                    radius = 11.dp.toPx(),
                    center = center,
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }

            // Live swatch preview + #RRGGBB hex input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color(selectedColorHex))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(11.dp)
                        )
                )
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        val sanitized = ColorHexUtils.sanitizeHexInput(raw)
                        hexInput = sanitized
                        ColorHexUtils.parseHex(sanitized)?.let { parsedHex ->
                            val hsv = colorHexToHsv(parsedHex)
                            hue = hsv[0].coerceIn(0f, 360f)
                            saturation = hsv[1].coerceIn(0f, 1f)
                            value = hsv[2].coerceIn(0f, 1f)
                            lastEmittedHex = parsedHex
                            onColorSelected(parsedHex)
                        }
                    },
                    label = { Text("Hex Color") },
                    prefix = { Text("#") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
