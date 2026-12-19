package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.R
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val callId = intent.getStringExtra(HtzkNotificationHelper.EXTRA_CALL_ID).orEmpty()
        val action = intent.getStringExtra(HtzkNotificationHelper.EXTRA_CALL_ACTION).orEmpty()
        if (callId.isBlank() || action != HtzkNotificationHelper.ACTION_DECLINE_CALL) return

        val pendingResult = goAsync()
        HtzkNotificationHelper.cancelCallNotification(context, callId)
        IncomingCallOverlayWindow.dismiss()

        try {
            val databaseId = context.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(databaseId)
                .collection("calls")
                .document(callId)
                .update(
                    mapOf(
                        "status" to "declined",
                        "durationSeconds" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .addOnCompleteListener { pendingResult.finish() }
        } catch (_: Exception) {
            pendingResult.finish()
        }
    }
}
