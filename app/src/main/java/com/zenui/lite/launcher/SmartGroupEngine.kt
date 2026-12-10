package com.zenui.lite.launcher

import android.content.pm.ApplicationInfo
import android.graphics.drawable.Drawable

data class AppItem(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: Drawable,
    val categoryName: String
)

data class SmartFolder(
    val title: String,
    val apps: List<AppItem>
)

object SmartGroupEngine {

    fun classifyApp(appInfo: ApplicationInfo, packageName: String): String {
        val pkg = packageName.lowercase()
        return when {
            appInfo.category == ApplicationInfo.CATEGORY_GAME ||
                pkg.contains("game") || pkg.contains("freefire") || pkg.contains("pubg") || pkg.contains("mobile.legends") -> "Game"

            appInfo.category == ApplicationInfo.CATEGORY_SOCIAL ||
                pkg.contains("whatsapp") || pkg.contains("facebook") || pkg.contains("instagram") ||
                pkg.contains("telegram") || pkg.contains("tiktok") || pkg.contains("twitter") -> "Sosial"

            appInfo.category == ApplicationInfo.CATEGORY_IMAGE ||
                pkg.contains("camera") || pkg.contains("photo") || pkg.contains("gallery") || pkg.contains("snapseed") -> "Fotografi"

            appInfo.category == ApplicationInfo.CATEGORY_AUDIO || appInfo.category == ApplicationInfo.CATEGORY_VIDEO ||
                pkg.contains("youtube") || pkg.contains("music") || pkg.contains("spotify") || pkg.contains("video") -> "Media"

            pkg.contains("shopee") || pkg.contains("tokopedia") || pkg.contains("lazada") ||
                pkg.contains("dana") || pkg.contains("ovo") || pkg.contains("gopay") || pkg.contains("bank") -> "Belanja & Finansial"

            else -> "Alat & Sistem"
        }
    }

    fun groupApps(apps: List<AppItem>): List<SmartFolder> {
        val grouped = apps.groupBy { it.categoryName }
        return grouped.map { (category, list) ->
            SmartFolder(category, list.sortedBy { it.label.lowercase() })
        }.sortedBy { it.title }
    }
}
