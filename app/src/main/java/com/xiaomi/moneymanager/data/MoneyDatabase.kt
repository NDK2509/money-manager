package com.xiaomi.moneymanager.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ExpenseEntity::class,
        CategoryBudgetEntity::class,
        RecurringRuleEntity::class,
        ExpenseTemplateEntity::class,
        CustomCategoryEntity::class,
        DebtEntity::class,
        CreditorEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class MoneyDatabase : RoomDatabase() {

    abstract fun expenseDao(): ExpenseDao
    abstract fun categoryBudgetDao(): CategoryBudgetDao
    abstract fun recurringRuleDao(): RecurringRuleDao
    abstract fun expenseTemplateDao(): ExpenseTemplateDao
    abstract fun customCategoryDao(): CustomCategoryDao
    abstract fun debtDao(): DebtDao
    abstract fun creditorDao(): CreditorDao

    companion object {
        @Volatile
        private var instance: MoneyDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN walletId TEXT NOT NULL DEFAULT 'cash'")
                db.execSQL("ALTER TABLE expenses ADD COLUMN recurringRuleId INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_walletId ON expenses (walletId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_expenses_recurringRuleId ON expenses (recurringRuleId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS category_budgets (
                        categoryId TEXT NOT NULL,
                        monthlyLimitCents INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL,
                        PRIMARY KEY(categoryId)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recurring_rules (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        amountCents INTEGER NOT NULL,
                        categoryId TEXT NOT NULL,
                        walletId TEXT NOT NULL,
                        note TEXT NOT NULL,
                        frequency TEXT NOT NULL,
                        dayOfMonth INTEGER NOT NULL,
                        dayOfWeek INTEGER NOT NULL,
                        nextDueEpochDay INTEGER NOT NULL,
                        isActive INTEGER NOT NULL,
                        autoPost INTEGER NOT NULL,
                        lastPostedEpochDay INTEGER,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_recurring_rules_nextDueEpochDay ON recurring_rules (nextDueEpochDay)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS expense_templates (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        amountCents INTEGER NOT NULL,
                        categoryId TEXT NOT NULL,
                        walletId TEXT NOT NULL,
                        note TEXT NOT NULL,
                        usageCount INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_categories (
                        id TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        colorHex INTEGER NOT NULL,
                        iconKey TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        PRIMARY KEY(id)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS debts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        amountCents INTEGER NOT NULL,
                        dateEpochDay INTEGER NOT NULL,
                        note TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_debts_dateEpochDay ON debts (dateEpochDay)")
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS creditors (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        note TEXT NOT NULL,
                        colorHex INTEGER NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE debts ADD COLUMN creditorId INTEGER")
                db.execSQL("ALTER TABLE debts ADD COLUMN creditorName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE debts ADD COLUMN isPaid INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE debts ADD COLUMN paidAtMillis INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_debts_creditorId ON debts (creditorId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_debts_isPaid ON debts (isPaid)")
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE debts ADD COLUMN direction TEXT NOT NULL DEFAULT 'i_owe'")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_debts_direction ON debts (direction)")
            }
        }

        fun getInstance(context: Context): MoneyDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MoneyDatabase::class.java,
                    "money_manager.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
