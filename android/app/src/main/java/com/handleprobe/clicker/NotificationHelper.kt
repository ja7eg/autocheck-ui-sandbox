package com.handleprobe.clicker

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat

object NotificationHelper {

    const val OVERLAY_CHANNEL_ID = "handleprobe_overlay_channel"
    const val ALERTS_CHANNEL_ID = "handleprobe_alerts_channel"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val overlayChannel = NotificationChannel(
            OVERLAY_CHANNEL_ID,
            "HandleProbe Overlay Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps the local floating control panel active"
        }
        val alertChannel = NotificationChannel(
            ALERTS_CHANNEL_ID,
            "HandleProbe Event Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifications for found handles, rate limits, UI loss, and errors"
        }
        manager.createNotificationChannel(overlayChannel)
        manager.createNotificationChannel(alertChannel)
    }

    fun buildOverlayNotification(context: Context, strings: AppStringSet): Notification {
        ensureChannels(context)
        val openIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(context, OVERLAY_CHANNEL_ID)
            .setContentTitle(strings.appName)
            .setContentText(strings.offlineSubtitle)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    fun notifyEvent(
        context: Context,
        id: Int,
        title: String,
        body: String,
        prefs: NotificationPreferences,
        isAllowedByToggle: Boolean
    ) {
        if (!prefs.enabled || !isAllowedByToggle) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openIntent = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = Notification.Builder(context, ALERTS_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(body)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(openIntent)
            .setAutoCancel(true)

        if (!prefs.sound) {
            builder.setOnlyAlertOnce(true)
        }
        manager.notify(id, builder.build())

        if (prefs.vibration) {
            triggerHaptic(context, 55L)
        }
    }

    fun triggerHaptic(context: Context, durationMs: Long = 55L) {
        val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }
}
