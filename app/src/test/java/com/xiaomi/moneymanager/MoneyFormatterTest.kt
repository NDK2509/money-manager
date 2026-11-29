package com.xiaomi.moneymanager

import androidx.compose.ui.text.AnnotatedString
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.ui.components.AmountInputFormatter
import com.xiaomi.moneymanager.ui.components.DotGroupingVisualTransformation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executors
import java.util.concurrent.Future

class MoneyFormatterTest {

    @Test
    fun format_allSupportedCurrencies_formatsWithCurrencySeparators() {
        assertEquals("$1,234.50", MoneyFormatter.format(123_450L, CurrencyConfig.USD))
        assertEquals("+$45.00", MoneyFormatter.format(4_500L, CurrencyConfig.USD, signed = true))
        assertEquals("-$12.50", MoneyFormatter.format(-1_250L, CurrencyConfig.USD, signed = true))

        assertEquals("250.000₫", MoneyFormatter.format(250_000_00L, CurrencyConfig.VND))
        assertEquals("1.500.000₫", MoneyFormatter.format(1_500_000_00L, CurrencyConfig.VND))

        assertEquals("€1.234,50", MoneyFormatter.format(123_450L, CurrencyConfig.EUR))
        assertEquals("¥1,234.50", MoneyFormatter.format(123_450L, CurrencyConfig.CNY))
        assertEquals("¥1,234", MoneyFormatter.format(123_400L, CurrencyConfig.JPY))
        assertEquals("£1,234.50", MoneyFormatter.format(123_450L, CurrencyConfig.GBP))
    }

    @Test
    fun format_isThreadSafeAcrossConcurrentCurrencies() {
        val pool = Executors.newFixedThreadPool(6)
        try {
            val tasks = mutableListOf<Future<Unit>>()
            repeat(60) { idx ->
                tasks += pool.submit<Unit> {
                    when (idx % 3) {
                        0 -> assertEquals("$1,234.50", MoneyFormatter.format(123_450L, CurrencyConfig.USD))
                        1 -> assertEquals("1.500.000₫", MoneyFormatter.format(1_500_000_00L, CurrencyConfig.VND))
                        else -> assertEquals("€1.234,50", MoneyFormatter.format(123_450L, CurrencyConfig.EUR))
                    }
                }
            }
            tasks.forEach { it.get() }
        } finally {
            pool.shutdown()
        }
    }

    @Test
    fun formatCompact_formatsSmallAndLargeValues() {
        assertEquals("$42", MoneyFormatter.formatCompact(4_200L, CurrencyConfig.USD))
        assertEquals("$1.2k", MoneyFormatter.formatCompact(120_000L, CurrencyConfig.USD))
        assertEquals("250k₫", MoneyFormatter.formatCompact(250_000_00L, CurrencyConfig.VND))
        assertEquals("1.5M₫", MoneyFormatter.formatCompact(1_500_000_00L, CurrencyConfig.VND))
    }

    @Test
    fun parseInputToCents_handlesGroupingAndDecimalsPerCurrency() {
        // Decimal currencies
        assertEquals(123_450L, MoneyFormatter.parseInputToCents("1,234.50", CurrencyConfig.USD))
        assertEquals(123_450L, MoneyFormatter.parseInputToCents("1.234,50", CurrencyConfig.USD))
        assertEquals(123_450L, MoneyFormatter.parseInputToCents("1234,50", CurrencyConfig.USD))
        assertEquals(123_450L, MoneyFormatter.parseInputToCents("1234.50", CurrencyConfig.USD))
        assertEquals(123_400L, MoneyFormatter.parseInputToCents("1234", CurrencyConfig.USD))
        assertEquals(123_450L, MoneyFormatter.parseInputToCents("1.234,50", CurrencyConfig.EUR))
        assertEquals(123_450L, MoneyFormatter.parseInputToCents("1,234.50", CurrencyConfig.EUR))

        // Zero-decimal currencies (VND / JPY)
        assertEquals(25_000_000L, MoneyFormatter.parseInputToCents("250000", CurrencyConfig.VND))
        assertEquals(5_000_000L, MoneyFormatter.parseInputToCents("50.000", CurrencyConfig.VND))
        assertEquals(150_000_000L, MoneyFormatter.parseInputToCents("1.500.000", CurrencyConfig.VND))
        assertEquals(25_000_000L, MoneyFormatter.parseInputToCents("250,000", CurrencyConfig.VND))
        assertEquals(25_000_000L, MoneyFormatter.parseInputToCents("250,000", CurrencyConfig.JPY))

        // Editable formatting
        assertEquals("1234,50", MoneyFormatter.formatEditableMajor(123_450L, CurrencyConfig.USD))
        assertEquals("250000", MoneyFormatter.formatEditableMajor(25_000_000L, CurrencyConfig.VND))

        // Invalid rejections
        assertNull(MoneyFormatter.parseInputToCents("", CurrencyConfig.USD))
        assertNull(MoneyFormatter.parseInputToCents("0", CurrencyConfig.USD))
        assertNull(MoneyFormatter.parseInputToCents("0", CurrencyConfig.VND))
        assertNull(MoneyFormatter.parseInputToCents("-50", CurrencyConfig.VND))
        assertNull(MoneyFormatter.parseInputToCents("-10", CurrencyConfig.USD))
        assertNull(MoneyFormatter.parseInputToCents("abc", CurrencyConfig.USD))
        assertNull(MoneyFormatter.parseInputToCents("abc", CurrencyConfig.VND))
        assertNull(MoneyFormatter.parseInputToCents("12.345", CurrencyConfig.USD))
        assertNull(MoneyFormatter.parseInputToCents("12.5", CurrencyConfig.VND))
        assertNull(MoneyFormatter.parseInputToCents("12,5", CurrencyConfig.VND))
    }

    @Test
    fun amountInputFormatter_formatsAndSanitizesWithDotAndCurrencyGrouping() {
        assertEquals("500", AmountInputFormatter.formatWithDotGrouping("500"))
        assertEquals("1.000", AmountInputFormatter.formatWithDotGrouping("1000"))
        assertEquals("1.500.000", AmountInputFormatter.formatWithDotGrouping("1500000"))
        assertEquals("12.345,67", AmountInputFormatter.formatWithDotGrouping("12345,67"))

        assertEquals("1500000", AmountInputFormatter.sanitize("1.500.000abc", allowDecimals = false))
        assertEquals("1234,56", AmountInputFormatter.sanitize("1234.567", allowDecimals = true))
        assertEquals("1234,50", AmountInputFormatter.sanitize("1,234.50", allowDecimals = true))
        assertEquals("1234,50", AmountInputFormatter.sanitize("1.234,50", allowDecimals = true))
        assertEquals("0,5", AmountInputFormatter.sanitize(".5", allowDecimals = true))
    }

    @Test
    fun dotGroupingVisualTransformation_preservesOffsetBoundsAndCurrencySeparators() {
        val usdVt = DotGroupingVisualTransformation(
            groupingSeparator = CurrencyConfig.USD.groupingSeparator,
            decimalSeparator = CurrencyConfig.USD.decimalSeparator
        )
        assertEquals("1,234.50", usdVt.filter(AnnotatedString("1234,50")).text.text)

        val eurVt = DotGroupingVisualTransformation(
            groupingSeparator = CurrencyConfig.EUR.groupingSeparator,
            decimalSeparator = CurrencyConfig.EUR.decimalSeparator
        )
        assertEquals("1.234,50", eurVt.filter(AnnotatedString("1234,50")).text.text)

        val vt = DotGroupingVisualTransformation()
        val samples = listOf("", "5", "500", "1000", "1500000", "12345,67")
        for (raw in samples) {
            val result = vt.filter(AnnotatedString(raw))
            val transformed = result.text.text
            for (i in 0..raw.length) {
                val t = result.offsetMapping.originalToTransformed(i)
                assertTrue("orig->trans out of bounds for $raw at $i: $t", t in 0..transformed.length)
            }
            for (j in 0..transformed.length) {
                val o = result.offsetMapping.transformedToOriginal(j)
                assertTrue("trans->orig out of bounds for $transformed at $j: $o", o in 0..raw.length)
            }
        }
    }
}
