package com.xiaomi.moneymanager.ai

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.xiaomi.moneymanager.domain.PaymentAppCatalog
import com.xiaomi.moneymanager.domain.PaymentAppTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Discovers installed banking / e-wallet launcher apps and opens them on demand.
 */
class PaymentAppLauncher(context: Context) {

    companion object {
        private const val TAG = "PaymentAppLauncher"
    }

    private val appContext: Context = context.applicationContext

    @Volatile
    private var launcherPackagesByFoldedLabel: Map<String, Pair<String, String>> = emptyMap()

    @Volatile
    private var installedPackageSet: Set<String> = emptySet()

    suspend fun discoverInstalledPaymentApps(): List<PaymentAppTarget> = withContext(Dispatchers.IO) {
        runCatching {
            val pm = appContext.packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }

            val pkgSet = HashSet<String>(resolveInfos.size)
            val labelMap = LinkedHashMap<String, Pair<String, String>>(resolveInfos.size)

            for (info in resolveInfos) {
                val pkg = info.activityInfo?.packageName ?: continue
                pkgSet.add(pkg)
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isNotEmpty()) {
                    labelMap.putIfAbsent(PaymentAppCatalog.fold(label), pkg to label)
                }
            }

            installedPackageSet = pkgSet
            launcherPackagesByFoldedLabel = labelMap

            val discovered = mutableListOf<PaymentAppTarget>()
            for (spec in PaymentAppCatalog.knownApps) {
                val pkgMatch = spec.packageNames.firstOrNull { it in pkgSet }
                val labelMatch = if (pkgMatch == null) {
                    spec.aliases.firstNotNullOfOrNull { alias ->
                        val foldedAlias = PaymentAppCatalog.fold(alias)
                        if (foldedAlias.length >= 3) {
                            labelMap.entries.firstOrNull { (label, _) ->
                                label == foldedAlias || Regex("\\b${Regex.escape(foldedAlias)}\\b").containsMatchIn(label)
                            }?.value?.first
                        } else {
                            null
                        }
                    }
                } else {
                    null
                }
                val resolvedPkg = pkgMatch ?: labelMatch
                if (resolvedPkg != null) {
                    discovered += PaymentAppTarget(
                        id = spec.id,
                        displayName = spec.displayName,
                        packageName = resolvedPkg,
                        walletId = spec.walletId,
                        isInstalled = true
                    )
                }
            }
            discovered
        }.getOrDefault(emptyList())
    }

    fun resolveForLaunch(target: PaymentAppTarget): PaymentAppTarget {
        val pm = appContext.packageManager

        val candidates = buildList {
            target.packageName?.let { add(it) }
            PaymentAppCatalog.specById(target.id)?.packageNames?.let { addAll(it) }
        }.distinct()

        for (pkg in candidates) {
            if (pkg in installedPackageSet || pm.getLaunchIntentForPackage(pkg) != null) {
                return target.copy(packageName = pkg, isInstalled = true)
            }
        }

        val foldedName = PaymentAppCatalog.fold(target.displayName)
        val labelMatch = launcherPackagesByFoldedLabel[foldedName]
            ?: launcherPackagesByFoldedLabel.entries.firstOrNull { (label, _) ->
                foldedName.length >= 3 && (label.contains(foldedName) || foldedName.contains(label))
            }?.value

        return if (labelMatch != null) {
            target.copy(
                packageName = labelMatch.first,
                displayName = target.displayName.ifBlank { labelMatch.second },
                isInstalled = true
            )
        } else {
            target.copy(isInstalled = false)
        }
    }

    fun launch(target: PaymentAppTarget): Boolean {
        val resolved = resolveForLaunch(target)
        val pkg = resolved.packageName ?: return false
        return runCatching {
            val launchIntent = appContext.packageManager.getLaunchIntentForPackage(pkg) ?: return false
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(launchIntent)
            Log.d(TAG, "Launched payment app: ${resolved.id} ($pkg)")
            true
        }.onFailure { err ->
            Log.w(TAG, "Failed launching payment app $pkg: ${err.message}")
        }.getOrDefault(false)
    }
}
