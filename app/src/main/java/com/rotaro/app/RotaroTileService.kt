package com.rotaro.app

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class RotaroTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (!PermissionHelper.canDrawOverlays(this)) {
            openApp()
            return
        }

        val prefs = RotaroPrefs(this)
        val current = prefs.activeMode
        val next = when (prefs.tileBehavior) {
            TileBehavior.CYCLE -> current.nextCycleMode()
            TileBehavior.TOGGLE_LAST -> if (current.isForced) {
                RotationMode.SYSTEM
            } else {
                prefs.lastActiveMode
            }
        }

        try {
            RotationService.applyMode(this, next)
        } catch (_: Exception) {
            openApp()
            return
        }
        refreshTile(next)
    }

    private fun refreshTile(overrideMode: RotationMode? = null) {
        val tile = qsTile ?: return
        val prefs = RotaroPrefs(this)
        val mode = overrideMode ?: prefs.activeMode
        val hasOverlay = PermissionHelper.canDrawOverlays(this)

        tile.state = if (mode.isForced && hasOverlay) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                !hasOverlay -> "Setup needed"
                mode.isForced -> "${mode.label} • ${mode.angleLabel}"
                else -> "Off"
            }
        }
        tile.updateTile()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                201,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
