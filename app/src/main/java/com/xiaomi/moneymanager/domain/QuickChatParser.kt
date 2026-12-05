package com.xiaomi.moneymanager.domain

import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.MoneyFormatter
import com.xiaomi.moneymanager.data.PaymentWallet
import java.math.BigDecimal
import java.text.Normalizer
import java.time.LocalDate
import java.util.Locale

/**
 * Pure-Kotlin natural language + AICore structured JSON parser for Quick Chat.
 * Combines on-device Gemini Nano extraction with deterministic local parsing
 * so amounts, dates, wallets, categories, and two-way debts stay accurate offline and across turns.
 */
object QuickChatParser {

    private val dateFullRegex = Regex("\\b(\\d{1,2})[/-](\\d{1,2})[/-](\\d{2,4})\\b")
    private val dateShortRegex = Regex("\\b(\\d{1,2})[/-](\\d{1,2})\\b")

    private val suffixAmountRegex = Regex(
        "(?i)(?<![\\d.,/\\-])(\\d+(?:[.,]\\d{1,3})*)\\s*(m|k|vnd|usd|\\$|€|eur|£|gbp|¥|jpy|cny)(?![\\p{L}\\d])"
    )
    private val prefixCurrencyRegex = Regex(
        "(?i)([\\$€£¥])\\s*(\\d+(?:[.,]\\d{1,3})*)(?![\\p{L}\\d])"
    )
    private val standaloneNumberRegex = Regex(
        "(?<![\\d.,/\\-:\\p{L}])(\\d{1,3}(?:[.,]\\d{3})+|\\d+(?:[.,]\\d{1,2})?)(?![\\d.,/\\-\\p{L}])"
    )

    private val owedToMePersonRegexes = listOf(
        Regex("(?i)\\b([\\p{L}][\\p{L}]{0,18}(?:\\s+[\\p{L}]{1,15})?)\\s+owes\\s+me\\b"),
        Regex("(?i)\\blent\\s+([\\p{L}][\\p{L}]{0,18}(?:\\s+[\\p{L}]{1,15})?)\\b(?=\\s+(?:\\d|\\$|€|£|¥|today|yesterday|tomorrow|for)|$)")
    )

    private val iOwePersonRegexes = listOf(
        Regex("(?i)\\b(?:owe|borrowed\\s+from)\\s+([\\p{L}][\\p{L}]{0,18}(?:\\s+[\\p{L}]{1,15})?)(?=\\s+(?:\\d|\\$|€|£|¥|today|yesterday|tomorrow|for|to)|$)")
    )

    private val builtInCategoryHints: Map<String, String> = mapOf(
        ExpenseCategory.FOOD.id to "meals, lunch, dinner, breakfast, snacks, coffee, drinks, restaurants, groceries",
        ExpenseCategory.TRANSPORT.id to "ride-hailing, taxi, fuel, gas, motorbike, bus, parking, train, flight",
        ExpenseCategory.SHOPPING.id to "clothes, apparel, shirt, pants, shoes, dress, bags, accessories, electronics, personal items, online/store purchases",
        ExpenseCategory.BILLS.id to "electricity, water, internet, wifi, phone, utilities, subscriptions",
        ExpenseCategory.ENTERTAINMENT.id to "movies, cinema, games, music, streaming, travel, outings",
        ExpenseCategory.HEALTH.id to "medicine, pharmacy, doctor, hospital, dental, gym, fitness",
        ExpenseCategory.EDUCATION.id to "books, courses, tuition, school, classes, study",
        ExpenseCategory.HOUSING.id to "rent, apartment, room, home repair, maintenance, cleaning",
        ExpenseCategory.OTHER.id to "ONLY when none of the listed categories fit"
    )

    private val iconKeySynonyms: Map<String, List<String>> = mapOf(
        "clothes" to listOf("clothes", "clothing", "apparel", "shirt", "pants", "trousers", "jeans", "dress", "jacket", "shoes", "outfit", "fashion", "wear"),
        "laundry" to listOf("laundry", "washing", "dry cleaning", "ironing"),
        "coffee" to listOf("coffee", "cafe", "latte", "espresso", "cappuccino"),
        "drinks" to listOf("drink", "drinks", "tea", "milk tea", "juice", "soda", "beverage"),
        "grocery" to listOf("grocery", "groceries", "supermarket", "produce", "mart"),
        "fuel" to listOf("fuel", "gas", "gasoline", "petrol"),
        "motorbike" to listOf("motorbike", "scooter", "motorcycle", "bike"),
        "parking" to listOf("parking", "garage", "valet"),
        "flight" to listOf("flight", "airline", "airfare", "plane"),
        "gift" to listOf("gift", "present", "birthday"),
        "phone" to listOf("phone", "mobile", "topup", "sim"),
        "gaming" to listOf("game", "gaming", "console", "steam"),
        "music" to listOf("music", "spotify", "concert", "album"),
        "fitness" to listOf("gym", "fitness", "workout", "yoga", "sport"),
        "work" to listOf("work", "office", "coworking", "stationery"),
        "pets" to listOf("pet", "pets", "dog", "cat", "vet"),
        "beauty" to listOf("beauty", "cosmetics", "skincare", "makeup", "salon", "haircut"),
        "cleaning" to listOf("cleaning", "detergent", "housekeeping"),
        "electricity" to listOf("electric", "electricity", "power"),
        "water" to listOf("water", "plumbing"),
        "wifi" to listOf("wifi", "internet", "broadband", "fiber"),
        "medicine" to listOf("medicine", "pharmacy", "drugstore", "vitamin"),
        "baby" to listOf("baby", "diaper", "infant", "kids"),
        "repair" to listOf("repair", "fix", "maintenance"),
        "books" to listOf("book", "books", "ebook", "novel"),
        "hotel" to listOf("hotel", "lodging", "resort", "stay"),
        "charity" to listOf("charity", "donation", "donate")
    )

    private val categoryKeywords: List<Pair<String, List<String>>> = listOf(
        ExpenseCategory.FOOD.id to listOf(
            "coffee", "cafe", "latte", "espresso", "cappuccino", "tea", "matcha", "milk tea",
            "lunch", "dinner", "breakfast", "food", "snack", "pizza", "burger", "drink",
            "drinks", "restaurant", "dining", "meal", "noodles", "starbucks", "grocery",
            "groceries", "supermarket", "bakery", "boba"
        ),
        ExpenseCategory.TRANSPORT.id to listOf(
            "grab", "taxi", "fuel", "gas", "gasoline", "petrol", "parking", "uber", "train",
            "flight", "metro", "bus", "ride", "transport", "commute", "toll", "motorbike", "scooter"
        ),
        ExpenseCategory.SHOPPING.id to listOf(
            "shopping", "clothes", "clothing", "apparel", "outfit", "garment", "pants",
            "trousers", "jeans", "jacket", "coat", "dress", "skirt", "shirt", "t-shirt",
            "tshirt", "shoes", "sneakers", "wear", "fashion", "accessories", "electronics",
            "cosmetics", "skincare", "bag", "mart", "mall", "store", "market", "amazon",
            "buy", "bought", "purchase"
        ),
        ExpenseCategory.BILLS.id to listOf(
            "bill", "bills", "electric", "electricity", "water", "internet", "wifi",
            "phone", "subscription", "utility", "utilities", "power", "broadband"
        ),
        ExpenseCategory.ENTERTAINMENT.id to listOf(
            "movie", "cinema", "ticket", "concert", "entertainment", "travel",
            "game", "gaming", "netflix", "spotify", "karaoke", "music", "hotel"
        ),
        ExpenseCategory.HEALTH.id to listOf(
            "medicine", "doctor", "hospital", "pharmacy", "health", "clinic",
            "dental", "gym", "yoga", "vitamin", "fitness", "medical"
        ),
        ExpenseCategory.EDUCATION.id to listOf(
            "book", "books", "course", "tuition", "study", "class", "school", "training"
        ),
        ExpenseCategory.HOUSING.id to listOf(
            "rent", "apartment", "housing", "repair", "maintenance", "condo", "cleaning", "laundry"
        )
    )

    private val fillerStopWords = setOf(
        "today", "yesterday", "tomorrow", "money", "for", "from", "to", "with", "me", "the", "a", "an"
    )

    fun buildAiCorePrompt(
        userMessage: String,
        pendingDraft: QuickChatDraft?,
        today: LocalDate,
        currency: CurrencyConfig,
        categories: List<ExpenseCategory>,
        creditors: List<Creditor>
    ): String {
        val customCategories = categories.filter { !it.isBuiltIn }
        val builtInCategories = categories.filter { it.isBuiltIn }
        val categoryBlock = buildString {
            customCategories.forEach { cat ->
                appendLine("- ${cat.id} | ${cat.displayName} (custom category, icon/topic: ${cat.iconKey})")
            }
            builtInCategories.forEach { cat ->
                val hint = builtInCategoryHints[cat.id] ?: cat.displayName
                appendLine("- ${cat.id} | ${cat.displayName} ($hint)")
            }
        }.trimEnd()

        val walletIds = PaymentWallet.entries.joinToString(", ") { "${it.id}(${it.displayName})" }
        val creditorNames = creditors.take(15).joinToString(", ") { it.name }.ifBlank { "none" }
        val pendingBlock = if (pendingDraft != null && pendingDraft.hasAnyField) {
            "Pending draft from earlier turn: " +
                "kind=${pendingDraft.kind?.name?.lowercase() ?: "null"}, " +
                "title=${pendingDraft.title ?: "null"}, " +
                "amountMajor=${pendingDraft.amountCents?.let { it / 100.0 } ?: "null"}, " +
                "categoryId=${pendingDraft.categoryId ?: "null"}, " +
                "walletId=${pendingDraft.walletId ?: "null"}, " +
                "date=${pendingDraft.date ?: "null"}, " +
                "debtDirection=${pendingDraft.debtDirection?.id ?: "null"}, " +
                "personName=${pendingDraft.personName ?: "null"}"
        } else {
            "Pending draft: none"
        }

        return buildString {
            appendLine("You are an expense & debt parser inside an Android Money Manager app.")
            appendLine("The user may write in any language (English, Vietnamese, etc.). Understand the meaning and extract a single flat JSON object (NO markdown, NO prose).")
            appendLine("Today: $today. Display currency: ${currency.code} (${currency.symbol}).")
            appendLine("Available Categories (pick one exact id):")
            appendLine(categoryBlock)
            appendLine("Wallets: $walletIds")
            appendLine("Known Debt Book people: $creditorNames")
            appendLine(pendingBlock)
            appendLine("Rules:")
            appendLine("1) Output ONLY valid flat JSON with keys: recordType, title, amountMajor, categoryId, categoryHint, walletId, date, debtDirection, personName, note, missingQuestion.")
            appendLine("2) recordType is \"expense\", \"debt\", or null.")
            appendLine("3) amountMajor is a positive number in major units (e.g. 55k -> 55000, 1.5m -> 1500000, \$12.5 -> 12.5) or null.")
            appendLine("4) categoryId MUST be one exact id from Available Categories. Prefer a matching custom category when specific. Never return \"other\" if a specific category fits (e.g. clothing/apparel/shoes -> shopping, meals/coffee -> food, rides/fuel -> transport). Always put an internal-only 1-2 word English topic in categoryHint (e.g. \"clothes\", \"coffee\", \"laundry\") for category matching.")
            appendLine("5) NEVER translate title, note, or personName. Preserve the user's exact original language and meaning verbatim (only remove amount/date/wallet tokens and capitalize the first letter). Set note to null unless the user wrote extra detail beyond the title. debtDirection is \"i_owe\" or \"owed_to_me\" or null.")
            appendLine("6) Use YYYY-MM-DD for date or null if unspecified.")
            appendLine("7) If required info is missing (amount or description/person), ask a short follow-up question in the SAME language as the user message in missingQuestion, otherwise null.")
            appendLine("Examples:")
            appendLine("Input: \"Bought shirt and pants 100k\" -> {\"recordType\":\"expense\",\"title\":\"Bought shirt and pants\",\"amountMajor\":100000,\"categoryId\":\"shopping\",\"categoryHint\":\"clothes\",\"walletId\":\"cash\",\"date\":null,\"debtDirection\":null,\"personName\":null,\"note\":null,\"missingQuestion\":null}")
            appendLine("Input: \"Owe Alex 200k\" -> {\"recordType\":\"debt\",\"title\":null,\"amountMajor\":200000,\"categoryId\":null,\"categoryHint\":null,\"walletId\":null,\"date\":null,\"debtDirection\":\"i_owe\",\"personName\":\"Alex\",\"note\":null,\"missingQuestion\":null}")
            append("User message: \"\"\"")
            append(userMessage.replace("\"\"\"", "'"))
            append("\"\"\"")
        }
    }

    fun parseAiJsonResponse(
        rawText: String,
        today: LocalDate,
        categories: List<ExpenseCategory>
    ): QuickChatParseOutcome? {
        val jsonFields = extractFlatJsonFields(rawText) ?: return null
        if (jsonFields.isEmpty()) return null

        val rawType = (jsonFields["recordType"] ?: jsonFields["type"])?.lowercase(Locale.ROOT)
        val recordType = when (rawType) {
            "expense" -> QuickChatRecordKind.EXPENSE
            "debt" -> QuickChatRecordKind.DEBT
            else -> null
        }

        val amountCents = (jsonFields["amountMajor"] ?: jsonFields["amount"])
            ?.let(::parsePositiveMajorStringToCents)

        val title = jsonFields["title"]?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
            ?.let(::capitalizeFirstLetter)
        val personName = (jsonFields["personName"] ?: jsonFields["person"] ?: jsonFields["creditor"])
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
            ?.let(::capitalizeWords)
        val note = jsonFields["note"]?.trim()
            ?.takeIf { !it.equals("null", true) }
            ?.let(::capitalizeFirstLetter)
            .orEmpty()
        val missingQuestion = jsonFields["missingQuestion"]?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
            ?.let(::capitalizeFirstLetter)

        val rawCat = (jsonFields["categoryId"] ?: jsonFields["category"])?.trim()
        val categoryHint = (jsonFields["categoryHint"] ?: jsonFields["topic"])?.trim()
        val matchedCategoryId = if (recordType == QuickChatRecordKind.DEBT) {
            null
        } else {
            resolveCategoryId(
                rawCategory = rawCat,
                categoryHint = categoryHint,
                title = title,
                note = note,
                categories = categories
            )
        }

        val rawWallet = (jsonFields["walletId"] ?: jsonFields["wallet"])?.trim().orEmpty()
        val matchedWalletId = matchWalletAlias(rawWallet)

        val parsedDate = jsonFields["date"]?.trim()?.let { dateStr ->
            runCatching { LocalDate.parse(dateStr) }.getOrNull()
        }

        val debtDirection = when (jsonFields["debtDirection"]?.lowercase(Locale.ROOT)) {
            "i_owe", "owe", "borrowed" -> DebtDirection.I_OWE
            "owed_to_me", "lent", "owed" -> DebtDirection.OWED_TO_ME
            else -> null
        }

        val draft = QuickChatDraft(
            kind = recordType,
            title = title,
            amountCents = amountCents,
            categoryId = matchedCategoryId,
            walletId = matchedWalletId,
            date = parsedDate,
            note = note,
            debtDirection = debtDirection,
            personName = personName
        )
        return QuickChatParseOutcome(
            draft = draft,
            assistantReply = missingQuestion,
            usedAiCore = true
        )
    }

    fun parseLocalFallback(
        input: String,
        pendingDraft: QuickChatDraft?,
        today: LocalDate,
        currency: CurrencyConfig,
        categories: List<ExpenseCategory>,
        creditors: List<Creditor>
    ): QuickChatDraft {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return QuickChatDraft()

        val normalized = normalizeFolded(trimmed)
        val parsedDate = extractDate(trimmed, normalized, today)
        val parsedAmount = extractAmountCents(trimmed, currency)
        val parsedWalletId = matchWalletFromText(normalized)

        val debtParse = extractDebtInfo(trimmed, normalized, creditors)
        val hasDebtSignal = debtParse != null
        val isContinuingDebt = !hasDebtSignal && pendingDraft?.kind == QuickChatRecordKind.DEBT

        val resolvedKind: QuickChatRecordKind? = when {
            hasDebtSignal -> QuickChatRecordKind.DEBT
            isContinuingDebt -> QuickChatRecordKind.DEBT
            pendingDraft?.kind == QuickChatRecordKind.EXPENSE -> QuickChatRecordKind.EXPENSE
            else -> null
        }

        var personName = debtParse?.personName
        var debtDirection = debtParse?.direction
        if (resolvedKind == QuickChatRecordKind.DEBT && personName == null) {
            personName = matchExistingCreditor(normalized, creditors)
        }
        // Handle follow-up turn where user replies with a person name like "Daniel" or "Alex"
        if (isContinuingDebt && personName == null && pendingDraft?.personName.isNullOrBlank()) {
            val cleanedName = extractSimpleNameCandidate(trimmed)
            if (cleanedName != null && parsedAmount == null && parsedWalletId == null && parsedDate == null) {
                personName = cleanedName
            }
        }
        if (isContinuingDebt && debtDirection == null) {
            debtDirection = when {
                normalized.contains("owes me") || normalized.contains("owed to me") ||
                    normalized.contains("lent ") -> DebtDirection.OWED_TO_ME
                normalized.contains("i owe") || normalized.contains("owe ") -> DebtDirection.I_OWE
                else -> null
            }
        }

        val matchedCategoryId = if (resolvedKind == QuickChatRecordKind.DEBT) {
            null
        } else {
            matchCategoryId(normalized, categories)
        }

        val title = extractCleanTitle(
            original = trimmed,
            kind = resolvedKind,
            personName = personName,
            hasExplicitAmount = parsedAmount != null
        )

        val inferredKind = resolvedKind ?: if (
            !title.isNullOrBlank() || parsedAmount != null || matchedCategoryId != null
        ) {
            if (!title.isNullOrBlank() || matchedCategoryId != null) QuickChatRecordKind.EXPENSE else null
        } else {
            null
        }

        return QuickChatDraft(
            kind = inferredKind,
            title = title,
            amountCents = parsedAmount,
            categoryId = matchedCategoryId,
            walletId = parsedWalletId,
            date = parsedDate,
            note = "",
            debtDirection = if (inferredKind == QuickChatRecordKind.DEBT) {
                debtDirection ?: if (hasDebtSignal) DebtDirection.I_OWE else null
            } else {
                null
            },
            personName = personName
        )
    }

    fun mergeWithAiAndFallback(
        aiOutcome: QuickChatParseOutcome?,
        fallbackDraft: QuickChatDraft,
        pendingDraft: QuickChatDraft?,
        categories: List<ExpenseCategory> = ExpenseCategory.entries,
        originalUserMessage: String = ""
    ): QuickChatParseOutcome {
        val ai = aiOutcome?.draft
        val mergedKind = when {
            fallbackDraft.kind == QuickChatRecordKind.DEBT -> QuickChatRecordKind.DEBT
            ai?.kind != null -> ai.kind
            fallbackDraft.kind != null -> fallbackDraft.kind
            else -> pendingDraft?.kind
        }
        val mergedAmount = fallbackDraft.amountCents ?: ai?.amountCents ?: pendingDraft?.amountCents
        val mergedDate = fallbackDraft.date ?: ai?.date ?: pendingDraft?.date
        val mergedWallet = fallbackDraft.walletId ?: ai?.walletId ?: pendingDraft?.walletId
        val mergedPerson = if (mergedKind == QuickChatRecordKind.DEBT) {
            (fallbackDraft.personName ?: ai?.personName ?: pendingDraft?.personName)
                ?.let(::capitalizeWords)
        } else {
            null
        }
        val mergedDirection = if (mergedKind == QuickChatRecordKind.DEBT) {
            fallbackDraft.debtDirection ?: ai?.debtDirection ?: pendingDraft?.debtDirection
        } else {
            null
        }

        val safeAiTitle = ai?.title?.takeIf {
            it.isNotBlank() && (!isLikelyTranslatedText(it, originalUserMessage) || fallbackDraft.title.isNullOrBlank())
        }
        val mergedTitle = when {
            mergedKind == QuickChatRecordKind.DEBT -> {
                fallbackDraft.title ?: safeAiTitle ?: pendingDraft?.title
            }
            else -> safeAiTitle ?: fallbackDraft.title ?: pendingDraft?.title
        }?.let(::capitalizeFirstLetter)

        val safeAiNote = ai?.note?.takeIf {
            it.isNotBlank() && !isLikelyTranslatedText(it, originalUserMessage)
        }
        val mergedNote = listOfNotNull(
            pendingDraft?.note?.takeIf { it.isNotBlank() },
            (safeAiNote ?: fallbackDraft.note.takeIf { it.isNotBlank() })
        ).distinct().joinToString(" · ").let { if (it.isBlank()) "" else capitalizeFirstLetter(it) }

        val mergedCategory = if (mergedKind == QuickChatRecordKind.DEBT) {
            null
        } else {
            val inferredSpecific = resolveCategoryId(
                rawCategory = null,
                categoryHint = null,
                title = listOfNotNull(ai?.title, mergedTitle).joinToString(" ").ifBlank { null },
                note = listOfNotNull(ai?.note, mergedNote).joinToString(" ").ifBlank { null },
                categories = categories
            )?.takeUnless { it == ExpenseCategory.OTHER.id }

            listOf(
                ai?.categoryId?.takeUnless { it == ExpenseCategory.OTHER.id },
                fallbackDraft.categoryId?.takeUnless { it == ExpenseCategory.OTHER.id },
                inferredSpecific,
                pendingDraft?.categoryId?.takeUnless { it == ExpenseCategory.OTHER.id }
            ).firstOrNull { it != null }
                ?: ai?.categoryId
                ?: fallbackDraft.categoryId
                ?: pendingDraft?.categoryId
        }

        val finalDraft = QuickChatDraft(
            kind = mergedKind,
            title = mergedTitle,
            amountCents = mergedAmount,
            categoryId = mergedCategory,
            walletId = mergedWallet,
            date = mergedDate,
            note = mergedNote,
            debtDirection = mergedDirection,
            personName = mergedPerson
        )

        return QuickChatParseOutcome(
            draft = finalDraft,
            assistantReply = aiOutcome?.assistantReply?.let(::capitalizeFirstLetter),
            usedAiCore = aiOutcome != null
        )
    }

    fun buildMissingInfoPrompt(
        draft: QuickChatDraft,
        currency: CurrencyConfig
    ): String {
        val formattedAmount = draft.amountCents?.takeIf { it > 0L }?.let {
            MoneyFormatter.format(it, currency)
        }

        return when {
            !draft.hasAnyField ->
                "I couldn't catch a clear expense or debt yet. Try: \"Lunch \$15 via card\" or \"Owe Alex \$50\"."

            draft.kind == QuickChatRecordKind.DEBT -> {
                val hasAmount = formattedAmount != null
                val hasPerson = !draft.personName.isNullOrBlank() || !draft.title.isNullOrBlank()
                when {
                    !hasAmount && hasPerson -> {
                        val who = draft.personName ?: draft.title.orEmpty()
                        "Got the debt with $who. How much is it?"
                    }
                    hasAmount && !hasPerson ->
                        "Got the debt of $formattedAmount. Who is this debt with?"
                    else ->
                        "Please share both the person's name and the amount (e.g., \"Owe Alex \$50\")."
                }
            }

            draft.amountCents == null || draft.amountCents <= 0L ->
                "Got \"${draft.title ?: "this expense"}\". How much did it cost?"

            draft.title.isNullOrBlank() ->
                "Got $formattedAmount. What was this for (e.g., Coffee), or is it a debt with someone?"

            else ->
                "Please provide the amount and description so I can save it."
        }
    }

    // --- Amount Extraction ---

    internal fun extractAmountCents(text: String, currency: CurrencyConfig): Long? {
        val masked = maskDates(text)

        suffixAmountRegex.find(masked)?.let { match ->
            val numStr = match.groupValues[1]
            val unit = match.groupValues[2].lowercase(Locale.ROOT)
            val multiplier = when (unit) {
                "m" -> 1_000_000L
                "k" -> 1_000L
                else -> 1L
            }
            val decimal = parseFlexibleNumber(numStr)
            if (decimal != null && decimal > BigDecimal.ZERO) {
                return runCatching {
                    decimal.multiply(BigDecimal(multiplier)).multiply(BigDecimal(100)).toLong()
                }.getOrNull()?.takeIf { it > 0L }
            }
        }

        prefixCurrencyRegex.find(masked)?.let { match ->
            val numStr = match.groupValues[2]
            val decimal = parseFlexibleNumber(numStr)
            if (decimal != null && decimal > BigDecimal.ZERO) {
                return runCatching {
                    decimal.multiply(BigDecimal(100)).toLong()
                }.getOrNull()?.takeIf { it > 0L }
            }
        }

        standaloneNumberRegex.find(masked)?.let { match ->
            val rawNum = match.groupValues[1]
            val decimal = parseFlexibleNumber(rawNum) ?: return null
            if (!currency.showDecimals && decimal <= BigDecimal(20) && !rawNum.contains('.') && !rawNum.contains(',')) {
                return null
            }
            if (decimal > BigDecimal.ZERO) {
                return runCatching {
                    decimal.multiply(BigDecimal(100)).toLong()
                }.getOrNull()?.takeIf { it > 0L }
            }
        }
        return null
    }

    private fun maskDates(text: String): String {
        var result = dateFullRegex.replace(text) { " ".repeat(it.value.length) }
        result = dateShortRegex.replace(result) { " ".repeat(it.value.length) }
        return result
    }

    private fun parseFlexibleNumber(raw: String): BigDecimal? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null
        val dotThousands = Regex("^\\d{1,3}(\\.\\d{3})+$")
        val commaThousands = Regex("^\\d{1,3}(,\\d{3})+$")
        val normalized = when {
            dotThousands.matches(cleaned) -> cleaned.replace(".", "")
            commaThousands.matches(cleaned) -> cleaned.replace(",", "")
            cleaned.contains(',') && !cleaned.contains('.') -> cleaned.replace(',', '.')
            else -> cleaned
        }
        return runCatching { BigDecimal(normalized) }.getOrNull()
    }

    private fun parsePositiveMajorStringToCents(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty() || cleaned.equals("null", true)) return null
        val decimal = runCatching { BigDecimal(cleaned) }.getOrNull() ?: return null
        if (decimal <= BigDecimal.ZERO) return null
        return runCatching {
            decimal.multiply(BigDecimal(100)).toLong()
        }.getOrNull()?.takeIf { it > 0L }
    }

    // --- Date Extraction ---

    private fun extractDate(original: String, normalized: String, today: LocalDate): LocalDate? {
        when {
            normalized.contains("yesterday") -> return today.minusDays(1)
            normalized.contains("today") -> return today
            normalized.contains("tomorrow") -> return today.plusDays(1)
        }
        dateFullRegex.find(original)?.let { match ->
            val d = match.groupValues[1].toIntOrNull() ?: return@let
            val m = match.groupValues[2].toIntOrNull() ?: return@let
            val yRaw = match.groupValues[3].toIntOrNull() ?: return@let
            val y = if (yRaw < 100) 2000 + yRaw else yRaw
            runCatching { LocalDate.of(y, m, d) }.getOrNull()?.let { return it }
        }
        dateShortRegex.find(original)?.let { match ->
            val d = match.groupValues[1].toIntOrNull() ?: return@let
            val m = match.groupValues[2].toIntOrNull() ?: return@let
            runCatching { LocalDate.of(today.year, m, d) }.getOrNull()?.let { return it }
        }
        return null
    }

    // --- Wallet Extraction ---

    private fun matchWalletFromText(normalized: String): String? {
        if (listOf("e-wallet", "ewallet", "paypal", "apple pay", "google pay", "wallet")
                .any { normalized.contains(it) }
        ) {
            return PaymentWallet.E_WALLET.id
        }
        if (listOf("credit card", "credit", "visa", "mastercard").any { normalized.contains(it) }) {
            return PaymentWallet.CREDIT_CARD.id
        }
        if (listOf("bank card", "bank", "debit", "transfer", "atm", "card")
                .any { normalized.contains(it) }
        ) {
            return PaymentWallet.BANK_CARD.id
        }
        if (normalized.contains("cash")) {
            return PaymentWallet.CASH.id
        }
        return null
    }

    private fun matchWalletAlias(raw: String): String? {
        if (raw.isEmpty() || raw.equals("null", true)) return null
        PaymentWallet.entries.firstOrNull {
            it.id.equals(raw, true) || it.displayName.equals(raw, true)
        }?.let { return it.id }
        return matchWalletFromText(normalizeFolded(raw))
    }

    // --- Debt Extraction ---

    private data class DebtMatch(
        val direction: DebtDirection,
        val personName: String?
    )

    private fun extractDebtInfo(
        original: String,
        normalized: String,
        creditors: List<Creditor>
    ): DebtMatch? {
        for (regex in owedToMePersonRegexes) {
            regex.find(original)?.let { match ->
                val person = cleanPersonCandidate(match.groupValues[1])
                return DebtMatch(DebtDirection.OWED_TO_ME, person)
            }
        }
        for (regex in iOwePersonRegexes) {
            regex.find(original)?.let { match ->
                val person = cleanPersonCandidate(match.groupValues[1])
                return DebtMatch(DebtDirection.I_OWE, person)
            }
        }

        if (listOf("owes me", "owed to me", "lent ").any { normalized.contains(it) }) {
            return DebtMatch(DebtDirection.OWED_TO_ME, matchExistingCreditor(normalized, creditors))
        }

        if (Regex("\\b(owe|owed|debt|borrowed)\\b").containsMatchIn(normalized)) {
            return DebtMatch(DebtDirection.I_OWE, matchExistingCreditor(normalized, creditors))
        }

        return null
    }

    private fun cleanPersonCandidate(raw: String): String? {
        val stopWords = setOf("today", "yesterday", "tomorrow", "for", "from", "to", "money")
        val tokens = raw.trim().split(Regex("\\s+"))
            .takeWhile { token -> token.lowercase(Locale.ROOT) !in stopWords }
            .filter { token -> token.any { it.isLetter() } }
        if (tokens.isEmpty()) return null
        val joined = tokens.joinToString(" ").trim()
        if (joined.length < 2) return null
        return capitalizeWords(joined)
    }

    private fun extractSimpleNameCandidate(raw: String): String? {
        val cleaned = raw.trim().replace(Regex("[^\\p{L}\\s]"), " ").trim()
        val words = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty() || words.size > 3) return null
        if (words.any { normalizeFolded(it) in fillerStopWords }) return null
        return cleanPersonCandidate(words.joinToString(" "))
    }

    private fun matchExistingCreditor(normalized: String, creditors: List<Creditor>): String? {
        return creditors
            .sortedByDescending { it.name.length }
            .firstOrNull { creditor ->
                val foldedName = normalizeFolded(creditor.name)
                foldedName.isNotBlank() &&
                    Regex("\\b${Regex.escape(foldedName)}\\b").containsMatchIn(normalized)
            }?.name
    }

    // --- Category & Title Extraction ---

    internal fun resolveCategoryId(
        rawCategory: String?,
        categoryHint: String?,
        title: String?,
        note: String?,
        categories: List<ExpenseCategory>
    ): String? {
        val cleanedRaw = cleanCategoryToken(rawCategory)
        val sawOther = cleanedRaw.equals(ExpenseCategory.OTHER.id, ignoreCase = true) ||
            cleanedRaw.equals(ExpenseCategory.OTHER.displayName, ignoreCase = true)

        if (cleanedRaw.isNotEmpty() && !sawOther) {
            // Exact ID or displayName match (custom categories checked first)
            categories.filter { !it.isBuiltIn }.firstOrNull {
                it.id.equals(cleanedRaw, ignoreCase = true) ||
                    it.displayName.equals(cleanedRaw, ignoreCase = true)
            }?.let { return it.id }

            categories.filter { it.id != ExpenseCategory.OTHER.id }.firstOrNull {
                it.id.equals(cleanedRaw, ignoreCase = true) ||
                    it.displayName.equals(cleanedRaw, ignoreCase = true)
            }?.let { return it.id }
        }

        // Check combined semantic signals: raw category label, AI categoryHint, title, and note
        val combinedSignals = listOfNotNull(
            cleanedRaw.takeIf { it.isNotEmpty() && !sawOther },
            categoryHint?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) },
            title?.trim()?.takeIf { it.isNotEmpty() },
            note?.trim()?.takeIf { it.isNotEmpty() }
        ).joinToString(" ")

        if (combinedSignals.isNotBlank()) {
            matchCategoryId(normalizeFolded(combinedSignals), categories)?.let { return it }
        }

        return if (sawOther && categories.any { it.id == ExpenseCategory.OTHER.id }) {
            ExpenseCategory.OTHER.id
        } else {
            null
        }
    }

    private fun cleanCategoryToken(rawCategory: String?): String {
        val raw = rawCategory?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) } ?: return ""
        val withoutParens = raw.substringBefore('(').trim()
        return withoutParens.trim('"', '\'', '.', ',', ' ')
    }

    private fun matchCategoryId(normalized: String, categories: List<ExpenseCategory>): String? {
        val padded = " $normalized "
        val customCategories = categories.filter { !it.isBuiltIn }

        // 1. Custom categories by displayName
        for (custom in customCategories) {
            val customFolded = normalizeFolded(custom.displayName)
            if (customFolded.length >= 3 && (
                    normalized.contains(customFolded) ||
                        customFolded.split(" ").any { word ->
                            word.length >= 3 && Regex("\\b${Regex.escape(word)}\\b").containsMatchIn(padded)
                        }
                    )
            ) {
                return custom.id
            }
        }

        // 2. Custom categories by iconKey + semantic icon synonyms
        for (custom in customCategories) {
            val keyFolded = normalizeFolded(custom.iconKey)
            val synonyms = iconKeySynonyms[keyFolded].orEmpty() + keyFolded
            if (synonyms.any { syn -> syn.length >= 3 && hasKeywordMatch(padded, syn) }) {
                return custom.id
            }
        }

        // 3. Built-in categories by displayName tokens or keyword map
        for ((catId, keywords) in categoryKeywords) {
            val targetCat = categories.firstOrNull { it.id == catId } ?: continue
            val displayTokens = normalizeFolded(targetCat.displayName)
                .split(Regex("[\\s&/]+"))
                .filter { it.length >= 3 }
            if ((keywords + displayTokens + catId).any { kw -> hasKeywordMatch(padded, kw) }) {
                return catId
            }
        }
        return null
    }

    private fun hasKeywordMatch(paddedNormalized: String, keyword: String): Boolean {
        val cleanKw = keyword.trim()
        if (cleanKw.isEmpty()) return false
        return if (cleanKw.contains(' ')) {
            paddedNormalized.contains(" $cleanKw ")
        } else {
            Regex("\\b${Regex.escape(cleanKw)}\\b").containsMatchIn(paddedNormalized)
        }
    }

    private fun extractCleanTitle(
        original: String,
        kind: QuickChatRecordKind?,
        personName: String?,
        hasExplicitAmount: Boolean
    ): String? {
        if (kind == QuickChatRecordKind.DEBT) {
            return null
        }

        var working = original.trim()
        working = dateFullRegex.replace(working, " ")
        working = dateShortRegex.replace(working, " ")
        working = working.replace(Regex("(?i)\\b(today|yesterday|tomorrow|on)\\b"), " ")
        working = working.replace(
            Regex("(?i)(?:via|with|by)\\s+(?:e-wallet|ewallet|paypal|apple\\s*pay|google\\s*pay|credit\\s*card|bank\\s*card|bank\\s*transfer|debit\\s*card|wallet|card|cash|bank|transfer)\\b"),
            " "
        )
        working = working.replace(
            Regex("(?i)\\b(?:e-wallet|ewallet|paypal|apple\\s*pay|google\\s*pay|credit\\s*card|bank\\s*card|bank\\s*transfer|debit\\s*card|cash)\\b"),
            " "
        )
        if (hasExplicitAmount) {
            working = suffixAmountRegex.replace(working, " ")
            working = prefixCurrencyRegex.replace(working, " ")
            working = standaloneNumberRegex.replace(working, " ")
        }
        val stripped = working
            .replace(Regex("\\s+"), " ")
            .trim(' ', ',', '.', '-', ':', ';')
        val withoutVerbPrefix = stripped.replace(
            Regex("(?i)^(?:add|log|spent|paid|bought)\\s+"),
            ""
        ).trim()

        val candidate = withoutVerbPrefix.ifBlank { stripped }
        if (candidate.isBlank() || candidate.length < 2) return null
        if (candidate.all { !it.isLetter() }) return null
        val foldedCandidate = normalizeFolded(candidate)
        if (foldedCandidate.split(" ").all { it in fillerStopWords }) return null
        if (personName != null && candidate.equals(personName, ignoreCase = true)) return null

        return capitalizeFirstLetter(candidate)
    }

    private fun isLikelyTranslatedText(candidate: String, originalMessage: String): Boolean {
        val cleanOrig = originalMessage.trim()
        val cleanCand = candidate.trim()
        if (cleanOrig.isEmpty() || cleanCand.isEmpty()) return false
        val origHasNonAscii = cleanOrig.any { it.code > 127 && it.isLetter() }
        val candAllAscii = cleanCand.all { it.code <= 127 }
        if (!origHasNonAscii || !candAllAscii) return false

        val origTokens = normalizeFolded(cleanOrig).split(Regex("\\s+")).filter { it.length >= 2 }.toSet()
        val candTokens = normalizeFolded(cleanCand).split(Regex("\\s+")).filter { it.length >= 2 }.toSet()
        return origTokens.intersect(candTokens).isEmpty()
    }

    internal fun capitalizeFirstLetter(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ""
        return trimmed.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
        }
    }

    internal fun capitalizeWords(text: String): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ""
        return trimmed.split(Regex("\\s+")).joinToString(" ") { word ->
            capitalizeFirstLetter(word)
        }
    }

    internal fun normalizeFolded(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        val noMarks = Regex("\\p{InCombiningDiacriticalMarks}+").replace(decomposed, "")
        return noMarks
            .lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    // --- Pure-Kotlin Flat JSON Extractor (JVM unit-test safe, no Android org.json stub dependency) ---

    internal fun extractFlatJsonFields(rawText: String): Map<String, String?>? {
        val start = rawText.indexOf('{')
        val end = rawText.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val json = rawText.substring(start + 1, end)

        val result = linkedMapOf<String, String?>()
        var idx = 0
        val len = json.length

        fun skipWhitespaceAndCommas() {
            while (idx < len && (json[idx].isWhitespace() || json[idx] == ',')) {
                idx++
            }
        }

        fun readQuotedString(): String? {
            if (idx >= len || json[idx] != '"') return null
            idx++
            val sb = StringBuilder()
            while (idx < len) {
                val c = json[idx++]
                if (c == '\\' && idx < len) {
                    when (val esc = json[idx++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        else -> sb.append(esc)
                    }
                } else if (c == '"') {
                    return sb.toString()
                } else {
                    sb.append(c)
                }
            }
            return null
        }

        while (idx < len) {
            skipWhitespaceAndCommas()
            if (idx >= len) break
            if (json[idx] != '"') break
            val key = readQuotedString() ?: break
            while (idx < len && json[idx].isWhitespace()) idx++
            if (idx >= len || json[idx] != ':') break
            idx++
            while (idx < len && json[idx].isWhitespace()) idx++
            if (idx >= len) break

            val value: String? = if (json[idx] == '"') {
                readQuotedString()
            } else {
                val valStart = idx
                while (idx < len && json[idx] != ',' && json[idx] != '\n' && json[idx] != '\r') {
                    idx++
                }
                val token = json.substring(valStart, idx).trim()
                if (token.equals("null", ignoreCase = true)) null else token
            }
            result[key] = value
        }
        return result
    }
}
