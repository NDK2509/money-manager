package com.xiaomi.moneymanager

import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.PaymentWallet
import com.xiaomi.moneymanager.domain.BackupPreferences
import com.xiaomi.moneymanager.domain.CategoryBudget
import com.xiaomi.moneymanager.domain.Creditor
import com.xiaomi.moneymanager.domain.Debt
import com.xiaomi.moneymanager.domain.DebtDirection
import com.xiaomi.moneymanager.domain.Expense
import com.xiaomi.moneymanager.domain.ExpenseTemplate
import com.xiaomi.moneymanager.domain.JsonBackupCodec
import com.xiaomi.moneymanager.domain.MoneyBackupPayload
import com.xiaomi.moneymanager.domain.RecurringFrequency
import com.xiaomi.moneymanager.domain.RecurringRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class JsonBackupCodecTest {

    @Test
    fun encodeAndDecode_roundTripsFullV2PayloadWithUtf8Escapes() {
        val customPets = ExpenseCategory(
            id = "custom_pets",
            displayName = "Pet Care",
            colorHex = 0xFF10B981,
            iconKey = "pets",
            isBuiltIn = false
        )
        val payload = MoneyBackupPayload(
            schemaVersion = 3,
            exportedAtMillis = 1732800000000L,
            preferences = BackupPreferences(
                currencyCode = "VND",
                monthlyBudgetCents = 15_000_000_00L,
                categoryCapacityWeights = "bills:30,custom_pets:20,food:50"
            ),
            customCategories = listOf(customPets),
            expenses = listOf(
                Expense(
                    id = 42L,
                    title = "Cafe \"Latte\" & Tea\nIced",
                    amountCents = 6_500_00L,
                    category = customPets,
                    date = LocalDate.of(2026, 11, 20),
                    note = "Line1\t\\Path",
                    createdAtMillis = 1732800000100L,
                    wallet = PaymentWallet.E_WALLET,
                    recurringRuleId = 7L
                )
            ),
            categoryBudgets = listOf(
                CategoryBudget(
                    category = ExpenseCategory.FOOD,
                    monthlyLimitCents = 300_000_00L,
                    updatedAtMillis = 1732800000200L
                )
            ),
            recurringRules = listOf(
                RecurringRule(
                    id = 7L,
                    title = "Fiber Internet",
                    amountCents = 25_000_00L,
                    category = ExpenseCategory.BILLS,
                    wallet = PaymentWallet.BANK_CARD,
                    note = "Monthly ISP",
                    frequency = RecurringFrequency.MONTHLY,
                    dayOfMonth = 10,
                    dayOfWeek = 2,
                    nextDueDate = LocalDate.of(2026, 12, 10),
                    isActive = true,
                    autoPost = false,
                    lastPostedDate = LocalDate.of(2026, 11, 10),
                    createdAtMillis = 1732800000300L
                )
            ),
            templates = listOf(
                ExpenseTemplate(
                    id = 3L,
                    title = "Morning Coffee",
                    amountCents = 3_500_00L,
                    category = ExpenseCategory.FOOD,
                    wallet = PaymentWallet.CASH,
                    note = "Iced",
                    usageCount = 11,
                    createdAtMillis = 1732800000400L
                )
            ),
            debts = listOf(
                Debt(
                    id = 9L,
                    title = "Owed to Minh",
                    amountCents = 500_000_00L,
                    date = LocalDate.of(2026, 11, 29),
                    note = "Lunch split",
                    createdAtMillis = 1732800000500L,
                    creditorId = 5L,
                    creditorName = "Minh",
                    isPaid = false,
                    paidAtMillis = null,
                    direction = DebtDirection.I_OWE
                ),
                Debt(
                    id = 10L,
                    title = "Settled Loan to Minh",
                    amountCents = 50_000_00L,
                    date = LocalDate.of(2026, 11, 25),
                    note = "Paid",
                    createdAtMillis = 1732700000500L,
                    creditorId = 5L,
                    creditorName = "Minh",
                    isPaid = true,
                    paidAtMillis = 1732800000900L,
                    direction = DebtDirection.OWED_TO_ME
                )
            ),
            creditors = listOf(
                Creditor(
                    id = 5L,
                    name = "Minh",
                    phone = "0901234567",
                    note = "Friend",
                    colorHex = 0xFFEF4444L,
                    createdAtMillis = 1732600000000L
                )
            )
        )

        val json = JsonBackupCodec.encode(payload)
        val decoded = JsonBackupCodec.decode(json)
        assertTrue(decoded.isSuccess)

        val result = decoded.getOrThrow()
        assertEquals(JsonBackupCodec.CURRENT_SCHEMA_VERSION, result.schemaVersion)
        assertEquals("VND", result.preferences.currencyCode)
        assertEquals(15_000_000_00L, result.preferences.monthlyBudgetCents)
        assertEquals("bills:30,custom_pets:20,food:50", result.preferences.categoryCapacityWeights)
        assertEquals(payload.customCategories, result.customCategories)
        assertEquals(payload.expenses, result.expenses)
        assertEquals(payload.categoryBudgets, result.categoryBudgets)
        assertEquals(payload.recurringRules, result.recurringRules)
        assertEquals(payload.templates, result.templates)
        assertEquals(payload.debts, result.debts)
        assertEquals(payload.creditors, result.creditors)
    }

    @Test
    fun decode_supportsSchemaV1AndFallsBackUnknownCategoryAndWallet() {
        val v1Json = """
            {
              "schemaVersion": 1,
              "expenses": [
                {
                  "id": 1,
                  "title": "Unicode \u20ac Euro",
                  "amountCents": 1250,
                  "categoryId": "unknown_future_category",
                  "walletId": "crypto_vault",
                  "date": "2026-11-01"
                }
              ]
            }
        """.trimIndent()

        val result = JsonBackupCodec.decode(v1Json)
        assertTrue(result.isSuccess)
        val payload = result.getOrThrow()
        assertEquals(1, payload.schemaVersion)
        assertEquals(1, payload.expenses.size)
        assertEquals("Unicode € Euro", payload.expenses[0].title)
        assertEquals(ExpenseCategory.OTHER, payload.expenses[0].category)
        assertEquals(PaymentWallet.CASH, payload.expenses[0].wallet)

        val v2Json = """{"schemaVersion": 2, "expenses": []}"""
        val v2Result = JsonBackupCodec.decode(v2Json)
        assertTrue(v2Result.isSuccess)
        assertEquals(2, v2Result.getOrThrow().schemaVersion)
        assertTrue(v2Result.getOrThrow().customCategories.isEmpty())
    }

    @Test
    fun decode_rejectsInvalidSchemaNegativeAmountsAndOversizedPayloads() {
        assertTrue(JsonBackupCodec.decode("""{"schemaVersion": 99}""").isFailure)
        assertTrue(
            JsonBackupCodec.decode(
                """{"schemaVersion": 2, "expenses": [{"title": "Bad", "amountCents": -50, "categoryId": "food", "date": "2026-11-01"}]}"""
            ).isFailure
        )
        assertTrue(
            JsonBackupCodec.decode(
                """{"schemaVersion": 2, "expenses": [{"title": "Zero", "amountCents": 0, "categoryId": "food", "date": "2026-11-01"}]}"""
            ).isFailure
        )
        assertTrue(JsonBackupCodec.decode("""{"schemaVersion": 2""").isFailure)

        val oversized = "{\"schemaVersion\":2,\"pad\":\"" + "a".repeat(JsonBackupCodec.MAX_BACKUP_BYTES + 10) + "\"}"
        assertTrue(JsonBackupCodec.decode(oversized).isFailure)
    }

    @Test
    fun decode_rejectsExcessiveNestingInvalidEscapeNonBooleanAndNegativeIds() {
        // Depth > 64 rejection
        val deepNested = "{\"schemaVersion\":2,\"extra\":" + "[".repeat(66) + "]".repeat(66) + "}"
        assertTrue(JsonBackupCodec.decode(deepNested).isFailure)

        // Invalid \u+041 hex escape rejection
        val invalidUnicode = """
            {"schemaVersion":2,"expenses":[{"title":"Bad\u+041","amountCents":100,"categoryId":"food","date":"2026-11-01"}]}
        """.trimIndent()
        assertTrue(JsonBackupCodec.decode(invalidUnicode).isFailure)

        // Non-boolean isActive / autoPost rejection
        val nonBooleanRule = """
            {
              "schemaVersion":2,
              "recurringRules":[
                {"id":1,"title":"Rent","amountCents":1000,"categoryId":"housing","frequency":"monthly","nextDueDate":"2026-12-01","isActive":"false"}
              ]
            }
        """.trimIndent()
        assertTrue(JsonBackupCodec.decode(nonBooleanRule).isFailure)

        // Negative ID rejection
        val negativeExpenseId = """
            {"schemaVersion":2,"expenses":[{"id":-1,"title":"Coffee","amountCents":500,"categoryId":"food","date":"2026-11-01"}]}
        """.trimIndent()
        assertTrue(JsonBackupCodec.decode(negativeExpenseId).isFailure)

        val negativeRuleId = """
            {"schemaVersion":2,"recurringRules":[{"id":-5,"title":"Rent","amountCents":500,"categoryId":"housing","frequency":"monthly","nextDueDate":"2026-12-01"}]}
        """.trimIndent()
        assertTrue(JsonBackupCodec.decode(negativeRuleId).isFailure)

        val negativeTemplateId = """
            {"schemaVersion":2,"templates":[{"id":-2,"title":"Coffee","amountCents":500,"categoryId":"food"}]}
        """.trimIndent()
        assertTrue(JsonBackupCodec.decode(negativeTemplateId).isFailure)

        // Positive Double saturation overflow rejection
        val overflowAmount = """
            {"schemaVersion":2,"expenses":[{"title":"Huge","amountCents":9223372036854775808.0,"categoryId":"food","date":"2026-11-01"}]}
        """.trimIndent()
        assertTrue(JsonBackupCodec.decode(overflowAmount).isFailure)
    }
}
