package com.xiaomi.moneymanager.domain

import com.xiaomi.moneymanager.data.PaymentWallet
import java.text.Normalizer
import java.util.Locale

data class PaymentAppSpec(
    val id: String,
    val displayName: String,
    val walletId: String,
    val aliases: List<String>,
    val packageNames: List<String>
)

data class PaymentAppTarget(
    val id: String,
    val displayName: String,
    val packageName: String? = null,
    val walletId: String = PaymentWallet.BANK_CARD.id,
    val isInstalled: Boolean = false
)

/**
 * Pure-Kotlin registry & resolver for banking and e-wallet applications.
 * Kept Android-free so QuickChatParser unit tests run cleanly on the JVM.
 */
object PaymentAppCatalog {

    val knownApps: List<PaymentAppSpec> = listOf(
        PaymentAppSpec(
            id = "vcb",
            displayName = "VCB Digibank",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("vcb digibank", "vietcombank", "digibank", "vcb"),
            packageNames = listOf("com.VCB")
        ),
        PaymentAppSpec(
            id = "techcombank",
            displayName = "Techcombank",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("techcombank mobile", "techcombank", "techcom", "tcb"),
            packageNames = listOf("vn.com.techcombank.bb.app", "vn.com.techcombank")
        ),
        PaymentAppSpec(
            id = "mbbank",
            displayName = "MB Bank",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("mb bank", "mbbank", "mb"),
            packageNames = listOf("com.mbmobile", "com.mbbankdigital")
        ),
        PaymentAppSpec(
            id = "acb",
            displayName = "ACB ONE",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("acb one", "acb"),
            packageNames = listOf("mobile.acb.com.vn")
        ),
        PaymentAppSpec(
            id = "bidv",
            displayName = "BIDV SmartBanking",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("bidv smartbanking", "smartbanking", "bidv"),
            packageNames = listOf("com.vnpay.bidv")
        ),
        PaymentAppSpec(
            id = "tpbank",
            displayName = "TPBank",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("tp bank", "tpbank", "tpb"),
            packageNames = listOf("com.tpb.mb.gprsandroid")
        ),
        PaymentAppSpec(
            id = "vpbank",
            displayName = "VPBank NEO",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("vpbank neo", "vpbank", "vpb"),
            packageNames = listOf("com.vnpay.vpbankonline")
        ),
        PaymentAppSpec(
            id = "vietinbank",
            displayName = "VietinBank iPay",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("vietinbank ipay", "vietinbank", "vietin", "ipay"),
            packageNames = listOf("com.vietinbank.ipay")
        ),
        PaymentAppSpec(
            id = "agribank",
            displayName = "Agribank Plus",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("agribank plus", "agribank", "agri"),
            packageNames = listOf("com.vnpay.Agribank3g")
        ),
        PaymentAppSpec(
            id = "sacombank",
            displayName = "Sacombank Pay",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("sacombank pay", "sacombank", "sacom", "stb"),
            packageNames = listOf("com.sacombank.ewallet", "com.vnpay.sacombank")
        ),
        PaymentAppSpec(
            id = "vib",
            displayName = "MyVIB",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("myvib", "vib"),
            packageNames = listOf("com.vib.myvib2")
        ),
        PaymentAppSpec(
            id = "ocb",
            displayName = "OCB OMNI",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("ocb omni", "ocb"),
            packageNames = listOf("vn.com.ocb.awe")
        ),
        PaymentAppSpec(
            id = "msb",
            displayName = "MSB mBank",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("msb mbank", "msb"),
            packageNames = listOf("vn.com.msb.smartBanking")
        ),
        PaymentAppSpec(
            id = "shb",
            displayName = "SHB Mobile",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("shb mobile", "shb"),
            packageNames = listOf("vn.shb.mbanking")
        ),
        PaymentAppSpec(
            id = "hdbank",
            displayName = "HDBank",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("hd bank", "hdbank"),
            packageNames = listOf("com.vnpay.hdbank")
        ),
        PaymentAppSpec(
            id = "cake",
            displayName = "Cake Bank",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("cake bank", "cake"),
            packageNames = listOf("xyz.be.cake")
        ),
        PaymentAppSpec(
            id = "timo",
            displayName = "Timo",
            walletId = PaymentWallet.BANK_CARD.id,
            aliases = listOf("timo bank", "timo"),
            packageNames = listOf("io.lifestyle.plus")
        ),
        PaymentAppSpec(
            id = "momo",
            displayName = "MoMo",
            walletId = PaymentWallet.E_WALLET.id,
            aliases = listOf("momo"),
            packageNames = listOf("com.mservice.momotransfer")
        ),
        PaymentAppSpec(
            id = "zalopay",
            displayName = "ZaloPay",
            walletId = PaymentWallet.E_WALLET.id,
            aliases = listOf("zalo pay", "zalopay"),
            packageNames = listOf("vn.com.vng.zalopay")
        ),
        PaymentAppSpec(
            id = "vnpay",
            displayName = "VNPAY",
            walletId = PaymentWallet.E_WALLET.id,
            aliases = listOf("vn pay", "vnpay"),
            packageNames = listOf("vnpay.smartacccount")
        ),
        PaymentAppSpec(
            id = "shopeepay",
            displayName = "ShopeePay",
            walletId = PaymentWallet.E_WALLET.id,
            aliases = listOf("shopee pay", "shopeepay"),
            packageNames = listOf("com.beeasy.toppay", "com.airpay.vn")
        ),
        PaymentAppSpec(
            id = "viettelmoney",
            displayName = "Viettel Money",
            walletId = PaymentWallet.E_WALLET.id,
            aliases = listOf("viettel money", "viettelmoney", "viettelpay"),
            packageNames = listOf("com.bplus.vtpay")
        ),
        PaymentAppSpec(
            id = "paypal",
            displayName = "PayPal",
            walletId = PaymentWallet.E_WALLET.id,
            aliases = listOf("paypal"),
            packageNames = listOf("com.paypal.android.p2pmobile")
        ),
        PaymentAppSpec(
            id = "googlepay",
            displayName = "Google Wallet",
            walletId = PaymentWallet.E_WALLET.id,
            aliases = listOf("google wallet", "google pay", "gpay"),
            packageNames = listOf("com.google.android.apps.walletnfcrel")
        )
    )

    private val specsById: Map<String, PaymentAppSpec> = knownApps.associateBy { it.id }

    private val aliasesLongestFirst: List<Pair<String, PaymentAppSpec>> = knownApps
        .flatMap { spec -> spec.aliases.map { alias -> fold(alias) to spec } }
        .sortedByDescending { (alias, _) -> alias.length }

    fun specById(id: String?): PaymentAppSpec? = id?.lowercase(Locale.ROOT)?.let { specsById[it] }

    fun defaultQuickChoices(): List<PaymentAppTarget> =
        listOf("vcb", "techcombank", "mbbank", "bidv", "momo", "zalopay")
            .mapNotNull { id -> specById(id)?.toTarget(isInstalled = false) }

    fun resolvePaymentApp(
        rawAppName: String?,
        text: String?,
        installedApps: List<PaymentAppTarget> = emptyList()
    ): PaymentAppTarget? {
        val cleanRaw = rawAppName?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
        if (cleanRaw != null) {
            val foldedRaw = fold(cleanRaw)
            // 1. Direct ID / displayName / alias match in installed apps
            installedApps.firstOrNull { app ->
                val specAliases = specById(app.id)?.aliases.orEmpty()
                fold(app.id) == foldedRaw ||
                    fold(app.displayName) == foldedRaw ||
                    app.packageName.equals(cleanRaw, ignoreCase = true) ||
                    specAliases.any { fold(it) == foldedRaw }
            }?.let { return it }

            // 2. Match known catalog spec by exact ID, displayName, or alias
            val matchedSpec = knownApps.firstOrNull { spec ->
                spec.id == foldedRaw ||
                    fold(spec.displayName) == foldedRaw ||
                    spec.aliases.any { fold(it) == foldedRaw }
            } ?: aliasesLongestFirst.firstOrNull { (alias, _) ->
                Regex("\\b${Regex.escape(alias)}\\b").containsMatchIn(foldedRaw)
            }?.second

            if (matchedSpec != null) {
                return installedApps.firstOrNull { it.id == matchedSpec.id }
                    ?: matchedSpec.toTarget(isInstalled = false)
            }

            // 3. Fallback substring match on dynamic installed app labels returned by AI
            if (foldedRaw.length >= 3) {
                installedApps.firstOrNull { app ->
                    val label = fold(app.displayName)
                    label.contains(foldedRaw) || foldedRaw.contains(label)
                }?.let { return it }
            }
        }

        val cleanText = text?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val foldedText = fold(cleanText)

        // Match known app aliases on strict word boundaries so "mb" never matches inside "number" or "combo"
        aliasesLongestFirst.firstOrNull { (alias, _) ->
            Regex("\\b${Regex.escape(alias)}\\b").containsMatchIn(foldedText)
        }?.second?.let { spec ->
            return installedApps.firstOrNull { it.id == spec.id }
                ?: spec.toTarget(isInstalled = false)
        }

        // Also match installed app display names if unlisted in knownApps
        installedApps
            .sortedByDescending { it.displayName.length }
            .firstOrNull { app ->
                val label = fold(app.displayName)
                label.length >= 3 && Regex("\\b${Regex.escape(label)}\\b").containsMatchIn(foldedText)
            }?.let { return it }

        return null
    }

    fun isMentionedInText(
        rawAppName: String?,
        resolvedTarget: PaymentAppTarget?,
        text: String
    ): Boolean {
        if (text.isBlank()) return false
        val foldedText = fold(text)
        val candidates = buildSet {
            resolvedTarget?.let { target ->
                specById(target.id)?.aliases?.forEach { add(fold(it)) }
                add(fold(target.id))
                add(fold(target.displayName))
            }
            rawAppName?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) }?.let {
                val folded = fold(it)
                specById(folded)?.aliases?.forEach { alias -> add(fold(alias)) }
                add(folded)
            }
        }.filter { it.length >= 2 }

        return candidates.any { alias ->
            Regex("\\b${Regex.escape(alias)}\\b").containsMatchIn(foldedText)
        }
    }

    fun stripPaymentAppTokens(text: String, appId: String?): String {
        val spec = specById(appId) ?: return text
        var result = text
        val aliases = spec.aliases.sortedByDescending { it.length }
        for (alias in aliases) {
            val escaped = Regex.escape(alias)
            result = result.replace(
                Regex("(?i)\\b(?:via|with|by|in|using|on)\\s+$escaped\\b"),
                " "
            )
            result = result.replace(Regex("(?i)\\b$escaped\\b"), " ")
        }
        return result.replace(Regex("\\s+"), " ").trim()
    }

    internal fun fold(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        return Regex("\\p{InCombiningDiacriticalMarks}+")
            .replace(decomposed, "")
            .lowercase(Locale.ROOT)
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun PaymentAppSpec.toTarget(
        packageName: String? = packageNames.firstOrNull(),
        isInstalled: Boolean
    ): PaymentAppTarget = PaymentAppTarget(
        id = id,
        displayName = displayName,
        packageName = packageName,
        walletId = walletId,
        isInstalled = isInstalled
    )
}
