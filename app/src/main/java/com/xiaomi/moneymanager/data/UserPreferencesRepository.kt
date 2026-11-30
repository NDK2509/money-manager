package com.xiaomi.moneymanager.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.xiaomi.moneymanager.domain.CategoryCapacityWeights
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "money_manager_preferences"
)

data class UserPreferences(
    val currency: CurrencyConfig = CurrencyConfig.USD,
    val monthlyBudgetCents: Long = DEFAULT_BUDGET_CENTS,
    val categoryCapacityWeights: CategoryCapacityWeights = CategoryCapacityWeights()
) {
    companion object {
        const val DEFAULT_BUDGET_CENTS = 150_000L // $1,500.00
    }
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val MONTHLY_BUDGET_CENTS = longPreferencesKey("monthly_budget_cents")
        val CATEGORY_CAPACITY_WEIGHTS = stringPreferencesKey("category_capacity_weights")
    }

    val preferencesFlow: Flow<UserPreferences> = context.userPreferencesDataStore.data.map { prefs ->
        val currency = CurrencyConfig.fromCode(prefs[Keys.CURRENCY_CODE] ?: CurrencyConfig.USD.code)
        val budget = prefs[Keys.MONTHLY_BUDGET_CENTS] ?: UserPreferences.DEFAULT_BUDGET_CENTS
        val weights = CategoryCapacityWeights.decode(prefs[Keys.CATEGORY_CAPACITY_WEIGHTS])
        UserPreferences(
            currency = currency,
            monthlyBudgetCents = budget.coerceAtLeast(100L),
            categoryCapacityWeights = weights
        )
    }

    suspend fun setCurrency(currency: CurrencyConfig) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.CURRENCY_CODE] = currency.code
        }
    }

    suspend fun setMonthlyBudgetCents(budgetCents: Long) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.MONTHLY_BUDGET_CENTS] = budgetCents.coerceAtLeast(100L)
        }
    }

    suspend fun setCategoryCapacityWeights(weights: CategoryCapacityWeights) {
        context.userPreferencesDataStore.edit { prefs ->
            when {
                !weights.isConfigured -> prefs.remove(Keys.CATEGORY_CAPACITY_WEIGHTS)
                weights.isValidTotal -> prefs[Keys.CATEGORY_CAPACITY_WEIGHTS] = weights.encode()
            }
        }
    }
}
