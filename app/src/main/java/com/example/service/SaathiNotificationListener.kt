package com.example.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.memory.EncryptedMemoryStore
import com.example.shield.ScamShieldEngine

/**
 * Listens for incoming SMS, WhatsApp, Telegram, Gmail, and banking notifications in real time
 * and runs deterministic On-Device Scam and Link Shield rules before the user taps a malicious link.
 */
class SaathiNotificationListener : NotificationListenerService() {
    companion object {
        private const val TAG = "SaathiNotifListener"
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        SaathiCoreStateBus.setNotificationListenerConnected(true)
        Log.d(TAG, "SaathiNotificationListener connected")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName.orEmpty()
        if (pkg == applicationContext.packageName) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val combined = "$title $text $bigText".trim()
        if (combined.isBlank()) return

        val memoryStore = EncryptedMemoryStore.getInstance(applicationContext)
        val profile = memoryStore.profileFlow.value
        val assessment = ScamShieldEngine.evaluateText(
            text = combined,
            language = profile.language,
            threshold = profile.scamRiskThreshold
        )

        if (assessment.isHighRisk) {
            Log.w(TAG, "High-risk scam notification intercepted from $pkg (score=${assessment.riskScore})")
            SaathiCoreStateBus.triggerScamWarning(assessment)
            memoryStore.logEvent(
                type = "SCAM_BLOCKED",
                detail = "Intercepted incoming scam notification from $pkg (Risk ${assessment.riskScore}/100)",
                timeSavedMinutes = 15
            )
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        SaathiCoreStateBus.setNotificationListenerConnected(false)
    }
}
