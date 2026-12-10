package com.zenui.lite.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import org.xmlpull.v1.XmlPullParser

class IconPackManager(private val context: Context) {

    private var iconPackResources: Resources? = null
    private var iconPackPkgName: String = ""
    private val componentToDrawableMap = HashMap<String, String>()

    fun getInstalledIconPacks(): Map<String, String> {
        val packs = LinkedHashMap<String, String>()
        packs[""] = "Default Sistem / ZenUI"
        val pm = context.packageManager
        val themes = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme"
        )
        for (action in themes) {
            val resolveInfos = pm.queryIntentActivities(Intent(action), PackageManager.GET_META_DATA)
            for (ri in resolveInfos) {
                val pkg = ri.activityInfo.packageName
                val label = ri.loadLabel(pm).toString()
                packs[pkg] = label
            }
        }
        return packs
    }

    fun loadIconPack(packageName: String) {
        componentToDrawableMap.clear()
        iconPackPkgName = packageName
        iconPackResources = null
        if (packageName.isEmpty()) return

        try {
            val pm = context.packageManager
            val res = pm.getResourcesForApplication(packageName)
            iconPackResources = res
            val xmlId = res.getIdentifier("appfilter", "xml", packageName)
            if (xmlId != 0) {
                val parser = res.getXml(xmlId)
                var eventType = parser.eventType
                while (eventType != XmlPullParser.END_DOCUMENT) {
                    if (eventType == XmlPullParser.START_TAG && parser.name == "item") {
                        val comp = parser.getAttributeValue(null, "component")
                        val drawable = parser.getAttributeValue(null, "drawable")
                        if (!comp.isNullOrEmpty() && !drawable.isNullOrEmpty()) {
                            componentToDrawableMap[comp] = drawable
                        }
                    }
                    eventType = parser.next()
                }
            }
        } catch (_: Exception) {
            iconPackResources = null
        }
    }

    fun getIconForApp(packageName: String, activityName: String, fallback: Drawable): Drawable {
        val res = iconPackResources ?: return fallback
        val compKey = "ComponentInfo{$packageName/$activityName}"
        val drawableName = componentToDrawableMap[compKey] ?: return fallback
        val id = res.getIdentifier(drawableName, "drawable", iconPackPkgName)
        return if (id != 0) {
            try {
                res.getDrawable(id, null) ?: fallback
            } catch (_: Exception) {
                fallback
            }
        } else {
            fallback
        }
    }
}
