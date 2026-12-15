package com.rotaro.app

import android.Manifest
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.rotaro.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: RotaroPrefs
    private var suppressSwitchCallbacks = false
    private var requestedNotifOnce = false

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            renderState(animateDial = false)
            if (RotationService.isRunning) {
                RotationService.refreshSettings(this)
            }
        }

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == RotaroPrefs.KEY_ACTIVE_MODE ||
            key == RotaroPrefs.KEY_FLOATING_ENABLED ||
            key == RotaroPrefs.KEY_TILE_BEHAVIOR ||
            key == RotaroPrefs.KEY_SYNC_SYSTEM_SETTINGS ||
            key == RotaroPrefs.KEY_START_ON_BOOT
        ) {
            runOnUiThread { renderState(animateDial = true) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = RotaroPrefs(this)
        applyInsets()
        bindInteractions()
        renderState(animateDial = false)
    }

    override fun onStart() {
        super.onStart()
        prefs.registerListener(prefListener)
    }

    override fun onResume() {
        super.onResume()
        renderState(animateDial = false)
    }

    override fun onStop() {
        prefs.unregisterListener(prefListener)
        super.onStop()
    }

    private fun applyInsets() {
        val baseLeft = binding.rootScroll.paddingLeft
        val baseTop = binding.rootScroll.paddingTop
        val baseRight = binding.rootScroll.paddingRight
        val baseBottom = binding.rootScroll.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(binding.rootContainer) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            binding.rootScroll.updatePadding(
                left = baseLeft + bars.left,
                top = baseTop + bars.top,
                right = baseRight + bars.right,
                bottom = baseBottom + bars.bottom,
            )
            val lp = binding.statusBarScrim.layoutParams
            lp.height = bars.top
            binding.statusBarScrim.layoutParams = lp
            insets
        }
    }

    private fun bindInteractions() {
        val panel = binding.controlsPanel

        binding.btnGrantOverlay.setOnClickListener {
            openOverlaySettings()
        }

        binding.phoneDial.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            if (!ensureOverlayPermission()) return@setOnClickListener
            val currentRot = PermissionHelper.getCurrentDisplayRotation(this)
            val next = prefs.activeMode.rotateStep90(currentRot)
            selectMode(next)
        }

        binding.btnLockCurrent.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            if (!ensureOverlayPermission()) return@setOnClickListener
            val rot = PermissionHelper.getCurrentDisplayRotation(this)
            selectMode(RotationMode.fromSurfaceRotation(rot))
        }

        binding.btnTurnOff.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            selectMode(RotationMode.SYSTEM)
        }

        panel.cardPortrait.setOnClickListener { onModeCardTap(it, RotationMode.PORTRAIT) }
        panel.cardLandscape.setOnClickListener { onModeCardTap(it, RotationMode.LANDSCAPE) }
        panel.cardUpsideDown.setOnClickListener { onModeCardTap(it, RotationMode.REVERSE_PORTRAIT) }
        panel.cardRevLandscape.setOnClickListener { onModeCardTap(it, RotationMode.REVERSE_LANDSCAPE) }
        panel.cardFullSensor.setOnClickListener { onModeCardTap(it, RotationMode.FULL_SENSOR) }
        panel.cardSensorPortrait.setOnClickListener { onModeCardTap(it, RotationMode.SENSOR_PORTRAIT) }
        panel.cardSensorLandscape.setOnClickListener { onModeCardTap(it, RotationMode.SENSOR_LANDSCAPE) }

        panel.switchFloating.setOnCheckedChangeListener { _, checked ->
            if (suppressSwitchCallbacks) return@setOnCheckedChangeListener
            if (checked && !ensureOverlayPermission()) {
                suppressSwitchCallbacks = true
                panel.switchFloating.isChecked = false
                suppressSwitchCallbacks = false
                return@setOnCheckedChangeListener
            }
            maybeRequestNotificationsOnce()
            RotationService.setFloatingEnabled(this, checked)
            renderState(animateDial = false)
        }

        panel.chipTileToggle.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            prefs.tileBehavior = TileBehavior.TOGGLE_LAST
            RotationService.requestTileUpdate(this)
            renderTileChips()
        }

        panel.chipTileCycle.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            prefs.tileBehavior = TileBehavior.CYCLE
            RotationService.requestTileUpdate(this)
            renderTileChips()
        }

        panel.switchSyncSystem.setOnCheckedChangeListener { _, checked ->
            if (suppressSwitchCallbacks) return@setOnCheckedChangeListener
            prefs.syncSystemSettings = checked
            RotationService.refreshSettings(this)
        }

        panel.btnAllowWriteSettings.setOnClickListener {
            try {
                startActivity(PermissionHelper.writeSettingsIntent(this))
            } catch (_: Exception) {
                Toast.makeText(this, "Unable to open system settings", Toast.LENGTH_SHORT).show()
            }
        }

        panel.btnAllowNotifications.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) || !requestedNotifOnce) {
                    requestedNotifOnce = true
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    try {
                        startActivity(PermissionHelper.notificationSettingsIntent(this))
                    } catch (_: Exception) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
        }

        panel.switchBoot.setOnCheckedChangeListener { _, checked ->
            if (suppressSwitchCallbacks) return@setOnCheckedChangeListener
            prefs.startOnBoot = checked
        }
    }

    private fun onModeCardTap(view: View, mode: RotationMode) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        if (!ensureOverlayPermission()) return
        selectMode(mode)
    }

    private fun selectMode(mode: RotationMode) {
        if (mode.isForced) {
            maybeRequestNotificationsOnce()
        }
        try {
            RotationService.applyMode(this, mode)
            renderState(animateDial = true)
        } catch (_: Exception) {
            Toast.makeText(this, "Could not update rotation service", Toast.LENGTH_SHORT).show()
        }
    }

    private fun ensureOverlayPermission(): Boolean {
        if (PermissionHelper.canDrawOverlays(this)) return true
        openOverlaySettings()
        return false
    }

    private fun openOverlaySettings() {
        try {
            startActivity(PermissionHelper.overlaySettingsIntent(this))
        } catch (_: Exception) {
            Toast.makeText(this, "Open Settings > Apps > Special access > Display over other apps", Toast.LENGTH_LONG).show()
        }
    }

    private fun maybeRequestNotificationsOnce() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !requestedNotifOnce &&
            !PermissionHelper.hasNotificationPermission(this)
        ) {
            requestedNotifOnce = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun renderState(animateDial: Boolean) {
        val hasOverlay = PermissionHelper.canDrawOverlays(this)
        val hasWrite = PermissionHelper.canWriteSettings(this)
        val hasNotif = PermissionHelper.hasNotificationPermission(this)
        val rawMode = prefs.activeMode
        val mode = if (rawMode.isForced && !hasOverlay) RotationMode.SYSTEM else rawMode

        binding.cardPermissionOverlay.visibility = if (hasOverlay) View.GONE else View.VISIBLE

        binding.phoneDial.setMode(mode, animate = animateDial)
        binding.textActiveMode.text = mode.label
        binding.textActiveDesc.text = "${mode.description} • Tap dial for +90°"

        if (mode.isForced) {
            binding.statusPill.setBackgroundResource(R.drawable.bg_status_active)
            binding.statusPill.setTextColor(getColor(R.color.accent_vermilion))
            binding.statusPill.text = "ACTIVE • ${mode.angleLabel}"
        } else {
            binding.statusPill.setBackgroundResource(R.drawable.bg_status_idle)
            binding.statusPill.setTextColor(getColor(R.color.text_secondary))
            binding.statusPill.text = "OFF • SYSTEM"
        }

        // Turn Off button emphasis
        binding.btnTurnOff.isEnabled = mode.isForced
        binding.btnTurnOff.alpha = if (mode.isForced) 1f else 0.45f
        binding.btnTurnOff.setBackgroundResource(
            if (mode.isForced) R.drawable.bg_mode_pill_active else R.drawable.bg_mode_pill_idle
        )
        val offTint = getColor(if (mode.isForced) R.color.ink_on_accent else R.color.text_secondary)
        binding.textTurnOff.setTextColor(offTint)
        binding.iconTurnOff.imageTintList = ColorStateList.valueOf(offTint)

        val panel = binding.controlsPanel
        styleModeCard(
            panel.cardPortrait,
            panel.iconPortrait,
            panel.titlePortrait,
            panel.anglePortrait,
            active = mode == RotationMode.PORTRAIT,
        )
        styleModeCard(
            panel.cardLandscape,
            panel.iconLandscape,
            panel.titleLandscape,
            panel.angleLandscape,
            active = mode == RotationMode.LANDSCAPE,
        )
        styleModeCard(
            panel.cardUpsideDown,
            panel.iconUpsideDown,
            panel.titleUpsideDown,
            panel.angleUpsideDown,
            active = mode == RotationMode.REVERSE_PORTRAIT,
        )
        styleModeCard(
            panel.cardRevLandscape,
            panel.iconRevLandscape,
            panel.titleRevLandscape,
            panel.angleRevLandscape,
            active = mode == RotationMode.REVERSE_LANDSCAPE,
        )
        styleModeCard(
            panel.cardFullSensor,
            panel.iconFullSensor,
            panel.titleFullSensor,
            panel.angleFullSensor,
            active = mode == RotationMode.FULL_SENSOR,
        )
        styleModeCard(
            panel.cardSensorPortrait,
            panel.iconSensorPortrait,
            panel.titleSensorPortrait,
            panel.angleSensorPortrait,
            active = mode == RotationMode.SENSOR_PORTRAIT,
        )
        styleModeCard(
            panel.cardSensorLandscape,
            panel.iconSensorLandscape,
            panel.titleSensorLandscape,
            panel.angleSensorLandscape,
            active = mode == RotationMode.SENSOR_LANDSCAPE,
        )

        suppressSwitchCallbacks = true
        panel.switchFloating.isChecked = prefs.floatingEnabled && hasOverlay
        panel.switchBoot.isChecked = prefs.startOnBoot
        panel.switchSyncSystem.isChecked = prefs.syncSystemSettings
        suppressSwitchCallbacks = false

        // Style MaterialSwitch track cleanly so unchecked switches look graphite
        styleSwitch(panel.switchFloating)
        styleSwitch(panel.switchSyncSystem)
        styleSwitch(panel.switchBoot)

        if (hasWrite) {
            panel.switchSyncSystem.visibility = View.VISIBLE
            panel.btnAllowWriteSettings.visibility = View.GONE
            panel.textSyncDesc.text = getString(R.string.sync_desc)
        } else {
            panel.switchSyncSystem.visibility = View.GONE
            panel.btnAllowWriteSettings.visibility = View.VISIBLE
            panel.textSyncDesc.text = getString(R.string.sync_desc_needed)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            panel.rowNotifications.visibility = View.VISIBLE
            panel.dividerNotifications.visibility = View.VISIBLE
            if (hasNotif) {
                panel.btnAllowNotifications.visibility = View.GONE
                panel.badgeNotifReady.visibility = View.VISIBLE
                panel.textNotifDesc.text = getString(R.string.notif_desc_on)
            } else {
                panel.btnAllowNotifications.visibility = View.VISIBLE
                panel.badgeNotifReady.visibility = View.GONE
                panel.textNotifDesc.text = getString(R.string.notif_desc_off)
            }
        } else {
            panel.rowNotifications.visibility = View.GONE
            panel.dividerNotifications.visibility = View.GONE
        }

        renderTileChips()
    }

    private fun renderTileChips() {
        val isCycle = prefs.tileBehavior == TileBehavior.CYCLE
        val panel = binding.controlsPanel
        panel.chipTileToggle.setBackgroundResource(
            if (!isCycle) R.drawable.bg_mode_pill_active else R.drawable.bg_mode_pill_idle
        )
        panel.chipTileToggle.setTextColor(
            getColor(if (!isCycle) R.color.ink_on_accent else R.color.text_primary)
        )
        panel.chipTileCycle.setBackgroundResource(
            if (isCycle) R.drawable.bg_mode_pill_active else R.drawable.bg_mode_pill_idle
        )
        panel.chipTileCycle.setTextColor(
            getColor(if (isCycle) R.color.ink_on_accent else R.color.text_primary)
        )
    }

    private fun styleModeCard(
        card: View,
        icon: ImageView,
        title: TextView,
        angle: TextView,
        active: Boolean,
    ) {
        card.setBackgroundResource(
            if (active) R.drawable.bg_mode_card_active else R.drawable.bg_mode_card_idle
        )
        val iconTint = getColor(if (active) R.color.accent_vermilion else R.color.text_primary)
        icon.imageTintList = ColorStateList.valueOf(iconTint)
        title.setTextColor(getColor(R.color.text_primary))
        angle.setTextColor(getColor(if (active) R.color.accent_vermilion else R.color.text_muted))
    }

    private fun styleSwitch(sw: com.google.android.material.materialswitch.MaterialSwitch) {
        val states = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(-android.R.attr.state_checked),
        )
        val trackColors = intArrayOf(
            getColor(R.color.accent_vermilion),
            getColor(R.color.surface_elevated),
        )
        val thumbColors = intArrayOf(
            getColor(R.color.ink_on_accent),
            getColor(R.color.text_secondary),
        )
        sw.trackTintList = ColorStateList(states, trackColors)
        sw.thumbTintList = ColorStateList(states, thumbColors)
        sw.trackDecorationTintList = ColorStateList(
            states,
            intArrayOf(getColor(R.color.accent_vermilion), getColor(R.color.surface_stroke))
        )
    }
}
