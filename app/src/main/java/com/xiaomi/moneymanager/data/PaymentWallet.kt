package com.xiaomi.moneymanager.data

/**
 * Supported payment wallets / accounts with stable string IDs for Room persistence
 * and distinct accent colors.
 */
enum class PaymentWallet(
    val id: String,
    val displayName: String,
    val colorHex: Long
) {
    CASH("cash", "Cash", 0xFF10B981),
    BANK_CARD("bank_card", "Bank Card", 0xFF3B82F6),
    E_WALLET("e_wallet", "E-Wallet", 0xFFA855F7),
    CREDIT_CARD("credit_card", "Credit Card", 0xFFF97316);

    companion object {
        fun fromId(id: String): PaymentWallet =
            entries.firstOrNull { it.id == id } ?: CASH
    }
}
