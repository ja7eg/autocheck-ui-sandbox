package com.handleprobe.clicker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Restores persisted checkpoint state safely after device reboot without starting automation silently.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            SessionRepository.ensureInitialized(context.applicationContext)
        }
    }
}
