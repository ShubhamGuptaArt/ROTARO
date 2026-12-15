package com.rotaro.app

import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.service.quicksettings.TileService
import android.view.Gravity
import android.view.OrientationEventListener
import android.view.Surface
import android.view.View
import android.view.WindowManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

class RotationService : Service() {

    private lateinit var prefs: RotaroPrefs
    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private lateinit var floatingController: FloatingBubbleController
    private var isInForeground = false

    // Android ignores ROTATION_180 for SCREEN_ORIENTATION_SENSOR_PORTRAIT when
    // config_allowAllRotations is false, so drive 0°/180° explicitly via sensor.
    private val mainHandler = Handler(Looper.getMainLooper())
    private var portraitSensorListener: OrientationEventListener? = null
    private var portraitSensorActiveMode: RotationMode? = null
    private var pendingPortraitMode: RotationMode? = null
    private var hasReceivedInitialPortraitSample = false
    private val applyPendingPortraitRunnable = Runnable {
        val target = pendingPortraitMode ?: return@Runnable
        pendingPortraitMode = null
        if (prefs.activeMode == RotationMode.SENSOR_PORTRAIT &&
            target != portraitSensorActiveMode &&
            PermissionHelper.canDrawOverlays(this)
        ) {
            portraitSensorActiveMode = target
            attachOrUpdateOverlay(target)
            SystemRotationBridge.applyIfPermitted(this, prefs, target)
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = RotaroPrefs(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        floatingController = FloatingBubbleController(
            context = this,
            windowManager = windowManager,
            prefs = prefs,
            onSelectMode = { mode -> handleMode(mode) }
        )
        isRunning = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForeground(prefs.activeMode, prefs.floatingEnabled)

        when (intent?.action) {
            ACTION_SET_MODE -> {
                val mode = RotationMode.fromKey(intent.getStringExtra(EXTRA_MODE))
                handleMode(mode)
            }

            ACTION_LOCK_CURRENT -> {
                val currentRotation = PermissionHelper.getCurrentDisplayRotation(this)
                handleMode(RotationMode.fromSurfaceRotation(currentRotation))
            }

            ACTION_ROTATE_STEP -> {
                val currentRotation = PermissionHelper.getCurrentDisplayRotation(this)
                val next = prefs.activeMode.rotateStep90(currentRotation)
                handleMode(next)
            }

            ACTION_UPDATE_FLOATING -> {
                val enabled = intent.getBooleanExtra(EXTRA_FLOATING_ENABLED, prefs.floatingEnabled)
                prefs.floatingEnabled = enabled
                syncFloatingBubble(prefs.activeMode, enabled)
                if (!prefs.activeMode.isForced && !enabled) {
                    shutdownCleanly()
                    return START_NOT_STICKY
                }
                updateNotification(prefs.activeMode, enabled)
                requestTileUpdate(this)
            }

            ACTION_REFRESH_SETTINGS -> {
                val mode = prefs.activeMode
                if (mode.isForced) {
                    if (prefs.syncSystemSettings) {
                        val syncMode = if (mode == RotationMode.SENSOR_PORTRAIT) {
                            portraitSensorActiveMode ?: RotationMode.PORTRAIT
                        } else {
                            mode
                        }
                        SystemRotationBridge.applyIfPermitted(this, prefs, syncMode)
                    } else {
                        SystemRotationBridge.restoreIfSaved(this, prefs)
                    }
                }
                updateNotification(mode, prefs.floatingEnabled)
            }

            ACTION_STOP -> {
                handleMode(RotationMode.SYSTEM, forceStopService = true)
                return START_NOT_STICKY
            }

            else -> {
                // Restored by system with null intent.
                handleMode(prefs.activeMode)
            }
        }

        return START_STICKY
    }

    private fun handleMode(mode: RotationMode, forceStopService: Boolean = false) {
        val hasOverlayPermission = PermissionHelper.canDrawOverlays(this)
        val effectiveMode = if (mode.isForced && !hasOverlayPermission) {
            RotationMode.SYSTEM
        } else {
            mode
        }

        prefs.activeMode = effectiveMode

        if (effectiveMode == RotationMode.SENSOR_PORTRAIT) {
            startAutoPortraitSensor()
        } else {
            stopAutoPortraitSensor()
            if (effectiveMode.isForced) {
                attachOrUpdateOverlay(effectiveMode)
                SystemRotationBridge.applyIfPermitted(this, prefs, effectiveMode)
            } else {
                removeOverlay()
                SystemRotationBridge.restoreIfSaved(this, prefs)
            }
        }

        val showFloating = prefs.floatingEnabled && hasOverlayPermission && !forceStopService
        syncFloatingBubble(effectiveMode, showFloating)
        requestTileUpdate(this)

        if (!effectiveMode.isForced && !showFloating) {
            shutdownCleanly()
        } else {
            ensureForeground(effectiveMode, showFloating)
            updateNotification(effectiveMode, showFloating)
        }
    }

    private fun attachOrUpdateOverlay(mode: RotationMode) {
        val params = overlayParams ?: WindowManager.LayoutParams(
            0,
            0,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            alpha = 0f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        params.screenOrientation = mode.activityInfoOrientation
        overlayParams = params

        val existing = overlayView
        if (existing == null) {
            val view = View(this).apply {
                isClickable = false
                isFocusable = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            try {
                windowManager.addView(view, params)
                overlayView = view
            } catch (_: Exception) {
                overlayView = null
            }
        } else {
            try {
                windowManager.updateViewLayout(existing, params)
            } catch (_: IllegalArgumentException) {
                overlayView = null
                attachOrUpdateOverlay(mode)
            }
        }
    }

    private fun startAutoPortraitSensor() {
        val currentRot = PermissionHelper.getCurrentDisplayRotation(this)
        val initialMode = if (currentRot == Surface.ROTATION_180) {
            RotationMode.REVERSE_PORTRAIT
        } else {
            RotationMode.PORTRAIT
        }
        if (portraitSensorListener == null) {
            portraitSensorActiveMode = initialMode
            hasReceivedInitialPortraitSample = false
            attachOrUpdateOverlay(initialMode)
            SystemRotationBridge.applyIfPermitted(this, prefs, initialMode)

            val listener = object : OrientationEventListener(this, SensorManager.SENSOR_DELAY_NORMAL) {
                override fun onOrientationChanged(orientation: Int) {
                    if (orientation == ORIENTATION_UNKNOWN) return
                    if (prefs.activeMode != RotationMode.SENSOR_PORTRAIT) return

                    val target = when {
                        orientation <= 45 || orientation >= 315 -> RotationMode.PORTRAIT
                        orientation in 135..225 -> RotationMode.REVERSE_PORTRAIT
                        else -> {
                            mainHandler.removeCallbacks(applyPendingPortraitRunnable)
                            pendingPortraitMode = null
                            return
                        }
                    }

                    if (!hasReceivedInitialPortraitSample) {
                        hasReceivedInitialPortraitSample = true
                        mainHandler.removeCallbacks(applyPendingPortraitRunnable)
                        pendingPortraitMode = null
                        if (target != portraitSensorActiveMode && PermissionHelper.canDrawOverlays(this@RotationService)) {
                            portraitSensorActiveMode = target
                            attachOrUpdateOverlay(target)
                            SystemRotationBridge.applyIfPermitted(this@RotationService, prefs, target)
                        }
                        return
                    }

                    if (target == portraitSensorActiveMode) {
                        mainHandler.removeCallbacks(applyPendingPortraitRunnable)
                        pendingPortraitMode = null
                        return
                    }

                    if (pendingPortraitMode != target) {
                        pendingPortraitMode = target
                        mainHandler.removeCallbacks(applyPendingPortraitRunnable)
                        mainHandler.postDelayed(applyPendingPortraitRunnable, PORTRAIT_FLIP_DEBOUNCE_MS)
                    }
                }
            }
            if (listener.canDetectOrientation()) {
                listener.enable()
                portraitSensorListener = listener
            } else {
                // Fallback if device lacks orientation sensor.
                attachOrUpdateOverlay(RotationMode.SENSOR_PORTRAIT)
            }
        }
    }

    private fun stopAutoPortraitSensor() {
        mainHandler.removeCallbacks(applyPendingPortraitRunnable)
        pendingPortraitMode = null
        hasReceivedInitialPortraitSample = false
        portraitSensorActiveMode = null
        portraitSensorListener?.disable()
        portraitSensorListener = null
    }

    private fun removeOverlay() {
        overlayView?.let { view ->
            try {
                windowManager.removeViewImmediate(view)
            } catch (_: IllegalArgumentException) {
                // Already detached.
            }
        }
        overlayView = null
    }

    private fun syncFloatingBubble(mode: RotationMode, enabled: Boolean) {
        if (enabled && PermissionHelper.canDrawOverlays(this)) {
            floatingController.show(mode)
        } else {
            floatingController.hide()
        }
    }

    private fun ensureForeground(mode: RotationMode, floatingEnabled: Boolean) {
        val notification = RotaroNotification.build(this, mode, floatingEnabled)
        if (!isInForeground) {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                RotaroNotification.NOTIFICATION_ID,
                notification,
                fgsType
            )
            isInForeground = true
        }
    }

    private fun updateNotification(mode: RotationMode, floatingEnabled: Boolean) {
        val notification = RotaroNotification.build(this, mode, floatingEnabled)
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(RotaroNotification.NOTIFICATION_ID, notification)
    }

    private fun shutdownCleanly() {
        stopAutoPortraitSensor()
        removeOverlay()
        floatingController.hide()
        if (isInForeground) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isInForeground = false
        }
        stopSelf()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        floatingController.onConfigurationChanged()
    }

    override fun onDestroy() {
        isRunning = false
        stopAutoPortraitSensor()
        removeOverlay()
        floatingController.hide()
        if (isInForeground) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isInForeground = false
        }
        requestTileUpdate(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_SET_MODE = "com.rotaro.app.ACTION_SET_MODE"
        const val ACTION_LOCK_CURRENT = "com.rotaro.app.ACTION_LOCK_CURRENT"
        const val ACTION_ROTATE_STEP = "com.rotaro.app.ACTION_ROTATE_STEP"
        const val ACTION_UPDATE_FLOATING = "com.rotaro.app.ACTION_UPDATE_FLOATING"
        const val ACTION_REFRESH_SETTINGS = "com.rotaro.app.ACTION_REFRESH_SETTINGS"
        const val ACTION_STOP = "com.rotaro.app.ACTION_STOP"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_FLOATING_ENABLED = "extra_floating_enabled"
        private const val PORTRAIT_FLIP_DEBOUNCE_MS = 180L

        @Volatile
        var isRunning: Boolean = false
            private set

        fun applyMode(context: Context, mode: RotationMode) {
            val prefs = RotaroPrefs(context)
            if (!mode.isForced) {
                prefs.activeMode = RotationMode.SYSTEM
                SystemRotationBridge.restoreIfSaved(context, prefs)
                if (!prefs.floatingEnabled || !PermissionHelper.canDrawOverlays(context)) {
                    if (isRunning) {
                        stop(context)
                    } else {
                        requestTileUpdate(context)
                    }
                    return
                }
            }
            val intent = Intent(context, RotationService::class.java).apply {
                action = ACTION_SET_MODE
                putExtra(EXTRA_MODE, mode.key)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun lockCurrent(context: Context) {
            val intent = Intent(context, RotationService::class.java).apply {
                action = ACTION_LOCK_CURRENT
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun setFloatingEnabled(context: Context, enabled: Boolean) {
            val prefs = RotaroPrefs(context)
            prefs.floatingEnabled = enabled
            if (!enabled && !prefs.activeMode.isForced && !isRunning) {
                requestTileUpdate(context)
                return
            }
            val intent = Intent(context, RotationService::class.java).apply {
                action = ACTION_UPDATE_FLOATING
                putExtra(EXTRA_FLOATING_ENABLED, enabled)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun refreshSettings(context: Context) {
            if (!isRunning) return
            val intent = Intent(context, RotationService::class.java).apply {
                action = ACTION_REFRESH_SETTINGS
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val prefs = RotaroPrefs(context)
            prefs.activeMode = RotationMode.SYSTEM
            SystemRotationBridge.restoreIfSaved(context, prefs)
            if (!isRunning) {
                requestTileUpdate(context)
                return
            }
            val intent = Intent(context, RotationService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun requestTileUpdate(context: Context) {
            try {
                TileService.requestListeningState(
                    context.applicationContext,
                    ComponentName(context.applicationContext, RotaroTileService::class.java)
                )
            } catch (_: Exception) {
                // Tile not added or unavailable.
            }
        }
    }
}
