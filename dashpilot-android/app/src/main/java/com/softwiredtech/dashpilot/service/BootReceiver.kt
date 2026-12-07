package com.softwiredtech.dashpilot.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Starts DashKitLinkService once the phone has booted (or after the app is updated, which ends the old service), so the
 * DashKit link is held without anyone opening the app. It opens no screen. It does nothing until the app has been set
 * up: Bluetooth permissions granted and a bonded DashKit, or its saved address while Bluetooth is still off
 * (DashKitLinkService.startAtBoot checks; it logs why it skips at WARN, the lowest level
 * Samsung's persist.log.level=S lets through).
 *
 * BOOT_COMPLETED only, not LOCKED_BOOT_COMPLETED: the app's settings live in credential-encrypted storage, which is
 * not readable before the first unlock after boot.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val started = try {
            DashKitLinkService.startAtBoot(context.applicationContext)
        } catch (e: SecurityException) {
            // No Bluetooth permission for a connectedDevice service, or Android refused the foreground start.
            Log.w(TAG, "$action: skip reason=refused ${e.javaClass.simpleName}")
            false
        }
        Log.w(TAG, "$action: ${if (started) "link service started" else "nothing to start"}")
    }

    private companion object {
        const val TAG = "BootReceiver"
    }
}
