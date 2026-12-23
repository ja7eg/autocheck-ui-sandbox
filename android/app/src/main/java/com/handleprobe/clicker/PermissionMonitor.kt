package com.handleprobe.clicker

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat

data class PermissionSnapshot(
    val overlayGranted: Boolean,
    val accessibilityGranted: Boolean,
    val notificationsGranted: Boolean
) {
    val allRequiredGranted: Boolean
        get() = overlayGranted && accessibilityGranted
}

object PermissionMonitor {

    fun snapshot(context: Context): PermissionSnapshot {
        val overlay = Settings.canDrawOverlays(context)
        val accessibility = isAccessibilityServiceEnabled(context)
        val notifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return PermissionSnapshot(
            overlayGranted = overlay,
            accessibilityGranted = accessibility,
            notificationsGranted = notifications
        )
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return false
        val enabledServices = am.getEnabledAccessibilityServiceList(
            AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        )
        val expectedPackage = context.packageName
        val expectedClass = SmartClickerAccessibilityService::class.java.name
        return enabledServices.any { info ->
            val si = info.resolveInfo?.serviceInfo ?: return@any false
            si.packageName == expectedPackage && si.name == expectedClass
        }
    }
}
