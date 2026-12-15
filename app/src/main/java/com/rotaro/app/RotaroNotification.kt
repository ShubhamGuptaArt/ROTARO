package com.rotaro.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat

object RotaroNotification {

    const val CHANNEL_ID = "rotaro_controls"
    const val NOTIFICATION_ID = 4107

    private const val RC_OPEN_APP = 100
    private const val RC_PORTRAIT = 101
    private const val RC_LANDSCAPE = 102
    private const val RC_UPSIDE_DOWN = 103
    private const val RC_REVERSE_LANDSCAPE = 104
    private const val RC_AUTO = 105
    private const val RC_OFF = 106

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notification_channel_desc)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    fun build(context: Context, mode: RotationMode, floatingEnabled: Boolean): Notification {
        ensureChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            RC_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentView = createRemoteViews(context, mode)
        val subtitle = when {
            mode.isForced -> "${mode.label} (${mode.angleLabel})"
            floatingEnabled -> "Floating control ready"
            else -> "System Default"
        }

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_rotaro)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(subtitle)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(contentView)
            .setCustomBigContentView(contentView)
            .setContentIntent(openAppPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun createRemoteViews(context: Context, activeMode: RotationMode): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.notification_controls)

        bindButton(
            context = context,
            views = views,
            containerId = R.id.notif_btn_portrait,
            activeIndicatorId = R.id.notif_dot_portrait,
            mode = RotationMode.PORTRAIT,
            active = activeMode == RotationMode.PORTRAIT,
            requestCode = RC_PORTRAIT,
        )
        bindButton(
            context = context,
            views = views,
            containerId = R.id.notif_btn_landscape,
            activeIndicatorId = R.id.notif_dot_landscape,
            mode = RotationMode.LANDSCAPE,
            active = activeMode == RotationMode.LANDSCAPE,
            requestCode = RC_LANDSCAPE,
        )
        bindButton(
            context = context,
            views = views,
            containerId = R.id.notif_btn_upside_down,
            activeIndicatorId = R.id.notif_dot_upside_down,
            mode = RotationMode.REVERSE_PORTRAIT,
            active = activeMode == RotationMode.REVERSE_PORTRAIT,
            requestCode = RC_UPSIDE_DOWN,
        )
        bindButton(
            context = context,
            views = views,
            containerId = R.id.notif_btn_rev_landscape,
            activeIndicatorId = R.id.notif_dot_rev_landscape,
            mode = RotationMode.REVERSE_LANDSCAPE,
            active = activeMode == RotationMode.REVERSE_LANDSCAPE,
            requestCode = RC_REVERSE_LANDSCAPE,
        )
        bindButton(
            context = context,
            views = views,
            containerId = R.id.notif_btn_auto,
            activeIndicatorId = R.id.notif_dot_auto,
            mode = RotationMode.FULL_SENSOR,
            active = activeMode.isAutoSensor,
            requestCode = RC_AUTO,
        )
        bindButton(
            context = context,
            views = views,
            containerId = R.id.notif_btn_off,
            activeIndicatorId = R.id.notif_dot_off,
            mode = RotationMode.SYSTEM,
            active = !activeMode.isForced,
            requestCode = RC_OFF,
        )

        return views
    }

    private fun bindButton(
        context: Context,
        views: RemoteViews,
        containerId: Int,
        activeIndicatorId: Int,
        mode: RotationMode,
        active: Boolean,
        requestCode: Int,
    ) {
        val intent = Intent(context, RotationService::class.java).apply {
            action = RotationService.ACTION_SET_MODE
            putExtra(RotationService.EXTRA_MODE, mode.key)
        }
        val pi = PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(containerId, pi)
        views.setInt(
            containerId,
            "setBackgroundResource",
            if (active) R.drawable.bg_notif_pill_active else R.drawable.bg_notif_pill_idle
        )
        views.setViewVisibility(activeIndicatorId, if (active) View.VISIBLE else View.INVISIBLE)
    }
}
