package com.xiaomi.moneymanager.util

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.view.WindowManager

/**
 * Safe HyperOS / MIUI system property checks and hardware blur capability detection.
 */
object HyperOsHelper {

    data class HyperOsInfo(
        val isXiaomiRom: Boolean,
        val hyperOsVersion: String?,
        val miuiVersion: String?
    ) {
        val displayLabel: String
            get() = when {
                !hyperOsVersion.isNullOrBlank() -> "HyperOS $hyperOsVersion"
                !miuiVersion.isNullOrBlank() -> "MIUI $miuiVersion"
                else -> "Android ${Build.VERSION.RELEASE}"
            }
    }

    fun getDeviceOsInfo(): HyperOsInfo {
        val hyperOs = getSystemProperty("ro.mi.os.version.name")
        val miui = getSystemProperty("ro.miui.ui.version.name")
        val isXiaomi = !hyperOs.isNullOrBlank() || !miui.isNullOrBlank()
        return HyperOsInfo(
            isXiaomiRom = isXiaomi,
            hyperOsVersion = hyperOs,
            miuiVersion = miui
        )
    }

    fun isCrossWindowBlurSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return try {
            val wm = context.getSystemService(WindowManager::class.java)
            wm?.isCrossWindowBlurEnabled == true
        } catch (_: Throwable) {
            false
        }
    }

    @SuppressLint("PrivateApi")
    private fun getSystemProperty(key: String): String? {
        return try {
            val clazz = Class.forName("android.os.SystemProperties")
            val method = clazz.getMethod("get", String::class.java, String::class.java)
            val value = method.invoke(null, key, "") as? String
            value?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }
}
