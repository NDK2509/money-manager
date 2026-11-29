package com.xiaomi.moneymanager.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Sanitizes numeric money input and formats integers with currency-aware thousands grouping
 * (e.g. `1500000` -> `1.500.000` or `1,500,000`, `1234,50` -> `1.234,50` or `1,234.50`).
 */
object AmountInputFormatter {

    fun sanitize(
        input: String,
        allowDecimals: Boolean,
        maxIntDigits: Int = 12
    ): String {
        if (input.isEmpty()) return ""

        if (!allowDecimals) {
            val digitsOnly = input.filter { it.isDigit() }
            if (digitsOnly.isEmpty()) return ""
            val trimmedZeros = digitsOnly.trimStart('0').ifEmpty { "0" }
            return trimmedZeros.take(maxIntDigits)
        }

        // If pasted text contains both '.' and ',', treat the last separator as decimal and strip the other.
        val lastDot = input.lastIndexOf('.')
        val lastComma = input.lastIndexOf(',')
        val normalizedInput = if (lastDot >= 0 && lastComma >= 0) {
            if (lastDot > lastComma) {
                input.replace(",", "")
            } else {
                input.replace(".", "")
            }
        } else {
            input
        }

        val intBuilder = StringBuilder()
        val fracBuilder = StringBuilder()
        var hasSeparator = false

        for (ch in normalizedInput) {
            when {
                ch.isDigit() -> {
                    if (!hasSeparator) {
                        if (intBuilder.length < maxIntDigits) {
                            intBuilder.append(ch)
                        }
                    } else if (fracBuilder.length < 2) {
                        fracBuilder.append(ch)
                    }
                }
                (ch == ',' || ch == '.') && !hasSeparator -> {
                    hasSeparator = true
                    if (intBuilder.isEmpty()) {
                        intBuilder.append('0')
                    }
                }
            }
        }

        if (intBuilder.isEmpty() && !hasSeparator) return ""

        val intNormalized = intBuilder.toString().trimStart('0').ifEmpty { "0" }
        return if (hasSeparator) {
            "$intNormalized,$fracBuilder"
        } else {
            intNormalized
        }
    }

    fun formatWithDotGrouping(raw: String): String = buildTransformation(raw).transformed

    internal data class TransformationData(
        val transformed: String,
        val origToTrans: IntArray,
        val transToOrig: IntArray
    )

    internal fun buildTransformation(
        raw: String,
        groupingSeparator: Char = '.',
        decimalSeparator: Char = ','
    ): TransformationData {
        if (raw.isEmpty()) {
            return TransformationData(
                transformed = "",
                origToTrans = intArrayOf(0),
                transToOrig = intArrayOf(0)
            )
        }

        val sepIndex = raw.indexOfFirst { it == ',' || it == '.' }
        val intEnd = if (sepIndex >= 0) sepIndex else raw.length

        val out = StringBuilder(raw.length + intEnd / 3 + 1)
        val origToTrans = IntArray(raw.length + 1)
        val maxTransformedLen = raw.length + (intEnd / 3) + 1
        val transToOrigTemp = IntArray(maxTransformedLen + 1)

        for (i in 0 until intEnd) {
            val pos = out.length
            origToTrans[i] = pos
            transToOrigTemp[pos] = i
            out.append(raw[i])

            val remainingAfter = intEnd - 1 - i
            if (remainingAfter > 0 && remainingAfter % 3 == 0) {
                val dotPos = out.length
                transToOrigTemp[dotPos] = i + 1
                out.append(groupingSeparator)
            }
        }

        if (sepIndex >= 0) {
            val sepPos = out.length
            origToTrans[sepIndex] = sepPos
            transToOrigTemp[sepPos] = sepIndex
            out.append(decimalSeparator)

            for (j in (sepIndex + 1) until raw.length) {
                val pos = out.length
                origToTrans[j] = pos
                transToOrigTemp[pos] = j
                out.append(raw[j])
            }
        }

        val finalLen = out.length
        origToTrans[raw.length] = finalLen
        transToOrigTemp[finalLen] = raw.length

        return TransformationData(
            transformed = out.toString(),
            origToTrans = origToTrans,
            transToOrig = transToOrigTemp.copyOf(finalLen + 1)
        )
    }
}

class DotGroupingVisualTransformation(
    private val groupingSeparator: Char = '.',
    private val decimalSeparator: Char = ','
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val data = AmountInputFormatter.buildTransformation(
            raw = raw,
            groupingSeparator = groupingSeparator,
            decimalSeparator = decimalSeparator
        )

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val clamped = offset.coerceIn(0, raw.length)
                return data.origToTrans[clamped]
            }

            override fun transformedToOriginal(offset: Int): Int {
                val clamped = offset.coerceIn(0, data.transformed.length)
                return data.transToOrig[clamped]
            }
        }

        return TransformedText(AnnotatedString(data.transformed), offsetMapping)
    }
}
