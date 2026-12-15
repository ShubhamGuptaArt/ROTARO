package com.rotaro.app

import android.content.Context
import android.content.SharedPreferences

class RotaroPrefs(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var activeMode: RotationMode
        get() = RotationMode.fromKey(prefs.getString(KEY_ACTIVE_MODE, RotationMode.SYSTEM.key))
        set(value) {
            prefs.edit().apply {
                putString(KEY_ACTIVE_MODE, value.key)
                if (value.isForced) {
                    putString(KEY_LAST_ACTIVE_MODE, value.key)
                }
                apply()
            }
        }

    var lastActiveMode: RotationMode
        get() {
            val mode = RotationMode.fromKey(
                prefs.getString(KEY_LAST_ACTIVE_MODE, RotationMode.REVERSE_PORTRAIT.key)
            )
            return if (mode.isForced) mode else RotationMode.REVERSE_PORTRAIT
        }
        set(value) {
            if (value.isForced) {
                prefs.edit().putString(KEY_LAST_ACTIVE_MODE, value.key).apply()
            }
        }

    var floatingEnabled: Boolean
        get() = prefs.getBoolean(KEY_FLOATING_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_FLOATING_ENABLED, value).apply()

    var floatingEdgeRight: Boolean
        get() = prefs.getBoolean(KEY_FLOATING_EDGE_RIGHT, true)
        set(value) = prefs.edit().putBoolean(KEY_FLOATING_EDGE_RIGHT, value).apply()

    var floatingYFraction: Float
        get() = prefs.getFloat(KEY_FLOATING_Y_FRACTION, 0.58f).coerceIn(0.12f, 0.88f)
        set(value) = prefs.edit().putFloat(KEY_FLOATING_Y_FRACTION, value.coerceIn(0.12f, 0.88f)).apply()

    var syncSystemSettings: Boolean
        get() = prefs.getBoolean(KEY_SYNC_SYSTEM_SETTINGS, true)
        set(value) = prefs.edit().putBoolean(KEY_SYNC_SYSTEM_SETTINGS, value).apply()

    var startOnBoot: Boolean
        get() = prefs.getBoolean(KEY_START_ON_BOOT, false)
        set(value) = prefs.edit().putBoolean(KEY_START_ON_BOOT, value).apply()

    var tileBehavior: TileBehavior
        get() = TileBehavior.fromKey(prefs.getString(KEY_TILE_BEHAVIOR, TileBehavior.TOGGLE_LAST.key))
        set(value) = prefs.edit().putString(KEY_TILE_BEHAVIOR, value.key).apply()

    var hasSavedSystemRotation: Boolean
        get() = prefs.getBoolean(KEY_HAS_SAVED_SYS_ROT, false)
        private set(value) = prefs.edit().putBoolean(KEY_HAS_SAVED_SYS_ROT, value).apply()

    val savedAutoRotate: Int
        get() = prefs.getInt(KEY_SAVED_AUTO_ROTATE, 0)

    val savedUserRotation: Int
        get() = prefs.getInt(KEY_SAVED_USER_ROTATION, 0)

    fun saveOriginalSystemRotation(autoRotate: Int, userRotation: Int) {
        if (!hasSavedSystemRotation) {
            prefs.edit()
                .putBoolean(KEY_HAS_SAVED_SYS_ROT, true)
                .putInt(KEY_SAVED_AUTO_ROTATE, autoRotate)
                .putInt(KEY_SAVED_USER_ROTATION, userRotation)
                .apply()
        }
    }

    fun clearSavedSystemRotation() {
        prefs.edit()
            .putBoolean(KEY_HAS_SAVED_SYS_ROT, false)
            .remove(KEY_SAVED_AUTO_ROTATE)
            .remove(KEY_SAVED_USER_ROTATION)
            .apply()
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        private const val PREFS_NAME = "rotaro_prefs"
        const val KEY_ACTIVE_MODE = "active_mode"
        const val KEY_LAST_ACTIVE_MODE = "last_active_mode"
        const val KEY_FLOATING_ENABLED = "floating_enabled"
        const val KEY_FLOATING_EDGE_RIGHT = "floating_edge_right"
        const val KEY_FLOATING_Y_FRACTION = "floating_y_fraction"
        const val KEY_SYNC_SYSTEM_SETTINGS = "sync_system_settings"
        const val KEY_START_ON_BOOT = "start_on_boot"
        const val KEY_TILE_BEHAVIOR = "tile_behavior"
        private const val KEY_HAS_SAVED_SYS_ROT = "has_saved_sys_rot"
        private const val KEY_SAVED_AUTO_ROTATE = "saved_auto_rotate"
        private const val KEY_SAVED_USER_ROTATION = "saved_user_rotation"
    }
}
