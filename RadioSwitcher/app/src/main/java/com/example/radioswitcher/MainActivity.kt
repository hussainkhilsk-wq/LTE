package com.example.radioswitcher

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.TelephonyManager
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    companion object { const val EXTRA_FORCE_MENU = "extra_force_menu" }

    private lateinit var prefs: SharedPreferences
    private var autoOpen = false
    private var darkMode = true
    private lateinit var rootScroll: ScrollView
    private lateinit var btnThemeToggle: TextView
    private lateinit var tvNetworkStatus: TextView
    private lateinit var btnRefresh: TextView
    private lateinit var btnPhoneInfo: TextView
    private lateinit var btnApnSettings: TextView
    private lateinit var btnMobileNetwork: TextView
    private lateinit var btnSimStatus: TextView
    private lateinit var btnBatteryInfo: TextView
    private lateinit var btnWifiInfo: TextView
    private lateinit var btnCopyDiag: TextView
    private lateinit var btnShareDiag: TextView
    private lateinit var btnAutoLaunch: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val refreshTask = object : Runnable {
        override fun run() {
            updateAll()
            handler.postDelayed(this, 5000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("radio_switcher", Context.MODE_PRIVATE)
        autoOpen = prefs.getBoolean("auto_open", false)
        darkMode = prefs.getBoolean("dark_mode", true)

        if (intent?.getBooleanExtra(EXTRA_FORCE_MENU, false) == true) {
            autoOpen = false
            prefs.edit().putBoolean("auto_open", false).apply()
        } else if (shouldAutoOpen(intent) && RadioLauncher.openRadioInfo(this)) {
            finish()
            return
        }

        setContentView(R.layout.activity_main)
        rootScroll = findViewById(R.id.rootScroll)
        btnThemeToggle = findViewById(R.id.btnThemeToggle)
        tvNetworkStatus = findViewById(R.id.tvNetworkStatus)
        btnRefresh = findViewById(R.id.btnRefresh)
        btnPhoneInfo = findViewById(R.id.btnPhoneInfo)
        btnApnSettings = findViewById(R.id.btnApnSettings)
        btnMobileNetwork = findViewById(R.id.btnMobileNetwork)
        btnSimStatus = findViewById(R.id.btnSimStatus)
        btnBatteryInfo = findViewById(R.id.btnBatteryInfo)
        btnWifiInfo = findViewById(R.id.btnWifiInfo)
        btnCopyDiag = findViewById(R.id.btnCopyDiag)
        btnShareDiag = findViewById(R.id.btnShareDiag)
        btnAutoLaunch = findViewById(R.id.btnAutoLaunch)

        applyTheme()
        requestRuntimePermissions()
        updateAll()

        btnThemeToggle.setOnClickListener {
            darkMode = !darkMode
            prefs.edit().putBoolean("dark_mode", darkMode).apply()
            applyTheme()
        }
        btnRefresh.setOnClickListener {
            updateAll()
            Toast.makeText(this, "Refreshed", Toast.LENGTH_SHORT).show()
        }
        btnCopyDiag.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("RadioSwitcher Diagnostics", buildDiagnostics()))
            Toast.makeText(this, "Diagnostics copied to clipboard", Toast.LENGTH_SHORT).show()
        }
        btnShareDiag.setOnClickListener {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "RadioSwitcher Diagnostics")
                putExtra(Intent.EXTRA_TEXT, buildDiagnostics())
            }
            startActivity(Intent.createChooser(share, "Share diagnostics"))
        }
        btnAutoLaunch.setOnClickListener {
            autoOpen = !autoOpen
            prefs.edit().putBoolean("auto_open", autoOpen).apply()
            applyTheme()
            Toast.makeText(this,
                if (autoOpen) "App icon will try Phone Info first" else "Menu mode restored",
                Toast.LENGTH_SHORT).show()
        }
        btnAutoLaunch.setOnLongClickListener {
            autoOpen = false
            prefs.edit().putBoolean("auto_open", false).apply()
            applyTheme()
            Toast.makeText(this, "Auto-Launch force-disabled", Toast.LENGTH_SHORT).show()
            true
        }
        btnPhoneInfo.setOnClickListener {
            if (!RadioLauncher.openRadioInfo(this)) {
                Toast.makeText(this, "RadioInfo unavailable; opening menu is safer", Toast.LENGTH_SHORT).show()
            }
        }
        btnApnSettings.setOnClickListener { launchAction(Settings.ACTION_APN_SETTINGS) }
        btnMobileNetwork.setOnClickListener { launchAction(Settings.ACTION_NETWORK_OPERATOR_SETTINGS) }
        btnSimStatus.setOnClickListener {
            launchComponents(
                ComponentName("com.android.settings", "com.android.settings.Settings\$StatusActivity"),
                ComponentName("com.android.settings", "com.android.settings.deviceinfo.Status"),
                ComponentName("com.android.settings", "com.android.settings.Settings\$SimStatusActivity")
            )
        }
        btnBatteryInfo.setOnClickListener {
            launchComponents(
                ComponentName("com.android.settings", "com.android.settings.fuelgauge.PowerUsageSummary"),
                ComponentName("com.android.settings", "com.android.settings.Settings\$PowerUsageSummaryActivity"),
                ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity")
            )
        }
        btnWifiInfo.setOnClickListener {
            launchComponents(
                ComponentName("com.android.settings", "com.android.settings.wifi.WifiStatusTest"),
                ComponentName("com.android.settings", "com.android.settings.wifi.WifiInfo"),
                ComponentName("com.android.settings", "com.android.settings.Settings\$WifiStatusActivity")
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_FORCE_MENU, false)) {
            autoOpen = false
            prefs.edit().putBoolean("auto_open", false).apply()
            if (::rootScroll.isInitialized) applyTheme()
            Toast.makeText(this, "Auto-Launch disabled via intent", Toast.LENGTH_SHORT).show()
        }
    }

    private fun shouldAutoOpen(incoming: Intent?): Boolean =
        autoOpen && incoming != null &&
            !incoming.getBooleanExtra(EXTRA_FORCE_MENU, false) &&
            (incoming.flags and Intent.FLAG_ACTIVITY_NO_HISTORY) == 0

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(refreshTask)
        handler.post(refreshTask)
    }
    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(refreshTask)
    }
    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(refreshTask)
    }

    private fun requestRuntimePermissions() {
        val missing = listOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ACCESS_FINE_LOCATION
        ).filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) ActivityCompat.requestPermissions(this, missing.toTypedArray(), 100)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        updateAll()
    }

    private fun updateAll() { tvNetworkStatus.text = buildStatusText() }

    private fun buildStatusText(): String = buildString {
        appendLine("Connection: ${connectionType()}")
        appendLine("Carrier: ${carrierName()} (${mccMncSummary()})")
        appendLine("Network: ${networkTypeName()}")
        appendLine("Signal: ${signalDescription()}")
        appendLine("Cell Tech: ${activeCellSummary()}")
        append("Data: ${dataState()}")
    }

    private fun connectionType(): String = try {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Unknown"
        }
    } catch (_: Exception) { "Unknown" }

    private fun carrierName(): String = try {
        val tm = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        tm.networkOperatorName?.takeIf { it.isNotBlank() }
            ?: tm.simOperatorName?.takeIf { it.isNotBlank() } ?: "Unknown"
    } catch (_: SecurityException) { "Permission needed" }
      catch (_: Exception) { "Unknown" }

    private fun mccMncSummary(): String = try {
        val tm = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        "MCC/MNC ${tm.networkOperator?.takeIf { it.isNotBlank() } ?: "N/A"}"
    } catch (_: Exception) { "MCC/MNC N/A" }

    private fun activeCellSummary(): String {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) return "Location permission needed"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            if (lm?.isLocationEnabled == false) return "Location services off"
        }
        return try {
            val tm = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
            val registered = tm.allCellInfo.orEmpty().firstOrNull { it.isRegistered }
                ?: return "No registered cell reported"
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && registered is CellInfoNr ->
                    "NR 5G (PCI ${registered.cellIdentity.pci})"
                registered is CellInfoLte ->
                    "LTE 4G (PCI ${registered.cellIdentity.pci}, EARFCN ${registered.cellIdentity.earfcn})"
                else -> registered.javaClass.simpleName
            }
        } catch (_: SecurityException) { "Permission needed or restricted by Android" }
          catch (_: Exception) { "Cell information unavailable" }
    }

    private fun networkTypeName(): String = try {
        val tm = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        when (tm.dataNetworkType) {
            TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
            TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
            TelephonyManager.NETWORK_TYPE_LTE_CA -> "4G LTE+"
            TelephonyManager.NETWORK_TYPE_HSPAP -> "HSPA+"
            TelephonyManager.NETWORK_TYPE_HSPA -> "HSPA"
            TelephonyManager.NETWORK_TYPE_HSDPA -> "HSDPA"
            TelephonyManager.NETWORK_TYPE_HSUPA -> "HSUPA"
            TelephonyManager.NETWORK_TYPE_UMTS -> "3G UMTS"
            TelephonyManager.NETWORK_TYPE_EDGE -> "EDGE"
            TelephonyManager.NETWORK_TYPE_GPRS -> "GPRS"
            TelephonyManager.NETWORK_TYPE_EVDO_0,
            TelephonyManager.NETWORK_TYPE_EVDO_A,
            TelephonyManager.NETWORK_TYPE_EVDO_B -> "EVDO"
            TelephonyManager.NETWORK_TYPE_1xRTT -> "1xRTT"
            TelephonyManager.NETWORK_TYPE_IDEN -> "iDEN"
            TelephonyManager.NETWORK_TYPE_IWLAN -> "IWLAN"
            TelephonyManager.NETWORK_TYPE_UNKNOWN -> "Unknown"
            else -> "Type ${tm.dataNetworkType}"
        }
    } catch (_: SecurityException) { "Permission needed" }
      catch (_: Exception) { "Unknown" }

    private fun signalDescription(): String = try {
        val tm = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        val ss = tm.signalStrength
        if (ss == null) "N/A" else {
            val dbm = ss.cellSignalStrengths.firstOrNull()?.dbm
                ?.takeIf { it != Int.MAX_VALUE && it != Int.MIN_VALUE }
            if (dbm != null) "level ${ss.level} · $dbm dBm" else "level ${ss.level}"
        }
    } catch (_: SecurityException) { "Permission needed" }
      catch (_: Exception) { "N/A" }

    private fun dataState(): String = try {
        val tm = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        val state = when (tm.dataState) {
            TelephonyManager.DATA_CONNECTED -> "Connected"
            TelephonyManager.DATA_CONNECTING -> "Connecting"
            TelephonyManager.DATA_DISCONNECTED -> "Disconnected"
            TelephonyManager.DATA_SUSPENDED -> "Suspended"
            TelephonyManager.DATA_DISCONNECTING -> "Disconnecting"
            else -> "Unknown"
        }
        "$state${if (tm.isNetworkRoaming) " · Roaming" else ""}"
    } catch (_: SecurityException) { "Permission needed" }
      catch (_: Exception) { "Unknown" }

    private fun buildDiagnostics(): String = buildString {
        appendLine("=== Radio Switcher Diagnostics ===")
        appendLine(buildStatusText())
        appendLine()
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        append("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    }

    private fun applyTheme() {
        val drawable = if (darkMode) R.drawable.bg_rust_glass_dark else R.drawable.bg_rust_glass_light
        val text = if (darkMode) 0xFFF4EAE6.toInt() else 0xFF2E1A12.toInt()
        rootScroll.setBackgroundColor(if (darkMode) 0xFF120B09.toInt() else 0xFFF4EAE6.toInt())
        btnThemeToggle.text = if (darkMode) "LIGHT MODE" else "DARK MODE"
        btnThemeToggle.setBackgroundResource(drawable)
        btnThemeToggle.setTextColor(text)
        listOf(btnRefresh, btnPhoneInfo, btnApnSettings, btnMobileNetwork,
            btnSimStatus, btnBatteryInfo, btnWifiInfo, btnCopyDiag, btnShareDiag, btnAutoLaunch)
            .forEach { it.setBackgroundResource(drawable); it.setTextColor(text) }
        tvNetworkStatus.setBackgroundResource(drawable)
        tvNetworkStatus.setTextColor(0xFFE07A5F.toInt())
        btnAutoLaunch.text = if (autoOpen)
            "Auto-Launch: ON (Tap / Long-Press to disable)"
        else "Auto-Launch: OFF (Tap to enable)"
    }

    private fun launchAction(action: String) {
        try { startActivity(Intent(action)) }
        catch (_: Exception) {
            Toast.makeText(this, "Setting unavailable on this device", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchComponents(vararg targets: ComponentName) {
        for (target in targets) {
            try {
                startActivity(Intent(Intent.ACTION_MAIN).setComponent(target))
                return
            } catch (_: Exception) {
                // Continue only when this candidate actually fails.
            }
        }
        Toast.makeText(this, "Activity blocked or not found", Toast.LENGTH_SHORT).show()
    }
}
