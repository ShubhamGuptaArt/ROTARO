package com.rotaro.app

import android.content.pm.ActivityInfo
import android.view.Surface

enum class RotationMode(
    val key: String,
    val label: String,
    val shortLabel: String,
    val angleLabel: String,
    val description: String,
    val activityInfoOrientation: Int,
    val isForced: Boolean,
    val isAutoSensor: Boolean,
    val dialDegrees: Float,
    val surfaceRotation: Int?,
) {
    SYSTEM(
        key = "system",
        label = "System Default",
        shortLabel = "Off",
        angleLabel = "OFF",
        description = "Follows Android settings",
        activityInfoOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
        isForced = false,
        isAutoSensor = false,
        dialDegrees = 0f,
        surfaceRotation = null,
    ),
    PORTRAIT(
        key = "portrait",
        label = "Portrait",
        shortLabel = "0°",
        angleLabel = "0°",
        description = "Standard upright view",
        activityInfoOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
        isForced = true,
        isAutoSensor = false,
        dialDegrees = 0f,
        surfaceRotation = Surface.ROTATION_0,
    ),
    LANDSCAPE(
        key = "landscape",
        label = "Landscape Left",
        shortLabel = "90°",
        angleLabel = "90°",
        description = "Top edge on the left",
        activityInfoOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
        isForced = true,
        isAutoSensor = false,
        dialDegrees = -90f,
        surfaceRotation = Surface.ROTATION_90,
    ),
    REVERSE_PORTRAIT(
        key = "reverse_portrait",
        label = "Upside Down",
        shortLabel = "180°",
        angleLabel = "180°",
        description = "Flipped reverse portrait",
        activityInfoOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT,
        isForced = true,
        isAutoSensor = false,
        dialDegrees = 180f,
        surfaceRotation = Surface.ROTATION_180,
    ),
    REVERSE_LANDSCAPE(
        key = "reverse_landscape",
        label = "Landscape Right",
        shortLabel = "270°",
        angleLabel = "270°",
        description = "Top edge on the right",
        activityInfoOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
        isForced = true,
        isAutoSensor = false,
        dialDegrees = 90f,
        surfaceRotation = Surface.ROTATION_270,
    ),
    FULL_SENSOR(
        key = "full_sensor",
        label = "Auto 4-Way",
        shortLabel = "Auto",
        angleLabel = "360°",
        description = "All 4 directions incl. upside down",
        activityInfoOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR,
        isForced = true,
        isAutoSensor = true,
        dialDegrees = 0f,
        surfaceRotation = null,
    ),
    SENSOR_PORTRAIT(
        key = "sensor_portrait",
        label = "Auto Portrait",
        shortLabel = "0/180",
        angleLabel = "0°/180°",
        description = "Upright & upside down only",
        activityInfoOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT,
        isForced = true,
        isAutoSensor = true,
        dialDegrees = 0f,
        surfaceRotation = null,
    ),
    SENSOR_LANDSCAPE(
        key = "sensor_landscape",
        label = "Auto Landscape",
        shortLabel = "90/270",
        angleLabel = "90°/270°",
        description = "Left & right landscape only",
        activityInfoOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
        isForced = true,
        isAutoSensor = true,
        dialDegrees = -90f,
        surfaceRotation = null,
    );

    fun nextCycleMode(): RotationMode = when (this) {
        SYSTEM -> PORTRAIT
        PORTRAIT -> LANDSCAPE
        LANDSCAPE -> REVERSE_PORTRAIT
        REVERSE_PORTRAIT -> REVERSE_LANDSCAPE
        REVERSE_LANDSCAPE -> FULL_SENSOR
        FULL_SENSOR -> SYSTEM
        SENSOR_PORTRAIT -> SENSOR_LANDSCAPE
        SENSOR_LANDSCAPE -> SYSTEM
    }

    fun rotateStep90(currentSurfaceRotation: Int): RotationMode = when (this) {
        PORTRAIT -> LANDSCAPE
        LANDSCAPE -> REVERSE_PORTRAIT
        REVERSE_PORTRAIT -> REVERSE_LANDSCAPE
        REVERSE_LANDSCAPE -> PORTRAIT
        else -> when (currentSurfaceRotation) {
            Surface.ROTATION_0 -> LANDSCAPE
            Surface.ROTATION_90 -> REVERSE_PORTRAIT
            Surface.ROTATION_180 -> REVERSE_LANDSCAPE
            Surface.ROTATION_270 -> PORTRAIT
            else -> LANDSCAPE
        }
    }

    companion object {
        fun fromKey(key: String?): RotationMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM

        fun fromSurfaceRotation(rotation: Int): RotationMode = when (rotation) {
            Surface.ROTATION_90 -> LANDSCAPE
            Surface.ROTATION_180 -> REVERSE_PORTRAIT
            Surface.ROTATION_270 -> REVERSE_LANDSCAPE
            else -> PORTRAIT
        }
    }
}

enum class TileBehavior(val key: String) {
    TOGGLE_LAST("toggle_last"),
    CYCLE("cycle");

    companion object {
        fun fromKey(key: String?): TileBehavior =
            entries.firstOrNull { it.key == key } ?: TOGGLE_LAST
    }
}
