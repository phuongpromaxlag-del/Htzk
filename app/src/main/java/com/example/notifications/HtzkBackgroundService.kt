package com.example.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.ActivityNotification
import com.example.data.CallRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persistent foreground service (type: remoteMessaging) that keeps HTZK Team
 * listening for incoming calls, messages, and community notifications even
 * when the user exits the app or swipes it away from Recents.
 */
class HtzkBackgroundService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val auth: FirebaseAuth by lazy { Firebase.auth }
    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
    }

    private var notificationsListener: ListenerRegistration? = null
    private var callsListener: ListenerRegistration? = null
    private var listeningUserId: String? = null

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val uid = firebaseAuth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            Log.i(TAG, "User signed out; stopping background service")
            stopListeners()
            IncomingCallOverlayWindow.dismiss()
            stopSelfSafely()
        } else if (uid != listeningUserId) {
            attachListenersFor(uid)
        }
    }

    override fun onCreate() {
        super.onCreate()
        HtzkNotificationHelper.ensureChannels(this)
        if (!enterForegroundSafely()) {
            return
        }
        _isRunning.value = true
        runCatching { auth.addAuthStateListener(authStateListener) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == HtzkNotificationHelper.ACTION_STOP_BACKGROUND) {
            BackgroundServicePreferences.setEnabled(this, false)
            stopListeners()
            stopSelfSafely()
            return START_NOT_STICKY
        }

        if (!BackgroundServicePreferences.isEnabled(this)) {
            stopListeners()
            stopSelfSafely()
            return START_NOT_STICKY
        }

        val uid = runCatching { auth.currentUser?.uid }.getOrNull()
        if (uid.isNullOrBlank()) {
            stopListeners()
            stopSelfSafely()
            return START_NOT_STICKY
        }

        if (!_isRunning.value) {
            if (!enterForegroundSafely()) {
                return START_NOT_STICKY
            }
            _isRunning.value = true
        }
        attachListenersFor(uid)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep running via START_STICKY + stopWithTask="false" without re-triggering startForeground on Android 14+.
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        _isRunning.value = false
        runCatching { auth.removeAuthStateListener(authStateListener) }
        stopListeners()
        super.onDestroy()
    }

    private fun enterForegroundSafely(): Boolean {
        val notification = HtzkNotificationHelper.buildBackgroundServiceNotification(this)
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
        } else {
            0
        }
        return runCatching {
            ServiceCompat.startForeground(
                this,
                HtzkNotificationHelper.NOTIFICATION_ID_BACKGROUND,
                notification,
                fgsType
            )
            true
        }.getOrElse { err ->
            Log.w(TAG, "Unable to enter foreground: ${err.message}")
            stopSelfSafely()
            false
        }
    }

    private fun stopSelfSafely() {
        _isRunning.value = false
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun stopListeners() {
        notificationsListener?.remove()
        callsListener?.remove()
        notificationsListener = null
        callsListener = null
        listeningUserId = null
    }

    private fun attachListenersFor(uid: String) {
        if (listeningUserId == uid && notificationsListener != null && callsListener != null) return
        stopListeners()
        listeningUserId = uid
        HtzkAppState.resetForUser(uid)

        notificationsListener = db.collection("users")
            .document(uid)
            .collection("notifications")
            .limit(50)
            .addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener
                val items = snap.toObjects(
                    ActivityNotification::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (!HtzkAppState.hasBaseline(uid)) {
                    HtzkAppState.captureBaseline(uid, items.map { it.id })
                } else {
                    items.filter { !it.read && HtzkAppState.markNotificationSeen(uid, it.id) }
                        .forEach { notif ->
                            if (notif.type == "message") {
                                HtzkNotificationHelper.showMessageNotification(
                                    context = this,
                                    senderId = notif.actorId,
                                    senderName = notif.actorName,
                                    previewText = notif.message
                                )
                            } else if (notif.type != "call") {
                                HtzkNotificationHelper.showActivityNotification(this, notif)
                            }
                        }
                }
            }

        callsListener = db.collection("calls")
            .whereArrayContains("participantIds", uid)
            .limit(20)
            .addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener
                val calls = snap.toObjects(
                    CallRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val incomingRinging = calls.firstOrNull {
                    it.status == "ringing" && it.calleeId == uid
                }
                if (incomingRinging != null) {
                    if (HtzkAppState.lastNotifiedCallId != incomingRinging.id) {
                        HtzkAppState.lastNotifiedCallId = incomingRinging.id
                        HtzkNotificationHelper.showIncomingCallNotification(this, incomingRinging)
                    }
                    if (!HtzkAppState.isAppInForeground &&
                        IncomingCallOverlayWindow.canDrawOverlays(this)
                    ) {
                        mainHandler.post {
                            IncomingCallOverlayWindow.show(
                                context = this,
                                call = incomingRinging,
                                onAccept = {
                                    HtzkNotificationHelper.cancelCallNotification(
                                        this,
                                        incomingRinging.id
                                    )
                                },
                                onDecline = {
                                    declineCallInFirestore(incomingRinging.id)
                                }
                            )
                        }
                    }
                } else {
                    HtzkAppState.lastNotifiedCallId?.let { oldId ->
                        HtzkNotificationHelper.cancelCallNotification(this, oldId)
                    }
                    HtzkAppState.lastNotifiedCallId = null
                    mainHandler.post { IncomingCallOverlayWindow.dismiss() }
                }
            }
    }

    private fun declineCallInFirestore(callId: String) {
        HtzkNotificationHelper.cancelCallNotification(this, callId)
        mainHandler.post { IncomingCallOverlayWindow.dismiss() }
        runCatching {
            db.collection("calls")
                .document(callId)
                .update(
                    mapOf(
                        "status" to "declined",
                        "durationSeconds" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
        }
    }

    companion object {
        private const val TAG = "HtzkBgService"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun startIfEnabled(context: Context) {
            val appCtx = context.applicationContext
            if (!BackgroundServicePreferences.isEnabled(appCtx)) return
            val hasUser = runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)
            if (!hasUser) return
            val intent = Intent(appCtx, HtzkBackgroundService::class.java)
            runCatching {
                ContextCompat.startForegroundService(appCtx, intent)
            }.onFailure { err ->
                Log.w(TAG, "Cannot start background service right now: ${err.message}")
                _isRunning.value = false
            }
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, HtzkBackgroundService::class.java)
            runCatching { appCtx.stopService(intent) }
            _isRunning.value = false
        }
    }
}
