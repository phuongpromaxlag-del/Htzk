package com.example.notifications

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight synchronous SharedPreferences helper for the user's
 * "Chạy ngầm nhận thông báo & cuộc gọi" toggle so both Compose UI and
 * BroadcastReceiver/Service can read it instantaneously.
 */
object BackgroundServicePreferences {
    private const val PREFS_NAME = "htzk_bg_prefs"
    private const val KEY_ENABLED = "background_notifications_enabled"

    private val _enabledFlow = MutableStateFlow(true)
    val enabledFlow: StateFlow<Boolean> = _enabledFlow.asStateFlow()

    fun isEnabled(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val value = prefs.getBoolean(KEY_ENABLED, true)
        _enabledFlow.value = value
        return value
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
        _enabledFlow.value = enabled
    }
}
