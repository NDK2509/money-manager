package com.xiaomi.moneymanager.data

import androidx.room.withTransaction
import com.xiaomi.moneymanager.data.ExpenseRepository.Companion.toDomain
import com.xiaomi.moneymanager.data.ExpenseRepository.Companion.toEntity
import com.xiaomi.moneymanager.domain.BackupPreferences
import com.xiaomi.moneymanager.domain.CategoryBudget
import com.xiaomi.moneymanager.domain.Expense
import com.xiaomi.moneymanager.domain.ExpenseTemplate
import com.xiaomi.moneymanager.domain.MoneyBackupPayload
import com.xiaomi.moneymanager.domain.RecurringEngine
import com.xiaomi.moneymanager.domain.RecurringFrequency
import com.xiaomi.moneymanager.domain.RecurringRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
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

    fun observeCategoryBudgets(): Flow<List<CategoryBudget>> =
        categoryBudgetDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeRecurringRules(): Flow<List<RecurringRule>> =
        recurringRuleDao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeTemplates(): Flow<List<ExpenseTemplate>> =
        templateDao.observeAll().map { list -> list.map { it.toDomain() } }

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
                val latest = recurringRuleDao.getById(rule.id)?.toDomain() ?: return@withTransaction 0L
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
                        cursor = RecurringEngine.advanceDate(cursor, latest.frequency, latest.dayOfMonth, latest.dayOfWeek)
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
                val activeRules = recurringRuleDao.getAllActiveOnce().map { it.toDomain() }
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

    suspend fun seedSampleWithDefaults(
        expenses: List<Expense>,
        defaults: SampleSupportingDefaults
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val wasEmpty = expenseDao.count() == 0
            if (expenses.isNotEmpty()) {
                expenseDao.insertAll(expenses.map { it.toEntity() })
            }
            if (wasEmpty) {
                if (categoryBudgetDao.getAllOnce().isEmpty() && defaults.categoryBudgets.isNotEmpty()) {
                    categoryBudgetDao.insertAll(defaults.categoryBudgets.map { it.toEntity() })
                }
                if (recurringRuleDao.getAllOnce().isEmpty() && defaults.recurringRules.isNotEmpty()) {
                    recurringRuleDao.insertAll(defaults.recurringRules.map { it.toEntity() })
                }
                if (templateDao.getAllOnce().isEmpty() && defaults.templates.isNotEmpty()) {
                    templateDao.insertAll(defaults.templates.map { it.toEntity() })
                }
            }
        }
    }

    suspend fun buildBackupPayload(preferences: UserPreferences): MoneyBackupPayload =
        withContext(Dispatchers.IO) {
            MoneyBackupPayload(
                exportedAtMillis = System.currentTimeMillis(),
                preferences = BackupPreferences(
                    currencyCode = preferences.currency.code,
                    monthlyBudgetCents = preferences.monthlyBudgetCents
                ),
                expenses = expenseDao.getAllOnce().map { it.toDomain() },
                categoryBudgets = categoryBudgetDao.getAllOnce().map { it.toDomain() },
                recurringRules = recurringRuleDao.getAllOnce().map { it.toDomain() },
                templates = templateDao.getAllOnce().map { it.toDomain() }
            )
        }

    suspend fun restoreBackup(payload: MoneyBackupPayload, replaceAll: Boolean) =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                if (replaceAll) {
                    expenseDao.deleteAll()
                    categoryBudgetDao.deleteAll()
                    recurringRuleDao.deleteAll()
                    templateDao.deleteAll()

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
                } else {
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
                }
            }
        }

    suspend fun clearAllData() = withContext(Dispatchers.IO) {
        database.withTransaction {
            expenseDao.deleteAll()
            categoryBudgetDao.deleteAll()
            recurringRuleDao.deleteAll()
            templateDao.deleteAll()
        }
    }

    private fun CategoryBudgetEntity.toDomain(): CategoryBudget = CategoryBudget(
        category = ExpenseCategory.fromId(categoryId),
        monthlyLimitCents = monthlyLimitCents,
        updatedAtMillis = updatedAtMillis
    )

    private fun CategoryBudget.toEntity(): CategoryBudgetEntity = CategoryBudgetEntity(
        categoryId = category.id,
        monthlyLimitCents = monthlyLimitCents,
        updatedAtMillis = updatedAtMillis
    )

    private fun RecurringRuleEntity.toDomain(): RecurringRule = RecurringRule(
        id = id,
        title = title,
        amountCents = amountCents,
        category = ExpenseCategory.fromId(categoryId),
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

    private fun ExpenseTemplateEntity.toDomain(): ExpenseTemplate = ExpenseTemplate(
        id = id,
        title = title,
        amountCents = amountCents,
        category = ExpenseCategory.fromId(categoryId),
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
}
