package com.example.radioswitcher

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log

object RadioLauncher {
    private const val TAG = "RadioSwitcher"
    private val candidates = listOf(
        ComponentName("com.android.settings", "com.android.settings.RadioInfo"),
        ComponentName("com.android.phone", "com.android.phone.settings.RadioInfo"),
        ComponentName("com.android.settings", "com.android.settings.Settings\$RadioInfoActivity"),
        ComponentName("com.samsung.android.app.telephonyui",
            "com.samsung.android.app.telephonyui.hiddennetworksetting.RadioInfo")
    )

    fun resolveRadioInfoIntent(context: Context): Intent? {
        for (target in candidates) {
            val intent = Intent(Intent.ACTION_MAIN).setComponent(target)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                if (intent.resolveActivity(context.packageManager) != null) {
                    Log.i(TAG, "Resolved RadioInfo candidate: $target")
                    return intent
                }
                Log.w(TAG, "Candidate not available: $target")
            } catch (e: Exception) {
                Log.w(TAG, "Resolve failed: $target", e)
            }
        }
        return null
    }

    fun openRadioInfo(context: Context): Boolean {
        for (target in candidates) {
            try {
                context.startActivity(
                    Intent(Intent.ACTION_MAIN).setComponent(target)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                Log.i(TAG, "Opened RadioInfo: $target")
                return true
            } catch (e: Exception) {
                Log.w(TAG, "Launch failed; trying next RadioInfo candidate: $target", e)
            }
        }
        return false
    }

    fun createMenuFallbackPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_FORCE_MENU, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(context, 1001, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun createRadioInfoPendingIntent(context: Context): PendingIntent {
        val resolved = resolveRadioInfoIntent(context)
            ?: return createMenuFallbackPendingIntent(context)
        return PendingIntent.getActivity(context, 1002, resolved,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
