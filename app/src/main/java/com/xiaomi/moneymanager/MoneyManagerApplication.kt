package com.xiaomi.moneymanager

import android.app.Application
import com.xiaomi.moneymanager.ai.AiCoreQuickChatService
import com.xiaomi.moneymanager.ai.PaymentAppLauncher
import com.xiaomi.moneymanager.data.ExpenseRepository
import com.xiaomi.moneymanager.data.FinanceRepository
import com.xiaomi.moneymanager.data.MoneyDatabase
import com.xiaomi.moneymanager.data.UserPreferencesRepository
import com.xiaomi.moneymanager.util.HapticFeedbackHelper

class MoneyManagerApplication : Application() {

    val database: MoneyDatabase by lazy {
        MoneyDatabase.getInstance(this)
    }

    val expenseRepository: ExpenseRepository by lazy {
        ExpenseRepository(database.expenseDao(), database.customCategoryDao())
    }

    val financeRepository: FinanceRepository by lazy {
        FinanceRepository(database)
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(this)
    }

    val haptics: HapticFeedbackHelper by lazy {
        HapticFeedbackHelper(this)
    }

    val aiQuickChatService: AiCoreQuickChatService by lazy {
        AiCoreQuickChatService()
    }

    val paymentAppLauncher: PaymentAppLauncher by lazy {
        PaymentAppLauncher(this)
    }
}
