package com.example.notifications

import java.util.Collections

/**
 * Shared process-level state coordinating MainActivity and HtzkBackgroundService
 * so incoming calls and notifications are never duplicated or wrongly dismissed.
 */
object HtzkAppState {
    @Volatile
    var isAppInForeground: Boolean = false

    @Volatile
    var isEnglish: Boolean = false

    @Volatile
    var activeUserId: String? = null

    @Volatile
    var lastNotifiedCallId: String? = null

    @Volatile
    var baselineCapturedForUser: String? = null

    private val seenNotificationIds: MutableSet<String> =
        Collections.synchronizedSet(mutableSetOf())

    fun resetForUser(userId: String?) {
        if (activeUserId != userId) {
            activeUserId = userId
            baselineCapturedForUser = null
            lastNotifiedCallId = null
            seenNotificationIds.clear()
        }
    }

    fun hasBaseline(userId: String): Boolean = baselineCapturedForUser == userId

    fun captureBaseline(userId: String, ids: Iterable<String>) {
        if (activeUserId != userId) resetForUser(userId)
        seenNotificationIds.addAll(ids)
        baselineCapturedForUser = userId
    }

    fun markNotificationSeen(userId: String, notifId: String): Boolean {
        if (activeUserId != userId) resetForUser(userId)
        return seenNotificationIds.add(notifId)
    }
}
