package com.example.radioswitcher

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.telephony.TelephonyManager
import android.util.Log

class RadioTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        val tm = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        val connected = try {
            tm.dataState == TelephonyManager.DATA_CONNECTED
        } catch (e: Exception) {
            Log.w("RadioSwitcher", "Data state unavailable", e)
            false
        }
        tile.label = try {
            when (tm.dataNetworkType) {
                TelephonyManager.NETWORK_TYPE_NR -> "5G"
                TelephonyManager.NETWORK_TYPE_LTE -> "LTE"
                TelephonyManager.NETWORK_TYPE_LTE_CA -> "LTE+"
                TelephonyManager.NETWORK_TYPE_HSPAP,
                TelephonyManager.NETWORK_TYPE_HSPA,
                TelephonyManager.NETWORK_TYPE_UMTS -> "3G"
                TelephonyManager.NETWORK_TYPE_EDGE,
                TelephonyManager.NETWORK_TYPE_GPRS -> "2G"
                else -> "Radio"
            }
        } catch (_: Exception) { "Radio" }
        tile.icon = Icon.createWithResource(this, R.drawable.ic_radio_signal)
        tile.state = if (connected) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(RadioLauncher.createRadioInfoPendingIntent(this))
            } else {
                val intent = RadioLauncher.resolveRadioInfoIntent(this)
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent ?: Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_FORCE_MENU, true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                })
            }
        } catch (e: Exception) {
            Log.w("RadioSwitcher", "Tile launch failed; falling back to app menu", e)
            try {
                val fallback = Intent(this, MainActivity::class.java).apply {
                    putExtra(MainActivity.EXTRA_FORCE_MENU, true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                @Suppress("DEPRECATION")
                startActivityAndCollapse(fallback)
            } catch (fallbackError: Exception) {
                Log.e("RadioSwitcher", "Fallback launch failed too", fallbackError)
            }
        }
    }
}
