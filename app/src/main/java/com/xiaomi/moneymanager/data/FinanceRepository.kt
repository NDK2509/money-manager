package com.xiaomi.moneymanager.data

import androidx.room.withTransaction
import com.xiaomi.moneymanager.data.ExpenseRepository.Companion.toCustomEntity
import com.xiaomi.moneymanager.data.ExpenseRepository.Companion.toDomain
import com.xiaomi.moneymanager.data.ExpenseRepository.Companion.toEntity
import com.xiaomi.moneymanager.domain.BackupPreferences
import com.xiaomi.moneymanager.domain.CategoryBudget
import com.xiaomi.moneymanager.domain.Creditor
import com.xiaomi.moneymanager.domain.Debt
import com.xiaomi.moneymanager.domain.DebtDirection
import com.xiaomi.moneymanager.domain.ExpenseTemplate
import com.xiaomi.moneymanager.domain.MoneyBackupPayload
import com.xiaomi.moneymanager.domain.RecurringEngine
import com.xiaomi.moneymanager.domain.RecurringFrequency
import com.xiaomi.moneymanager.domain.RecurringRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate

class FinanceRepository(
    private val database: MoneyDatabase
) {
    private val expenseDao = database.expenseDao()
    private val categoryBudgetDao = database.categoryBudgetDao()
    private val recurringRuleDao = database.recurringRuleDao()
    private val templateDao = database.expenseTemplateDao()
    private val customCategoryDao = database.customCategoryDao()
    private val debtDao = database.debtDao()
    private val creditorDao = database.creditorDao()

    fun observeCreditors(): Flow<List<Creditor>> =
        creditorDao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun saveCreditor(creditor: Creditor): Long = withContext(Dispatchers.IO) {
        val entity = creditor.toEntity()
        if (creditor.id == 0L) {
            creditorDao.insert(entity)
        } else {
            creditorDao.update(entity)
            creditor.id
        }
    }

    suspend fun deleteCreditor(creditorId: Long) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val existing = creditorDao.getById(creditorId)
            if (existing != null) {
                debtDao.clearCreditorId(creditorId, existing.name)
                creditorDao.deleteById(creditorId)
            }
        }
    }

    fun observeDebts(): Flow<List<Debt>> =
        debtDao.observeAll().map { list -> list.map { it.toDomain() } }

    /**
     * Saves or updates an unpaid debt. Paid (Done) debts are strictly immutable and cannot be modified.
     */
    suspend fun saveDebt(debt: Debt): Long = withContext(Dispatchers.IO) {
        if (debt.id != 0L) {
            val existing = debtDao.getById(debt.id)
            if (existing != null && existing.isPaid) {
                return@withContext existing.id
            }
        }
        val resolvedCreditorName = debt.creditorId?.let { cid ->
            creditorDao.getById(cid)?.name
        } ?: debt.creditorName
        val safeDebt = debt.copy(
            creditorName = resolvedCreditorName,
            isPaid = false,
            paidAtMillis = null
        )
        val entity = safeDebt.toEntity()
        if (safeDebt.id == 0L) {
            debtDao.insert(entity)
        } else {
            debtDao.update(entity)
            safeDebt.id
        }
    }

    /**
     * Locks a debt as Done and preserves it permanently in Debt History.
     */
    suspend fun markDebtPaid(
        debtId: Long,
        paidAtMillis: Long = System.currentTimeMillis()
    ): Boolean = withContext(Dispatchers.IO) {
        database.withTransaction {
            val existing = debtDao.getById(debtId) ?: return@withTransaction false
            if (existing.isPaid) return@withTransaction false
            val snapshotCreditorName = existing.creditorId?.let { cid ->
                creditorDao.getById(cid)?.name
            } ?: existing.creditorName
            debtDao.markPaid(debtId, snapshotCreditorName, paidAtMillis) > 0
        }
    }

    suspend fun deleteDebt(id: Long) = withContext(Dispatchers.IO) {
        debtDao.deleteUnpaidById(id)
    }

    fun observeCustomCategories(): Flow<List<ExpenseCategory>> =
        customCategoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeCategoryBudgets(): Flow<List<CategoryBudget>> =
        combine(
            categoryBudgetDao.observeAll(),
            customCategoryDao.observeAll()
        ) { list, customEntities ->
            val customCats = customEntities.map { it.toDomain() }
            list.map { it.toDomain(customCats) }
        }

    fun observeRecurringRules(): Flow<List<RecurringRule>> =
        combine(
            recurringRuleDao.observeAll(),
            customCategoryDao.observeAll()
        ) { list, customEntities ->
            val customCats = customEntities.map { it.toDomain() }
            list.map { it.toDomain(customCats) }
        }

    fun observeTemplates(): Flow<List<ExpenseTemplate>> =
        combine(
            templateDao.observeAll(),
            customCategoryDao.observeAll()
        ) { list, customEntities ->
            val customCats = customEntities.map { it.toDomain() }
            list.map { it.toDomain(customCats) }
        }

    suspend fun upsertCustomCategory(category: ExpenseCategory) = withContext(Dispatchers.IO) {
        if (ExpenseCategory.isBuiltInId(category.id)) return@withContext
        customCategoryDao.upsert(category.toCustomEntity())
    }

    suspend fun deleteCustomCategory(categoryId: String) = withContext(Dispatchers.IO) {
        if (ExpenseCategory.isBuiltInId(categoryId)) return@withContext
        database.withTransaction {
            val fallbackId = ExpenseCategory.OTHER.id
            expenseDao.reassignCategory(categoryId, fallbackId)
            recurringRuleDao.reassignCategory(categoryId, fallbackId)
            templateDao.reassignCategory(categoryId, fallbackId)
            categoryBudgetDao.deleteByCategoryId(categoryId)
            customCategoryDao.deleteById(categoryId)
        }
    }

    suspend fun upsertCategoryBudget(category: ExpenseCategory, monthlyLimitCents: Long) =
        withContext(Dispatchers.IO) {
            categoryBudgetDao.upsert(
                CategoryBudgetEntity(
                    categoryId = category.id,
                    monthlyLimitCents = monthlyLimitCents.coerceAtLeast(100L),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }

    suspend fun deleteCategoryBudget(category: ExpenseCategory) = withContext(Dispatchers.IO) {
        categoryBudgetDao.deleteByCategoryId(category.id)
    }

    suspend fun replaceCategoryBudgets(limits: Map<ExpenseCategory, Long>) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val entities = limits.entries
                .filter { it.value >= 100L }
                .map { (category, limitCents) ->
                    CategoryBudgetEntity(
                        categoryId = category.id,
                        monthlyLimitCents = limitCents,
                        updatedAtMillis = now
                    )
                }
            database.withTransaction {
                categoryBudgetDao.deleteAll()
                if (entities.isNotEmpty()) {
                    categoryBudgetDao.insertAll(entities)
                }
            }
        }

    suspend fun saveRecurringRule(rule: RecurringRule): Long = withContext(Dispatchers.IO) {
        val entity = rule.toEntity()
        if (rule.id == 0L) {
            recurringRuleDao.insert(entity)
        } else {
            recurringRuleDao.update(entity)
            rule.id
        }
    }

    suspend fun deleteRecurringRule(id: Long) = withContext(Dispatchers.IO) {
        recurringRuleDao.deleteById(id)
    }

    suspend fun postRecurringRuleNow(rule: RecurringRule, postDate: LocalDate = LocalDate.now()): Long =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val customCats = customCategoryDao.getAllOnce().map { it.toDomain() }
                val latest = recurringRuleDao.getById(rule.id)?.toDomain(customCats)
                    ?: return@withTransaction 0L
                val expenseId = expenseDao.insert(
                    ExpenseEntity(
                        id = 0L,
                        title = latest.title,
                        amountCents = latest.amountCents,
                        categoryId = latest.category.id,
                        dateEpochDay = postDate.toEpochDay(),
                        note = latest.note,
                        createdAtMillis = System.currentTimeMillis(),
                        walletId = latest.wallet.id,
                        recurringRuleId = latest.id
                    )
                )
                val advancedNext = if (!latest.nextDueDate.isAfter(postDate)) {
                    var cursor = RecurringEngine.advanceDate(
                        latest.nextDueDate,
                        latest.frequency,
                        latest.dayOfMonth,
                        latest.dayOfWeek
                    )
                    var guard = 0
                    while (!cursor.isAfter(postDate) && guard < 120) {
                        cursor = RecurringEngine.advanceDate(
                            cursor,
                            latest.frequency,
                            latest.dayOfMonth,
                            latest.dayOfWeek
                        )
                        guard++
                    }
                    cursor
                } else {
                    latest.nextDueDate
                }
                recurringRuleDao.update(
                    latest.copy(
                        nextDueDate = advancedNext,
                        lastPostedDate = postDate
                    ).toEntity()
                )
                expenseId
            }
        }

    suspend fun syncDueRecurringRules(today: LocalDate = LocalDate.now()): Int =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val customCats = customCategoryDao.getAllOnce().map { it.toDomain() }
                val activeRules = recurringRuleDao.getAllActiveOnce().map { it.toDomain(customCats) }
                if (activeRules.isEmpty()) return@withTransaction 0

                val batch = RecurringEngine.generateDueOccurrences(activeRules, today)
                if (batch.expenses.isEmpty() && batch.updatedRules.isEmpty()) {
                    return@withTransaction 0
                }

                val toInsert = mutableListOf<ExpenseEntity>()
                for (expense in batch.expenses) {
                    val ruleId = expense.recurringRuleId
                    val epochDay = expense.date.toEpochDay()
                    if (ruleId == null || !expenseDao.existsForRuleAndDate(ruleId, epochDay)) {
                        toInsert += expense.toEntity()
                    }
                }

                if (toInsert.isNotEmpty()) {
                    expenseDao.insertAll(toInsert)
                }
                if (batch.updatedRules.isNotEmpty()) {
                    recurringRuleDao.updateAll(batch.updatedRules.map { it.toEntity() })
                }
                toInsert.size
            }
        }

    suspend fun saveTemplate(template: ExpenseTemplate): Long = withContext(Dispatchers.IO) {
        templateDao.insert(template.toEntity())
    }

    suspend fun deleteTemplate(id: Long) = withContext(Dispatchers.IO) {
        templateDao.deleteById(id)
    }

    suspend fun logFromTemplate(template: ExpenseTemplate, date: LocalDate = LocalDate.now()): Long =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val id = expenseDao.insert(
                    ExpenseEntity(
                        id = 0L,
                        title = template.title,
                        amountCents = template.amountCents,
                        categoryId = template.category.id,
                        dateEpochDay = date.toEpochDay(),
                        note = template.note,
                        createdAtMillis = System.currentTimeMillis(),
                        walletId = template.wallet.id,
                        recurringRuleId = null
                    )
                )
                templateDao.incrementUsage(template.id)
                id
            }
        }

    suspend fun buildBackupPayload(preferences: UserPreferences): MoneyBackupPayload =
        withContext(Dispatchers.IO) {
            val customCats = customCategoryDao.getAllOnce().map { it.toDomain() }
            MoneyBackupPayload(
                exportedAtMillis = System.currentTimeMillis(),
                preferences = BackupPreferences(
                    currencyCode = preferences.currency.code,
                    monthlyBudgetCents = preferences.monthlyBudgetCents,
                    categoryCapacityWeights = preferences.categoryCapacityWeights.encode()
                ),
                customCategories = customCats,
                expenses = expenseDao.getAllOnce().map { it.toDomain(customCats) },
                categoryBudgets = categoryBudgetDao.getAllOnce().map { it.toDomain(customCats) },
                recurringRules = recurringRuleDao.getAllOnce().map { it.toDomain(customCats) },
                templates = templateDao.getAllOnce().map { it.toDomain(customCats) },
                debts = debtDao.getAllOnce().map { it.toDomain() },
                creditors = creditorDao.getAllOnce().map { it.toDomain() }
            )
        }

    suspend fun restoreBackup(payload: MoneyBackupPayload, replaceAll: Boolean) =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val customToInsert = payload.customCategories.filter { !ExpenseCategory.isBuiltInId(it.id) }
                if (replaceAll) {
                    expenseDao.deleteAll()
                    categoryBudgetDao.deleteAll()
                    recurringRuleDao.deleteAll()
                    templateDao.deleteAll()
                    customCategoryDao.deleteAll()
                    debtDao.deleteAll()
                    creditorDao.deleteAll()

                    if (customToInsert.isNotEmpty()) {
                        customCategoryDao.insertAll(customToInsert.map { it.toCustomEntity() })
                    }
                    if (payload.expenses.isNotEmpty()) {
                        expenseDao.insertAll(payload.expenses.map { it.toEntity() })
                    }
                    if (payload.categoryBudgets.isNotEmpty()) {
                        categoryBudgetDao.insertAll(payload.categoryBudgets.map { it.toEntity() })
                    }
                    if (payload.recurringRules.isNotEmpty()) {
                        recurringRuleDao.insertAll(payload.recurringRules.map { it.toEntity() })
                    }
                    if (payload.templates.isNotEmpty()) {
                        templateDao.insertAll(payload.templates.map { it.toEntity() })
                    }
                    if (payload.creditors.isNotEmpty()) {
                        creditorDao.insertAll(payload.creditors.map { it.toEntity() })
                    }
                    if (payload.debts.isNotEmpty()) {
                        debtDao.insertAll(payload.debts.map { it.toEntity() })
                    }
                } else {
                    if (customToInsert.isNotEmpty()) {
                        customCategoryDao.insertAll(customToInsert.map { it.toCustomEntity() })
                    }
                    if (payload.expenses.isNotEmpty()) {
                        expenseDao.insertAll(
                            payload.expenses.map { it.copy(id = 0L, recurringRuleId = null).toEntity() }
                        )
                    }
                    if (payload.categoryBudgets.isNotEmpty()) {
                        categoryBudgetDao.insertAll(payload.categoryBudgets.map { it.toEntity() })
                    }
                    if (payload.recurringRules.isNotEmpty()) {
                        recurringRuleDao.insertAll(payload.recurringRules.map { it.copy(id = 0L).toEntity() })
                    }
                    if (payload.templates.isNotEmpty()) {
                        templateDao.insertAll(payload.templates.map { it.copy(id = 0L).toEntity() })
                    }
                    val creditorIdMap = mutableMapOf<Long, Long>()
                    payload.creditors.forEach { creditor ->
                        val newId = creditorDao.insert(creditor.copy(id = 0L).toEntity())
                        if (creditor.id > 0L) {
                            creditorIdMap[creditor.id] = newId
                        }
                    }
                    if (payload.debts.isNotEmpty()) {
                        debtDao.insertAll(
                            payload.debts.map { d ->
                                d.copy(
                                    id = 0L,
                                    creditorId = d.creditorId?.let { oldId -> creditorIdMap[oldId] }
                                ).toEntity()
                            }
                        )
                    }
                }
            }
        }

    suspend fun clearAllData() = withContext(Dispatchers.IO) {
        database.withTransaction {
            expenseDao.deleteAll()
            categoryBudgetDao.deleteAll()
            recurringRuleDao.deleteAll()
            templateDao.deleteAll()
            customCategoryDao.deleteAll()
            debtDao.deleteAll()
            creditorDao.deleteAll()
        }
    }

    private fun CategoryBudgetEntity.toDomain(
        customCategories: List<ExpenseCategory>
    ): CategoryBudget = CategoryBudget(
        category = ExpenseCategory.fromId(categoryId, customCategories),
        monthlyLimitCents = monthlyLimitCents,
        updatedAtMillis = updatedAtMillis
    )

    private fun CategoryBudget.toEntity(): CategoryBudgetEntity = CategoryBudgetEntity(
        categoryId = category.id,
        monthlyLimitCents = monthlyLimitCents,
        updatedAtMillis = updatedAtMillis
    )

    private fun RecurringRuleEntity.toDomain(
        customCategories: List<ExpenseCategory>
    ): RecurringRule = RecurringRule(
        id = id,
        title = title,
        amountCents = amountCents,
        category = ExpenseCategory.fromId(categoryId, customCategories),
        wallet = PaymentWallet.fromId(walletId),
        note = note,
        frequency = RecurringFrequency.fromId(frequency),
        dayOfMonth = dayOfMonth,
        dayOfWeek = dayOfWeek,
        nextDueDate = LocalDate.ofEpochDay(nextDueEpochDay),
        isActive = isActive,
        autoPost = autoPost,
        lastPostedDate = lastPostedEpochDay?.let { LocalDate.ofEpochDay(it) },
        createdAtMillis = createdAtMillis
    )

    private fun RecurringRule.toEntity(): RecurringRuleEntity = RecurringRuleEntity(
        id = id,
        title = title,
        amountCents = amountCents,
        categoryId = category.id,
        walletId = wallet.id,
        note = note,
        frequency = frequency.id,
        dayOfMonth = dayOfMonth,
        dayOfWeek = dayOfWeek,
        nextDueEpochDay = nextDueDate.toEpochDay(),
        isActive = isActive,
        autoPost = autoPost,
        lastPostedEpochDay = lastPostedDate?.toEpochDay(),
        createdAtMillis = createdAtMillis
    )

    private fun ExpenseTemplateEntity.toDomain(
        customCategories: List<ExpenseCategory>
    ): ExpenseTemplate = ExpenseTemplate(
        id = id,
        title = title,
        amountCents = amountCents,
        category = ExpenseCategory.fromId(categoryId, customCategories),
        wallet = PaymentWallet.fromId(walletId),
        note = note,
        usageCount = usageCount,
        createdAtMillis = createdAtMillis
    )

    private fun ExpenseTemplate.toEntity(): ExpenseTemplateEntity = ExpenseTemplateEntity(
        id = id,
        title = title,
        amountCents = amountCents,
        categoryId = category.id,
        walletId = wallet.id,
        note = note,
        usageCount = usageCount,
        createdAtMillis = createdAtMillis
    )

    private fun DebtEntity.toDomain(): Debt = Debt(
        id = id,
        title = title,
        amountCents = amountCents,
        date = LocalDate.ofEpochDay(dateEpochDay),
        note = note,
        createdAtMillis = createdAtMillis,
        creditorId = creditorId,
        creditorName = creditorName,
        isPaid = isPaid,
        paidAtMillis = paidAtMillis,
        direction = DebtDirection.fromId(direction)
    )

    private fun Debt.toEntity(): DebtEntity = DebtEntity(
        id = id,
        title = title,
        amountCents = amountCents,
        dateEpochDay = date.toEpochDay(),
        note = note,
        createdAtMillis = createdAtMillis,
        creditorId = creditorId,
        creditorName = creditorName,
        isPaid = isPaid,
        paidAtMillis = paidAtMillis,
        direction = direction.id
    )

    private fun CreditorEntity.toDomain(): Creditor = Creditor(
        id = id,
        name = name,
        phone = phone,
        note = note,
        colorHex = colorHex,
        createdAtMillis = createdAtMillis
    )

    private fun Creditor.toEntity(): CreditorEntity = CreditorEntity(
        id = id,
        name = name,
        phone = phone,
        note = note,
        colorHex = colorHex,
        createdAtMillis = createdAtMillis
    )
}
