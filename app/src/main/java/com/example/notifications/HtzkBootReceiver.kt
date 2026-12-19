package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Restarts HTZK Team's background listener service after device reboot
 * or app update if the user is signed in and opted into background alerts.
 */
class HtzkBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            HtzkBackgroundService.startIfEnabled(context)
        }
    }
}
