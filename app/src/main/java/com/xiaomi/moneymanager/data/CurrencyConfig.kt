package com.xiaomi.moneymanager.data

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Supported display currencies. Stored values always use minor units where 100L == 1.00 major unit
 * so switching display currency never corrupts historical records.
 */
enum class CurrencyConfig(
    val code: String,
    val symbol: String,
    val displayName: String,
    val showDecimals: Boolean,
    val symbolAfter: Boolean,
    val groupingSeparator: Char,
    val decimalSeparator: Char,
    val quickAmountsMajor: List<Long>
) {
    USD("USD", "$", "US Dollar", true, false, ',', '.', listOf(5, 15, 25, 50, 100)),
    VND("VND", "₫", "Vietnamese Dong", false, true, '.', ',', listOf(20_000, 50_000, 100_000, 200_000, 500_000)),
    EUR("EUR", "€", "Euro", true, false, '.', ',', listOf(5, 15, 25, 50, 100)),
    CNY("CNY", "¥", "Chinese Yuan", true, false, ',', '.', listOf(20, 50, 100, 200, 500)),
    JPY("JPY", "¥", "Japanese Yen", false, false, ',', '.', listOf(500, 1_000, 2_000, 5_000, 10_000)),
    GBP("GBP", "£", "British Pound", true, false, ',', '.', listOf(5, 15, 25, 50, 100));

    companion object {
        fun fromCode(code: String): CurrencyConfig =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: USD
    }
}

object MoneyFormatter {

    private val plainDigitsRegex = Regex("^\\d+$")
    private val dotThousandsRegex = Regex("^\\d{1,3}(\\.\\d{3})+$")
    private val commaThousandsRegex = Regex("^\\d{1,3}(,\\d{3})+$")
    private val commaDecimalPlainRegex = Regex("^\\d+(,\\d{1,2})?$")
    private val dotDecimalPlainRegex = Regex("^\\d+(\\.\\d{1,2})?$")
    private val dotThousandsCommaDecimalRegex = Regex("^\\d{1,3}(\\.\\d{3})+,\\d{1,2}$")
    private val commaThousandsDotDecimalRegex = Regex("^\\d{1,3}(,\\d{3})+(\\.\\d{1,2})?$")

    fun format(
        amountCents: Long,
        currency: CurrencyConfig,
        signed: Boolean = false
    ): String {
        val isNegative = amountCents < 0
        val absCents = abs(amountCents)
        val prefixSign = when {
            isNegative -> "-"
            signed && amountCents > 0 -> "+"
            else -> ""
        }

        val localSymbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = currency.groupingSeparator
            decimalSeparator = currency.decimalSeparator
        }
        val intFormatter = DecimalFormat("#,##0", localSymbols)

        val formattedNumber = if (currency.showDecimals) {
            val major = absCents / 100L
            val minor = absCents % 100L
            "${intFormatter.format(major)}${currency.decimalSeparator}${minor.toString().padStart(2, '0')}"
        } else {
            val major = (absCents / 100.0).roundToLong()
            intFormatter.format(major)
        }

        return if (currency.symbolAfter) {
            "$prefixSign$formattedNumber${currency.symbol}"
        } else {
            "$prefixSign${currency.symbol}$formattedNumber"
        }
    }

    fun formatCompact(
        amountCents: Long,
        currency: CurrencyConfig
    ): String {
        val isNegative = amountCents < 0
        val absCents = abs(amountCents)
        val sign = if (isNegative) "-" else ""
        val major = absCents / 100.0

        val compactBody = when {
            major >= 1_000_000.0 -> formatTrimmed(major / 1_000_000.0, "M")
            major >= 1_000.0 -> {
                if (!currency.showDecimals && major >= 10_000.0) {
                    "${(major / 1_000.0).roundToLong()}k"
                } else {
                    formatTrimmed(major / 1_000.0, "k")
                }
            }
            !currency.showDecimals -> "${major.roundToLong()}"
            absCents % 100L == 0L -> "${absCents / 100L}"
            major >= 100.0 -> "${major.roundToLong()}"
            else -> {
                val whole = absCents / 100L
                val dec = absCents % 100L
                if (dec % 10L == 0L) "$whole.${dec / 10L}" else "$whole.${dec.toString().padStart(2, '0')}"
            }
        }

        return if (currency.symbolAfter) {
            "$sign$compactBody${currency.symbol}"
        } else {
            "$sign${currency.symbol}$compactBody"
        }
    }

    fun formatEditableMajor(amountCents: Long, currency: CurrencyConfig): String {
        if (amountCents <= 0L) return ""
        return if (currency.showDecimals) {
            val major = amountCents / 100L
            val minor = amountCents % 100L
            if (minor == 0L) major.toString() else "$major,${minor.toString().padStart(2, '0')}"
        } else {
            (amountCents / 100L).toString()
        }
    }

    fun parseInputToCents(raw: String, currency: CurrencyConfig): Long? {
        val trimmed = raw.trim().replace(" ", "")
        if (trimmed.isEmpty() || trimmed.startsWith("-")) return null

        val normalized = if (!currency.showDecimals) {
            when {
                plainDigitsRegex.matches(trimmed) -> trimmed
                dotThousandsRegex.matches(trimmed) -> trimmed.replace(".", "")
                commaThousandsRegex.matches(trimmed) -> trimmed.replace(",", "")
                else -> return null
            }
        } else {
            when {
                dotThousandsCommaDecimalRegex.matches(trimmed) ->
                    trimmed.replace(".", "").replace(',', '.')
                commaThousandsDotDecimalRegex.matches(trimmed) ->
                    trimmed.replace(",", "")
                commaDecimalPlainRegex.matches(trimmed) ->
                    trimmed.replace(',', '.')
                dotDecimalPlainRegex.matches(trimmed) ->
                    trimmed
                currency.groupingSeparator == '.' && dotThousandsRegex.matches(trimmed) ->
                    trimmed.replace(".", "")
                else -> return null
            }
        }

        return try {
            val decimal = BigDecimal(normalized)
            val cents = decimal.multiply(BigDecimal(100)).longValueExact()
            if (cents > 0L) cents else null
        } catch (_: ArithmeticException) {
            null
        } catch (_: NumberFormatException) {
            null
        }
    }

    private fun formatTrimmed(value: Double, suffix: String): String {
        val roundedTenth = (value * 10.0).roundToLong()
        val whole = roundedTenth / 10L
        val tenth = roundedTenth % 10L
        return if (tenth == 0L) "${whole}$suffix" else "${whole}.${tenth}$suffix"
    }
}
