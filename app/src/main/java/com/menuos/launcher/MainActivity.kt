package com.menuos.launcher

import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import android.text.Editable
import android.text.TextWatcher
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private enum class Section { HOME, ALL, UNKNOWN, FAVORITES }
    private data class AppEntry(val label: String, val packageName: String, val icon: android.graphics.drawable.Drawable, val isUnknown: Boolean)

    private lateinit var grid: GridLayout
    private lateinit var search: EditText
    private lateinit var statusText: TextView
    private lateinit var sectionTitle: TextView
    private lateinit var content: LinearLayout
    private var currentSection = Section.HOME
    private var allApps: List<AppEntry> = emptyList()
    private var query = ""
    private val favorites = mutableSetOf<String>()
    private val prefs by lazy { getSharedPreferences("menu_os", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(7, 11, 22)
        window.navigationBarColor = Color.rgb(7, 11, 22)
        favorites.addAll(prefs.getStringSet("favorites", emptySet()) ?: emptySet())
        buildShell()
        loadApps()
        showSection(Section.HOME)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, stroke: Int = Color.TRANSPARENT) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(18).toFloat()
        if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
    }

    private fun buildShell() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(16), dp(22), dp(16))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(8, 13, 29), Color.rgb(15, 18, 43), Color.rgb(7, 10, 20)))
        }
        setContentView(root)

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(text("MENU OS", 25f, Color.WHITE, true))
        brand.addView(text("YOUR VR SPACE, YOUR WAY", 10f, Color.rgb(112, 191, 255), true))
        header.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        statusText = text("QUEST  •  --%  •  --:--", 12f, Color.rgb(190, 207, 232))
        header.addView(statusText)
        root.addView(header)

        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(16), 0, dp(14)) }
        addNav(nav, "⌂  Home", Section.HOME)
        addNav(nav, "▦  All Apps", Section.ALL)
        addNav(nav, "◇  Unknown", Section.UNKNOWN)
        addNav(nav, "☆  Favorites", Section.FAVORITES)
        root.addView(nav)

        search = EditText(this).apply {
            hint = "Search installed apps..."
            setHintTextColor(Color.rgb(120, 139, 168))
            setTextColor(Color.WHITE)
            textSize = 15f
            singleLine = true
            setPadding(dp(16), 0, dp(16), 0)
            background = rounded(Color.rgb(19, 27, 49), Color.rgb(47, 91, 145))
        }
        root.addView(search, LinearLayout.LayoutParams(-1, dp(48)).apply { bottomMargin = dp(14) })
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { query = s?.toString()?.trim().orEmpty(); renderApps() }
            override fun afterTextChanged(s: Editable?) {}
        })

        sectionTitle = text("WELCOME BACK", 20f, Color.WHITE, true)
        root.addView(sectionTitle, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        val scroll = ScrollView(this).apply { isFillViewport = true }
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        grid = GridLayout(this).apply { columnCount = 4; alignmentMode = GridLayout.ALIGN_BOUNDS }
        content.addView(grid)
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val footer = text("MENU OS  •  APP LAUNCHER PREVIEW", 10f, Color.rgb(105, 130, 165))
        footer.gravity = Gravity.CENTER
        footer.setPadding(0, dp(10), 0, 0)
        root.addView(footer)
        updateStatus()
    }

    private fun addNav(parent: LinearLayout, label: String, section: Section) {
        val button = TextView(this).apply {
            text = label; textSize = 12f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); setPadding(dp(8), dp(12), dp(8), dp(12))
            background = rounded(Color.rgb(24, 39, 68), Color.rgb(48, 111, 175))
            isClickable = true; isFocusable = true
            setOnClickListener { showSection(section) }
        }
        parent.addView(button, LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginEnd = dp(7) })
    }

    private fun loadApps() {
        val pm = packageManager
        val knownStoreInstallers = setOf("com.oculus.store", "com.oculus.ocms", "com.android.vending")
        val entries = mutableListOf<AppEntry>()
        try {
            for (info in pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
                if (info.packageName == packageName || pm.getLaunchIntentForPackage(info.packageName) == null) continue
                val label = pm.getApplicationLabel(info).toString()
                val installer = try {
                    if (android.os.Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(info.packageName).installingPackageName else null
                } catch (_: Exception) { null }
                val unknown = installer == null || installer !in knownStoreInstallers
                val icon = try { pm.getApplicationIcon(info) } catch (_: Exception) { getDrawable(android.R.drawable.sym_def_app_icon)!! }
                entries.add(AppEntry(label, info.packageName, icon, unknown))
            }
        } catch (_: Exception) { }
        allApps = entries.sortedBy { it.label.lowercase(Locale.getDefault()) }
        renderApps()
    }

    private fun showSection(section: Section) {
        currentSection = section
        search.setText("")
        sectionTitle.text = when (section) {
            Section.HOME -> "WELCOME BACK"
            Section.ALL -> "ALL APPLICATIONS"
            Section.UNKNOWN -> "UNKNOWN SOURCES"
            Section.FAVORITES -> "YOUR FAVORITES"
        }
        renderApps()
    }

    private fun renderApps() {
        if (!::grid.isInitialized) return
        grid.removeAllViews()
        content.removeViews(1.coerceAtMost(content.childCount), (content.childCount - 1).coerceAtLeast(0))
        val filtered = allApps.filter { app ->
            val sectionMatch = when (currentSection) {
                Section.HOME, Section.ALL -> true
                Section.UNKNOWN -> app.isUnknown
                Section.FAVORITES -> app.packageName in favorites
            }
            sectionMatch && (query.isBlank() || app.label.contains(query, true) || app.packageName.contains(query, true))
        }.let { if (currentSection == Section.HOME && query.isBlank()) it.take(8) else it }

        filtered.forEach { grid.addView(createAppCard(it)) }
        if (filtered.isEmpty()) {
            val empty = text(if (currentSection == Section.UNKNOWN) "No likely sideloaded apps found." else "No apps found. Try another search or refresh.",
                15f, Color.rgb(174, 191, 218))
            empty.setPadding(dp(18), dp(24), dp(18), dp(24))
            content.addView(empty)
        }
        if (currentSection == Section.HOME && query.isBlank()) {
            val hint = text("Apps on your headset  •  Long-press an app to add or remove a favorite", 11f, Color.rgb(127, 154, 190))
            hint.setPadding(dp(4), dp(18), dp(4), dp(10))
            content.addView(hint, 0)
        }
    }

    private fun createAppCard(app: AppEntry): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(8), dp(14), dp(8), dp(12))
            background = rounded(Color.rgb(19, 28, 51), Color.rgb(44, 82, 132))
            isClickable = true; isFocusable = true
            setOnClickListener { launchApp(app.packageName) }
            setOnLongClickListener {
                if (app.packageName in favorites) favorites.remove(app.packageName) else favorites.add(app.packageName)
                prefs.edit().putStringSet("favorites", favorites.toSet()).apply()
                Toast.makeText(this@MainActivity, if (app.packageName in favorites) "Added to favorites" else "Removed from favorites", Toast.LENGTH_SHORT).show()
                renderApps()
                true
            }
        }
        val icon = ImageView(this).apply { setImageDrawable(app.icon); scaleType = ImageView.ScaleType.FIT_CENTER }
        card.addView(icon, LinearLayout.LayoutParams(dp(54), dp(54)))
        val name = text(app.label, 12f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, dp(9), 0, 0)
        }
        card.addView(name, LinearLayout.LayoutParams(-1, dp(42)))
        val badge = text(when { app.packageName in favorites -> "★ FAVORITE"; app.isUnknown -> "UNKNOWN SOURCE"; else -> "INSTALLED" },
            8f, if (app.isUnknown) Color.rgb(255, 191, 110) else Color.rgb(104, 203, 255), true)
        badge.gravity = Gravity.CENTER
        card.addView(badge)
        card.layoutParams = GridLayout.LayoutParams().apply {
            width = 0; height = dp(132); columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            setMargins(dp(5), dp(5), dp(5), dp(5))
        }
        return card
    }

    private fun launchApp(packageName: String) {
        try {
            val intent = packageManager.getLaunchIntentForPackage(packageName)
            if (intent == null) { Toast.makeText(this, "This app does not expose a launch shortcut.", Toast.LENGTH_LONG).show(); return }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Could not open this app: ${e.localizedMessage ?: "launch blocked"}", Toast.LENGTH_LONG).show()
        }
    }

    private fun updateStatus() {
        val battery = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else -1
        val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
        statusText.text = "QUEST  •  ${if (percent >= 0) "$percent%" else "--"}  •  $time"
    }

    override fun onResume() {
        super.onResume()
        if (::statusText.isInitialized) updateStatus()
        if (::grid.isInitialized) loadApps()
    }
}
