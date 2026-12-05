package com.xiaomi.moneymanager.domain

import com.xiaomi.moneymanager.data.CategoryPalette
import com.xiaomi.moneymanager.data.CurrencyConfig
import com.xiaomi.moneymanager.data.ExpenseCategory
import com.xiaomi.moneymanager.data.PaymentWallet
import com.xiaomi.moneymanager.data.UserPreferences
import java.time.LocalDate
import java.time.format.DateTimeParseException

data class BackupPreferences(
    val currencyCode: String = CurrencyConfig.USD.code,
    val monthlyBudgetCents: Long = UserPreferences.DEFAULT_BUDGET_CENTS,
    val categoryCapacityWeights: String = ""
)

data class MoneyBackupPayload(
    val schemaVersion: Int = JsonBackupCodec.CURRENT_SCHEMA_VERSION,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val preferences: BackupPreferences = BackupPreferences(),
    val customCategories: List<ExpenseCategory> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val categoryBudgets: List<CategoryBudget> = emptyList(),
    val recurringRules: List<RecurringRule> = emptyList(),
    val templates: List<ExpenseTemplate> = emptyList(),
    val debts: List<Debt> = emptyList(),
    val creditors: List<Creditor> = emptyList()
)

/**
 * Zero-dependency pure Kotlin JSON backup serializer & recursive-descent parser.
 */
object JsonBackupCodec {

    const val CURRENT_SCHEMA_VERSION = 7
    const val MAX_BACKUP_BYTES = 5 * 1024 * 1024 // 5 MiB
    private const val MAX_NESTING_DEPTH = 64

    fun encode(payload: MoneyBackupPayload): String {
        val sb = StringBuilder(4096)
        sb.append("{\n")
        sb.append("  \"schemaVersion\": ").append(CURRENT_SCHEMA_VERSION).append(",\n")
        sb.append("  \"exportedAtMillis\": ").append(payload.exportedAtMillis).append(",\n")

        sb.append("  \"preferences\": {\n")
        sb.append("    \"currencyCode\": ").append(quote(payload.preferences.currencyCode)).append(",\n")
        sb.append("    \"monthlyBudgetCents\": ").append(payload.preferences.monthlyBudgetCents).append(",\n")
        sb.append("    \"categoryCapacityWeights\": ").append(quote(payload.preferences.categoryCapacityWeights)).append("\n")
        sb.append("  },\n")

        sb.append("  \"customCategories\": [\n")
        payload.customCategories.forEachIndexed { idx, c ->
            sb.append("    {\n")
            sb.append("      \"id\": ").append(quote(c.id)).append(",\n")
            sb.append("      \"displayName\": ").append(quote(c.displayName)).append(",\n")
            sb.append("      \"colorHex\": ").append(c.colorHex).append(",\n")
            sb.append("      \"iconKey\": ").append(quote(c.iconKey)).append("\n")
            sb.append("    }")
            if (idx < payload.customCategories.lastIndex) sb.append(',')
            sb.append('\n')
        }
        sb.append("  ],\n")

        sb.append("  \"expenses\": [\n")
        payload.expenses.forEachIndexed { idx, e ->
            sb.append("    {\n")
            sb.append("      \"id\": ").append(e.id).append(",\n")
            sb.append("      \"title\": ").append(quote(e.title)).append(",\n")
            sb.append("      \"amountCents\": ").append(e.amountCents).append(",\n")
            sb.append("      \"categoryId\": ").append(quote(e.category.id)).append(",\n")
            sb.append("      \"walletId\": ").append(quote(e.wallet.id)).append(",\n")
            sb.append("      \"date\": ").append(quote(e.date.toString())).append(",\n")
            sb.append("      \"note\": ").append(quote(e.note)).append(",\n")
            sb.append("      \"createdAtMillis\": ").append(e.createdAtMillis).append(",\n")
            sb.append("      \"recurringRuleId\": ").append(e.recurringRuleId?.toString() ?: "null").append("\n")
            sb.append("    }")
            if (idx < payload.expenses.lastIndex) sb.append(',')
            sb.append('\n')
        }
        sb.append("  ],\n")

        sb.append("  \"categoryBudgets\": [\n")
        payload.categoryBudgets.forEachIndexed { idx, b ->
            sb.append("    {\n")
            sb.append("      \"categoryId\": ").append(quote(b.category.id)).append(",\n")
            sb.append("      \"monthlyLimitCents\": ").append(b.monthlyLimitCents).append(",\n")
            sb.append("      \"updatedAtMillis\": ").append(b.updatedAtMillis).append("\n")
            sb.append("    }")
            if (idx < payload.categoryBudgets.lastIndex) sb.append(',')
            sb.append('\n')
        }
        sb.append("  ],\n")

        sb.append("  \"recurringRules\": [\n")
        payload.recurringRules.forEachIndexed { idx, r ->
            sb.append("    {\n")
            sb.append("      \"id\": ").append(r.id).append(",\n")
            sb.append("      \"title\": ").append(quote(r.title)).append(",\n")
            sb.append("      \"amountCents\": ").append(r.amountCents).append(",\n")
            sb.append("      \"categoryId\": ").append(quote(r.category.id)).append(",\n")
            sb.append("      \"walletId\": ").append(quote(r.wallet.id)).append(",\n")
            sb.append("      \"note\": ").append(quote(r.note)).append(",\n")
            sb.append("      \"frequency\": ").append(quote(r.frequency.id)).append(",\n")
            sb.append("      \"dayOfMonth\": ").append(r.dayOfMonth).append(",\n")
            sb.append("      \"dayOfWeek\": ").append(r.dayOfWeek).append(",\n")
            sb.append("      \"nextDueDate\": ").append(quote(r.nextDueDate.toString())).append(",\n")
            sb.append("      \"isActive\": ").append(r.isActive).append(",\n")
            sb.append("      \"autoPost\": ").append(r.autoPost).append(",\n")
            sb.append("      \"lastPostedDate\": ").append(r.lastPostedDate?.let { quote(it.toString()) } ?: "null").append(",\n")
            sb.append("      \"createdAtMillis\": ").append(r.createdAtMillis).append("\n")
            sb.append("    }")
            if (idx < payload.recurringRules.lastIndex) sb.append(',')
            sb.append('\n')
        }
        sb.append("  ],\n")

        sb.append("  \"templates\": [\n")
        payload.templates.forEachIndexed { idx, t ->
            sb.append("    {\n")
            sb.append("      \"id\": ").append(t.id).append(",\n")
            sb.append("      \"title\": ").append(quote(t.title)).append(",\n")
            sb.append("      \"amountCents\": ").append(t.amountCents).append(",\n")
            sb.append("      \"categoryId\": ").append(quote(t.category.id)).append(",\n")
            sb.append("      \"walletId\": ").append(quote(t.wallet.id)).append(",\n")
            sb.append("      \"note\": ").append(quote(t.note)).append(",\n")
            sb.append("      \"usageCount\": ").append(t.usageCount).append(",\n")
            sb.append("      \"createdAtMillis\": ").append(t.createdAtMillis).append("\n")
            sb.append("    }")
            if (idx < payload.templates.lastIndex) sb.append(',')
            sb.append('\n')
        }
        sb.append("  ],\n")

        sb.append("  \"debts\": [\n")
        payload.debts.forEachIndexed { idx, d ->
            sb.append("    {\n")
            sb.append("      \"id\": ").append(d.id).append(",\n")
            sb.append("      \"title\": ").append(quote(d.title)).append(",\n")
            sb.append("      \"amountCents\": ").append(d.amountCents).append(",\n")
            sb.append("      \"date\": ").append(quote(d.date.toString())).append(",\n")
            sb.append("      \"note\": ").append(quote(d.note)).append(",\n")
            sb.append("      \"createdAtMillis\": ").append(d.createdAtMillis).append(",\n")
            sb.append("      \"creditorId\": ").append(d.creditorId?.toString() ?: "null").append(",\n")
            sb.append("      \"creditorName\": ").append(quote(d.creditorName)).append(",\n")
            sb.append("      \"isPaid\": ").append(d.isPaid).append(",\n")
            sb.append("      \"paidAtMillis\": ").append(d.paidAtMillis?.toString() ?: "null").append(",\n")
            sb.append("      \"direction\": ").append(quote(d.direction.id)).append("\n")
            sb.append("    }")
            if (idx < payload.debts.lastIndex) sb.append(',')
            sb.append('\n')
        }
        sb.append("  ],\n")

        sb.append("  \"creditors\": [\n")
        payload.creditors.forEachIndexed { idx, c ->
            sb.append("    {\n")
            sb.append("      \"id\": ").append(c.id).append(",\n")
            sb.append("      \"name\": ").append(quote(c.name)).append(",\n")
            sb.append("      \"phone\": ").append(quote(c.phone)).append(",\n")
            sb.append("      \"note\": ").append(quote(c.note)).append(",\n")
            sb.append("      \"colorHex\": ").append(c.colorHex).append(",\n")
            sb.append("      \"createdAtMillis\": ").append(c.createdAtMillis).append("\n")
            sb.append("    }")
            if (idx < payload.creditors.lastIndex) sb.append(',')
            sb.append('\n')
        }
        sb.append("  ]\n")
        sb.append("}")
        return sb.toString()
    }

    fun decode(rawJson: String): Result<MoneyBackupPayload> {
        return try {
            if (rawJson.length > MAX_BACKUP_BYTES) {
                return Result.failure(IllegalArgumentException("Backup exceeds 5 MiB limit"))
            }
            val byteSize = rawJson.toByteArray(Charsets.UTF_8).size
            if (byteSize > MAX_BACKUP_BYTES) {
                return Result.failure(IllegalArgumentException("Backup exceeds 5 MiB limit ($byteSize bytes)"))
            }

            val parser = JsonParser(rawJson)
            val rootAny = parser.parseRoot()
            val root = rootAny as? Map<*, *>
                ?: return Result.failure(IllegalArgumentException("Backup root must be a JSON object"))

            val schemaVersionLong = requireLong(root, "schemaVersion")
            if (schemaVersionLong !in 1L..CURRENT_SCHEMA_VERSION.toLong()) {
                return Result.failure(IllegalArgumentException("Unsupported schemaVersion: $schemaVersionLong"))
            }
            val schemaVersion = schemaVersionLong.toInt()

            val exportedAtMillis = optionalLong(root, "exportedAtMillis") ?: System.currentTimeMillis()
            val prefsObj = root["preferences"] as? Map<*, *>
            val preferences = if (prefsObj != null) {
                val code = (prefsObj["currencyCode"] as? String)?.let { CurrencyConfig.fromCode(it).code }
                    ?: CurrencyConfig.USD.code
                val budget = optionalLong(prefsObj, "monthlyBudgetCents")
                    ?: UserPreferences.DEFAULT_BUDGET_CENTS
                if (budget <= 0L) {
                    return Result.failure(IllegalArgumentException("monthlyBudgetCents must be positive"))
                }
                BackupPreferences(
                    currencyCode = code,
                    monthlyBudgetCents = budget,
                    categoryCapacityWeights = (prefsObj["categoryCapacityWeights"] as? String).orEmpty()
                )
            } else {
                BackupPreferences()
            }

            val customCategories = parseList(root["customCategories"]).mapNotNull { item ->
                val obj = item as? Map<*, *>
                    ?: throw IllegalArgumentException("CustomCategory entry must be an object")
                val id = (obj["id"] as? String)?.trim().orEmpty()
                val displayName = (obj["displayName"] as? String)?.trim().orEmpty()
                if (id.isEmpty() || displayName.isEmpty() || ExpenseCategory.isBuiltInId(id)) {
                    return@mapNotNull null
                }
                val colorHex = optionalLong(obj, "colorHex") ?: CategoryPalette.colorSwatches.first()
                val iconKey = (obj["iconKey"] as? String)?.takeIf { it.isNotBlank() } ?: "other"
                ExpenseCategory(
                    id = id,
                    displayName = displayName,
                    colorHex = colorHex,
                    iconKey = iconKey,
                    isBuiltIn = false
                )
            }

            val expenses = parseList(root["expenses"]).map { item ->
                val obj = item as? Map<*, *>
                    ?: throw IllegalArgumentException("Expense entry must be an object")
                val id = optionalLong(obj, "id") ?: 0L
                require(id >= 0L) { "Expense id cannot be negative" }
                val amount = requireLong(obj, "amountCents")
                require(amount > 0L) { "Expense amountCents must be positive" }
                val recurringRuleId = optionalLong(obj, "recurringRuleId")
                if (recurringRuleId != null) {
                    require(recurringRuleId >= 0L) { "Expense recurringRuleId cannot be negative" }
                }
                val catId = (obj["categoryId"] as? String).orEmpty()
                val walletId = (obj["walletId"] as? String).orEmpty()
                val dateStr = obj["date"] as? String
                    ?: throw IllegalArgumentException("Expense missing date")
                val date = parseIsoDate(dateStr, "expense.date")
                val resolvedCategory = ExpenseCategory.fromId(catId, customCategories)
                val title = (obj["title"] as? String)?.takeIf { it.isNotBlank() }
                    ?: resolvedCategory.displayName
                Expense(
                    id = id,
                    title = title,
                    amountCents = amount,
                    category = resolvedCategory,
                    date = date,
                    note = (obj["note"] as? String).orEmpty(),
                    createdAtMillis = optionalLong(obj, "createdAtMillis") ?: System.currentTimeMillis(),
                    wallet = PaymentWallet.fromId(walletId),
                    recurringRuleId = recurringRuleId
                )
            }

            val categoryBudgets = parseList(root["categoryBudgets"]).map { item ->
                val obj = item as? Map<*, *>
                    ?: throw IllegalArgumentException("CategoryBudget entry must be an object")
                val limit = requireLong(obj, "monthlyLimitCents")
                require(limit > 0L) { "CategoryBudget monthlyLimitCents must be positive" }
                val catId = (obj["categoryId"] as? String).orEmpty()
                CategoryBudget(
                    category = ExpenseCategory.fromId(catId, customCategories),
                    monthlyLimitCents = limit,
                    updatedAtMillis = optionalLong(obj, "updatedAtMillis") ?: System.currentTimeMillis()
                )
            }

            val recurringRules = parseList(root["recurringRules"]).map { item ->
                val obj = item as? Map<*, *>
                    ?: throw IllegalArgumentException("RecurringRule entry must be an object")
                val id = optionalLong(obj, "id") ?: 0L
                require(id >= 0L) { "RecurringRule id cannot be negative" }
                val amount = requireLong(obj, "amountCents")
                require(amount > 0L) { "RecurringRule amountCents must be positive" }
                val catId = (obj["categoryId"] as? String).orEmpty()
                val walletId = (obj["walletId"] as? String).orEmpty()
                val freqId = (obj["frequency"] as? String).orEmpty()
                val nextDueStr = obj["nextDueDate"] as? String
                    ?: throw IllegalArgumentException("RecurringRule missing nextDueDate")
                val nextDue = parseIsoDate(nextDueStr, "recurringRule.nextDueDate")
                val lastPosted = (obj["lastPostedDate"] as? String)?.let { parseIsoDate(it, "recurringRule.lastPostedDate") }
                val resolvedCategory = ExpenseCategory.fromId(catId, customCategories)
                val title = (obj["title"] as? String)?.takeIf { it.isNotBlank() }
                    ?: resolvedCategory.displayName
                val isActive = optionalBoolean(obj, "isActive", true)
                val autoPost = optionalBoolean(obj, "autoPost", true)
                RecurringRule(
                    id = id,
                    title = title,
                    amountCents = amount,
                    category = resolvedCategory,
                    wallet = PaymentWallet.fromId(walletId),
                    note = (obj["note"] as? String).orEmpty(),
                    frequency = RecurringFrequency.fromId(freqId),
                    dayOfMonth = (optionalLong(obj, "dayOfMonth")?.toInt() ?: nextDue.dayOfMonth).coerceIn(1, 31),
                    dayOfWeek = (optionalLong(obj, "dayOfWeek")?.toInt() ?: nextDue.dayOfWeek.value).coerceIn(1, 7),
                    nextDueDate = nextDue,
                    isActive = isActive,
                    autoPost = autoPost,
                    lastPostedDate = lastPosted,
                    createdAtMillis = optionalLong(obj, "createdAtMillis") ?: System.currentTimeMillis()
                )
            }

            val templates = parseList(root["templates"]).map { item ->
                val obj = item as? Map<*, *>
                    ?: throw IllegalArgumentException("Template entry must be an object")
                val id = optionalLong(obj, "id") ?: 0L
                require(id >= 0L) { "Template id cannot be negative" }
                val amount = requireLong(obj, "amountCents")
                require(amount > 0L) { "Template amountCents must be positive" }
                val catId = (obj["categoryId"] as? String).orEmpty()
                val walletId = (obj["walletId"] as? String).orEmpty()
                val resolvedCategory = ExpenseCategory.fromId(catId, customCategories)
                val title = (obj["title"] as? String)?.takeIf { it.isNotBlank() }
                    ?: resolvedCategory.displayName
                ExpenseTemplate(
                    id = id,
                    title = title,
                    amountCents = amount,
                    category = resolvedCategory,
                    wallet = PaymentWallet.fromId(walletId),
                    note = (obj["note"] as? String).orEmpty(),
                    usageCount = (optionalLong(obj, "usageCount")?.toInt() ?: 0).coerceAtLeast(0),
                    createdAtMillis = optionalLong(obj, "createdAtMillis") ?: System.currentTimeMillis()
                )
            }

            val debts = parseList(root["debts"]).map { item ->
                val obj = item as? Map<*, *>
                    ?: throw IllegalArgumentException("Debt entry must be an object")
                val id = optionalLong(obj, "id") ?: 0L
                require(id >= 0L) { "Debt id cannot be negative" }
                val amount = requireLong(obj, "amountCents")
                require(amount > 0L) { "Debt amountCents must be positive" }
                val dateStr = obj["date"] as? String
                    ?: throw IllegalArgumentException("Debt missing date")
                val date = parseIsoDate(dateStr, "debt.date")
                val title = (obj["title"] as? String)?.takeIf { it.isNotBlank() } ?: "Debt"
                val creditorId = optionalLong(obj, "creditorId")
                if (creditorId != null) {
                    require(creditorId >= 0L) { "Debt creditorId cannot be negative" }
                }
                val isPaid = optionalBoolean(obj, "isPaid", false)
                val paidAtMillis = optionalLong(obj, "paidAtMillis")
                val direction = DebtDirection.fromId((obj["direction"] as? String).orEmpty())
                Debt(
                    id = id,
                    title = title,
                    amountCents = amount,
                    date = date,
                    note = (obj["note"] as? String).orEmpty(),
                    createdAtMillis = optionalLong(obj, "createdAtMillis") ?: System.currentTimeMillis(),
                    creditorId = creditorId,
                    creditorName = (obj["creditorName"] as? String).orEmpty(),
                    isPaid = isPaid,
                    paidAtMillis = if (isPaid) (paidAtMillis ?: optionalLong(obj, "createdAtMillis") ?: System.currentTimeMillis()) else null,
                    direction = direction
                )
            }

            val creditors = parseList(root["creditors"]).mapNotNull { item ->
                val obj = item as? Map<*, *>
                    ?: throw IllegalArgumentException("Creditor entry must be an object")
                val id = optionalLong(obj, "id") ?: 0L
                require(id >= 0L) { "Creditor id cannot be negative" }
                val name = (obj["name"] as? String)?.trim().orEmpty()
                if (name.isEmpty()) return@mapNotNull null
                Creditor(
                    id = id,
                    name = name,
                    phone = (obj["phone"] as? String).orEmpty(),
                    note = (obj["note"] as? String).orEmpty(),
                    colorHex = optionalLong(obj, "colorHex") ?: 0xFFEF4444L,
                    createdAtMillis = optionalLong(obj, "createdAtMillis") ?: System.currentTimeMillis()
                )
            }

            Result.success(
                MoneyBackupPayload(
                    schemaVersion = schemaVersion,
                    exportedAtMillis = exportedAtMillis,
                    preferences = preferences,
                    customCategories = customCategories,
                    expenses = expenses,
                    categoryBudgets = categoryBudgets,
                    recurringRules = recurringRules,
                    templates = templates,
                    debts = debts,
                    creditors = creditors
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseIsoDate(raw: String, field: String): LocalDate {
        return try {
            LocalDate.parse(raw)
        } catch (e: DateTimeParseException) {
            throw IllegalArgumentException("Invalid ISO date for $field: $raw", e)
        }
    }

    private fun parseList(value: Any?): List<Any?> {
        if (value == null) return emptyList()
        return value as? List<*> ?: throw IllegalArgumentException("Expected JSON array")
    }

    private fun optionalBoolean(obj: Map<*, *>, key: String, default: Boolean): Boolean {
        if (!obj.containsKey(key) || obj[key] == null) return default
        return obj[key] as? Boolean
            ?: throw IllegalArgumentException("Field $key must be boolean")
    }

    private fun requireLong(obj: Map<*, *>, key: String): Long {
        return optionalLong(obj, key)
            ?: throw IllegalArgumentException("Missing or invalid integer field: $key")
    }

    private fun optionalLong(obj: Map<*, *>, key: String): Long? {
        val raw = obj[key] ?: return null
        return when (raw) {
            is Long -> raw
            is Int -> raw.toLong()
            is Double -> {
                if (!raw.isFinite() || raw >= Long.MAX_VALUE.toDouble() || raw < Long.MIN_VALUE.toDouble()) {
                    throw IllegalArgumentException("Field $key overflows 64-bit integer")
                }
                if (raw % 1.0 != 0.0) {
                    throw IllegalArgumentException("Field $key must be integer")
                }
                raw.toLong()
            }
            else -> throw IllegalArgumentException("Field $key must be integer")
        }
    }

    private fun quote(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u")
                        sb.append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    /**
     * Strict recursive-descent JSON parser with bounded depth and zero external dependencies.
     */
    private class JsonParser(private val src: String) {
        private var pos = 0

        fun parseRoot(): Any? {
            skipWhitespace()
            val value = parseValue(depth = 0)
            skipWhitespace()
            if (pos != src.length) {
                throw IllegalArgumentException("Unexpected trailing character at index $pos")
            }
            return value
        }

        private fun parseValue(depth: Int): Any? {
            if (depth > MAX_NESTING_DEPTH) {
                throw IllegalArgumentException("JSON nesting exceeds maximum depth ($MAX_NESTING_DEPTH)")
            }
            skipWhitespace()
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (src[pos]) {
                '{' -> parseObject(depth)
                '[' -> parseArray(depth)
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected character '${src[pos]}' at index $pos")
            }
        }

        private fun parseObject(depth: Int): Map<String, Any?> {
            if (depth > MAX_NESTING_DEPTH) {
                throw IllegalArgumentException("JSON nesting exceeds maximum depth ($MAX_NESTING_DEPTH)")
            }
            expect('{')
            skipWhitespace()
            val map = linkedMapOf<String, Any?>()
            if (peek('}')) {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                if (!peek('"')) throw IllegalArgumentException("Expected string key at index $pos")
                val key = parseString()
                skipWhitespace()
                expect(':')
                val value = parseValue(depth + 1)
                map[key] = value
                skipWhitespace()
                when {
                    peek(',') -> pos++
                    peek('}') -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at index $pos")
                }
            }
        }

        private fun parseArray(depth: Int): List<Any?> {
            if (depth > MAX_NESTING_DEPTH) {
                throw IllegalArgumentException("JSON nesting exceeds maximum depth ($MAX_NESTING_DEPTH)")
            }
            expect('[')
            skipWhitespace()
            val list = mutableListOf<Any?>()
            if (peek(']')) {
                pos++
                return list
            }
            while (true) {
                list += parseValue(depth + 1)
                skipWhitespace()
                when {
                    peek(',') -> pos++
                    peek(']') -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at index $pos")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw IllegalArgumentException("Unterminated escape sequence")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > src.length) {
                                    throw IllegalArgumentException("Invalid \\u escape at index $pos")
                                }
                                for (i in 0 until 4) {
                                    val h = src[pos + i]
                                    if (h !in '0'..'9' && h !in 'a'..'f' && h !in 'A'..'F') {
                                        throw IllegalArgumentException("Invalid hex digit in \\u escape at index ${pos + i}")
                                    }
                                }
                                val hex = src.substring(pos, pos + 4)
                                val code = hex.toInt(16)
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Invalid escape '\\$esc' at index ${pos - 1}")
                        }
                    }
                    else -> {
                        if (ch.code < 0x20) {
                            throw IllegalArgumentException("Unescaped control character in string at index ${pos - 1}")
                        }
                        sb.append(ch)
                    }
                }
            }
            throw IllegalArgumentException("Unterminated string literal")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (src[pos] == '-') pos++
            if (pos >= src.length || src[pos] !in '0'..'9') {
                throw IllegalArgumentException("Invalid number at index $start")
            }
            if (src[pos] == '0') {
                pos++
            } else {
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            var isDecimal = false
            if (pos < src.length && src[pos] == '.') {
                isDecimal = true
                pos++
                if (pos >= src.length || src[pos] !in '0'..'9') {
                    throw IllegalArgumentException("Invalid fraction in number at index $start")
                }
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isDecimal = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                if (pos >= src.length || src[pos] !in '0'..'9') {
                    throw IllegalArgumentException("Invalid exponent in number at index $start")
                }
                while (pos < src.length && src[pos] in '0'..'9') pos++
            }
            val token = src.substring(start, pos)
            return if (!isDecimal) {
                token.toLongOrNull() ?: throw IllegalArgumentException("Integer overflow: $token")
            } else {
                token.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid double: $token")
            }
        }

        private fun <T> parseLiteral(expected: String, value: T): T {
            if (!src.startsWith(expected, pos)) {
                throw IllegalArgumentException("Expected '$expected' at index $pos")
            }
            pos += expected.length
            return value
        }

        private fun skipWhitespace() {
            while (pos < src.length && (src[pos] == ' ' || src[pos] == '\n' || src[pos] == '\r' || src[pos] == '\t')) {
                pos++
            }
        }

        private fun peek(expected: Char): Boolean = pos < src.length && src[pos] == expected

        private fun expect(expected: Char) {
            if (pos >= src.length || src[pos] != expected) {
                throw IllegalArgumentException("Expected '$expected' at index $pos")
            }
            pos++
        }
    }
}
