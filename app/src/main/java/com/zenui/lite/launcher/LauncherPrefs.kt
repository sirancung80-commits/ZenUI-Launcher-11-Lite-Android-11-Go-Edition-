package com.zenui.lite.launcher

import android.content.Context
import android.graphics.Color

class LauncherPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("zenui_11_prefs", Context.MODE_PRIVATE)

    // Mode Tata Letak: true = Two-Layer (dengan App Drawer), false = One-Layer (semua di Home)
    var isTwoLayerMode: Boolean
        get() = prefs.getBoolean("two_layer_mode", true)
        set(value) = prefs.edit().putBoolean("two_layer_mode", value).apply()

    // Grid Home & App Drawer
    var gridColumns: Int
        get() = prefs.getInt("grid_cols", 4)
        set(value) = prefs.edit().putInt("grid_cols", value.coerceIn(3, 6)).apply()

    var gridRows: Int
        get() = prefs.getInt("grid_rows", 5)
        set(value) = prefs.edit().putInt("grid_rows", value.coerceIn(4, 7)).apply()

    // Kustomisasi Ikon, Font & Bayangan Teks
    var iconSizeDp: Int
        get() = prefs.getInt("icon_size_dp", 52)
        set(value) = prefs.edit().putInt("icon_size_dp", value.coerceIn(36, 72)).apply()

    var labelSizeSp: Float
        get() = prefs.getFloat("label_size_sp", 12f)
        set(value) = prefs.edit().putFloat("label_size_sp", value.coerceIn(9f, 16f)).apply()

    var labelColor: Int
        get() = prefs.getInt("label_color", Color.WHITE)
        set(value) = prefs.edit().putInt("label_color", value).apply()

    var textShadowEnabled: Boolean
        get() = prefs.getBoolean("text_shadow", true)
        set(value) = prefs.edit().putBoolean("text_shadow", value).apply()

    // Unread Counts Badge
    var unreadBadgeEnabled: Boolean
        get() = prefs.getBoolean("unread_badge", true)
        set(value) = prefs.edit().putBoolean("unread_badge", value).apply()

    // Efek Animasi Gulir: "NONE", "CARD", "CUBE", "CAROUSEL", "WHEEL", "FADE", "RANDOM"
    var scrollAnimation: String
        get() = prefs.getString("scroll_anim", "CARD") ?: "CARD"
        set(value) = prefs.edit().putString("scroll_anim", value).apply()

    // Icon Pack Pihak Ketiga
    var selectedIconPack: String
        get() = prefs.getString("icon_pack", "") ?: ""
        set(value) = prefs.edit().putString("icon_pack", value).apply()

    // Tombol All-Apps Modular di Dock
    var showDockAllAppsButton: Boolean
        get() = prefs.getBoolean("dock_all_apps", true)
        set(value) = prefs.edit().putBoolean("dock_all_apps", value).apply()

    // Smart Group (Folder Otomatis)
    var smartGroupEnabled: Boolean
        get() = prefs.getBoolean("smart_group", false)
        set(value) = prefs.edit().putBoolean("smart_group", value).apply()

    // Wallpaper Dimming (0 - 80%)
    var wallpaperDimPercent: Int
        get() = prefs.getInt("wallpaper_dim", 15)
        set(value) = prefs.edit().putInt("wallpaper_dim", value.coerceIn(0, 80)).apply()

    // Hide App & AppLock
    var hiddenPackages: Set<String>
        get() = prefs.getStringSet("hidden_pkgs", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("hidden_pkgs", value).apply()

    var lockedPackages: Set<String>
        get() = prefs.getStringSet("locked_pkgs", emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet("locked_pkgs", value).apply()

    var appLockPin: String
        get() = prefs.getString("applock_pin", "1234") ?: "1234"
        set(value) = prefs.edit().putString("applock_pin", value).apply()
}
