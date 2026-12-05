package com.xiaomi.moneymanager

import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.PaymentWallet
import com.xiaomi.moneymanager.domain.Creditor
import com.xiaomi.moneymanager.domain.DebtDirection
import com.xiaomi.moneymanager.domain.QuickChatParser
import com.xiaomi.moneymanager.domain.QuickChatRecordKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class QuickChatParserTest {

    private val today = LocalDate.of(2026, 12, 5)
    private val defaultCategories = ExpenseCategory.entries + ExpenseCategory(
        id = "custom_laundry",
        displayName = "Laundry",
        colorHex = 0xFF0EA5E9,
        iconKey = "laundry",
        isBuiltIn = false
    )
    private val sampleCreditors = listOf(
        Creditor(id = 1L, name = "Alex"),
        Creditor(id = 2L, name = "Sam")
    )

    @Test
    fun `parses complete English expense with k shorthand and e-wallet`() {
        val draft = QuickChatParser.parseLocalFallback(
            input = "Lunch 55k via e-wallet",
            pendingDraft = null,
            today = today,
            currency = CurrencyConfig.VND,
            categories = defaultCategories,
            creditors = sampleCreditors
        )

        assertTrue(draft.isComplete())
        assertEquals(QuickChatRecordKind.EXPENSE, draft.kind)
        assertEquals(55_000_00L, draft.amountCents)
        assertEquals(ExpenseCategory.FOOD.id, draft.categoryId)
        assertEquals(PaymentWallet.E_WALLET.id, draft.walletId)
        assertEquals("Lunch", draft.title)
    }

    @Test
    fun `parses million shorthand amount and relative yesterday date`() {
        val draft = QuickChatParser.parseLocalFallback(
            input = "Lent Sam 1.5m yesterday",
            pendingDraft = null,
            today = today,
            currency = CurrencyConfig.VND,
            categories = defaultCategories,
            creditors = sampleCreditors
        )

        assertTrue(draft.isComplete())
        assertEquals(QuickChatRecordKind.DEBT, draft.kind)
        assertEquals(DebtDirection.OWED_TO_ME, draft.debtDirection)
        assertEquals("Sam", draft.personName)
        assertEquals(1_500_000_00L, draft.amountCents)
        assertEquals(today.minusDays(1), draft.date)
    }

    @Test
    fun `parses two-way debts accurately for I_OWE and OWED_TO_ME`() {
        val oweAlex = QuickChatParser.parseLocalFallback(
            input = "Owe Alex 200k",
            pendingDraft = null,
            today = today,
            currency = CurrencyConfig.VND,
            categories = defaultCategories,
            creditors = sampleCreditors
        )
        assertTrue(oweAlex.isComplete())
        assertEquals(QuickChatRecordKind.DEBT, oweAlex.kind)
        assertEquals(DebtDirection.I_OWE, oweAlex.debtDirection)
        assertEquals("Alex", oweAlex.personName)
        assertEquals(200_000_00L, oweAlex.amountCents)

        val miaOwesMe = QuickChatParser.parseLocalFallback(
            input = "Mia owes me 300k",
            pendingDraft = null,
            today = today,
            currency = CurrencyConfig.VND,
            categories = defaultCategories,
            creditors = sampleCreditors
        )
        assertTrue(miaOwesMe.isComplete())
        assertEquals(QuickChatRecordKind.DEBT, miaOwesMe.kind)
        assertEquals(DebtDirection.OWED_TO_ME, miaOwesMe.debtDirection)
        assertEquals("Mia", miaOwesMe.personName)
        assertEquals(300_000_00L, miaOwesMe.amountCents)
    }

    @Test
    fun `multi-turn conversation merges partial expense info until complete`() {
        val turn1 = QuickChatParser.parseLocalFallback(
            input = "Coffee",
            pendingDraft = null,
            today = today,
            currency = CurrencyConfig.VND,
            categories = defaultCategories,
            creditors = sampleCreditors
        )
        assertFalse(turn1.isComplete())
        assertEquals(QuickChatRecordKind.EXPENSE, turn1.kind)
        assertEquals("Coffee", turn1.title)
        assertEquals(ExpenseCategory.FOOD.id, turn1.categoryId)

        val turn2Fallback = QuickChatParser.parseLocalFallback(
            input = "35k bank transfer",
            pendingDraft = turn1,
            today = today,
            currency = CurrencyConfig.VND,
            categories = defaultCategories,
            creditors = sampleCreditors
        )
        val merged = QuickChatParser.mergeWithAiAndFallback(
            aiOutcome = null,
            fallbackDraft = turn2Fallback,
            pendingDraft = turn1
        )
        assertTrue(merged.draft.isComplete())
        assertEquals("Coffee", merged.draft.title)
        assertEquals(35_000_00L, merged.draft.amountCents)
        assertEquals(PaymentWallet.BANK_CARD.id, merged.draft.walletId)
    }

    @Test
    fun `multi-turn debt merges person name after missing person follow-up`() {
        val turn1 = QuickChatParser.parseLocalFallback(
            input = "Owe 500k",
            pendingDraft = null,
            today = today,
            currency = CurrencyConfig.VND,
            categories = defaultCategories,
            creditors = sampleCreditors
        )
        assertFalse(turn1.isComplete())
        assertEquals(QuickChatRecordKind.DEBT, turn1.kind)
        assertEquals(500_000_00L, turn1.amountCents)
        assertNull(turn1.personName)

        val turn2 = QuickChatParser.parseLocalFallback(
            input = "Daniel",
            pendingDraft = turn1,
            today = today,
            currency = CurrencyConfig.VND,
            categories = defaultCategories,
            creditors = sampleCreditors
        )
        val merged = QuickChatParser.mergeWithAiAndFallback(
            aiOutcome = null,
            fallbackDraft = turn2,
            pendingDraft = turn1
        )
        assertTrue(merged.draft.isComplete())
        assertEquals(QuickChatRecordKind.DEBT, merged.draft.kind)
        assertEquals("Daniel", merged.draft.personName)
        assertEquals(500_000_00L, merged.draft.amountCents)
    }

    @Test
    fun `parses AICore JSON response with fenced markdown and matches custom category`() {
        val rawAiJson = """
            ```json
            {
              "recordType": "expense",
              "title": "Laundry",
              "amountMajor": 85000,
              "categoryId": "custom_laundry",
              "walletId": "e_wallet",
              "date": "2026-12-04",
              "debtDirection": null,
              "personName": null,
              "note": "corner shop",
              "missingQuestion": null
            }
            ```
        """.trimIndent()

        val outcome = QuickChatParser.parseAiJsonResponse(
            rawText = rawAiJson,
            today = today,
            categories = defaultCategories
        )

        assertNotNull(outcome)
        val draft = outcome!!.draft
        assertTrue(draft.isComplete())
        assertEquals(QuickChatRecordKind.EXPENSE, draft.kind)
        assertEquals("Laundry", draft.title)
        assertEquals(85_000_00L, draft.amountCents)
        assertEquals("custom_laundry", draft.categoryId)
        assertEquals(PaymentWallet.E_WALLET.id, draft.walletId)
        assertEquals(LocalDate.of(2026, 12, 4), draft.date)
        assertEquals("Corner shop", draft.note)
    }

    @Test
    fun `capitalizes lowercase AI parsed title person name note and follow-up question`() {
        val rawAiJson = """
            {
              "recordType": "debt",
              "title": "iced coffee",
              "amountMajor": null,
              "categoryId": null,
              "walletId": null,
              "date": null,
              "debtDirection": "i_owe",
              "personName": "alex morgan",
              "note": "near office",
              "missingQuestion": "how much was it?"
            }
        """.trimIndent()

        val outcome = QuickChatParser.parseAiJsonResponse(
            rawText = rawAiJson,
            today = today,
            categories = defaultCategories
        )

        assertNotNull(outcome)
        assertEquals("Iced coffee", outcome!!.draft.title)
        assertEquals("Alex Morgan", outcome.draft.personName)
        assertEquals("Near office", outcome.draft.note)
        assertEquals("How much was it?", outcome.assistantReply)
    }

    @Test
    fun `deterministic amount wins over AI estimate when merged`() {
        val aiOutcome = QuickChatParser.parseAiJsonResponse(
            rawText = """
                {"recordType":"expense","title":"Noodle lunch","amountMajor":50,"categoryId":"food","walletId":"cash"}
            """.trimIndent(),
            today = today,
            categories = defaultCategories
        )
        val fallbackDraft = QuickChatParser.parseLocalFallback(
            input = "Noodle lunch 50k",
            pendingDraft = null,
            today = today,
            currency = CurrencyConfig.VND,
            categories = defaultCategories,
            creditors = sampleCreditors
        )
        val merged = QuickChatParser.mergeWithAiAndFallback(aiOutcome, fallbackDraft, null)

        assertTrue(merged.draft.isComplete())
        assertEquals(50_000_00L, merged.draft.amountCents)
        assertEquals("Noodle lunch", merged.draft.title)
    }

    @Test
    fun `parses English USD amount and explicit dd-MM date`() {
        val draft = QuickChatParser.parseLocalFallback(
            input = "Grab ride 12.5$ on 03/12 credit card",
            pendingDraft = null,
            today = today,
            currency = CurrencyConfig.USD,
            categories = defaultCategories,
            creditors = sampleCreditors
        )

        assertTrue(draft.isComplete())
        assertEquals(12_50L, draft.amountCents)
        assertEquals(ExpenseCategory.TRANSPORT.id, draft.categoryId)
        assertEquals(PaymentWallet.CREDIT_CARD.id, draft.walletId)
        assertEquals(LocalDate.of(2026, 12, 3), draft.date)
    }

    @Test
    fun `prompt includes built-in hints and user custom categories dynamically`() {
        val prompt = QuickChatParser.buildAiCorePrompt(
            userMessage = "Bought new jacket 100k",
            pendingDraft = null,
            today = today,
            currency = CurrencyConfig.VND,
            categories = defaultCategories,
            creditors = sampleCreditors
        )

        assertTrue(prompt.contains("Available Categories"))
        assertTrue(prompt.contains("custom_laundry | Laundry (custom category, icon/topic: laundry)"))
        assertTrue(prompt.contains("shopping | Shopping (clothes, apparel"))
        assertTrue(prompt.contains("categoryHint"))
    }

    @Test
    fun `clothes expense resolves to Shopping even if AI initially picks Other`() {
        val aiOutcome = QuickChatParser.parseAiJsonResponse(
            rawText = """
                {"recordType":"expense","title":"Buy clothes","amountMajor":100000,"categoryId":"other","categoryHint":"clothes","walletId":"cash"}
            """.trimIndent(),
            today = today,
            categories = defaultCategories
        )

        assertNotNull(aiOutcome)
        assertEquals(ExpenseCategory.SHOPPING.id, aiOutcome!!.draft.categoryId)

        val fallback = QuickChatParser.parseLocalFallback(
            input = "Bought clothes 100k",
            pendingDraft = null,
            today = today,
            currency = CurrencyConfig.VND,
            categories = defaultCategories,
            creditors = sampleCreditors
        )
        assertEquals(ExpenseCategory.SHOPPING.id, fallback.categoryId)
    }

    @Test
    fun `resolves flexible AI category aliases like parenthesized labels and apparel synonyms`() {
        val parenthesized = QuickChatParser.parseAiJsonResponse(
            rawText = """
                {"recordType":"expense","title":"New jeans","amountMajor":45,"category":"shopping(Shopping)","wallet":"card"}
            """.trimIndent(),
            today = today,
            categories = defaultCategories
        )
        assertEquals(ExpenseCategory.SHOPPING.id, parenthesized!!.draft.categoryId)
        assertEquals(PaymentWallet.BANK_CARD.id, parenthesized.draft.walletId)

        val synonymOnly = QuickChatParser.parseAiJsonResponse(
            rawText = """
                {"recordType":"expense","title":"Wardrobe item","amountMajor":30,"category":"Apparel"}
            """.trimIndent(),
            today = today,
            categories = defaultCategories
        )
        assertEquals(ExpenseCategory.SHOPPING.id, synonymOnly!!.draft.categoryId)
    }

    @Test
    fun `custom category matching iconKey or name takes priority over built-in categories`() {
        val customWardrobe = ExpenseCategory(
            id = "custom_wardrobe",
            displayName = "Wardrobe",
            colorHex = 0xFFA855F7,
            iconKey = "clothes",
            isBuiltIn = false
        )
        val categoriesWithWardrobe = ExpenseCategory.entries + customWardrobe

        val fromHint = QuickChatParser.parseAiJsonResponse(
            rawText = """
                {"recordType":"expense","title":"Shirt and pants","amountMajor":100000,"categoryId":"other","categoryHint":"clothes"}
            """.trimIndent(),
            today = today,
            categories = categoriesWithWardrobe
        )
        assertEquals("custom_wardrobe", fromHint!!.draft.categoryId)

        val fromLaundryTitle = QuickChatParser.parseAiJsonResponse(
            rawText = """
                {"recordType":"expense","title":"Dry cleaning service","amountMajor":60000,"categoryId":"other"}
            """.trimIndent(),
            today = today,
            categories = defaultCategories
        )
        assertEquals("custom_laundry", fromLaundryTitle!!.draft.categoryId)
    }

    @Test
    fun `mergeWithAiAndFallback never lets AI Other overwrite a specific category`() {
        val aiReturnedOther = QuickChatParser.parseAiJsonResponse(
            rawText = """
                {"recordType":"expense","title":"Morning latte","amountMajor":45000,"categoryId":"other"}
            """.trimIndent(),
            today = today,
            categories = defaultCategories
        )
        val fallbackFoundFood = QuickChatParser.parseLocalFallback(
            input = "Morning latte 45k",
            pendingDraft = null,
            today = today,
            currency = CurrencyConfig.VND,
            categories = defaultCategories,
            creditors = sampleCreditors
        )
        val merged = QuickChatParser.mergeWithAiAndFallback(
            aiOutcome = aiReturnedOther,
            fallbackDraft = fallbackFoundFood,
            pendingDraft = null,
            categories = defaultCategories
        )

        assertEquals(ExpenseCategory.FOOD.id, merged.draft.categoryId)
    }

    @Test
    fun `prompt instructs never translating user language while keeping original wording`() {
        val prompt = QuickChatParser.buildAiCorePrompt(
            userMessage = "Bought shirt and pants 100k",
            pendingDraft = null,
            today = today,
            currency = CurrencyConfig.VND,
            categories = defaultCategories,
            creditors = sampleCreditors
        )

        assertTrue(prompt.contains("NEVER translate title, note, or personName"))
        assertTrue(prompt.contains("SAME language as the user message"))
    }

    @Test
    fun `preserves non-ASCII user title and rejects translated English override while keeping category`() {
        val nonAsciiInput = "\u670d\u3092\u8cfc\u5165 100k"
        val translatedAi = QuickChatParser.parseAiJsonResponse(
            rawText = """
                {"recordType":"expense","title":"Buy clothes","amountMajor":100000,"categoryId":"shopping","categoryHint":"clothes","note":"Clothing purchase"}
            """.trimIndent(),
            today = today,
            categories = defaultCategories
        )
        val fallback = QuickChatParser.parseLocalFallback(
            input = nonAsciiInput,
            pendingDraft = null,
            today = today,
            currency = CurrencyConfig.VND,
            categories = defaultCategories,
            creditors = sampleCreditors
        )
        val merged = QuickChatParser.mergeWithAiAndFallback(
            aiOutcome = translatedAi,
            fallbackDraft = fallback,
            pendingDraft = null,
            categories = defaultCategories,
            originalUserMessage = nonAsciiInput
        )

        assertEquals(ExpenseCategory.SHOPPING.id, merged.draft.categoryId)
        assertEquals("\u670d\u3092\u8cfc\u5165", merged.draft.title)
        assertEquals("", merged.draft.note)

        val preservedAi = QuickChatParser.parseAiJsonResponse(
            rawText = """
                {"recordType":"expense","title":"\u670d\u3092\u8cfc\u5165","amountMajor":100000,"categoryId":"shopping","categoryHint":"clothes","note":null}
            """.trimIndent(),
            today = today,
            categories = defaultCategories
        )
        val mergedPreserved = QuickChatParser.mergeWithAiAndFallback(
            aiOutcome = preservedAi,
            fallbackDraft = fallback,
            pendingDraft = null,
            categories = defaultCategories,
            originalUserMessage = nonAsciiInput
        )
        assertEquals("\u670d\u3092\u8cfc\u5165", mergedPreserved.draft.title)
        assertEquals(ExpenseCategory.SHOPPING.id, mergedPreserved.draft.categoryId)
    }
}
