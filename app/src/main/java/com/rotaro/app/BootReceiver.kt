package com.rotaro.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val prefs = RotaroPrefs(context)
        if (!prefs.startOnBoot) return
        if (!PermissionHelper.canDrawOverlays(context)) return

        val mode = prefs.activeMode
        if (!mode.isForced && !prefs.floatingEnabled) return

        try {
            if (mode.isForced) {
                RotationService.applyMode(context, mode)
            } else if (prefs.floatingEnabled) {
                RotationService.setFloatingEnabled(context, true)
            }
        } catch (_: Exception) {
            // Android 14+ may restrict background FGS start on some OEM builds.
        }
    }
}
