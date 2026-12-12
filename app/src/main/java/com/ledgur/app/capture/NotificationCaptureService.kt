package com.ledgur.app.capture

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.ledgur.app.LedgurApp
import kotlinx.coroutines.launch

/**
 * Receives every notification posted on the phone. Only notifications from apps linked to one of
 * your cards are looked at; everything else is dropped immediately and never stored.
 */
class NotificationCaptureService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName == packageName) return
        val n = sbn.notification ?: return
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((n.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val extras = n.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString("\n") { it.toString() }

        val body = listOfNotNull(bigText ?: text, lines)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString("\n")
        if (title.isBlank() && body.isBlank()) return

        val app = application as LedgurApp
        val pkg = sbn.packageName
        val ts = sbn.postTime
        app.appScope.launch { app.ingest.onNotification(pkg, title, body, ts) }
    }
}
