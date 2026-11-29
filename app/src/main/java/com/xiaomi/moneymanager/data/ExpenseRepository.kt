package com.xiaomi.moneymanager.data

import com.xiaomi.moneymanager.domain.Expense
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.time.LocalDate

class ExpenseRepository(
    private val dao: ExpenseDao,
    private val customCategoryDao: CustomCategoryDao
) {

    fun observeAllExpenses(): Flow<List<Expense>> =
        combine(
            dao.observeAllExpenses(),
            customCategoryDao.observeAll()
        ) { entities, customEntities ->
            val customCats = customEntities.map { it.toDomain() }
            entities.map { it.toDomain(customCats) }
        }

    suspend fun saveExpense(expense: Expense): Long = withContext(Dispatchers.IO) {
        val entity = expense.toEntity()
        if (expense.id == 0L) {
            dao.insert(entity)
        } else {
            dao.update(entity)
            expense.id
        }
    }

    suspend fun restoreExpense(expense: Expense): Long = withContext(Dispatchers.IO) {
        dao.insert(expense.toEntity())
    }

    suspend fun insertAll(expenses: List<Expense>) = withContext(Dispatchers.IO) {
        dao.insertAll(expenses.map { it.toEntity() })
    }

    suspend fun deleteExpense(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteById(id)
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        dao.deleteAll()
    }

    suspend fun count(): Int = withContext(Dispatchers.IO) {
        dao.count()
    }

    companion object {
        fun CustomCategoryEntity.toDomain(): ExpenseCategory = ExpenseCategory(
            id = id,
            displayName = displayName,
            colorHex = colorHex,
            iconKey = iconKey,
            isBuiltIn = false
        )

        fun ExpenseCategory.toCustomEntity(createdAtMillis: Long = System.currentTimeMillis()): CustomCategoryEntity =
            CustomCategoryEntity(
                id = id,
                displayName = displayName,
                colorHex = colorHex,
                iconKey = iconKey,
                createdAtMillis = createdAtMillis
            )

        fun ExpenseEntity.toDomain(
            customCategories: List<ExpenseCategory> = emptyList()
        ): Expense = Expense(
            id = id,
            title = title,
            amountCents = amountCents,
            category = ExpenseCategory.fromId(categoryId, customCategories),
            date = LocalDate.ofEpochDay(dateEpochDay),
            note = note,
            createdAtMillis = createdAtMillis,
            wallet = PaymentWallet.fromId(walletId),
            recurringRuleId = recurringRuleId
        )

        fun Expense.toEntity(): ExpenseEntity = ExpenseEntity(
            id = id,
            title = title,
            amountCents = amountCents,
            categoryId = category.id,
            dateEpochDay = date.toEpochDay(),
            note = note,
            createdAtMillis = createdAtMillis,
            walletId = wallet.id,
            recurringRuleId = recurringRuleId
        )
    }
}
