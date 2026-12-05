package com.xiaomi.moneymanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaomi.moneymanager.ui.MoneyManagerApp
import com.xiaomi.moneymanager.ui.MoneyManagerViewModel
import com.xiaomi.moneymanager.ui.theme.MoneyManagerTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as MoneyManagerApplication
        setContent {
            MoneyManagerTheme {
                val vm: MoneyManagerViewModel = viewModel(
                    factory = MoneyManagerViewModel.Factory(
                        expenseRepository = app.expenseRepository,
                        financeRepository = app.financeRepository,
                        preferencesRepository = app.userPreferencesRepository,
                        aiQuickChatService = app.aiQuickChatService,
                        paymentAppLauncher = app.paymentAppLauncher
                    )
                )
                MoneyManagerApp(
                    viewModel = vm,
                    haptics = app.haptics,
                    paymentAppLauncher = app.paymentAppLauncher
                )
            }
        }
    }
}
