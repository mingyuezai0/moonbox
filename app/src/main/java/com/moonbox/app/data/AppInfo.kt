package com.moonbox.app.data

import android.content.Context

/**
 * 版本信息唯一来源。
 * 运行时从 PackageManager 读取真正的 versionName，读不到时回落到 [FALLBACK]，
 * 保证界面上显示的版本号永远和安装包一致（不再到处硬编码）。
 */
object AppInfo {

    /** 与 app/build.gradle.kts 的 versionName 保持一致，仅作兜底 */
    const val FALLBACK = "0.2.1"

    const val APP_NAME = "月匣"
    const val APP_SUB = "Moonbox"

    @Volatile
    private var cached: String? = null

    @Suppress("DEPRECATION")
    fun versionName(context: Context): String {
        cached?.let { return it }
        val v = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        } catch (_: Throwable) {
            null
        }
        val out = if (v.isNullOrBlank()) FALLBACK else v
        cached = out
        return out
    }

    /** 形如 v0.2.0 */
    fun versionTag(context: Context): String = "v" + versionName(context)
}
