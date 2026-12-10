package com.zenui.lite.launcher

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import kotlin.math.ceil

class ZenLauncherActivity : AppCompatActivity() {

    private lateinit var prefs: LauncherPrefs
    private lateinit var iconPackManager: IconPackManager

    private lateinit var rootContainer: FrameLayout
    private lateinit var dimOverlayView: View
    private lateinit var homePager: ViewPager2
    private lateinit var dockContainer: LinearLayout
    private lateinit var drawerOverlay: LinearLayout
    private lateinit var drawerRecycler: RecyclerView
    private lateinit var quickFindOverlay: LinearLayout
    private lateinit var quickFindInput: EditText
    private lateinit var quickFindRecycler: RecyclerView

    private var allVisibleApps: List<AppItem> = emptyList()
    private var allRawApps: List<AppItem> = emptyList()
    private var isDrawerOpen = false

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            reloadAppsAndUI()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Transparansi Status Bar & Navigation Bar ala ZenUI 11
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        prefs = LauncherPrefs(this)
        iconPackManager = IconPackManager(this)

        buildUserInterface()
        setupGestures()

        ZenNotificationListener.onBadgeUpdated = {
            runOnUiThread { renderHomeAndDrawer() }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        registerReceiver(packageReceiver, filter)

        reloadAppsAndUI()
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(packageReceiver)
        } catch (_: Exception) {
        }
    }

    override fun onBackPressed() {
        when {
            quickFindOverlay.visibility == View.VISIBLE -> closeQuickFind()
            isDrawerOpen -> closeAppDrawer()
            homePager.currentItem != 0 -> homePager.setCurrentItem(0, true)
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun buildUserInterface() {
        rootContainer = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Layer Dimming Wallpaper agar ikon selalu terbaca tajam
        dimOverlayView = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        rootContainer.addView(dimOverlayView)

        // Kontainer Utama Home Screen + Dock
        val homeWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(36), dp(8), dp(24))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        // ViewPager2 Halaman Home dengan Animasi Gulir ZenUI
        homePager = ViewPager2(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setPageTransformer(ZenScrollTransformer { prefs.scrollAnimation })
        }
        homeWrapper.addView(homePager)

        // Dock Bawah (dengan Tombol All-Apps Modular)
        dockContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.argb(65, 255, 255, 255))
                cornerRadius = dp(24).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
            }
        }
        homeWrapper.addView(dockContainer)
        rootContainer.addView(homeWrapper)

        // Layer App Drawer (Two-Layer Mode)
        drawerOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.argb(232, 18, 22, 28))
            setPadding(dp(12), dp(42), dp(12), dp(20))
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val drawerHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(8), dp(12))
        }
        val drawerTitle = TextView(this).apply {
            text = "Semua Aplikasi"
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnManageFromDrawer = TextView(this).apply {
            text = "⚙ Kelola"
            setTextColor(Color.CYAN)
            textSize = 14f
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setOnClickListener { showManageHomeSheet() }
        }
        drawerHeader.addView(drawerTitle)
        drawerHeader.addView(btnManageFromDrawer)
        drawerOverlay.addView(drawerHeader)

        drawerRecycler = RecyclerView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        drawerOverlay.addView(drawerRecycler)
        rootContainer.addView(drawerOverlay)

        // Layer Quick Find (Swipe Down Instant Search)
        quickFindOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.argb(240, 15, 18, 24))
            setPadding(dp(16), dp(44), dp(16), dp(20))
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val searchBarBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(6), dp(14), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.argb(45, 255, 255, 255))
                cornerRadius = dp(20).toFloat()
            }
        }
        quickFindInput = EditText(this).apply {
            hint = "Quick Find: Cari aplikasi..."
            setHintTextColor(Color.LTGRAY)
            setTextColor(Color.WHITE)
            background = null
            setSingleLine(true)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeSearchBtn = TextView(this).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            textSize = 18f
            setPadding(dp(10), dp(4), dp(4), dp(4))
            setOnClickListener { closeQuickFind() }
        }
        searchBarBox.addView(quickFindInput)
        searchBarBox.addView(closeSearchBtn)
        quickFindOverlay.addView(searchBarBox)

        quickFindRecycler = RecyclerView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(12) }
        }
        quickFindOverlay.addView(quickFindRecycler)
        rootContainer.addView(quickFindOverlay)

        quickFindInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterQuickFind(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        setContentView(rootContainer)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupGestures() {
        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                triggerDoubleTapSleep()
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                showManageHomeSheet()
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null || isDrawerOpen || quickFindOverlay.visibility == View.VISIBLE) return false
                val diffY = e2.y - e1.y
                val diffX = e2.x - e1.x
                if (kotlin.math.abs(diffY) > kotlin.math.abs(diffX) && kotlin.math.abs(diffY) > 120) {
                    if (diffY < 0) {
                        // Swipe Up: Buka App Drawer (jika Two-Layer) atau Panel Manage Home
                        if (prefs.isTwoLayerMode) openAppDrawer() else showManageHomeSheet()
                    } else {
                        // Swipe Down: Buka Quick Find
                        openQuickFind()
                    }
                    return true
                }
                return false
            }
        })

        homePager.getChildAt(0)?.setOnTouchListener { _, event ->
            detector.onTouchEvent(event)
            false
        }
    }

    private fun triggerDoubleTapSleep() {
        val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val adminComp = ComponentName(this, ScreenOffAdminReceiver::class.java)
        if (dpm.isAdminActive(adminComp)) {
            dpm.lockNow()
        } else {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComp)
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Aktifkan agar ketuk dua kali di layar utama ZenUI dapat mengunci layar secara instan."
                )
            }
            startActivity(intent)
        }
    }

    private fun reloadAppsAndUI() {
        iconPackManager.loadIconPack(prefs.selectedIconPack)
        val pm = packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = pm.queryIntentActivities(mainIntent, 0)
        val loaded = ArrayList<AppItem>(resolveList.size)

        for (ri in resolveList) {
            val pkg = ri.activityInfo.packageName
            if (pkg == packageName) continue
            val act = ri.activityInfo.name
            val label = ri.loadLabel(pm).toString()
            val rawIcon = ri.loadIcon(pm)
            val themedIcon = iconPackManager.getIconForApp(pkg, act, rawIcon)
            val category = SmartGroupEngine.classifyApp(ri.activityInfo.applicationInfo, pkg)
            loaded.add(AppItem(label, pkg, act, themedIcon, category))
        }

        allRawApps = loaded.sortedBy { it.label.lowercase() }
        renderHomeAndDrawer()
    }

    private fun renderHomeAndDrawer() {
        val alphaDim = ((prefs.wallpaperDimPercent / 100f) * 255).toInt()
        dimOverlayView.setBackgroundColor(Color.argb(alphaDim, 0, 0, 0))

        val hidden = prefs.hiddenPackages
        allVisibleApps = allRawApps.filter { !hidden.contains(it.packageName) }

        val cols = prefs.gridColumns
        val rows = prefs.gridRows
        val perPage = cols * rows

        // Siapkan item halaman Home (mendukung Smart Group Folder atau Ikon Aplikasi)
        val homeEntries: List<Any> = if (prefs.smartGroupEnabled) {
            SmartGroupEngine.groupApps(allVisibleApps)
        } else if (!prefs.isTwoLayerMode) {
            allVisibleApps
        } else {
            // Mode Two-Layer: tampilkan maksimal 2 halaman aplikasi favorit di Home
            allVisibleApps.take(perPage * 2)
        }

        val pages = homeEntries.chunked(perPage).ifEmpty { listOf(emptyList()) }
        homePager.adapter = HomePagesAdapter(pages, cols)

        // Render Dock Bawah + Tombol All-Apps Modular
        dockContainer.removeAllViews()
        val dockApps = allVisibleApps.take(if (prefs.showDockAllAppsButton) 4 else 5)
        for (app in dockApps) {
            val iconView = createAppItemView(app, showLabel = false)
            iconView.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            dockContainer.addView(iconView)
        }

        if (prefs.showDockAllAppsButton && prefs.isTwoLayerMode) {
            val allAppsBtn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { openAppDrawer() }
                setOnLongClickListener {
                    showManageHomeSheet()
                    true
                }
            }
            val circle = TextView(this).apply {
                text = "⋮⋮⋮"
                setTextColor(Color.WHITE)
                textSize = 18f
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(Color.argb(120, 33, 150, 243))
                    shape = GradientDrawable.OVAL
                }
                layoutParams = LinearLayout.LayoutParams(dp(prefs.iconSizeDp), dp(prefs.iconSizeDp))
            }
            allAppsBtn.addView(circle)
            dockContainer.addView(allAppsBtn)
        }

        // Render App Drawer
        drawerRecycler.layoutManager = GridLayoutManager(this, cols)
        drawerRecycler.adapter = AppGridAdapter(allVisibleApps)
    }

    private fun createAppItemView(item: Any, showLabel: Boolean = true): View {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(6), dp(4), dp(6))
        }

        val iconFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(prefs.iconSizeDp), dp(prefs.iconSizeDp))
        }

        val img = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.FIT_CENTER
        }

        val titleText = TextView(this).apply {
            setTextColor(prefs.labelColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, prefs.labelSizeSp)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            if (prefs.textShadowEnabled) {
                setShadowLayer(4f, 1f, 2f, Color.BLACK)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        }

        if (item is AppItem) {
            img.setImageDrawable(item.icon)
            titleText.text = item.label
            iconFrame.addView(img)

            // Lencana Notifikasi (Unread Badge)
            val unread = ZenNotificationListener.unreadCounts[item.packageName] ?: 0
            if (prefs.unreadBadgeEnabled && unread > 0) {
                val badge = TextView(this).apply {
                    text = if (unread > 99) "99+" else unread.toString()
                    setTextColor(Color.WHITE)
                    textSize = 9f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setPadding(dp(4), dp(1), dp(4), dp(1))
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#E53935"))
                        cornerRadius = dp(10).toFloat()
                    }
                    layoutParams = FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP or Gravity.END
                    )
                }
                iconFrame.addView(badge)
            }

            container.setOnClickListener { launchWithAppLockCheck(item) }
            container.setOnLongClickListener {
                showAppOptionsDialog(item)
                true
            }
        } else if (item is SmartFolder) {
            // Tampilan Folder Smart Group ZenUI
            img.setImageResource(android.R.drawable.ic_menu_sort_by_size)
            img.background = GradientDrawable().apply {
                setColor(Color.argb(130, 30, 40, 55))
                cornerRadius = dp(14).toFloat()
            }
            img.setPadding(dp(10), dp(10), dp(10), dp(10))
            titleText.text = "${item.title} (${item.apps.size})"
            iconFrame.addView(img)

            container.setOnClickListener { showSmartFolderDialog(item) }
        }

        container.addView(iconFrame)
        if (showLabel) container.addView(titleText)
        return container
    }

    private fun launchWithAppLockCheck(app: AppItem) {
        if (!prefs.lockedPackages.contains(app.packageName)) {
            openTargetApp(app)
            return
        }

        // Cek Sidik Jari / Biometrik terlebih dahulu, fallback ke PIN
        val biometricManager = BiometricManager.from(this)
        if (biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS) {
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("ZenUI AppLock")
                .setSubtitle("Buka kunci ${app.label}")
                .setNegativeButtonText("Gunakan PIN")
                .build()

            val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        openTargetApp(app)
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        showPinUnlockDialog(app)
                    }
                })
            prompt.authenticate(promptInfo)
        } else {
            showPinUnlockDialog(app)
        }
    }

    private fun showPinUnlockDialog(app: AppItem) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = "Masukkan PIN (Default: 1234)"
        }
        AlertDialog.Builder(this)
            .setTitle("Kunci Aplikasi: ${app.label}")
            .setView(input)
            .setPositiveButton("Buka") { _, _ ->
                if (input.text.toString() == prefs.appLockPin) {
                    openTargetApp(app)
                } else {
                    Toast.makeText(this, "PIN Salah!", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun openTargetApp(app: AppItem) {
        try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.packageName, app.activityName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "Gagal membuka ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showSmartFolderDialog(folder: SmartFolder) {
        val recycler = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@ZenLauncherActivity, 4)
            adapter = AppGridAdapter(folder.apps)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        AlertDialog.Builder(this)
            .setTitle("Folder Pintar: ${folder.title}")
            .setView(recycler)
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun showAppOptionsDialog(app: AppItem) {
        val isLocked = prefs.lockedPackages.contains(app.packageName)
        val options = arrayOf(
            "Info Aplikasi",
            if (isLocked) "Buka Kunci AppLock" else "Kunci Aplikasi (AppLock)",
            "Sembunyikan Aplikasi (Hide App)",
            "Copot Pemasangan (Uninstall)"
        )
        AlertDialog.Builder(this)
            .setTitle(app.label)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.parse("package:${app.packageName}")
                        }
                        startActivity(intent)
                    }
                    1 -> {
                        val set = prefs.lockedPackages.toMutableSet()
                        if (isLocked) set.remove(app.packageName) else set.add(app.packageName)
                        prefs.lockedPackages = set
                        Toast.makeText(this, "Status AppLock diperbarui", Toast.LENGTH_SHORT).show()
                    }
                    2 -> {
                        val set = prefs.hiddenPackages.toMutableSet()
                        set.add(app.packageName)
                        prefs.hiddenPackages = set
                        renderHomeAndDrawer()
                    }
                    3 -> {
                        val intent = Intent(Intent.ACTION_DELETE).apply {
                            data = Uri.parse("package:${app.packageName}")
                        }
                        startActivity(intent)
                    }
                }
            }
            .show()
    }

    // Panel Kustomisasi Khas ZenUI: "Manage Home"
    private fun showManageHomeSheet() {
        val menuItems = arrayOf(
            "1. Mode Tata Letak (${if (prefs.isTwoLayerMode) "Two-Layer + Drawer" else "One-Layer Klasik"})",
            "2. Ukuran Grid Layar (${prefs.gridColumns}x${prefs.gridRows})",
            "3. Efek Animasi Gulir (${prefs.scrollAnimation})",
            "4. Paket Ikon (Icon Pack)",
            "5. Smart Group Folder Otomatis (${if (prefs.smartGroupEnabled) "Aktif" else "Nonaktif"})",
            "6. Tombol All-Apps di Dock (${if (prefs.showDockAllAppsButton) "Tampil" else "Sembunyi"})",
            "7. Ukuran Ikon & Font (${prefs.iconSizeDp}dp / ${prefs.labelSizeSp.toInt()}sp)",
            "8. Peredupan Wallpaper (${prefs.wallpaperDimPercent}%)",
            "9. Kelola Aplikasi Tersembunyi & PIN AppLock",
            "10. Izin Lencana Notifikasi (Unread Badge)",
            "11. Jadikan Peluncur Utama (Default Home)"
        )

        AlertDialog.Builder(this)
            .setTitle("ZenUI Manage Home")
            .setItems(menuItems) { _, which ->
                when (which) {
                    0 -> {
                        prefs.isTwoLayerMode = !prefs.isTwoLayerMode
                        renderHomeAndDrawer()
                    }
                    1 -> {
                        val grids = arrayOf("4 x 5 (Standar)", "4 x 6 (Rapat)", "5 x 5 (Lebar)", "5 x 6 (Maksimal)")
                        AlertDialog.Builder(this).setTitle("Pilih Grid").setItems(grids) { _, g ->
                            when (g) {
                                0 -> { prefs.gridColumns = 4; prefs.gridRows = 5 }
                                1 -> { prefs.gridColumns = 4; prefs.gridRows = 6 }
                                2 -> { prefs.gridColumns = 5; prefs.gridRows = 5 }
                                3 -> { prefs.gridColumns = 5; prefs.gridRows = 6 }
                            }
                            renderHomeAndDrawer()
                        }.show()
                    }
                    2 -> {
                        val anims = arrayOf("NONE", "CARD", "CUBE", "CAROUSEL", "WHEEL", "FADE", "RANDOM")
                        AlertDialog.Builder(this).setTitle("Efek Gulir ZenUI").setItems(anims) { _, a ->
                            prefs.scrollAnimation = anims[a]
                            renderHomeAndDrawer()
                        }.show()
                    }
                    3 -> {
                        val packs = iconPackManager.getInstalledIconPacks()
                        val keys = packs.keys.toList()
                        val names = packs.values.toTypedArray()
                        AlertDialog.Builder(this).setTitle("Pilih Icon Pack").setItems(names) { _, p ->
                            prefs.selectedIconPack = keys[p]
                            reloadAppsAndUI()
                        }.show()
                    }
                    4 -> {
                        prefs.smartGroupEnabled = !prefs.smartGroupEnabled
                        renderHomeAndDrawer()
                    }
                    5 -> {
                        prefs.showDockAllAppsButton = !prefs.showDockAllAppsButton
                        renderHomeAndDrawer()
                    }
                    6 -> {
                        val sizes = arrayOf("Kecil (44dp / 10sp)", "Normal (52dp / 12sp)", "Besar (60dp / 14sp)")
                        AlertDialog.Builder(this).setTitle("Ukuran Ikon & Label").setItems(sizes) { _, s ->
                            when (s) {
                                0 -> { prefs.iconSizeDp = 44; prefs.labelSizeSp = 10f }
                                1 -> { prefs.iconSizeDp = 52; prefs.labelSizeSp = 12f }
                                2 -> { prefs.iconSizeDp = 60; prefs.labelSizeSp = 14f }
                            }
                            renderHomeAndDrawer()
                        }.show()
                    }
                    7 -> {
                        val dims = arrayOf("0% (Terang)", "15% (Standar)", "35% (Sedang)", "55% (Gelap)")
                        val vals = intArrayOf(0, 15, 35, 55)
                        AlertDialog.Builder(this).setTitle("Redupkan Wallpaper").setItems(dims) { _, d ->
                            prefs.wallpaperDimPercent = vals[d]
                            renderHomeAndDrawer()
                        }.show()
                    }
                    8 -> showHiddenAndPinDialog()
                    9 -> startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    10 -> startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                }
            }
            .show()
    }

    private fun showHiddenAndPinDialog() {
        val hiddenList = allRawApps.filter { prefs.hiddenPackages.contains(it.packageName) }
        val names = if (hiddenList.isEmpty()) arrayOf("Tidak ada aplikasi tersembunyi (Ketuk OK untuk ubah PIN)")
        else hiddenList.map { "Tampilkan kembali: ${it.label}" }.toTypedArray()

        val pinInput = EditText(this).apply {
            hint = "Ubah PIN AppLock (Saat ini: ${prefs.appLockPin})"
            inputType = InputType.TYPE_CLASS_NUMBER
        }

        AlertDialog.Builder(this)
            .setTitle("Privasi & AppLock")
            .setView(pinInput)
            .setItems(names) { _, idx ->
                if (hiddenList.isNotEmpty()) {
                    val set = prefs.hiddenPackages.toMutableSet()
                    set.remove(hiddenList[idx].packageName)
                    prefs.hiddenPackages = set
                    renderHomeAndDrawer()
                }
            }
            .setPositiveButton("Simpan PIN") { _, _ ->
                val newPin = pinInput.text.toString().trim()
                if (newPin.length >= 4) {
                    prefs.appLockPin = newPin
                    Toast.makeText(this, "PIN AppLock diperbarui", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun openAppDrawer() {
        isDrawerOpen = true
        drawerOverlay.visibility = View.VISIBLE
    }

    private fun closeAppDrawer() {
        isDrawerOpen = false
        drawerOverlay.visibility = View.GONE
    }

    private fun openQuickFind() {
        quickFindOverlay.visibility = View.VISIBLE
        quickFindInput.setText("")
        filterQuickFind("")
        quickFindInput.requestFocus()
    }

    private fun closeQuickFind() {
        quickFindOverlay.visibility = View.GONE
    }

    private fun filterQuickFind(query: String) {
        val q = query.trim().lowercase()
        val matched = if (q.isEmpty()) allVisibleApps.take(12)
        else allVisibleApps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
        quickFindRecycler.layoutManager = GridLayoutManager(this, prefs.gridColumns)
        quickFindRecycler.adapter = AppGridAdapter(matched)
    }

    // Adapter Halaman Home
    inner class HomePagesAdapter(
        private val pages: List<List<Any>>,
        private val cols: Int
    ) : RecyclerView.Adapter<HomePagesAdapter.PageHolder>() {

        inner class PageHolder(val recycler: RecyclerView) : RecyclerView.ViewHolder(recycler)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageHolder {
            val rv = RecyclerView(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                layoutManager = GridLayoutManager(parent.context, cols)
            }
            return PageHolder(rv)
        }

        override fun onBindViewHolder(holder: PageHolder, position: Int) {
            holder.recycler.adapter = AppGridAdapter(pages[position])
        }

        override fun getItemCount(): Int = pages.size
    }

    // Adapter Grid Ikon
    inner class AppGridAdapter(private val items: List<Any>) :
        RecyclerView.Adapter<AppGridAdapter.ItemHolder>() {

        inner class ItemHolder(val container: FrameLayout) : RecyclerView.ViewHolder(container)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ItemHolder {
            val frame = FrameLayout(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            return ItemHolder(frame)
        }

        override fun onBindViewHolder(holder: ItemHolder, position: Int) {
            holder.container.removeAllViews()
            holder.container.addView(createAppItemView(items[position], showLabel = true))
        }

        override fun getItemCount(): Int = items.size
    }
}
