package com.rotaro.app

import android.content.Context
import android.provider.Settings

object SystemRotationBridge {

    fun applyIfPermitted(context: Context, prefs: RotaroPrefs, mode: RotationMode) {
        if (!prefs.syncSystemSettings || !PermissionHelper.canWriteSettings(context)) {
            return
        }
        val resolver = context.contentResolver
        try {
            if (!mode.isForced) {
                restoreIfSaved(context, prefs)
                return
            }

            if (!prefs.hasSavedSystemRotation) {
                val currentAuto = Settings.System.getInt(
                    resolver,
                    Settings.System.ACCELEROMETER_ROTATION,
                    0
                )
                val currentUser = Settings.System.getInt(
                    resolver,
                    Settings.System.USER_ROTATION,
                    0
                )
                prefs.saveOriginalSystemRotation(currentAuto, currentUser)
            }

            when {
                mode.surfaceRotation != null -> {
                    Settings.System.putInt(
                        resolver,
                        Settings.System.ACCELEROMETER_ROTATION,
                        0
                    )
                    Settings.System.putInt(
                        resolver,
                        Settings.System.USER_ROTATION,
                        mode.surfaceRotation
                    )
                }

                mode == RotationMode.FULL_SENSOR -> {
                    Settings.System.putInt(
                        resolver,
                        Settings.System.ACCELEROMETER_ROTATION,
                        1
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission revoked mid-session; overlay engine continues safely.
        } catch (_: IllegalArgumentException) {
            // Unsupported setting on this ROM; overlay engine continues safely.
        }
    }

    fun restoreIfSaved(context: Context, prefs: RotaroPrefs) {
        if (!prefs.hasSavedSystemRotation) return
        if (!PermissionHelper.canWriteSettings(context)) {
            prefs.clearSavedSystemRotation()
            return
        }
        val resolver = context.contentResolver
        try {
            Settings.System.putInt(
                resolver,
                Settings.System.ACCELEROMETER_ROTATION,
                prefs.savedAutoRotate
            )
            Settings.System.putInt(
                resolver,
                Settings.System.USER_ROTATION,
                prefs.savedUserRotation
            )
        } catch (_: SecurityException) {
            // Ignore if permission removed.
        } catch (_: IllegalArgumentException) {
            // Ignore if unsupported.
        } finally {
            prefs.clearSavedSystemRotation()
        }
    }
}
